package com.personal.foldbento.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Process
import android.provider.Settings
import com.personal.foldbento.model.CalendarSource
import com.personal.foldbento.model.InstalledApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object KoreanSearchUtil {
    private val CHOSUNG = charArrayOf(
        'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ',
        'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    )

    private fun extractChosung(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '\uAC00'..'\uD7A3') {
                val idx = (ch.code - 0xAC00) / (21 * 28)
                sb.append(CHOSUNG[idx])
            } else {
                sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }

    fun matches(label: String, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        if (label.lowercase().contains(q)) return true
        return extractChosung(label).contains(q)
    }
}

class InstalledAppsRepository(private val context: Context) {

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val user = Process.myUserHandle()
        val myPkg = context.packageName
        launcherApps.getActivityList(null, user)
            .filter { it.applicationInfo.packageName != myPkg }
            .map { info ->
                val flags = info.applicationInfo.flags
                val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSystem = (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                InstalledApp(
                    packageName = info.applicationInfo.packageName,
                    activityName = info.componentName.className,
                    label = info.label.toString(),
                    icon = runCatching { info.getBadgedIcon(0) }.getOrNull(),
                    canUninstall = !isSystem || isUpdatedSystem
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launchApp(packageName: String, activityName: String? = null): Boolean {
        return runCatching {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            if (!activityName.isNullOrBlank()) {
                launcherApps.startMainActivity(
                    ComponentName(packageName, activityName),
                    Process.myUserHandle(),
                    null,
                    null
                )
                return true
            }
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun uninstallApp(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            openAppInfo(packageName)
            false
        }
    }

    fun openInsertCalendarEvent(
        date: java.time.LocalDate,
        source: CalendarSource,
        customPackage: String = ""
    ) {
        val zone = java.time.ZoneId.systemDefault()
        val beginMillis = date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val endMillis = date.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val inserted = runCatching {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = android.provider.CalendarContract.Events.CONTENT_URI
                putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMillis)
                putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!inserted) {
            openCalendarApp(source, customPackage)
        }
    }

    fun openCalendarApp(source: CalendarSource, customPackage: String = ""): Boolean {
        val candidates = when {
            customPackage.isNotBlank() -> listOf(customPackage)
            source == CalendarSource.NAVER -> listOf(
                "com.nhn.android.calendar",
                "com.samsung.android.calendar",
                "com.google.android.calendar"
            )
            else -> listOf(
                "com.samsung.android.calendar",
                "com.google.android.calendar",
                "com.nhn.android.calendar"
            )
        }
        for (pkg in candidates) {
            if (launchApp(pkg)) return true
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALENDAR)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun detectSuggestedHomePackages(apps: List<InstalledApp>): List<String> {
        val defaultDialer = runCatching {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
            tm?.defaultDialerPackage
        }.getOrNull()

        val dialerCandidates = buildList {
            if (!defaultDialer.isNullOrBlank()) add(defaultDialer)
            add("com.skt.prod.dialer") // T전화 / 에이닷 전화
            add("com.samsung.android.dialer")
            add("com.google.android.dialer")
            add("com.android.dialer")
        }

        val preferredGroups = listOf(
            dialerCandidates,
            // 카카오톡
            listOf("com.kakao.talk"),
            // 문자 (Samsung / Google Messages)
            listOf("com.samsung.android.messaging", "com.google.android.apps.messaging"),
            // 카메라
            listOf("com.sec.android.app.camera", "com.google.android.GoogleCamera", "com.android.camera")
        )
        val installedSet = apps.map { it.packageName }.toSet()
        val picked = mutableListOf<String>()
        for (group in preferredGroups) {
            val found = group.firstOrNull { it in installedSet }
            if (found != null) picked.add(found)
        }
        if (picked.size < 4) {
            apps.map { it.packageName }
                .filter { it !in picked }
                .take(4 - picked.size)
                .forEach { picked.add(it) }
        }
        return picked
    }

    fun detectSuggestedTodoApps(apps: List<InstalledApp>): List<InstalledApp> {
        val knownTodoPkgs = setOf(
            "com.samsung.android.app.reminder",
            "com.google.android.apps.tasks",
            "com.ticktick.task",
            "com.todoist",
            "com.microsoft.todos",
            "notion.id",
            "com.samsung.android.app.notes"
        )
        return apps.filter { it.packageName in knownTodoPkgs }
    }
}
