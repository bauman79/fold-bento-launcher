package com.personal.foldbento.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class VoiceV290FeaturesTest {

    // ===== 1. PcmPlaybackPump: Jitter Pre-Buffer, Odd-Byte Framing, Partial Writes, Barge-In, Drain =====

    private class FakePcmSink(
        private val maxWritePerCall: Int = 512,
        private val underrunsToReport: Int = 0
    ) : PcmAudioSink {
        val writtenBytes = mutableListOf<Byte>()
        val writeCalls = AtomicInteger(0)
        val flushed = AtomicBoolean(false)
        private var currentUnderruns = 0

        override fun startIfNeeded(): Boolean = true

        override fun writeBlocking(data: ByteArray, offset: Int, length: Int): Int {
            writeCalls.incrementAndGet()
            val n = minOf(length, maxWritePerCall)
            synchronized(writtenBytes) {
                for (i in 0 until n) writtenBytes.add(data[offset + i])
            }
            currentUnderruns = underrunsToReport
            return n
        }

        override fun pauseAndFlush() {
            flushed.set(true)
        }

        override fun getUnderrunCount(): Int = currentUnderruns

        override fun release() = Unit

        fun snapshotBytes(): ByteArray = synchronized(writtenBytes) { writtenBytes.toByteArray() }
    }

    @Test
    fun pcmPlaybackPump_handlesOddByteCarryOver_partialWrites_andShortTurnDrain() {
        val sink = FakePcmSink(maxWritePerCall = 64)
        var capturedMetrics: VoiceAudioTurnMetrics? = null
        val drainLatch = CountDownLatch(1)

        val pump = PcmPlaybackPump(
            sink = sink,
            preBufferMs = 100,
            sampleRateHz = 24_000,
            gainProvider = { 1.0f },
            tailDrainMs = 10L
        )
        pump.start()

        // Enqueue 101 bytes + 99 bytes = 200 bytes (shorter than 100ms pre-buffer!)
        val chunk1 = ByteArray(101) { (it % 120).toByte() }
        val chunk2 = ByteArray(99) { ((it + 101) % 120).toByte() }
        pump.enqueueChunk(chunk1) {}
        pump.enqueueChunk(chunk2) {}
        pump.markTurnComplete { metrics ->
            capturedMetrics = metrics
            drainLatch.countDown()
        }

        assertTrue("Short reply should flush & invoke drain callback", drainLatch.await(3, TimeUnit.SECONDS))
        val out = sink.snapshotBytes()
        assertEquals("Exact 200 aligned PCM16 bytes must be written with odd-byte carry-over", 200, out.size)
        assertTrue("Partial write loop must issue multiple sink writes", sink.writeCalls.get() >= 4)
        assertNotNull("Metrics must be recorded on turn drain", capturedMetrics)
        assertEquals(200L, capturedMetrics!!.bytesWritten)
        assertTrue("Partial write counter must track partial sink writes", capturedMetrics!!.partialWriteCount >= 1)
        assertEquals(0, capturedMetrics!!.underrunDelta)
        pump.shutdown()
    }

    @Test
    fun pcmPlaybackPump_bargeInCancelsOldTurnWithoutWipingNewTurn() {
        val sink = FakePcmSink(maxWritePerCall = 128)
        val pump = PcmPlaybackPump(
            sink = sink,
            preBufferMs = 40,
            sampleRateHz = 24_000,
            gainProvider = { 1.0f },
            tailDrainMs = 10L
        )
        pump.start()

        pump.enqueueChunk(ByteArray(400) { 1 }) {}
        pump.cancelCurrentTurn("barge_in")

        val latch2 = CountDownLatch(1)
        pump.enqueueChunk(ByteArray(256) { 7 }) {}
        pump.markTurnComplete { latch2.countDown() }

        assertTrue(latch2.await(3, TimeUnit.SECONDS))
        assertTrue(sink.flushed.get())
        val bytes = sink.snapshotBytes()
        assertTrue("Turn 2 payload (256 bytes of 7) must play cleanly after cancel", bytes.count { it == 7.toByte() } >= 256)
        pump.shutdown()
    }

    // ===== 2. WeatherQueryEngine: Hourly Rain/Wind, Permission Guard, Follow-Up Memory =====

    private class FakeWeatherSource(
        var locationAllowed: Boolean = false,
        var currentLocationCity: String? = null
    ) : WeatherDataSource {
        override fun hasCoarseLocationPermission(): Boolean = locationAllowed
        override fun resolveCurrentCoarseCityName(): String? = if (locationAllowed) currentLocationCity else null

        override fun fetchDetailedForecast(regionQuery: String): Result<DetailedWeatherForecast> {
            val city = when {
                regionQuery.contains("삼척") -> "삼척"
                regionQuery.contains("서울") -> "서울"
                else -> return Result.failure(IllegalArgumentException("unknown city"))
            }
            val forecast = DetailedWeatherForecast(
                regionName = city,
                timezoneId = "Asia/Seoul",
                observedAtIso = "2026-12-29 07:30 KST",
                currentTempC = 5,
                currentConditionKr = "약한 비",
                currentWindKmh = 14.0,
                currentHumidityPct = 78,
                hourly = listOf(
                    HourlyWeatherPoint("2026-12-29", 15, 6, 80, 3.2, 18.0, 61, "약한 비"),
                    HourlyWeatherPoint("2026-12-30", 10, 2, 15, 0.0, 9.0, 1, "대체로 맑음")
                ),
                daily = listOf(
                    DailyWeatherSummary("2026-12-29", 8, 1, 80, 61, "약한 비"),
                    DailyWeatherSummary("2026-12-30", 6, -2, 15, 1, "대체로 맑음")
                )
            )
            return Result.success(forecast)
        }
    }

    @Test
    fun weatherQueryEngine_checksHourlyRainWind_handlesPermissionMissing_andRemembersFollowUp() {
        val nowMs = Instant.parse("2026-12-29T00:00:00Z").toEpochMilli() // 09:00 KST on 2026-12-29
        val source = FakeWeatherSource(locationAllowed = false)
        val engine = WeatherQueryEngine(source, nowMillisProvider = { nowMs }, kstZone = ZoneId.of("Asia/Seoul"))
        val settings = VoiceSettings(defaultWeatherRegion = "서울")

        // 1. "여기" without location permission -> clear Korean guidance, NO fake guess!
        val noPerm = engine.executeToolCall(WeatherQueryArgs(location = "여기"), settings)
        assertEquals("location_permission_needed", noPerm.status)
        assertTrue(noPerm.payloadJson.contains("위치 권한"))

        // 2. Explicit region "삼척" today at 15:00 -> hourly rain + precip prob + wind + Open-Meteo grounding!
        val samcheok = engine.executeToolCall(WeatherQueryArgs(location = "삼척", day = "today", targetHour = 15), settings)
        assertEquals("ok", samcheok.status)
        assertTrue(samcheok.payloadJson.contains("삼척"))
        assertTrue(samcheok.payloadJson.contains("80"))
        assertTrue(samcheok.payloadJson.contains("18"))
        assertNotNull(samcheok.grounding)
        assertTrue(samcheok.grounding!!.headerLabel.contains("삼척"))

        // 3. Follow-up "그럼 내일은?" without repeating region -> remembers "삼척"!
        val followUp = engine.executeToolCall(WeatherQueryArgs(day = "tomorrow"), settings)
        assertEquals("ok", followUp.status)
        assertTrue(followUp.payloadJson.contains("삼척"))
        assertTrue(followUp.payloadJson.contains("2026-12-30"))

        // 4. Reset session memory -> falls back to defaultWeatherRegion ("서울")
        engine.resetSessionMemory()
        val afterReset = engine.executeToolCall(WeatherQueryArgs(day = "today"), settings)
        assertEquals("ok", afterReset.status)
        assertTrue(afterReset.payloadJson.contains("서울"))
    }

    // ===== 3. Gemini Live Google Search Setup + Grounding Metadata + OpenAI Responses Search =====

    @Test
    fun geminiSetupJson_togglesGoogleSearchCleanly_andParsesGroundingMetadata() {
        val offConfig = VoiceSessionConfig(
            provider = VoiceProvider.GEMINI_LIVE,
            model = "gemini-live-1",
            voice = "Kore",
            systemInstruction = "sys",
            scheduleToolEnabled = false,
            weatherToolEnabled = true,
            webSearchEnabled = false,
            memoryToolEnabled = true
        )
        val offJson = GeminiLiveClient.buildSetupJson(offConfig)
        assertFalse("googleSearch must NOT be sent when webSearchEnabled=false", offJson.contains("googleSearch"))
        assertTrue("get_weather & manage_memory must still be declared", offJson.contains("get_weather") && offJson.contains("manage_memory"))

        val onConfig = offConfig.copy(webSearchEnabled = true, scheduleToolEnabled = true)
        val onJson = GeminiLiveClient.buildSetupJson(onConfig)
        assertTrue("googleSearch must be included when webSearchEnabled=true", onJson.contains("\"googleSearch\""))
        assertTrue("functionDeclarations must coexist with googleSearch", onJson.contains("\"functionDeclarations\""))
        assertTrue("get_schedule must be included when scheduleToolEnabled=true", onJson.contains("get_schedule"))

        // Verify groundingMetadata parsing via companion dispatcher
        val samplePayload = """
            {
              "serverContent": {
                "groundingMetadata": {
                  "webSearchQueries": ["삼성전자 오늘 주가"],
                  "searchEntryPoint": { "renderedContent": "<div>Google Search</div>" },
                  "groundingChunks": [
                    { "web": { "uri": "https://finance.naver.com/item/main.naver?code=005930", "title": "네이버 증권 삼성전자" } }
                  ]
                }
              }
            }
        """.trimIndent()
        var receivedGrounding: VoiceGroundingInfo? = null
        GeminiLiveClient.dispatchServerMessage(1L, samplePayload, object : RealtimeVoiceListener {
            override fun onSessionReady(sessionId: Long) = Unit
            override fun onAudioDelta(sessionId: Long, pcm24kBytes: ByteArray) = Unit
            override fun onUserTranscript(sessionId: Long, text: String) = Unit
            override fun onAssistantTranscriptDelta(sessionId: Long, delta: String) = Unit
            override fun onGroundingMetadata(sessionId: Long, grounding: VoiceGroundingInfo) { receivedGrounding = grounding }
            override fun onAssistantTurnComplete(sessionId: Long) = Unit
            override fun onUserBargeIn(sessionId: Long) = Unit
            override fun onToolCall(sessionId: Long, callId: String, toolName: String, argumentsJson: String) = Unit
            override fun onError(sessionId: Long, status: VoiceConnectionStatus, messageKr: String) = Unit
            override fun onClosed(sessionId: Long) = Unit
        })
        assertNotNull(receivedGrounding)
        assertEquals(listOf("삼성전자 오늘 주가"), receivedGrounding!!.searchQueries)
        assertEquals(1, receivedGrounding!!.sources.size)
        assertEquals("네이버 증권 삼성전자", receivedGrounding!!.sources.first().title)
        assertTrue(receivedGrounding!!.googleSearchEntryPointHtml.contains("Google Search"))
    }

    @Test
    fun openAiResponsesApi_parsesSummaryAndUrlCitations() {
        val sample = """
            {
              "output": [
                {
                  "type": "message",
                  "content": [
                    {
                      "type": "output_text",
                      "text": "오늘 기준 주요 뉴스 요약입니다.",
                      "annotations": [
                        {
                          "type": "url_citation",
                          "url": "https://www.yna.co.kr/view/AKR123",
                          "title": "연합뉴스 속보"
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsed = OpenAiWebSearchRunner.parseResponsesApiResult(sample, "오늘 뉴스")
        assertEquals("ok", parsed.status)
        assertTrue(parsed.summaryText.contains("주요 뉴스"))
        assertNotNull(parsed.grounding)
        assertEquals(1, parsed.grounding!!.sources.size)
        assertEquals("연합뉴스 속보", parsed.grounding!!.sources.first().title)
    }

    // ===== 4. 30-Day On-Device Conversation Memory (Auto-Expiry, Redaction, Settings & Voice Deletion) =====

    @Test
    fun conversationMemoryStore_enforces30DayExpiry_redactsSecrets_andDeletesViaSettingsOrVoice() {
        val store = InMemoryConversationMemoryStore()

        val oldMs = Instant.parse("2026-11-20T07:00:00Z").toEpochMilli() // 39 days old -> MUST expire
        val recentMs = Instant.parse("2026-12-27T07:00:00Z").toEpochMilli() // 2 days old -> kept
        val nowMs = Instant.parse("2026-12-29T07:00:00Z").toEpochMilli()

        store.recordTurn("오래된 대화", "39일 전 답변", nowMillis = oldMs)
        store.recordTurn("내 이름은 바우만이고 키는 sk-secret1234567890abcdef 이야", "알겠어요 바우만님", nowMillis = recentMs)

        val valid = store.listValidMemories(nowMillis = nowMs)
        assertEquals(1, valid.size)

        val promptBlock = store.buildPromptContext(nowMillis = nowMs)
        assertTrue("Fresh memory must be injected into system prompt", promptBlock.contains("바우만"))
        assertFalse("Expired >30-day memory must NOT appear", promptBlock.contains("오래된 대화"))
        assertFalse("Secrets must be scrubbed from memory", promptBlock.contains("sk-secret1234567890abcdef"))

        // Voice clear_recent(1) removes last turn
        assertEquals(1, store.clearRecent(1, nowMillis = nowMs))
        assertEquals(0, store.listValidMemories(nowMillis = nowMs).size)

        // Settings clearAll removes all turns
        store.recordTurn("메모 1", "응답 1", nowMillis = nowMs)
        store.recordTurn("메모 2", "응답 2", nowMillis = nowMs)
        assertEquals(2, store.listValidMemories(nowMillis = nowMs).size)
        assertEquals(2, store.clearAll())
        assertEquals(0, store.listValidMemories(nowMillis = nowMs).size)
    }

    @Test
    fun voiceController_voiceMemoryClearTool_andSettingsClear_workCleanly() {
        val memoryStore = InMemoryConversationMemoryStore()
        memoryStore.recordTurn("좋아하는 커피는 아메리카노", "기억해 둘게요!")
        assertEquals(1, memoryStore.listValidMemories().size)

        val keyStore = InMemoryApiKeyStore().apply {
            setKey(VoiceProvider.GEMINI_LIVE, "AIzaTestKey1234567890", persistOnDevice = false)
        }
        val fakeAudio = object : VoiceAudioEngine {
            override fun hasRecordPermission(): Boolean = true
            override fun requestAudioFocus(onFocusLost: () -> Unit): Boolean = true
            override fun startMicCapture(sampleRateHz: Int, onPcmChunk: (ByteArray) -> Unit, onAmplitude: (Float) -> Unit): Boolean = true
            override fun setMicUploadPaused(paused: Boolean) = Unit
            override fun playPcm24kChunk(pcm16Bytes: ByteArray, onAmplitude: (Float) -> Unit) = Unit
            override fun flushPlayback(reason: String) = Unit
            override fun speakLocalKorean(text: String, onDone: () -> Unit) { onDone() }
            override fun stopAll() = Unit
        }
        val fakeScheduleSource = object : ScheduleDataSource {
            override fun hasCalendarPermission(): Boolean = false
            override fun isDeviceLocked(): Boolean = false
            override fun listVisibleCalendars(): List<DeviceCalendarInfo> = emptyList()
            override fun queryInstances(startMillis: Long, endMillis: Long, allowedCalendarIds: Set<Long>): Result<List<ScheduleInstanceRecord>> =
                Result.success(emptyList())
        }
        val toolLatch = CountDownLatch(1)
        val toolResponses = mutableListOf<Pair<String, String>>()
        var capturedListener: RealtimeVoiceListener? = null
        var activeSessionId = 0L
        val fakeClient = object : RealtimeVoiceClient {
            override fun connect(sessionId: Long, apiKey: String, config: VoiceSessionConfig, listener: RealtimeVoiceListener) {
                activeSessionId = sessionId
                capturedListener = listener
                listener.onSessionReady(sessionId)
            }
            override fun sendAudioPcm(pcm16Bytes: ByteArray) = Unit
            override fun sendToolResult(callId: String, toolName: String, payloadJson: String, triggerModelResponse: Boolean) {
                toolResponses.add(toolName to payloadJson)
                toolLatch.countDown()
            }
            override fun cancelResponse() = Unit
            override fun close() = Unit
        }

        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = VoiceSessionController(
            keyStore = keyStore,
            scheduleEngine = ScheduleQueryEngine(fakeScheduleSource),
            audioEngine = fakeAudio,
            scope = testScope,
            clientFactory = { fakeClient },
            memoryStore = memoryStore,
            ioDispatcher = Dispatchers.Unconfined
        )

        val settings = VoiceSettings(enabled = true, conversationMemoryEnabled = true)
        controller.toggleSession(settings, "검둥이")

        // Invoke manage_memory(clear_all) through live voice tool call!
        capturedListener!!.onToolCall(activeSessionId, "call-mem-1", "manage_memory", """{"action":"clear_all"}""")
        assertTrue("manage_memory tool response must arrive", toolLatch.await(2, TimeUnit.SECONDS))

        assertEquals(0, memoryStore.listValidMemories().size)
        assertEquals(0, controller.memoryCount.value)
        assertTrue(toolResponses.any { it.first == "manage_memory" && it.second.contains("모두 삭제") })

        controller.stopSession("test_done")
        testScope.cancel()
    }

    // ===== 5. v2.9.1 Loudspeaker Self-Barge-In Echo Guard =====

    @Test
    fun voiceController_pausesMicUploadWhileSpeaking_andResumesAfterTurnDrainAndBargeIn() {
        val keyStore = InMemoryApiKeyStore().apply {
            setKey(VoiceProvider.GEMINI_LIVE, "AIzaTestKey1234567890", persistOnDevice = false)
        }
        var micUploadPaused = false
        var pendingDrain: ((VoiceAudioTurnMetrics) -> Unit)? = null
        val fakeAudio = object : VoiceAudioEngine {
            override fun hasRecordPermission(): Boolean = true
            override fun requestAudioFocus(onFocusLost: () -> Unit): Boolean = true
            override fun startMicCapture(sampleRateHz: Int, onPcmChunk: (ByteArray) -> Unit, onAmplitude: (Float) -> Unit): Boolean = true
            override fun setMicUploadPaused(paused: Boolean) { micUploadPaused = paused }
            override fun playPcm24kChunk(pcm16Bytes: ByteArray, onAmplitude: (Float) -> Unit) = Unit
            override fun markAssistantTurnComplete(onDrained: (VoiceAudioTurnMetrics) -> Unit) {
                pendingDrain = onDrained
            }
            override fun flushPlayback(reason: String) = Unit
            override fun speakLocalKorean(text: String, onDone: () -> Unit) { onDone() }
            override fun stopAll() = Unit
        }
        val fakeScheduleSource = object : ScheduleDataSource {
            override fun hasCalendarPermission(): Boolean = false
            override fun isDeviceLocked(): Boolean = false
            override fun listVisibleCalendars(): List<DeviceCalendarInfo> = emptyList()
            override fun queryInstances(startMillis: Long, endMillis: Long, allowedCalendarIds: Set<Long>): Result<List<ScheduleInstanceRecord>> =
                Result.success(emptyList())
        }
        var capturedListener: RealtimeVoiceListener? = null
        var activeSessionId = 0L
        val fakeClient = object : RealtimeVoiceClient {
            override fun connect(sessionId: Long, apiKey: String, config: VoiceSessionConfig, listener: RealtimeVoiceListener) {
                activeSessionId = sessionId
                capturedListener = listener
                listener.onSessionReady(sessionId)
            }
            override fun sendAudioPcm(pcm16Bytes: ByteArray) = Unit
            override fun sendToolResult(callId: String, toolName: String, payloadJson: String, triggerModelResponse: Boolean) = Unit
            override fun cancelResponse() = Unit
            override fun close() = Unit
        }

        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = VoiceSessionController(
            keyStore = keyStore,
            scheduleEngine = ScheduleQueryEngine(fakeScheduleSource),
            audioEngine = fakeAudio,
            scope = testScope,
            clientFactory = { fakeClient },
            ioDispatcher = Dispatchers.Unconfined
        )

        val settings = VoiceSettings(enabled = true)
        controller.toggleSession(settings, "검둥이")
        assertFalse("Mic upload must be live while listening", micUploadPaused)

        // Assistant starts speaking -> mic upload MUST pause so Fold8 speaker echo doesn't self-interrupt!
        capturedListener!!.onAudioDelta(activeSessionId, ByteArray(320))
        assertEquals(VoiceSessionState.SPEAKING, controller.uiState.value.sessionState)
        assertTrue("Mic upload must pause during SPEAKING to prevent speaker self-barge-in", micUploadPaused)

        // Assistant turn finishes and audio pump drains -> mic upload MUST resume!
        capturedListener!!.onAssistantTurnComplete(activeSessionId)
        assertNotNull("Drain callback must be registered", pendingDrain)
        pendingDrain!!.invoke(VoiceAudioTurnMetrics(bytesWritten = 320L))
        assertEquals(VoiceSessionState.LISTENING, controller.uiState.value.sessionState)
        assertFalse("Mic upload must resume once speaker playback drains", micUploadPaused)

        // Second turn + manual/barge-in interrupt -> mic upload resumes immediately
        capturedListener!!.onAudioDelta(activeSessionId, ByteArray(320))
        assertTrue(micUploadPaused)
        capturedListener!!.onUserBargeIn(activeSessionId)
        assertFalse("Mic upload must resume on barge-in", micUploadPaused)

        controller.stopSession("test_done")
        testScope.cancel()
    }

    @Test
    fun pcmPlaybackPump_survivesIdleShutdownBeforeStart_andRepeatedRestartCycles() {
        val sink = FakePcmSink(maxWritePerCall = 128)
        val pump = PcmPlaybackPump(
            sink = sink,
            preBufferMs = 40,
            sampleRateHz = 24_000,
            gainProvider = { 1.0f },
            tailDrainMs = 10L
        )

        // Exact v2.9.0/v2.9.1 root-cause trigger: MainActivity.onStop() / key save called shutdown() BEFORE start()!
        pump.shutdown()
        pump.shutdown()

        // Session 1 (or speaker test button) MUST start cleanly and write every single PCM byte!
        val latch1 = CountDownLatch(1)
        var metrics1: VoiceAudioTurnMetrics? = null
        pump.start()
        pump.enqueueChunk(ByteArray(320) { 9 }) {}
        pump.markTurnComplete { m -> metrics1 = m; latch1.countDown() }
        assertTrue("Playback after idle shutdown() must drain and write audio", latch1.await(3, TimeUnit.SECONDS))
        assertEquals(320L, metrics1?.bytesWritten)

        // Shutdown active pump and restart for Session 2 -> MUST still play cleanly!
        pump.shutdown()
        val latch2 = CountDownLatch(1)
        var metrics2: VoiceAudioTurnMetrics? = null
        pump.start()
        pump.enqueueChunk(ByteArray(256) { 5 }) {}
        pump.markTurnComplete { m -> metrics2 = m; latch2.countDown() }
        assertTrue("Playback after active shutdown() + restart must also succeed", latch2.await(3, TimeUnit.SECONDS))
        assertEquals(256L, metrics2?.bytesWritten)
        pump.shutdown()
    }
}
