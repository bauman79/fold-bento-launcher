package com.personal.foldbento.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import dev.mori.b4.KoreanVisemeMapper
import dev.mori.b4.MoriSpeechPlan
import dev.mori.b4.MoriTurn
import dev.mori.b4.MoriViseme
import dev.mori.b4.TtsRangeMark
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Non-blocking observer for actual accepted PCM16 writes on the single output AudioTrack.
 */
interface PcmPlaybackObserver {
    fun onTurnBegin(turnGen: Long)
    fun onBytesWritten(turnGen: Long, data: ByteArray, offset: Int, acceptedBytes: Int)
    fun onTurnWritesCompleted(turnGen: Long)
    fun onTurnDrained(turnGen: Long)
    fun onTurnCancelled(turnGen: Long)
}

/**
 * Audio I/O abstraction (permits pure-JVM unit tests without Android audio hardware).
 */
interface VoiceAudioEngine {
    val moriActiveTurn: StateFlow<MoriTurn?>
        get() = MutableStateFlow(null)
    val isMicActivelyCapturing: StateFlow<Boolean>
        get() = MutableStateFlow(false)

    fun hasRecordPermission(): Boolean
    fun requestAudioFocus(onFocusLost: () -> Unit): Boolean
    fun setOutputGain(gain: Float) {}
    fun startMicCapture(sampleRateHz: Int, onPcmChunk: (ByteArray) -> Unit, onAmplitude: (Float) -> Unit): Boolean
    fun setMicUploadPaused(paused: Boolean)
    fun playPcm24kChunk(pcm16Bytes: ByteArray, onAmplitude: (Float) -> Unit)
    fun markAssistantTurnComplete(onDrained: (VoiceAudioTurnMetrics) -> Unit = {}) {
        onDrained(VoiceAudioTurnMetrics())
    }
    /** Transcript of the reply being played, in order. Used only to shape the avatar's lips. */
    fun appendSpokenText(text: String) {}
    fun flushPlayback(reason: String = "barge_in")
    fun speakLocalKorean(text: String, onDone: () -> Unit)
    /** The phone's own voice should sound like a man from the next sentence on. */
    fun setLocalVoiceMale(male: Boolean) {}
    fun playTestTone(onResult: (String) -> Unit = {}) {}
    fun stopAll()
}

/**
 * Pure PCM16 little-endian gain booster with smooth tanh soft-limiting so boosted speech
 * sounds clear and full on phone speakers without harsh digital clipping or integer wrap-around.
 */
internal fun applyPcm16Gain(pcm16Bytes: ByteArray, gain: Float): ByteArray {
    val g = gain.coerceIn(0.5f, 2.2f)
    if (kotlin.math.abs(g - 1.0f) < 0.02f || pcm16Bytes.size < 2) return pcm16Bytes
    val out = ByteArray(pcm16Bytes.size)
    var i = 0
    while (i + 1 < pcm16Bytes.size) {
        val lo = pcm16Bytes[i].toInt() and 0xFF
        val hi = pcm16Bytes[i + 1].toInt()
        val sample = (hi shl 8) or lo
        val scaled = (sample / 32768.0) * g
        val limited = if (kotlin.math.abs(scaled) > 0.78) {
            tanh(scaled * 1.12)
        } else {
            scaled
        }
        val clamped = (limited * 32767.0).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        out[i] = (clamped and 0xFF).toByte()
        out[i + 1] = ((clamped shr 8) and 0xFF).toByte()
        i += 2
    }
    return out
}

internal fun computePcm16Rms(bytes: ByteArray): Float {
    if (bytes.size < 2) return 0f
    var sumSq = 0.0
    var samples = 0
    var i = 0
    while (i + 1 < bytes.size) {
        val lo = bytes[i].toInt() and 0xFF
        val hi = bytes[i + 1].toInt()
        val sample = (hi shl 8) or lo
        val norm = sample / 32768.0
        sumSq += norm * norm
        samples++
        i += 2
    }
    if (samples == 0) return 0f
    return (sqrt(sumSq / samples).toFloat() * 3.2f).coerceIn(0f, 1f)
}

/** Sample rate from the WAV header, 0 if missing. TTS range marks count frames at this rate. */
internal fun wavSampleRateHz(wav: ByteArray): Int {
    var pos = 12
    fun u32(o: Int) = (0..3).fold(0) { acc, i -> acc or ((wav[o + i].toInt() and 0xFF) shl (8 * i)) }
    while (pos + 16 <= wav.size) {
        if (String(wav, pos, 4, Charsets.US_ASCII) == "fmt ") return u32(pos + 12)
        val len = u32(pos + 4)
        if (len < 0) return 0
        pos += 8 + len + (len and 1)
        if (pos < 0) return 0
    }
    return 0
}

/**
 * Decodes a standard RIFF/WAVE PCM16 buffer (mono or stereo, any sample rate 8–96 kHz)
 * into little-endian 24kHz mono PCM16 bytes so local TTS output can play through the
 * single shared AudioTrack + PcmPlaybackPump + MoriTurn lip-sync pipeline.
 */
internal fun decodeWavToPcm16Mono24k(wavBytes: ByteArray, targetRateHz: Int = 24_000): ByteArray? {
    if (wavBytes.size < 44) return null
    fun u16(off: Int): Int = (wavBytes[off].toInt() and 0xFF) or ((wavBytes[off + 1].toInt() and 0xFF) shl 8)
    fun u32(off: Int): Long = (wavBytes[off].toLong() and 0xFFL) or
        ((wavBytes[off + 1].toLong() and 0xFFL) shl 8) or
        ((wavBytes[off + 2].toLong() and 0xFFL) shl 16) or
        ((wavBytes[off + 3].toLong() and 0xFFL) shl 24)
    fun tag(off: Int): String = String(wavBytes, off, 4, Charsets.US_ASCII)

    if (tag(0) != "RIFF" || tag(8) != "WAVE") return null

    var audioFormat = 0
    var numChannels = 0
    var sampleRate = 0
    var bitsPerSample = 0
    var dataOffset = -1
    var dataSize = 0

    var pos = 12
    while (pos + 8 <= wavBytes.size) {
        val chunkId = tag(pos)
        val chunkLen = u32(pos + 4).toInt().coerceAtLeast(0)
        val payloadStart = pos + 8
        if (payloadStart > wavBytes.size) break
        val safeLen = minOf(chunkLen, wavBytes.size - payloadStart)
        when (chunkId) {
            "fmt " -> if (safeLen >= 16) {
                audioFormat = u16(payloadStart)
                numChannels = u16(payloadStart + 2)
                sampleRate = u32(payloadStart + 4).toInt()
                bitsPerSample = u16(payloadStart + 14)
            }
            "data" -> {
                dataOffset = payloadStart
                dataSize = safeLen
                break
            }
        }
        val advance = 8 + chunkLen + (chunkLen and 1)
        if (advance <= 0) break
        pos += advance
    }

    if (audioFormat != 1 || bitsPerSample != 16 || numChannels !in 1..2 || sampleRate !in 8000..96000) {
        return null
    }
    if (dataOffset < 0 || dataSize < 2 * numChannels) return null

    val bytesPerFrame = 2 * numChannels
    val srcFrames = dataSize / bytesPerFrame
    if (srcFrames <= 0) return null

    // Extract mono ShortArray
    val mono = ShortArray(srcFrames)
    for (i in 0 until srcFrames) {
        val off = dataOffset + i * bytesPerFrame
        val l = (wavBytes[off].toInt() and 0xFF) or (wavBytes[off + 1].toInt() shl 8)
        if (numChannels == 1) {
            mono[i] = l.toShort()
        } else {
            val r = (wavBytes[off + 2].toInt() and 0xFF) or (wavBytes[off + 3].toInt() shl 8)
            mono[i] = ((l + r) / 2).toShort()
        }
    }

    if (sampleRate == targetRateHz) {
        val out = ByteArray(srcFrames * 2)
        for (i in 0 until srcFrames) {
            val s = mono[i].toInt()
            out[i * 2] = (s and 0xFF).toByte()
            out[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        return out
    }

    // Linear interpolation resample to 24kHz mono
    val dstFrames = ((srcFrames.toLong() * targetRateHz) / sampleRate).toInt().coerceAtLeast(1)
    val out = ByteArray(dstFrames * 2)
    val ratio = sampleRate.toDouble() / targetRateHz.toDouble()
    for (i in 0 until dstFrames) {
        val srcPos = i * ratio
        val idx = srcPos.toInt().coerceIn(0, srcFrames - 1)
        val next = (idx + 1).coerceAtMost(srcFrames - 1)
        val frac = srcPos - idx
        val interp = (mono[idx] * (1.0 - frac) + mono[next] * frac).roundToInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        out[i * 2] = (interp and 0xFF).toByte()
        out[i * 2 + 1] = ((interp shr 8) and 0xFF).toByte()
    }
    return out
}

/**
 * Low-level PCM output sink abstraction (implemented by Android AudioTrack & JVM mock sinks for Section 5 testing).
 */
interface PcmAudioSink {
    fun startIfNeeded(): Boolean
    fun writeBlocking(data: ByteArray, offset: Int, length: Int): Int
    fun pauseAndFlush()
    fun getUnderrunCount(): Int = 0
    fun release()
}

/**
 * Dedicated-thread, bounded, jitter-buffered PCM16 24kHz streaming playback pump (Live Search Spec Section 5.2):
 * - Decouples AudioTrack writes completely from OkHttp WebSocket callback & Compose UI threads.
 * - Pre-buffers ~100ms (4,800 bytes @ 24kHz mono PCM16) per turn to absorb network jitter without underruns,
 *   while immediately flushing shorter turns when `markTurnComplete()` arrives so short replies never stall.
 * - Preserves 16-bit little-endian sample alignment across odd-length chunks via 1-byte carry-over.
 * - Loops on partial `writeBlocking` returns until all bytes are written or cancelled.
 * - Tracks generation (`turnGen`) so barge-in/cancel instantly drops old turn audio without touching the next turn.
 * - Emits anonymized monotonic `VoiceAudioTurnMetrics` on turn completion or cancel.
 */
class PcmPlaybackPump(
    private val sink: PcmAudioSink,
    private val preBufferMs: Int = 100,
    private val sampleRateHz: Int = 24_000,
    private val monotonicClockMs: () -> Long = { System.nanoTime() / 1_000_000L },
    private val gainProvider: () -> Float = { 1.25f },
    private val tailDrainMs: Long = 60L,
    private val useAudioThreadPriority: Boolean = false,
    private val observer: PcmPlaybackObserver? = null
) {
    companion object {
        private const val MAX_QUEUE_ITEMS = 256
    }

    private sealed class QueueEvent(val turnGen: Long) {
        class PcmChunk(turnGen: Long, val bytes: ByteArray, val onAmplitude: (Float) -> Unit) : QueueEvent(turnGen)
        class TurnComplete(turnGen: Long, val onDrained: (VoiceAudioTurnMetrics) -> Unit) : QueueEvent(turnGen)
        class Shutdown(turnGen: Long) : QueueEvent(turnGen)
    }

    private val preBufferBytes: Int = ((sampleRateHz * 2) * preBufferMs / 1000).coerceAtLeast(0).let { it - (it % 2) }
    private val queue = LinkedBlockingQueue<QueueEvent>(MAX_QUEUE_ITEMS)
    private val turnGen = AtomicLong(1L)
    private val turnCounter = AtomicInteger(0)
    private val running = AtomicBoolean(false)
    private val lifecycleLock = Any()

    @Volatile
    private var workerThread: Thread? = null

    @Volatile
    private var lastMetrics: VoiceAudioTurnMetrics = VoiceAudioTurnMetrics(preBufferMs = preBufferMs)

    fun latestMetrics(): VoiceAudioTurnMetrics = lastMetrics

    fun start() {
        synchronized(lifecycleLock) {
            if (running.get() && workerThread?.isAlive == true) return
            // Purge any leftover Shutdown poison pills from a prior shutdown() call!
            queue.removeIf { it is QueueEvent.Shutdown }
            running.set(true)
            val t = Thread({ runLoop() }, "foldbento-voice-play")
            workerThread = t
            t.start()
        }
    }

    fun enqueueChunk(pcm16Bytes: ByteArray, onAmplitude: (Float) -> Unit) {
        if (pcm16Bytes.isEmpty()) return
        if (!running.get() || workerThread?.isAlive != true) start()
        val gen = turnGen.get()
        // If queue is completely saturated (abnormal burst), drop oldest chunk so playback stays low-latency
        if (!queue.offer(QueueEvent.PcmChunk(gen, pcm16Bytes, onAmplitude))) {
            queue.poll()
            queue.offer(QueueEvent.PcmChunk(gen, pcm16Bytes, onAmplitude))
        }
    }

    fun markTurnComplete(onDrained: (VoiceAudioTurnMetrics) -> Unit) {
        if (!running.get() || workerThread?.isAlive != true) {
            onDrained(lastMetrics)
            return
        }
        val gen = turnGen.get()
        queue.offer(QueueEvent.TurnComplete(gen, onDrained))
    }

    /**
     * Immediately interrupts current turn audio (barge-in, screen lock, or session stop)
     * without clearing chunks that arrive for the subsequent turn.
     */
    fun cancelCurrentTurn(reason: String) {
        val oldGen = turnGen.getAndIncrement()
        queue.removeIf { it.turnGen <= oldGen }
        runCatching { observer?.onTurnCancelled(oldGen) }
        sink.pauseAndFlush()
        lastMetrics = lastMetrics.copy(cancelReason = reason)
    }

    fun shutdown() {
        val threadToJoin: Thread?
        val prevGen: Long
        synchronized(lifecycleLock) {
            prevGen = turnGen.getAndIncrement()
            running.set(false)
            queue.clear()
            threadToJoin = workerThread
            if (threadToJoin != null && threadToJoin.isAlive) {
                queue.offer(QueueEvent.Shutdown(prevGen + 1L))
            }
            workerThread = null
        }
        runCatching { observer?.onTurnCancelled(prevGen) }
        sink.pauseAndFlush()
        runCatching { threadToJoin?.join(450L) }
        // Guarantee queue is completely empty after worker exit (zero leftover Shutdown pills!)
        synchronized(lifecycleLock) {
            if (!running.get()) {
                queue.clear()
            }
        }
        sink.release()
    }

    private fun runLoop() {
        try {
            runLoopBody()
        } finally {
            synchronized(lifecycleLock) {
                if (workerThread === Thread.currentThread()) {
                    running.set(false)
                    workerThread = null
                }
            }
        }
    }

    private fun runLoopBody() {
        if (useAudioThreadPriority) {
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
        }

        val pendingPreBuffer = ByteArrayOutputStream()
        var carryByte: Byte? = null
        var activeGen = -1L
        var playingStarted = false
        var turnIdx = 0
        var firstArrivalMs = 0L
        var playStartMs = 0L
        var startUnderruns = 0
        var bytesQueued = 0L
        var bytesWritten = 0L
        var partialWrites = 0

        fun resetTurnBuffers() {
            pendingPreBuffer.reset()
            carryByte = null
            playingStarted = false
            firstArrivalMs = 0L
            playStartMs = 0L
            bytesQueued = 0L
            bytesWritten = 0L
            partialWrites = 0
        }

        fun alignEvenBytes(raw: ByteArray): ByteArray {
            val combined = if (carryByte != null) {
                ByteArray(raw.size + 1).also { dst ->
                    dst[0] = carryByte!!
                    System.arraycopy(raw, 0, dst, 1, raw.size)
                }
            } else raw
            carryByte = null
            if (combined.size % 2 != 0) {
                carryByte = combined.last()
                return combined.copyOf(combined.size - 1)
            }
            return combined
        }

        fun writeAllForGen(gen: Long, data: ByteArray): Boolean {
            if (data.isEmpty()) return true
            if (gen != turnGen.get() || !running.get()) return false
            if (!playingStarted) {
                if (!sink.startIfNeeded()) return false
                playingStarted = true
                playStartMs = monotonicClockMs()
                startUnderruns = sink.getUnderrunCount()
                runCatching { observer?.onTurnBegin(gen) }
            }
            var offset = 0
            while (offset < data.size) {
                if (gen != turnGen.get() || !running.get()) return false
                val written = sink.writeBlocking(data, offset, data.size - offset)
                if (written <= 0) return false
                runCatching { observer?.onBytesWritten(gen, data, offset, written) }
                if (written < data.size - offset) {
                    partialWrites++
                }
                offset += written
                bytesWritten += written
            }
            return true
        }

        while (running.get()) {
            val ev = runCatching { queue.poll(60L, TimeUnit.MILLISECONDS) }.getOrNull() ?: continue
            if (ev is QueueEvent.Shutdown) break
            if (ev.turnGen != turnGen.get()) continue

            if (activeGen != ev.turnGen) {
                resetTurnBuffers()
                activeGen = ev.turnGen
                turnIdx = turnCounter.incrementAndGet()
            }

            when (ev) {
                is QueueEvent.PcmChunk -> {
                    if (firstArrivalMs == 0L) firstArrivalMs = monotonicClockMs()
                    val aligned = alignEvenBytes(ev.bytes)
                    if (aligned.isEmpty()) continue
                    val boosted = applyPcm16Gain(aligned, gainProvider())
                    bytesQueued += boosted.size
                    ev.onAmplitude(computePcm16Rms(boosted))

                    if (!playingStarted && preBufferBytes > 0) {
                        pendingPreBuffer.write(boosted)
                        if (pendingPreBuffer.size() >= preBufferBytes) {
                            val toPlay = pendingPreBuffer.toByteArray()
                            pendingPreBuffer.reset()
                            writeAllForGen(ev.turnGen, toPlay)
                        }
                    } else {
                        writeAllForGen(ev.turnGen, boosted)
                    }
                }

                is QueueEvent.TurnComplete -> {
                    // Flush any short reply still sitting in pre-buffer so short words are never lost!
                    if (pendingPreBuffer.size() > 0 && ev.turnGen == turnGen.get()) {
                        val remaining = pendingPreBuffer.toByteArray()
                        pendingPreBuffer.reset()
                        writeAllForGen(ev.turnGen, remaining)
                    }
                    if (playingStarted && ev.turnGen == turnGen.get()) {
                        runCatching { observer?.onTurnWritesCompleted(ev.turnGen) }
                    }
                    // Allow final hardware PCM tail to finish cleanly before handing turn back to LISTENING
                    if (playingStarted && tailDrainMs > 0L && ev.turnGen == turnGen.get()) {
                        runCatching { Thread.sleep(tailDrainMs) }
                    }
                    runCatching { observer?.onTurnDrained(ev.turnGen) }
                    val endMs = monotonicClockMs()
                    val metrics = VoiceAudioTurnMetrics(
                        turnNumber = turnIdx,
                        firstAudioArrivalMs = firstArrivalMs,
                        playbackStartMs = playStartMs,
                        playbackEndMs = endMs,
                        preBufferMs = preBufferMs,
                        bytesQueued = bytesQueued,
                        bytesWritten = bytesWritten,
                        partialWriteCount = partialWrites,
                        underrunDelta = (sink.getUnderrunCount() - startUnderruns).coerceAtLeast(0)
                    )
                    lastMetrics = metrics
                    resetTurnBuffers()
                    activeGen = -1L
                    if (ev.turnGen == turnGen.get() && running.get()) {
                        ev.onDrained(metrics)
                    }
                }

                is QueueEvent.Shutdown -> break
            }
        }
    }
}

/**
 * Android low-latency PCM 16-bit AudioRecord + dedicated queued AudioTrack + AcousticEchoCanceler + offline Korean TTS.
 * - Uses USAGE_MEDIA + CONTENT_TYPE_SPEECH for AudioTrack & TTS so sound plays through the main stereo loudspeaker
 *   (or connected Bluetooth/earbuds) and responds to Media volume keys.
 * - Keeps AudioRecord on VOICE_COMMUNICATION + AcousticEchoCanceler + NoiseSuppressor (20~40ms frames) for echo-safe capture.
 * - Never records before an active voice session starts and never persists raw audio to disk.
 */
class AndroidVoiceAudioEngine(private val context: Context) : VoiceAudioEngine {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var noisyReceiverRegistered = false
    private var onFocusLostCallback: (() -> Unit)? = null

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                // Headphones disconnected: stop playback cleanly instead of sudden loud blast
                flushPlayback("audio_becoming_noisy")
            }
        }
    }

    private val capturing = AtomicBoolean(false)
    private val micPaused = AtomicBoolean(false)
    private var recordThread: Thread? = null
    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null

    private val _moriActiveTurn = MutableStateFlow<MoriTurn?>(null)
    override val moriActiveTurn: StateFlow<MoriTurn?> = _moriActiveTurn.asStateFlow()

    private val _isMicActivelyCapturing = MutableStateFlow(false)
    override val isMicActivelyCapturing: StateFlow<Boolean> = _isMicActivelyCapturing.asStateFlow()

    private fun refreshMicCaptureFlow() {
        _isMicActivelyCapturing.value = capturing.get() && !micPaused.get()
    }

    private var audioTrack: AudioTrack? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private val trackLock = Any()
    private var trackWrittenFrames: Long = 0L

    private val moriLock = Any()
    private var activeMoriGen: Long = -1L
    private var activeMoriTurn: MoriTurn? = null
    private var moriHeadTicker: ScheduledFuture<*>? = null
    // Text that arrived before its audio started, and the whole-file plan of an on-device reply.
    private val pendingLipText = ArrayList<List<MoriViseme>>()
    private var pendingSpeechPlan: MoriSpeechPlan? = null
    private var moriTurnClosing = false
    private val moriTickerExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "mori-audio-head").apply { isDaemon = true }
    }

    @Volatile
    private var outputGain: Float = 1.25f

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var pendingLocalDone: (() -> Unit)? = null

    private fun stopMoriTurnLocked(cancelTurn: Boolean) {
        moriHeadTicker?.cancel(false)
        moriHeadTicker = null
        val old = activeMoriTurn
        activeMoriTurn = null
        activeMoriGen = -1L
        if (cancelTurn) {
            runCatching { old?.cancel() }
        }
        _moriActiveTurn.value = null
    }

    private fun clearPendingLipLocked() {
        pendingLipText.clear()
        pendingSpeechPlan = null
        moriTurnClosing = false
    }

    override fun appendSpokenText(text: String) {
        val units = KoreanVisemeMapper.map(text)
        if (units.isEmpty()) return
        synchronized(moriLock) {
            val turn = activeMoriTurn
            if (turn != null && !moriTurnClosing) turn.appendText(units)
            else if (pendingLipText.size < 256) pendingLipText.add(units)
        }
    }

    private val moriPlaybackObserver = object : PcmPlaybackObserver {
        override fun onTurnBegin(turnGen: Long) {
            val (headNow, writtenNow) = synchronized(trackLock) {
                val h = runCatching { (audioTrack?.playbackHeadPosition?.toLong() ?: 0L) and 0xFFFFFFFFL }.getOrDefault(0L)
                h to trackWrittenFrames
            }
            val turn = MoriTurn(24_000, 1)
            turn.bindTrack(headNow, writtenNow)
            synchronized(moriLock) {
                stopMoriTurnLocked(cancelTurn = true)
                pendingSpeechPlan?.applyTo(turn)
                pendingLipText.forEach(turn::appendText)
                clearPendingLipLocked()
                activeMoriGen = turnGen
                activeMoriTurn = turn
                _moriActiveTurn.value = turn
                moriHeadTicker = moriTickerExecutor.scheduleAtFixedRate({
                    val t = synchronized(moriLock) { if (activeMoriGen == turnGen) activeMoriTurn else null }
                        ?: return@scheduleAtFixedRate
                    val (headPos, playing) = synchronized(trackLock) {
                        val tr = audioTrack
                        if (tr == null || tr.state != AudioTrack.STATE_INITIALIZED) {
                            0 to false
                        } else {
                            runCatching {
                                tr.playbackHeadPosition to (tr.playState == AudioTrack.PLAYSTATE_PLAYING)
                            }.getOrDefault(0 to false)
                        }
                    }
                    runCatching { t.tickTrack(headPos, playing) }
                }, 0L, 24L, TimeUnit.MILLISECONDS)
            }
        }

        override fun onBytesWritten(turnGen: Long, data: ByteArray, offset: Int, acceptedBytes: Int) {
            if (acceptedBytes <= 0) return
            val t = synchronized(moriLock) { if (activeMoriGen == turnGen) activeMoriTurn else null } ?: return
            runCatching { t.acceptBytes(data, offset, acceptedBytes) }
        }

        override fun onTurnWritesCompleted(turnGen: Long) {
            val t = synchronized(moriLock) { if (activeMoriGen == turnGen) activeMoriTurn else null } ?: return
            runCatching { t.endOfWrites() }
        }

        override fun onTurnDrained(turnGen: Long) {
            synchronized(moriLock) {
                if (activeMoriGen == turnGen) {
                    stopMoriTurnLocked(cancelTurn = false)
                }
                // A transcript tail that outlived its audio must not leak into the next reply.
                clearPendingLipLocked()
            }
        }

        override fun onTurnCancelled(turnGen: Long) {
            synchronized(moriLock) {
                if (activeMoriGen <= turnGen || activeMoriTurn != null) {
                    stopMoriTurnLocked(cancelTurn = true)
                }
                clearPendingLipLocked()
            }
        }
    }

    private val androidSink = object : PcmAudioSink {
        override fun startIfNeeded(): Boolean {
            synchronized(trackLock) {
                runCatching {
                    if (audioManager?.mode != AudioManager.MODE_NORMAL) {
                        audioManager?.mode = AudioManager.MODE_NORMAL
                    }
                }
                val track = ensureAudioTrack24k() ?: return false
                return runCatching {
                    if (track.state != AudioTrack.STATE_INITIALIZED) {
                        releaseLocked()
                        val rebuilt = ensureAudioTrack24k() ?: return false
                        rebuilt.play()
                        return true
                    }
                    if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        track.play()
                    }
                    true
                }.getOrDefault(false)
            }
        }

        override fun writeBlocking(data: ByteArray, offset: Int, length: Int): Int {
            val track = synchronized(trackLock) { audioTrack } ?: return -1
            val first = runCatching {
                track.write(data, offset, length, AudioTrack.WRITE_BLOCKING)
            }.getOrDefault(-1)
            if (first > 0) {
                synchronized(trackLock) { trackWrittenFrames += (first / 2L) }
                return first
            }
            // Recover once if Android audio server invalidated the AudioTrack (e.g. route change)
            val rebuilt = synchronized(trackLock) {
                releaseLocked()
                ensureAudioTrack24k()?.also { runCatching { it.play() } }
            } ?: return first
            val second = runCatching {
                rebuilt.write(data, offset, length, AudioTrack.WRITE_BLOCKING)
            }.getOrDefault(-1)
            if (second > 0) {
                synchronized(trackLock) { trackWrittenFrames += (second / 2L) }
            }
            return second
        }

        override fun pauseAndFlush() {
            synchronized(trackLock) {
                runCatching {
                    audioTrack?.let { t ->
                        if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.pause()
                        t.flush()
                    }
                }
                trackWrittenFrames = 0L
            }
        }

        override fun getUnderrunCount(): Int {
            val track = synchronized(trackLock) { audioTrack } ?: return 0
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching { track.underrunCount }.getOrDefault(0)
            } else 0
        }

        override fun release() {
            synchronized(trackLock) {
                releaseLocked()
            }
        }
    }

    private fun releaseLocked() {
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        runCatching {
            audioTrack?.let { t ->
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.pause()
                t.flush()
                t.release()
            }
        }
        audioTrack = null
        trackWrittenFrames = 0L
    }

    private val playbackPump = PcmPlaybackPump(
        sink = androidSink,
        preBufferMs = 60,
        sampleRateHz = 24_000,
        monotonicClockMs = { SystemClock.elapsedRealtime() },
        gainProvider = { outputGain },
        tailDrainMs = 110L,
        useAudioThreadPriority = true,
        observer = moriPlaybackObserver
    )

    override fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    override fun setOutputGain(gain: Float) {
        outputGain = gain.coerceIn(0.8f, 2.0f)
        synchronized(trackLock) {
            applyLoudnessEnhancerGain()
        }
    }

    override fun requestAudioFocus(onFocusLost: () -> Unit): Boolean {
        onFocusLostCallback = onFocusLost
        val am = audioManager ?: return true
        val attrs = mediaSpeechAttributes()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS ||
                    change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                ) {
                    onFocusLost()
                }
            }
            .build()
        focusRequest = req
        val granted = am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (granted) {
            runCatching {
                if (am.mode != AudioManager.MODE_NORMAL) am.mode = AudioManager.MODE_NORMAL
            }
            registerNoisyReceiver()
            playbackPump.start()
        }
        return granted
    }

    @SuppressLint("MissingPermission")
    override fun startMicCapture(
        sampleRateHz: Int,
        onPcmChunk: (ByteArray) -> Unit,
        onAmplitude: (Float) -> Unit
    ): Boolean {
        if (!hasRecordPermission()) return false
        stopMicCapture()

        val minBuf = AudioRecord.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRateHz / 5)

        // Use VOICE_RECOGNITION (fallback to MIC) so Samsung One UI never forces VoIP earpiece mode
        // or suppresses concurrent USAGE_MEDIA stereo loudspeaker playback!
        val candidateSources = listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        var rec: AudioRecord? = null
        for (src in candidateSources) {
            val attempt = runCatching {
                AudioRecord(
                    src,
                    sampleRateHz,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            }.getOrNull()
            if (attempt != null && attempt.state == AudioRecord.STATE_INITIALIZED) {
                rec = attempt
                break
            } else {
                runCatching { attempt?.release() }
            }
        }
        val activeRec = rec ?: return false

        // Attach hardware NS/AEC when supported by the selected voice recognition source
        runCatching {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(activeRec.audioSessionId)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(activeRec.audioSessionId)?.apply { enabled = true }
            }
        }

        audioRecord = activeRec
        micPaused.set(false)
        capturing.set(true)
        refreshMicCaptureFlow()

        val chunkBytes = (sampleRateHz / 25) * 2 // 40ms mono 16-bit PCM frames
        val thread = Thread({
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
            val buf = ByteArray(chunkBytes)
            runCatching {
                activeRec.startRecording()
                while (capturing.get()) {
                    val read = activeRec.read(buf, 0, buf.size)
                    if (read > 0 && !micPaused.get()) {
                        val copy = buf.copyOf(read)
                        onAmplitude(computePcm16Rms(copy))
                        onPcmChunk(copy)
                    } else if (micPaused.get()) {
                        onAmplitude(0f)
                        Thread.sleep(20)
                    }
                }
            }
        }, "foldbento-voice-mic")
        recordThread = thread
        thread.start()
        return true
    }

    override fun setMicUploadPaused(paused: Boolean) {
        micPaused.set(paused)
        refreshMicCaptureFlow()
    }

    override fun playPcm24kChunk(pcm16Bytes: ByteArray, onAmplitude: (Float) -> Unit) {
        playbackPump.enqueueChunk(pcm16Bytes, onAmplitude)
    }

    override fun markAssistantTurnComplete(onDrained: (VoiceAudioTurnMetrics) -> Unit) {
        synchronized(moriLock) { moriTurnClosing = activeMoriTurn != null }
        playbackPump.markTurnComplete(onDrained)
    }

    private val localSpeakGen = AtomicLong(0L)

    override fun flushPlayback(reason: String) {
        localSpeakGen.incrementAndGet()
        playbackPump.cancelCurrentTurn(reason)
        runCatching { tts?.stop() }
    }

    @Volatile
    private var lastAudioTrackError: String? = null

    override fun playTestTone(onResult: (String) -> Unit) {
        // Play a loud, unmistakable 0.52s three-note chime right through the live 24kHz AudioTrack pipeline
        lastAudioTrackError = null
        val am = audioManager
        val vol = runCatching { am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: -1 }.getOrDefault(-1)
        val maxVol = runCatching { am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: -1 }.getOrDefault(-1)
        val volLabel = if (vol >= 0 && maxVol > 0) "미디어 볼륨 $vol/$maxVol" else "미디어 볼륨 확인 불가"

        val sampleRate = 24_000
        val totalSamples = (sampleRate * 0.52).toInt()
        val pcm = ByteArray(totalSamples * 2)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val freq = when {
                t < 0.16 -> 523.25   // C5
                t < 0.32 -> 783.99   // G5
                else -> 1046.50      // C6
            }
            val env = when {
                i < 240 -> i / 240.0
                i > totalSamples - 1200 -> (totalSamples - i) / 1200.0
                else -> 1.0
            }.coerceIn(0.0, 1.0)
            val s = (kotlin.math.sin(2.0 * kotlin.math.PI * freq * t) * env * 23_000.0).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i * 2] = (s and 0xFF).toByte()
            pcm[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        playbackPump.start()
        playbackPump.enqueueChunk(pcm) {}
        playbackPump.markTurnComplete { metrics ->
            val msg = when {
                vol == 0 -> "미디어 볼륨이 0(음소거)입니다! 옆 볼륨 버튼으로 미디어 음량을 올려주세요."
                metrics.bytesWritten <= 0L -> "스피커 출력 실패 (${lastAudioTrackError ?: "AudioTrack write=0"} · $volLabel)"
                else -> "스피커 테스트 성공 (${metrics.bytesWritten}B 출력 · $volLabel)"
            }
            onResult(msg)
        }
    }

    @Volatile private var localVoiceMale = false

    override fun setLocalVoiceMale(male: Boolean) {
        localVoiceMale = male
    }

    /** Call after setLanguage, which has just brought back the phone's usual Korean voice. */
    private fun applyLocalVoice(engine: TextToSpeech) {
        runCatching {
            val voices = if (localVoiceMale) engine.voices.orEmpty().filter {
                it.locale.language in setOf("ko", "kor") && !it.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
            } else emptyList()
            val man = LocalVoicePick.male(voices.map { it.name })
            val changed = man != null && engine.setVoice(voices.first { it.name == man }) == TextToSpeech.SUCCESS
            engine.setPitch(if (localVoiceMale && !changed) LocalVoicePick.LOW_PITCH else 1f)
        }
    }

    override fun speakLocalKorean(text: String, onDone: () -> Unit) {
        if (text.isBlank()) {
            onDone()
            return
        }
        flushPlayback("local_tts_start")
        val myGen = localSpeakGen.incrementAndGet()
        pendingLocalDone = onDone

        fun finishOnce() {
            if (myGen != localSpeakGen.get()) return
            val cb = pendingLocalDone
            pendingLocalDone = null
            cb?.invoke()
        }

        fun speakDirectFallback(engine: TextToSpeech) {
            if (myGen != localSpeakGen.get()) return
            val fbUid = "fb_${UUID.randomUUID()}"
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) = finishOnce()
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = finishOnce()
            })
            val rc = runCatching { engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, fbUid) }.getOrDefault(TextToSpeech.ERROR)
            if (rc != TextToSpeech.SUCCESS) finishOnce()
        }

        fun dispatchSpeak(engine: TextToSpeech) {
            if (myGen != localSpeakGen.get()) return
            runCatching { engine.setAudioAttributes(mediaSpeechAttributes()) }
            val langRes = engine.setLanguage(Locale.KOREAN)
            if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                finishOnce()
                return
            }
            applyLocalVoice(engine)
            val tmpWav = java.io.File(context.cacheDir, "mori_tts_${myGen}.wav")
            runCatching { if (tmpWav.exists()) tmpWav.delete() }
            val synthUid = "synth_${myGen}_${UUID.randomUUID()}"
            val rangeMarks = java.util.Collections.synchronizedList(ArrayList<TtsRangeMark>())
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                // Fires while the file is being made, not while it plays: keep the audio position only.
                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    if (utteranceId == synthUid) rangeMarks.add(TtsRangeMark(start, frame))
                }
                override fun onDone(utteranceId: String?) {
                    if (utteranceId != synthUid) return
                    Thread({
                        var fileRateHz = 0
                        val pcm24k = try {
                            if (myGen != localSpeakGen.get() || !tmpWav.exists()) null
                            else tmpWav.readBytes().let { wav ->
                                fileRateHz = wavSampleRateHz(wav)
                                decodeWavToPcm16Mono24k(wav)
                            }
                        } catch (_: Throwable) {
                            null
                        } finally {
                            runCatching { tmpWav.delete() }
                        }
                        if (myGen != localSpeakGen.get()) return@Thread
                        if (pcm24k != null && pcm24k.size >= 4) {
                            val plan = runCatching {
                                MoriSpeechPlan.build(text, pcm24k, synchronized(rangeMarks) { rangeMarks.toList() }, fileRateHz)
                            }.getOrNull()
                            synchronized(moriLock) { if (myGen == localSpeakGen.get()) pendingSpeechPlan = plan }
                            playbackPump.start()
                            val chunkBytes = 1920 // 40ms @ 24kHz mono PCM16
                            var off = 0
                            while (off < pcm24k.size && myGen == localSpeakGen.get()) {
                                val len = minOf(chunkBytes, pcm24k.size - off)
                                playbackPump.enqueueChunk(pcm24k.copyOfRange(off, off + len)) {}
                                off += len
                            }
                            if (myGen == localSpeakGen.get()) {
                                playbackPump.markTurnComplete { finishOnce() }
                            }
                        } else {
                            speakDirectFallback(engine)
                        }
                    }, "mori-local-tts-pcm").start()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    runCatching { tmpWav.delete() }
                    if (utteranceId == synthUid && myGen == localSpeakGen.get()) {
                        speakDirectFallback(engine)
                    } else {
                        finishOnce()
                    }
                }
            })
            val rc = runCatching { engine.synthesizeToFile(text, null, tmpWav, synthUid) }
                .getOrDefault(TextToSpeech.ERROR)
            if (rc != TextToSpeech.SUCCESS) {
                runCatching { tmpWav.delete() }
                speakDirectFallback(engine)
            }
        }

        val existing = tts
        if (existing != null && ttsReady) {
            dispatchSpeak(existing)
        } else {
            runCatching {
                tts = TextToSpeech(context.applicationContext) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        ttsReady = true
                        tts?.let { dispatchSpeak(it) }
                    } else {
                        finishOnce()
                    }
                }
            }.onFailure {
                finishOnce()
            }
        }
    }

    override fun stopAll() {
        localSpeakGen.incrementAndGet()
        unregisterNoisyReceiver()
        stopMicCapture()
        synchronized(moriLock) { stopMoriTurnLocked(cancelTurn = true) }
        playbackPump.shutdown()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ttsReady = false
        pendingLocalDone = null

        focusRequest?.let { req ->
            runCatching { audioManager?.abandonAudioFocusRequest(req) }
        }
        focusRequest = null
        onFocusLostCallback = null
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                context,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching { context.unregisterReceiver(noisyReceiver) }
        noisyReceiverRegistered = false
    }

    private fun stopMicCapture() {
        capturing.set(false)
        refreshMicCaptureFlow()
        runCatching { recordThread?.join(250L) }
        recordThread = null
        runCatching { echoCanceler?.release() }
        echoCanceler = null
        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null
        runCatching {
            audioRecord?.let { r ->
                if (r.recordingState == AudioRecord.RECORDSTATE_RECORDING) r.stop()
                r.release()
            }
        }
        audioRecord = null
    }

    private fun mediaSpeechAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private fun ensureAudioTrack24k(): AudioTrack? {
        audioTrack?.let { if (it.state == AudioTrack.STATE_INITIALIZED) return it }
        val sampleRate = 24_000
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRate / 10)

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val result = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(mediaSpeechAttributes())
                .setAudioFormat(format)
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }
        result.exceptionOrNull()?.let { err ->
            lastAudioTrackError = err.message ?: err.javaClass.simpleName
        }
        return result.getOrNull()?.also { track ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    val thresholdFrames = minOf(track.bufferSizeInFrames / 3, 960).coerceAtLeast(240)
                    track.setStartThresholdInFrames(thresholdFrames)
                }
            }
            runCatching { track.setVolume(AudioTrack.getMaxVolume()) }
            audioTrack = track
            applyLoudnessEnhancerGain()
        }
    }

    private fun applyLoudnessEnhancerGain() {
        // Pure PCM16 applyPcm16Gain() with smooth tanh soft-limiting handles all volume boosting reliably;
        // do NOT attach LoudnessEnhancer (can silently mute 24kHz mono AudioTracks on Samsung One UI HAL).
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
    }
}
