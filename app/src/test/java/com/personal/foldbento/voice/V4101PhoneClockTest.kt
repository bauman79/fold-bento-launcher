package com.personal.foldbento.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class V4101PhoneClockTest {
    private val seoul = ZoneId.of("Asia/Seoul")
    private fun at(h: Int, m: Int) = ZonedDateTime.of(2027, 1, 2, h, m, 0, 0, seoul).toInstant().toEpochMilli()

    @Test fun saysTheTimeAsPeopleDo() {
        assertEquals("2027년 1월 2일 토요일 오후 3시 5분", PhoneClock.describe(at(15, 5), seoul))
        assertTrue(PhoneClock.describe(at(0, 10), seoul).endsWith("밤 12시 10분"))
        assertTrue(PhoneClock.describe(at(12, 0), seoul).endsWith("낮 12시 정각"))
        assertTrue(PhoneClock.describe(at(9, 30), seoul).endsWith("오전 9시 30분"))
    }

    @Test fun readsOtherCitiesAndNeverGuessesAnUnknownOne() {
        val ny = JSONObject(PhoneClock.execute("""{"timezone":"America/New_York"}""", at(15, 5), seoul))
        assertEquals("01:05", ny.getString("time_24h"))
        assertEquals("15:05", JSONObject(PhoneClock.execute("{}", at(15, 5), seoul)).getString("time_24h"))
        assertEquals("15:05", JSONObject(PhoneClock.execute("", at(15, 5), seoul)).getString("time_24h"))
        val none = JSONObject(PhoneClock.execute("""{"timezone":"뉴욕"}""", at(15, 5), seoul))
        assertEquals("unknown_timezone", none.getString("status"))
        assertFalse(none.has("time"))
    }

    @Test fun localAiAnswersOnlyPlainQuestionsAboutNow() {
        listOf("지금 몇 시야?", "몇 시야", "모리야 지금 몇 시야?", "지금 시간 알려줘", "시간 좀 알려줘", "지금 몇 시 몇 분이야").forEach {
            assertEquals(it, PhoneClock.Ask.TIME, PhoneClock.asked(it))
        }
        listOf("오늘 며칠이야?", "오늘 무슨 요일이야", "오늘 날짜 알려줘", "도윤아 오늘 몇월 며칠이야?").forEach {
            assertEquals(it, PhoneClock.Ask.DATE, PhoneClock.asked(it))
        }
        listOf("회의 몇 시야?", "뉴욕은 지금 몇 시야?", "내일 무슨 요일이야", "시간", "오늘 시간 돼?", "몇 시에 잘까", "지금 뭐 해", "7시 알람 맞춰줘").forEach {
            assertNull(it, PhoneClock.asked(it))
        }
        assertEquals("지금 오후 3시 5분이야.", PhoneClock.answer(PhoneClock.Ask.TIME, at(15, 5), true, seoul))
        assertEquals("오늘은 2027년 1월 2일 토요일이에요.", PhoneClock.answer(PhoneClock.Ask.DATE, at(15, 5), false, seoul))
    }

    private fun config(clock: Boolean) = VoiceSessionConfig(
        provider = VoiceProvider.GEMINI_LIVE, model = "m", voice = "v", systemInstruction = "s", scheduleToolEnabled = false, phoneToolsEnabled = clock
    )

    @Test fun bothCloudVoicesCanReadTheClock() {
        assertTrue(GeminiLiveClient.buildSetupJson(config(true)).contains(PhoneClock.TOOL_NAME))
        assertTrue(OpenAiRealtimeClient.buildSessionUpdateJson(config(true)).contains(PhoneClock.TOOL_NAME))
        assertFalse(GeminiLiveClient.buildSetupJson(config(false)).contains(PhoneClock.TOOL_NAME))
        assertFalse(OpenAiRealtimeClient.buildSessionUpdateJson(config(false)).contains(PhoneClock.TOOL_NAME))
    }

    private object Audio : VoiceAudioEngine {
        override fun hasRecordPermission() = true
        override fun requestAudioFocus(onFocusLost: () -> Unit) = true
        override fun startMicCapture(sampleRateHz: Int, onPcmChunk: (ByteArray) -> Unit, onAmplitude: (Float) -> Unit) = true
        override fun setMicUploadPaused(paused: Boolean) = Unit
        override fun playPcm24kChunk(pcm16Bytes: ByteArray, onAmplitude: (Float) -> Unit) = Unit
        override fun flushPlayback(reason: String) = Unit
        override fun speakLocalKorean(text: String, onDone: () -> Unit) = onDone()
        override fun stopAll() = Unit
    }

    private object NoCalendar : ScheduleDataSource {
        override fun hasCalendarPermission() = false
        override fun isDeviceLocked() = false
        override fun listVisibleCalendars() = emptyList<DeviceCalendarInfo>()
        override fun queryInstances(startMillis: Long, endMillis: Long, allowedCalendarIds: Set<Long>) =
            Result.success(emptyList<ScheduleInstanceRecord>())
    }

    /** What the AI is told at the start, and what the tool answers minutes later. */
    private fun talk(avatar: Boolean) {
        var now = at(15, 5)
        var prompt = ""
        var sid = 0L
        lateinit var ears: RealtimeVoiceListener
        val answers = mutableListOf<JSONObject>()
        val client = object : RealtimeVoiceClient {
            override fun connect(sessionId: Long, apiKey: String, config: VoiceSessionConfig, listener: RealtimeVoiceListener) {
                sid = sessionId; prompt = config.systemInstruction; ears = listener
                listener.onSessionReady(sessionId)
            }
            override fun sendAudioPcm(pcm16Bytes: ByteArray) = Unit
            override fun sendToolResult(callId: String, toolName: String, payloadJson: String, triggerModelResponse: Boolean) {
                assertTrue("she must answer aloud", triggerModelResponse)
                answers += JSONObject(payloadJson)
            }
            override fun cancelResponse() = Unit
            override fun close() = Unit
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = VoiceSessionController(
            keyStore = InMemoryApiKeyStore().apply { setKey(VoiceProvider.GEMINI_LIVE, "AIzaTestKey1234567890", false) },
            scheduleEngine = ScheduleQueryEngine(NoCalendar), audioEngine = Audio, clientFactory = { client },
            scope = scope, ioDispatcher = Dispatchers.Unconfined, nowMillisProvider = { now }
        )
        assertTrue(controller.toggleSession(VoiceSettings(enabled = true), "모리", avatarPersona = avatar))
        assertTrue(prompt.contains(PhoneClock.describe(at(15, 5))) && prompt.contains(PhoneClock.TOOL_NAME))
        now = at(15, 9)
        ears.onToolCall(sid, "1", PhoneClock.TOOL_NAME, "{}")
        assertEquals(JSONObject(PhoneClock.execute("", at(15, 9))).getString("time_24h"), answers.single().getString("time_24h"))
        controller.stopSession("test_done")
        scope.cancel()
    }

    @Test fun theAvatarReadsTheClockAgainLaterInTheTalk() = talk(avatar = true)

    @Test fun theRobotAndTheCatDoToo() = talk(avatar = false)
}
