package com.personal.foldbento.voice

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.ui.resolveEffectiveMoriVoiceSettings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V440CharacterTest {
    private val block = DashboardBlock(id = "m", foldMode = FoldMode.MAIN, tabId = "t", type = BlockType.MORI_VOICE_CARD, title = "모리 · 음성 대화")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test fun eachCharacterKeepsItsOwnNameToneNoteAndVoice() {
        val mori = block.copy(moriPersonaName = "모모", moriTonePreset = VoiceTonePreset.CHIC_CAT, moriPersonalityNote = "장난꾸러기", moriVoiceOverride = "Leda")
        val first = mori.withCharacter(AvatarCharacter.DOYUN)
        assertEquals("도윤", first.avatarName)
        assertEquals(VoiceTonePreset.WARM_POLITE, first.moriTonePreset)
        assertEquals("", first.moriPersonalityNote)
        assertEquals("도윤 · 음성 대화", first.title)
        val tuned = first.copy(moriTonePreset = VoiceTonePreset.FRIENDLY_CASUAL, moriVoiceOverride = "Orus")
        val back = tuned.withCharacter(AvatarCharacter.MORI)
        assertEquals(mori.copy(moriProfiles = back.moriProfiles), back)
        val again = back.withCharacter(AvatarCharacter.DOYUN)
        assertEquals("Orus", again.moriVoiceOverride)
        assertEquals(VoiceTonePreset.FRIENDLY_CASUAL, again.moriTonePreset)
        assertEquals(again, again.withCharacter(AvatarCharacter.DOYUN))
        assertEquals("내 친구", block.copy(title = "내 친구").withCharacter(AvatarCharacter.DOYUN).title)
    }

    @Test fun theFaceChangesOnEveryTalkWidgetButNowhereElse() {
        val cover = block.copy(id = "c", foldMode = FoldMode.COVER, moriPersonaName = "모모")
        val memo = block.copy(id = "n", type = BlockType.MEMO_CARD, title = "메모")
        val changed = listOf(block, cover, memo).withCharacterEverywhere(AvatarCharacter.DOYUN)
        assertEquals(listOf(AvatarCharacter.DOYUN, AvatarCharacter.DOYUN, AvatarCharacter.MORI), changed.map { it.moriCharacter })
        assertEquals(memo, changed[2])
        assertEquals("모모", changed[1].withCharacter(AvatarCharacter.MORI).avatarName)
    }

    @Test fun savedWidgetsOpenAsMoriAndSurviveARoundTrip() {
        val old = """{"id":"m","foldMode":"MAIN","tabId":"t","type":"MORI_VOICE_CARD","title":"모리","moriPersonaName":"모모"}"""
        val opened = json.decodeFromString<DashboardBlock>(old)
        assertEquals(AvatarCharacter.MORI, opened.moriCharacter)
        assertEquals("모모", opened.avatarName)
        val doyun = opened.withCharacter(AvatarCharacter.DOYUN)
        assertEquals(doyun, json.decodeFromString<DashboardBlock>(json.encodeToString(doyun)))
    }

    @Test fun doyunHasAMaleVoiceUntilTheUserPicksOne() {
        val base = VoiceSettings(geminiVoice = "Leda", openAiVoice = "marin")
        val doyun = block.withCharacter(AvatarCharacter.DOYUN)
        assertEquals("Achird", resolveEffectiveMoriVoiceSettings(base, doyun).activeVoice())
        assertEquals("cedar", resolveEffectiveMoriVoiceSettings(base, doyun.copy(moriProviderOverride = "OPENAI_REALTIME")).activeVoice())
        assertEquals("Orus", resolveEffectiveMoriVoiceSettings(base, doyun.copy(moriVoiceOverride = "Orus")).activeVoice())
        assertEquals("Leda", resolveEffectiveMoriVoiceSettings(base, block).activeVoice())
        AvatarCharacter.entries.forEach { c ->
            VoiceProvider.entries.forEach { p -> c.defaultVoice(p).let { assertTrue(it.isEmpty() || it in p.supportedVoices) } }
        }
        assertEquals(false, VoiceCatalog.gemini.first { it.id == AvatarCharacter.DOYUN.defaultVoice(VoiceProvider.GEMINI_LIVE) }.female)
    }

    @Test fun theAiKnowsItsOwnFace() {
        val mori = AvatarPersona.cloudClause()
        val doyun = AvatarPersona.cloudClause(character = AvatarCharacter.DOYUN)
        assertTrue(mori.contains("하늘색 니트") && !doyun.contains("하늘색 니트") && doyun.contains("흰 티셔츠"))
        assertFalse(doyun.contains("모리"))
        assertTrue(AvatarPersona.localClause(null, AvatarCharacter.DOYUN).length < 150)
        assertEquals(CameraCommands.Intent.Look(CameraFacing.FRONT), CameraCommands.parse("도윤아 나 좀 봐"))
    }

    @Test fun everyCharacterShipsACompleteSetOfPictures() {
        val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        AvatarCharacter.entries.forEach { c ->
            val files = File(assets, c.assets).list().orEmpty().toSet()
            listOf("neutral", "face", "lips").forEach { n -> assertTrue("$c $n", "$n.png" in files || "$n.webp" in files) }
            assertTrue("mood.webp" in files)
            assertEquals(384L * 160 * 4, File(assets, "${c.assets}/mood.f16").length())
        }
    }
}
