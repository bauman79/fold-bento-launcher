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

    private val CHOSUNG_QWERTY = arrayOf(
        "r", "R", "s", "e", "E", "f", "a", "q", "Q",
        "t", "T", "d", "w", "W", "c", "z", "x", "v", "g"
    )
    private val JUNGSUNG_QWERTY = arrayOf(
        "k", "o", "i", "O", "j", "p", "u", "P", "h", "hk", "ho",
        "hl", "y", "n", "nj", "np", "nl", "b", "m", "ml", "l"
    )
    private val JONGSUNG_QWERTY = arrayOf(
        "", "r", "R", "rt", "s", "sw", "sg", "e", "f", "fr", "fa", "fq", "ft", "fx", "fv", "fg",
        "a", "q", "qt", "t", "T", "d", "w", "c", "z", "x", "v", "g"
    )
    private val JAMO_QWERTY = mapOf(
        'ㄱ' to "r", 'ㄲ' to "R", 'ㄳ' to "rt", 'ㄴ' to "s", 'ㄵ' to "sw", 'ㄶ' to "sg",
        'ㄷ' to "e", 'ㄸ' to "E", 'ㄹ' to "f", 'ㄺ' to "fr", 'ㄻ' to "fa", 'ㄼ' to "fq",
        'ㄽ' to "ft", 'ㄾ' to "fx", 'ㄿ' to "fv", 'ㅀ' to "fg", 'ㅁ' to "a", 'ㅂ' to "q",
        'ㅃ' to "Q", 'ㅄ' to "qt", 'ㅅ' to "t", 'ㅆ' to "T", 'ㅇ' to "d", 'ㅈ' to "w",
        'ㅉ' to "W", 'ㅊ' to "c", 'ㅋ' to "z", 'ㅌ' to "x", 'ㅍ' to "v", 'ㅎ' to "g",
        'ㅏ' to "k", 'ㅐ' to "o", 'ㅑ' to "i", 'ㅒ' to "O", 'ㅓ' to "j", 'ㅔ' to "p",
        'ㅕ' to "u", 'ㅖ' to "P", 'ㅗ' to "h", 'ㅘ' to "hk", 'ㅙ' to "ho", 'ㅚ' to "hl",
        'ㅛ' to "y", 'ㅜ' to "n", 'ㅝ' to "nj", 'ㅞ' to "np", 'ㅟ' to "nl", 'ㅠ' to "b",
        'ㅡ' to "m", 'ㅢ' to "ml", 'ㅣ' to "l"
    )

    // Bidirectional alias groups: English app names / keywords <-> Korean names & abbreviations
    private val ALIAS_GROUPS: List<List<String>> = listOf(
        listOf("youtube", "유튜브", "유투브", "유튭"),
        listOf("youtube music", "yt music", "유튜브뮤직", "유튜브 뮤직", "유튭뮤직"),
        listOf("netflix", "넷플릭스", "넷플"),
        listOf("spotify", "스포티파이"),
        listOf("disney+", "disney", "디즈니플러스", "디즈니"),
        listOf("tving", "티빙"),
        listOf("wavve", "웨이브"),
        listOf("coupang play", "쿠팡플레이", "쿠플"),
        listOf("watcha", "왓챠"),
        listOf("melon", "멜론"),
        listOf("genie", "지니", "지니뮤직"),
        listOf("flo", "플로"),
        listOf("vibe", "바이브"),
        listOf("twitch", "트위치"),
        listOf("chzzk", "치지직"),
        listOf("soop", "숲", "아프리카"),
        listOf("kakaotalk", "카카오톡", "카톡"),
        listOf("instagram", "인스타그램", "인스타"),
        listOf("threads", "스레드"),
        listOf("facebook", "페이스북", "페북"),
        listOf("messenger", "메신저", "페메"),
        listOf("twitter", "트위터", "엑스"),
        listOf("telegram", "텔레그램"),
        listOf("whatsapp", "왓츠앱"),
        listOf("discord", "디스코드", "디코"),
        listOf("slack", "슬랙"),
        listOf("line", "라인"),
        listOf("band", "밴드"),
        listOf("reddit", "레딧"),
        listOf("tiktok", "틱톡"),
        listOf("snapchat", "스냅챗"),
        listOf("linkedin", "링크드인"),
        listOf("zoom", "줌"),
        listOf("teams", "팀즈"),
        listOf("chatgpt", "챗지피티", "지피티", "챗gpt"),
        listOf("gemini", "제미나이", "제미니"),
        listOf("claude", "클로드"),
        listOf("perplexity", "퍼플렉시티"),
        listOf("notion", "노션"),
        listOf("obsidian", "옵시디언"),
        listOf("evernote", "에버노트"),
        listOf("todoist", "투두이스트"),
        listOf("ticktick", "틱틱"),
        listOf("trello", "트렐로"),
        listOf("github", "깃허브", "깃헙"),
        listOf("figma", "피그마"),
        listOf("canva", "캔바"),
        listOf("excel", "엑셀"),
        listOf("word", "워드"),
        listOf("powerpoint", "파워포인트", "피피티"),
        listOf("onenote", "원노트"),
        listOf("outlook", "아웃룩"),
        listOf("gmail", "지메일"),
        listOf("drive", "구글드라이브", "드라이브"),
        listOf("docs", "구글문서", "독스"),
        listOf("sheets", "구글시트", "시트"),
        listOf("slides", "구글슬라이드", "슬라이드"),
        listOf("keep", "구글킵", "킵"),
        listOf("calendar", "캘린더", "달력"),
        listOf("goodnotes", "굿노트"),
        listOf("chrome", "크롬"),
        listOf("samsung internet", "internet", "삼성인터넷", "인터넷"),
        listOf("edge", "엣지"),
        listOf("firefox", "파이어폭스"),
        listOf("whale", "웨일"),
        listOf("brave", "브레이브"),
        listOf("naver", "네이버"),
        listOf("naver map", "네이버지도", "네이버 지도", "네지"),
        listOf("kakaomap", "kakao map", "카카오맵", "카맵"),
        listOf("kakao t", "kakaot", "카카오택시", "카카오티"),
        listOf("tmap", "t map", "티맵"),
        listOf("google maps", "maps", "구글맵", "구글지도", "지도"),
        listOf("uber", "우버"),
        listOf("airbnb", "에어비앤비"),
        listOf("agoda", "아고다"),
        listOf("korail", "코레일"),
        listOf("toss", "토스"),
        listOf("kakaopay", "카카오페이", "카페이"),
        listOf("kakaobank", "카카오뱅크", "카뱅"),
        listOf("kbank", "케이뱅크", "케뱅"),
        listOf("samsung wallet", "samsung pay", "삼성월렛", "삼성페이", "삼페"),
        listOf("coupang", "쿠팡"),
        listOf("coupang eats", "쿠팡이츠"),
        listOf("baemin", "배달의민족", "배민"),
        listOf("yogiyo", "요기요"),
        listOf("karrot", "daangn", "당근", "당근마켓"),
        listOf("musinsa", "무신사"),
        listOf("olive young", "올리브영", "올영"),
        listOf("aliexpress", "알리", "알리익스프레스"),
        listOf("temu", "테무"),
        listOf("amazon", "아마존"),
        listOf("starbucks", "스타벅스", "스벅"),
        listOf("camera", "카메라"),
        listOf("gallery", "갤러리", "앨범"),
        listOf("photos", "구글포토", "포토", "사진"),
        listOf("settings", "설정"),
        listOf("clock", "시계", "알람"),
        listOf("calculator", "계산기"),
        listOf("contacts", "연락처", "전화번호부"),
        listOf("phone", "전화", "통화"),
        listOf("messages", "문자", "메시지"),
        listOf("samsung notes", "notes", "삼성노트", "노트", "메모"),
        listOf("my files", "files", "내파일", "파일"),
        listOf("play store", "플레이스토어", "구글플레이", "스토어"),
        listOf("galaxy store", "갤럭시스토어"),
        listOf("weather", "날씨"),
        listOf("papago", "파파고"),
        listOf("translate", "번역", "구글번역"),
        listOf("samsung health", "health", "삼성헬스", "헬스", "건강")
    )

    private fun compact(text: String): String = text.trim().lowercase().replace(" ", "")

    private fun extractChosung(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '\uAC00'..'\uD7A3') {
                val idx = (ch.code - 0xAC00) / (21 * 28)
                sb.append(CHOSUNG[idx])
            } else if (!ch.isWhitespace()) {
                sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }

    /**
     * Converts Hangul syllables or Jamo typed by mistake on a Korean 2-beolsik keyboard
     * into lowercase QWERTY ASCII (e.g. "ㅛㅐㅕㅅㅕㅠㄷ" -> "youtube", "초개ㅡㄷ" -> "chrome").
     */
    internal fun hangulToQwerty(text: String): String {
        val sb = StringBuilder(text.length * 2)
        for (ch in text) {
            when {
                ch in '\uAC00'..'\uD7A3' -> {
                    val code = ch.code - 0xAC00
                    val cho = code / (21 * 28)
                    val jung = (code % (21 * 28)) / 28
                    val jong = code % 28
                    sb.append(CHOSUNG_QWERTY[cho])
                    sb.append(JUNGSUNG_QWERTY[jung])
                    sb.append(JONGSUNG_QWERTY[jong])
                }
                JAMO_QWERTY.containsKey(ch) -> sb.append(JAMO_QWERTY[ch])
                else -> sb.append(ch)
            }
        }
        return sb.toString().lowercase()
    }

    private fun aliasesFor(label: String, packageName: String = ""): List<String> {
        val normLabel = compact(label)
        val normPkg = compact(packageName)
        if (normLabel.isEmpty() && normPkg.isEmpty()) return emptyList()
        val result = ArrayList<String>(4)
        for (group in ALIAS_GROUPS) {
            val hit = group.any { term ->
                val t = compact(term)
                t.length >= 2 && (normLabel == t || normLabel.contains(t) || (normPkg.isNotEmpty() && t.length >= 4 && normPkg.contains(t)))
            }
            if (hit) {
                result.addAll(group)
            }
        }
        return result
    }

    fun matches(label: String, query: String, packageName: String = ""): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        val qCompact = compact(q)
        val labelLow = label.lowercase()
        val labelCompact = compact(label)

        // 1. Direct & space-insensitive match + Hangul choseong on label
        if (labelLow.contains(q) || labelCompact.contains(qCompact)) return true
        if (extractChosung(label).contains(qCompact)) return true

        // 2. Korean <-> English alias match + choseong on aliases (e.g. "유튜브" or "ㅇㅌㅂ" -> YouTube)
        val aliases = aliasesFor(label, packageName)
        for (alias in aliases) {
            val aCompact = compact(alias)
            if (aCompact.contains(qCompact) || extractChosung(alias).contains(qCompact)) {
                return true
            }
        }

        // 3. Korean 2-beolsik keyboard typo -> English match (e.g. "ㅛㅐㅕㅅㅕㅠㄷ" -> "youtube")
        val qwerty = compact(hangulToQwerty(q))
        if (qwerty.length >= 2 && qwerty != qCompact) {
            if (labelCompact.contains(qwerty)) return true
            if (packageName.isNotEmpty() && compact(packageName).contains(qwerty)) return true
            for (alias in aliases) {
                if (compact(alias).contains(qwerty)) return true
            }
        }

        return false
    }

    /**
     * Ranks installed apps for voice commands like "유튜브 열어줘" so exact/alias matches
     * beat longer partial matches (e.g. "YouTube" beats "YouTube Studio" / "YouTube Music").
     */
    fun findBestApp(apps: List<InstalledApp>, query: String): InstalledApp? {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        val qCompact = compact(q)
        val qwerty = compact(hangulToQwerty(q))

        var best: InstalledApp? = null
        var bestScore = Int.MIN_VALUE

        for (app in apps) {
            val labelCompact = compact(app.label)
            val pkgCompact = compact(app.packageName)
            val aliases = aliasesFor(app.label, app.packageName)
            var score = Int.MIN_VALUE

            when {
                labelCompact == qCompact -> score = 1000
                aliases.any { compact(it) == qCompact } -> {
                    // Prefer primary app (e.g. "YouTube") over secondary ("YouTube Music" / "YouTube Studio")
                    val primaryBonus = if (aliases.any { compact(it) == labelCompact }) 80 else 0
                    score = 860 + primaryBonus - labelCompact.length
                }
                labelCompact.startsWith(qCompact) -> score = 750 - labelCompact.length
                labelCompact.contains(qCompact) -> score = 650 - labelCompact.length
                extractChosung(app.label).contains(qCompact) -> score = 600 - labelCompact.length
                aliases.any { compact(it).contains(qCompact) || extractChosung(it).contains(qCompact) } ->
                    score = 540 - labelCompact.length
                qwerty.length >= 2 && qwerty != qCompact && (labelCompact.contains(qwerty) || aliases.any { compact(it).contains(qwerty) }) ->
                    score = 500 - labelCompact.length
                pkgCompact.contains(qCompact) -> score = 400 - labelCompact.length
            }

            if (score > bestScore) {
                bestScore = score
                best = app
            }
        }
        return if (bestScore > Int.MIN_VALUE) best else null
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
