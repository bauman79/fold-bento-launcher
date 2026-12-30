package com.personal.foldbento

import com.personal.foldbento.voice.FreeOnlineWebSearch
import com.personal.foldbento.voice.LocalIntentRouter
import com.personal.foldbento.voice.LocalModelStorage
import com.personal.foldbento.voice.LocalRoutedIntent
import com.personal.foldbento.voice.VoiceProvider
import com.personal.foldbento.voice.VoiceSettings
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V370LocalGemmaTest {

    @Test
    fun localIntentRouter_routesDeviceCalendarWeatherAndOnlineSearchCleanly() {
        val todoIntent = LocalIntentRouter.route("할일에 세금계산서 발행 추가해줘")
        assertTrue(todoIntent is LocalRoutedIntent.DeviceControl)
        assertTrue((todoIntent as LocalRoutedIntent.DeviceControl).argsJson.contains("add_todo"))

        val timerIntent = LocalIntentRouter.route("15분 타이머")
        assertTrue(timerIntent is LocalRoutedIntent.DeviceControl)
        assertTrue((timerIntent as LocalRoutedIntent.DeviceControl).argsJson.contains("\"duration_minutes\":15"))

        val alarmIntent = LocalIntentRouter.route("오후 7시 30분 알람")
        assertTrue(alarmIntent is LocalRoutedIntent.DeviceControl)
        assertTrue((alarmIntent as LocalRoutedIntent.DeviceControl).argsJson.contains("\"hour\":19"))
        assertTrue(alarmIntent.argsJson.contains("\"minute\":30"))

        val darkIntent = LocalIntentRouter.route("다크모드로 바꿔줘")
        assertTrue(darkIntent is LocalRoutedIntent.DeviceControl)
        assertTrue((darkIntent as LocalRoutedIntent.DeviceControl).argsJson.contains("dark"))

        val schedIntent = LocalIntentRouter.route("내일 일정 알려줘")
        assertTrue(schedIntent is LocalRoutedIntent.ScheduleQuery)
        assertEquals("tomorrow", (schedIntent as LocalRoutedIntent.ScheduleQuery).day)

        val weatherIntent = LocalIntentRouter.route("오늘 날씨 어때?")
        assertTrue(weatherIntent is LocalRoutedIntent.WeatherQuery)

        val nearbyIntent = LocalIntentRouter.route("여기 근처 맛집 추천해줘")
        assertTrue(nearbyIntent is LocalRoutedIntent.NearbyPlaces)

        val searchIntent = LocalIntentRouter.route("양자컴퓨터가 뭐야?")
        assertTrue(searchIntent is LocalRoutedIntent.OnlineSearch)
    }

    @Test
    fun freeOnlineWebSearch_parsesDuckDuckGoAndWikipediaJson() {
        val ddgRaw = """
            {"Heading":"Gemma","AbstractText":"Gemma is a family of lightweight open models built by Google.","AbstractURL":"https://ai.google.dev/gemma"}
        """.trimIndent()
        val (ddgText, ddgSources) = FreeOnlineWebSearch.parseDuckDuckGoJson(ddgRaw)
        assertTrue(ddgText.contains("lightweight open models"))
        assertEquals(1, ddgSources.size)

        val wikiRaw = """
            {"title":"서울특별시","extract":"서울특별시는 대한민국의 수도이다.","content_urls":{"mobile":{"page":"https://ko.m.wikipedia.org/wiki/서울특별시"}}}
        """.trimIndent()
        val (wikiText, wikiSource) = FreeOnlineWebSearch.parseWikipediaSummaryJson(wikiRaw)
        assertTrue(wikiText.contains("대한민국의 수도"))
        assertEquals("위키백과 · 서울특별시", wikiSource?.title)
    }

    @Test
    fun localModelStorage_validatesExtensionAndSizeAndFormatsSize() {
        assertFalse(LocalModelStorage.validateModelFile("").isValid)
        assertEquals("2.50 GB", LocalModelStorage.formatSize((2.5 * 1024 * 1024 * 1024).toLong()))

        val tmpBad = File.createTempFile("bad_model", ".txt")
        tmpBad.writeText("hello")
        try {
            assertFalse(LocalModelStorage.validateModelFile(tmpBad.absolutePath).isValid)
        } finally {
            tmpBad.delete()
        }

        val tmpSmall = File.createTempFile("small_model", ".task")
        tmpSmall.writeBytes(ByteArray(1024))
        try {
            assertFalse(LocalModelStorage.validateModelFile(tmpSmall.absolutePath).isValid)
        } finally {
            tmpSmall.delete()
        }
    }

    @Test
    fun voiceSettings_localGemmaActiveModelAndVoiceDefaults() {
        val s = VoiceSettings(
            enabled = true,
            provider = VoiceProvider.LOCAL_GEMMA,
            localModelName = "gemma-3n-E2B-it-int4.task"
        )
        assertTrue(s.provider.isLocalOnDevice)
        assertEquals("gemma-3n-E2B-it-int4.task", s.activeModel())
        assertEquals("기기 한국어 TTS", s.activeVoice())
    }

    @Test
    fun localWeatherAndPromptClamp_preventsTokenOverflowAndHandlesTomorrow() {
        val w = LocalIntentRouter.route("내일 날씨 어때?")
        assertTrue(w is LocalRoutedIntent.WeatherQuery)
        assertEquals("tomorrow", (w as LocalRoutedIntent.WeatherQuery).day)

        val fakeWeatherJson = """{"status":"ok","region":"서울","daily_min_c":-2,"daily_max_c":6,"umbrella_recommended":false,"hourly_forecast":[{"condition":"맑음"}]}"""
        val summary = com.personal.foldbento.voice.formatCompactWeatherSummaryKr(fakeWeatherJson, "tomorrow")
        assertTrue(summary.contains("서울 내일 날씨"))
        assertTrue(summary.contains("-2도"))
        assertTrue(summary.contains("6도"))

        val hugePrompt = "가".repeat(2000)
        val clamped = com.personal.foldbento.voice.clampPromptForLocalLlm(hugePrompt, 480)
        assertTrue(clamped.length <= 480)
    }

    @Test
    fun localSttRetryPolicy_retriesBusyAndEarlyNoMatchThenStopsAtTimeout() {
        assertEquals(450L, com.personal.foldbento.voice.computeLocalSttRetryDelayMs(8, 0, 200L, 15_000L))
        assertEquals(350L, com.personal.foldbento.voice.computeLocalSttRetryDelayMs(7, 0, 3_000L, 15_000L))
        assertEquals(null, com.personal.foldbento.voice.computeLocalSttRetryDelayMs(7, 0, 14_500L, 15_000L))
        assertEquals(null, com.personal.foldbento.voice.computeLocalSttRetryDelayMs(7, 3, 2_000L, 15_000L))
    }

    @Test
    fun googleNewsRssParser_extractsKoreanHeadlinesAndFormatsSummary() {
        val sampleXml = """
            <rss><channel>
              <item>
                <title>한국 AI 반도체 수출 사상 최대 - 연합뉴스</title>
                <link>https://news.google.com/rss/articles/1</link>
                <source url="https://yna.co.kr">연합뉴스</source>
              </item>
              <item>
                <title><![CDATA[서울 겨울철 대중교통 증편 안내 - 한겨레]]></title>
                <link>https://news.google.com/rss/articles/2</link>
                <source url="https://hani.co.kr">한겨레</source>
              </item>
            </channel></rss>
        """.trimIndent()
        val parsed = FreeOnlineWebSearch.parseGoogleNewsRssXml(sampleXml)
        assertEquals(2, parsed.size)
        assertEquals("한국 AI 반도체 수출 사상 최대", parsed[0].title)
        assertEquals("연합뉴스", parsed[0].subtitle)
        val summary = FreeOnlineWebSearch.formatCompactNewsSummaryKr(parsed, "")
        assertTrue(summary.contains("오늘 주요 뉴스입니다."))
        assertTrue(summary.contains("연합뉴스"))
    }

    @Test
    fun localIntentRouter_extractsSpokenWeatherLocationOrUsesCurrentGps() {
        val busan = LocalIntentRouter.route("부산 내일 날씨 어때?") as LocalRoutedIntent.WeatherQuery
        assertEquals("부산", busan.region)
        assertEquals("tomorrow", busan.day)

        val jeju = LocalIntentRouter.route("제주도 모레 비 와?") as LocalRoutedIntent.WeatherQuery
        assertEquals("제주도", jeju.region)
        assertEquals("day_after_tomorrow", jeju.day)

        val here = LocalIntentRouter.route("여기 오늘 날씨 알려줘") as LocalRoutedIntent.WeatherQuery
        assertEquals("current", here.region)

        val implicit = LocalIntentRouter.route("내일 날씨 어때?") as LocalRoutedIntent.WeatherQuery
        assertEquals(null, implicit.region)
        assertEquals("tomorrow", implicit.day)
    }
}
