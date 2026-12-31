package com.personal.foldbento.voice

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import dev.mori.b4.MoriMotion
import dev.mori.b4.MoriTurn
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V390MoriWidgetTest {

    @Test
    fun mapVoiceStateToMoriMode_coversAllStates() {
        assertEquals(MoriMotion.Mode.IDLE, mapVoiceStateToMoriMode(VoiceSessionState.IDLE))
        assertEquals(MoriMotion.Mode.CONNECTING, mapVoiceStateToMoriMode(VoiceSessionState.CONNECTING))
        assertEquals(MoriMotion.Mode.LISTENING, mapVoiceStateToMoriMode(VoiceSessionState.LISTENING))
        assertEquals(MoriMotion.Mode.THINKING, mapVoiceStateToMoriMode(VoiceSessionState.THINKING))
        assertEquals(MoriMotion.Mode.THINKING, mapVoiceStateToMoriMode(VoiceSessionState.SEARCHING))
        assertEquals(MoriMotion.Mode.THINKING, mapVoiceStateToMoriMode(VoiceSessionState.WEATHER_CHECKING))
        assertEquals(MoriMotion.Mode.SPEAKING, mapVoiceStateToMoriMode(VoiceSessionState.SPEAKING))
        assertEquals(MoriMotion.Mode.SPEAKING, mapVoiceStateToMoriMode(VoiceSessionState.LOCAL_SPEAKING))
        assertEquals(MoriMotion.Mode.ERROR, mapVoiceStateToMoriMode(VoiceSessionState.ERROR))
    }

    @Test
    fun computeMoriMicActive_tracksRealCaptureAndBargeIn() {
        val speakingCloud = VoiceUiSnapshot(
            sessionState = VoiceSessionState.SPEAKING,
            activeProvider = VoiceProvider.GEMINI_LIVE,
            isMuted = false
        )
        assertTrue(computeMoriMicActive(speakingCloud, isAudioRecordCapturing = true))
        assertFalse(computeMoriMicActive(speakingCloud, isAudioRecordCapturing = false))
        assertFalse(computeMoriMicActive(speakingCloud.copy(isMuted = true), isAudioRecordCapturing = true))

        val idle = VoiceUiSnapshot(sessionState = VoiceSessionState.IDLE)
        assertFalse(computeMoriMicActive(idle, isAudioRecordCapturing = true))

        val localListening = VoiceUiSnapshot(
            sessionState = VoiceSessionState.LISTENING,
            activeProvider = VoiceProvider.LOCAL_GEMMA
        )
        val localSpeaking = localListening.copy(sessionState = VoiceSessionState.LOCAL_SPEAKING)
        assertTrue(computeMoriMicActive(localListening, isAudioRecordCapturing = false))
        assertFalse(computeMoriMicActive(localSpeaking, isAudioRecordCapturing = false))
    }

    @Test
    fun defaults_keepEmptyHomeDoubleTapOffAndMoriDefaultsSafe() {
        val vs = VoiceSettings()
        assertFalse(vs.moriEmptyHomeDoubleTap)

        val blk = DashboardBlock(
            id = "m1",
            foldMode = FoldMode.COVER,
            tabId = "home",
            column = 0,
            order = 0,
            widthSpan = 1,
            type = BlockType.MORI_VOICE_CARD,
            title = "모리 · 음성 대화"
        )
        assertEquals(1.0f, blk.moriMouthStrength, 0.0001f)
        assertFalse(blk.moriReducedMotion)
        assertEquals(0, blk.moriSyncOffsetMs)
    }

    @Test
    fun pcmPlaybackPump_observerFeedsExactAcceptedBytesToMoriTurn() {
        val events = mutableListOf<String>()
        var turn: MoriTurn? = null
        var acceptedTotal = 0
        val drainedLatch = CountDownLatch(1)

        val sink = object : PcmAudioSink {
            override fun startIfNeeded(): Boolean = true
            override fun writeBlocking(data: ByteArray, offset: Int, length: Int): Int = length
            override fun pauseAndFlush() {}
            override fun release() {}
        }
        val observer = object : PcmPlaybackObserver {
            override fun onTurnBegin(turnGen: Long) {
                events.add("begin")
                turn = MoriTurn(24_000, 1)
            }
            override fun onBytesWritten(turnGen: Long, data: ByteArray, offset: Int, acceptedBytes: Int) {
                events.add("write:$acceptedBytes")
                acceptedTotal += acceptedBytes
                turn?.acceptBytes(data, offset, acceptedBytes)
            }
            override fun onTurnWritesCompleted(turnGen: Long) {
                events.add("writes_done")
                turn?.endOfWrites()
            }
            override fun onTurnDrained(turnGen: Long) {
                events.add("drained")
            }
            override fun onTurnCancelled(turnGen: Long) {
                events.add("cancelled")
                turn?.cancel()
            }
        }

        val pump = PcmPlaybackPump(
            sink = sink,
            preBufferMs = 0,
            sampleRateHz = 24_000,
            gainProvider = { 1.0f },
            tailDrainMs = 0L,
            observer = observer
        )

        // Generate 40ms of 440Hz sine PCM16 (960 samples = 1920 bytes)
        val pcm = ByteArray(1920)
        for (i in 0 until 960) {
            val s = (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / 24_000.0) * 16000.0).toInt().toShort()
            pcm[i * 2] = (s.toInt() and 0xFF).toByte()
            pcm[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
        }

        pump.enqueueChunk(pcm) {}
        pump.markTurnComplete { drainedLatch.countDown() }
        assertTrue(drainedLatch.await(3, TimeUnit.SECONDS))
        pump.shutdown()

        assertEquals(1920, acceptedTotal)
        assertTrue(events.contains("begin"))
        assertTrue(events.contains("write:1920"))
        assertTrue(events.contains("writes_done"))
        assertTrue(events.contains("drained"))
    }

    @Test
    fun decodeWavToPcm16Mono24k_resamples16kMonoAnd48kStereoCleanly() {
        fun buildWav(sampleRate: Int, channels: Int, frames: Int): ByteArray {
            val dataSize = frames * channels * 2
            val out = java.io.ByteArrayOutputStream()
            fun w4(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
            fun w32(v: Int) {
                out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
                out.write((v ushr 16) and 0xFF); out.write((v ushr 24) and 0xFF)
            }
            fun w16(v: Int) {
                out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
            }
            w4("RIFF"); w32(36 + dataSize); w4("WAVE")
            w4("fmt "); w32(16); w16(1); w16(channels); w32(sampleRate)
            w32(sampleRate * channels * 2); w16(channels * 2); w16(16)
            w4("data"); w32(dataSize)
            for (i in 0 until frames) {
                val sample = (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 12000.0).toInt()
                repeat(channels) { w16(sample) }
            }
            return out.toByteArray()
        }

        // 16kHz mono 0.1s (1600 frames) -> 24kHz mono (2400 frames = 4800 bytes)
        val wav16k = buildWav(16_000, 1, 1600)
        val pcmFrom16k = decodeWavToPcm16Mono24k(wav16k)
        assertTrue(pcmFrom16k != null && pcmFrom16k.size == 4800)

        // 48kHz stereo 0.1s (4800 frames) -> 24kHz mono (2400 frames = 4800 bytes)
        val wav48kStereo = buildWav(48_000, 2, 4800)
        val pcmFrom48k = decodeWavToPcm16Mono24k(wav48kStereo)
        assertTrue(pcmFrom48k != null && pcmFrom48k.size == 4800)

        // Invalid WAV returns null safely
        assertTrue(decodeWavToPcm16Mono24k(ByteArray(10)) == null)
    }
}
