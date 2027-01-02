package com.personal.foldbento.voice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.theme.BentoColors
import dev.mori.b4.MoriMotion
import dev.mori.b4.MoriTurn
import dev.mori.b4.MoriWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Live 0..1 sound level. Collected only by the character that moves with it. */
val LocalVoiceLevel = staticCompositionLocalOf<StateFlow<Float>> { MutableStateFlow(0f) }

/**
 * Pure mapping from launcher's shared [VoiceSessionState] to [MoriMotion.Mode].
 */
fun mapVoiceStateToMoriMode(state: VoiceSessionState): MoriMotion.Mode = when (state) {
    VoiceSessionState.IDLE -> MoriMotion.Mode.IDLE
    VoiceSessionState.CONNECTING -> MoriMotion.Mode.CONNECTING
    VoiceSessionState.LISTENING -> MoriMotion.Mode.LISTENING
    VoiceSessionState.THINKING,
    VoiceSessionState.SEARCHING,
    VoiceSessionState.WEATHER_CHECKING -> MoriMotion.Mode.THINKING
    VoiceSessionState.SPEAKING,
    VoiceSessionState.LOCAL_SPEAKING -> MoriMotion.Mode.SPEAKING
    VoiceSessionState.ERROR -> MoriMotion.Mode.ERROR
}

/**
 * Computes the true hardware microphone recording indicator for Mori B4.
 * Independent of [MoriMotion.Mode.SPEAKING] so simultaneous barge-in capture stays visible.
 */
fun computeMoriMicActive(
    voiceUi: VoiceUiSnapshot,
    isAudioRecordCapturing: Boolean
): Boolean {
    if (!voiceUi.sessionState.isActive || voiceUi.isMuted) return false
    if (voiceUi.activeProvider == VoiceProvider.LOCAL_GEMMA) {
        return voiceUi.sessionState == VoiceSessionState.LISTENING
    }
    return isAudioRecordCapturing
}

/** 표정 풍부함 setting (0 차분, 1 보통, 2 풍부) to renderer gain. */
fun moriRichness(level: Int): Float = when (level) {
    0 -> 0.55f
    2 -> 1.35f
    else -> 1f
}

/**
 * Launcher-owned Bento widget card hosting [MoriWidget] (photo-based 2.5D OpenGL ES 3.0 portrait).
 * - Reuses the launcher's single shared [VoiceSessionController] and real PCM16 [MoriTurn] output.
 * - Never attaches a duplicate Compose double-tap detector on top of [MoriWidget].
 * - Respects edit mode, home visibility, reduced motion, and mouth strength settings.
 */
@Composable
fun MoriVoiceWidgetCard(
    block: DashboardBlock,
    colors: BentoColors,
    editMode: Boolean,
    isHomeActive: Boolean,
    globalReducedMotion: Boolean,
    voiceUi: VoiceUiSnapshot,
    activeMoriTurn: MoriTurn?,
    isAudioRecordCapturing: Boolean,
    /** Who is talking now; another character's card stays calm. Null: every card follows the talk. */
    speaker: AvatarCharacter? = null,
    /** The talking character has no card on this screen, so this card offers to end the talk. */
    speakerElsewhere: Boolean = false,
    onToggleVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onMorningBriefing: () -> Unit = {},
    camera: MoriCameraUi? = null,
    onLongPressEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val othersTalk = voiceUi.sessionState.isActive && speaker != null && speaker != block.moriCharacter
    @Suppress("NAME_SHADOWING")
    val voiceUi = if (speaker == null || speaker == block.moriCharacter) voiceUi else VoiceUiSnapshot()
    val idlePlay = block.moriIdlePlay && !othersTalk
    val latestToggle by rememberUpdatedState(onToggleVoice)
    val latestLongPress by rememberUpdatedState(onLongPressEdit)
    val moriMode = mapVoiceStateToMoriMode(voiceUi.sessionState)
    val isRecording = computeMoriMicActive(voiceUi, isAudioRecordCapturing)
    val reducedMotion = block.moriReducedMotion || globalReducedMotion
    val mouthStrength = block.moriMouthStrength.coerceIn(0.5f, 1.2f)
    val syncOffsetMs = block.moriSyncOffsetMs.coerceIn(-50, 150)

    var widgetRef by remember { mutableStateOf<MoriWidget?>(null) }
    var lastActive by remember { mutableStateOf<Boolean?>(null) }
    var lastEdit by remember { mutableStateOf<Boolean?>(null) }
    var lastReduced by remember { mutableStateOf<Boolean?>(null) }
    var lastStrength by remember { mutableStateOf<Float?>(null) }
    var lastSyncOffset by remember { mutableStateOf<Int?>(null) }
    var lastMode by remember { mutableStateOf<MoriMotion.Mode?>(null) }
    var lastMic by remember { mutableStateOf<Boolean?>(null) }
    var lastCueId by remember { mutableStateOf(voiceUi.avatarCue?.id ?: 0L) }
    var lastExpression by remember { mutableStateOf<Triple<Int, Boolean, Boolean>?>(null) }
    var lastTurn by remember { mutableStateOf<MoriTurn?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            widgetRef?.dispose()
            widgetRef = null
        }
    }

    val a11yActionLabel = if (voiceUi.sessionState.isActive) "${block.avatarName} 대화 종료" else "${block.avatarName} 대화 시작"
    val cardShape = RoundedCornerShape(colors.cardRadius)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 160.dp)
            .aspectRatio(3f / 4f, matchHeightConstraintsFirst = false)
            .clip(cardShape)
            .border(
                width = if (voiceUi.sessionState.isActive) 1.5.dp else 1.dp,
                color = if (voiceUi.sessionState.isActive) colors.accent else colors.border,
                shape = cardShape
            )
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(label = a11yActionLabel) {
                        latestToggle()
                        true
                    }
                )
            }
    ) {
        val voiceLevel = LocalVoiceLevel.current
        val hearsUser = moriMode == MoriMotion.Mode.LISTENING && isRecording
        androidx.compose.runtime.LaunchedEffect(voiceLevel, hearsUser) {
            if (hearsUser) voiceLevel.collect { widgetRef?.setMicLevel(it) } else widgetRef?.setMicLevel(0f)
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MoriWidget(ctx).apply {
                    setCharacter(block.moriCharacter.assets, block.avatarName)
                    setActions(object : MoriWidget.Actions {
                        override fun onConversationToggle() {
                            latestToggle()
                        }

                        override fun onMotionAvailable(available: Boolean) {
                            // Still portrait fallback is handled internally by MoriWidget; voice stays active.
                        }
                    })
                    setOnLongClickListener {
                        latestLongPress()
                        true
                    }
                    setHomeActive(isHomeActive)
                    setEditing(editMode)
                    setReducedMotion(reducedMotion)
                    setMouthStrength(mouthStrength)
                    setSyncOffsetMs(syncOffsetMs)
                    showState(moriMode, isRecording)
                    if (moriMode == MoriMotion.Mode.SPEAKING && activeMoriTurn != null) {
                        setReply(activeMoriTurn)
                    }
                    widgetRef = this
                }
            },
            update = { view ->
                view.setCharacter(block.moriCharacter.assets, block.avatarName)
                if (lastActive != isHomeActive) {
                    view.setHomeActive(isHomeActive)
                    lastActive = isHomeActive
                    // A hidden widget falls back to idle by itself: tell it again what is going on.
                    lastMode = null
                    lastTurn = null
                }
                if (lastEdit != editMode) {
                    view.setEditing(editMode)
                    lastEdit = editMode
                }
                if (lastReduced != reducedMotion) {
                    view.setReducedMotion(reducedMotion)
                    lastReduced = reducedMotion
                }
                if (lastStrength != mouthStrength) {
                    view.setMouthStrength(mouthStrength)
                    lastStrength = mouthStrength
                }
                if (lastSyncOffset != syncOffsetMs) {
                    view.setSyncOffsetMs(syncOffsetMs)
                    lastSyncOffset = syncOffsetMs
                }
                if (lastMode != moriMode || lastMic != isRecording) {
                    view.showState(moriMode, isRecording)
                    lastMode = moriMode
                    lastMic = isRecording
                }
                val desiredTurn = if (isHomeActive && moriMode == MoriMotion.Mode.SPEAKING) activeMoriTurn else null
                if (lastTurn !== desiredTurn) {
                    view.setReply(desiredTurn)
                    lastTurn = desiredTurn
                }
                val expression = Triple(block.moriExpressiveness, block.moriAutoGesture, idlePlay)
                if (lastExpression != expression) {
                    view.setExpression(moriRichness(block.moriExpressiveness), block.moriAutoGesture, idlePlay)
                    lastExpression = expression
                }
                val cue = voiceUi.avatarCue
                if (cue != null && cue.id != lastCueId && (!cue.withSpeech || desiredTurn != null)) {
                    view.express(cue.emotion, cue.gesture, cue.intensity)
                    lastCueId = cue.id
                }
            },
            onRelease = { view ->
                view.dispose()
                if (widgetRef === view) widgetRef = null
            }
        )

        if (!editMode && !voiceUi.sessionState.isActive) {
            if (othersTalk && speakerElsewhere && speaker != null) {
                CardButton("${speaker.defaultName} 대화 종료", Modifier.align(Alignment.TopStart), onStopVoice)
            } else if (!othersTalk) {
                CardButton("브리핑", Modifier.align(Alignment.TopStart), onMorningBriefing)
            }
        }

        val provider = voiceUi.activeProvider
        if (camera != null && !editMode && voiceUi.sessionState.isActive &&
            provider != null && provider != VoiceProvider.LOCAL_GEMMA
        ) {
            MoriCameraOverlay(camera, provider.displayName, cardVisible = isHomeActive)
        }

        if (!editMode && voiceUi.sessionState.isActive) {
            Box(
                Modifier.align(Alignment.TopEnd).size(48.dp).clip(CircleShape).clickable(role = Role.Button) { onStopVoice() }.padding(8.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0xB81B2936)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "대화 즉시 종료", Modifier.size(17.dp), tint = Color.White)
                }
            }
        }
    }
}

/** Small pill with a finger-sized touch area around it. */
@Composable
private fun CardButton(label: String, modifier: Modifier, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick)
        .padding(8.dp),
    contentAlignment = Alignment.TopStart
) {
    Text(
        label, color = Color.White, fontSize = 13.5.sp, lineHeight = 17.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(Color(0xB81B2936)).padding(horizontal = 10.dp, vertical = 5.dp)
    )
}
