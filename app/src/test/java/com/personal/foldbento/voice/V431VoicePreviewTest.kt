package com.personal.foldbento.voice

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.ui.resolveEffectiveMoriVoiceSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V431VoicePreviewTest {
    private class Audio : VoiceAudioEngine {
        var bytes = 0; var stops = 0; var gainSet = 0f; var drained: ((VoiceAudioTurnMetrics) -> Unit)? = null
        override fun hasRecordPermission() = true
        override fun requestAudioFocus(onFocusLost: () -> Unit) = true
        override fun setOutputGain(gain: Float) { gainSet = gain }
        override fun startMicCapture(sampleRateHz: Int, onPcmChunk: (ByteArray) -> Unit, onAmplitude: (Float) -> Unit): Boolean =
            throw AssertionError("a preview must never open the microphone")
        override fun setMicUploadPaused(paused: Boolean) = Unit
        override fun playPcm24kChunk(pcm16Bytes: ByteArray, onAmplitude: (Float) -> Unit) { bytes += pcm16Bytes.size }
        override fun markAssistantTurnComplete(onDrained: (VoiceAudioTurnMetrics) -> Unit) { drained = onDrained }
        override fun flushPlayback(reason: String) = Unit
        override fun speakLocalKorean(text: String, onDone: () -> Unit) = Unit
        override fun stopAll() { stops++ }
    }

    private class Client : RealtimeVoiceClient {
        lateinit var config: VoiceSessionConfig; lateinit var listener: RealtimeVoiceListener
        var id = 0L; var said = ""; var closed = false
        override fun connect(sessionId: Long, apiKey: String, config: VoiceSessionConfig, listener: RealtimeVoiceListener) {
            id = sessionId; this.config = config; this.listener = listener
        }
        override fun sendAudioPcm(pcm16Bytes: ByteArray) = Unit
        override fun sendText(text: String) { said = text }
        override fun sendToolResult(callId: String, toolName: String, payloadJson: String, triggerModelResponse: Boolean) = Unit
        override fun cancelResponse() = Unit
        override fun close() { closed = true }
    }

    private val dir = File.createTempFile("voice", "").let { it.delete(); File(it.path + "d") }
    private val job = Job()
    private val audio = Audio()
    private val clients = mutableListOf<Client>()
    private val previewer = VoicePreviewer(audio, dir, CoroutineScope(Dispatchers.Unconfined + job)) { Client().also(clients::add) }

    private fun play(voice: String = "Sulafat", key: String = "k") =
        previewer.play(VoiceProvider.GEMINI_LIVE, "gemini-live-1", voice, key, 1.25f)

    private fun saved(voice: String) = File(dir, "GEMINI_LIVE_gemini-live-1_$voice.pcm")

    @After fun clean() { job.cancel(); dir.deleteRecursively() }

    @Test fun thirtyGeminiVoicesInTwoGroups() {
        val all = VoiceCatalog.gemini
        assertEquals(30, all.map { it.id }.distinct().size)
        assertEquals(14, all.count { it.female == true })
        assertEquals(16, all.count { it.female == false })
        assertTrue(all.all { it.hintKr.isNotBlank() })
        // Voices chosen in earlier versions are still there.
        assertTrue(listOf("Kore", "Aoede", "Puck", "Charon", "Fenrir", "Leda", "Orus", "Zephyr").all { it in VoiceProvider.GEMINI_LIVE.supportedVoices })
        assertTrue(listOf("marin", "cedar", "alloy", "coral", "shimmer", "verse").all { it in VoiceProvider.OPENAI_REALTIME.supportedVoices })
    }

    @Test fun firstListenUsesTheNetworkOnceThenTheSavedSound() {
        play()
        val c = clients.single()
        assertTrue(previewer.ui.value.loading)
        assertEquals("Sulafat", c.config.voice)
        assertFalse(c.config.scheduleToolEnabled || c.config.memoryToolEnabled || c.config.deviceControlToolEnabled || c.config.webSearchEnabled)
        c.listener.onSessionReady(c.id)
        assertEquals(VoicePreviewer.SAMPLE, c.said)
        repeat(3) { c.listener.onAudioDelta(c.id, ByteArray(20_000)) }
        assertTrue(previewer.ui.value.playing)
        c.listener.onAssistantTurnComplete(c.id)
        assertTrue(c.closed)
        audio.drained!!(VoiceAudioTurnMetrics())
        assertFalse(previewer.ui.value.playing)
        val until = System.currentTimeMillis() + 5_000
        while (!saved("Sulafat").exists() && System.currentTimeMillis() < until) Thread.sleep(10)
        audio.bytes = 0
        play(key = "")
        assertEquals(1, clients.size)
        assertEquals(60_000, audio.bytes)
    }

    @Test fun anotherVoiceReplacesTheFirstAndLateSoundIsIgnored() {
        play("Kore"); play("Puck")
        val (a, b) = clients
        assertTrue(a.closed)
        a.listener.onAudioDelta(a.id, ByteArray(9_000))
        a.listener.onError(a.id, VoiceConnectionStatus.NETWORK_ERROR, "x")
        assertEquals(0, audio.bytes)
        assertEquals("Puck", previewer.ui.value.voice)
        assertTrue(previewer.ui.value.loading)
        previewer.stop()
        assertTrue(b.closed)
        assertFalse(previewer.ui.value.loading)
    }

    @Test fun failuresAreToldAndNeverSaved() {
        play(key = "")
        assertTrue(previewer.ui.value.message.contains("API 키"))
        play()
        val c = clients.single()
        c.listener.onAudioDelta(c.id, ByteArray(30_000))
        c.listener.onError(c.id, VoiceConnectionStatus.QUOTA_EXCEEDED, "한도 초과")
        assertEquals("한도 초과", previewer.ui.value.message)
        assertFalse(saved("Sulafat").exists())
    }

    @Test fun stoppingWithNothingPlayingLeavesAConversationAlone() {
        previewer.stop()
        assertEquals(0, audio.stops)
        play(); previewer.stop(); previewer.stop()
        assertEquals(1, audio.stops)
    }

    @Test fun textMessagesFollowEachProvidersFormat() {
        assertEquals("안녕", JSONObject(GeminiLiveClient.buildTextInputJson("안녕")).getJSONObject("realtimeInput").getString("text"))
        val item = JSONObject(OpenAiRealtimeClient.buildTextItemJson("안녕")).getJSONObject("item")
        assertEquals("user", item.getString("role"))
        assertEquals("input_text", item.getJSONArray("content").getJSONObject(0).getString("type"))
    }

    @Test fun widgetVoiceWinsOnlyForItsOwnProvider() {
        val base = VoiceSettings(geminiVoice = "Leda")
        val block = DashboardBlock(id = "m", foldMode = com.personal.foldbento.model.FoldMode.MAIN, tabId = "t", type = BlockType.MORI_VOICE_CARD, title = "모리", moriVoiceOverride = "Achernar")
        assertEquals("Achernar", resolveEffectiveMoriVoiceSettings(base, block).activeVoice())
        assertEquals("Leda", resolveEffectiveMoriVoiceSettings(base, block.copy(moriVoiceOverride = "marin")).activeVoice())
        assertEquals("Leda", resolveEffectiveMoriVoiceSettings(base, block.copy(moriVoiceOverride = "")).activeVoice())
    }
}
