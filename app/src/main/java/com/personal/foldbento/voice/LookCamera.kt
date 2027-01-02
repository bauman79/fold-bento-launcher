package com.personal.foldbento.voice

import android.graphics.Bitmap
import kotlinx.coroutines.flow.StateFlow

enum class CameraFacing(val labelKr: String) { FRONT("나 보기"), BACK("같이 보기") }

/** What the Mori card shows about the camera. Kept apart from [VoiceUiSnapshot], which many threads rewrite. */
data class CameraLookState(
    val facing: CameraFacing? = null,            // null = off
    val proposal: CameraFacing? = null,          // the AI asked; only the user's tap turns it on
    val permissionFor: CameraFacing? = null,     // waiting for the Android permission dialog
    val message: String = ""
)

/** Camera hardware. Frames exist only in memory: implementations never write them anywhere. */
interface LookCamera {
    /** The same picture that is sent, for the on-screen preview. Null while off. */
    val preview: StateFlow<Bitmap?>
    /** True when the phone has several front cameras (foldables), so the user can pick the other one. */
    val canSwitchLens: StateFlow<Boolean>

    fun hasPermission(): Boolean
    fun start(facing: CameraFacing, wantsFrame: () -> Boolean, onFrame: (ByteArray) -> Unit, onFailure: (String) -> Unit)
    fun switchLens()
    fun stop()
    /** A dark picture reading "카메라 꺼짐", so the AI knows that it no longer sees anything. */
    fun offFrame(): ByteArray?
}

/** Spoken camera commands. Anything vaguer ("이게 뭐야?") is left to the AI, which can only propose. */
object CameraCommands {
    private val OFF = Regex("카메라(는|를|좀|이제)*(꺼|끄|그만|종료)|그만(봐|보자|볼래)|보지마")
    private val FRONT = Regex(
        "(전면|셀카|앞)카메라(로|를|좀)*(봐|켜|보여)|셀카모드" +
            "|(^|[^가-힣]|야|아|모리|도윤|자|좀)(나|날|내(얼굴|모습|표정|옷|머리|화장|스타일))(를|을|좀|한번|지금|어떤지|어때)*(봐|보여\\?|보이니|보이냐|보여줄게)" +
            "|내(얼굴|표정|옷|머리|화장|스타일|모습)(이|은|는)?(지금|오늘)?어때"
    )
    private val BACK = Regex(
        "(후면|뒤|뒷면|반대편|바깥)카메라(로|를|좀)*(봐|켜|보여)" +
            "|(이거|이것|이걸|저거|저것|저걸|여기|저기|뒤에|뒤쪽|반대편|반대쪽|바깥|밖에|주변)(을|를|좀|한번|도|같이|지금)*(봐줘|봐봐|봐바|봐라|봐줄래|봐주|보여줄게|볼래)" +
            "|카메라(로|를)?(좀|같이)*(켜|봐)"
    )

    sealed interface Intent {
        data object Off : Intent
        data class Look(val facing: CameraFacing) : Intent
    }

    /** The last command in [text] wins ("이거 봐줘 ... 아니 카메라 꺼"). */
    fun parse(text: String): Intent? {
        val compact = text.replace(Regex("[\\s.,!~]"), "")
        fun last(r: Regex) = r.findAll(compact).lastOrNull()?.range?.last ?: -1
        val off = last(OFF)
        val front = last(FRONT)
        val back = last(BACK)
        return when (maxOf(off, front, back)) {
            -1 -> null
            off -> Intent.Off
            front -> Intent.Look(CameraFacing.FRONT)
            else -> Intent.Look(CameraFacing.BACK)
        }
    }
}

/**
 * Decides when a frame is worth sending: at once when the camera opens or the user starts to speak,
 * every second while they speak, and rarely in silence. Nothing is sent while the AI talks.
 */
class CameraFramePacer(private val onlyWhenSpeaking: Boolean) {
    private var lastSent = 0L
    private var sent = false
    private var noise = 1f
    private var lastLoud = 0L
    private var speaking = false

    fun shouldSend(now: Long, userTurn: Boolean, level: Float): Boolean {
        if (!sent) return mark(now)
        if (!userTurn) {
            speaking = false
            return false
        }
        noise = if (level < noise) level else noise + (level - noise) * .01f
        val loud = level > noise * 1.7f + .015f
        val onset = loud && !speaking
        if (loud) {
            speaking = true
            lastLoud = now
        } else if (now - lastLoud > 700) {
            speaking = false
        }
        val gap = now - lastSent
        return when {
            onset && gap >= 350 -> mark(now)
            onlyWhenSpeaking -> speaking && gap >= 4_000 && mark(now)
            speaking -> gap >= 1_000 && mark(now)
            else -> gap >= 2_500 && mark(now)
        }
    }

    private fun mark(now: Long): Boolean {
        sent = true
        lastSent = now
        return true
    }
}
