package com.personal.foldbento.voice

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Unified Voice Session Controller coordinating:
 * - Authentication & single-session guard
 * - Dedicated-thread playback draining & barge-in cancellation (Live Search Spec Section 5)
 * - Built-in Gemini Google Search groundingMetadata + OpenAI Responses web_search
 * - Read-only `get_schedule` (on-device privacy default) & `get_weather` (Open-Meteo hourly forecast)
 * - 30-day rolling on-device Conversation Memory (`manage_memory` tool + voice clear phrase + Settings clear)
 */
class VoiceSessionController(
    private val keyStore: ApiKeyStore,
    private val scheduleEngine: ScheduleQueryEngine,
    private val audioEngine: VoiceAudioEngine,
    private val weatherEngine: WeatherQueryEngine? = null,
    private val nearbyPlaceEngine: NearbyPlaceQueryEngine? = null,
    private val deviceControlEngine: DeviceControlEngine? = null,
    private val memoryStore: ConversationMemoryRepository? = null,
    private val webSearchRunner: (String, String) -> WebSearchResult = { apiKey, query ->
        OpenAiWebSearchRunner.search(apiKey, query)
    },
    private val clientFactory: (VoiceProvider) -> RealtimeVoiceClient = { provider ->
        when (provider) {
            VoiceProvider.GEMINI_LIVE -> GeminiLiveClient()
            VoiceProvider.OPENAI_REALTIME -> OpenAiRealtimeClient()
        }
    },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val connectTimeoutMs: Long = 12_000L,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() }
) : RealtimeVoiceListener {

    companion object {
        private val STOP_PHRASES = listOf("이제 그만", "대화 그만", "그만할래", "종료해", "대화 종료")
        private val MEMORY_CLEAR_ALL_PHRASES = listOf(
            "기억다지워", "기억모두지워", "기억전부지워", "기억초기화",
            "대화기억지워", "대화기록지워", "대화기록모두삭제", "메모리다지워", "메모리초기화"
        )
    }

    private val _uiState = MutableStateFlow(VoiceUiSnapshot())
    val uiState: StateFlow<VoiceUiSnapshot> = _uiState.asStateFlow()

    private val _providerStatuses = MutableStateFlow(
        mapOf(
            VoiceProvider.GEMINI_LIVE to VoiceConnectionStatus.UNREGISTERED,
            VoiceProvider.OPENAI_REALTIME to VoiceConnectionStatus.UNREGISTERED
        )
    )
    val providerStatuses: StateFlow<Map<VoiceProvider, VoiceConnectionStatus>> = _providerStatuses.asStateFlow()

    private val _memoryCount = MutableStateFlow(0)
    val memoryCount: StateFlow<Int> = _memoryCount.asStateFlow()

    private val sessionSeq = AtomicLong(0L)
    private val turnSeq = AtomicLong(0L)
    private var activeClient: RealtimeVoiceClient? = null
    private var activeSettings: VoiceSettings = VoiceSettings()
    private var activeApiKey: String = ""
    private var currentUserTranscript = StringBuilder()
    private var currentAssistantTranscript = StringBuilder()
    private var currentTurnUsedPrivateSchedule: Boolean = false
    private val handledToolCallIds = mutableSetOf<String>()

    private var connectTimeoutJob: Job? = null
    private var idleTimeoutJob: Job? = null
    private var maxSessionJob: Job? = null
    private val sessionLock = Any()

    private val authBlockedProviders = mutableSetOf<VoiceProvider>()

    init {
        refreshStatusFromVault()
        refreshMemoryCount()
    }

    fun refreshStatusFromVault() {
        val current = _providerStatuses.value.toMutableMap()
        VoiceProvider.entries.forEach { p ->
            if (!keyStore.hasKey(p)) {
                current[p] = VoiceConnectionStatus.UNREGISTERED
                authBlockedProviders.remove(p)
            } else if (current[p] == VoiceConnectionStatus.UNREGISTERED) {
                current[p] = VoiceConnectionStatus.READY
            }
        }
        _providerStatuses.value = current
    }

    fun refreshMemoryCount() {
        _memoryCount.value = memoryStore?.listValidMemories(nowMillisProvider())?.size ?: 0
    }

    fun clearAllConversationMemory(): Int {
        val cleared = memoryStore?.clearAll() ?: 0
        refreshMemoryCount()
        return cleared
    }

    fun approvePendingCalendarMutation(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val proposal = _uiState.value.pendingCalendarMutation ?: return
        _uiState.value = _uiState.value.copy(pendingCalendarMutation = null)
        scope.launch(ioDispatcher) {
            val res = scheduleEngine.commitMutation(proposal)
            val msg = res.getOrElse { it.message ?: "캘린더 변경에 실패했습니다." }
            _uiState.value = _uiState.value.copy(subtitleText = msg)
            onResult(res.isSuccess, msg)
        }
    }

    fun rejectPendingCalendarMutation() {
        val proposal = _uiState.value.pendingCalendarMutation ?: return
        _uiState.value = _uiState.value.copy(
            pendingCalendarMutation = null,
            subtitleText = "${proposal.action.labelKr} 요청을 취소했습니다."
        )
    }

    fun dismissNearbyPlacesPopup() {
        if (_uiState.value.nearbyPlacesPopup != null) {
            _uiState.value = _uiState.value.copy(nearbyPlacesPopup = null)
        }
    }

    fun isReadyForDoubleTap(settings: VoiceSettings): Boolean {
        if (!settings.enabled) return false
        if (!keyStore.hasKey(settings.provider)) return false
        if (settings.provider in authBlockedProviders) return false
        return true
    }

    fun onKeyUpdated(provider: VoiceProvider, rawKey: String, persistOnDevice: Boolean) {
        stopSession("key_changed")
        authBlockedProviders.remove(provider)
        keyStore.setKey(provider, rawKey, persistOnDevice)
        setProviderStatus(
            provider,
            if (keyStore.hasKey(provider)) VoiceConnectionStatus.READY else VoiceConnectionStatus.UNREGISTERED
        )
    }

    fun onKeyDeleted(provider: VoiceProvider) {
        stopSession("key_deleted")
        authBlockedProviders.remove(provider)
        keyStore.clearKey(provider)
        setProviderStatus(provider, VoiceConnectionStatus.UNREGISTERED)
    }

    fun setProviderStatus(provider: VoiceProvider, status: VoiceConnectionStatus) {
        val map = _providerStatuses.value.toMutableMap()
        map[provider] = status
        _providerStatuses.value = map
        if (status == VoiceConnectionStatus.AUTH_FAILED) {
            authBlockedProviders.add(provider)
        } else if (status == VoiceConnectionStatus.READY) {
            authBlockedProviders.remove(provider)
        }
    }

    fun toggleSession(settings: VoiceSettings, characterName: String): Boolean {
        synchronized(sessionLock) {
            if (_uiState.value.sessionState.isActive) {
                stopSessionInternal("user_toggle_off")
                return false
            }
            return startSessionInternal(settings, characterName)
        }
    }

    fun startSession(settings: VoiceSettings, characterName: String): Boolean {
        synchronized(sessionLock) {
            if (_uiState.value.sessionState.isActive) return false
            return startSessionInternal(settings, characterName)
        }
    }

    private fun startSessionInternal(settings: VoiceSettings, characterName: String): Boolean {
        if (!settings.enabled) return false
        val provider = settings.provider
        val apiKey = keyStore.getKey(provider)
        if (apiKey.isNullOrBlank()) return false

        if (provider in authBlockedProviders) {
            _uiState.value = VoiceUiSnapshot(
                sessionState = VoiceSessionState.ERROR,
                activeProvider = provider,
                errorText = "API 키 인증이 만료되었습니다. 설정에서 키를 다시 입력해 주세요."
            )
            return false
        }

        if (!audioEngine.hasRecordPermission()) {
            _uiState.value = VoiceUiSnapshot(
                sessionState = VoiceSessionState.ERROR,
                activeProvider = provider,
                errorText = "마이크 권한이 필요합니다. 설정에서 허용해 주세요."
            )
            return false
        }

        val granted = audioEngine.requestAudioFocus {
            stopSession("audio_focus_lost")
        }
        if (!granted) {
            _uiState.value = VoiceUiSnapshot(
                sessionState = VoiceSessionState.ERROR,
                activeProvider = provider,
                errorText = "통화 중이거나 다른 앱이 마이크를 사용 중입니다."
            )
            return false
        }

        val sid = sessionSeq.incrementAndGet()
        turnSeq.incrementAndGet()
        activeSettings = settings
        activeApiKey = apiKey
        audioEngine.setOutputGain(settings.outputGain)
        scheduleEngine.resetSessionMemory()
        weatherEngine?.resetSessionMemory()
        handledToolCallIds.clear()
        currentUserTranscript.clear()
        currentAssistantTranscript.clear()
        currentTurnUsedPrivateSchedule = false

        val memorySummary = if (settings.conversationMemoryEnabled && memoryStore != null) {
            memoryStore.buildPromptContext(nowMillisProvider(), maxEntries = 12).also {
                refreshMemoryCount()
            }
        } else ""

        val sysPrompt = VoiceSystemPromptBuilder.build(
            characterName = characterName,
            scheduleEnabled = settings.scheduleReadEnabled,
            shareScheduleWithCloud = settings.shareScheduleWithCloudAi,
            webSearchEnabled = settings.webSearchEnabled,
            defaultWeatherRegion = settings.defaultWeatherRegion,
            memoryEnabled = settings.conversationMemoryEnabled && memoryStore != null,
            memorySummaryBlock = memorySummary,
            scheduleWriteEnabled = settings.scheduleWriteEnabled
        )
        val config = VoiceSessionConfig(
            provider = provider,
            model = settings.activeModel(),
            voice = settings.activeVoice(),
            systemInstruction = sysPrompt,
            scheduleToolEnabled = settings.scheduleReadEnabled,
            scheduleWriteToolEnabled = settings.scheduleWriteEnabled,
            weatherToolEnabled = weatherEngine != null,
            nearbyPlacesToolEnabled = nearbyPlaceEngine != null,
            deviceControlToolEnabled = deviceControlEngine != null,
            webSearchEnabled = settings.webSearchEnabled,
            memoryToolEnabled = settings.conversationMemoryEnabled && memoryStore != null
        )

        _uiState.value = VoiceUiSnapshot(
            sessionState = VoiceSessionState.CONNECTING,
            activeProvider = provider,
            subtitleText = "연결 중...",
            nearbyPlacesPopup = _uiState.value.nearbyPlacesPopup,
            sessionId = sid
        )

        val client = clientFactory(provider)
        activeClient = client
        startConnectTimeout(sid)
        startMaxSessionTimer(sid, settings.maxSessionSec)
        client.connect(sid, apiKey, config, this)
        return true
    }

    fun toggleMute() {
        val cur = _uiState.value
        if (!cur.sessionState.isActive) return
        val nextMuted = !cur.isMuted
        audioEngine.setMicUploadPaused(nextMuted)
        _uiState.value = cur.copy(isMuted = nextMuted, isMicLive = !nextMuted && cur.sessionState == VoiceSessionState.LISTENING)
    }

    fun stopSession(reason: String = "manual") {
        synchronized(sessionLock) {
            stopSessionInternal(reason)
        }
    }

    private fun stopSessionInternal(reason: String) {
        sessionSeq.incrementAndGet()
        turnSeq.incrementAndGet()
        connectTimeoutJob?.cancel()
        connectTimeoutJob = null
        idleTimeoutJob?.cancel()
        idleTimeoutJob = null
        maxSessionJob?.cancel()
        maxSessionJob = null
        runCatching { activeClient?.close() }
        activeClient = null
        activeApiKey = ""
        audioEngine.stopAll()
        scheduleEngine.resetSessionMemory()
        weatherEngine?.resetSessionMemory()
        handledToolCallIds.clear()
        currentUserTranscript.clear()
        currentAssistantTranscript.clear()
        currentTurnUsedPrivateSchedule = false
        val preservedPopup = _uiState.value.nearbyPlacesPopup
        _uiState.value = VoiceUiSnapshot(
            sessionState = VoiceSessionState.IDLE,
            nearbyPlacesPopup = preservedPopup
        )
    }

    // ===== RealtimeVoiceListener callbacks (strictly guarded by active sessionId!) =====

    override fun onSessionReady(sessionId: Long) {
        if (sessionId != sessionSeq.get()) return
        connectTimeoutJob?.cancel()
        connectTimeoutJob = null
        val provider = activeSettings.provider
        val micStarted = audioEngine.startMicCapture(
            sampleRateHz = provider.inputSampleRateHz,
            onPcmChunk = { pcm ->
                if (sessionId == sessionSeq.get()) {
                    activeClient?.sendAudioPcm(pcm)
                }
            },
            onAmplitude = { amp ->
                if (sessionId == sessionSeq.get() && _uiState.value.sessionState == VoiceSessionState.LISTENING) {
                    _uiState.value = _uiState.value.copy(amplitude = amp)
                }
            }
        )
        if (!micStarted) {
            onError(sessionId, VoiceConnectionStatus.NETWORK_ERROR, "마이크를 시작할 수 없습니다.")
            return
        }
        _uiState.value = _uiState.value.copy(
            sessionState = VoiceSessionState.LISTENING,
            isMicLive = true,
            subtitleText = "말씀해 주세요..."
        )
        resetIdleTimer(sessionId)
    }

    override fun onAudioDelta(sessionId: Long, pcm24kBytes: ByteArray) {
        if (sessionId != sessionSeq.get()) return
        if (_uiState.value.sessionState == VoiceSessionState.LOCAL_SPEAKING) return

        idleTimeoutJob?.cancel()
        // Pause mic upload while loudspeaker plays AI speech so speaker echo never self-cancels the reply!
        audioEngine.setMicUploadPaused(true)
        if (_uiState.value.sessionState != VoiceSessionState.SPEAKING) {
            _uiState.value = _uiState.value.copy(
                sessionState = VoiceSessionState.SPEAKING,
                isMicLive = false
            )
        }
        audioEngine.playPcm24kChunk(pcm24kBytes) { amp ->
            if (sessionId == sessionSeq.get()) {
                _uiState.value = _uiState.value.copy(
                    sessionState = VoiceSessionState.SPEAKING,
                    amplitude = amp,
                    isMicLive = false
                )
            }
        }
    }

    override fun onUserTranscript(sessionId: Long, text: String) {
        if (sessionId != sessionSeq.get()) return
        resetIdleTimer(sessionId)
        val normalized = text.replace(" ", "")
        if (STOP_PHRASES.any { phrase -> normalized.contains(phrase.replace(" ", "")) }) {
            stopSession("voice_stop_phrase")
            return
        }

        // Direct local voice safeguard for memory deletion phrases
        if (activeSettings.conversationMemoryEnabled && memoryStore != null &&
            MEMORY_CLEAR_ALL_PHRASES.any { normalized.contains(it) }
        ) {
            clearAllConversationMemory()
        }

        if (currentUserTranscript.isNotEmpty()) currentUserTranscript.append(" ")
        currentUserTranscript.append(text.trim())

        // Detect likely search/weather question for early non-blocking visual cue
        val nextState = when {
            activeSettings.webSearchEnabled && (
                normalized.contains("검색") || normalized.contains("공고") || normalized.contains("최근")
                ) -> VoiceSessionState.SEARCHING
            normalized.contains("날씨") || normalized.contains("우산") -> VoiceSessionState.WEATHER_CHECKING
            else -> VoiceSessionState.THINKING
        }
        _uiState.value = _uiState.value.copy(
            sessionState = nextState,
            subtitleText = text.take(80),
            grounding = null
        )
    }

    override fun onAssistantTranscriptDelta(sessionId: Long, delta: String) {
        if (sessionId != sessionSeq.get()) return
        if (_uiState.value.sessionState == VoiceSessionState.LOCAL_SPEAKING) return
        currentAssistantTranscript.append(delta)
        val compact = currentAssistantTranscript.toString().trim().takeLast(120)
        _uiState.value = _uiState.value.copy(subtitleText = compact)
    }

    override fun onGroundingMetadata(sessionId: Long, grounding: VoiceGroundingInfo) {
        if (sessionId != sessionSeq.get()) return
        if (!grounding.hasDisplayableContent) return
        _uiState.value = _uiState.value.copy(grounding = grounding)
    }

    override fun onAssistantTurnComplete(sessionId: Long) {
        if (sessionId != sessionSeq.get()) return
        if (_uiState.value.sessionState == VoiceSessionState.LOCAL_SPEAKING) return

        // Persist compact non-private turn to 30-day on-device conversation memory
        val uText = currentUserTranscript.toString().trim()
        val aText = currentAssistantTranscript.toString().trim()
        if (activeSettings.conversationMemoryEnabled && memoryStore != null && !currentTurnUsedPrivateSchedule) {
            if (uText.isNotBlank() || aText.isNotBlank()) {
                memoryStore.recordTurn(uText, aText, nowMillisProvider())
                refreshMemoryCount()
            }
        }
        currentUserTranscript.clear()
        currentAssistantTranscript.clear()
        currentTurnUsedPrivateSchedule = false

        // Wait for queued PCM audio to finish draining down to the last syllable before resuming mic & LISTENING!
        audioEngine.markAssistantTurnComplete { metrics ->
            if (sessionId == sessionSeq.get() && _uiState.value.sessionState != VoiceSessionState.LOCAL_SPEAKING) {
                val muted = _uiState.value.isMuted
                audioEngine.setMicUploadPaused(muted)
                _uiState.value = _uiState.value.copy(
                    sessionState = VoiceSessionState.LISTENING,
                    amplitude = 0f,
                    isMicLive = !muted,
                    lastTurnMetrics = metrics
                )
                resetIdleTimer(sessionId)
            }
        }
    }

    override fun onUserBargeIn(sessionId: Long) {
        if (sessionId != sessionSeq.get()) return
        turnSeq.incrementAndGet()
        audioEngine.flushPlayback("user_barge_in")
        audioEngine.setMicUploadPaused(_uiState.value.isMuted)
        activeClient?.cancelResponse()
        currentUserTranscript.clear()
        currentAssistantTranscript.clear()
        currentTurnUsedPrivateSchedule = false
        _uiState.value = _uiState.value.copy(
            sessionState = VoiceSessionState.LISTENING,
            amplitude = 0f,
            isMicLive = !_uiState.value.isMuted,
            grounding = null
        )
        resetIdleTimer(sessionId)
    }

    override fun onToolCall(sessionId: Long, callId: String, toolName: String, argumentsJson: String) {
        if (sessionId != sessionSeq.get()) return
        if (callId.isNotBlank() && !handledToolCallIds.add(callId)) {
            return // Ignore duplicate tool call ID within same session
        }
        val activeTurn = turnSeq.get()

        when (toolName) {
            ScheduleQueryEngine.TOOL_NAME -> handleScheduleTool(sessionId, callId, argumentsJson)

            ScheduleQueryEngine.WRITE_TOOL_NAME -> {
                val settingsSnapshot = activeSettings
                scope.launch(ioDispatcher) {
                    val (proposal, responseJson) = scheduleEngine.prepareMutationProposal(callId, argumentsJson, settingsSnapshot)
                    if (sessionId != sessionSeq.get()) return@launch
                    if (proposal != null) {
                        _uiState.value = _uiState.value.copy(
                            pendingCalendarMutation = proposal,
                            subtitleText = "${proposal.action.labelKr} 승인 대기: ${proposal.summaryKr}"
                        )
                    }
                    activeClient?.sendToolResult(callId, toolName, responseJson, true)
                }
            }

            WeatherQueryEngine.TOOL_NAME -> {
                val engine = weatherEngine
                if (engine == null) {
                    activeClient?.sendToolResult(callId, toolName, """{"status":"unavailable"}""", true)
                    return
                }
                _uiState.value = _uiState.value.copy(
                    sessionState = VoiceSessionState.WEATHER_CHECKING,
                    subtitleText = "날씨 확인 중..."
                )
                idleTimeoutJob?.cancel()
                val settingsSnapshot = activeSettings
                scope.launch(ioDispatcher) {
                    val args = engine.parseArgs(argumentsJson)
                    val res = engine.executeToolCall(args, settingsSnapshot)
                    if (sessionId != sessionSeq.get() || activeTurn != turnSeq.get()) return@launch
                    res.grounding?.let { g ->
                        _uiState.value = _uiState.value.copy(grounding = g)
                    }
                    activeClient?.sendToolResult(callId, toolName, res.payloadJson, true)
                }
            }

            NearbyPlaceQueryEngine.TOOL_NAME -> {
                val engine = nearbyPlaceEngine
                if (engine == null) {
                    activeClient?.sendToolResult(callId, toolName, """{"status":"unavailable"}""", true)
                    return
                }
                _uiState.value = _uiState.value.copy(
                    sessionState = VoiceSessionState.SEARCHING,
                    subtitleText = "주변 장소 찾는 중..."
                )
                idleTimeoutJob?.cancel()
                val settingsSnapshot = activeSettings
                val providerSnapshot = settingsSnapshot.provider
                val keySnapshot = activeApiKey
                scope.launch(ioDispatcher) {
                    val res = engine.executeToolCall(argumentsJson, providerSnapshot, keySnapshot, settingsSnapshot)
                    if (sessionId != sessionSeq.get() || activeTurn != turnSeq.get()) return@launch
                    if (res.popup != null) {
                        _uiState.value = _uiState.value.copy(
                            nearbyPlacesPopup = res.popup,
                            subtitleText = "${res.popup.regionName} 주변 ${res.popup.queryTopic} 추천"
                        )
                    }
                    activeClient?.sendToolResult(callId, toolName, res.payloadJson, true)
                }
            }

            DeviceControlEngine.TOOL_NAME -> {
                val engine = deviceControlEngine
                if (engine == null) {
                    activeClient?.sendToolResult(callId, toolName, """{"status":"unavailable"}""", true)
                    return
                }
                scope.launch(ioDispatcher) {
                    val resultJson = engine.executeToolCall(argumentsJson)
                    if (sessionId != sessionSeq.get()) return@launch
                    val msg = runCatching { JSONObject(resultJson).optString("message", "") }.getOrDefault("")
                    if (msg.isNotBlank()) {
                        _uiState.value = _uiState.value.copy(subtitleText = msg)
                    }
                    activeClient?.sendToolResult(callId, toolName, resultJson, true)
                }
            }

            OpenAiWebSearchRunner.TOOL_NAME -> {
                if (!activeSettings.webSearchEnabled) {
                    activeClient?.sendToolResult(
                        callId,
                        toolName,
                        """{"status":"search_disabled","message":"최신 정보 검색 설정이 꺼져 있습니다."}""",
                        true
                    )
                    return
                }
                _uiState.value = _uiState.value.copy(
                    sessionState = VoiceSessionState.SEARCHING,
                    subtitleText = "자료 찾는 중..."
                )
                idleTimeoutJob?.cancel()
                val query = runCatching { JSONObject(argumentsJson).optString("query", "") }.getOrDefault("")
                val keySnapshot = activeApiKey
                scope.launch(ioDispatcher) {
                    val res = webSearchRunner(keySnapshot, query)
                    if (sessionId != sessionSeq.get() || activeTurn != turnSeq.get()) return@launch
                    res.grounding?.let { g ->
                        _uiState.value = _uiState.value.copy(grounding = g)
                    }
                    val payload = JSONObject()
                        .put("status", res.status)
                        .put("summary", res.summaryText)
                        .put("source_count", res.grounding?.sources?.size ?: 0)
                        .toString()
                    activeClient?.sendToolResult(callId, toolName, payload, true)
                }
            }

            BaseConversationMemoryStore.TOOL_NAME -> {
                val store = memoryStore
                val obj = runCatching { JSONObject(argumentsJson) }.getOrNull() ?: JSONObject()
                val action = obj.optString("action", "status").trim().lowercase()
                val count = obj.optInt("count", 1).coerceIn(1, 10)
                val payload = when {
                    store == null || !activeSettings.conversationMemoryEnabled ->
                        JSONObject().put("status", "memory_disabled").put("message", "대화 기억 기능이 꺼져 있습니다.")
                    action == "clear_all" -> {
                        val removed = clearAllConversationMemory()
                        JSONObject().put("status", "cleared_all").put("removed_count", removed)
                            .put("message", "저장된 대화 기억 ${removed}건을 모두 삭제했습니다.")
                    }
                    action == "clear_recent" -> {
                        val removed = store.clearRecent(count, nowMillisProvider())
                        refreshMemoryCount()
                        JSONObject().put("status", "cleared_recent").put("removed_count", removed)
                            .put("message", "최근 대화 기억 ${removed}건을 삭제했습니다.")
                    }
                    else -> {
                        val total = store.listValidMemories(nowMillisProvider()).size
                        refreshMemoryCount()
                        JSONObject().put("status", "ok").put("count", total).put("retention_days", 30)
                            .put("message", "최근 30일 이내 대화 기억이 ${total}건 저장되어 있습니다.")
                    }
                }
                activeClient?.sendToolResult(callId, toolName, payload.toString(), true)
            }

            else -> {
                activeClient?.sendToolResult(callId, toolName, """{"status":"unsupported_tool"}""", true)
            }
        }
    }

    private fun handleScheduleTool(sessionId: Long, callId: String, argumentsJson: String) {
        _uiState.value = _uiState.value.copy(
            sessionState = VoiceSessionState.THINKING,
            subtitleText = "일정을 확인하는 중..."
        )
        idleTimeoutJob?.cancel()

        val args = scheduleEngine.parseArgs(argumentsJson)
        val result = scheduleEngine.executeToolCall(callId, args, activeSettings)
        if (sessionId != sessionSeq.get()) return

        if (!result.speakAgain) {
            currentTurnUsedPrivateSchedule = true
            audioEngine.setMicUploadPaused(true)
            audioEngine.flushPlayback("local_schedule_privacy")
            activeClient?.sendToolResult(
                callId = callId,
                toolName = ScheduleQueryEngine.TOOL_NAME,
                payloadJson = result.cloudPayloadJson,
                triggerModelResponse = false
            )
            if (result.localSpokenText.isNotBlank()) {
                _uiState.value = _uiState.value.copy(
                    sessionState = VoiceSessionState.LOCAL_SPEAKING,
                    subtitleText = result.localSpokenText.take(120),
                    amplitude = 0.55f,
                    isMicLive = false
                )
                audioEngine.speakLocalKorean(result.localSpokenText) {
                    if (sessionId == sessionSeq.get()) {
                        val muted = _uiState.value.isMuted
                        audioEngine.setMicUploadPaused(muted)
                        _uiState.value = _uiState.value.copy(
                            sessionState = VoiceSessionState.LISTENING,
                            amplitude = 0f,
                            isMicLive = !muted
                        )
                        resetIdleTimer(sessionId)
                    }
                }
            } else {
                val muted = _uiState.value.isMuted
                audioEngine.setMicUploadPaused(muted)
                _uiState.value = _uiState.value.copy(sessionState = VoiceSessionState.LISTENING, isMicLive = !muted)
                resetIdleTimer(sessionId)
            }
        } else {
            activeClient?.sendToolResult(
                callId = callId,
                toolName = ScheduleQueryEngine.TOOL_NAME,
                payloadJson = result.cloudPayloadJson,
                triggerModelResponse = true
            )
        }
    }

    override fun onError(sessionId: Long, status: VoiceConnectionStatus, messageKr: String) {
        if (sessionId != sessionSeq.get()) return
        val provider = activeSettings.provider
        setProviderStatus(provider, status)
        synchronized(sessionLock) {
            stopSessionInternal("error_${status.name}")
            _uiState.value = VoiceUiSnapshot(
                sessionState = VoiceSessionState.ERROR,
                activeProvider = provider,
                errorText = messageKr,
                subtitleText = messageKr
            )
        }
        val errSeq = sessionSeq.get()
        scope.launch {
            delay(6_000L)
            if (sessionSeq.get() == errSeq && _uiState.value.sessionState == VoiceSessionState.ERROR) {
                _uiState.value = VoiceUiSnapshot(sessionState = VoiceSessionState.IDLE)
            }
        }
    }

    override fun onClosed(sessionId: Long) {
        if (sessionId != sessionSeq.get()) return
        stopSession("remote_closed")
    }

    private fun startConnectTimeout(sessionId: Long) {
        connectTimeoutJob?.cancel()
        connectTimeoutJob = scope.launch {
            delay(connectTimeoutMs)
            if (sessionId == sessionSeq.get() && _uiState.value.sessionState == VoiceSessionState.CONNECTING) {
                onError(
                    sessionId,
                    VoiceConnectionStatus.NETWORK_ERROR,
                    "음성 서버 응답이 지연되어 연결을 종료했습니다. 모델 또는 네트워크를 확인해 주세요."
                )
            }
        }
    }

    private fun resetIdleTimer(sessionId: Long) {
        idleTimeoutJob?.cancel()
        val timeoutMs = (activeSettings.idleTimeoutSec.coerceIn(5, 120)) * 1000L
        idleTimeoutJob = scope.launch {
            delay(timeoutMs)
            if (sessionId == sessionSeq.get() && _uiState.value.sessionState == VoiceSessionState.LISTENING) {
                stopSession("idle_timeout")
            }
        }
    }

    private fun startMaxSessionTimer(sessionId: Long, maxSec: Int) {
        maxSessionJob?.cancel()
        val maxMs = (maxSec.coerceIn(30, 900)) * 1000L
        maxSessionJob = scope.launch {
            delay(maxMs)
            if (sessionId == sessionSeq.get()) {
                stopSession("max_session_timeout")
            }
        }
    }
}
