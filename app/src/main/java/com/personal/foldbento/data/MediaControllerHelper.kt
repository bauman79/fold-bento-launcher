package com.personal.foldbento.data

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaNowPlaying(
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val activePackage: String = ""
)

class MediaControlHelper(private val context: Context) {

    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _isPlayingFlow = MutableStateFlow(runCatching { audioManager.isMusicActive }.getOrDefault(false))
    val isPlayingFlow: StateFlow<Boolean> = _isPlayingFlow.asStateFlow()

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            syncPlayingState()
        }
    }

    init {
        runCatching {
            audioManager.registerAudioPlaybackCallback(playbackCallback, Handler(Looper.getMainLooper()))
        }
    }

    fun syncPlayingState(): Boolean {
        val active = runCatching { audioManager.isMusicActive }.getOrDefault(false)
        _isPlayingFlow.value = active
        return active
    }

    fun readNowPlaying(): MediaNowPlaying {
        return MediaNowPlaying(
            isPlaying = syncPlayingState()
        )
    }

    fun playPause(): Boolean {
        val wasPlaying = runCatching { audioManager.isMusicActive }.getOrDefault(_isPlayingFlow.value)
        val optimisticNext = !wasPlaying
        _isPlayingFlow.value = optimisticNext
        dispatchKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        return optimisticNext
    }

    fun next() {
        dispatchKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun previous() {
        dispatchKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    private fun dispatchKey(keyCode: Int) {
        val downTime = SystemClock.uptimeMillis()
        runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(downTime, downTime, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(downTime, downTime + 8L, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    fun detectDefaultMusicPackage(installedPackages: Set<String>): String {
        val candidates = listOf(
            "com.google.android.apps.youtube.music",
            "com.spotify.music",
            "com.iloen.melon",
            "skplanet.musicmate",
            "com.sec.android.app.music",
            "com.apple.android.music",
            "com.google.android.youtube"
        )
        return candidates.firstOrNull { it in installedPackages } ?: ""
    }
}
