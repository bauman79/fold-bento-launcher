package com.personal.foldbento.model

import android.graphics.drawable.Drawable
import com.personal.foldbento.voice.avatarProfile
import com.personal.foldbento.voice.withAvatarProfile
import kotlinx.serialization.Serializable

@Serializable
enum class FoldMode {
    COVER,
    MAIN
}

@Serializable
enum class StyleMode(val label: String) {
    COLOR("컬러 모드"),
    MATRIX("매트릭스 (Bauman)")
}

@Serializable
enum class MatrixBackground(val label: String) {
    CARBON("카본 위브"),
    GRID("테크 그리드"),
    MATTE("매트 솔리드")
}

@Serializable
enum class ThemePreset(val label: String) {
    FOREST("포레스트"),
    HONEY("허니"),
    TERRACOTTA("테라코타")
}

@Serializable
enum class DarkModeOption(val label: String) {
    SYSTEM("시스템 연동"),
    LIGHT("라이트"),
    DARK("다크")
}

@Serializable
enum class TabIconKey {
    HOME,
    DIARY,
    FOCUS,
    APPS,
    STAR,
    BOOK,
    WORK,
    MEDIA,
    HEART,
    FOLDER
}

@Serializable
enum class BlockType {
    CUSTOM_TITLE,
    CLOCK_DATE,
    WEATHER_CARD,
    MEDIA_PLAYER,
    PINNED_APPS,
    APP_FOLDER,
    CALENDAR_CARD,
    TODO_CARD,
    MEMO_CARD,
    DDAY_CARD,
    PHOTO_GALLERY,
    SYSTEM_WIDGET,
    FOCUS_TIMER,
    THEME_SWITCH,
    QUICK_SEARCH,
    HABIT_TRACKER,
    DEVICE_STATS,
    WEB_SHORTCUT,
    PROJECT_TRACKER,
    UP_NEXT_TIMELINE,
    METRIC_COUNTER,
    MORI_VOICE_CARD,
    CLIPBOARD_SNIPPETS,
    MARKET_TICKER,
    VOICE_MEMO_CARD,
    SCENERY_CARD
}

@Serializable
enum class ClockDisplayStyle(val label: String) {
    DIGITAL_TELEMETRY("디지털 텔레메트리"),
    ANALOG_DIAL("아날로그 다이얼"),
    FLIP_DATE("플립 데이트")
}

@Serializable
enum class WeatherDisplayStyle(val label: String) {
    THERMAL_CARD("써멀 바 카드"),
    SLIM_PILL("슬림 컴팩트 바")
}

@Serializable
enum class MediaDisplayStyle(val label: String) {
    DECK_CARD("데크 카드"),
    EQUALIZER_BAR("이퀄라이저 바"),
    WAVEFORM_SLIM("슬림 웨이브폼")
}

@Serializable
enum class ThemeSwitchStyle(val label: String) {
    FULL_PANEL("풀 컨트롤"),
    NIGHT_PILL("나이트 슬림 스위치")
}

@Serializable
enum class TodoDisplayStyle(val label: String) {
    CHECKLIST("체크리스트"),
    SEGMENTED_BAR("세그먼트 달성 바"),
    COMPACT_SLIP("컴팩트 리스트")
}

@Serializable
enum class FocusTimerStyle(val label: String) {
    DIGITAL_TIMER("디지털 타이머"),
    ARC_RING("아크 링 타이머")
}

@Serializable
enum class HabitDisplayStyle(val label: String) {
    DOT_14("14일 도트"),
    STREAK_CALENDAR("월간 스트릭"),
    TOGGLE_TILE("원탭 스위치"),
    GOAL_RING("목표 링")
}

@Serializable
enum class DeviceStatsStyle(val label: String) {
    TELEMETRY_BARS("시스템 바"),
    CHARGE_BLOCK("충전 블록"),
    RADIAL_GAUGE("터빈 링")
}

@Serializable
enum class UpNextDisplayStyle(val label: String) {
    COUNTDOWN_CARD("카운트다운 카드"),
    DAY_TIMELINE("하루 타임라인")
}

@Serializable
enum class MetricDisplayStyle(val label: String) {
    SEMI_ARC("반원 아크 게이지"),
    BIG_PERCENT("대형 퍼센트"),
    PROGRESS_BAR("목표 진행 바")
}

@Serializable
data class ProjectStep(
    val id: String,
    val title: String,
    val done: Boolean = false
)

@Serializable
enum class CardSurfaceStyle(val label: String) {
    SOLID("솔리드"),
    GLASS("리퀴드 글래스"),
    CLEAR("클리어")
}

@Serializable
enum class CardSpacingMode(val label: String, val gapDp: Int) {
    COMPACT("촘촘", 8),
    NORMAL("보통", 12),
    RELAXED("여유", 16)
}

/** The one spot of a widget that may carry the point colour. */
@Serializable
enum class WidgetPoint { CALM, COLOR }

@Serializable
enum class CardStyle(val label: String) {
    LIGHT("라이트"),
    DARK("다크"),
    ACCENT("포인트")
}

@Serializable
enum class TitleLayoutStyle(val label: String) {
    EDITORIAL("에디토리얼"),
    POSTER("볼드 포스터 (BAUMAN)")
}

@Serializable
enum class AppBoxStyle(val label: String) {
    SQUARE("정사각형"),
    CIRCLE("원형"),
    ICON_ONLY("아이콘만")
}

@Serializable
enum class FolderLayoutStyle(val label: String) {
    COMPACT_2X2("2×2 모듈"),
    GRID_LARGE("확장 그리드"),
    HORIZONTAL_ROW("가로 도크")
}

@Serializable
enum class CalendarSource(val label: String) {
    DEFAULT("기본 캘린더"),
    NAVER("네이버 캘린더")
}

@Serializable
enum class CalendarDisplayStyle(val label: String) {
    COMPACT_WEEK("주간 컴팩트"),
    MONTH_GRID("월간 달력"),
    LARGE_SCHEDULE("대형 스케줄")
}

@Serializable
enum class CalendarThemeMode(val label: String) {
    AUTO("테마 자동"),
    LIGHT("라이트 고정"),
    DARK("다크 고정")
}

@Serializable
enum class TodoSource(val label: String) {
    BUILTIN("내장 할일"),
    EXTERNAL("외부 앱 연결")
}

@Serializable
enum class PhotoMode(val label: String) {
    PICKED("직접 선택한 사진"),
    DEVICE_RANDOM("기기 갤러리 랜덤")
}

@Serializable
data class DashboardTab(
    val id: String,
    val title: String,
    val iconKey: TabIconKey,
    val isAppsDrawer: Boolean = false,
    /** The only screen this tab is on; null = on both (every tab saved before 4.6.0). */
    val onlyOn: FoldMode? = null
) {
    fun isOn(foldMode: FoldMode): Boolean = onlyOn == null || onlyOn == foldMode
}

val FoldMode.screenName: String get() = if (this == FoldMode.COVER) "접은" else "펼친"

val FoldMode.other: FoldMode get() = if (this == FoldMode.COVER) FoldMode.MAIN else FoldMode.COVER

/** The tabs of one screen. Never empty, so a damaged file still opens. */
fun List<DashboardTab>.on(foldMode: FoldMode): List<DashboardTab> = filter { it.isOn(foldMode) }.ifEmpty { this }

/** A screen keeps the app drawer and at least one tab of its own. */
fun LauncherState.canDeleteTab(tabId: String, foldMode: FoldMode): Boolean {
    val shown = tabs.on(foldMode)
    return shown.size > 2 && shown.any { it.id == tabId && !it.isAppsDrawer }
}

/** Removes the tab and its widgets from one screen; the other screen keeps its own. */
fun LauncherState.withoutTab(tabId: String, foldMode: FoldMode): LauncherState = copy(
    tabs = tabs.mapNotNull {
        when {
            it.id != tabId || !it.isOn(foldMode) -> it
            it.onlyOn == null -> it.copy(onlyOn = foldMode.other)
            else -> null
        }
    },
    blocks = blocks.filterNot { it.tabId == tabId && it.foldMode == foldMode }
)

/** Puts a tab on [foldMode] as well, for widgets that are copied there. */
fun LauncherState.withTabOn(tabId: String, foldMode: FoldMode): LauncherState =
    copy(tabs = tabs.map { if (it.id == tabId && !it.isOn(foldMode)) it.copy(onlyOn = null) else it })

/** Tabs and widgets of [fresh], with everything else the user set or wrote kept as it is. */
fun LauncherState.withLayoutOf(fresh: LauncherState): LauncherState = copy(
    tabs = fresh.tabs,
    blocks = com.personal.foldbento.voice.AvatarCharacter.entries.fold(fresh.blocks) { all, who ->
        blocks.avatarProfile(who)?.let { all.withAvatarProfile(who, it) } ?: all
    }
)

@Serializable
data class DashboardBlock(
    val id: String,
    val foldMode: FoldMode,
    val tabId: String,
    val column: Int = 0, // 0 = left/single, 1 = right (Main unfolded)
    val order: Int = 0,
    val widthSpan: Int = 2, // 1 = half-width (1/2), 2 = full-width
    val type: BlockType,
    // Common
    val title: String = "",
    val subtitle: String = "",
    val cardStyle: CardStyle = CardStyle.LIGHT,
    val titleLayout: TitleLayoutStyle = TitleLayoutStyle.EDITORIAL,
    val heightDp: Int = 200,
    // CLOCK_DATE, WEATHER_CARD, MEDIA_PLAYER & THEME_SWITCH
    val use24Hour: Boolean = true,
    val clockDisplayStyle: ClockDisplayStyle = ClockDisplayStyle.DIGITAL_TELEMETRY,
    val weatherCity: String = "서울",
    val weatherUseCurrentLocation: Boolean = false,
    val weatherAppPackage: String = "",
    /** "lat,lon" of [weatherCity] when it was picked from a search; blank means the name is enough. */
    val weatherSpot: String = "",
    val scenery: com.personal.foldbento.scenery.Scenery = com.personal.foldbento.scenery.Scenery.AUTO,
    val weatherDisplayStyle: WeatherDisplayStyle = WeatherDisplayStyle.THERMAL_CARD,
    val mediaAppPackage: String = "",
    val mediaDisplayStyle: MediaDisplayStyle = MediaDisplayStyle.DECK_CARD,
    val themeSwitchStyle: ThemeSwitchStyle = ThemeSwitchStyle.FULL_PANEL,
    // MEMO_CARD & DDAY_CARD
    val memoText: String = "",
    val ddayTargetIso: String = "",
    // PINNED_APPS & APP_FOLDER
    val appPackages: List<String> = emptyList(),
    val appBoxStyle: AppBoxStyle = AppBoxStyle.SQUARE,
    val showAppLabels: Boolean = true,
    val folderLayoutStyle: FolderLayoutStyle = FolderLayoutStyle.COMPACT_2X2,
    val largeFolderIcons: Boolean = true,
    // CALENDAR_CARD & UP_NEXT_TIMELINE
    val calendarSource: CalendarSource = CalendarSource.DEFAULT,
    val customCalendarPackage: String = "",
    val calendarDisplayStyle: CalendarDisplayStyle = CalendarDisplayStyle.COMPACT_WEEK,
    val calendarLargeLight: Boolean = false,
    val calendarThemeMode: CalendarThemeMode = CalendarThemeMode.AUTO,
    val upNextDisplayStyle: UpNextDisplayStyle = UpNextDisplayStyle.COUNTDOWN_CARD,
    // TODO_CARD
    val todoSource: TodoSource = TodoSource.BUILTIN,
    val externalTodoPackage: String = "",
    val todoListId: String = "default",
    val todoDisplayStyle: TodoDisplayStyle = TodoDisplayStyle.CHECKLIST,
    // FOCUS_TIMER
    val focusTimerStyle: FocusTimerStyle = FocusTimerStyle.DIGITAL_TIMER,
    val focusDurationMinutes: Int = 25,
    // HABIT_TRACKER
    val habitCompletedDates: List<String> = emptyList(),
    val habitDisplayStyle: HabitDisplayStyle = HabitDisplayStyle.DOT_14,
    val habitGoalDays: Int = 30,
    // DEVICE_STATS
    val deviceStatsStyle: DeviceStatsStyle = DeviceStatsStyle.TELEMETRY_BARS,
    // PROJECT_TRACKER
    val projectDueLabel: String = "",
    val projectSteps: List<ProjectStep> = emptyList(),
    // METRIC_COUNTER
    val metricDisplayStyle: MetricDisplayStyle = MetricDisplayStyle.SEMI_ARC,
    val metricValue: Int = 0,
    val metricTarget: Int = 100,
    val metricStep: Int = 10,
    val metricUnit: String = "",
    // WEB_SHORTCUT (supports 1/4-width Bauman Matrix Dual-App Key!)
    val shortcutUrl: String = "",
    val shortcutPackage: String = "",
    val shortcutSwipePackage: String = "",
    val shortcutMatrixTextMode: Boolean = false,
    // PHOTO_GALLERY
    val photoMode: PhotoMode = PhotoMode.PICKED,
    val pickedImagePaths: List<String> = emptyList(),
    val photoCaption: String = "",
    // SYSTEM_WIDGET
    val appWidgetId: Int = -1,
    val widgetLabel: String = "",
    val widgetAulumuFrame: Boolean = true,
    val widgetMonochrome: Boolean = false,
    // MORI_VOICE_CARD
    val moriMouthStrength: Float = 1.0f,
    val moriReducedMotion: Boolean = false,
    val moriSyncOffsetMs: Int = 0,
    val moriExpressiveness: Int = 1,       // 0 calm, 1 normal, 2 rich
    val moriAutoGesture: Boolean = true,
    val moriIdlePlay: Boolean = true,
    val moriCharacter: com.personal.foldbento.voice.AvatarCharacter = com.personal.foldbento.voice.AvatarCharacter.MORI,
    /** Names, tones and voices of the characters that are not on the widget now. */
    val moriProfiles: Map<com.personal.foldbento.voice.AvatarCharacter, com.personal.foldbento.voice.AvatarProfile> = emptyMap(),
    val moriPersonaName: String = "모리",
    val moriTonePreset: com.personal.foldbento.voice.VoiceTonePreset = com.personal.foldbento.voice.VoiceTonePreset.WARM_POLITE,
    val moriPersonalityNote: String = "",
    val moriProviderOverride: String = "", // "" = inherit global, "GEMINI_LIVE", "OPENAI_REALTIME", "LOCAL_GEMMA"
    val moriVoiceOverride: String = "",    // "" = inherit global voice for selected provider
    // CLIPBOARD_SNIPPETS
    val clipboardSnippets: List<ClipboardSnippetItem> = emptyList(),
    // MARKET_TICKER
    val marketSymbols: List<String> = listOf("USD/KRW", "JPY100/KRW", "EUR/KRW", "BTC/USD"),
    // VOICE_MEMO_CARD
    val voiceMemoEntries: List<VoiceMemoEntry> = emptyList(),
    /** Folded to a small half-width tile; see [isCollapsed]. */
    val collapsed: Boolean = false,
    /** null = not chosen in the editor yet; see [pointOn]. */
    val point: WidgetPoint? = null
) {
    /** Whether the widget, as it is set up now, has a spot for the point colour. */
    val hasPoint: Boolean
        get() = when (type) {
            // Only the wide digital clock draws the battery ring.
            BlockType.CLOCK_DATE -> clockDisplayStyle == ClockDisplayStyle.DIGITAL_TELEMETRY && widthSpan >= 2
            BlockType.TODO_CARD -> todoSource == TodoSource.BUILTIN && todoDisplayStyle != TodoDisplayStyle.COMPACT_SLIP
            BlockType.PROJECT_TRACKER -> cardStyle != CardStyle.ACCENT
            BlockType.MEDIA_PLAYER, BlockType.FOCUS_TIMER, BlockType.HABIT_TRACKER,
            BlockType.DEVICE_STATS, BlockType.METRIC_COUNTER -> true
            else -> false
        }

    /** The clock and the player start calm; the others start with their point. */
    val pointOn: Boolean
        get() = hasPoint && when (point) {
            null -> type != BlockType.CLOCK_DATE && type != BlockType.MEDIA_PLAYER
            else -> point == WidgetPoint.COLOR
        }

    /** What the weather of this widget is stored under. */
    val weatherKey: String
        get() = when {
            weatherUseCurrentLocation -> com.personal.foldbento.data.WeatherRepository.CURRENT_LOCATION_KEY
            weatherSpot.isNotBlank() -> "${weatherCity.ifBlank { "서울" }}@$weatherSpot"
            else -> weatherCity.ifBlank { "서울" }
        }

    /** Only widgets that are opened when needed can be folded. */
    fun isCollapsed(): Boolean = collapsed && type.canCollapse

    /** 4-unit Bento width: 0 = 1/4 (1 unit), 1 = 1/2 (2 units), 2 = Full (4 units). */
    fun gridUnits(): Int = when {
        isCollapsed() -> 2
        widthSpan == 0 -> 1
        widthSpan == 1 -> 2
        else -> 4
    }
}

/** Widgets that fold to a tile. Cards meant to be read at a glance (clock, weather, photos) do not. */
val BlockType.canCollapse: Boolean
    get() = when (this) {
        BlockType.CLIPBOARD_SNIPPETS, BlockType.MEMO_CARD, BlockType.VOICE_MEMO_CARD,
        BlockType.MARKET_TICKER, BlockType.TODO_CARD -> true
        else -> false
    }

@Serializable
data class ClipboardSnippetItem(
    val id: String,
    val label: String,
    val value: String,
    val masked: Boolean = false
)

@Serializable
data class VoiceMemoEntry(
    val id: String,
    val text: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class LayoutPresetSlot(
    val slotId: String,
    val name: String,
    val blocks: List<DashboardBlock> = emptyList(),
    val tabs: List<DashboardTab> = emptyList(),
    val savedAtMillis: Long = 0L
)

@Serializable
data class TodoItem(
    val id: String,
    val title: String,
    val note: String = "",
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val listId: String = "default"
)

@Serializable
enum class CompanionCharacter(val label: String, val subtitle: String) {
    BAUMAN_BOT("바우만 봇", "시그니처 미니 로봇"),
    CAT_BLACK("검둥이", "황금빛 눈 검은 고양이"),
    CAT_KOSHORT("코숏", "고등어 줄무늬 태비"),
    CAT_CHEESE("노랭이", "황색·흰색 치즈 얼룩"),
    SAMURAI("사무라이", "사슴뿔 삿갓의 검객");

    val isCat: Boolean get() = this == CAT_BLACK || this == CAT_KOSHORT || this == CAT_CHEESE
}

@Serializable
enum class CompanionOutfit(val label: String) {
    NATURAL("기본 니트 후드티"),
    CHIC_HOODIE("니트 후드티"),
    CLASSIC_SUIT("차콜 정장 · 분홍 넥타이"),
    WARM_OUTING("여행복 · 배낭/카메라"),
    YELLOW_RAINCOAT("노란 우비 · 장화"),
    STEALTH_HOODIE("블랙 후드"),
    TECH_SPORT("스포티 룩")
}

/** Fixed home screens without free widget placement. */
@Serializable
enum class SimpleStyle(val label: String, val hint: String) {
    DAY("하루", "오늘 일정 중심"),
    PIECE("조각", "날씨와 음악 조각"),
    SAY("한마디", "오늘을 한 문장으로")
}

@Serializable
data class SimpleModeSettings(
    val enabled: Boolean = false,
    val style: SimpleStyle = SimpleStyle.DAY,
    /** Second colour set of the same screen. */
    val alt: Boolean = false
)

@Serializable
data class LauncherState(
    val simpleMode: SimpleModeSettings = SimpleModeSettings(),
    val version: Int = 3,
    val styleMode: StyleMode = StyleMode.MATRIX,
    val matrixBackground: MatrixBackground = MatrixBackground.CARBON,
    val themePreset: ThemePreset = ThemePreset.FOREST,
    val darkMode: DarkModeOption = DarkModeOption.SYSTEM,
    val globalAppBoxStyle: AppBoxStyle = AppBoxStyle.SQUARE,
    val monochromeAppIcons: Boolean = false,
    val dockSwipeMode: Boolean = false,
    val cardSurfaceStyle: CardSurfaceStyle = CardSurfaceStyle.SOLID,
    val cardSpacingMode: CardSpacingMode = CardSpacingMode.NORMAL,
    val wallpaperPath: String = "",
    val wallpaperBlurDp: Int = 8,
    val wallpaperDimAlpha: Float = 0.25f,
    val autoTimeRoutineEnabled: Boolean = false,
    val autoMorningTabId: String = "",
    val autoEveningTabId: String = "",
    val layoutPresets: List<LayoutPresetSlot> = emptyList(),
    val companionEnabled: Boolean = false,
    val companionInteractive: Boolean = false,
    val companionCharacter: CompanionCharacter = CompanionCharacter.BAUMAN_BOT,
    val companionCharacters: List<CompanionCharacter> = emptyList(),
    val companionOutfit: CompanionOutfit = CompanionOutfit.NATURAL,
    val companionHeightDp: Float = 80f,
    val companionCatHeightDp: Float = 68f,
    val companionCustomName: String = "",
    val companionActivityLevel: Float = 0.30f,
    val companionReducedMotion: Boolean = false,
    val companionDebugOverlay: Boolean = false,
    val companionExcludedBlockIds: List<String> = emptyList(),
    val voiceSettings: com.personal.foldbento.voice.VoiceSettings = com.personal.foldbento.voice.VoiceSettings(),
    val hiddenPackages: List<String> = emptyList(),
    val recentPackages: List<String> = emptyList(),
    val tabs: List<DashboardTab> = defaultTabs(),
    val blocks: List<DashboardBlock> = emptyList(),
    val todos: List<TodoItem> = defaultTodos()
) {
    fun activeCompanionCharacters(): List<CompanionCharacter> =
        companionCharacters.distinct().ifEmpty { listOf(companionCharacter) }
}

data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable? = null,
    val canUninstall: Boolean = true
)

data class CalendarEventItem(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val location: String = "",
    val displayColor: Int = 0
)

fun defaultTabs(): List<DashboardTab> = listOf(
    DashboardTab(id = "home", title = "홈", iconKey = TabIconKey.HOME),
    DashboardTab(id = "diary", title = "다이어리", iconKey = TabIconKey.DIARY),
    DashboardTab(id = "focus", title = "워크", iconKey = TabIconKey.FOCUS),
    DashboardTab(id = "apps", title = "앱", iconKey = TabIconKey.APPS, isAppsDrawer = true)
)

fun defaultTodos(): List<TodoItem> = listOf(
    TodoItem(id = "t1", title = "아침 루틴 & 스트레칭", note = "오전 7:30", done = false),
    TodoItem(id = "t2", title = "오늘 꼭 끝낼 핵심 업무 1가지", note = "집중", done = false),
    TodoItem(id = "t3", title = "저녁 하루 회고 기록하기", note = "다이어리", done = false)
)
