package com.personal.foldbento.voice

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import kotlinx.serialization.Serializable

/** A face the talk widget can wear. [assets] is its picture folder; the motion code is shared. */
@Serializable
enum class AvatarCharacter(
    val assets: String,
    val defaultName: String,
    val summaryKr: String,
    /** What the character knows itself to be. */
    val self: String,
    /** How the character looks, told to the AI so that it knows its own face. */
    val looks: String,
    val shortLooks: String,
    val male: Boolean,
    private val geminiVoice: String,
    private val openAiVoice: String
) {
    /** Her voice follows the common setting, as it always has. */
    MORI(
        "mori_b4", "모리", "20대 여성 · 긴 검은 머리",
        "20대 여성",
        "긴 검은 머리에 하늘색 니트를 입고 작은 하트 목걸이를 했다.", "긴 검은 머리, 하늘색 니트.", false, "", ""
    ),
    DOYUN(
        "doyun_b4", "도윤", "20대 남성 · 짧은 검은 머리",
        "20대 남성",
        "짧은 검은 머리에 흰 티셔츠를 입었다.", "짧은 검은 머리, 흰 티셔츠.", true, "Achird", "cedar"
    );

    /** Only Mori has a photograph of her hand. */
    val hands: String
        get() = if (this == MORI) "손은 인사할 때만 잠깐 흔들어 보이고," else "손은 화면에 보이지 않고"

    /** The voice used until the user picks one; blank means the common voice setting. */
    fun defaultVoice(provider: VoiceProvider): String = when (provider) {
        VoiceProvider.GEMINI_LIVE -> geminiVoice
        VoiceProvider.OPENAI_REALTIME -> openAiVoice
        VoiceProvider.LOCAL_GEMMA -> ""
    }
}

/** What the user set for one character. The same on every widget that shows it. */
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

private val DashboardBlock.profile: AvatarProfile
    get() = AvatarProfile(avatarName, moriTonePreset, moriPersonalityNote, moriVoiceOverride)

private fun DashboardBlock.withProfile(p: AvatarProfile): DashboardBlock =
    copy(moriPersonaName = p.name, moriTonePreset = p.tone, moriPersonalityNote = p.note, moriVoiceOverride = p.voice)

/** Puts [next] on the widget and brings back its own name, tone, note and voice. */
fun DashboardBlock.withCharacter(next: AvatarCharacter): DashboardBlock {
    if (next == moriCharacter) return this
    val stored = moriProfiles[next] ?: AvatarProfile(next.defaultName)
    return copy(
        moriCharacter = next,
        moriProfiles = moriProfiles + (moriCharacter to profile) - next,
        title = if (title == "${moriCharacter.defaultName} · 음성 대화") "${next.defaultName} · 음성 대화" else title
    ).withProfile(stored)
}

/**
 * Replaces one widget and keeps every character the same person everywhere: a new name, tone, note or voice
 * reaches all widgets with that face, and a widget that takes up a face gets the settings already in use.
 */
fun List<DashboardBlock>.withAvatarUpdate(updated: DashboardBlock): List<DashboardBlock> {
    val before = firstOrNull { it.id == updated.id }
    if (before == null || updated.type != BlockType.MORI_VOICE_CARD) return map { if (it.id == updated.id) updated else it }
    val others = filter { it.type == BlockType.MORI_VOICE_CARD && it.id != updated.id }
    val mine = if (before.moriCharacter == updated.moriCharacter) updated else {
        val known = others.firstOrNull { it.moriCharacter == updated.moriCharacter }
        if (known == null) updated else updated.withProfile(known.profile)
    }
    // While a name is being typed it may be empty; the other widgets then show the default name.
    val spread = before.moriCharacter != mine.moriCharacter || before.profile != mine.profile
    return map { b ->
        when {
            b.id == mine.id -> mine
            !spread || b.type != BlockType.MORI_VOICE_CARD -> b
            b.moriCharacter == mine.moriCharacter -> b.withProfile(mine.profile)
            else -> b.copy(moriProfiles = b.moriProfiles + (mine.moriCharacter to mine.profile))
        }
    }
}

/** What is set for [character], also when only another talk widget remembers it. Null without any talk widget. */
fun List<DashboardBlock>.avatarProfile(character: AvatarCharacter): AvatarProfile? {
    val cards = filter { it.type == BlockType.MORI_VOICE_CARD }
    if (cards.isEmpty()) return null
    return cards.firstOrNull { it.moriCharacter == character }?.profile
        ?: cards.firstNotNullOfOrNull { it.moriProfiles[character] } ?: AvatarProfile(character.defaultName)
}

/** Sets [profile] for [character] on every widget that shows or remembers it. */
fun List<DashboardBlock>.withAvatarProfile(character: AvatarCharacter, profile: AvatarProfile): List<DashboardBlock> = map { b ->
    when {
        b.type != BlockType.MORI_VOICE_CARD -> b
        b.moriCharacter == character -> b.withProfile(profile)
        else -> b.copy(moriProfiles = b.moriProfiles + (character to profile))
    }
}

/** A second talk widget on the same screen starts as the character that is not there yet. */
fun List<DashboardBlock>.characterForNewWidget(foldMode: FoldMode): AvatarCharacter {
    val cards = filter { it.type == BlockType.MORI_VOICE_CARD }
    val here = cards.filter { it.foldMode == foldMode }.map { it.moriCharacter }
    return if (here.isEmpty()) cards.firstOrNull()?.moriCharacter ?: AvatarCharacter.MORI
    else AvatarCharacter.entries.firstOrNull { it !in here } ?: here.first()
}

/** Gives a new talk widget its face together with the settings that face already has. */
fun List<DashboardBlock>.dressed(created: DashboardBlock, character: AvatarCharacter): DashboardBlock {
    val cards = filter { it.type == BlockType.MORI_VOICE_CARD }
    val dressed = created.copy(moriProfiles = cards.firstOrNull()?.moriProfiles.orEmpty() - AvatarCharacter.MORI).withCharacter(character)
    val profile = cards.firstOrNull { it.moriCharacter == character }?.profile ?: cards.firstNotNullOfOrNull { it.moriProfiles[character] }
    return if (profile == null) dressed else dressed.withProfile(profile)
}

/** Undo moves widgets back without touching what was written or chosen in them since. */
fun restoreLayout(previous: List<DashboardBlock>, now: List<DashboardBlock>): List<DashboardBlock> {
    val current = now.associateBy { it.id }
    return previous.map { old ->
        current[old.id]?.copy(foldMode = old.foldMode, tabId = old.tabId, column = old.column, order = old.order, widthSpan = old.widthSpan) ?: old
    }
}
