package com.personal.foldbento.voice

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.ui.resolveEffectiveMoriVoiceSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V3100PersonaRoutingTest {

    @Test
    fun resolveEffectiveMoriVoiceSettings_inheritsBaseWhenOverrideBlank() {
        val base = VoiceSettings(
            enabled = true,
            provider = VoiceProvider.LOCAL_GEMMA,
            geminiVoice = "Kore",
            openAiVoice = "alloy"
        )
        val block = DashboardBlock(
            id = "m1",
            foldMode = FoldMode.COVER,
            tabId = "home",
            column = 0,
            order = 0,
            widthSpan = 1,
            type = BlockType.MORI_VOICE_CARD,
            title = "모리"
        )
        val eff = resolveEffectiveMoriVoiceSettings(base, block)
        assertEquals(VoiceProvider.LOCAL_GEMMA, eff.provider)
        assertEquals("Kore", eff.geminiVoice)
    }

    @Test
    fun resolveEffectiveMoriVoiceSettings_overridesOnlineProviderAndVoiceIndependently() {
        val base = VoiceSettings(
            enabled = true,
            provider = VoiceProvider.LOCAL_GEMMA,
            geminiVoice = "Kore",
            openAiVoice = "alloy"
        )
        val moriOnline = DashboardBlock(
            id = "m2",
            foldMode = FoldMode.MAIN,
            tabId = "home",
            column = 0,
            order = 0,
            widthSpan = 1,
            type = BlockType.MORI_VOICE_CARD,
            title = "모리",
            moriProviderOverride = "GEMINI_LIVE",
            moriVoiceOverride = "Aoede"
        )
        val eff = resolveEffectiveMoriVoiceSettings(base, moriOnline)
        assertEquals(VoiceProvider.GEMINI_LIVE, eff.provider)
        assertEquals("Aoede", eff.geminiVoice)
        // Base remains untouched for robot/cats
        assertEquals(VoiceProvider.LOCAL_GEMMA, base.provider)
    }

    @Test
    fun systemPromptBuilder_injectsPersonaNameToneAndPersonality() {
        val prompt = VoiceSystemPromptBuilder.build(
            characterName = "수진",
            scheduleEnabled = false,
            shareScheduleWithCloud = false,
            webSearchEnabled = false,
            defaultWeatherRegion = "서울",
            memoryEnabled = false,
            tonePreset = VoiceTonePreset.FRIENDLY_CASUAL,
            personalityNote = "오랜 친구처럼 편하게 농담하고 공감해 줘"
        )
        assertTrue(prompt.contains("'수진'"))
        assertTrue(prompt.contains("반말"))
        assertTrue(prompt.contains("오랜 친구처럼 편하게 농담하고 공감해 줘"))
    }
}
