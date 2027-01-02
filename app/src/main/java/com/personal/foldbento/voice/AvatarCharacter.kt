package com.personal.foldbento.voice

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import kotlinx.serialization.Serializable

/** A face the talk widget can wear. [assets] is its picture folder; the motion code is shared. */
@Serializable
enum class AvatarCharacter(
    val assets: String,
    val defaultName: String,
    val summaryKr: String,
    /** How the character looks, told to the AI so that it knows its own face. */
    val looks: String,
    val shortLooks: String,
    private val geminiVoice: String,
    private val openAiVoice: String
) {
    /** Her voice follows the common setting, as it always has. */
    MORI(
        "mori_b4", "모리", "긴 검은 머리 · 하늘색 니트",
        "긴 검은 머리에 하늘색 니트를 입고 작은 하트 목걸이를 했다.", "긴 검은 머리, 하늘색 니트.", "", ""
    ),
    DOYUN(
        "doyun_b4", "도윤", "짧은 검은 머리 · 흰 티셔츠",
        "짧은 검은 머리의 남자이고 흰 티셔츠를 입었다.", "짧은 검은 머리의 남자, 흰 티셔츠.", "Achird", "cedar"
    );

    /** The voice used until the user picks one; blank means the common voice setting. */
    fun defaultVoice(provider: VoiceProvider): String = when (provider) {
        VoiceProvider.GEMINI_LIVE -> geminiVoice
        VoiceProvider.OPENAI_REALTIME -> openAiVoice
        VoiceProvider.LOCAL_GEMMA -> ""
    }
}

/** What the user set for one character, kept while another one is on the widget. */
@Serializable
data class AvatarProfile(
    val name: String,
    val tone: VoiceTonePreset = VoiceTonePreset.WARM_POLITE,
    val note: String = "",
    val voice: String = ""
)

/** The name to show and say; never blank. */
val DashboardBlock.avatarName: String
    get() = moriPersonaName.trim().ifBlank { moriCharacter.defaultName }

/** Puts [next] on the widget and brings back its own name, tone, note and voice. */
fun DashboardBlock.withCharacter(next: AvatarCharacter): DashboardBlock {
    if (next == moriCharacter) return this
    val current = AvatarProfile(avatarName, moriTonePreset, moriPersonalityNote, moriVoiceOverride)
    val profile = moriProfiles[next] ?: AvatarProfile(next.defaultName)
    return copy(
        moriCharacter = next,
        moriProfiles = moriProfiles + (moriCharacter to current) - next,
        moriPersonaName = profile.name,
        moriTonePreset = profile.tone,
        moriPersonalityNote = profile.note,
        moriVoiceOverride = profile.voice,
        title = if (title == "${moriCharacter.defaultName} · 음성 대화") "${next.defaultName} · 음성 대화" else title
    )
}

/**
 * One friend lives in the phone: folded, unfolded and simple screens have separate widgets,
 * so a new face goes to all of them. Otherwise one voice would speak through two faces.
 */
fun List<DashboardBlock>.withCharacterEverywhere(next: AvatarCharacter): List<DashboardBlock> =
    map { if (it.type == BlockType.MORI_VOICE_CARD) it.withCharacter(next) else it }
