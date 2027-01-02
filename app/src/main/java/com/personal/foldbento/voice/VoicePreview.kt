package com.personal.foldbento.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File

data class VoicePreviewUi(val voice: String = "", val loading: Boolean = false, val playing: Boolean = false, val message: String = "")

/**
 * Lets the user hear a voice before choosing it. One short live session per voice, without microphone, tools,
 * calendar or memory; the audio is kept in the cache, so hearing it again costs nothing.
 */
class VoicePreviewer(
    private val audio: VoiceAudioEngine,
    private val cacheDir: File,
    private val scope: CoroutineScope,
    private val timeoutMs: Long = 15_000L,
    private val newClient: (VoiceProvider) -> RealtimeVoiceClient? = {
        when (it) {
            VoiceProvider.GEMINI_LIVE -> GeminiLiveClient()
            VoiceProvider.OPENAI_REALTIME -> OpenAiRealtimeClient()
            VoiceProvider.LOCAL_GEMMA -> null
        }
    }
) {
    private val _ui = MutableStateFlow(VoicePreviewUi())
    val ui: StateFlow<VoicePreviewUi> = _ui.asStateFlow()

    private val lock = Any()
    private var run = 0L
    private var client: RealtimeVoiceClient? = null
    private var timer: Job? = null
    private var ownsAudio = false

    fun play(provider: VoiceProvider, model: String, voice: String, apiKey: String, gain: Float) {
        stop()
        val option = VoiceCatalog.of(provider).firstOrNull { it.id == voice } ?: return
        val file = File(cacheDir, "${provider.name}_${model}_${option.id}_2.pcm".replace(Regex("[^A-Za-z0-9._-]"), "_"))
        val saved = file.takeIf { it.length() > MIN_BYTES }?.let { f -> runCatching { f.readBytes() }.getOrNull() }
        if (saved == null && apiKey.isBlank()) {
            _ui.value = VoicePreviewUi(voice, message = "API 키를 먼저 등록해 주세요.")
            return
        }
        val id = synchronized(lock) { ownsAudio = true; ++run }
        if (!audio.requestAudioFocus { stop() }) {
            finish(id, "다른 앱이 소리를 쓰고 있어요.")
            return
        }
        audio.setOutputGain(gain)
        if (saved != null) {
            _ui.value = VoicePreviewUi(voice, playing = true)
            audio.appendSpokenText(SAMPLE)
            for (at in saved.indices step CHUNK_BYTES) audio.playPcm24kChunk(saved.copyOfRange(at, minOf(at + CHUNK_BYTES, saved.size))) {}
            audio.markAssistantTurnComplete { later(id) }
            return
        }
        val session = newClient(provider) ?: return finish(id, "이 목소리는 미리 들을 수 없어요.")
        _ui.value = VoicePreviewUi(voice, loading = true)
        val heard = ByteArrayOutputStream()
        synchronized(lock) {
            client = session
            timer = scope.launch {
                delay(timeoutMs)
                finish(id, "응답이 없어요. 잠시 뒤 다시 눌러 주세요.")
            }
        }
        session.connect(
            id, apiKey,
            VoiceSessionConfig(
                provider = provider, model = model, voice = voice,
                systemInstruction = "너는 성우다. 사용자가 준 한국어 문장을 자연스럽게 그대로 한 번만 읽는다. 다른 말은 덧붙이지 않는다.",
                scheduleToolEnabled = false, weatherToolEnabled = false, nearbyPlacesToolEnabled = false,
                deviceControlToolEnabled = false, memoryToolEnabled = false, phoneToolsEnabled = false
            ),
            object : RealtimeVoiceListener {
                override fun onSessionReady(sessionId: Long) {
                    if (current(id)) session.sendText(SAMPLE)
                }

                override fun onAudioDelta(sessionId: Long, pcm24kBytes: ByteArray) {
                    if (!current(id)) return
                    if (heard.size() == 0) _ui.value = VoicePreviewUi(voice, playing = true)
                    heard.write(pcm24kBytes)
                    audio.playPcm24kChunk(pcm24kBytes) {}
                }

                override fun onAssistantTranscriptDelta(sessionId: Long, delta: String) {
                    if (current(id)) audio.appendSpokenText(delta)
                }

                override fun onAssistantTurnComplete(sessionId: Long) {
                    if (!current(id)) return
                    if (heard.size() <= MIN_BYTES) return later(id, "소리를 받지 못했어요. 다시 눌러 주세요.")
                    endConnection()
                    val pcm = heard.toByteArray()
                    scope.launch(Dispatchers.IO) {
                        runCatching {
                            cacheDir.mkdirs()
                            val part = File(cacheDir, file.name + ".part")
                            part.writeBytes(pcm)
                            part.renameTo(file)
                        }
                    }
                    audio.markAssistantTurnComplete { later(id) }
                }

                override fun onError(sessionId: Long, status: VoiceConnectionStatus, messageKr: String) = later(id, messageKr)
                override fun onClosed(sessionId: Long) = later(id, "연결이 끊겼어요. 다시 눌러 주세요.")
                override fun onUserTranscript(sessionId: Long, text: String) = Unit
                override fun onUserBargeIn(sessionId: Long) = Unit
                override fun onToolCall(sessionId: Long, callId: String, toolName: String, argumentsJson: String) = Unit
            }
        )
    }

    fun stop() {
        finish(synchronized(lock) { run })
    }

    private fun current(id: Long) = synchronized(lock) { ownsAudio && run == id }

    private fun endConnection() {
        val (old, job) = synchronized(lock) { (client to timer).also { client = null; timer = null } }
        job?.cancel()
        old?.close()
    }

    /** Network and playback threads end a preview on [scope], so it cannot cut into the next one being started. */
    private fun later(id: Long, message: String = "") {
        scope.launch { finish(id, message) }
    }

    /** Only releases the audio this preview took; a conversation that started later keeps its own. */
    private fun finish(id: Long, message: String = "") {
        synchronized(lock) {
            if (!ownsAudio || run != id) return
            ownsAudio = false
        }
        endConnection()
        audio.stopAll()
        _ui.value = VoicePreviewUi(_ui.value.voice, message = message)
    }

    companion object {
        const val SAMPLE = "안녕하세요, 반가워요. 오늘 하루는 어땠어요? 편하게 이야기해 주세요."
        private const val CHUNK_BYTES = 4_800
        private const val MIN_BYTES = 24_000
    }
}
