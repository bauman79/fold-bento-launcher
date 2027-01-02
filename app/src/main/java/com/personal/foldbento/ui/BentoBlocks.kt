package com.personal.foldbento.ui

import android.net.Uri
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import com.personal.foldbento.voice.avatarName
import com.personal.foldbento.data.CalendarReader
import com.personal.foldbento.data.KoreanSearchUtil
import com.personal.foldbento.data.MediaControlHelper
import com.personal.foldbento.data.WeatherSnapshot
import com.personal.foldbento.data.buildMonthCalendarCells
import com.personal.foldbento.model.AppBoxStyle
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.CalendarDisplayStyle
import com.personal.foldbento.model.CalendarEventItem
import com.personal.foldbento.model.CalendarSource
import com.personal.foldbento.model.CalendarThemeMode
import com.personal.foldbento.model.CardStyle
import com.personal.foldbento.model.ClockDisplayStyle
import com.personal.foldbento.model.DarkModeOption
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.DeviceStatsStyle
import com.personal.foldbento.model.FocusTimerStyle
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.FolderLayoutStyle
import com.personal.foldbento.model.HabitDisplayStyle
import com.personal.foldbento.model.InstalledApp
import com.personal.foldbento.model.MediaDisplayStyle
import com.personal.foldbento.model.PhotoMode
import com.personal.foldbento.model.StyleMode
import com.personal.foldbento.model.ThemeSwitchStyle
import com.personal.foldbento.model.TitleLayoutStyle
import com.personal.foldbento.model.TodoDisplayStyle
import com.personal.foldbento.model.TodoItem
import com.personal.foldbento.model.TodoSource
import com.personal.foldbento.model.WeatherDisplayStyle
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.widget.WidgetHostManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BentoBlockContainer(
    block: DashboardBlock,
    foldMode: FoldMode,
    editMode: Boolean,
    darkModeOption: DarkModeOption,
    styleMode: StyleMode,
    appsByPackage: Map<String, InstalledApp>,
    allInstalledApps: List<InstalledApp> = emptyList(),
    selectedDate: LocalDate,
    calendarEvents: List<CalendarEventItem>,
    upcomingCalendarEvents: Map<LocalDate, List<CalendarEventItem>> = emptyMap(),
    hasCalendarPermission: Boolean,
    hasMediaPermission: Boolean,
    hasLocationPermission: Boolean = false,
    todos: List<TodoItem>,
    weatherSnapshot: WeatherSnapshot?,
    randomPhotoUri: Uri?,
    pickedPhotoIndex: Int,
    widgetHostManager: WidgetHostManager,
    mediaControlHelper: MediaControlHelper,
    isHalfWidth: Boolean = block.widthSpan == 1,
    matchRowHeight: Boolean = false,
    moduleIndex: Int = 2,
    onJumpToDiary: () -> Unit = {},
    onLongPressEnterEdit: () -> Unit,
    onSelectDarkMode: (DarkModeOption) -> Unit,
    onToggleStyleMode: () -> Unit,
    onToggleWidthSpan: () -> Unit,
    onToggleCollapsed: () -> Unit = {},
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSwapColumn: () -> Unit,
    onResizeHeight: (Int) -> Unit,
    onSetHeightDp: (Int) -> Unit = {},
    onEditBlock: () -> Unit,
    onDeleteBlock: () -> Unit,
    onLaunchPackage: (String) -> Unit,
    onOpenFolder: (DashboardBlock) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenCalendarApp: (CalendarSource, String) -> Unit,
    onInsertCalendarEvent: (LocalDate, CalendarSource, String) -> Unit = { _, _, _ -> },
    onAddSystemWidgetQuick: () -> Unit,
    onAddTodo: (String, String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onUpdateTodo: (String, String) -> Unit = { _, _ -> },
    onDeleteTodo: (String) -> Unit,
    onToggleHabitDate: (String, String) -> Unit = { _, _ -> },
    onCompleteNextProjectStep: (String) -> Unit = {},
    onAdjustMetricValue: (String, Int) -> Unit = { _, _ -> },
    onRequestMediaPermission: () -> Unit,
    onRequestLocationPermission: () -> Unit = {},
    onPickPhotos: (String) -> Unit,
    onShufflePhoto: (String) -> Unit,
    onRefreshWeather: (String) -> Unit,
    moriHomeActive: Boolean = true,
    globalReducedMotion: Boolean = false,
    voiceUi: com.personal.foldbento.voice.VoiceUiSnapshot = com.personal.foldbento.voice.VoiceUiSnapshot(),
    activeMoriTurn: dev.mori.b4.MoriTurn? = null,
    isAudioRecordCapturing: Boolean = false,
    moriSpeaker: com.personal.foldbento.voice.AvatarCharacter? = null,
    moriSpeakerElsewhere: Boolean = false,
    onToggleMoriVoice: () -> Unit = {},
    onStopVoice: () -> Unit = {},
    onMorningBriefing: () -> Unit = {},
    moriCamera: com.personal.foldbento.voice.MoriCameraUi? = null,
    marketTickerSnapshot: com.personal.foldbento.data.MarketTickerSnapshot = com.personal.foldbento.data.MarketTickerSnapshot(),
    hasMicPermission: Boolean = false,
    onRequestMicPermission: () -> Unit = {},
    onRefreshMarketTicker: () -> Unit = {},
    onAddVoiceMemo: (String, String) -> Unit = { _, _ -> },
    onDeleteVoiceMemo: (String, String) -> Unit = { _, _ -> },
    onCopyFeedback: (String) -> Unit = {}
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val outerShape = RoundedCornerShape(colors.cardRadius)
    var isDraggingBlock by remember(block.id) { mutableStateOf(false) }
    var dragDeltaX by remember(block.id) { mutableStateOf(0f) }
    var dragDeltaY by remember(block.id) { mutableStateOf(0f) }
    var showDeleteConfirm by remember(block.id) { mutableStateOf(false) }

    val dragScale by animateFloatAsState(
        targetValue = if (isDraggingBlock) 1.035f else 1f,
        label = "drag-scale"
    )
    val dragAlpha by animateFloatAsState(
        targetValue = if (isDraggingBlock) 0.94f else 1f,
        label = "drag-alpha"
    )

    if (showDeleteConfirm) {
        val displayTitle = block.title.replace("\n", " ").trim().takeIf { it.isNotBlank() }
        val typeLabel = blockTypeKoreanLabel(block)
        val labelSummary = if (displayTitle != null && displayTitle != typeLabel) "$typeLabel ($displayTitle)" else typeLabel
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = if (colors.isDark) Color(0xFF242936) else Color(0xFFFFFFFF),
            titleContentColor = colors.ink,
            textContentColor = colors.muted,
            title = {
                Text(
                    text = "위젯을 삭제할까요?",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "'$labelSummary' 위젯을 현재 화면에서 제거합니다. 삭제 후 상단 되돌리기(↩)로 복구할 수도 있습니다.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteBlock()
                    }
                ) {
                    Text("삭제", color = Color(0xFFD9534F), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("취소", color = colors.ink, fontWeight = FontWeight.Medium)
                }
            }
        )
    }

    // Zero-layout-jump overlay Box: edit controls float cleanly on corners without pushing cards down!
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (matchRowHeight) Modifier.fillMaxHeight() else Modifier)
            .zIndex(if (isDraggingBlock) 20f else 0f)
            .graphicsLayer {
                scaleX = dragScale
                scaleY = dragScale
                alpha = dragAlpha
                if (isDraggingBlock) {
                    translationX = dragDeltaX.coerceIn(-160f, 160f)
                    translationY = dragDeltaY.coerceIn(-160f, 160f)
                    shadowElevation = 28f
                }
            }
            .then(
                if (editMode) {
                    Modifier.border(
                        width = if (isDraggingBlock) 2.2.dp else 1.5.dp,
                        color = if (isDraggingBlock) colors.signalRed else colors.accent,
                        shape = outerShape
                    )
                } else {
                    Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressEnterEdit()
                        }
                    )
                }
            )
    ) {
        val cardFill = if (matchRowHeight) Modifier.fillMaxHeight() else Modifier

        when (block.type) {
            BlockType.CUSTOM_TITLE -> CustomTitleCard(
                block = block,
                isHalfWidth = isHalfWidth,
                modifier = cardFill,
                onEdit = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.CLOCK_DATE -> ClockDateWidgetCard(
                block = block,
                isHalfWidth = isHalfWidth,
                pendingTodoCount = todos.count { !it.done },
                editMode = editMode,
                modifier = cardFill,
                matchRowHeight = matchRowHeight,
                onJumpToDiary = onJumpToDiary,
                onEdit = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.WEATHER_CARD -> WeatherBentoCard(
                block = block,
                snapshot = weatherSnapshot,
                hasLocationPermission = hasLocationPermission,
                isHalfWidth = isHalfWidth,
                editMode = editMode,
                modifier = cardFill,
                onLaunchApp = onLaunchPackage,
                onRequestLocationPermission = onRequestLocationPermission,
                onRefresh = {
                    val key = if (block.weatherUseCurrentLocation) {
                        com.personal.foldbento.data.WeatherRepository.CURRENT_LOCATION_KEY
                    } else {
                        block.weatherCity
                    }
                    onRefreshWeather(key)
                },
                onConfigure = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.MEDIA_PLAYER -> MediaPlayerWidgetCard(
                block = block,
                isHalfWidth = isHalfWidth,
                appsByPackage = appsByPackage,
                mediaControlHelper = mediaControlHelper,
                modifier = cardFill,
                onLaunchPackage = onLaunchPackage,
                onConfigure = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.THEME_SWITCH -> ThemeSwitchWidgetCard(
                block = block,
                darkModeOption = darkModeOption,
                styleMode = styleMode,
                isHalfWidth = isHalfWidth,
                modifier = cardFill,
                onSelectDarkMode = onSelectDarkMode,
                onToggleStyleMode = onToggleStyleMode,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.PINNED_APPS -> PinnedAppsCard(
                block = block,
                isHalfWidth = isHalfWidth,
                appsByPackage = appsByPackage,
                editMode = editMode,
                modifier = cardFill,
                matchRowHeight = matchRowHeight,
                onLaunch = onLaunchPackage,
                onEditApps = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.APP_FOLDER -> AppFolderCard(
                block = block,
                appsByPackage = appsByPackage,
                isHalfWidth = isHalfWidth,
                moduleIndex = moduleIndex,
                modifier = cardFill,
                onClick = { if (editMode) onEditBlock() else onOpenFolder(block) },
                onLongPress = onLongPressEnterEdit
            )
            BlockType.CALENDAR_CARD -> CalendarBentoCard(
                block = block,
                appsByPackage = appsByPackage,
                selectedDate = selectedDate,
                events = calendarEvents,
                upcomingEvents = upcomingCalendarEvents,
                hasPermission = hasCalendarPermission,
                matchRowHeight = matchRowHeight,
                modifier = cardFill,
                onSelectDate = onSelectDate,
                onRequestPermission = onRequestCalendarPermission,
                onOpenCalendar = { onOpenCalendarApp(block.calendarSource, block.customCalendarPackage) },
                onInsertEvent = { onInsertCalendarEvent(selectedDate, block.calendarSource, block.customCalendarPackage) },
                onConfigure = onEditBlock,
                onAddWidgetShortcut = onAddSystemWidgetQuick,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.TODO_CARD -> if (block.isCollapsed()) CollapsedWidgetTile(
                icon = Icons.Rounded.Checklist,
                title = widgetTitle(block),
                summary = todoSummary(todos, block.todoListId, block.todoSource),
                modifier = cardFill,
                onExpand = onToggleCollapsed,
                onLongPress = onLongPressEnterEdit
            ) else TodoBentoCard(
                block = block,
                todos = todos,
                appsByPackage = appsByPackage,
                matchRowHeight = matchRowHeight,
                modifier = cardFill,
                onAddTodo = { text -> onAddTodo(text, block.todoListId.ifBlank { "default" }) },
                onToggleTodo = onToggleTodo,
                onUpdateTodo = onUpdateTodo,
                onDeleteTodo = onDeleteTodo,
                onLaunchExternal = onLaunchPackage,
                onConfigure = onEditBlock,
                onAddWidgetShortcut = onAddSystemWidgetQuick,
                onCollapse = onToggleCollapsed,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.MEMO_CARD -> if (block.isCollapsed()) CollapsedWidgetTile(
                icon = Icons.Rounded.EditNote,
                title = widgetTitle(block),
                summary = memoSummary(block.memoText),
                modifier = cardFill,
                onExpand = onToggleCollapsed,
                onLongPress = onLongPressEnterEdit
            ) else MemoBentoCard(
                block = block,
                modifier = cardFill,
                onCollapse = onToggleCollapsed,
                onEdit = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.DDAY_CARD -> DdayBentoCard(
                block = block,
                modifier = cardFill,
                onEdit = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.PHOTO_GALLERY -> PhotoGalleryCard(
                block = block,
                hasMediaPermission = hasMediaPermission,
                randomPhotoUri = randomPhotoUri,
                pickedPhotoIndex = pickedPhotoIndex,
                matchRowHeight = matchRowHeight,
                modifier = cardFill,
                onRequestPermission = onRequestMediaPermission,
                onPickPhotos = { onPickPhotos(block.id) },
                onShuffle = { onShufflePhoto(block.id) },
                onConfigure = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.FOCUS_TIMER -> FocusTimerCard(
                block = block,
                isHalfWidth = isHalfWidth,
                modifier = cardFill,
                matchRowHeight = matchRowHeight,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.SYSTEM_WIDGET -> SystemWidgetCard(
                block = block,
                foldMode = foldMode,
                isHalfWidth = isHalfWidth,
                widgetHostManager = widgetHostManager,
                modifier = cardFill
            )
            BlockType.QUICK_SEARCH -> QuickSearchCard(
                block = block,
                installedApps = allInstalledApps,
                modifier = cardFill,
                onLaunchPackage = onLaunchPackage,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.HABIT_TRACKER -> HabitTrackerCard(
                block = block,
                isHalfWidth = isHalfWidth,
                modifier = cardFill,
                onToggleDate = { iso -> onToggleHabitDate(block.id, iso) },
                onConfigure = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.DEVICE_STATS -> DeviceStatsCard(
                block = block,
                isHalfWidth = isHalfWidth,
                modifier = cardFill,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.WEB_SHORTCUT -> WebShortcutCard(
                block = block,
                appsByPackage = appsByPackage,
                isHalfWidth = isHalfWidth,
                editMode = editMode,
                modifier = cardFill,
                onLaunchPackage = onLaunchPackage,
                onConfigure = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.PROJECT_TRACKER -> ProjectTrackerCard(
                block = block,
                isHalfWidth = isHalfWidth,
                modifier = cardFill,
                onCompleteNextStep = { onCompleteNextProjectStep(block.id) },
                onConfigure = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.UP_NEXT_TIMELINE -> UpNextTimelineCard(
                block = block,
                todayEvents = upcomingCalendarEvents[LocalDate.now()] ?: calendarEvents,
                hasPermission = hasCalendarPermission,
                modifier = cardFill,
                onRequestPermission = onRequestCalendarPermission,
                onOpenCalendar = { onOpenCalendarApp(block.calendarSource, block.customCalendarPackage) },
                onLongPress = onLongPressEnterEdit
            )
            BlockType.METRIC_COUNTER -> MetricCounterCard(
                block = block,
                modifier = cardFill,
                onAdjust = { delta -> onAdjustMetricValue(block.id, delta) },
                onConfigure = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.MORI_VOICE_CARD -> com.personal.foldbento.voice.MoriVoiceWidgetCard(
                block = block,
                colors = colors,
                editMode = editMode,
                isHomeActive = moriHomeActive,
                globalReducedMotion = globalReducedMotion,
                voiceUi = voiceUi,
                activeMoriTurn = activeMoriTurn,
                isAudioRecordCapturing = isAudioRecordCapturing,
                speaker = moriSpeaker,
                speakerElsewhere = moriSpeakerElsewhere,
                onToggleVoice = onToggleMoriVoice,
                onStopVoice = onStopVoice,
                onMorningBriefing = onMorningBriefing,
                camera = moriCamera,
                onLongPressEdit = onLongPressEnterEdit,
                modifier = cardFill
            )
            BlockType.CLIPBOARD_SNIPPETS -> ClipboardSnippetsCard(
                block = block,
                isHalfWidth = isHalfWidth,
                onToggleCollapsed = onToggleCollapsed,
                modifier = cardFill,
                onCopyFeedback = onCopyFeedback,
                onConfigure = onEditBlock,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.MARKET_TICKER -> MarketTickerCard(
                block = block,
                isHalfWidth = isHalfWidth,
                onToggleCollapsed = onToggleCollapsed,
                snapshot = marketTickerSnapshot,
                modifier = cardFill,
                onRefresh = onRefreshMarketTicker,
                onLongPress = onLongPressEnterEdit
            )
            BlockType.VOICE_MEMO_CARD -> VoiceMemoCard(
                block = block,
                onToggleCollapsed = onToggleCollapsed,
                hasMicPermission = hasMicPermission,
                modifier = cardFill,
                onRequestMicPermission = onRequestMicPermission,
                onAddVoiceMemo = { txt -> onAddVoiceMemo(block.id, txt) },
                onDeleteVoiceMemo = { entryId -> onDeleteVoiceMemo(block.id, entryId) },
                onPromoteToTodo = { txt -> onAddTodo(txt, "default") },
                onCopyFeedback = onCopyFeedback,
                onLongPress = onLongPressEnterEdit
            )
        }

        // Floating Corner Edit Overlay (Zero Layout Jump!)
        if (editMode) {
            val deleteTint = Color(0xFFE03E36)
            val pillSurface = Color(0xEB151820)
            val latestMoveUp by rememberUpdatedState(onMoveUp)
            val latestMoveDown by rememberUpdatedState(onMoveDown)
            val latestSwapColumn by rememberUpdatedState(onSwapColumn)
            val latestEditBlock by rememberUpdatedState(onEditBlock)
            val latestIsHalfWidth by rememberUpdatedState(isHalfWidth)
            val latestFoldMode by rememberUpdatedState(foldMode)

            // Full-card transparent Edit Drag Scrim: intercepts inner widget taps so dragging/editing works smoothly anywhere on the card!
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(outerShape)
                    .background(if (isDraggingBlock) colors.accent.copy(alpha = 0.08f) else Color.Transparent)
                    .clickable { latestEditBlock() }
                    .pointerInput(block.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isDraggingBlock = true
                                dragDeltaX = 0f
                                dragDeltaY = 0f
                            },
                            onDragEnd = {
                                isDraggingBlock = false
                                dragDeltaX = 0f
                                dragDeltaY = 0f
                            },
                            onDragCancel = {
                                isDraggingBlock = false
                                dragDeltaX = 0f
                                dragDeltaY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragDeltaX += dragAmount.x
                                dragDeltaY += dragAmount.y
                                val yThreshold = 115f
                                if (dragDeltaY > yThreshold) {
                                    latestMoveDown()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dragDeltaY -= yThreshold
                                } else if (dragDeltaY < -yThreshold) {
                                    latestMoveUp()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dragDeltaY += yThreshold
                                }
                                val xThreshold = if (latestIsHalfWidth) 95f else 130f
                                if (dragDeltaX > xThreshold) {
                                    if (latestIsHalfWidth) latestMoveDown()
                                    else if (latestFoldMode == FoldMode.MAIN) latestSwapColumn()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dragDeltaX = 0f
                                } else if (dragDeltaX < -xThreshold) {
                                    if (latestIsHalfWidth) latestMoveUp()
                                    else if (latestFoldMode == FoldMode.MAIN) latestSwapColumn()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dragDeltaX = 0f
                                }
                            }
                        )
                    }
            )

            // Top-Left: Isolated Delete Button (far left!)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(34.dp)
                    .shadow(6.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(deleteTint)
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    .clickable { showDeleteConfirm = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.DeleteOutline, "삭제", tint = Color.White, modifier = Modifier.size(18.dp))
            }

            // Top-Center: Subtle drag-grip badge on full-width cards
            if (!isHalfWidth) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                        .clip(CircleShape)
                        .background(pillSurface)
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Rounded.DragIndicator, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(13.dp))
                    Text(
                        text = blockTypeKoreanLabel(block),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            // Top-Right: Width Toggle + Column Swap + Edit Button grouped on far right!
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .shadow(6.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(pillSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onToggleWidthSpan)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = when (block.widthSpan) {
                            0 -> "¼"
                            1 -> "½"
                            else -> "전체"
                        },
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (foldMode == FoldMode.MAIN && !isHalfWidth) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(onClick = onSwapColumn),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, "좌우 열 이동", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (colors.isMatrix) colors.signalRed else colors.accent)
                        .clickable(onClick = onEditBlock),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Edit, "편집", tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }

            // Bottom-Left: Subtle Quick Step Move (↑/↓) pill alongside Drag-and-Drop
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .shadow(4.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(pillSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .padding(horizontal = 3.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onMoveUp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ArrowUpward, "위로", tint = Color.White, modifier = Modifier.size(15.dp))
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onMoveDown),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ArrowDownward, "아래로", tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }

            // Bottom-Right: Direct Drag-to-Resize Handle for Height-Adjustable Blocks!
            if (block.type == BlockType.SYSTEM_WIDGET || block.type == BlockType.PHOTO_GALLERY) {
                val latestHeightDp by rememberUpdatedState(block.heightDp)
                val latestOnSetHeightDp by rememberUpdatedState(onSetHeightDp)
                var liveHeightPx by remember(block.id) {
                    mutableStateOf(with(density) { block.heightDp.dp.toPx() })
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .shadow(5.dp, CircleShape, clip = false)
                        .clip(CircleShape)
                        .background(pillSurface)
                        .border(1.dp, colors.accent, CircleShape)
                        .pointerInput(block.id) {
                            detectDragGestures(
                                onDragStart = {
                                    liveHeightPx = with(density) { latestHeightDp.dp.toPx() }
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    liveHeightPx += dragAmount.y
                                    val targetDp = with(density) { liveHeightPx.toDp().value.toInt() }.coerceIn(110, 520)
                                    if (kotlin.math.abs(targetDp - latestHeightDp) >= 6) {
                                        latestOnSetHeightDp(targetDp)
                                    }
                                }
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "↕ ${block.heightDp}dp",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

private fun aulumuCardShape(isMatrix: Boolean, chamfer: Boolean = false, radiusDp: Dp): Shape {
    if (!isMatrix || !chamfer) return RoundedCornerShape(radiusDp)
    return GenericShape { size, _ ->
        val cut = (size.minDimension * 0.09f).coerceIn(16f, 34f)
        moveTo(0f, 0f)
        lineTo(size.width - cut, 0f)
        lineTo(size.width, cut)
        lineTo(size.width, size.height)
        lineTo(cut, size.height)
        lineTo(0f, size.height - cut)
        close()
    }
}

@Composable
private fun HazardTicksBar(modifier: Modifier = Modifier) {
    val colors = LocalBentoColors.current
    if (!colors.isMatrix) return
    val tickColor = if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.24f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(RoundedCornerShape(999.dp))
    ) {
        val gap = 14f
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(
                color = tickColor,
                start = Offset(x, size.height),
                end = Offset(x + size.height * 0.7f, 0f),
                strokeWidth = 3.5f
            )
            x += gap
        }
    }
}

@Composable
private fun MatrixVentCorner(modifier: Modifier = Modifier) {
    val colors = LocalBentoColors.current
    if (!colors.isMatrix) return
    val dotColor = if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.24f)
    Canvas(modifier = modifier.size(width = 88.dp, height = 42.dp)) {
        val gap = 12f
        var y = 6f
        while (y < size.height) {
            var x = 6f
            while (x < size.width) {
                drawCircle(dotColor, radius = 2.3f, center = Offset(x, y))
                x += gap
            }
            y += gap
        }
    }
}

@Composable
private fun MatrixSignalDot() {
    val colors = LocalBentoColors.current
    Box(
        modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(colors.signalRed)
    )
}

@Composable
private fun SmallControlChip(label: String, onClick: () -> Unit) {
    val colors = LocalBentoColors.current
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(colors.surfaceAlt)
            .border(1.dp, colors.border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = colors.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

private fun blockTypeKoreanLabel(block: DashboardBlock): String = when (block.type) {
    BlockType.CUSTOM_TITLE -> "타이틀"
    BlockType.CLOCK_DATE -> "시계·날짜"
    BlockType.WEATHER_CARD -> "날씨"
    BlockType.MEDIA_PLAYER -> "미디어"
    BlockType.THEME_SWITCH -> "테마 스위치"
    BlockType.PINNED_APPS -> "고정 앱"
    BlockType.APP_FOLDER -> "그룹 폴더"
    BlockType.CALENDAR_CARD -> "달력"
    BlockType.TODO_CARD -> "할 일"
    BlockType.MEMO_CARD -> "빠른 메모"
    BlockType.DDAY_CARD -> "D-DAY"
    BlockType.PHOTO_GALLERY -> "갤러리"
    BlockType.FOCUS_TIMER -> "타이머"
    BlockType.SYSTEM_WIDGET -> "Android 위젯"
    BlockType.QUICK_SEARCH -> "퀵 서치"
    BlockType.HABIT_TRACKER -> "습관 트래커"
    BlockType.DEVICE_STATS -> "기기 상태"
    BlockType.WEB_SHORTCUT -> "바로가기"
    BlockType.PROJECT_TRACKER -> "프로젝트 진행률"
    BlockType.UP_NEXT_TIMELINE -> "다음 일정"
    BlockType.METRIC_COUNTER -> "목표 카운터"
    BlockType.MORI_VOICE_CARD -> "${block.avatarName} · 음성 대화"
    BlockType.CLIPBOARD_SNIPPETS -> "원탭 복사"
    BlockType.MARKET_TICKER -> "환율 · 시세"
    BlockType.VOICE_MEMO_CARD -> "음성 메모"
}

/**
 * Renders an app slot according to AppBoxStyle: SQUARE, CIRCLE, or ICON_ONLY.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StyledAppIconTile(
    app: InstalledApp,
    boxStyle: AppBoxStyle,
    iconSize: Dp,
    showLabel: Boolean,
    tagPrefix: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current

    when (boxStyle) {
        AppBoxStyle.ICON_ONLY -> {
            Column(
                modifier = modifier
                    .clip(RoundedCornerShape(14.dp))
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    )
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppIconImage(drawable = app.icon, label = app.label, size = iconSize + 4.dp)
                if (showLabel) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = app.label,
                        color = colors.ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        AppBoxStyle.CIRCLE -> {
            Column(
                modifier = modifier
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    )
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(iconSize + 20.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceAlt)
                        .border(1.dp, colors.border, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AppIconImage(drawable = app.icon, label = app.label, size = iconSize)
                }
                if (showLabel) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = app.label,
                        color = colors.ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        AppBoxStyle.SQUARE -> {
            val tileShape = RoundedCornerShape(if (colors.isMatrix) 14.dp else 18.dp)
            Column(
                modifier = modifier
                    .clip(tileShape)
                    .background(colors.surfaceAlt)
                    .border(1.dp, colors.border, tileShape)
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    )
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (colors.isMatrix && !tagPrefix.isNullOrBlank()) {
                    Text(
                        text = tagPrefix,
                        color = colors.muted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(4.dp))
                }
                AppIconImage(drawable = app.icon, label = app.label, size = iconSize)
                if (showLabel) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = app.label,
                        color = colors.ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Aulumu Industrial Weather Widget — connects to user-chosen Weather app + displays segmented thermal bar!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WeatherBentoCard(
    block: DashboardBlock,
    snapshot: WeatherSnapshot?,
    hasLocationPermission: Boolean = false,
    isHalfWidth: Boolean,
    editMode: Boolean,
    modifier: Modifier = Modifier,
    onLaunchApp: (String) -> Unit,
    onRequestLocationPermission: () -> Unit = {},
    onRefresh: () -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val useCurrentLoc = block.weatherUseCurrentLocation
    val city = block.weatherCity.ifBlank { "서울" }
    val snap = snapshot ?: WeatherSnapshot(cityName = if (useCurrentLoc) "현재 위치" else city)

    LaunchedEffect(useCurrentLoc, city, hasLocationPermission) {
        if (useCurrentLoc && !hasLocationPermission) return@LaunchedEffect
        if (snapshot == null || !snapshot.loaded) {
            onRefresh()
        }
    }

    if (block.weatherDisplayStyle == WeatherDisplayStyle.SLIM_PILL) {
        WeatherSlimPillCard(
            block = block,
            snap = snap,
            hasLocationPermission = hasLocationPermission,
            modifier = modifier,
            onBodyClick = {
                if (editMode) onConfigure()
                else if (useCurrentLoc && !hasLocationPermission) onRequestLocationPermission()
                else if (block.weatherAppPackage.isNotBlank()) onLaunchApp(block.weatherAppPackage)
                else onConfigure()
            },
            onRefresh = {
                if (useCurrentLoc && !hasLocationPermission) onRequestLocationPermission()
                else onRefresh()
            },
            onLongPress = onLongPress
        )
        return
    }

    val totalBars = 12
    val activeIdx = (((snap.tempC + 10).coerceIn(0, 45) / 45f) * (totalBars - 1)).toInt()
    val thermalColor = when {
        snap.tempC <= 2 -> Color(0xFF3A82F6)
        snap.tempC >= 26 -> colors.signalRed
        else -> Color(0xFFEF7E32)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {
                    if (editMode) {
                        onConfigure()
                    } else if (useCurrentLoc && !hasLocationPermission) {
                        onRequestLocationPermission()
                    } else if (block.weatherAppPackage.isNotBlank()) {
                        onLaunchApp(block.weatherAppPackage)
                    } else {
                        onConfigure()
                    }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        if (useCurrentLoc && !hasLocationPermission) onRequestLocationPermission()
                        else onRefresh()
                    }
            ) {
                if (colors.isMatrix) MatrixSignalDot()
                val locTag = if (useCurrentLoc) "◎ ${snap.cityName}" else snap.cityName
                Text(
                    text = if (colors.isMatrix) "WTH // $locTag" else locTag,
                    color = colors.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (useCurrentLoc && !hasLocationPermission) "권한 필요" else snap.conditionTech,
                color = thermalColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(Modifier.height(8.dp))

        if (useCurrentLoc && !hasLocationPermission) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.accentSoft)
                    .clickable(onClick = onRequestLocationPermission)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "탭해 위치 권한 허용",
                    color = colors.ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedBaumanWeatherIcon(
                        snap = snap,
                        tint = colors.ink,
                        accentColor = thermalColor,
                        modifier = Modifier.size(if (isHalfWidth) 30.dp else 36.dp)
                    )
                    Text(
                        text = "${snap.tempC}°",
                        color = colors.ink,
                        fontSize = if (isHalfWidth) 30.sp else 36.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default,
                        letterSpacing = (-1).sp
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = snap.conditionKr,
                        color = colors.ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "H ${snap.highC}°" + (if (isHalfWidth && LocalDensity.current.fontScale > 1.15f) "\n" else " · ") + "L ${snap.lowC}°",
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        lineHeight = 14.sp,
                        color = colors.muted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until totalBars) {
                val segColor = when {
                    i == activeIdx -> thermalColor
                    i < activeIdx -> colors.ink.copy(alpha = 0.72f)
                    else -> colors.surfaceAlt
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (i == activeIdx) 10.dp else 6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(segColor)
                )
            }
        }
    }
}

/**
 * Live Clock, Date & Aulumu MagSafe Rotary Battery Ring Telemetry Widget.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClockDateWidgetCard(
    block: DashboardBlock,
    isHalfWidth: Boolean,
    pendingTodoCount: Int,
    editMode: Boolean,
    modifier: Modifier = Modifier,
    matchRowHeight: Boolean = false,
    onJumpToDiary: () -> Unit,
    onEdit: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val shape = aulumuCardShape(colors.isMatrix, chamfer = true, radiusDp = colors.cardRadius)

    var nowTime by remember { mutableStateOf(java.time.LocalTime.now()) }
    var nowDate by remember { mutableStateOf(LocalDate.now()) }
    var batteryPct by remember { mutableIntStateOf(100) }

    LaunchedEffect(lifecycleOwner, block.clockDisplayStyle) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val bm = context.getSystemService(android.content.Context.BATTERY_SERVICE) as? android.os.BatteryManager
            val tickMs = if (block.clockDisplayStyle == ClockDisplayStyle.ANALOG_DIAL) 1000L else 5000L
            while (true) {
                nowTime = java.time.LocalTime.now()
                nowDate = LocalDate.now()
                val pct = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
                batteryPct = pct.coerceIn(0, 100)
                delay(tickMs)
            }
        }
    }

    val openClockApp: () -> Unit = {
        if (editMode) {
            onEdit()
        } else {
            runCatching {
                val intent = android.content.Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS).apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    when (block.clockDisplayStyle) {
        ClockDisplayStyle.ANALOG_DIAL -> {
            ClockAnalogDialCard(
                nowTime = nowTime,
                nowDate = nowDate,
                isHalfWidth = isHalfWidth,
                modifier = modifier,
                onClick = openClockApp,
                onLongPress = onLongPress
            )
            return
        }
        ClockDisplayStyle.FLIP_DATE -> {
            ClockFlipDateCard(
                nowTime = nowTime,
                nowDate = nowDate,
                use24Hour = block.use24Hour,
                isHalfWidth = isHalfWidth,
                modifier = modifier,
                onClick = openClockApp,
                onLongPress = onLongPress
            )
            return
        }
        ClockDisplayStyle.DIGITAL_TELEMETRY -> Unit
    }

    val timeStr = remember(nowTime, block.use24Hour) {
        val pattern = if (block.use24Hour) "HH:mm" else "a h:mm"
        nowTime.format(DateTimeFormatter.ofPattern(pattern, Locale.KOREAN))
    }
    val dateTech = remember(nowDate) {
        nowDate.format(DateTimeFormatter.ofPattern("EEE MM.dd", Locale.ENGLISH)).uppercase()
    }
    val dateKr = remember(nowDate) {
        nowDate.format(DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN))
    }
    val taskLabel = "TASK ${pendingTodoCount.toString().padStart(2, '0')}"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {
                    if (editMode) {
                        onEdit()
                    } else {
                        runCatching {
                            val intent = android.content.Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS).apply {
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(if (isHalfWidth) 14.dp else 18.dp)
    ) {
        MatrixVentCorner(modifier = Modifier.align(Alignment.TopEnd))
        Column(
            modifier = Modifier.fillMaxWidth().then(if (matchRowHeight) Modifier.fillMaxHeight() else Modifier),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (isHalfWidth) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (colors.isMatrix) MatrixSignalDot()
                    Text(dateTech, color = colors.muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = timeStr,
                    color = colors.ink,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                )
                Text("$dateKr · PWR $batteryPct%", color = colors.muted, fontSize = 11.sp)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            if (colors.isMatrix) MatrixSignalDot()
                            Text(
                                text = block.title.ifBlank { if (colors.isMatrix) "BAUMAN // BOARD-01" else "TODAY" },
                                color = colors.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default,
                                letterSpacing = 0.6.sp
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = dateTech,
                                color = colors.ink,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.5).sp
                            )
                            Text(
                                text = timeStr,
                                color = if (colors.isMatrix) colors.signalRed else colors.accent,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "$dateKr · ${block.subtitle.ifBlank { "SYS NOMINAL" }}",
                            color = colors.muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.surfaceAlt)
                                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                    .clickable(onClick = onJumpToDiary)
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = taskLabel,
                                    color = colors.ink,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (colors.isMatrix) colors.signalRed else colors.accent)
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "LIVE",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .border(1.dp, colors.border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val trackColor = if (colors.isDark) Color(0xFF2D313A) else Color(0xFFC0C4CC)
                        val arcColor = if (colors.isMatrix) colors.signalRed else colors.accent
                        val wellBg = Color(0xFF15171B)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val ringWidth = 26f
                            val inset = ringWidth / 2f + 2f
                            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                            val topLeft = Offset(inset, inset)
                            val stroke = Stroke(width = ringWidth)
                            drawArc(trackColor, -90f, 360f, false, topLeft, arcSize, style = stroke)
                            drawArc(arcColor, -90f, (360f * (batteryPct / 100f)).coerceIn(36f, 360f), false, topLeft, arcSize, style = stroke)
                            drawCircle(color = wellBg, radius = (size.minDimension / 2f) - ringWidth - 2f)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$batteryPct%",
                                color = Color(0xFFF3F5F7),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "PWR",
                                color = Color(0xFF9198A4),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            if (colors.isMatrix) {
                Spacer(Modifier.height(12.dp))
                HazardTicksBar()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaPlayerWidgetCard(
    block: DashboardBlock,
    isHalfWidth: Boolean,
    appsByPackage: Map<String, InstalledApp>,
    mediaControlHelper: MediaControlHelper,
    modifier: Modifier = Modifier,
    onLaunchPackage: (String) -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val shape = RoundedCornerShape(colors.cardRadius)

    val livePlaying by mediaControlHelper.isPlayingFlow.collectAsState()
    var optimisticPlaying by remember { mutableStateOf<Boolean?>(null) }
    var actionNonce by remember { mutableIntStateOf(0) }
    val isPlaying = optimisticPlaying ?: livePlaying

    // Sync with system audio immediately on start + fast post-action confirmation (180ms & 550ms) + light fallback poll
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                mediaControlHelper.syncPlayingState()
                delay(2500L)
            }
        }
    }

    LaunchedEffect(actionNonce) {
        if (actionNonce > 0) {
            delay(220L)
            mediaControlHelper.syncPlayingState()
            delay(500L)
            mediaControlHelper.syncPlayingState()
            optimisticPlaying = null
        }
    }

    val triggerPlayPause: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        optimisticPlaying = mediaControlHelper.playPause()
        actionNonce++
    }
    val triggerPrev: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        mediaControlHelper.previous()
        actionNonce++
    }
    val triggerNext: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        mediaControlHelper.next()
        actionNonce++
    }

    val targetPkg = block.mediaAppPackage
    val linkedApp = appsByPackage[targetPkg]
    val mediaBodyClick: () -> Unit = { if (targetPkg.isNotBlank()) onLaunchPackage(targetPkg) else onConfigure() }

    when (block.mediaDisplayStyle) {
        MediaDisplayStyle.EQUALIZER_BAR -> {
            MediaEqualizerCard(
                isPlaying = isPlaying,
                appLabel = linkedApp?.label ?: "미디어 플레이어",
                isHalfWidth = isHalfWidth,
                onPlayPause = triggerPlayPause,
                onPrev = triggerPrev,
                onNext = triggerNext,
                modifier = modifier,
                onBodyClick = mediaBodyClick,
                onLongPress = onLongPress
            )
            return
        }
        MediaDisplayStyle.WAVEFORM_SLIM -> {
            MediaWaveformSlimCard(
                isPlaying = isPlaying,
                appLabel = linkedApp?.label ?: "AUDIO",
                onPlayPause = triggerPlayPause,
                modifier = modifier,
                onBodyClick = mediaBodyClick,
                onLongPress = onLongPress
            )
            return
        }
        MediaDisplayStyle.DECK_CARD -> Unit
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = mediaBodyClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (isPlaying || colors.isMatrix) MatrixSignalDot()
                Text(
                    text = if (colors.isMatrix) "MEDIA" else "미디어",
                    color = colors.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                )
            }
            Text(
                text = linkedApp?.label ?: "앱 선택",
                color = colors.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onConfigure)
            )
        }

        Spacer(Modifier.height(10.dp))

        if (isHalfWidth) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceAlt)
                        .clickable(onClick = triggerPrev),
                    contentAlignment = Alignment.Center
                ) { Text("⏮", color = colors.ink, fontSize = 13.sp) }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (colors.isMatrix) colors.signalRed else colors.darkCard)
                        .clickable(onClick = triggerPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "재생/일시정지",
                        tint = if (colors.isMatrix) Color.White else colors.darkCardFg,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceAlt)
                        .clickable(onClick = triggerNext),
                    contentAlignment = Alignment.Center
                ) { Text("⏭", color = colors.ink, fontSize = 13.sp) }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isPlaying) "PLAYING" else "STANDBY",
                color = colors.muted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconImage(drawable = linkedApp?.icon, label = linkedApp?.label ?: "♪", size = 46.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPlaying) "미디어 재생 중" else linkedApp?.label ?: "미디어 대기 중",
                        color = colors.ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isPlaying) "버튼으로 재생 제어 가능" else "탭하여 음악 앱 열기",
                        color = colors.muted,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceAlt)
                            .clickable(onClick = triggerPrev),
                        contentAlignment = Alignment.Center
                    ) { Text("⏮", color = colors.ink, fontSize = 13.sp) }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (colors.isMatrix) colors.signalRed else colors.darkCard)
                            .clickable(onClick = triggerPlayPause),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "재생/일시정지",
                            tint = if (colors.isMatrix) Color.White else colors.darkCardFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceAlt)
                            .clickable(onClick = triggerNext),
                        contentAlignment = Alignment.Center
                    ) { Text("⏭", color = colors.ink, fontSize = 13.sp) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThemeSwitchWidgetCard(
    block: DashboardBlock,
    darkModeOption: DarkModeOption,
    styleMode: StyleMode,
    isHalfWidth: Boolean,
    modifier: Modifier = Modifier,
    onSelectDarkMode: (DarkModeOption) -> Unit,
    onToggleStyleMode: () -> Unit,
    onLongPress: () -> Unit
) {
    if (block.themeSwitchStyle == ThemeSwitchStyle.NIGHT_PILL) {
        ThemeNightPillCard(
            darkModeOption = darkModeOption,
            modifier = modifier,
            onSelectDarkMode = onSelectDarkMode,
            onLongPress = onLongPress
        )
        return
    }
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)

    val switchTrack: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(colors.surfaceAlt)
                .border(1.dp, colors.border, RoundedCornerShape(999.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                Triple(DarkModeOption.LIGHT, "밝음", Icons.Rounded.LightMode),
                Triple(DarkModeOption.SYSTEM, "A", null),
                Triple(DarkModeOption.DARK, "어두움", Icons.Rounded.DarkMode)
            ).forEach { (opt, label, icon) ->
                val active = darkModeOption == opt
                val pillBg by animateColorAsState(if (active) colors.darkCard else Color.Transparent, label = "sw-bg")
                val pillFg by animateColorAsState(if (active) colors.darkCardFg else colors.muted, label = "sw-fg")
                Box(
                    modifier = Modifier
                        .size(width = if (isHalfWidth) 38.dp else 44.dp, height = 34.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .clickable { onSelectDarkMode(opt) },
                    contentAlignment = Alignment.Center
                ) {
                    if (icon != null) {
                        Icon(icon, contentDescription = label, tint = pillFg, modifier = Modifier.size(17.dp))
                    } else {
                        Text("A", color = pillFg, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }

    val modeChip: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceAlt)
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleStyleMode)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (colors.isMatrix) MatrixSignalDot()
            Text(
                text = if (styleMode == StyleMode.MATRIX) "MATRIX" else "COLOR",
                color = colors.ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
            )
        }
    }

    if (isHalfWidth) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .border(1.dp, colors.border, shape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (colors.isMatrix) "MODE" else "테마",
                    color = colors.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                )
                modeChip()
            }
            Spacer(Modifier.height(10.dp))
            switchTrack()
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .border(1.dp, colors.border, shape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            switchTrack()
            Spacer(Modifier.width(10.dp))
            modeChip()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CustomTitleCard(
    block: DashboardBlock,
    isHalfWidth: Boolean,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)

    val bgColor = when (block.cardStyle) {
        CardStyle.DARK -> colors.darkCard
        CardStyle.ACCENT -> colors.accent
        CardStyle.LIGHT -> colors.surface
    }
    val fgColor = when (block.cardStyle) {
        CardStyle.DARK -> colors.darkCardFg
        CardStyle.ACCENT -> colors.accentFg
        CardStyle.LIGHT -> colors.ink
    }
    val today = LocalDate.now()
    val todayLabel = remember(today) {
        today.format(DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgColor)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onEdit,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(if (isHalfWidth) 14.dp else 20.dp)
    ) {
        MatrixVentCorner(modifier = Modifier.align(Alignment.TopEnd))
        if (block.titleLayout == TitleLayoutStyle.POSTER) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (colors.isMatrix) MatrixSignalDot()
                    Text(
                        text = todayLabel,
                        color = fgColor.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = block.title.ifBlank { "BAUMAN" },
                    color = fgColor,
                    fontSize = if (isHalfWidth) 24.sp else 32.sp,
                    lineHeight = if (isHalfWidth) 28.sp else 36.sp,
                    letterSpacing = (-0.8).sp,
                    fontWeight = FontWeight.Black
                )
                if (block.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = block.subtitle,
                        color = fgColor.copy(alpha = 0.68f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 17.sp
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (colors.isMatrix) MatrixSignalDot()
                    Text(
                        text = block.subtitle.ifBlank { todayLabel },
                        color = fgColor.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = block.title.ifBlank { "Good morning" },
                    color = fgColor,
                    fontSize = if (isHalfWidth) 19.sp else 24.sp,
                    lineHeight = if (isHalfWidth) 24.sp else 30.sp,
                    fontFamily = if (colors.isMatrix) FontFamily.SansSerif else FontFamily.Serif,
                    fontWeight = if (colors.isMatrix) FontWeight.Bold else FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedAppsCard(
    block: DashboardBlock,
    isHalfWidth: Boolean,
    appsByPackage: Map<String, InstalledApp>,
    editMode: Boolean,
    modifier: Modifier = Modifier,
    matchRowHeight: Boolean = false,
    onLaunch: (String) -> Unit,
    onEditApps: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val resolvedApps = block.appPackages.mapNotNull { appsByPackage[it] }
    // Horizontal max 5 per row: 1..4 apps stay 4-col as before; 5+ apps use 5-col so 5 apps sit cleanly in 1 row!
    val cols = when {
        isHalfWidth -> 2
        resolvedApps.size <= 4 -> 4
        else -> 5
    }
    val tileIconSize = if (cols == 5) 30.dp else 36.dp
    val colGap = if (cols == 5) 6.dp else 8.dp

    val pages = remember(resolvedApps, cols) {
        if (resolvedApps.isEmpty()) emptyList() else resolvedApps.chunked(cols)
    }
    val hasMultiplePages = pages.size > 1
    val quickPagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = 0,
        pageCount = { pages.size.coerceAtLeast(1) }
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(if (cols == 5) 12.dp else 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (colors.isMatrix) "01 // ${block.title.ifBlank { "QUICK LAUNCH" }}" else block.title.ifBlank { "자주 쓰는 앱" },
                color = colors.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default,
                letterSpacing = 0.5.sp,
                maxLines = 1
            )
            if (editMode || resolvedApps.isEmpty()) {
                Text(
                    text = "편집",
                    color = colors.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onEditApps)
                )
            } else if (hasMultiplePages) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "${(quickPagerState.currentPage + 1).toString().padStart(2, '0')}/${pages.size.toString().padStart(2, '0')}",
                        color = colors.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(pages.size) { pIdx ->
                            val isCur = pIdx == quickPagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .size(width = if (isCur) 12.dp else 4.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(if (isCur) colors.accent else colors.muted.copy(alpha = 0.35f))
                            )
                        }
                    }
                }
            } else if (colors.isMatrix) {
                Text(
                    text = "${resolvedApps.size}-CH",
                    color = colors.muted.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (resolvedApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceAlt)
                    .clickable(onClick = onEditApps)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("탭해서 원하는 앱을 선택하세요", color = colors.muted, fontSize = 12.sp)
            }
        } else if (!hasMultiplePages) {
            val rowApps = pages.first()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(colGap)
            ) {
                rowApps.forEachIndexed { colIdx, app ->
                    StyledAppIconTile(
                        app = app,
                        boxStyle = block.appBoxStyle,
                        iconSize = tileIconSize,
                        showLabel = block.showAppLabels,
                        tagPrefix = "A${colIdx + 1}",
                        modifier = Modifier.weight(1f),
                        onClick = { if (editMode) onEditApps() else onLaunch(app.packageName) },
                        onLongPress = onLongPress
                    )
                }
                repeat(cols - rowApps.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        } else {
            @Composable
            fun AppsPage(pageIdx: Int, modifier: Modifier = Modifier) {
                val pageApps = pages[pageIdx]
                Row(
                    modifier = modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(colGap)
                ) {
                    pageApps.forEachIndexed { colIdx, app ->
                        StyledAppIconTile(
                            app = app,
                            boxStyle = block.appBoxStyle,
                            iconSize = tileIconSize,
                            showLabel = block.showAppLabels,
                            tagPrefix = "A${pageIdx * cols + colIdx + 1}",
                            modifier = Modifier.weight(1f),
                            onClick = { if (editMode) onEditApps() else onLaunch(app.packageName) },
                            onLongPress = onLongPress
                        )
                    }
                    repeat(cols - pageApps.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            SizedPager(
                modifier = if (matchRowHeight) Modifier.weight(1f) else Modifier,
                pages = { AppsPage(0) }
            ) {
                androidx.compose.foundation.pager.HorizontalPager(
                    state = quickPagerState,
                    modifier = Modifier.fillMaxWidth(),
                    pageSpacing = 10.dp
                ) { pageIdx ->
                    val pageOffset = kotlin.math.abs(
                        (quickPagerState.currentPage - pageIdx) + quickPagerState.currentPageOffsetFraction
                    ).coerceIn(0f, 1f)
                    val depthScale = 0.90f + (1f - pageOffset) * 0.10f
                    AppsPage(
                        pageIdx,
                        Modifier.graphicsLayer {
                            scaleX = depthScale
                            scaleY = depthScale
                            alpha = 0.42f + (1f - pageOffset) * 0.58f
                            translationY = pageOffset * 8f
                        }
                    )
                }
            }
        }
    }
}

/**
 * Unified versatile App Folder Card supporting 2x large icons, Box Style (Square/Circle/IconOnly),
 * and Layout Styles (COMPACT_2X2 / GRID_LARGE / HORIZONTAL_ROW) in either Half-Width or Full-Width!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppFolderCard(
    block: DashboardBlock,
    appsByPackage: Map<String, InstalledApp>,
    isHalfWidth: Boolean,
    moduleIndex: Int = 2,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val previewApps = block.appPackages.mapNotNull { appsByPackage[it] }
    // 2x larger icons when largeFolderIcons = true (42dp vs 28dp)
    val iconDp = if (block.largeFolderIcons) 42.dp else 28.dp
    val slotHeight = if (block.largeFolderIcons) 58.dp else 40.dp

    @Composable
    fun FolderMiniSlot(app: InstalledApp?, slotModifier: Modifier) {
        val boxShape = when (block.appBoxStyle) {
            AppBoxStyle.CIRCLE -> CircleShape
            AppBoxStyle.SQUARE -> RoundedCornerShape(if (colors.isMatrix) 12.dp else 14.dp)
            AppBoxStyle.ICON_ONLY -> RoundedCornerShape(10.dp)
        }
        Box(
            modifier = slotModifier.height(slotHeight),
            contentAlignment = Alignment.Center
        ) {
            val innerModifier = when (block.appBoxStyle) {
                AppBoxStyle.ICON_ONLY -> Modifier
                AppBoxStyle.CIRCLE -> Modifier
                    .size(slotHeight)
                    .clip(CircleShape)
                    .background(colors.surfaceAlt)
                    .border(1.dp, colors.border, CircleShape)
                AppBoxStyle.SQUARE -> Modifier
                    .fillMaxSize()
                    .clip(boxShape)
                    .background(colors.surfaceAlt)
                    .border(1.dp, colors.border, boxShape)
            }
            Box(
                modifier = innerModifier,
                contentAlignment = Alignment.Center
            ) {
                if (app != null) {
                    AppIconImage(drawable = app.icon, label = app.label, size = iconDp)
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (colors.isMatrix) "MOD-${moduleIndex.toString().padStart(2, '0')}" else "FOLDER",
                color = colors.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default,
                letterSpacing = 0.5.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${previewApps.size}", color = colors.muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                if (colors.isMatrix) MatrixSignalDot()
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            block.folderLayoutStyle == FolderLayoutStyle.HORIZONTAL_ROW && !isHalfWidth -> {
                val shown = previewApps.take(5)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (i in 0 until 5) {
                        FolderMiniSlot(shown.getOrNull(i), Modifier.weight(1f))
                    }
                }
            }
            block.folderLayoutStyle == FolderLayoutStyle.GRID_LARGE && !isHalfWidth -> {
                val cols = 4
                val shown = previewApps.take(8).chunked(cols)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    shown.forEach { rowApps ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (i in 0 until cols) {
                                FolderMiniSlot(rowApps.getOrNull(i), Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            else -> {
                // COMPACT_2X2 (with big crisp 2x icons!)
                val top = previewApps.take(2)
                val bottom = previewApps.drop(2).take(2)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FolderMiniSlot(top.getOrNull(0), Modifier.weight(1f))
                        FolderMiniSlot(top.getOrNull(1), Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FolderMiniSlot(bottom.getOrNull(0), Modifier.weight(1f))
                        FolderMiniSlot(bottom.getOrNull(1), Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = block.title.ifBlank { "앱 그룹" },
            color = colors.ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MemoBentoCard(
    block: DashboardBlock,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    onCollapse: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onEdit,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (colors.isMatrix) MatrixSignalDot()
                Text(
                    text = widgetTitle(block),
                    color = colors.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CollapseButton(onCollapse, tint = colors.muted)
        }
        Text(
            text = block.memoText.ifBlank { "탭해서 빠른 메모를 입력하세요..." },
            color = if (block.memoText.isBlank()) colors.muted else colors.ink,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DdayBentoCard(
    block: DashboardBlock,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)

    val targetDate = remember(block.ddayTargetIso) {
        runCatching { LocalDate.parse(block.ddayTargetIso) }.getOrElse { LocalDate.now().plusDays(14) }
    }
    val diff = remember(targetDate) { ChronoUnit.DAYS.between(LocalDate.now(), targetDate) }
    val ddayText = when {
        diff > 0L -> "D-$diff"
        diff == 0L -> "D-DAY"
        else -> "D+${-diff}"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.darkCard)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onEdit,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "남은 날",
                color = colors.darkCardFg.copy(alpha = 0.72f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
            MatrixSignalDot()
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = ddayText,
                color = if (colors.isMatrix) colors.signalRed else colors.accent,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = block.title.ifBlank { "목표 D-DAY" },
                color = colors.darkCardFg,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = targetDate.format(DateTimeFormatter.ofPattern("yyyy.MM.dd")),
            color = colors.darkCardFg.copy(alpha = 0.6f),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalendarBentoCard(
    block: DashboardBlock,
    appsByPackage: Map<String, InstalledApp> = emptyMap(),
    selectedDate: LocalDate,
    events: List<CalendarEventItem>,
    upcomingEvents: Map<LocalDate, List<CalendarEventItem>> = emptyMap(),
    hasPermission: Boolean,
    matchRowHeight: Boolean = false,
    modifier: Modifier = Modifier,
    onSelectDate: (LocalDate) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenCalendar: () -> Unit,
    onInsertEvent: () -> Unit = onOpenCalendar,
    onConfigure: () -> Unit,
    onAddWidgetShortcut: () -> Unit,
    onLongPress: () -> Unit
) {
    if (block.calendarDisplayStyle == CalendarDisplayStyle.MONTH_GRID) {
        MatrixMonthCalendarCard(
            block = block,
            appsByPackage = appsByPackage,
            selectedDate = selectedDate,
            upcomingEvents = upcomingEvents,
            hasPermission = hasPermission,
            modifier = modifier,
            onSelectDate = onSelectDate,
            onRequestPermission = onRequestPermission,
            onOpenCalendar = onOpenCalendar,
            onInsertEvent = onInsertEvent,
            onConfigure = onConfigure,
            onLongPress = onLongPress
        )
        return
    }

    if (block.calendarDisplayStyle == CalendarDisplayStyle.LARGE_SCHEDULE) {
        LargeScheduleCalendarCard(
            block = block,
            selectedDate = selectedDate,
            events = events,
            upcomingEvents = upcomingEvents,
            hasPermission = hasPermission,
            matchRowHeight = matchRowHeight,
            modifier = modifier,
            onSelectDate = onSelectDate,
            onRequestPermission = onRequestPermission,
            onOpenCalendar = onOpenCalendar,
            onInsertEvent = onInsertEvent,
            onConfigure = onConfigure,
            onAddWidgetShortcut = onAddWidgetShortcut,
            onLongPress = onLongPress
        )
        return
    }

    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val isNaver = block.calendarSource == CalendarSource.NAVER
    val startOfWeek = remember(selectedDate) {
        selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val weekDates = remember(startOfWeek) { (0L..6L).map { startOfWeek.plusDays(it) } }
    val dayNames = listOf("월", "화", "수", "목", "금", "토", "일")
    val timeFmt = remember { DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN) }
    val customTitle = block.title.trim().takeIf { it.isNotBlank() && it != "달력" && it != "내 캘린더" }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (customTitle != null) "$customTitle · ${selectedDate.format(DateTimeFormatter.ofPattern("MM", Locale.KOREAN))}월" else selectedDate.format(DateTimeFormatter.ofPattern("yyyy.MM", Locale.KOREAN)),
                    color = colors.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isNaver) colors.naverGreen else colors.accent)
                        .clickable(onClick = onConfigure)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (isNaver) "네이버 캘린더" else "기본 캘린더",
                        color = if (isNaver) Color.White else colors.accentFg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            IconButton(onClick = onOpenCalendar, modifier = Modifier.size(30.dp)) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, "캘린더 앱 열기", tint = colors.muted, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            weekDates.forEachIndexed { idx, d ->
                val isSelected = d == selectedDate
                val isToday = d == LocalDate.now()
                val dayShape = RoundedCornerShape(if (colors.isMatrix) 12.dp else 16.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(dayShape)
                        .background(
                            when {
                                isSelected && colors.isMatrix -> colors.signalRed
                                isSelected -> colors.darkCard
                                isToday -> colors.accentSoft
                                else -> colors.surfaceAlt
                            }
                        )
                        .clickable { onSelectDate(d) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(dayNames[idx], color = if (isSelected) Color.White.copy(alpha = 0.8f) else colors.muted, fontSize = 11.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${d.dayOfMonth}",
                        color = if (isSelected) Color.White else colors.ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                    )
                }
            }
        }

        if (colors.isMatrix) {
            Spacer(Modifier.height(10.dp))
            val daysInMonth = selectedDate.lengthOfMonth()
            val activeDay = selectedDate.dayOfMonth
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (d in 1..daysInMonth.coerceAtMost(28)) {
                    val dotColor = when {
                        d == activeDay -> colors.signalRed
                        d < activeDay -> colors.ink.copy(alpha = 0.72f)
                        else -> colors.muted.copy(alpha = 0.25f)
                    }
                    Box(Modifier.size(5.dp).clip(CircleShape).background(dotColor))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!hasPermission) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceAlt)
                    .clickable(onClick = onRequestPermission)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("달력 권한을 허용하면 일정을 바로 표시합니다", color = colors.ink, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text("허용", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        } else if (events.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceAlt)
                    .clickable(onClick = onOpenCalendar)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNaver) "동기화된 일정 없음 · 탭해 네이버 캘린더 열기" else "등록된 일정이 없습니다",
                    color = colors.muted,
                    fontSize = 12.sp
                )
                if (isNaver) {
                    Text(
                        text = "+위젯",
                        color = colors.naverGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onAddWidgetShortcut)
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                events.take(4).forEach { ev ->
                    val timeText = if (ev.allDay) {
                        "종일"
                    } else {
                        Instant.ofEpochMilli(ev.startMillis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalTime()
                            .format(timeFmt)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceAlt)
                            .clickable(onClick = onOpenCalendar)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ev.title, color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (ev.location.isNotBlank()) Text(ev.location, color = colors.muted, fontSize = 11.sp, maxLines = 1)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(timeText, color = colors.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/**
 * Bauman / Aulumu Matrix Monthly Calendar Grid Widget:
 * - Industrial monospace header (CAL // YYYY.MM) with month switcher (< / 오늘 / >) & linked app launcher pill.
 * - Crisp 7-column Sunday–Saturday monthly grid with today accent fill, selected date frame, and live event dots.
 * - Bottom telemetry strip showing selected date's schedule; tapping strip or linked app chip opens the linked calendar app.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MatrixMonthCalendarCard(
    block: DashboardBlock,
    appsByPackage: Map<String, InstalledApp>,
    selectedDate: LocalDate,
    upcomingEvents: Map<LocalDate, List<CalendarEventItem>>,
    hasPermission: Boolean,
    modifier: Modifier = Modifier,
    onSelectDate: (LocalDate) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenCalendar: () -> Unit,
    onInsertEvent: () -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val shape = RoundedCornerShape(colors.cardRadius)

    val useDark = when (block.calendarThemeMode) {
        CalendarThemeMode.AUTO -> colors.isDark
        CalendarThemeMode.LIGHT -> false
        CalendarThemeMode.DARK -> true
    }
    val cardBg = if (useDark) Color(0xFF131518) else Color(0xFFFAFAFC)
    val cardInk = if (useDark) Color(0xFFF3F4F6) else Color(0xFF131518)
    val cardMuted = if (useDark) Color(0xFF8C929B) else Color(0xFF6B7280)
    val cellBg = if (useDark) Color(0xFF1B1E23) else Color(0xFFF1F2F6)
    val cardBorder = if (useDark) Color(0xFF2B2F36) else Color(0xFFE2E5EB)
    val accentColor = if (colors.isMatrix) colors.signalRed else colors.accent
    val accentFg = if (colors.isMatrix) Color.White else colors.accentFg
    val satColor = if (useDark) Color(0xFF6CA2FF) else Color(0xFF2F6FE4)
    val sunColor = colors.signalRed

    val today = LocalDate.now()
    var displayedMonth by remember { mutableStateOf(YearMonth.from(selectedDate)) }
    var monthEvents by remember { mutableStateOf<Map<LocalDate, List<CalendarEventItem>>>(emptyMap()) }
    val reader = remember(context) { CalendarReader(context) }

    LaunchedEffect(displayedMonth, hasPermission, upcomingEvents) {
        monthEvents = if (hasPermission) {
            reader.loadEventsForMonth(displayedMonth)
        } else {
            emptyMap()
        }
    }

    val mergedEvents = remember(upcomingEvents, monthEvents) {
        if (monthEvents.isEmpty()) upcomingEvents else upcomingEvents + monthEvents
    }
    val cells = remember(displayedMonth) { buildMonthCalendarCells(displayedMonth) }
    val weeks = remember(cells) { cells.chunked(7) }
    val dayHeaders = listOf("일", "월", "화", "수", "목", "금", "토")
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.KOREAN) }
    val selectedDayFmt = remember { DateTimeFormatter.ofPattern("MM.dd (E)", Locale.KOREAN) }

    val linkedAppLabel = remember(block.customCalendarPackage, block.calendarSource, appsByPackage) {
        val custom = block.customCalendarPackage.takeIf { it.isNotBlank() }
            ?.let { appsByPackage[it]?.label }
        when {
            !custom.isNullOrBlank() -> custom
            block.calendarSource == CalendarSource.NAVER -> "네이버 캘린더"
            else -> "기본 캘린더"
        }
    }
    val headerTag = block.title.trim()
        .takeIf { it.isNotBlank() && it != "달력" && it != "내 캘린더" && it != "월간 달력" }
        ?: "CAL"
    val selectedDayEvents = mergedEvents[selectedDate].orEmpty()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(1.dp, cardBorder, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp)
    ) {
        MatrixVentCorner(modifier = Modifier.align(Alignment.TopEnd))
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Telemetry Header: CAL // YYYY.MM  +  month controls  +  linked app launch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenCalendar)
                ) {
                    MatrixSignalDot()
                    Text(
                        text = "$headerTag // ${displayedMonth.year}.${"%02d".format(displayedMonth.monthValue)}",
                        color = cardInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cellBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(8.dp))
                            .clickable { displayedMonth = displayedMonth.minusMonths(1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "이전 달",
                            tint = cardInk,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (displayedMonth == YearMonth.from(today)) cellBg else accentColor.copy(alpha = 0.16f)
                            )
                            .border(
                                1.dp,
                                if (displayedMonth == YearMonth.from(today)) cardBorder else accentColor.copy(alpha = 0.6f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                displayedMonth = YearMonth.from(today)
                                onSelectDate(today)
                            }
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "오늘",
                            color = if (displayedMonth == YearMonth.from(today)) cardMuted else accentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cellBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(8.dp))
                            .clickable { displayedMonth = displayedMonth.plusMonths(1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "다음 달",
                            tint = cardInk,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Linked App Status Bar: tap pill to launch linked calendar app, tap + to add event
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(cellBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenCalendar)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val isNaver = block.customCalendarPackage.isBlank() && block.calendarSource == CalendarSource.NAVER
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isNaver) colors.naverGreen else accentColor)
                    )
                    Text(
                        text = linkedAppLabel,
                        color = cardInk,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "연결된 캘린더 앱 열기",
                        tint = cardMuted,
                        modifier = Modifier.size(11.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(cellBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(8.dp))
                            .clickable(onClick = onConfigure)
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "앱 연결",
                            color = cardMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor)
                            .clickable(onClick = onInsertEvent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "일정 추가",
                            tint = accentFg,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Weekday Header Row (일 ~ 토)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                dayHeaders.forEachIndexed { idx, label ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = when (idx) {
                                0 -> sunColor
                                6 -> satColor
                                else -> cardMuted
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Spacer(Modifier.height(5.dp))

            // Matrix Monthly Grid (5 or 6 rows x 7 columns)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                weeks.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        week.forEachIndexed { colIdx, date ->
                            if (date == null) {
                                Spacer(modifier = Modifier.weight(1f).height(34.dp))
                            } else {
                                val isToday = date == today
                                val isSelected = date == selectedDate
                                val dayEvents = mergedEvents[date].orEmpty()
                                val cellShape = RoundedCornerShape(8.dp)
                                val bg = when {
                                    isToday -> accentColor
                                    isSelected -> accentColor.copy(alpha = if (useDark) 0.22f else 0.14f)
                                    else -> cellBg.copy(alpha = if (useDark) 0.65f else 0.72f)
                                }
                                val borderColor = when {
                                    isToday -> accentColor
                                    isSelected -> accentColor
                                    else -> cardBorder.copy(alpha = 0.55f)
                                }
                                val textColor = when {
                                    isToday -> accentFg
                                    colIdx == 0 -> sunColor
                                    colIdx == 6 -> satColor
                                    else -> cardInk
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(cellShape)
                                        .background(bg)
                                        .border(if (isSelected || isToday) 1.3.dp else 0.6.dp, borderColor, cellShape)
                                        .clickable {
                                            if (isSelected) {
                                                onOpenCalendar()
                                            } else {
                                                onSelectDate(date)
                                            }
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "${date.dayOfMonth}",
                                        color = textColor,
                                        fontSize = 11.sp,
                                        fontWeight = if (isToday || isSelected) FontWeight.Black else FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    if (dayEvents.isNotEmpty()) {
                                        Spacer(Modifier.height(2.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            dayEvents.take(3).forEach { ev ->
                                                val dotColor = when {
                                                    isToday -> accentFg.copy(alpha = 0.92f)
                                                    ev.displayColor != 0 -> Color(ev.displayColor)
                                                    else -> accentColor
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(3.5.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bottom Selected-Day Telemetry Strip — tap to open linked calendar app directly!
            if (!hasPermission) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(cellBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                        .clickable(onClick = onRequestPermission)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "달력 권한 허용 시 월간 일정 점 표시",
                        color = cardMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "권한 허용",
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(cellBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenCalendar)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedDate.format(selectedDayFmt)} · ${selectedDayEvents.size}건",
                            color = cardInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "$linkedAppLabel 열기 ↗",
                            color = accentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (selectedDayEvents.isEmpty()) {
                        Text(
                            text = "일정 없음 · 날짜를 한 번 더 탭하거나 여기를 눌러 앱 실행",
                            color = cardMuted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        selectedDayEvents.take(2).forEach { ev ->
                            val timeLabel = if (ev.allDay) {
                                "ALL DAY"
                            } else {
                                Instant.ofEpochMilli(ev.startMillis)
                                    .atZone(ZoneId.systemDefault())
                                    .toLocalTime()
                                    .format(timeFmt)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (ev.displayColor != 0) Color(ev.displayColor) else accentColor)
                                    )
                                    Text(
                                        text = ev.title,
                                        color = cardInk,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = timeLabel,
                                    color = cardMuted,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Large Schedule Calendar Card inspired by modern executive schedule dashboards:
 * - "일정(Calendar)" view: Deep architectural dark container, left vertical date rail with active pill + red dot,
 *   right rich elevated event cards with color dot, location, and time.
 * - "오늘(Today)" view: Clean light/surface container with stacked stepped-color schedule band cards + arrow buttons.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LargeScheduleCalendarCard(
    block: DashboardBlock,
    selectedDate: LocalDate,
    events: List<CalendarEventItem>,
    upcomingEvents: Map<LocalDate, List<CalendarEventItem>>,
    hasPermission: Boolean,
    matchRowHeight: Boolean = false,
    modifier: Modifier = Modifier,
    onSelectDate: (LocalDate) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenCalendar: () -> Unit,
    onInsertEvent: () -> Unit,
    onConfigure: () -> Unit,
    onAddWidgetShortcut: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape((colors.cardRadius + 4.dp).coerceAtMost(28.dp))
    val isNaver = block.calendarSource == CalendarSource.NAVER
    val timeFmt = remember { DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN) }
    val monthFmt = remember { DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH) }
    val krMonthFmt = remember { DateTimeFormatter.ofPattern("M월", Locale.KOREAN) }
    val today = LocalDate.now()

    // 0 = 오늘 (Stacked Color Bands), 1 = 일정 (Vertical Date Rail + Rich Cards)
    var subTab by remember(block.id) { mutableIntStateOf(1) }
    val isLightCard = when (block.calendarThemeMode) {
        CalendarThemeMode.AUTO -> !colors.isDark
        CalendarThemeMode.LIGHT -> true
        CalendarThemeMode.DARK -> false
    }

    val coralAccent = if (colors.isMatrix) colors.signalRed else Color(0xFFF27D42)
    val deepNavyBg = if (colors.isMatrix) {
        if (colors.isDark) colors.surface else Color(0xFF1A1E26)
    } else {
        Color(0xFF1F2B46)
    }
    val lightCardBg = if (colors.isMatrix) Color(0xFFF3F5F9) else Color(0xFFF7F8FC)
    val darkSurfaceMode = !isLightCard
    val containerBg = when {
        subTab == 1 && isLightCard -> lightCardBg
        subTab == 1 -> deepNavyBg
        isLightCard -> Color(0xFFF8F9FC)
        else -> if (colors.isMatrix) Color(0xFF161920) else Color(0xFF1C2438)
    }
    val cardBorderColor = if (isLightCard) Color(0xFFD9DFEC) else colors.border
    val headlineColor = if (darkSurfaceMode) Color(0xFFF7F9FC) else Color(0xFF141824)
    val subTextColor = if (darkSurfaceMode) Color(0xFFF7F9FC).copy(alpha = 0.64f) else Color(0xFF647084)

    // Build 5 smart upcoming dates for the vertical rail (selected + dates with events + consecutive fill)
    val railDates = remember(selectedDate, today, upcomingEvents) {
        val picked = linkedSetOf<LocalDate>()
        picked.add(selectedDate)
        picked.add(today)
        upcomingEvents.keys.sorted().forEach { d ->
            if (picked.size < 5) picked.add(d)
        }
        var offset = 1L
        while (picked.size < 5 && offset <= 14L) {
            picked.add(today.plusDays(offset))
            offset++
        }
        picked.toList().sorted()
    }

    val heroHeadline = block.title.trim().takeIf {
        it.isNotBlank() && it != "달력" && it != "내 캘린더"
    } ?: "오늘의 일정을\n확인하세요"

    val defaultDotColors = listOf(
        Color(0xFF34C759),
        Color(0xFFF5A623),
        Color(0xFF8B5CF6),
        Color(0xFFF27D42),
        Color(0xFF38BDF8)
    )

    val stackedBandColors = if (colors.isMatrix) {
        listOf(
            Color(0xFF1E222B),
            Color(0xFF323846),
            colors.signalRed,
            Color(0xFF4B5263),
            Color(0xFF282D37)
        )
    } else {
        listOf(
            Color(0xFF263554),
            Color(0xFF9C5B60),
            Color(0xFFF37D47),
            Color(0xFFFA9D5B),
            Color(0xFF435B82)
        )
    }

    fun formatEventTime(ev: CalendarEventItem): String {
        return if (ev.allDay) {
            "종일"
        } else {
            Instant.ofEpochMilli(ev.startMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .format(timeFmt)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerBg)
            .border(1.dp, cardBorderColor, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Capsule Switcher: [ 오늘 ] [ 일정 ]  (+)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val todayActive = subTab == 0
            val calActive = subTab == 1
            val inactiveBg = when {
                darkSurfaceMode -> Color.White
                isLightCard -> Color(0xFFE6EAF2)
                else -> colors.surfaceAlt
            }
            val inactiveFg = if (darkSurfaceMode || isLightCard) Color(0xFF1E2534) else colors.ink

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (todayActive) coralAccent else inactiveBg)
                    .clickable {
                        subTab = 0
                        if (selectedDate != today) onSelectDate(today)
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "오늘",
                    color = if (todayActive) Color.White else inactiveFg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (calActive) coralAccent else inactiveBg)
                    .clickable { subTab = 1 }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "일정",
                    color = if (calActive) Color.White else inactiveFg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(coralAccent)
                    .clickable(onClick = onInsertEvent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, "일정 추가", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        // Bold Hero Title + Source Chip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = heroHeadline,
                    color = headlineColor,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    modifier = Modifier.clickable(onClick = onConfigure)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = selectedDate.format(DateTimeFormatter.ofPattern("yyyy년 M월 d일 EEEE", Locale.KOREAN)),
                    color = subTextColor,
                    fontSize = 11.sp,
                    fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        when {
                            isNaver -> colors.naverGreen
                            darkSurfaceMode -> Color.White.copy(alpha = 0.14f)
                            isLightCard -> Color(0xFFE6EAF2)
                            else -> Color.Transparent
                        }
                    )
                    .border(
                        width = if (isNaver) 0.dp else 1.dp,
                        color = when {
                            darkSurfaceMode -> Color.White.copy(alpha = 0.22f)
                            isLightCard -> Color(0xFFD2D8E5)
                            else -> colors.border
                        },
                        shape = RoundedCornerShape(999.dp)
                    )
                    .clickable(onClick = onConfigure)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isNaver) "네이버" else "캘린더",
                    color = when {
                        isNaver || darkSurfaceMode -> Color.White
                        isLightCard -> Color(0xFF1E2534)
                        else -> colors.ink
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Main Content Body (scrolls smoothly inside card when auto-sized to match adjacent column!)
        val bodyScroll = rememberScrollState()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (matchRowHeight) Modifier.weight(1f) else Modifier)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (matchRowHeight) Modifier.fillMaxHeight().verticalScroll(bodyScroll) else Modifier)
            ) {
                if (!hasPermission) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (darkSurfaceMode || isLightCard) Color.White else colors.surfaceAlt)
                            .border(if (isLightCard) 1.dp else 0.dp, if (isLightCard) Color(0xFFE2E6F0) else Color.Transparent, RoundedCornerShape(18.dp))
                            .clickable(onClick = onRequestPermission)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "달력 권한을 허용하면 일정을 크게 표시합니다",
                            color = if (darkSurfaceMode || isLightCard) Color(0xFF1A1F2C) else colors.ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(coralAccent)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("허용", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (subTab == 1) {
                    // CENTER SCREEN STYLE: Left Vertical Date Rail + Right Rich Event Cards
                    val selectedRailBg = if (isLightCard) {
                        if (colors.isMatrix) Color(0xFF181C24) else Color(0xFF1F2B46)
                    } else {
                        Color.White
                    }
                    val selectedRailNumColor = if (isLightCard) Color.White else Color(0xFF151923)
                    val selectedRailMonthColor = if (isLightCard) Color.White.copy(alpha = 0.72f) else Color(0xFF6B7280)
                    val eventCardBorder = if (isLightCard) Color(0xFFE2E6F0) else Color.Transparent

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Left Vertical Date Rail
                        Column(
                            modifier = Modifier.width(54.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            railDates.forEach { d ->
                                val isSelected = d == selectedDate
                                val hasEv = upcomingEvents[d]?.isNotEmpty() == true
                                val monthLabel = if (colors.isMatrix) d.format(monthFmt).uppercase() else d.format(krMonthFmt)
                                val unselectedNumColor = if (isLightCard) {
                                    Color(0xFF1B2232).copy(alpha = if (hasEv) 0.90f else 0.44f)
                                } else {
                                    Color.White.copy(alpha = if (hasEv) 0.88f else 0.48f)
                                }
                                val unselectedMonthColor = if (isLightCard) {
                                    Color(0xFF647084).copy(alpha = if (hasEv) 0.95f else 0.60f)
                                } else {
                                    Color.White.copy(alpha = 0.48f)
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isSelected) selectedRailBg else Color.Transparent)
                                        .clickable { onSelectDate(d) }
                                        .padding(vertical = if (isSelected) 9.dp else 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 5.dp, end = 6.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(coralAccent)
                                        )
                                    } else if (hasEv) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 4.dp, end = 7.dp)
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(coralAccent.copy(alpha = 0.80f))
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${d.dayOfMonth}",
                                            color = if (isSelected) selectedRailNumColor else unselectedNumColor,
                                            fontSize = if (isSelected) 19.sp else 17.sp,
                                            fontWeight = FontWeight.Black,
                                            fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                                        )
                                        Text(
                                            text = monthLabel,
                                            color = if (isSelected) selectedRailMonthColor else unselectedMonthColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        // Right Rich Event Cards
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (events.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color.White)
                                        .border(if (isLightCard) 1.dp else 0.dp, eventCardBorder, RoundedCornerShape(18.dp))
                                        .clickable(onClick = onOpenCalendar)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(coralAccent))
                                        Text(
                                            text = "등록된 일정이 없습니다",
                                            color = Color(0xFF181D27),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = if (isNaver) "탭하여 네이버 캘린더를 열거나 새 일정을 추가하세요" else "우측 상단 + 버튼으로 새 일정을 바로 추가할 수 있습니다",
                                        color = Color(0xFF6B7280),
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color(0xFF1F2B46))
                                                .clickable(onClick = onInsertEvent)
                                                .padding(horizontal = 11.dp, vertical = 5.dp)
                                        ) {
                                            Text("+ 일정 추가", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        if (isNaver) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.naverGreen)
                                                    .clickable(onClick = onAddWidgetShortcut)
                                                    .padding(horizontal = 11.dp, vertical = 5.dp)
                                            ) {
                                                Text("+ 위젯", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            } else {
                                events.take(5).forEachIndexed { idx, ev ->
                                    val dotColor = if (ev.displayColor != 0) Color(ev.displayColor) else defaultDotColors[idx % defaultDotColors.size]
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Color.White)
                                            .border(if (isLightCard) 1.dp else 0.dp, eventCardBorder, RoundedCornerShape(18.dp))
                                            .clickable(onClick = onOpenCalendar)
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                            Text(
                                                text = ev.title,
                                                color = Color(0xFF151923),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (ev.location.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                modifier = Modifier.padding(start = 13.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.LocationOn,
                                                    contentDescription = null,
                                                    tint = Color(0xFF8B93A4),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = ev.location,
                                                    color = Color(0xFF6B7280),
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(Color(0xFFF1F3F7))
                                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = if (ev.allDay) "종일 일정" else "예정",
                                                    color = Color(0xFF4B5563),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            Text(
                                                text = formatEventTime(ev),
                                                color = Color(0xFF1F2937),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // LEFT SCREEN STYLE: Bold Stepped Color-Band Stacked Schedule Cards
                    if (events.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(stackedBandColors[0])
                                .clickable(onClick = onInsertEvent)
                                .padding(horizontal = 16.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "오늘 등록된 일정이 없습니다",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "탭해서 새 일정을 추가하세요",
                                    color = Color.White.copy(alpha = 0.76f),
                                    fontSize = 12.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "일정 추가",
                                    tint = stackedBandColors[0],
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            events.take(5).forEachIndexed { idx, ev ->
                                val bandBg = stackedBandColors[idx % stackedBandColors.size]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(bandBg)
                                        .clickable(onClick = onOpenCalendar)
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ev.title,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append(formatEventTime(ev))
                                                if (ev.location.isNotBlank()) {
                                                    append(" · ")
                                                    append(ev.location)
                                                }
                                            },
                                            color = Color.White.copy(alpha = 0.8f),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color.White),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "열기",
                                            tint = bandBg,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (matchRowHeight && bodyScroll.canScrollForward) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, containerBg)))
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TodoBentoCard(
    block: DashboardBlock,
    todos: List<TodoItem>,
    appsByPackage: Map<String, InstalledApp>,
    matchRowHeight: Boolean = false,
    modifier: Modifier = Modifier,
    onAddTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onUpdateTodo: (String, String) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onLaunchExternal: (String) -> Unit,
    onConfigure: () -> Unit,
    onAddWidgetShortcut: () -> Unit,
    onCollapse: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)

    if (block.todoSource == TodoSource.BUILTIN && block.todoDisplayStyle != TodoDisplayStyle.CHECKLIST) {
        val activeListId = block.todoListId.ifBlank { "default" }
        val scopedTodos = remember(todos, activeListId) {
            todos.filter { it.listId.ifBlank { "default" } == activeListId }
        }
        when (block.todoDisplayStyle) {
            TodoDisplayStyle.SEGMENTED_BAR -> {
                TodoSegmentedBarCard(
                    block = block,
                    scopedTodos = scopedTodos,
                    modifier = modifier,
                    onToggleTodo = onToggleTodo,
                    onConfigure = onConfigure,
                    onLongPress = onLongPress
                )
                return
            }
            TodoDisplayStyle.COMPACT_SLIP -> {
                TodoCompactSlipCard(
                    block = block,
                    scopedTodos = scopedTodos,
                    modifier = modifier,
                    onToggleTodo = onToggleTodo,
                    onConfigure = onConfigure,
                    onLongPress = onLongPress
                )
                return
            }
            TodoDisplayStyle.CHECKLIST -> Unit
        }
    }

    var draft by remember { mutableStateOf("") }
    var editingTodoId by remember { mutableStateOf<String?>(null) }
    var editingTodoText by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = widgetTitle(block),
                color = colors.ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
                    .clickable(onClick = onConfigure)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.surfaceAlt)
                    .clickable(onClick = onConfigure)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (block.todoSource == TodoSource.EXTERNAL) "외부 앱 연결" else "내장 할일",
                    color = colors.ink,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            CollapseButton(onCollapse, tint = colors.muted)
        }

        Spacer(Modifier.height(6.dp))

        if (block.todoSource == TodoSource.EXTERNAL) {
            val linkedApp = appsByPackage[block.externalTodoPackage]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceAlt)
                    .clickable { if (linkedApp != null) onLaunchExternal(linkedApp.packageName) else onConfigure() }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (linkedApp != null) {
                    AppIconImage(drawable = linkedApp.icon, label = linkedApp.label, size = 40.dp)
                } else {
                    Box(
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(colors.accentSoft),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Widgets, null, tint = colors.ink, modifier = Modifier.size(20.dp)) }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(linkedApp?.label ?: "연결할 할일 앱을 선택하세요", color = colors.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (linkedApp != null) "탭하여 바로 실행" else "삼성 리마인더, TickTick, Todoist 등", color = colors.muted, fontSize = 12.sp)
                }
                Text(
                    text = "+위젯",
                    color = colors.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onAddWidgetShortcut).padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        } else {
            val activeListId = block.todoListId.ifBlank { "default" }
            val scopedTodos = remember(todos, activeListId) {
                todos.filter { it.listId.ifBlank { "default" } == activeListId }
            }
            val doneCount = scopedTodos.count { it.done }
            val progress = if (scopedTodos.isEmpty()) 0f else doneCount.toFloat() / scopedTodos.size

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("$doneCount / ${scopedTodos.size} 완료", color = colors.muted, fontSize = 12.sp)
                Text("${(progress * 100).toInt()}%", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = colors.accent,
                trackColor = colors.surfaceAlt,
                drawStopIndicator = {}
            )
            Spacer(Modifier.height(12.dp))

            var isAddingTodo by remember(block.id) { mutableStateOf(false) }
            val addFocusRequester = remember(block.id) { FocusRequester() }
            val todoFocusManager = androidx.compose.ui.platform.LocalFocusManager.current
            val todoKeyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

            LaunchedEffect(isAddingTodo) {
                if (isAddingTodo) {
                    runCatching { addFocusRequester.requestFocus() }
                    todoKeyboard?.show()
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceAlt)
                    .clickable(enabled = !isAddingTodo) { isAddingTodo = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (!isAddingTodo) {
                        Text("새 할 일 추가...", color = colors.muted, fontSize = 13.sp)
                    } else {
                        if (draft.isEmpty()) Text("할 일을 입력하세요...", color = colors.muted, fontSize = 13.sp)
                        BasicTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.ink, fontSize = 13.sp),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (draft.isNotBlank()) {
                                        onAddTodo(draft)
                                        draft = ""
                                    }
                                    isAddingTodo = false
                                    todoFocusManager.clearFocus(force = true)
                                    todoKeyboard?.hide()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(addFocusRequester)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (colors.isMatrix) colors.signalRed else colors.darkCard)
                        .clickable {
                            if (!isAddingTodo) {
                                isAddingTodo = true
                            } else if (draft.isNotBlank()) {
                                onAddTodo(draft)
                                draft = ""
                                isAddingTodo = false
                                todoFocusManager.clearFocus(force = true)
                                todoKeyboard?.hide()
                            } else {
                                isAddingTodo = false
                                todoFocusManager.clearFocus(force = true)
                                todoKeyboard?.hide()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAddingTodo && draft.isBlank()) Icons.Rounded.Close else Icons.Rounded.Add,
                        contentDescription = "추가",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val todoListScroll = rememberScrollState()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (matchRowHeight) Modifier.weight(1f) else Modifier)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (matchRowHeight) Modifier.fillMaxHeight().verticalScroll(todoListScroll) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    scopedTodos.take(12).forEach { item ->
                        val isEditing = editingTodoId == item.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceAlt)
                                .border(
                                    width = if (isEditing) 1.dp else 0.dp,
                                    color = if (isEditing) colors.accent else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val checkShape = if (colors.isMatrix) RoundedCornerShape(6.dp) else CircleShape
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleTodo(item.id) }
                                    .padding(7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(checkShape)
                                        .background(
                                            when {
                                                item.done && colors.isMatrix -> colors.signalRed
                                                item.done -> colors.darkCard
                                                else -> Color.Transparent
                                            }
                                        )
                                        .border(1.5.dp, if (item.done) Color.Transparent else colors.muted, checkShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (item.done) {
                                        Icon(Icons.Rounded.Check, "완료", tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            if (isEditing) {
                                val focusRequester = remember(item.id) { FocusRequester() }
                                LaunchedEffect(item.id) {
                                    runCatching { focusRequester.requestFocus() }
                                }
                                fun commitEdit() {
                                    val trimmed = editingTodoText.trim()
                                    if (trimmed.isNotBlank()) {
                                        onUpdateTodo(item.id, trimmed)
                                    }
                                    editingTodoId = null
                                }
                                BasicTextField(
                                    value = editingTodoText,
                                    onValueChange = { editingTodoText = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = colors.ink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    cursorBrush = SolidColor(colors.accent),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { commitEdit() }),
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(focusRequester)
                                        .padding(vertical = 3.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(if (colors.isMatrix) colors.signalRed else colors.accent)
                                        .clickable { commitEdit() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Check, "수정 저장", tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            editingTodoId = item.id
                                            editingTodoText = item.title
                                        }
                                        .padding(horizontal = 4.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        color = if (item.done) colors.muted else colors.ink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.note.isNotBlank()) Text(item.note, color = colors.muted, fontSize = 11.sp)
                                }
                                IconButton(
                                    onClick = {
                                        if (editingTodoId == item.id) editingTodoId = null
                                        onDeleteTodo(item.id)
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, "삭제", tint = colors.muted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    if (scopedTodos.size > 12) {
                        Text(
                            text = "외 ${scopedTodos.size - 12}개 항목이 더 있습니다",
                            color = colors.muted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                        )
                    }
                }
                if (matchRowHeight && todoListScroll.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(20.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, colors.surface)))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoGalleryCard(
    block: DashboardBlock,
    hasMediaPermission: Boolean,
    randomPhotoUri: Uri?,
    pickedPhotoIndex: Int,
    matchRowHeight: Boolean = false,
    modifier: Modifier = Modifier,
    onRequestPermission: () -> Unit,
    onPickPhotos: () -> Unit,
    onShuffle: () -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val isRandom = block.photoMode == PhotoMode.DEVICE_RANDOM
    val model: Any? = if (isRandom) {
        randomPhotoUri
    } else {
        val validFiles = block.pickedImagePaths.map { File(it) }.filter { it.exists() }
        if (validFiles.isNotEmpty()) validFiles[pickedPhotoIndex % validFiles.size] else null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (matchRowHeight) Modifier.heightIn(min = 110.dp)
                else Modifier.height(block.heightDp.dp)
            )
            .clip(shape)
            .background(
                if (colors.isMatrix) {
                    Brush.linearGradient(listOf(Color(0xFF151920), Color(0xFF28313D), Color(0xFF0E1014)))
                } else {
                    Brush.linearGradient(listOf(colors.surfaceAlt, colors.surfaceAlt))
                }
            )
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {
                    if (model != null) onShuffle()
                    else if (isRandom && !hasMediaPermission) onRequestPermission()
                    else onPickPhotos()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
    ) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = block.title.ifBlank { "갤러리 사진" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, Color.Black.copy(alpha = 0.62f))))
            )
        } else if (!colors.isMatrix) {
            Column(
                modifier = Modifier.fillMaxSize().padding(18.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.PhotoLibrary, null, tint = colors.muted, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when {
                        isRandom && !hasMediaPermission -> "갤러리 권한을 허용해 랜덤 사진 표시"
                        isRandom -> "기기 갤러리에 사진이 없거나 새로고침 필요"
                        else -> "탭하여 원하는 사진을 선택하세요"
                    },
                    color = colors.ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onConfigure)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    text = block.title.ifBlank { if (isRandom) "CAM-01 // RANDOM" else "CAM-01 // PICKED" },
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                    .clickable {
                        if (isRandom && !hasMediaPermission) onRequestPermission()
                        else if (!isRandom && model == null) onPickPhotos()
                        else onShuffle()
                    }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Shuffle, "셔플", tint = Color.White, modifier = Modifier.size(13.dp))
                Text("SHUFFLE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            val captionText = when {
                model != null && block.photoCaption.isNotBlank() -> block.photoCaption
                model == null && isRandom && !hasMediaPermission -> "탭하여 갤러리 권한 허용 (랜덤 표시)"
                model == null && !isRandom -> "탭하여 나만의 사진 선택"
                else -> block.photoCaption.ifBlank { "탭해서 랜덤 갤러리 전환" }
            }
            Text(
                text = captionText,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 12.sp,
                fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Serif,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (colors.isMatrix) {
                Spacer(Modifier.width(8.dp))
                MatrixSignalDot()
            }
        }
    }
}

internal fun formatChronoCountdown(totalSec: Int): String {
    val safe = totalSec.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}

internal fun formatStopwatchTenths(tenths: Long): String {
    val safe = tenths.coerceAtLeast(0L)
    val totalSec = safe / 10L
    val d = safe % 10L
    val m = (totalSec / 60L) % 60L
    val s = totalSec % 60L
    val h = totalSec / 3600L
    return if (h > 0L) "%d:%02d:%02d.%d".format(h, m, s, d) else "%02d:%02d.%d".format(m, s, d)
}

private class ChronoAlertPlayer(private val context: android.content.Context) {
    private var ringtone: android.media.Ringtone? = null
    private var toneGen: android.media.ToneGenerator? = null

    fun startAlert() {
        stopAlert()
        val uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM)
            ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
            ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)
        val played = runCatching {
            val r = android.media.RingtoneManager.getRingtone(context, uri)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                r?.isLooping = true
            }
            r?.play()
            ringtone = r
            r != null
        }.getOrDefault(false)

        if (!played) {
            runCatching {
                val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_ALARM, 90)
                tg.startTone(android.media.ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1800)
                toneGen = tg
            }
        }
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vm = context.getSystemService(android.os.VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(
                    android.os.VibrationEffect.createOneShot(600L, android.os.VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                v?.vibrate(android.os.VibrationEffect.createOneShot(600L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    fun stopAlert() {
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { toneGen?.stopTone(); toneGen?.release() }
        toneGen = null
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FocusTimerCard(
    block: DashboardBlock,
    isHalfWidth: Boolean,
    modifier: Modifier = Modifier,
    matchRowHeight: Boolean = false,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val shape = aulumuCardShape(colors.isMatrix, chamfer = true, radiusDp = colors.cardRadius)

    val alertPlayer = remember(context) { ChronoAlertPlayer(context.applicationContext) }
    androidx.compose.runtime.DisposableEffect(alertPlayer) {
        onDispose { alertPlayer.stopAlert() }
    }
    var ringingLabel by remember(block.id) { mutableStateOf<String?>(null) }

    fun triggerAlert(label: String) {
        ringingLabel = label
        alertPlayer.startAlert()
    }

    fun silenceAlert() {
        ringingLabel = null
        alertPlayer.stopAlert()
    }

    // ===== PAGE 0: TIMER STATE (Inline editable duration!) =====
    var timerTotalSec by remember(block.id, block.focusDurationMinutes) {
        mutableIntStateOf((block.focusDurationMinutes.coerceIn(1, 180)) * 60)
    }
    var timerRemainingSec by remember(block.id, block.focusDurationMinutes) {
        mutableIntStateOf((block.focusDurationMinutes.coerceIn(1, 180)) * 60)
    }
    var timerRunning by remember(block.id) { mutableStateOf(false) }

    LaunchedEffect(timerRunning) {
        while (timerRunning && timerRemainingSec > 0) {
            delay(1000L)
            timerRemainingSec -= 1
        }
        if (timerRunning && timerRemainingSec == 0) {
            timerRunning = false
            triggerAlert("타이머 완료")
        }
    }

    // ===== PAGE 1: ALARM STATE (Inline editable HH:MM + ON/OFF + system register!) =====
    var alarmHour by remember(block.id) {
        val next = java.time.LocalTime.now().plusMinutes(10)
        mutableIntStateOf(next.hour)
    }
    var alarmMinute by remember(block.id) {
        val next = java.time.LocalTime.now().plusMinutes(10)
        mutableIntStateOf(next.minute)
    }
    var alarmArmed by remember(block.id) { mutableStateOf(false) }
    var lastFiredMinuteKey by remember(block.id) { mutableStateOf("") }

    LaunchedEffect(alarmArmed, alarmHour, alarmMinute) {
        while (alarmArmed) {
            val now = java.time.LocalTime.now()
            val key = "${now.hour}:${now.minute}"
            if (now.hour == alarmHour && now.minute == alarmMinute && lastFiredMinuteKey != key) {
                lastFiredMinuteKey = key
                alarmArmed = false
                triggerAlert("%02d:%02d 알람".format(alarmHour, alarmMinute))
            }
            delay(1000L)
        }
    }

    // ===== PAGE 2: STOPWATCH STATE (With optional target-time alert & Lap!) =====
    var swTenths by remember(block.id) { mutableStateOf(0L) }
    var swRunning by remember(block.id) { mutableStateOf(false) }
    var swTargetMinutes by remember(block.id) { mutableIntStateOf(0) } // 0 = OFF
    var swTargetFired by remember(block.id) { mutableStateOf(false) }
    var swLastLap by remember(block.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(swRunning, swTargetMinutes) {
        while (swRunning) {
            delay(100L)
            swTenths += 1L
            if (swTargetMinutes > 0 && !swTargetFired && swTenths >= swTargetMinutes * 600L) {
                swTargetFired = true
                triggerAlert("스톱워치 ${swTargetMinutes}분 도달")
            }
        }
    }

    val pagerState = androidx.compose.foundation.pager.rememberPagerState(initialPage = 0, pageCount = { 3 })
    val modeLabels = listOf("타이머", "알람", "스톱워치")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.darkCard)
            .border(
                width = if (ringingLabel != null) 1.6.dp else 1.dp,
                color = if (ringingLabel != null) Color(0xFFF59E0B) else colors.border,
                shape = shape
            )
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(if (isHalfWidth) 12.dp else 16.dp)
    ) {
        MatrixVentCorner(modifier = Modifier.align(Alignment.TopEnd))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Header: Mode Switcher (Tap OR Swipe left/right!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (colors.isMatrix) MatrixSignalDot()
                    modeLabels.forEachIndexed { idx, lbl ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (active) colors.accent.copy(alpha = 0.22f)
                                    else Color.White.copy(alpha = 0.05f)
                                )
                                .border(
                                    width = if (active) 0.8.dp else 0.dp,
                                    color = if (active) colors.accent else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                }
                                .padding(horizontal = if (isHalfWidth) 5.dp else 7.dp, vertical = 2.5.dp)
                        ) {
                            Text(
                                text = if (isHalfWidth && idx == 2) "스톱" else lbl,
                                color = if (active) colors.accent else colors.darkCardFg.copy(alpha = 0.62f),
                                fontSize = if (isHalfWidth) 9.sp else 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                            )
                        }
                    }
                }
                if (!isHalfWidth) {
                    Text(
                        text = "0${pagerState.currentPage + 1}/03",
                        color = colors.darkCardFg.copy(alpha = 0.48f),
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Active Sound Alert Banner (1-tap silence!)
            if (ringingLabel != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF59E0B).copy(alpha = 0.24f))
                        .border(1.dp, Color(0xFFF59E0B), RoundedCornerShape(10.dp))
                        .clickable { silenceAlert() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🔔 ${ringingLabel}",
                        color = Color(0xFFFDE68A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "소리 끄기",
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Horizontal Swipeable 3-Mode Pager
            val modePage: @Composable (Int) -> Unit = { page ->
                when (page) {
                    // === PAGE 0: TIMER ===
                    0 -> Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatChronoCountdown(timerRemainingSec),
                                color = colors.darkCardFg,
                                fontSize = if (isHalfWidth) 20.sp else 28.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                        .clickable {
                                            silenceAlert()
                                            if (timerRemainingSec == 0) timerRemainingSec = timerTotalSec
                                            timerRunning = !timerRunning
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        null,
                                        tint = colors.accentFg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable {
                                            silenceAlert()
                                            timerRunning = false
                                            timerRemainingSec = timerTotalSec
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Refresh, "리셋", tint = colors.darkCardFg, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                        // Direct inline duration adjustment buttons right on the widget!
                        val deltas = if (isHalfWidth) listOf(-5 to "-5m", -1 to "-1m", 1 to "+1m", 5 to "+5m")
                        else listOf(-5 to "-5m", -1 to "-1m", 1 to "+1m", 5 to "+5m", 15 to "+15m")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            deltas.forEach { (deltaMin, label) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .clickable {
                                            silenceAlert()
                                            val nextSec = (timerTotalSec + deltaMin * 60).coerceIn(60, 180 * 60)
                                            timerTotalSec = nextSec
                                            if (!timerRunning) {
                                                timerRemainingSec = nextSec
                                            } else {
                                                timerRemainingSec = (timerRemainingSec + deltaMin * 60).coerceIn(10, 180 * 60)
                                            }
                                        }
                                        .padding(vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = colors.darkCardFg.copy(alpha = 0.88f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }

                    // === PAGE 1: ALARM ===
                    1 -> Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "%02d:%02d".format(alarmHour, alarmMinute),
                                color = if (alarmArmed) colors.accent else colors.darkCardFg,
                                fontSize = if (isHalfWidth) 20.sp else 28.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (alarmArmed) colors.accent else Color.White.copy(alpha = 0.14f))
                                        .clickable {
                                            silenceAlert()
                                            alarmArmed = !alarmArmed
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (alarmArmed) "ON" else "OFF",
                                        color = if (alarmArmed) colors.accentFg else colors.darkCardFg,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                if (!isHalfWidth) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .clickable {
                                                runCatching {
                                                    val intent = android.content.Intent(android.provider.AlarmClock.ACTION_SET_ALARM).apply {
                                                        putExtra(android.provider.AlarmClock.EXTRA_HOUR, alarmHour)
                                                        putExtra(android.provider.AlarmClock.EXTRA_MINUTES, alarmMinute)
                                                        putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true)
                                                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    context.startActivity(intent)
                                                    alarmArmed = true
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("시계등록", color = colors.darkCardFg.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                        // Inline alarm hour/minute adjustment chips!
                        val alarmBtns = listOf(
                            Triple(-1, 0, "-1h"),
                            Triple(1, 0, "+1h"),
                            Triple(0, -5, "-5m"),
                            Triple(0, 5, "+5m"),
                            Triple(0, 1, "+1m")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            alarmBtns.take(if (isHalfWidth) 4 else 5).forEach { (dh, dm, lbl) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .clickable {
                                            silenceAlert()
                                            val totalMins = ((alarmHour * 60 + alarmMinute + dh * 60 + dm) % 1440 + 1440) % 1440
                                            alarmHour = totalMins / 60
                                            alarmMinute = totalMins % 60
                                            lastFiredMinuteKey = ""
                                        }
                                        .padding(vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = lbl,
                                        color = colors.darkCardFg.copy(alpha = 0.88f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }

                    // === PAGE 2: STOPWATCH (With optional target-time chime & Lap!) ===
                    else -> Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = formatStopwatchTenths(swTenths),
                                    color = colors.darkCardFg,
                                    fontSize = if (isHalfWidth) 19.sp else 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                if (swLastLap != null) {
                                    Text(
                                        text = "LAP $swLastLap",
                                        color = colors.accent,
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                        .clickable {
                                            silenceAlert()
                                            swRunning = !swRunning
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (swRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        null,
                                        tint = colors.accentFg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable {
                                            if (swRunning) {
                                                swLastLap = formatStopwatchTenths(swTenths)
                                            } else {
                                                silenceAlert()
                                                swTenths = 0L
                                                swLastLap = null
                                                swTargetFired = false
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (swRunning) {
                                        Text("L", color = colors.darkCardFg, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    } else {
                                        Icon(Icons.Rounded.Refresh, "리셋", tint = colors.darkCardFg, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                        // Inline stopwatch target time (rings sound when elapsed hits target!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1.4f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (swTargetMinutes > 0) colors.accent.copy(alpha = 0.18f)
                                        else Color.White.copy(alpha = 0.06f)
                                    )
                                    .clickable {
                                        swTargetMinutes = 0
                                        swTargetFired = false
                                    }
                                    .padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (swTargetMinutes > 0) "목표 ${swTargetMinutes}m" else "목표 OFF",
                                    color = if (swTargetMinutes > 0) colors.accent else colors.darkCardFg.copy(alpha = 0.7f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            listOf(-1 to "-1m", 1 to "+1m", 5 to "+5m").forEach { (d, lbl) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .clickable {
                                            swTargetMinutes = (swTargetMinutes + d).coerceIn(0, 180)
                                            swTargetFired = false
                                        }
                                        .padding(vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = lbl,
                                        color = colors.darkCardFg.copy(alpha = 0.88f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }
            }
            SizedPager(
                modifier = if (matchRowHeight) Modifier.weight(1f) else Modifier,
                pages = { repeat(3) { modePage(it) } }
            ) {
                androidx.compose.foundation.pager.HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { page -> modePage(page) }
            }

            if (colors.isMatrix) {
                HazardTicksBar()
            }
        }
    }
}

@Composable
private fun SystemWidgetCard(
    block: DashboardBlock,
    foldMode: FoldMode,
    isHalfWidth: Boolean,
    widgetHostManager: WidgetHostManager,
    modifier: Modifier = Modifier
) {
    val colors = LocalBentoColors.current
    val useAulumuChassis = colors.isMatrix && block.widgetAulumuFrame
    val shape = aulumuCardShape(useAulumuChassis, chamfer = false, radiusDp = colors.cardRadius)
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val colBaseWidth = if (foldMode == FoldMode.MAIN) (screenWidthDp / 2 - 24) else (screenWidthDp - 32)
    val targetWidthDp = (if (isHalfWidth) colBaseWidth / 2 - 6 else colBaseWidth).coerceAtLeast(110)

    fun applyMonoEffect(container: FrameLayout, monochrome: Boolean) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            if (monochrome) {
                val cm = android.graphics.ColorMatrix().apply { setSaturation(0f) }
                val filter = android.graphics.ColorMatrixColorFilter(cm)
                container.setRenderEffect(android.graphics.RenderEffect.createColorFilterEffect(filter))
            } else {
                container.setRenderEffect(null)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .padding(if (useAulumuChassis) 10.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(if (useAulumuChassis) 8.dp else 0.dp)
    ) {
        if (useAulumuChassis) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    MatrixSignalDot()
                    Text(
                        text = "EXT // ${block.widgetLabel.ifBlank { "WIDGET" }.uppercase()}",
                        color = colors.muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (block.widgetMonochrome) "MONO" else "HOST",
                    color = colors.muted.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(block.heightDp.dp)
                .clip(RoundedCornerShape(if (useAulumuChassis) 14.dp else colors.cardRadius - 4.dp))
                .background(if (useAulumuChassis) colors.surfaceAlt else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            if (block.appWidgetId >= 0) {
                key(block.id, block.appWidgetId) {
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                outlineProvider = ViewOutlineProvider.BACKGROUND
                                clipToOutline = true
                                applyMonoEffect(this, block.widgetMonochrome)
                                val hostView = widgetHostManager.createWidgetView(
                                    appWidgetId = block.appWidgetId,
                                    widthDp = targetWidthDp,
                                    heightDp = block.heightDp
                                )
                                if (hostView != null) {
                                    addView(
                                        hostView,
                                        FrameLayout.LayoutParams(
                                            FrameLayout.LayoutParams.MATCH_PARENT,
                                            FrameLayout.LayoutParams.MATCH_PARENT
                                        )
                                    )
                                }
                            }
                        },
                        update = { container ->
                            applyMonoEffect(container, block.widgetMonochrome)
                            val child = container.getChildAt(0) as? android.appwidget.AppWidgetHostView
                            if (child != null) {
                                widgetHostManager.applySize(child, targetWidthDp, block.heightDp)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Text("위젯 연결이 만료되었습니다 (편집 모드에서 다시 추가)", color = colors.muted, fontSize = 12.sp)
            }
        }

        if (useAulumuChassis) {
            HazardTicksBar()
        }
    }
}

/**
 * Universal Quick Search Bar Widget — Korean chosung app search + 1-tap Google/Naver web search!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickSearchCard(
    block: DashboardBlock,
    installedApps: List<InstalledApp>,
    modifier: Modifier = Modifier,
    onLaunchPackage: (String) -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(colors.cardRadius)
    var isSearchActive by remember(block.id) { mutableStateOf(false) }
    var query by remember(block.id) { mutableStateOf("") }
    val focusRequester = remember(block.id) { FocusRequester() }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    fun closeSearch() {
        query = ""
        isSearchActive = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    val matchedApps = remember(installedApps, query) {
        if (query.isBlank()) emptyList()
        else installedApps.filter { KoreanSearchUtil.matches(it.label, query, it.packageName) }.take(5)
    }

    fun launchWebSearch(naver: Boolean) {
        val q = query.trim()
        val encoded = runCatching { java.net.URLEncoder.encode(q, "UTF-8") }.getOrDefault(q)
        val url = when {
            q.isEmpty() && naver -> "https://m.naver.com"
            q.isEmpty() -> "https://www.google.com"
            naver -> "https://m.search.naver.com/search.naver?query=$encoded"
            else -> "https://www.google.com/search?q=$encoded"
        }
        closeSearch()
        runCatching {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = { isSearchActive = true },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceAlt)
                .clickable(enabled = !isSearchActive) { isSearchActive = true }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Search, "검색", tint = colors.accent, modifier = Modifier.size(18.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (!isSearchActive) {
                    Text(
                        text = "앱 초성(ㅋㅌ) · 구글 / 네이버 검색...",
                        color = colors.muted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    if (query.isEmpty()) {
                        Text(
                            text = "앱 이름 · 초성 · 검색어 입력...",
                            color = colors.muted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.ink, fontSize = 13.sp),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val first = matchedApps.firstOrNull()
                                if (first != null) {
                                    closeSearch()
                                    onLaunchPackage(first.packageName)
                                } else {
                                    launchWebSearch(naver = false)
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }
            }
            if (isSearchActive) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "닫기",
                    tint = colors.muted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { closeSearch() }
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.naverGreen)
                            .clickable { launchWebSearch(naver = true) }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) { Text("N", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.darkCard)
                            .clickable { launchWebSearch(naver = false) }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) { Text("G", color = colors.darkCardFg, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                }
            }
        }

        if (isSearchActive && query.isNotBlank()) {
            if (matchedApps.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    matchedApps.forEach { app ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceAlt)
                                .clickable {
                                    closeSearch()
                                    onLaunchPackage(app.packageName)
                                }
                                .padding(vertical = 7.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AppIconImage(drawable = app.icon, label = app.label, size = 30.dp)
                            Spacer(Modifier.height(3.dp))
                            Text(app.label, color = colors.ink, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat((5 - matchedApps.size).coerceAtLeast(0)) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.naverGreen)
                        .clickable { launchWebSearch(naver = true) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) { Text("네이버에서 '${query.take(10)}' 검색", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.darkCard)
                        .clickable { launchWebSearch(naver = false) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Google 검색", color = colors.darkCardFg, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/**
 * Aulumu Dot-Matrix Habit Tracker Widget — 14-day dot matrix + live streak counter + 1-tap today check!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HabitTrackerCard(
    block: DashboardBlock,
    isHalfWidth: Boolean,
    modifier: Modifier = Modifier,
    onToggleDate: (String) -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val today = LocalDate.now()
    val todayIso = today.toString()
    val completedSet = remember(block.habitCompletedDates) { block.habitCompletedDates.toSet() }
    val doneToday = todayIso in completedSet

    val streak = remember(completedSet, today) {
        var count = 0
        var cursor = if (todayIso in completedSet) today else today.minusDays(1)
        while (cursor.toString() in completedSet && count < 90) {
            count++
            cursor = cursor.minusDays(1)
        }
        count
    }

    when (block.habitDisplayStyle) {
        HabitDisplayStyle.STREAK_CALENDAR -> {
            HabitStreakCalendarCard(
                block = block,
                today = today,
                completedSet = completedSet,
                streak = streak,
                modifier = modifier,
                onToggleDate = onToggleDate,
                onConfigure = onConfigure,
                onLongPress = onLongPress
            )
            return
        }
        HabitDisplayStyle.TOGGLE_TILE -> {
            HabitToggleTileCard(
                block = block,
                doneToday = doneToday,
                streak = streak,
                modifier = modifier,
                onToggleToday = { onToggleDate(todayIso) },
                onConfigure = onConfigure,
                onLongPress = onLongPress
            )
            return
        }
        HabitDisplayStyle.GOAL_RING -> {
            HabitGoalRingCard(
                block = block,
                doneToday = doneToday,
                streak = streak,
                modifier = modifier,
                onToggleToday = { onToggleDate(todayIso) },
                onConfigure = onConfigure,
                onLongPress = onLongPress
            )
            return
        }
        HabitDisplayStyle.DOT_14 -> Unit
    }

    val daysCount = if (isHalfWidth) 7 else 14
    val recentDays = remember(today, daysCount) {
        (daysCount - 1 downTo 0).map { today.minusDays(it.toLong()) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).clickable(onClick = onConfigure)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (colors.isMatrix) MatrixSignalDot()
                    Text(
                        text = block.title.ifBlank { "매일 습관 체크" },
                        color = colors.ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "STREAK ${streak.toString().padStart(2, '0')}D · 최근 ${daysCount}일",
                    color = colors.muted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (doneToday) (if (colors.isMatrix) colors.signalRed else colors.accent) else colors.surfaceAlt)
                    .border(1.dp, if (doneToday) Color.Transparent else colors.border, CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleDate(todayIso)
                    }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "오늘 완료",
                        tint = if (doneToday) Color.White else colors.ink,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (doneToday) "완료" else "체크",
                        color = if (doneToday) Color.White else colors.ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            recentDays.forEach { d ->
                val iso = d.toString()
                val checked = iso in completedSet
                val isToday = d == today
                val dotColor = when {
                    checked && colors.isMatrix -> colors.signalRed
                    checked -> colors.accent
                    else -> colors.surfaceAlt
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onToggleDate(iso) }
                        .padding(horizontal = 1.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isHalfWidth) 15.dp else 16.dp)
                            .clip(if (colors.isMatrix) RoundedCornerShape(4.dp) else CircleShape)
                            .background(dotColor)
                            .border(
                                width = if (isToday) 1.5.dp else 0.6.dp,
                                color = if (isToday) colors.ink else colors.border,
                                shape = if (colors.isMatrix) RoundedCornerShape(4.dp) else CircleShape
                            )
                    )
                    if (!isHalfWidth || isToday) {
                        Text(
                            text = "${d.dayOfMonth}",
                            color = if (isToday) colors.ink else colors.muted,
                            fontSize = 8.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

/**
 * Hardware Telemetry Widget — live Battery, RAM, and Storage bars (zero extra permissions, lifecycle-aware!).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeviceStatsCard(
    block: DashboardBlock,
    isHalfWidth: Boolean,
    modifier: Modifier = Modifier,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val shape = aulumuCardShape(colors.isMatrix, chamfer = true, radiusDp = colors.cardRadius)

    var batteryPct by remember { mutableIntStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }
    var ramUsedPct by remember { mutableIntStateOf(50) }
    var storageUsedPct by remember { mutableIntStateOf(40) }
    var storageFreeGb by remember { mutableIntStateOf(128) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val bm = context.getSystemService(android.content.Context.BATTERY_SERVICE) as? android.os.BatteryManager
            val am = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            while (true) {
                runCatching {
                    batteryPct = (bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100).coerceIn(0, 100)
                    isCharging = bm?.isCharging == true
                    val mi = android.app.ActivityManager.MemoryInfo()
                    am?.getMemoryInfo(mi)
                    if (mi.totalMem > 0L) {
                        ramUsedPct = (((mi.totalMem - mi.availMem).toDouble() / mi.totalMem.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                    }
                    val stat = android.os.StatFs(android.os.Environment.getDataDirectory().path)
                    val totalBytes = stat.totalBytes.coerceAtLeast(1L)
                    val availBytes = stat.availableBytes.coerceAtLeast(0L)
                    storageUsedPct = (((totalBytes - availBytes).toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                    storageFreeGb = (availBytes / (1024L * 1024L * 1024L)).toInt()
                }
                delay(10000L)
            }
        }
    }

    when (block.deviceStatsStyle) {
        DeviceStatsStyle.CHARGE_BLOCK -> {
            DeviceChargeBlockCard(
                batteryPct = batteryPct,
                isCharging = isCharging,
                ramUsedPct = ramUsedPct,
                modifier = modifier,
                onLongPress = onLongPress
            )
            return
        }
        DeviceStatsStyle.RADIAL_GAUGE -> {
            DeviceRadialGaugeCard(
                batteryPct = batteryPct,
                isCharging = isCharging,
                storageFreeGb = storageFreeGb,
                modifier = modifier,
                onLongPress = onLongPress
            )
            return
        }
        DeviceStatsStyle.TELEMETRY_BARS -> Unit
    }

    @Composable
    fun TelemetryBar(label: String, valueText: String, pct: Int, barColor: Color) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, color = colors.muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                Text(valueText, color = colors.ink, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceAlt)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((pct / 100f).coerceIn(0.05f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (colors.isMatrix) MatrixSignalDot()
                Text(
                    text = block.title.ifBlank { "SYS // TELEMETRY" },
                    color = colors.muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isCharging) {
                Icon(Icons.Rounded.Bolt, "충전 중", tint = colors.signalRed, modifier = Modifier.size(14.dp))
            }
        }

        Spacer(Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            TelemetryBar(
                label = if (isCharging) "PWR ⚡" else "PWR",
                valueText = "$batteryPct%",
                pct = batteryPct,
                barColor = if (batteryPct <= 20) colors.signalRed else colors.accent
            )
            TelemetryBar(
                label = "RAM",
                valueText = "$ramUsedPct%",
                pct = ramUsedPct,
                barColor = colors.ink.copy(alpha = 0.78f)
            )
            TelemetryBar(
                label = "SSD",
                valueText = if (isHalfWidth) "$storageUsedPct%" else "${storageFreeGb}GB FREE",
                pct = storageUsedPct,
                barColor = if (storageUsedPct >= 88) colors.signalRed else colors.muted
            )
        }
    }
}

/**
 * Web App / One-Tap Shortcut Bento Card — launches any URL / PWA (e.g. LEENDER) or installed app cleanly!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WebShortcutCard(
    block: DashboardBlock,
    appsByPackage: Map<String, InstalledApp>,
    isHalfWidth: Boolean,
    editMode: Boolean,
    modifier: Modifier = Modifier,
    onLaunchPackage: (String) -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val isQuarter = block.widthSpan == 0
    val useMatrixKeyMode = block.shortcutMatrixTextMode || isQuarter
    val shape = RoundedCornerShape(if (isQuarter) 16.dp else colors.cardRadius)
    val linkedApp = appsByPackage[block.shortcutPackage]
    val swipeApp = appsByPackage[block.shortcutSwipePackage]
    val hasDualApp = swipeApp != null
    val displayDomain = remember(block.shortcutUrl) {
        runCatching { Uri.parse(block.shortcutUrl).host?.removePrefix("www.") }.getOrNull().orEmpty()
    }

    fun launchPrimary() {
        if (editMode) {
            onConfigure()
            return
        }
        if (linkedApp != null) {
            onLaunchPackage(linkedApp.packageName)
            return
        }
        val rawUrl = block.shortcutUrl.trim()
        if (rawUrl.isNotBlank()) {
            val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://") || rawUrl.startsWith("tel:")) {
                rawUrl
            } else {
                "https://$rawUrl"
            }
            runCatching {
                val action = if (normalized.startsWith("tel:")) android.content.Intent.ACTION_DIAL else android.content.Intent.ACTION_VIEW
                val intent = android.content.Intent(action, Uri.parse(normalized)).apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        } else {
            onConfigure()
        }
    }

    fun launchSecondary() {
        if (editMode) {
            onConfigure()
            return
        }
        val pkg = swipeApp?.packageName ?: return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onLaunchPackage(pkg)
    }

    // Elastic downward pull feedback when swiping down to trigger the hidden 2nd app
    var dragDownPx by remember(block.id) { mutableStateOf(0f) }
    val smoothDragY by animateFloatAsState(targetValue = dragDownPx.coerceIn(0f, 32f), label = "dual-key-pull")
    val swipeThresholdPx = with(density) { 26.dp.toPx() }
    val swipeModifier = if (hasDualApp && !editMode) {
        Modifier.pointerInput(block.id, block.shortcutSwipePackage, editMode) {
            detectVerticalDragGestures(
                onDragEnd = {
                    if (dragDownPx >= swipeThresholdPx) {
                        launchSecondary()
                    }
                    dragDownPx = 0f
                },
                onDragCancel = { dragDownPx = 0f },
                onVerticalDrag = { change, dragAmount ->
                    if (dragAmount > 0f || dragDownPx > 0f) {
                        dragDownPx = (dragDownPx + dragAmount).coerceAtLeast(0f)
                        if (dragDownPx > 6f) {
                            change.consume()
                        }
                    }
                }
            )
        }
    } else Modifier

    if (useMatrixKeyMode) {
        val keyLabel = block.title.trim().ifBlank { linkedApp?.label ?: displayDomain.ifBlank { "KEY" } }
        val pullRatio = (dragDownPx / swipeThresholdPx).coerceIn(0f, 1f)
        val amberDot = Color(0xFFFACC15)
        val borderCol = if (pullRatio > 0.55f && hasDualApp) amberDot else colors.border

        Box(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = if (isQuarter) 74.dp else 82.dp)
                .graphicsLayer {
                    translationY = smoothDragY * 0.45f
                    scaleX = 1f - pullRatio * 0.03f
                    scaleY = 1f - pullRatio * 0.03f
                }
                .clip(shape)
                .background(colors.darkCard)
                .border(if (pullRatio > 0.55f) 1.6.dp else 1.dp, borderCol, shape)
                .then(swipeModifier)
                .combinedClickable(
                    onClick = { launchPrimary() },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                )
                .padding(horizontal = if (isQuarter) 8.dp else 12.dp, vertical = 10.dp)
        ) {
            // Top-left subtle matrix tag / top-right yellow dual-app indicator dot!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 10.dp, height = 2.5.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(colors.darkCardFg.copy(alpha = 0.24f))
                )
                if (hasDualApp) {
                    Box(
                        modifier = Modifier
                            .size(if (pullRatio > 0.4f) 8.dp else 6.5.dp)
                            .clip(CircleShape)
                            .background(amberDot)
                    )
                }
            }

            // Center: 1st app text name only (no app icon!) in Bauman Matrix keycap typography
            Text(
                text = keyLabel,
                color = if (pullRatio > 0.65f && hasDualApp) amberDot else colors.darkCardFg,
                fontSize = if (isQuarter) 12.sp else 14.sp,
                fontWeight = FontWeight.Black,
                fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default,
                maxLines = 2,
                lineHeight = if (isQuarter) 15.sp else 18.sp,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 4.dp)
            )

            // Bottom subtle down-swipe bar cue ONLY when 2nd app is linked (name stays hidden!)
            if (hasDualApp) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(width = if (pullRatio > 0.3f) 20.dp else 14.dp, height = 2.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(amberDot.copy(alpha = 0.45f + pullRatio * 0.55f))
                )
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = smoothDragY * 0.4f }
            .clip(shape)
            .background(colors.darkCard)
            .border(1.dp, if (hasDualApp && dragDownPx > swipeThresholdPx * 0.5f) Color(0xFFFACC15) else colors.border, shape)
            .then(swipeModifier)
            .combinedClickable(
                onClick = { launchPrimary() },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MatrixSignalDot()
                Text(
                    text = if (linkedApp != null) "APP LINK" else "WEB LINK",
                    color = colors.darkCardFg.copy(alpha = 0.65f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hasDualApp) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFACC15))
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "열기",
                    tint = colors.darkCardFg.copy(alpha = 0.72f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (linkedApp != null) {
                AppIconImage(drawable = linkedApp.icon, label = linkedApp.label, size = 36.dp)
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (colors.isMatrix) colors.signalRed else colors.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Link, null, tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = block.title.ifBlank { linkedApp?.label ?: "바로가기" },
                    color = colors.darkCardFg,
                    fontSize = if (isHalfWidth) 14.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = block.subtitle.ifBlank { displayDomain.ifBlank { "탭하여 열기" } },
                    color = colors.darkCardFg.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

