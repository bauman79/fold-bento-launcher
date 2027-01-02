package com.personal.foldbento.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

/**
 * Bridge connecting the voice AI `control_device` tool to safe, standard Android & Launcher actions
 * (todos, theme, tabs, app launch, alarm/timer, dial/SMS, media/volume, and daily briefing).
 * Uses ONLY standard Android intents & local launcher state — zero Accessibility/NotificationListener risk!
 */
interface DeviceControlHost {
    fun addTodoItem(text: String): String
    fun completeTodoItem(query: String): String?
    fun setDarkMode(mode: String): String
    fun switchTabByName(query: String): String?
    fun launchAppByName(query: String): String?
    fun buildDailyBriefingPayload(): JSONObject
    fun updateWidget(args: JSONObject): String = """{"status":"unavailable"}"""
    fun localWidgetCommand(utterance: String): JSONObject? = null
    /** The music app to search: package name and label. */
    fun musicApp(name: String): Pair<String, String>? = null
    fun onMusicRequested(packageName: String, appLabel: String, query: String) {}
}

class DeviceControlEngine(
    private val context: Context? = null,
    private val host: DeviceControlHost
) {
    companion object {
        const val TOOL_NAME = "control_device"

        fun parametersJson(): JSONObject = JSONObject()
            .put("type", "object")
            .put(
                "properties",
                JSONObject()
                    .put(
                        "action",
                        JSONObject()
                            .put("type", "string")
                            .put(
                                "enum",
                                JSONArray(
                                    listOf(
                                        "add_todo",
                                        "complete_todo",
                                        "set_theme",
                                        "switch_tab",
                                        "launch_app",
                                        "set_alarm",
                                        "set_timer",
                                        "call_contact",
                                        "sms_contact",
                                        "media_control",
                                        "play_music",
                                        "set_volume",
                                        "get_briefing"
                                    )
                                )
                            )
                            .put(
                                "description",
                                "실행할 기기/런처 제어 동작: add_todo(할일 추가), complete_todo(할일 완료), set_theme(다크/라이트/시스템 테마), " +
                                    "switch_tab(탭 전환), launch_app(앱 실행), set_alarm(알람 설정), set_timer(타이머 설정), " +
                                    "call_contact(전화 다이얼 열기), sms_contact(문자 창 열기), media_control(듣던 음악 이어 재생/멈춤/다음곡/이전곡), " +
                                    "play_music(가수·곡·분위기를 말하면 음악 앱에서 찾아 재생), " +
                                    "set_volume(볼륨 조절), get_briefing(할일+일정+날씨 종합 브리핑)"
                            )
                    )
                    .put("text", JSONObject().put("type", "string").put("description", "할일 내용, 알람/타이머 라벨, 문자 초안, 또는 play_music의 검색어(예: 아이유 밤편지)"))
                    .put("target", JSONObject().put("type", "string").put("description", "앱 이름, 탭 이름, 연락처 이름/전화번호, 또는 사용자가 말한 음악 앱 이름"))
                    .put("value", JSONObject().put("type", "string").put("description", "테마(dark/light/system), 미디어(play/pause/next/previous), play_music에서 가수 이름만 말했으면 artist, 볼륨(up/down/mute 또는 0~100 숫자)"))
                    .put("hour", JSONObject().put("type", "integer").put("description", "알람 시각 0~23"))
                    .put("minute", JSONObject().put("type", "integer").put("description", "알람 분 0~59"))
                    .put("duration_minutes", JSONObject().put("type", "integer").put("description", "타이머 시간(분, 1~180)"))
            )
            .put("required", JSONArray(listOf("action")))
    }

    fun updateWidget(argumentsJson: String): String =
        host.updateWidget(runCatching { JSONObject(argumentsJson) }.getOrNull() ?: JSONObject())

    fun localWidgetCommand(utterance: String): JSONObject? = host.localWidgetCommand(utterance)

    fun executeToolCall(argumentsJson: String): String {
        val obj = runCatching { JSONObject(argumentsJson) }.getOrNull() ?: JSONObject()
        val action = obj.optString("action", "").trim().lowercase()
        val text = obj.optString("text", "").trim()
        val target = obj.optString("target", "").trim()
        val value = obj.optString("value", "").trim().lowercase()

        return when (action) {
            "add_todo" -> {
                if (text.isBlank()) return errorJson("추가할 할일 내용이 비어 있습니다.")
                val added = host.addTodoItem(text)
                okJson("할일 위젯에 '$added' 항목을 추가했습니다.")
            }
            "complete_todo" -> {
                val q = text.ifBlank { target }
                if (q.isBlank()) return errorJson("완료할 할일 이름을 알려주세요.")
                val matched = host.completeTodoItem(q)
                if (matched != null) okJson("'$matched' 할일을 완료 처리했습니다.")
                else errorJson("'$q'와 일치하는 미완료 할일을 찾지 못했습니다.")
            }
            "set_theme" -> {
                val mode = value.ifBlank { target.lowercase() }
                val applied = host.setDarkMode(mode)
                okJson("런처 테마를 ${applied} 모드로 전환했습니다.")
            }
            "switch_tab" -> {
                val q = target.ifBlank { text }
                if (q.isBlank()) return errorJson("이동할 탭 이름을 알려주세요.")
                val tabName = host.switchTabByName(q)
                if (tabName != null) okJson("'${tabName}' 탭으로 이동했습니다.")
                else errorJson("'$q' 탭을 찾지 못했습니다.")
            }
            "launch_app" -> {
                val q = target.ifBlank { text }
                if (q.isBlank()) return errorJson("실행할 앱 이름을 알려주세요.")
                val appName = host.launchAppByName(q)
                if (appName != null) okJson("'${appName}' 앱을 실행했습니다.")
                else errorJson("'$q' 앱을 기기에서 찾지 못했습니다.")
            }
            "set_alarm" -> {
                val hour = obj.optInt("hour", -1)
                val minute = obj.optInt("minute", 0).coerceIn(0, 59)
                if (hour !in 0..23) return errorJson("알람 시각(0~23시)이 필요합니다.")
                launchSystemAlarm(hour, minute, text)
            }
            "set_timer" -> {
                val mins = obj.optInt("duration_minutes", 0).coerceIn(0, 180)
                if (mins <= 0) return errorJson("타이머 시간(분)을 알려주세요.")
                launchSystemTimer(mins * 60, text)
            }
            "call_contact" -> openDialerForContact(target.ifBlank { text })
            "sms_contact" -> openSmsForContact(target, text)
            "media_control" -> dispatchMediaControl(value.ifBlank { "play_pause" })
            "play_music" -> playMusic(text, target, artistOnly = value == "artist")
            "set_volume" -> adjustMediaVolume(value.ifBlank { "up" })
            "get_briefing" -> host.buildDailyBriefingPayload().toString()
            else -> errorJson("지원하지 않는 기기 제어 명령입니다: $action")
        }
    }

    /** Asks the music app to find and play. Whether it really plays is up to the app, so the answer never claims it does. */
    private fun playMusic(query: String, appName: String, artistOnly: Boolean): String {
        if (query.isBlank()) return dispatchMediaControl("play")
        val (pkg, label) = host.musicApp(appName)
            ?: return errorJson(if (appName.isBlank()) "음악을 찾아 재생할 수 있는 앱이 설치되어 있지 않습니다." else "'$appName' 음악 앱을 찾지 못했습니다.")
        val ctx = context ?: return okJson("${label}에 '$query' 재생 요청 준비 완료")
        val opened = runCatching { ctx.startActivity(MusicSearch.playIntent(pkg, query, artistOnly)) }.isSuccess ||
            runCatching { ctx.startActivity(MusicSearch.searchIntent(pkg, query)) }.isSuccess
        if (!opened) return errorJson("${label}에서 음악 검색을 열지 못했습니다.")
        host.onMusicRequested(pkg, label, query)
        return okJson("${label}에 '$query' 재생을 요청했습니다. 바로 재생되는지는 확인할 수 없습니다.")
    }

    private fun launchSystemAlarm(hour: Int, minute: Int, label: String): String {
        val ctx = context ?: return okJson("${hour}시 ${minute}분 알람 설정 준비 완료")
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            if (label.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            ctx.startActivity(intent)
            val timeStr = "%02d:%02d".format(hour, minute)
            okJson("${timeStr} 알람을 설정했습니다.")
        }.getOrElse {
            errorJson("시계 앱에서 알람을 설정하지 못했습니다.")
        }
    }

    private fun launchSystemTimer(seconds: Int, label: String): String {
        val ctx = context ?: return okJson("${seconds / 60}분 타이머 설정 준비 완료")
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            if (label.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            ctx.startActivity(intent)
            okJson("${seconds / 60}분 타이머를 시작했습니다.")
        }.getOrElse {
            errorJson("시계 앱에서 타이머를 시작하지 못했습니다.")
        }
    }

    private fun openDialerForContact(target: String): String {
        if (target.isBlank()) return errorJson("전화할 상대방 이름이나 번호를 알려주세요.")
        val ctx = context ?: return okJson("$target 전화 다이얼 준비 완료")
        val resolved = resolvePhoneNumber(ctx, target)
        val number = resolved.first
        val display = resolved.second
        val intent = if (!number.isNullOrBlank()) {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            ctx.startActivity(intent)
            if (!number.isNullOrBlank()) okJson("${display}님께 전화할 수 있도록 다이얼 화면을 열었습니다.")
            else okJson("연락처 권한이 없거나 번호를 찾지 못해 전화 다이얼 화면을 열었습니다.")
        }.getOrElse {
            errorJson("전화 앱을 열지 못했습니다.")
        }
    }

    private fun openSmsForContact(target: String, draftBody: String): String {
        val ctx = context ?: return okJson("문자 창 준비 완료")
        val resolved = if (target.isNotBlank()) resolvePhoneNumber(ctx, target) else null to ""
        val uri = if (!resolved.first.isNullOrBlank()) Uri.parse("smsto:${Uri.encode(resolved.first)}") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            if (draftBody.isNotBlank()) putExtra("sms_body", draftBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            ctx.startActivity(intent)
            if (!resolved.first.isNullOrBlank()) okJson("${resolved.second}님께 문자 보내는 창을 열었습니다.")
            else okJson("문자 작성 화면을 열었습니다.")
        }.getOrElse {
            errorJson("문자 앱을 열지 못했습니다.")
        }
    }

    private fun resolvePhoneNumber(ctx: Context, query: String): Pair<String?, String> {
        val digitsOnly = query.filter { it.isDigit() || it == '+' }
        if (digitsOnly.length >= 7) return digitsOnly to query
        val hasPerm = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return null to query
        return runCatching {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val proj = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            ctx.contentResolver.query(
                uri,
                proj,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%"),
                null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0) ?: query
                    val num = c.getString(1)
                    num to name
                } else null to query
            } ?: (null to query)
        }.getOrDefault(null to query)
    }

    private fun dispatchMediaControl(cmd: String): String {
        val ctx = context ?: return okJson("미디어 제어($cmd) 완료")
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return errorJson("오디오 서비스를 사용할 수 없습니다.")
        val keyCode = when (cmd) {
            "next", "skip" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous", "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        val label = when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT -> "다음 곡으로 넘겼습니다."
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "이전 곡으로 돌렸습니다."
            else -> "미디어 재생 상태를 전환했습니다."
        }
        return okJson(label)
    }

    private fun adjustMediaVolume(valStr: String): String {
        val ctx = context ?: return okJson("볼륨 조절($valStr) 완료")
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return errorJson("오디오 서비스를 사용할 수 없습니다.")
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val pct = valStr.removeSuffix("%").toIntOrNull()
        when {
            pct != null -> {
                val targetVol = ((pct.coerceIn(0, 100) / 100f) * maxVol).toInt().coerceIn(0, maxVol)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, AudioManager.FLAG_SHOW_UI)
                return okJson("미디어 볼륨을 ${pct.coerceIn(0, 100)}%로 맞췄습니다.")
            }
            valStr == "mute" -> {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                return okJson("미디어 볼륨을 음소거했습니다.")
            }
            valStr == "down" -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                return okJson("미디어 볼륨을 낮췄습니다.")
            }
            else -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                return okJson("미디어 볼륨을 올렸습니다.")
            }
        }
    }

    private fun okJson(msg: String): String = JSONObject()
        .put("status", "ok")
        .put("message", msg)
        .toString()

    private fun errorJson(msg: String): String = JSONObject()
        .put("status", "error")
        .put("message", msg)
        .toString()
}
