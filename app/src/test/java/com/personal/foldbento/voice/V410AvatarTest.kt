package com.personal.foldbento.voice

import dev.mori.b4.KoreanVisemeMapper
import dev.mori.b4.MoriEmotion
import dev.mori.b4.MoriGesture
import dev.mori.b4.MoriSpeechPlan
import dev.mori.b4.TtsRangeMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V410AvatarTest {

    private fun units(text: String) = KoreanVisemeMapper.map(text)

    @Test
    fun lipConsonantsCloseTheMouth() {
        assertEquals(listOf(false, true), units("엄마").map { it.closeStart })
        // The coda ㅁ and onset ㅁ of "엄마" are one closure.
        assertFalse(units("엄마")[0].closeEnd)
        assertTrue(units("바보").all { it.closeStart })
        assertEquals(listOf(false, true), units("아빠").map { it.closeStart })
        assertTrue(units("밥")[0].closeEnd)
        assertTrue(units("없다")[0].closeEnd)
        assertTrue(units("우유이리").none { it.closeStart || it.closeEnd })
    }

    @Test
    fun vowelsHaveDistinctShapes() {
        units("우유").forEach { assertTrue(it.round > .9f && it.open < .5f) }
        units("이리").forEach { assertTrue(it.wide > .9f && it.round == 0f) }
        units("아").forEach { assertEquals(1f, it.open) }
        assertTrue(units("사")[0].teeth && !units("나")[0].teeth)
    }

    @Test
    fun pausesNumbersAndLatin() {
        assertEquals(1, units("네... 네").count { it.pause })
        assertTrue(units("...").isEmpty())
        assertEquals("이천이십칠", KoreanVisemeMapper.readNumber("2027"))
        assertEquals("만오천", KoreanVisemeMapper.readNumber("15000"))
        assertEquals("영일공", KoreanVisemeMapper.readNumber("010").replaceFirst('공', '영'))
        assertEquals(units("십오도").size, units("15도").size)
        assertTrue(units("AI").let { it.size == 2 && it.none { u -> u.known } })
    }

    @Test
    fun tagsAreNeverSpoken() {
        val r = AvatarTagParser.parse("[표정:기쁨][동작:끄덕] 반가워요! [표정: 놀람]")
        assertEquals("반가워요!", r.spokenText)
        assertEquals(AvatarExpression(MoriEmotion.HAPPY, MoriGesture.NOD), r.expression)
        assertEquals("좋아요", AvatarTagParser.parse("좋아요 [동작:끄").spokenText)
        assertEquals(MoriGesture.DOUBLE_NOD, AvatarTagParser.parse("[동작: 두 번 끄덕]네").expression?.gesture)
        assertEquals("네", AvatarTagParser.parse("[표정:없는값]네").spokenText)
        val plain = "할 일 [회의] (오후 3시)"
        assertEquals(plain, AvatarTagParser.parse(plain).spokenText)
        assertNull(AvatarTagParser.parse(plain).expression)
    }

    @Test
    fun emotionFallbackHandlesNegation() {
        assertEquals(MoriEmotion.LAUGH, AvatarEmotionEstimator.fromReply("ㅋㅋ 그건 좀 웃기네")?.emotion)
        assertEquals(MoriEmotion.EMPATHY, AvatarEmotionEstimator.fromUser("오늘 너무 힘들었어")?.emotion)
        assertEquals(MoriEmotion.SHY, AvatarEmotionEstimator.fromUser("모리 진짜 예쁘다")?.emotion)
        assertEquals(MoriEmotion.HAPPY, AvatarEmotionEstimator.fromReply("걱정 마세요, 잘 될 거예요")?.emotion)
        assertNull(AvatarEmotionEstimator.fromReply("그건 별로 안 좋아요."))
        assertNull(AvatarEmotionEstimator.fromReply("내일은 비가 옵니다."))
    }

    @Test
    fun personaOnlyForTheAvatar() {
        fun prompt(avatar: Boolean) = VoiceSystemPromptBuilder.build(
            characterName = "모리", scheduleEnabled = false, shareScheduleWithCloud = false,
            webSearchEnabled = false, defaultWeatherRegion = "서울", memoryEnabled = false, avatarPersona = avatar
        )
        assertTrue(prompt(true).contains("하늘색 니트"))
        assertFalse(prompt(false).contains("하늘색 니트"))
        assertEquals("웃음·끄덕", AvatarPersona.describe(AvatarExpression(MoriEmotion.LAUGH, MoriGesture.NOD)))
        assertTrue(AvatarPersona.localClause(null).length < 150)
    }

    @Test
    fun speechPlanIgnoresImplausibleMarks() {
        val pcm = ByteArray(48_000) { i -> if (i % 2 == 1) ((i / 2 % 40) - 20).toByte() else 0 }
        val text = "안녕 모리"
        val good = MoriSpeechPlan.build(text, pcm, listOf(TtsRangeMark(0, 0), TtsRangeMark(3, 11_025)), 22_050)
        assertNotNull(good)
        assertEquals(listOf(0L, 50L), good!!.anchorBins.toList())
        assertEquals(listOf(0, 2), good.anchorUnits.toList())
        val zeros = MoriSpeechPlan.build(text, pcm, listOf(TtsRangeMark(0, 0), TtsRangeMark(3, 0)), 22_050)
        assertEquals(0, zeros!!.anchorBins.size)
        assertNull(MoriSpeechPlan.build("...", pcm, emptyList(), 24_000))
    }

    @Test
    fun avatarIsAFriendButCompanionsKeepTheirOldPrompt() {
        fun prompt(avatar: Boolean) = VoiceSystemPromptBuilder.build(
            characterName = "모리", scheduleEnabled = false, shareScheduleWithCloud = false, webSearchEnabled = false,
            defaultWeatherRegion = "서울", memoryEnabled = false, avatarPersona = avatar, avatarSituation = if (avatar) "상황문" else ""
        )
        val friend = prompt(true)
        assertTrue(friend.contains("친구 '모리'") && friend.contains("상황문"))
        assertTrue(friend.contains("AI 친구라고 솔직히") && friend.contains("카메라가 꺼져 있어"))
        assertFalse(friend.contains("답은 결론부터 2~3문장 이내로"))
        val plain = prompt(false)
        assertTrue(plain.contains("동반자 '모리'") && plain.contains("답은 결론부터 2~3문장 이내로"))
        assertFalse(plain.contains("친구다"))
    }

    @Test
    fun situationDescribesTheGapSinceTheLastTalk() {
        val zone = java.time.ZoneId.of("Asia/Seoul")
        val now = java.time.ZonedDateTime.of(2027, 1, 1, 21, 31, 0, 0, zone).toInstant().toEpochMilli()
        fun gap(minutes: Long?) = AvatarPersona.situation(now, minutes?.let { now - it * 60_000 }, zone)
        assertTrue(gap(null).contains("1월 1일 금요일 오후 9시 31분") && !gap(null).contains("마지막"))
        assertTrue(gap(3).contains("새로 인사하지 않는다"))
        assertTrue(gap(40).contains("40분"))
        assertTrue(gap(185).contains("오늘 3시간 전"))
        assertTrue(gap(23 * 60).contains("어제"))
        assertTrue(gap(5 * 24 * 60).contains("5일"))
    }
}
