package com.personal.foldbento.data

import com.personal.foldbento.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V3101KoreanAppSearchTest {

    @Test
    fun matches_koreanAliasAndChoseongForEnglishApps() {
        assertTrue(KoreanSearchUtil.matches("YouTube", "유튜브", "com.google.android.youtube"))
        assertTrue(KoreanSearchUtil.matches("YouTube", "유투브", "com.google.android.youtube"))
        assertTrue(KoreanSearchUtil.matches("YouTube", "ㅇㅌㅂ", "com.google.android.youtube"))
        assertTrue(KoreanSearchUtil.matches("Instagram", "인스타", "com.instagram.android"))
        assertTrue(KoreanSearchUtil.matches("Instagram", "ㅇㅅㅌ", "com.instagram.android"))
        assertTrue(KoreanSearchUtil.matches("ChatGPT", "챗지피티", "com.openai.chatgpt"))
        assertTrue(KoreanSearchUtil.matches("Chrome", "크롬", "com.android.chrome"))
        assertTrue(KoreanSearchUtil.matches("KakaoTalk", "카톡", "com.kakao.talk"))
        assertTrue(KoreanSearchUtil.matches("KakaoTalk", "ㅋㅌ", "com.kakao.talk"))
        assertTrue(KoreanSearchUtil.matches("유튜브", "youtube"))
        assertFalse(KoreanSearchUtil.matches("Calculator", "유튜브", "com.sec.android.app.popupcalculator"))
    }

    @Test
    fun matches_hangul2BeolsikKeyboardTypoForEnglishApps() {
        assertEquals("youtube", KoreanSearchUtil.hangulToQwerty("ㅛㅐㅕㅅㅕㅠㄷ"))
        assertEquals("chrome", KoreanSearchUtil.hangulToQwerty("초개ㅡㄷ"))
        assertTrue(KoreanSearchUtil.matches("YouTube", "ㅛㅐㅕㅅㅕㅠㄷ"))
        assertTrue(KoreanSearchUtil.matches("YouTube", "ㅛㅐㅕ"))
        assertTrue(KoreanSearchUtil.matches("Chrome", "초개ㅡㄷ"))
    }

    @Test
    fun findBestApp_prefersPrimaryAppForVoiceLaunch() {
        val apps = listOf(
            InstalledApp("com.google.android.apps.youtube.music", "a", "YouTube Music"),
            InstalledApp("com.google.android.apps.youtube.creator", "b", "YouTube Studio"),
            InstalledApp("com.google.android.youtube", "c", "YouTube"),
            InstalledApp("com.kakao.talk", "d", "KakaoTalk")
        )
        assertEquals("YouTube", KoreanSearchUtil.findBestApp(apps, "유튜브")?.label)
        assertEquals("YouTube Music", KoreanSearchUtil.findBestApp(apps, "유튜브 뮤직")?.label)
        assertEquals("KakaoTalk", KoreanSearchUtil.findBestApp(apps, "카톡")?.label)
    }
}
