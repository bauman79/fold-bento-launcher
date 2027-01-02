package com.personal.foldbento.voice

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.health.connect.AggregateRecordsRequest
import android.health.connect.AggregateRecordsResponse
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.StepsRecord
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.OutcomeReceiver
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.annotation.RequiresApi
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/**
 * Android shows what other apps play only to an app that may read notifications. This service exists for that permission
 * alone: it reads no notification, and the manifest asks the system not to send it any.
 */
class NowPlayingAccess : NotificationListenerService()

class AndroidPhoneStatusReader(private val context: Context, private val settings: () -> VoiceSettings) : PhoneStatusReader {

    companion object {
        const val STEPS_PERMISSION = "android.permission.health.READ_STEPS"
        val stepsSupported: Boolean get() = Build.VERSION.SDK_INT >= 34

        fun mayReadSteps(context: Context) = stepsSupported && context.checkSelfPermission(STEPS_PERMISSION) == PackageManager.PERMISSION_GRANTED

        private fun listener(context: Context) = ComponentName(context, NowPlayingAccess::class.java)
        fun maySeeMusic(context: Context): Boolean =
            context.getSystemService(NotificationManager::class.java)?.isNotificationListenerAccessGranted(listener(context)) == true

        /** This app's own switch where Android has such a page, otherwise the list of apps. */
        fun musicAccessIntents(context: Context): List<Intent> = listOfNotNull(
            if (Build.VERSION.SDK_INT >= 30) Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener(context).flattenToString()) else null,
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        )
    }

    override fun battery(): Reading<BatteryState> {
        val now = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return Reading.No(Missing.FAILED)
        val level = now.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = now.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return Reading.No(Missing.FAILED)
        val status = now.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING
        val left = if (charging) context.getSystemService(BatteryManager::class.java)?.computeChargeTimeRemaining() ?: -1L else -1L
        return Reading.Ok(
            BatteryState(
                percent = level * 100 / scale, charging = charging, full = status == BatteryManager.BATTERY_STATUS_FULL,
                powerSaver = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true,
                minutesToFull = (left / 60_000L).toInt().takeIf { left > 0 && it > 0 }
            )
        )
    }

    override fun nextAlarmMillis(): Reading<Long> =
        context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.let { Reading.Ok(it.triggerTime) } ?: Reading.No(Missing.NOTHING)

    override fun sound(): Reading<SoundState> {
        val audio = context.getSystemService(AudioManager::class.java) ?: return Reading.No(Missing.FAILED)
        fun percent(stream: Int) = audio.getStreamVolume(stream) * 100 / audio.getStreamMaxVolume(stream).coerceAtLeast(1)
        val filter = context.getSystemService(NotificationManager::class.java)?.currentInterruptionFilter
        return Reading.Ok(
            SoundState(
                ringer = when (audio.ringerMode) {
                    AudioManager.RINGER_MODE_SILENT -> "무음"
                    AudioManager.RINGER_MODE_VIBRATE -> "진동"
                    else -> "소리"
                },
                doNotDisturb = filter != null && filter != NotificationManager.INTERRUPTION_FILTER_ALL && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN,
                mediaPercent = percent(AudioManager.STREAM_MUSIC), ringPercent = percent(AudioManager.STREAM_RING),
                earphones = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstNotNullOfOrNull { d ->
                    when (d.type) {
                        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "블루투스 기기"
                        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET -> "유선 이어폰"
                        else -> null
                    }
                }
            )
        )
    }

    override fun network(): Reading<NetworkState> {
        val net = context.getSystemService(ConnectivityManager::class.java) ?: return Reading.No(Missing.FAILED)
        val can = net.activeNetwork?.let(net::getNetworkCapabilities)
        return Reading.Ok(
            NetworkState(
                connected = can != null,
                internetWorks = can?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
                via = when {
                    can?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "와이파이"
                    can?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "모바일 데이터"
                    else -> "네트워크"
                },
                airplane = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
            )
        )
    }

    override fun music(): Reading<TrackState> {
        if (!settings().nowPlayingEnabled) return Reading.No(Missing.TURNED_OFF)
        if (!maySeeMusic(context)) return Reading.No(Missing.NEEDS_PERMISSION)
        val sessions = context.getSystemService(MediaSessionManager::class.java)?.getActiveSessions(listener(context)).orEmpty()
        fun playing(state: PlaybackState?) = state?.state == PlaybackState.STATE_PLAYING || state?.state == PlaybackState.STATE_BUFFERING
        // The talk itself pauses most music apps, so a paused song counts when nothing plays.
        for (s in sessions.sortedByDescending { playing(it.playbackState) }) {
            val data = s.metadata ?: continue
            val title = (data.getString(MediaMetadata.METADATA_KEY_TITLE) ?: data.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)).orEmpty().trim()
            if (title.isEmpty()) continue
            val app = runCatching { context.packageManager.run { getApplicationLabel(getApplicationInfo(s.packageName, 0)).toString() } }.getOrDefault("음악 앱")
            val artist = (data.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: data.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)).orEmpty().trim()
            return Reading.Ok(TrackState(title.take(120), artist.take(80), app, playing(s.playbackState)))
        }
        return Reading.No(Missing.NOTHING)
    }

    override fun stepsToday(): Reading<Long> = when {
        !settings().stepsEnabled -> Reading.No(Missing.TURNED_OFF)
        Build.VERSION.SDK_INT < 34 -> Reading.No(Missing.UNSUPPORTED)
        !mayReadSteps(context) -> Reading.No(Missing.NEEDS_PERMISSION)
        else -> healthSteps()
    }

    /** Health Connect counts a step once even when both the phone and a watch wrote it. */
    @RequiresApi(34)
    private fun healthSteps(): Reading<Long> {
        val health = context.getSystemService(HealthConnectManager::class.java) ?: return Reading.No(Missing.UNSUPPORTED)
        val today = TimeInstantRangeFilter.Builder()
            .setStartTime(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()).setEndTime(Instant.now()).build()
        val answer = CompletableFuture<Long?>()
        health.aggregate(
            AggregateRecordsRequest.Builder<Long>(today).addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build(),
            { it.run() },
            object : OutcomeReceiver<AggregateRecordsResponse<Long>, HealthConnectException> {
                override fun onResult(result: AggregateRecordsResponse<Long>) {
                    answer.complete(result.get(StepsRecord.STEPS_COUNT_TOTAL))
                }
                override fun onError(error: HealthConnectException) {
                    answer.completeExceptionally(error)
                }
            }
        )
        return answer.get(4, TimeUnit.SECONDS)?.let { Reading.Ok(it) } ?: Reading.No(Missing.NOTHING)
    }
}
