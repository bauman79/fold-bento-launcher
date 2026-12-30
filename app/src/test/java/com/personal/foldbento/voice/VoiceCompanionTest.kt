package com.personal.foldbento.voice

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests for Voice AI Companion & Read-Only Calendar Query (Spec Sections 1~8).
 * Runs with deterministic mocks & fake calendars — zero real API keys, zero network traffic.
 */
class VoiceCompanionTest {

    private val kst: ZoneId = ZoneId.of("Asia/Seoul")

    private fun kstMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(kst).toInstant().toEpochMilli()

    private fun fixedTime(year: Int, month: Int, day: Int, hour: Int, minute: Int): () -> Long =
        { kstMillis(year, month, day, hour, minute) }

    private fun makeEngine(
        source: ScheduleDataSource,
        year: Int = 2026,
        month: Int = 12,
        day: Int = 29,
        hour: Int = 13,
        minute: Int = 20
    ): ScheduleQueryEngine = ScheduleQueryEngine(
        dataSource = source,
        nowMillisProvider = fixedTime(year, month, day, hour, minute),
        zoneProvider = { kst }
    )

    private class FakeScheduleDataSource(
        var permissionGranted: Boolean = true,
        var locked: Boolean = false,
        var calendars: List<DeviceCalendarInfo> = listOf(
            DeviceCalendarInfo(1L, "내 캘린더", "user@example.com", "com.google", true, 0xFF38BDF8.toInt())
        ),
        var records: List<ScheduleInstanceRecord> = emptyList()
    ) : ScheduleDataSource {
        var queryCallCount: Int = 0

        override fun hasCalendarPermission(): Boolean = permissionGranted
        override fun isDeviceLocked(): Boolean = locked
        override fun listVisibleCalendars(): List<DeviceCalendarInfo> = if (permissionGranted) calendars else emptyList()

        override fun queryInstances(
            startMillis: Long,
            endMillis: Long,
            allowedCalendarIds: Set<Long>
        ): Result<List<ScheduleInstanceRecord>> {
            queryCallCount++
            if (!permissionGranted) return Result.failure(SecurityException("no_permission"))
            if (locked) return Result.failure(IllegalStateException("locked"))
            val filtered = records.filter { r ->
                val calOk = allowedCalendarIds.isEmpty() || r.calendarId in allowedCalendarIds
                val overlaps = r.endMillis > startMillis && r.startMillis < endMillis
                calOk && overlaps
            }
            return Result.success(filtered)
        }
    }

    private class FakeVoiceAudioEngine(
        var micPermission: Boolean = true,
        var focusGranted: Boolean = true
    ) : VoiceAudioEngine {
        var micStartCalls: Int = 0
        var flushCalls: Int = 0
        var stopAllCalls: Int = 0
        var isMicUploadPausedState: Boolean = false
        val spokenLocalTexts = mutableListOf<String>()
        val playedChunks = mutableListOf<ByteArray>()
        var lastPcmCallback: ((ByteArray) -> Unit)? = null

        override fun hasRecordPermission(): Boolean = micPermission

        override fun requestAudioFocus(onFocusLost: () -> Unit): Boolean = focusGranted

        override fun startMicCapture(
            sampleRateHz: Int,
            onPcmChunk: (ByteArray) -> Unit,
            onAmplitude: (Float) -> Unit
        ): Boolean {
            micStartCalls++
            lastPcmCallback = onPcmChunk
            return true
        }

        override fun setMicUploadPaused(paused: Boolean) {
            isMicUploadPausedState = paused
        }

        override fun playPcm24kChunk(pcm16Bytes: ByteArray, onAmplitude: (Float) -> Unit) {
            playedChunks.add(pcm16Bytes)
            onAmplitude(0.5f)
        }

        override fun flushPlayback(reason: String) {
            flushCalls++
        }

        override fun speakLocalKorean(text: String, onDone: () -> Unit) {
            spokenLocalTexts.add(text)
            onDone()
        }

        override fun stopAll() {
            stopAllCalls++
        }
    }

    private class MockRealtimeVoiceClient(val provider: VoiceProvider) : RealtimeVoiceClient {
        var connectCalls: Int = 0
        var closeCalls: Int = 0
        var cancelCalls: Int = 0
        var lastSessionId: Long = -1L
        var lastListener: RealtimeVoiceListener? = null
        val sentAudioChunks = mutableListOf<ByteArray>()
        val sentToolResults = mutableListOf<ToolResultCapture>()

        data class ToolResultCapture(
            val callId: String,
            val toolName: String,
            val payloadJson: String,
            val triggerModelResponse: Boolean
        )

        override fun connect(
            sessionId: Long,
            apiKey: String,
            config: VoiceSessionConfig,
            listener: RealtimeVoiceListener
        ) {
            connectCalls++
            lastSessionId = sessionId
            lastListener = listener
        }

        override fun sendAudioPcm(pcm16Bytes: ByteArray) {
            sentAudioChunks.add(pcm16Bytes)
        }

        override fun sendToolResult(
            callId: String,
            toolName: String,
            payloadJson: String,
            triggerModelResponse: Boolean
        ) {
            sentToolResults.add(ToolResultCapture(callId, toolName, payloadJson, triggerModelResponse))
        }

        override fun cancelResponse() {
            cancelCalls++
        }

        override fun close() {
            closeCalls++
        }
    }

    @Test
    fun testDefaultOffAndMissingKeyZeroSideEffects() {
        val keys = InMemoryApiKeyStore()
        val calSource = FakeScheduleDataSource()
        val engine = makeEngine(calSource)
        val audio = FakeVoiceAudioEngine()
        val clients = mutableListOf<MockRealtimeVoiceClient>()

        val controller = VoiceSessionController(
            keyStore = keys,
            scheduleEngine = engine,
            audioEngine = audio,
            clientFactory = { p -> MockRealtimeVoiceClient(p).also { clients.add(it) } },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )

        // Default VoiceSettings has enabled = false, scheduleReadEnabled = false
        val defaultSettings = VoiceSettings()
        assertFalse(defaultSettings.enabled)
        assertFalse(defaultSettings.scheduleReadEnabled)
        assertFalse(defaultSettings.shareScheduleWithCloudAi)
        assertFalse(defaultSettings.saveKeyOnDevice)

        assertFalse(controller.isReadyForDoubleTap(defaultSettings))
        assertFalse(controller.toggleSession(defaultSettings, "바우만"))
        assertEquals(0, clients.size)
        assertEquals(0, audio.micStartCalls)
        assertEquals(0, calSource.queryCallCount)

        // Enabled without API key -> still zero side effects
        val enabledNoKey = defaultSettings.copy(enabled = true)
        assertFalse(controller.isReadyForDoubleTap(enabledNoKey))
        assertFalse(controller.toggleSession(enabledNoKey, "바우만"))
        assertEquals(0, clients.size)
        assertEquals(0, audio.micStartCalls)
    }

    @Test
    fun testPerProviderKeyIsolationAndNoCrossProviderCopy() {
        val keys = InMemoryApiKeyStore()
        keys.setKey(VoiceProvider.GEMINI_LIVE, "fake-gemini-key-123", persistOnDevice = false)

        assertTrue(keys.hasKey(VoiceProvider.GEMINI_LIVE))
        assertFalse(keys.hasKey(VoiceProvider.OPENAI_REALTIME))
        assertEquals("fake-gemini-key-123", keys.getKey(VoiceProvider.GEMINI_LIVE))
        assertEquals(null, keys.getKey(VoiceProvider.OPENAI_REALTIME))

        keys.setKey(VoiceProvider.OPENAI_REALTIME, "fake-openai-key-456", persistOnDevice = true)
        assertEquals("fake-gemini-key-123", keys.getKey(VoiceProvider.GEMINI_LIVE))
        assertEquals("fake-openai-key-456", keys.getKey(VoiceProvider.OPENAI_REALTIME))

        keys.clearKey(VoiceProvider.GEMINI_LIVE)
        assertFalse(keys.hasKey(VoiceProvider.GEMINI_LIVE))
        assertTrue(keys.hasKey(VoiceProvider.OPENAI_REALTIME))
    }

    @Test
    fun testSingleSessionGuardBargeInStopPhraseAndStaleEventDiscard() {
        val keys = InMemoryApiKeyStore().apply {
            setKey(VoiceProvider.OPENAI_REALTIME, "fake-openai-key", persistOnDevice = false)
        }
        val calSource = FakeScheduleDataSource()
        val engine = makeEngine(calSource)
        val audio = FakeVoiceAudioEngine()
        val createdClients = mutableListOf<MockRealtimeVoiceClient>()

        val controller = VoiceSessionController(
            keyStore = keys,
            scheduleEngine = engine,
            audioEngine = audio,
            clientFactory = { p -> MockRealtimeVoiceClient(p).also { createdClients.add(it) } },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )

        val settings = VoiceSettings(enabled = true, provider = VoiceProvider.OPENAI_REALTIME)
        assertTrue(controller.isReadyForDoubleTap(settings))

        // First double-tap starts session
        assertTrue(controller.toggleSession(settings, "코숏"))
        assertEquals(1, createdClients.size)
        val client = createdClients.first()
        val sid = client.lastSessionId

        // Duplicate startSession while active is rejected (single-session guard!)
        assertFalse(controller.startSession(settings, "코숏"))
        assertEquals(1, createdClients.size)

        // Session becomes ready -> mic starts
        controller.onSessionReady(sid)
        assertEquals(1, audio.micStartCalls)
        assertEquals(VoiceSessionState.LISTENING, controller.uiState.value.sessionState)

        // AI speaks, then user barges in -> playback flushed & cancelResponse sent immediately
        controller.onAudioDelta(sid, ByteArray(160))
        assertEquals(VoiceSessionState.SPEAKING, controller.uiState.value.sessionState)
        controller.onUserBargeIn(sid)
        assertTrue(audio.flushCalls >= 1)
        assertEquals(1, client.cancelCalls)
        assertEquals(VoiceSessionState.LISTENING, controller.uiState.value.sessionState)

        // Voice stop phrase ends session cleanly
        controller.onUserTranscript(sid, "응 고마워 이제 그만")
        assertEquals(VoiceSessionState.IDLE, controller.uiState.value.sessionState)
        assertTrue(client.closeCalls >= 1)
        assertTrue(audio.stopAllCalls >= 1)

        // Late async audio delta from closed session MUST be discarded!
        val playedBefore = audio.playedChunks.size
        controller.onAudioDelta(sid, ByteArray(160))
        assertEquals(playedBefore, audio.playedChunks.size)
        assertEquals(VoiceSessionState.IDLE, controller.uiState.value.sessionState)
    }

    @Test
    fun testRepresentativeAfternoonScheduleAndNextEventCountdown() {
        // Spec Section 5 Scenario: 13:20 -> "오늘 오후에 무슨 일정 있어?" then "첫 회의까지 얼마나 남았어?"
        val calSource = FakeScheduleDataSource(
            records = listOf(
                ScheduleInstanceRecord(
                    eventId = 101L,
                    calendarId = 1L,
                    accountKey = "user@example.com",
                    title = "설계 회의",
                    startMillis = kstMillis(2026, 12, 29, 14, 0),
                    endMillis = kstMillis(2026, 12, 29, 15, 0),
                    allDay = false
                ),
                ScheduleInstanceRecord(
                    eventId = 102L,
                    calendarId = 1L,
                    accountKey = "user@example.com",
                    title = "현장 방문",
                    startMillis = kstMillis(2026, 12, 29, 16, 30),
                    endMillis = kstMillis(2026, 12, 29, 17, 30),
                    allDay = false
                )
            )
        )
        val engine = makeEngine(calSource, hour = 13, minute = 20)
        val settings = VoiceSettings(
            enabled = true,
            scheduleReadEnabled = true,
            speakScheduleTitles = true,
            shareScheduleWithCloudAi = false
        )

        val listResult = engine.executeToolCall(
            callId = "call-1",
            args = ScheduleQueryArgs(kind = "list", day = "today", period = "afternoon", limit = 5),
            settings = settings
        )
        assertEquals("handled_on_device", listResult.status)
        assertFalse(listResult.speakAgain)
        assertTrue(listResult.localSpokenText.contains("오후 2시 설계 회의"))
        assertTrue(listResult.localSpokenText.contains("오후 4시 30분 현장 방문"))

        val nextResult = engine.executeToolCall(
            callId = "call-2",
            args = ScheduleQueryArgs(kind = "next"),
            settings = settings
        )
        assertTrue(nextResult.localSpokenText.contains("설계 회의"))
        assertTrue(nextResult.localSpokenText.contains("40분 남았어요"))
    }

    @Test
    fun testPrivacyBoundaryScheduleNeverLeaksToCloudByDefault() {
        val secretTitle = "SECRET_PROJ_991"
        val secretLocation = "Room_B77"

        val keys = InMemoryApiKeyStore().apply {
            setKey(VoiceProvider.GEMINI_LIVE, "fake-gemini-key", persistOnDevice = false)
        }
        val calSource = FakeScheduleDataSource(
            records = listOf(
                ScheduleInstanceRecord(
                    eventId = 201L,
                    calendarId = 1L,
                    accountKey = "user@example.com",
                    title = secretTitle,
                    startMillis = kstMillis(2026, 12, 29, 14, 0),
                    endMillis = kstMillis(2026, 12, 29, 15, 0),
                    allDay = false,
                    location = secretLocation,
                    isPrivate = false
                )
            )
        )
        val engine = makeEngine(calSource, hour = 13, minute = 20)
        val audio = FakeVoiceAudioEngine()
        val clients = mutableListOf<MockRealtimeVoiceClient>()

        val controller = VoiceSessionController(
            keyStore = keys,
            scheduleEngine = engine,
            audioEngine = audio,
            clientFactory = { p -> MockRealtimeVoiceClient(p).also { clients.add(it) } },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )

        // shareScheduleWithCloudAi is FALSE by default!
        val settings = VoiceSettings(
            enabled = true,
            provider = VoiceProvider.GEMINI_LIVE,
            scheduleReadEnabled = true,
            speakScheduleTitles = true,
            shareScheduleWithCloudAi = false
        )
        assertTrue(controller.toggleSession(settings, "바우만"))
        val client = clients.first()
        val sid = client.lastSessionId
        controller.onSessionReady(sid)

        controller.onToolCall(sid, "tool-secret-1", "get_schedule", """{"kind":"list","day":"today","period":"afternoon"}""")

        // Verify cloud received ONLY handled_on_device + speak_again:false and ZERO title/location!
        assertEquals(1, client.sentToolResults.size)
        val capture = client.sentToolResults.first()
        assertFalse(capture.triggerModelResponse)
        assertTrue(capture.payloadJson.contains("handled_on_device"))
        assertTrue(capture.payloadJson.contains("false"))
        assertFalse("Secret title must NOT leak to cloud!", capture.payloadJson.contains(secretTitle))
        assertFalse("Secret location must NOT leak to cloud!", capture.payloadJson.contains(secretLocation))

        // Verify on-device TTS read the schedule locally!
        assertEquals(1, audio.spokenLocalTexts.size)
        assertTrue(audio.spokenLocalTexts.first().contains(secretTitle))

        // Now verify opt-in cloud sharing masks private events and omits location by default
        val privateCal = FakeScheduleDataSource(
            records = listOf(
                ScheduleInstanceRecord(
                    eventId = 202L,
                    calendarId = 1L,
                    accountKey = "user@example.com",
                    title = secretTitle,
                    startMillis = kstMillis(2026, 12, 29, 15, 0),
                    endMillis = kstMillis(2026, 12, 29, 16, 0),
                    allDay = false,
                    location = secretLocation,
                    isPrivate = true
                )
            )
        )
        val optInEngine = makeEngine(privateCal, hour = 13, minute = 20)
        val optInResult = optInEngine.executeToolCall(
            callId = "tool-optin-1",
            args = ScheduleQueryArgs(kind = "list", day = "today"),
            settings = settings.copy(shareScheduleWithCloudAi = true, shareLocationWithCloudAi = false)
        )
        assertTrue(optInResult.speakAgain)
        assertTrue(optInResult.cloudPayloadJson.contains("비공개 일정"))
        assertFalse("Private event title must be masked even when cloud share is ON!", optInResult.cloudPayloadJson.contains(secretTitle))
        assertFalse("Location must be omitted when shareLocationWithCloudAi is OFF!", optInResult.cloudPayloadJson.contains(secretLocation))
    }

    @Test
    fun testCalendarEdgeCasesLockedDeniedUtcAllDayCanceledConflictsAndDedup() {
        val utcAllDayStart = LocalDate.of(2026, 12, 29).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val utcAllDayEnd = LocalDate.of(2026, 12, 30).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val calSource = FakeScheduleDataSource(
            records = listOf(
                ScheduleInstanceRecord(1L, 1L, "a", "연말 휴가", utcAllDayStart, utcAllDayEnd, allDay = true),
                ScheduleInstanceRecord(2L, 1L, "a", "취소된 미팅", kstMillis(2026, 12, 29, 14, 0), kstMillis(2026, 12, 29, 15, 0), false, isCanceled = true),
                ScheduleInstanceRecord(3L, 1L, "a", "거절한 미팅", kstMillis(2026, 12, 29, 14, 0), kstMillis(2026, 12, 29, 15, 0), false, isDeclined = true),
                ScheduleInstanceRecord(4L, 1L, "a", "디자인 리뷰", kstMillis(2026, 12, 29, 15, 0), kstMillis(2026, 12, 29, 16, 0), false),
                ScheduleInstanceRecord(5L, 1L, "a", "고객 통화", kstMillis(2026, 12, 29, 15, 30), kstMillis(2026, 12, 29, 16, 30), false)
            )
        )
        val settings = VoiceSettings(enabled = true, scheduleReadEnabled = true, shareScheduleWithCloudAi = false)
        val engine = makeEngine(calSource, hour = 13, minute = 0)

        // 1. Locked device refuses query
        calSource.locked = true
        val lockedRes = engine.executeToolCall("c-lock", ScheduleQueryArgs(kind = "list", day = "today"), settings)
        assertEquals("device_locked", lockedRes.status)
        assertTrue(lockedRes.localSpokenText.contains("잠겨"))

        // 2. Permission denied
        calSource.locked = false
        calSource.permissionGranted = false
        val deniedRes = engine.executeToolCall("c-deny", ScheduleQueryArgs(kind = "list", day = "today"), settings)
        assertEquals("permission_denied", deniedRes.status)

        // 3. Normal query: UTC all-day included, canceled & declined excluded!
        calSource.permissionGranted = true
        val listRes = engine.executeToolCall("c-list", ScheduleQueryArgs(kind = "list", day = "today"), settings)
        assertTrue(listRes.localSpokenText.contains("종일 연말 휴가"))
        assertTrue(listRes.localSpokenText.contains("디자인 리뷰"))
        assertFalse(listRes.localSpokenText.contains("취소된 미팅"))
        assertFalse(listRes.localSpokenText.contains("거절한 미팅"))

        // 4. Duplicate callId returns duplicate_ignored without re-querying!
        val beforeCalls = calSource.queryCallCount
        val dupRes = engine.executeToolCall("c-list", ScheduleQueryArgs(kind = "list", day = "today"), settings)
        assertEquals("duplicate_ignored", dupRes.status)
        assertEquals(beforeCalls, calSource.queryCallCount)

        // 5. Conflicts detection finds overlap between 디자인 리뷰 (15:00-16:00) & 고객 통화 (15:30-16:30)
        val conflictRes = engine.executeToolCall("c-conf", ScheduleQueryArgs(kind = "conflicts", day = "today"), settings)
        assertTrue(conflictRes.localSpokenText.contains("디자인 리뷰"))
        assertTrue(conflictRes.localSpokenText.contains("고객 통화"))

        // 6. Free slots detection returns available afternoon window
        val freeRes = engine.executeToolCall("c-free", ScheduleQueryArgs(kind = "free_slots", day = "today", period = "afternoon"), settings)
        assertTrue(freeRes.localSpokenText.contains("빈 시간은"))
        assertTrue(freeRes.localSpokenText.contains("오후 12시부터 오후 3시"))
    }

    @Test
    fun testAuthFailureBlocksRetryLoopAndNeverFailsOverToOtherProvider() {
        val keys = InMemoryApiKeyStore().apply {
            setKey(VoiceProvider.GEMINI_LIVE, "bad-gemini-key", persistOnDevice = false)
            setKey(VoiceProvider.OPENAI_REALTIME, "valid-openai-key", persistOnDevice = false)
        }
        val calSource = FakeScheduleDataSource()
        val engine = makeEngine(calSource)
        val audio = FakeVoiceAudioEngine()
        val createdProviders = mutableListOf<VoiceProvider>()

        val controller = VoiceSessionController(
            keyStore = keys,
            scheduleEngine = engine,
            audioEngine = audio,
            clientFactory = { p ->
                createdProviders.add(p)
                MockRealtimeVoiceClient(p)
            },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )

        val settings = VoiceSettings(enabled = true, provider = VoiceProvider.GEMINI_LIVE)
        assertTrue(controller.toggleSession(settings, "바우만"))
        assertEquals(listOf(VoiceProvider.GEMINI_LIVE), createdProviders)

        // Provider reports 401 AUTH_FAILED
        val sid = controller.uiState.value.sessionId
        controller.onError(sid, VoiceConnectionStatus.AUTH_FAILED, "API 키 인증에 실패했습니다.")

        assertEquals(VoiceConnectionStatus.AUTH_FAILED, controller.providerStatuses.value[VoiceProvider.GEMINI_LIVE])
        assertEquals(VoiceSessionState.ERROR, controller.uiState.value.sessionState)

        // Retrying without updating key MUST NOT make another paid call or silently switch to OpenAI!
        assertFalse(controller.isReadyForDoubleTap(settings))
        assertFalse(controller.toggleSession(settings, "바우만"))
        assertEquals(listOf(VoiceProvider.GEMINI_LIVE), createdProviders)

        // After user enters a new key, auth block clears cleanly
        controller.onKeyUpdated(VoiceProvider.GEMINI_LIVE, "new-gemini-key", persistOnDevice = false)
        assertTrue(controller.isReadyForDoubleTap(settings))
    }

    @Test
    fun testGeminiLiveBinaryFrameSetupCompleteAndAudioSchema() {
        var readyCount = 0
        val receivedPcm = mutableListOf<ByteArray>()
        val receivedTranscripts = mutableListOf<String>()
        val receivedTools = mutableListOf<String>()

        val listener = object : RealtimeVoiceListener {
            override fun onSessionReady(sessionId: Long) { readyCount++ }
            override fun onAudioDelta(sessionId: Long, pcm24kBytes: ByteArray) { receivedPcm.add(pcm24kBytes) }
            override fun onUserTranscript(sessionId: Long, text: String) {}
            override fun onAssistantTranscriptDelta(sessionId: Long, delta: String) { receivedTranscripts.add(delta) }
            override fun onAssistantTurnComplete(sessionId: Long) {}
            override fun onUserBargeIn(sessionId: Long) {}
            override fun onToolCall(sessionId: Long, callId: String, toolName: String, argumentsJson: String) {
                receivedTools.add(toolName)
            }
            override fun onError(sessionId: Long, status: VoiceConnectionStatus, messageKr: String) {}
            override fun onClosed(sessionId: Long) {}
        }

        // Simulate Google Gemini Live sending setupComplete inside a BINARY UTF-8 ByteString frame!
        val binarySetup = okio.ByteString.of(*"""{"setupComplete":{}}""".toByteArray(Charsets.UTF_8))
        assertTrue(GeminiLiveClient.dispatchServerMessage(1L, binarySetup.utf8(), listener))
        assertEquals(1, readyCount)

        // Simulate audio + outputTranscription serverContent from binary frame
        val sampleB64 = java.util.Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3, 4))
        val binaryTurn = okio.ByteString.of(
            *"""{"serverContent":{"outputTranscription":{"text":"안녕하세요"},"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"$sampleB64"}}]}}}""".toByteArray(Charsets.UTF_8)
        )
        GeminiLiveClient.dispatchServerMessage(1L, binaryTurn.utf8(), listener)
        assertEquals(1, receivedPcm.size)
        assertEquals(4, receivedPcm.first().size)
        assertEquals(listOf("안녕하세요"), receivedTranscripts)

        // Verify official Gemini Live realtimeInput.audio payload format (not legacy mediaChunks)
        val audioJson = GeminiLiveClient.buildAudioInputJson(byteArrayOf(10, 20))
        val parsed = org.json.JSONObject(audioJson)
        val audioObj = parsed.getJSONObject("realtimeInput").getJSONObject("audio")
        assertEquals("audio/pcm;rate=16000", audioObj.getString("mimeType"))
        assertTrue(audioObj.getString("data").isNotEmpty())
    }

    @Test
    fun testConnectHandshakeTimeoutPreventsInfiniteConnectingState() {
        val keys = InMemoryApiKeyStore().apply {
            setKey(VoiceProvider.GEMINI_LIVE, "fake-gemini-key", persistOnDevice = false)
        }
        val calSource = FakeScheduleDataSource()
        val engine = makeEngine(calSource)
        val audio = FakeVoiceAudioEngine()
        val clients = mutableListOf<MockRealtimeVoiceClient>()

        val controller = VoiceSessionController(
            keyStore = keys,
            scheduleEngine = engine,
            audioEngine = audio,
            clientFactory = { p -> MockRealtimeVoiceClient(p).also { clients.add(it) } },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            connectTimeoutMs = 80L
        )

        val settings = VoiceSettings(enabled = true, provider = VoiceProvider.GEMINI_LIVE)
        assertTrue(controller.toggleSession(settings, "바우만"))
        assertEquals(VoiceSessionState.CONNECTING, controller.uiState.value.sessionState)

        // Never call onSessionReady -> timeout must fire and transition cleanly to ERROR (never hang!)
        Thread.sleep(260L)
        assertEquals(VoiceSessionState.ERROR, controller.uiState.value.sessionState)
        assertTrue(controller.uiState.value.errorText.contains("지연"))
        assertTrue(clients.first().closeCalls >= 1)
    }

    @Test
    fun testPcm16GainBoostAndSoftLimiting() {
        fun encodeSamples(vararg samples: Short): ByteArray {
            val out = ByteArray(samples.size * 2)
            samples.forEachIndexed { idx, s ->
                val v = s.toInt()
                out[idx * 2] = (v and 0xFF).toByte()
                out[idx * 2 + 1] = ((v shr 8) and 0xFF).toByte()
            }
            return out
        }

        fun decodeSample(bytes: ByteArray, index: Int): Short {
            val lo = bytes[index * 2].toInt() and 0xFF
            val hi = bytes[index * 2 + 1].toInt()
            return ((hi shl 8) or lo).toShort()
        }

        // Quiet speech (4000) & loud peak (30000, -30000)
        val input = encodeSamples(4000, -4000, 30000, -30000)
        val boosted = applyPcm16Gain(input, 1.8f)

        val quietPos = decodeSample(boosted, 0).toInt()
        val quietNeg = decodeSample(boosted, 1).toInt()
        val peakPos = decodeSample(boosted, 2).toInt()
        val peakNeg = decodeSample(boosted, 3).toInt()

        // Quiet speech clearly amplified ~1.8x without flipping sign
        assertTrue("Expected quiet speech boost > 6800, got $quietPos", quietPos in 6800..7600)
        assertTrue("Expected quiet negative boost < -6800, got $quietNeg", quietNeg in -7600..-6800)
        // High peaks stay strictly positive/negative (zero integer wrap-around!) and soft-limited below 32767
        assertTrue("Peak positive must stay loud & unclipped: $peakPos", peakPos in 29000..32767)
        assertTrue("Peak negative must stay loud & unclipped: $peakNeg", peakNeg in -32767..-29000)
    }
}
