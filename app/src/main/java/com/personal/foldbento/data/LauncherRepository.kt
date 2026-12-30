package com.personal.foldbento.data

import android.content.Context
import com.personal.foldbento.model.AppBoxStyle
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.CalendarSource
import com.personal.foldbento.model.CardStyle
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.FolderLayoutStyle
import com.personal.foldbento.model.InstalledApp
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.model.MatrixBackground
import com.personal.foldbento.model.PhotoMode
import com.personal.foldbento.model.StyleMode
import com.personal.foldbento.model.TitleLayoutStyle
import com.personal.foldbento.model.TodoSource
import com.personal.foldbento.model.defaultTabs
import com.personal.foldbento.model.defaultTodos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.UUID

class LauncherRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val stateFile: File by lazy {
        File(context.filesDir, "fold_bento_state_v2.json")
    }

    private val legacyStateFile: File by lazy {
        File(context.filesDir, "fold_bento_state_v1.json")
    }

    /**
     * Synchronously reads the saved dashboard JSON (~10-30KB) during ViewModel creation so frame 0
     * renders immediately with zero blank-screen flash while installed app icons load in background.
     */
    fun loadSavedStateSync(): LauncherState? {
        if (!stateFile.exists()) return null
        val loaded = runCatching {
            json.decodeFromString<LauncherState>(stateFile.readText())
        }.getOrNull() ?: return null
        return loaded.takeIf { it.tabs.isNotEmpty() }
    }

    suspend fun loadState(
        installedApps: List<InstalledApp>,
        appsRepo: InstalledAppsRepository,
        mediaHelper: MediaControlHelper,
        weatherRepo: WeatherRepository
    ): LauncherState = withContext(Dispatchers.IO) {
        if (stateFile.exists()) {
            val loaded = runCatching {
                json.decodeFromString<LauncherState>(stateFile.readText())
            }.getOrNull()
            if (loaded != null && loaded.tabs.isNotEmpty()) {
                var current = loaded
                if (current.version < 4) {
                    current = current.copy(
                        version = 4,
                        blocks = current.blocks.map { blk ->
                            if (blk.type == BlockType.APP_FOLDER) {
                                blk.copy(widthSpan = 1, largeFolderIcons = true)
                            } else blk
                        }
                    )
                    saveState(current)
                }
                if (current.blocks.any { it.title == "AULUMU // BOARD-01" }) {
                    current = current.copy(
                        blocks = current.blocks.map { blk ->
                            if (blk.title == "AULUMU // BOARD-01") blk.copy(title = "BAUMAN // BOARD-01") else blk
                        }
                    )
                    saveState(current)
                }
                return@withContext current
            }
        }
        val migratedTodos = if (legacyStateFile.exists()) {
            runCatching {
                json.decodeFromString<LauncherState>(legacyStateFile.readText()).todos
            }.getOrNull()
        } else null

        val initial = createInitialAulumuState(installedApps, appsRepo, mediaHelper, weatherRepo).let { base ->
            if (!migratedTodos.isNullOrEmpty()) base.copy(todos = migratedTodos) else base
        }
        saveState(initial)
        initial
    }

    suspend fun saveState(state: LauncherState) = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(context.filesDir, "fold_bento_state_v2.tmp")
            tmp.writeText(json.encodeToString(state))
            tmp.renameTo(stateFile)
        }
    }

    fun exportJson(state: LauncherState): String = json.encodeToString(state)

    fun importJson(raw: String): Result<LauncherState> = runCatching {
        val parsed = json.decodeFromString<LauncherState>(raw)
        require(parsed.tabs.isNotEmpty()) { "탭 데이터가 비어 있습니다." }
        parsed
    }

    fun createInitialAulumuState(
        installedApps: List<InstalledApp>,
        appsRepo: InstalledAppsRepository,
        mediaHelper: MediaControlHelper,
        weatherRepo: WeatherRepository
    ): LauncherState {
        val pkgSet = installedApps.map { it.packageName }.toSet()
        val homeApps = appsRepo.detectSuggestedHomePackages(installedApps)
        val extraApps = installedApps.map { it.packageName }.filter { it !in homeApps }
        val folderA = extraApps.take(6)
        val folderB = extraApps.drop(6).take(6).ifEmpty { homeApps }
        val defaultMusicPkg = mediaHelper.detectDefaultMusicPackage(pkgSet)
        val defaultWeatherPkg = weatherRepo.detectDefaultWeatherPackage(pkgSet)
        val targetDday = LocalDate.now().plusDays(14).toString()

        val blocks = listOf(
            // ===== COVER: HOME (AULUMU FLEXIBLE WIDTH BENTO) =====
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "home",
                column = 0,
                order = 0,
                widthSpan = 2,
                type = BlockType.CLOCK_DATE,
                title = "BAUMAN // BOARD-01",
                subtitle = "SYS NOMINAL",
                use24Hour = true
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "home",
                column = 0,
                order = 1,
                widthSpan = 1,
                type = BlockType.WEATHER_CARD,
                title = "WTH // SEOUL",
                weatherCity = "서울",
                weatherAppPackage = defaultWeatherPkg
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "home",
                column = 0,
                order = 2,
                widthSpan = 1,
                type = BlockType.THEME_SWITCH,
                title = "테마 스위치"
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "home",
                column = 0,
                order = 3,
                widthSpan = 2,
                type = BlockType.PINNED_APPS,
                title = "QUICK LAUNCH",
                appPackages = homeApps,
                appBoxStyle = AppBoxStyle.SQUARE
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "home",
                column = 0,
                order = 4,
                widthSpan = 1,
                type = BlockType.APP_FOLDER,
                title = "FINANCE // 금융",
                appPackages = folderA,
                folderLayoutStyle = FolderLayoutStyle.COMPACT_2X2,
                largeFolderIcons = true
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "home",
                column = 0,
                order = 5,
                widthSpan = 1,
                type = BlockType.APP_FOLDER,
                title = "TRANSIT // 이동",
                appPackages = folderB,
                folderLayoutStyle = FolderLayoutStyle.COMPACT_2X2,
                largeFolderIcons = true
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "home",
                column = 0,
                order = 6,
                widthSpan = 2,
                type = BlockType.PHOTO_GALLERY,
                title = "CAM-01 // GALLERY",
                photoMode = PhotoMode.DEVICE_RANDOM,
                photoCaption = "탭해서 랜덤 갤러리 전환",
                heightDp = 152
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "home",
                column = 0,
                order = 7,
                widthSpan = 2,
                type = BlockType.MEDIA_PLAYER,
                title = "MEDIA // DECK",
                mediaAppPackage = defaultMusicPkg
            ),

            // ===== MAIN (UNFOLDED): HOME =====
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "home",
                column = 0,
                order = 0,
                widthSpan = 2,
                type = BlockType.CLOCK_DATE,
                title = "BAUMAN // BOARD-01",
                subtitle = "SYS NOMINAL",
                use24Hour = true
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "home",
                column = 0,
                order = 1,
                widthSpan = 2,
                type = BlockType.PINNED_APPS,
                title = "QUICK LAUNCH",
                appPackages = homeApps,
                appBoxStyle = AppBoxStyle.SQUARE
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "home",
                column = 0,
                order = 2,
                widthSpan = 2,
                type = BlockType.MEDIA_PLAYER,
                title = "MEDIA // DECK",
                mediaAppPackage = defaultMusicPkg
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "home",
                column = 1,
                order = 0,
                widthSpan = 1,
                type = BlockType.WEATHER_CARD,
                title = "WTH // SEOUL",
                weatherCity = "서울",
                weatherAppPackage = defaultWeatherPkg
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "home",
                column = 1,
                order = 1,
                widthSpan = 1,
                type = BlockType.THEME_SWITCH,
                title = "테마 스위치"
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "home",
                column = 1,
                order = 2,
                widthSpan = 1,
                type = BlockType.APP_FOLDER,
                title = "FINANCE // 금융",
                appPackages = folderA,
                largeFolderIcons = true
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "home",
                column = 1,
                order = 3,
                widthSpan = 1,
                type = BlockType.APP_FOLDER,
                title = "TRANSIT // 이동",
                appPackages = folderB,
                largeFolderIcons = true
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "home",
                column = 1,
                order = 4,
                widthSpan = 2,
                type = BlockType.PHOTO_GALLERY,
                title = "CAM-01 // GALLERY",
                photoMode = PhotoMode.DEVICE_RANDOM,
                photoCaption = "탭해서 랜덤 갤러리 전환",
                heightDp = 165
            ),

            // ===== COVER: DIARY =====
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "diary",
                column = 0,
                order = 0,
                widthSpan = 2,
                type = BlockType.CUSTOM_TITLE,
                title = "MY DIARY",
                subtitle = "architecture, daily routine, manage...",
                cardStyle = CardStyle.LIGHT,
                titleLayout = TitleLayoutStyle.POSTER
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "diary",
                column = 0,
                order = 1,
                widthSpan = 2,
                type = BlockType.CALENDAR_CARD,
                title = "달력",
                calendarSource = CalendarSource.DEFAULT
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "diary",
                column = 0,
                order = 2,
                widthSpan = 2,
                type = BlockType.TODO_CARD,
                title = "오늘의 할 일",
                todoSource = TodoSource.BUILTIN
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "diary",
                column = 0,
                order = 3,
                widthSpan = 1,
                type = BlockType.DDAY_CARD,
                title = "프로젝트 목표",
                ddayTargetIso = targetDday
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "diary",
                column = 0,
                order = 4,
                widthSpan = 1,
                type = BlockType.MEMO_CARD,
                title = "QUICK MEMO",
                memoText = "탭해서 바로 메모를 남겨보세요."
            ),

            // ===== MAIN (UNFOLDED): DIARY =====
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "diary",
                column = 0,
                order = 0,
                widthSpan = 2,
                type = BlockType.CUSTOM_TITLE,
                title = "MY DIARY",
                subtitle = "architecture, daily routine, manage...",
                cardStyle = CardStyle.LIGHT,
                titleLayout = TitleLayoutStyle.POSTER
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "diary",
                column = 0,
                order = 1,
                widthSpan = 2,
                type = BlockType.CALENDAR_CARD,
                title = "달력",
                calendarSource = CalendarSource.DEFAULT
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "diary",
                column = 1,
                order = 0,
                widthSpan = 2,
                type = BlockType.TODO_CARD,
                title = "오늘의 할 일",
                todoSource = TodoSource.BUILTIN
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "diary",
                column = 1,
                order = 1,
                widthSpan = 1,
                type = BlockType.DDAY_CARD,
                title = "프로젝트 목표",
                ddayTargetIso = targetDday
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "diary",
                column = 1,
                order = 2,
                widthSpan = 1,
                type = BlockType.MEMO_CARD,
                title = "QUICK MEMO",
                memoText = "탭해서 바로 메모를 남겨보세요."
            ),

            // ===== COVER: FOCUS =====
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "focus",
                column = 0,
                order = 0,
                widthSpan = 2,
                type = BlockType.FOCUS_TIMER,
                title = "CHRONO // 25M",
                subtitle = "DEEP FOCUS SESSION",
                cardStyle = CardStyle.DARK
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "focus",
                column = 0,
                order = 1,
                widthSpan = 2,
                type = BlockType.MEDIA_PLAYER,
                title = "FOCUS AUDIO",
                mediaAppPackage = defaultMusicPkg
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.COVER,
                tabId = "focus",
                column = 0,
                order = 2,
                widthSpan = 2,
                type = BlockType.TODO_CARD,
                title = "업무 체크리스트",
                todoSource = TodoSource.BUILTIN
            ),

            // ===== MAIN: FOCUS =====
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "focus",
                column = 0,
                order = 0,
                widthSpan = 2,
                type = BlockType.FOCUS_TIMER,
                title = "CHRONO // 25M",
                subtitle = "DEEP FOCUS SESSION",
                cardStyle = CardStyle.DARK
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "focus",
                column = 0,
                order = 1,
                widthSpan = 2,
                type = BlockType.MEDIA_PLAYER,
                title = "FOCUS AUDIO",
                mediaAppPackage = defaultMusicPkg
            ),
            DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = FoldMode.MAIN,
                tabId = "focus",
                column = 1,
                order = 0,
                widthSpan = 2,
                type = BlockType.TODO_CARD,
                title = "업무 체크리스트",
                todoSource = TodoSource.BUILTIN
            )
        )

        return LauncherState(
            version = 4,
            styleMode = StyleMode.MATRIX,
            matrixBackground = MatrixBackground.CARBON,
            tabs = defaultTabs(),
            blocks = blocks,
            todos = defaultTodos()
        )
    }
}
