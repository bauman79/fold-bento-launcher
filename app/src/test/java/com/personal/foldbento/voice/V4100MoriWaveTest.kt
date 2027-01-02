package com.personal.foldbento.voice

import dev.mori.b4.MoriEmotion
import dev.mori.b4.MoriGesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V4100MoriWaveTest {
    @Test fun greetingsAreAnsweredWithAWave() {
        listOf("안녕", "모리야 안녕!", "반가워", "잘 자", "나 다녀올게").forEach {
            assertEquals(it, MoriGesture.WAVE, AvatarEmotionEstimator.fromUser(it)?.gesture)
        }
        assertEquals(MoriGesture.WAVE, AvatarEmotionEstimator.fromReply("안녕! 오늘 어땠어?")?.gesture)
        assertEquals(MoriGesture.WAVE, AvatarTagParser.parse("[표정:기쁨][동작:손흔들기] 어서 와").expression?.gesture)
    }

    @Test fun feelingsComeBeforeTheGreeting() {
        assertEquals(MoriEmotion.EMPATHY, AvatarEmotionEstimator.fromUser("안녕, 오늘 너무 힘들었어")?.emotion)
        assertEquals(MoriGesture.NOD, AvatarEmotionEstimator.fromUser("고마워")?.gesture)
        assertEquals(MoriGesture.NOD, AvatarEmotionEstimator.fromReply("좋은 생각이야")?.gesture)
    }

    @Test fun onlyMoriKnowsThatSheCanWave() {
        assertTrue(AvatarPersona.cloudClause(character = AvatarCharacter.MORI).contains("잠깐 흔들어"))
        assertFalse(AvatarPersona.cloudClause(character = AvatarCharacter.DOYUN).contains("흔들어"))
    }
}
