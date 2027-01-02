package com.personal.foldbento

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import coil.compose.AsyncImage
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import com.personal.foldbento.companion.LauncherCompanionLayer
import com.personal.foldbento.data.WeatherSnapshot
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.StyleMode
import com.personal.foldbento.theme.FoldBentoTheme
import com.personal.foldbento.simple.SimpleModeHost
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.theme.MatrixBackgroundOverlay
import com.personal.foldbento.ui.besideSelectedWidget
import com.personal.foldbento.ui.WidgetActionBar
import com.personal.foldbento.ui.DeleteWidgetDialog
import com.personal.foldbento.ui.BentoRowSpec
import com.personal.foldbento.ui.balanceBentoColumns
import com.personal.foldbento.ui.AddBlockBottomSheet
import com.personal.foldbento.ui.AppsDrawerScreen
import com.personal.foldbento.ui.BentoBlockContainer
import com.personal.foldbento.ui.BlockEditorBottomSheet
import com.personal.foldbento.ui.FolderPopupDialog
import com.personal.foldbento.ui.LauncherViewModel
import com.personal.foldbento.ui.SettingsBottomSheet
import com.personal.foldbento.ui.WidgetDragState
import com.personal.foldbento.ui.WidgetPickerDialog
import com.personal.foldbento.ui.dropLine
import com.personal.foldbento.ui.widgetSlot
import com.personal.foldbento.ui.tabIconVector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private val hasFoldingFeature = MutableStateFlow(false)

    private var pendingWidgetId: Int = -1
    private var pendingWidgetInfo: AppWidgetProviderInfo? = null
    private var pendingWidgetFoldMode: FoldMode = FoldMode.COVER
    private var pendingWidgetTabId: String = "home"
    private var pendingPhotoBlockId: String? = null

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val info = pendingWidgetInfo
        val widgetId = pendingWidgetId
        if (result.resultCode == Activity.RESULT_OK && info != null && widgetId >= 0) {
            proceedWidgetConfigurationOrAdd(widgetId, info)
        } else {
            viewModel.widgetHostManager.deleteWidgetId(widgetId)
            resetPendingWidget()
        }
    }

    private val configureWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val info = pendingWidgetInfo
        val widgetId = pendingWidgetId
        if (result.resultCode == Activity.RESULT_OK && info != null && widgetId >= 0) {
            finalizeWidgetAddition(widgetId, info)
        } else {
            viewModel.widgetHostManager.deleteWidgetId(widgetId)
            resetPendingWidget()
        }
    }

    private val requestCalendarPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshCalendarEvents()
        viewModel.refreshVisibleDeviceCalendars()
    }

    private val pickPhotosLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        val targetId = pendingPhotoBlockId
        pendingPhotoBlockId = null
        if (targetId != null && uris.isNotEmpty()) {
            viewModel.importPickedImages(targetId, uris)
        }
    }

    private val pickWallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importWallpaper(uri)
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionsUpdated()
        if (!granted) {
            viewModel.showToast("권한이 거부되었습니다. 앱 설정에서 변경할 수 있습니다.")
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.voiceSessionController.onCameraPermissionResult(granted) }

    /** The backup whose file name is being chosen. Without a password it is a plain file. */
    private class PendingBackup(val password: String?)
    private var pendingBackup: PendingBackup? = null

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val pending = pendingBackup
        pendingBackup = null
        if (uri != null) lifecycleScope.launch {
            runCatching {
                val text = viewModel.exportBackup(checkNotNull(pending).password)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    checkNotNull(contentResolver.openOutputStream(uri, "wt")).use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess {
                viewModel.showToast(if (pending?.password != null) "기억까지 잠가서 저장했습니다" else "백업 파일을 저장했습니다 (기억 제외)")
            }.onFailure {
                viewModel.showToast("백업 저장에 실패했습니다. 다시 시도해 주세요")
            }
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) lifecycleScope.launch {
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    checkNotNull(contentResolver.openInputStream(uri)).bufferedReader().use { it.readText() }
                }
            }.onSuccess { viewModel.openBackup(it) }.onFailure { viewModel.showToast("백업 파일을 열 수 없습니다") }
        }
    }

    private val pickLocalModelLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalModelUri(uri)
        }
    }

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.reloadInstalledApps()
        }
    }

    private val isHomeResumed = mutableStateOf(true)
    /** Counts presses of the home button; simple mode closes its drawer and pages on each one. */
    private val homePresses = androidx.compose.runtime.mutableIntStateOf(0)

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                isHomeResumed.value = false
                viewModel.stopVoiceConversation("screen_off")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        enableEdgeToEdge()

        lifecycleScope.launch {
            WindowInfoTracker.getOrCreate(this@MainActivity)
                .windowLayoutInfo(this@MainActivity)
                .collect { info ->
                    val folding = info.displayFeatures.filterIsInstance<FoldingFeature>().isNotEmpty()
                    hasFoldingFeature.value = folding
                }
        }

        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        // Safe Android 14+ (API 34-36) broadcast receiver registration
        ContextCompat.registerReceiver(this, packageChangeReceiver, pkgFilter, ContextCompat.RECEIVER_EXPORTED)
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setContent {
            val state by viewModel.state.collectAsState()
            val installedApps by viewModel.installedApps.collectAsState()
            val activeTabId by viewModel.activeTabId.collectAsState()
            val editMode by viewModel.editMode.collectAsState()
            val canUndo by viewModel.canUndo.collectAsState()
            val selectedDate by viewModel.selectedDate.collectAsState()
            val calendarEvents by viewModel.calendarEvents.collectAsState()
            val upcomingCalendarEvents by viewModel.upcomingCalendarEvents.collectAsState()
            val hasCalPerm by viewModel.hasCalendarPermission.collectAsState()
            val hasMediaPerm by viewModel.hasMediaPermission.collectAsState()
            val hasLocationPerm by viewModel.hasLocationPermission.collectAsState()
            val hasMicPerm by viewModel.hasRecordAudioPermission.collectAsState()
            val voiceUi by viewModel.voiceUiState.collectAsState()
            val voiceProviderStatuses by viewModel.voiceProviderStatuses.collectAsState()
            val visibleCalendars by viewModel.visibleDeviceCalendars.collectAsState()
            val voiceVerifyFeedback by viewModel.voiceVerifyFeedback.collectAsState()
            val voiceKeyVersion by viewModel.voiceKeyVersion.collectAsState()
            val deviceRandomPhotos by viewModel.deviceRandomPhotos.collectAsState()
            val pickedPhotoIndices by viewModel.pickedPhotoIndices.collectAsState()
            val weatherMap by viewModel.weatherMap.collectAsState()
            val toastMessage by viewModel.toastMessage.collectAsState()
            val foldingPresent by hasFoldingFeature.collectAsState()

            val screenWidthDp = LocalConfiguration.current.screenWidthDp
            val foldMode = remember(screenWidthDp, foldingPresent) {
                if (screenWidthDp >= 580 || foldingPresent) FoldMode.MAIN else FoldMode.COVER
            }

            LaunchedEffect(toastMessage) {
                toastMessage?.let { msg ->
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    viewModel.clearToast()
                }
            }

            val cameraState by viewModel.cameraState.collectAsState()
            LaunchedEffect(cameraState.permissionFor) {
                if (cameraState.permissionFor != null) cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
            }

            FoldBentoTheme(
                styleMode = state.styleMode,
                matrixBackground = state.matrixBackground,
                preset = state.themePreset,
                darkModeOption = state.darkMode,
                cardSurfaceStyle = state.cardSurfaceStyle
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.personal.foldbento.ui.LocalMonochromeAppIcons provides state.monochromeAppIcons,
                    com.personal.foldbento.voice.LocalVoiceLevel provides viewModel.voiceLevel
                ) {
                    LauncherRootScreen(
                    viewModel = viewModel,
                    foldMode = foldMode,
                    state = state,
                    installedApps = installedApps,
                    activeTabId = activeTabId,
                    editMode = editMode,
                    canUndo = canUndo,
                    selectedDate = selectedDate,
                    calendarEvents = calendarEvents,
                    upcomingCalendarEvents = upcomingCalendarEvents,
                    hasCalendarPermission = hasCalPerm,
                    hasMediaPermission = hasMediaPerm,
                    hasLocationPermission = hasLocationPerm,
                    hasMicPermission = hasMicPerm,
                    voiceUi = voiceUi,
                    voiceProviderStatuses = voiceProviderStatuses,
                    visibleCalendars = visibleCalendars,
                    voiceVerifyFeedback = voiceVerifyFeedback,
                    voiceKeyVersion = voiceKeyVersion,
                    deviceRandomPhotos = deviceRandomPhotos,
                    pickedPhotoIndices = pickedPhotoIndices,
                    weatherMap = weatherMap,
                    onRequestCalendarPermission = {
                        requestCalendarPermissionsLauncher.launch(
                            arrayOf(
                                android.Manifest.permission.READ_CALENDAR,
                                android.Manifest.permission.WRITE_CALENDAR
                            )
                        )
                    },
                    onRequestMediaPermission = {
                        requestPermissionLauncher.launch(viewModel.galleryManager.requiredMediaPermission())
                    },
                    onRequestLocationPermission = {
                        requestPermissionLauncher.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    onRequestMicPermission = {
                        requestPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                    },
                    onPickPhotosForBlock = { blockId ->
                        pendingPhotoBlockId = blockId
                        pickPhotosLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onPickWallpaper = {
                        pickWallpaperLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onStartWidgetPick = { info, currentFold, currentTabId ->
                        beginAddSystemWidget(info, currentFold, currentTabId)
                    },
                    onExportBackup = { password ->
                        pendingBackup = PendingBackup(password)
                        exportBackupLauncher.launch("fold_bento_backup_${java.time.LocalDate.now()}.json")
                    },
                    onImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    onPickLocalModelFile = {
                        pickLocalModelLauncher.launch(arrayOf("*/*"))
                    },
                    isHomeResumed = isHomeResumed.value,
                    homePresses = homePresses.intValue,
                    onOpenHomeSettings = {
                        runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                    }
                )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.widgetHostManager.startListening()
        if (viewModel.installedApps.value.isEmpty()) {
            viewModel.reloadInstalledApps()
        }
        viewModel.refreshCalendarEvents()
        viewModel.refreshAllWeatherBlocks()
        viewModel.refreshMarketTicker()
        viewModel.applyAutoTimeRoutineIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homePresses.intValue++
    }

    override fun onResume() {
        super.onResume()
        isHomeResumed.value = true
        currentFocus?.clearFocus()
        runCatching {
            val imm = getSystemService(android.view.inputmethod.InputMethodManager::class.java)
            imm?.hideSoftInputFromWindow(window.decorView.windowToken, 0)
        }
    }

    override fun onPause() {
        isHomeResumed.value = false
        viewModel.lookWithCamera(null) // never keep looking once the home screen is not in front
        super.onPause()
    }

    override fun onStop() {
        isHomeResumed.value = false
        super.onStop()
        viewModel.stopVoiceConversation("activity_stopped")
        viewModel.widgetHostManager.stopListening()
    }

    override fun onDestroy() {
        super.onDestroy()
        viewModel.stopVoiceConversation("activity_destroyed")
        runCatching { unregisterReceiver(packageChangeReceiver) }
        runCatching { unregisterReceiver(screenOffReceiver) }
    }

    private fun beginAddSystemWidget(info: AppWidgetProviderInfo, foldMode: FoldMode, tabId: String) {
        val widgetId = viewModel.widgetHostManager.allocateWidgetId()
        pendingWidgetId = widgetId
        pendingWidgetInfo = info
        pendingWidgetFoldMode = foldMode
        pendingWidgetTabId = tabId

        if (viewModel.widgetHostManager.bindIfAllowed(widgetId, info)) {
            proceedWidgetConfigurationOrAdd(widgetId, info)
        } else {
            bindWidgetLauncher.launch(viewModel.widgetHostManager.createBindIntent(widgetId, info))
        }
    }

    private fun proceedWidgetConfigurationOrAdd(widgetId: Int, info: AppWidgetProviderInfo) {
        val configIntent = viewModel.widgetHostManager.createConfigureIntent(widgetId, info)
        if (configIntent != null) {
            runCatching { configureWidgetLauncher.launch(configIntent) }.onFailure { finalizeWidgetAddition(widgetId, info) }
        } else {
            finalizeWidgetAddition(widgetId, info)
        }
    }

    private fun finalizeWidgetAddition(widgetId: Int, info: AppWidgetProviderInfo) {
        val label = runCatching { info.loadLabel(packageManager) }.getOrDefault("Android 위젯")
        viewModel.addBlock(
            foldMode = pendingWidgetFoldMode,
            tabId = pendingWidgetTabId,
            type = BlockType.SYSTEM_WIDGET,
            appWidgetId = widgetId,
            widgetLabel = label
        )
        viewModel.showToast("'$label' 위젯을 추가했습니다")
        resetPendingWidget()
    }

    private fun resetPendingWidget() {
        pendingWidgetId = -1
        pendingWidgetInfo = null
    }
}

internal sealed class PackedRow {
    /** A folded tile without a neighbour spans the row, so no hole is left beside it. */
    fun isLoneTile(): Boolean = this is Multi && items.size == 1 && items[0].isCollapsed()

    data class Full(val block: DashboardBlock) : PackedRow()
    data class Multi(val items: List<DashboardBlock>) : PackedRow()

    fun key(): String = when (this) {
        is Full -> block.id
        is Multi -> items.joinToString("_") { it.id }
    }
}

/**
 * Packs consecutive quarter-width (1u) and half-width (2u) blocks into 4-unit Bento rows;
 * full-width (4u) blocks span the entire row. Fully backwards-compatible with existing 1/2 & Full layouts!
 */
internal fun packBlocksIntoRows(blocks: List<DashboardBlock>): List<PackedRow> {
    val rows = mutableListOf<PackedRow>()
    var i = 0
    while (i < blocks.size) {
        val cur = blocks[i]
        val u = cur.gridUnits()
        if (u >= 4) {
            rows.add(PackedRow.Full(cur))
            i += 1
        } else {
            val rowItems = mutableListOf(cur)
            var used = u
            i += 1
            while (i < blocks.size && used < 4) {
                val next = blocks[i]
                val nu = next.gridUnits()
                if (nu < 4 && used + nu <= 4) {
                    rowItems.add(next)
                    used += nu
                    i += 1
                } else {
                    break
                }
            }
            rows.add(PackedRow.Multi(rowItems))
        }
    }
    return rows
}

internal fun PackedRow.blocks(): List<DashboardBlock> = when (this) {
    is PackedRow.Full -> listOf(block)
    is PackedRow.Multi -> items
}

/**
 * macOS Dock-style Gaussian magnification curve for swipe-scrubbing tab icons.
 * Returns 1.0f when idle, up to ~1.42f directly under the pointer, with smooth neighbor swell.
 */
internal fun computeDockMagnification(pointerIndexFloat: Float?, itemIndex: Int): Float {
    if (pointerIndexFloat == null) return 1f
    val dist = kotlin.math.abs(pointerIndexFloat - itemIndex.toFloat())
    if (dist > 2.2f) return 1f
    return (1f + 0.42f * kotlin.math.exp(-dist * dist * 1.15f)).coerceIn(1f, 1.44f)
}

/** Smallest height (dp) a card that scrolls inside may be cut to, or null if it cannot scroll. */
private fun DashboardBlock.scrollFloorDp(): Int? = when {
    isCollapsed() -> null
    type == BlockType.CALENDAR_CARD &&
        calendarDisplayStyle == com.personal.foldbento.model.CalendarDisplayStyle.LARGE_SCHEDULE -> 360
    type == BlockType.TODO_CARD -> 260
    type == BlockType.PHOTO_GALLERY -> 125
    else -> null
}

/** How many dp a card can gain before it looks empty. */
private fun DashboardBlock.growLimitDp(): Int = if (isCollapsed()) 0 else when (type) {
    BlockType.PHOTO_GALLERY -> 260
    BlockType.CALENDAR_CARD -> if (
        calendarDisplayStyle == com.personal.foldbento.model.CalendarDisplayStyle.LARGE_SCHEDULE ||
        calendarDisplayStyle == com.personal.foldbento.model.CalendarDisplayStyle.MONTH_GRID
    ) 220 else 80
    BlockType.TODO_CARD -> 220
    BlockType.MEMO_CARD, BlockType.PROJECT_TRACKER, BlockType.UP_NEXT_TIMELINE -> 120
    BlockType.FOCUS_TIMER -> 90
    BlockType.APP_FOLDER, BlockType.DDAY_CARD, BlockType.HABIT_TRACKER, BlockType.METRIC_COUNTER,
    BlockType.CLIPBOARD_SNIPPETS, BlockType.VOICE_MEMO_CARD, BlockType.MORI_VOICE_CARD -> 60
    BlockType.QUICK_SEARCH, BlockType.WEB_SHORTCUT, BlockType.SYSTEM_WIDGET -> 12
    else -> 36
}

private fun PackedRow.preferredMinDp(): Int {
    return blocks().maxOfOrNull { b ->
        when (b.type) {
            BlockType.PHOTO_GALLERY, BlockType.SYSTEM_WIDGET -> b.heightDp.coerceIn(110, 520)
            else -> 0
        }
    } ?: 0
}

/**
 * Two-column bento for the unfolded main screen. Row heights come from [balanceBentoColumns]:
 * cards keep their full content while the screen has room, then both bottom lines are aligned.
 */
@Composable
private fun BalancedBentoTwoColumnLayout(
    leftRows: List<PackedRow>,
    rightRows: List<PackedRow>,
    horizontalGap: Dp,
    verticalGap: Dp,
    viewportHeight: Dp,
    modifier: Modifier = Modifier,
    renderRow: @Composable (row: PackedRow, baseIdx: Int, fillAssignedHeight: Boolean) -> Unit
) {
    Layout(
        modifier = modifier,
        content = {
            leftRows.forEachIndexed { idx, row ->
                key("L_${row.key()}") {
                    renderRow(row, idx + 2, true)
                }
            }
            rightRows.forEachIndexed { idx, row ->
                key("R_${row.key()}") {
                    renderRow(row, idx + 2, true)
                }
            }
        }
    ) { measurables, constraints ->
        val hGapPx = horizontalGap.roundToPx()
        val vGapPx = verticalGap.roundToPx()
        val totalWidth = constraints.maxWidth.coerceAtLeast(1)
        val colWidth = ((totalWidth - hGapPx) / 2).coerceAtLeast(1)

        val leftCount = leftRows.size
        val leftMeasurables = measurables.subList(0, leftCount)
        val rightMeasurables = measurables.subList(leftCount, measurables.size)

        fun naturalHeightPx(measurable: Measurable, row: PackedRow): Int {
            val isSystemOnly = row is PackedRow.Full && row.block.type == BlockType.SYSTEM_WIDGET
            val prefPx = row.preferredMinDp().dp.roundToPx()
            if (isSystemOnly) return prefPx.coerceAtLeast(110.dp.roundToPx())
            val intrinsic = runCatching { measurable.maxIntrinsicHeight(colWidth) }.getOrDefault(0)
            return maxOf(intrinsic, prefPx, 64.dp.roundToPx())
        }

        fun spec(measurable: Measurable, row: PackedRow): BentoRowSpec {
            val natural = naturalHeightPx(measurable, row)
            val floorDp = row.blocks().singleOrNull()?.scrollFloorDp()
            return BentoRowSpec(
                natural = natural,
                floor = floorDp?.let { minOf(natural, it.dp.roundToPx()) } ?: natural,
                grow = row.blocks().maxOf { it.growLimitDp() }.dp.roundToPx()
            )
        }

        val (leftHeights, rightHeights) = balanceBentoColumns(
            left = leftRows.mapIndexed { i, row -> spec(leftMeasurables[i], row) },
            right = rightRows.mapIndexed { i, row -> spec(rightMeasurables[i], row) },
            gap = vGapPx,
            viewport = viewportHeight.roundToPx(),
            snap = 110.dp.roundToPx()
        )

        fun columnTotal(heights: IntArray): Int =
            if (heights.isEmpty()) 0 else heights.sum() + (heights.size - 1) * vGapPx

        val leftPlaceables = leftMeasurables.mapIndexed { i, m ->
            m.measure(Constraints.fixed(colWidth, leftHeights[i]))
        }
        val rightPlaceables = rightMeasurables.mapIndexed { i, m ->
            m.measure(Constraints.fixed(colWidth, rightHeights[i]))
        }

        val totalHeight = maxOf(columnTotal(leftHeights), columnTotal(rightHeights), 1)
        layout(totalWidth, totalHeight) {
            var yL = 0
            leftPlaceables.forEach { p ->
                p.placeRelative(0, yL)
                yL += p.height + vGapPx
            }
            var yR = 0
            rightPlaceables.forEach { p ->
                p.placeRelative(colWidth + hGapPx, yR)
                yR += p.height + vGapPx
            }
        }
    }
}

@Suppress("WrongConstant", "PrivateApi")
private fun expandNotificationShade(context: Context) {
    runCatching {
        val sbService = context.getSystemService("statusbar") ?: return
        val clazz = Class.forName("android.app.StatusBarManager")
        val method = clazz.getMethod("expandNotificationsPanel")
        method.invoke(sbService)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LauncherRootScreen(
    viewModel: LauncherViewModel,
    foldMode: FoldMode,
    state: com.personal.foldbento.model.LauncherState,
    installedApps: List<com.personal.foldbento.model.InstalledApp>,
    activeTabId: String,
    editMode: Boolean,
    canUndo: Boolean,
    selectedDate: java.time.LocalDate,
    calendarEvents: List<com.personal.foldbento.model.CalendarEventItem>,
    upcomingCalendarEvents: Map<java.time.LocalDate, List<com.personal.foldbento.model.CalendarEventItem>>,
    hasCalendarPermission: Boolean,
    hasMediaPermission: Boolean,
    hasLocationPermission: Boolean,
    hasMicPermission: Boolean,
    voiceUi: com.personal.foldbento.voice.VoiceUiSnapshot,
    voiceProviderStatuses: Map<com.personal.foldbento.voice.VoiceProvider, com.personal.foldbento.voice.VoiceConnectionStatus>,
    visibleCalendars: List<com.personal.foldbento.voice.DeviceCalendarInfo>,
    voiceVerifyFeedback: String?,
    voiceKeyVersion: Int,
    deviceRandomPhotos: Map<String, android.net.Uri?>,
    pickedPhotoIndices: Map<String, Int>,
    weatherMap: Map<String, WeatherSnapshot>,
    onRequestCalendarPermission: () -> Unit,
    onRequestMediaPermission: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onPickPhotosForBlock: (String) -> Unit,
    onPickWallpaper: () -> Unit,
    onStartWidgetPick: (AppWidgetProviderInfo, FoldMode, String) -> Unit,
    onExportBackup: (password: String?) -> Unit,
    onImportBackup: () -> Unit,
    onPickLocalModelFile: () -> Unit = {},
    isHomeResumed: Boolean = true,
    homePresses: Int = 0,
    onOpenHomeSettings: () -> Unit
) {
    val colors = LocalBentoColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val appsByPackage = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val suggestedTodoApps = remember(installedApps) { viewModel.appsRepo.detectSuggestedTodoApps(installedApps) }
    val updateUi by viewModel.updateUiState.collectAsState()
    val moriActiveTurn by viewModel.moriActiveTurn.collectAsState()
    val moriSpeaker by viewModel.moriSpeaker.collectAsState()
    val isAudioRecordCapturing by viewModel.isMicActivelyCapturing.collectAsState()
    val marketTicker by viewModel.marketTicker.collectAsState()
    val cameraState by viewModel.cameraState.collectAsState()
    val canSwitchCameraLens by viewModel.canSwitchCameraLens.collectAsState()
    val moriCamera = com.personal.foldbento.voice.MoriCameraUi(
        state = cameraState,
        preview = viewModel.cameraPreview,
        canSwitchLens = canSwitchCameraLens,
        accepted = state.voiceSettings.cameraLookEnabled,
        onLook = { viewModel.lookWithCamera(it) },
        onAccept = { viewModel.acceptCameraNotice(it) },
        onSwitchLens = { viewModel.voiceSessionController.switchCameraLens() },
        onDismissMessage = { viewModel.voiceSessionController.dismissCameraProposal() }
    )
    val voiceMemoryEntries by viewModel.voiceMemoryEntries.collectAsState()
    val cardGap = state.cardSpacingMode.gapDp.dp

    var showAddSheet by remember { mutableStateOf(false) }
    var showBackupSave by remember { mutableStateOf(false) }
    val lockedFile by viewModel.lockedFile.collectAsState()
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showVoiceSettingsSheet by remember { mutableStateOf(false) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var openedFolderId by remember { mutableStateOf<String?>(null) }
    var editingBlockId by remember { mutableStateOf<String?>(null) }
    var demoTriggerTick by remember { mutableStateOf(0) }
    var passivePointerEvent by remember { mutableStateOf<Pair<Offset, Boolean>?>(null) }
    val widgetBoundsByTab = remember { HashMap<String, HashMap<String, Rect>>() }
    var measuredDockTopYPx by remember { mutableStateOf<Float?>(null) }
    val voiceMemoryCount by viewModel.voiceMemoryCount.collectAsState()
    val density = LocalDensity.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()

    val tabs = state.tabs
    val initialIdx = remember(tabs, activeTabId) {
        tabs.indexOfFirst { it.id == activeTabId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialIdx, pageCount = { tabs.size })

    LaunchedEffect(pagerState.currentPage, tabs) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        val currentTab = tabs.getOrNull(pagerState.currentPage)
        if (currentTab != null && currentTab.id != activeTabId) {
            viewModel.selectTab(currentTab.id)
        }
    }

    LaunchedEffect(activeTabId, tabs.size) {
        val targetIdx = tabs.indexOfFirst { it.id == activeTabId }
        if (targetIdx in tabs.indices && targetIdx != pagerState.currentPage) {
            pagerState.animateScrollToPage(targetIdx)
        }
    }

    val activeTab = tabs.getOrNull(pagerState.currentPage) ?: tabs.first()
    val appsDrawerIdx = remember(tabs) { tabs.indexOfFirst { it.isAppsDrawer } }

    LaunchedEffect(activeTab.isAppsDrawer) {
        if (activeTab.isAppsDrawer) {
            viewModel.stopVoiceConversation("apps_drawer")
        }
    }

    val voicePreview by viewModel.voicePreview.collectAsState()
    val simple = state.simpleMode
    var pickingSimple by remember { mutableStateOf(false) }
    if (simple.enabled || pickingSimple) {
        SimpleModeHost(
            viewModel = viewModel,
            foldMode = foldMode,
            state = state,
            installedApps = installedApps,
            upcomingEvents = upcomingCalendarEvents,
            hasCalendarPermission = hasCalendarPermission,
            weatherMap = weatherMap,
            voiceUi = voiceUi,
            activeTurn = moriActiveTurn,
            speaker = moriSpeaker,
            isMicCapturing = isAudioRecordCapturing,
            camera = moriCamera,
            updateUi = updateUi,
            homeActive = isHomeResumed && !showSettingsSheet && !showVoiceSettingsSheet,
            homePresses = homePresses,
            onRequestCalendarPermission = onRequestCalendarPermission,
            onPullDown = { expandNotificationShade(context) },
            onOpenVoiceSettings = { showVoiceSettingsSheet = true },
            onPickerClosed = { pickingSimple = false }
        )
    } else {

    var selectedBlockId by remember { mutableStateOf<String?>(null) }
    var deletingBlockId by remember { mutableStateOf<String?>(null) }
    val pageDrags = remember { HashMap<String, WidgetDragState>() }
    LaunchedEffect(editMode, foldMode, pagerState.currentPage) { selectedBlockId = null }

    val selectedBlock = if (editMode) state.blocks.firstOrNull { it.id == selectedBlockId && it.tabId == activeTab.id } else null
    val glide: (() -> Unit) -> Unit = { change -> pageDrags[activeTab.id]?.rearrange { change() } ?: change() }
    state.blocks.firstOrNull { it.id == deletingBlockId }?.let { block ->
        DeleteWidgetDialog(
            block = block,
            onDelete = {
                selectedBlockId = null
                glide { viewModel.deleteBlock(block.id) }
            },
            onDismiss = { deletingBlockId = null }
        )
    }

    BackHandler(enabled = editMode || pagerState.currentPage != 0) {
        if (editMode && selectedBlockId != null) {
            selectedBlockId = null
        } else if (editMode) {
            viewModel.toggleEditMode(false)
        } else {
            scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    val wallpaperFile = remember(state.wallpaperPath) {
        state.wallpaperPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    val passiveGazeModifier = if (state.companionEnabled && !editMode) {
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val first = event.changes.firstOrNull()
                    if (first != null) {
                        val isDown = first.pressed && !first.previousPressed
                        passivePointerEvent = first.position to isDown
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Surface(modifier = Modifier.fillMaxSize(), color = colors.bg) {
        Box(modifier = Modifier.fillMaxSize().then(passiveGazeModifier)) {
            if (wallpaperFile != null) {
                AsyncImage(
                    model = wallpaperFile,
                    contentDescription = "배경화면",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (state.wallpaperBlurDp > 0) Modifier.blur(state.wallpaperBlurDp.dp) else Modifier)
                )
                if (state.wallpaperDimAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = state.wallpaperDimAlpha))
                    )
                }
            } else {
                MatrixBackgroundOverlay()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (editMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 16.dp,
                                    end = if (foldMode == FoldMode.MAIN) 80.dp else 16.dp,
                                    top = 6.dp,
                                    bottom = 6.dp
                                )
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.darkCard)
                                .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "누르면 선택 · 길게 눌러 이동",
                                color = colors.darkCardFg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (canUndo) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(colors.darkCardFg.copy(alpha = 0.16f))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.undoLayoutChange()
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Undo, "되돌리기", tint = colors.darkCardFg, modifier = Modifier.size(14.dp))
                                        Text("되돌리기", color = colors.darkCardFg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(colors.accent)
                                        .clickable { showAddSheet = true }
                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                ) { Text("+ 추가", color = colors.accentFg, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(colors.darkCardFg.copy(alpha = 0.16f))
                                        .clickable { viewModel.toggleEditMode(false) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) { Text("완료", color = colors.darkCardFg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.weight(1f)
                    ) { pageIndex ->
                        val tab = tabs.getOrNull(pageIndex) ?: return@HorizontalPager
                        if (tab.isAppsDrawer) {
                            AppsDrawerScreen(
                                apps = installedApps,
                                foldMode = foldMode,
                                recentPackages = state.recentPackages,
                                hiddenPackages = state.hiddenPackages,
                                onLaunchApp = { app ->
                                    viewModel.recordRecentApp(app.packageName)
                                    viewModel.appsRepo.launchApp(app.packageName, app.activityName)
                                },
                                onPinToHome = { app -> viewModel.pinAppToTab(app.packageName, foldMode) },
                                onOpenAppInfo = { app -> viewModel.appsRepo.openAppInfo(app.packageName) },
                                onUninstallApp = { app -> viewModel.appsRepo.uninstallApp(app.packageName) },
                                onToggleHideApp = { app -> viewModel.toggleHideApp(app.packageName) },
                                onUnhideAllApps = { viewModel.unhideAllApps() }
                            )
                        } else {
                            val tabBlocks = state.blocks
                                .filter { it.foldMode == foldMode && it.tabId == tab.id }
                                .sortedBy { it.order }

                            // Home Screen Swipe Gestures: Pull down at top -> Notification Shade, Pull up at bottom -> Apps Drawer
                            val gestureConnection = remember(tab.id, editMode, appsDrawerIdx) {
                                object : NestedScrollConnection {
                                    private var overscrollDown = 0f
                                    private var overscrollUp = 0f
                                    private var fired = false

                                    override fun onPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: NestedScrollSource
                                    ): Offset {
                                        if (editMode || source != NestedScrollSource.UserInput || fired) {
                                            return Offset.Zero
                                        }
                                        if (consumed.y == 0f && available.y > 0f) {
                                            overscrollDown += available.y
                                            overscrollUp = 0f
                                            if (overscrollDown > 150f) {
                                                fired = true
                                                overscrollDown = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                expandNotificationShade(context)
                                            }
                                        } else if (consumed.y == 0f && available.y < 0f && appsDrawerIdx >= 0) {
                                            overscrollUp += -available.y
                                            overscrollDown = 0f
                                            if (overscrollUp > 180f) {
                                                fired = true
                                                overscrollUp = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                scope.launch { pagerState.animateScrollToPage(appsDrawerIdx) }
                                            }
                                        } else if (consumed.y != 0f) {
                                            overscrollDown = 0f
                                            overscrollUp = 0f
                                        }
                                        return Offset.Zero
                                    }

                                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                                        overscrollDown = 0f
                                        overscrollUp = 0f
                                        fired = false
                                        return Velocity.Zero
                                    }
                                }
                            }

                            val pageList = androidx.compose.foundation.lazy.rememberLazyListState()
                            val pageScope = rememberCoroutineScope()
                            val drag = remember(tab.id, foldMode) { WidgetDragState(pageScope, pageList) }
                            val pageGapPx = with(density) { cardGap.toPx() }
                            drag.onSpotChange = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            drag.onDrop = { id, spot -> viewModel.dropWidget(id, spot) }
                            drag.locate = locate@{ id, finger ->
                                val page = drag.page?.takeIf { it.isAttached } ?: return@locate null
                                val held = tabBlocks.firstOrNull { it.id == id } ?: return@locate null
                                val origin = page.positionInRoot()
                                val left = origin.x + with(density) { (if (foldMode == FoldMode.MAIN) 18.dp else 16.dp).toPx() }
                                val right = origin.x + page.size.width - with(density) { (if (foldMode == FoldMode.MAIN) 80.dp else 16.dp).toPx() }
                                val middle = (left + right) / 2
                                val column = if (foldMode == FoldMode.MAIN && finger.x > middle) 1 else 0
                                val rows = packBlocksIntoRows(tabBlocks.filter { foldMode == FoldMode.COVER || it.column == column }).mapNotNull { row ->
                                    val seen = row.blocks().mapNotNull { b -> drag.slots[b.id]?.let { b.id to it } }
                                    if (seen.isEmpty()) null
                                    else com.personal.foldbento.ui.DropRow(seen.map { it.first }, seen.map { it.second }, row is PackedRow.Full || row.isLoneTile())
                                }
                                val top = origin.y + with(density) { 10.dp.toPx() }
                                val empty = if (foldMode == FoldMode.COVER) Rect(left, top, right, top)
                                    else if (column == 0) Rect(left, top, middle - pageGapPx / 2, top) else Rect(middle + pageGapPx / 2, top, right, top)
                                com.personal.foldbento.ui.findDropSpot(rows, column, id, held.gridUnits() >= 4, finger, pageGapPx, empty)
                            }
                            if (editMode) com.personal.foldbento.ui.WidgetEdgeScroll(drag)
                            androidx.compose.runtime.DisposableEffect(drag, tab.id) {
                                pageDrags[tab.id] = drag
                                onDispose { if (pageDrags[tab.id] === drag) pageDrags.remove(tab.id) }
                            }
                            fun liftedZ(row: PackedRow) = if (row.blocks().any { it.id == drag.liftedId }) 1f else 0f

                            val renderBlock: @Composable (DashboardBlock, Boolean, Boolean, Int) -> Unit = { blk, isHalf, matchHeight, modIdx ->
                                val held = drag.heldId == blk.id
                                androidx.compose.runtime.DisposableEffect(drag, blk.id) { onDispose { drag.forget(blk.id) } }
                                if (held) {
                                    // The list must keep this card alive even when its place scrolls out of sight.
                                    val pinnable = androidx.compose.ui.layout.LocalPinnableContainer.current
                                    androidx.compose.runtime.DisposableEffect(pinnable) {
                                        val handle = pinnable?.pin()
                                        onDispose { handle?.release() }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (matchHeight) Modifier.fillMaxHeight() else Modifier)
                                        .onGloballyPositioned { coords ->
                                            if (coords.isAttached) {
                                                val tabMap = widgetBoundsByTab.getOrPut(tab.id) { HashMap() }
                                                tabMap[blk.id] = coords.boundsInRoot()
                                            }
                                        }
                                        .then(if (editMode) Modifier.widgetSlot(drag, blk.id) else Modifier)
                                ) {
                                    BentoBlockContainer(
                                        block = blk,
                                        foldMode = foldMode,
                                        editMode = editMode,
                                        darkModeOption = state.darkMode,
                                        styleMode = state.styleMode,
                                        appsByPackage = appsByPackage,
                                        allInstalledApps = installedApps,
                                        selectedDate = selectedDate,
                                        calendarEvents = calendarEvents,
                                        upcomingCalendarEvents = upcomingCalendarEvents,
                                        hasCalendarPermission = hasCalendarPermission,
                                        hasMediaPermission = hasMediaPermission,
                                        hasLocationPermission = hasLocationPermission,
                                        todos = state.todos,
                                        weatherSnapshot = if (blk.weatherUseCurrentLocation) {
                                            weatherMap[com.personal.foldbento.data.WeatherRepository.CURRENT_LOCATION_KEY]
                                        } else {
                                            weatherMap[blk.weatherCity.ifBlank { "서울" }]
                                        },
                                        randomPhotoUri = deviceRandomPhotos[blk.id],
                                        pickedPhotoIndex = pickedPhotoIndices[blk.id] ?: 0,
                                        widgetHostManager = viewModel.widgetHostManager,
                                        mediaControlHelper = viewModel.mediaControlHelper,
                                        isHalfWidth = isHalf,
                                        matchRowHeight = matchHeight,
                                        moduleIndex = modIdx,
                                        onJumpToDiary = {
                                            val diaryIdx = tabs.indexOfFirst { it.id == "diary" }
                                            if (diaryIdx >= 0) scope.launch { pagerState.animateScrollToPage(diaryIdx) }
                                        },
                                        onLongPressEnterEdit = { viewModel.toggleEditMode(true) },
                                        onSelectDarkMode = { viewModel.setDarkMode(it) },
                                        onToggleStyleMode = {
                                            val next = if (state.styleMode == StyleMode.MATRIX) StyleMode.COLOR else StyleMode.MATRIX
                                            viewModel.setStyleMode(next)
                                        },
                                        onToggleCollapsed = { viewModel.toggleBlockCollapsed(blk.id) },
                                        onMoveUp = { drag.rearrange { viewModel.moveBlock(blk.id, -1) } },
                                        onMoveDown = { drag.rearrange { viewModel.moveBlock(blk.id, 1) } },
                                        isSelected = selectedBlockId == blk.id,
                                        onSelect = { selectedBlockId = blk.id },
                                        isDraggingBlock = held,
                                        onDragHold = {
                                            selectedBlockId = null
                                            drag.hold(blk.id, it)
                                        },
                                        onDragMove = { drag.move(it) },
                                        onDragRelease = { drag.release(it) },
                                        onResizeHeight = { delta -> viewModel.adjustBlockHeight(blk.id, delta) },
                                        onSetHeightDp = { newH -> viewModel.setBlockHeightDp(blk.id, newH) },
                                        onEditBlock = { editingBlockId = blk.id },
                                        onLaunchPackage = { pkg ->
                                            viewModel.recordRecentApp(pkg)
                                            viewModel.appsRepo.launchApp(pkg)
                                        },
                                        onOpenFolder = { folder -> openedFolderId = folder.id },
                                        onSelectDate = { d -> viewModel.selectDate(d) },
                                        onRequestCalendarPermission = onRequestCalendarPermission,
                                        onOpenCalendarApp = { src, customPkg -> viewModel.appsRepo.openCalendarApp(src, customPkg) },
                                        onInsertCalendarEvent = { d, src, customPkg -> viewModel.appsRepo.openInsertCalendarEvent(d, src, customPkg) },
                                        onAddSystemWidgetQuick = { showWidgetPicker = true },
                                        onAddTodo = { t, listId -> viewModel.addTodo(t, listId = listId) },
                                        onToggleTodo = { id -> viewModel.toggleTodo(id) },
                                        onUpdateTodo = { id, title -> viewModel.updateTodo(id, title) },
                                        onDeleteTodo = { id -> viewModel.deleteTodo(id) },
                                        onToggleHabitDate = { id, dateIso -> viewModel.toggleHabitDate(id, dateIso) },
                                        onCompleteNextProjectStep = { id -> viewModel.toggleNextProjectStep(id) },
                                        onAdjustMetricValue = { id, delta -> viewModel.adjustMetricValue(id, delta) },
                                        onRequestMediaPermission = onRequestMediaPermission,
                                        onRequestLocationPermission = onRequestLocationPermission,
                                        onPickPhotos = onPickPhotosForBlock,
                                        onShufflePhoto = { id -> viewModel.shuffleGalleryBlock(id) },
                                        onRefreshWeather = { city -> viewModel.refreshWeatherForCity(city) },
                                        moriHomeActive = isHomeResumed &&
                                            !showAddSheet &&
                                            !showSettingsSheet &&
                                            !showVoiceSettingsSheet &&
                                            !showWidgetPicker &&
                                            openedFolderId == null &&
                                            editingBlockId == null &&
                                            !tab.isAppsDrawer &&
                                            tab.id == activeTab.id &&
                                            !pagerState.isScrollInProgress,
                                        globalReducedMotion = state.companionReducedMotion,
                                        voiceUi = voiceUi,
                                        activeMoriTurn = moriActiveTurn,
                                        isAudioRecordCapturing = isAudioRecordCapturing,
                                        moriSpeaker = moriSpeaker,
                                        moriSpeakerElsewhere = tabBlocks.none { it.type == BlockType.MORI_VOICE_CARD && it.moriCharacter == moriSpeaker },
                                        onToggleMoriVoice = {
                                            viewModel.toggleMoriVoiceConversation(blockId = blk.id, switchCharacter = true) { msg ->
                                                viewModel.showToast(msg)
                                                showVoiceSettingsSheet = true
                                            }
                                        },
                                        onStopVoice = { viewModel.stopVoiceConversation("mori_manual_stop") },
                                        onMorningBriefing = { viewModel.speakMorningBriefingNow(blk.moriCharacter) },
                                        moriCamera = moriCamera.takeIf { blk.type == BlockType.MORI_VOICE_CARD },
                                        marketTickerSnapshot = marketTicker,
                                        hasMicPermission = hasMicPermission,
                                        onRequestMicPermission = onRequestMicPermission,
                                        onRefreshMarketTicker = { viewModel.refreshMarketTicker() },
                                        onAddVoiceMemo = { id, txt -> viewModel.addVoiceMemoEntry(id, txt) },
                                        onDeleteVoiceMemo = { id, entryId -> viewModel.deleteVoiceMemoEntry(id, entryId) },
                                        onCopyFeedback = { msg -> viewModel.showToast(msg) }
                                    )
                                }
                            }

                            @Composable
                            fun RenderPackedRow(row: PackedRow, baseIdx: Int, fillAssignedHeight: Boolean = false) {
                                when (row) {
                                    is PackedRow.Full -> renderBlock(row.block, false, fillAssignedHeight, baseIdx)
                                    is PackedRow.Multi -> {
                                        val multiItem = row.items.size > 1
                                        val usedUnits = row.items.sumOf { it.gridUnits() }
                                        val rowGap = if (row.items.any { it.widthSpan == 0 }) (cardGap - 3.dp).coerceAtLeast(6.dp) else cardGap
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    when {
                                                        fillAssignedHeight -> Modifier.fillMaxHeight()
                                                        multiItem -> Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Max)
                                                        else -> Modifier
                                                    }
                                                ),
                                            horizontalArrangement = Arrangement.spacedBy(rowGap),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            row.items.forEachIndexed { idx, item ->
                                                Box(
                                                    Modifier
                                                        .weight(item.gridUnits().toFloat())
                                                        .zIndex(if (drag.liftedId == item.id) 1f else 0f)
                                                        .then(if (multiItem || fillAssignedHeight) Modifier.fillMaxHeight() else Modifier)
                                                ) {
                                                    renderBlock(item, true, multiItem || fillAssignedHeight, baseIdx + idx)
                                                }
                                            }
                                            if (usedUnits < 4 && !row.isLoneTile()) {
                                                Spacer(Modifier.weight((4 - usedUnits).toFloat()))
                                            }
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .nestedScroll(gestureConnection)
                                    .then(if (editMode) Modifier.dropLine(drag, if (colors.isMatrix) colors.signalRed else colors.accent) else Modifier)
                                    .combinedClickable(
                                        onClick = { selectedBlockId = null },
                                        onDoubleClick = {
                                            if (!editMode && appsDrawerIdx >= 0) {
                                                scope.launch { pagerState.animateScrollToPage(appsDrawerIdx) }
                                            }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.toggleEditMode(true)
                                        }
                                    )
                            ) {
                                if (tabBlocks.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(
                                                start = 24.dp,
                                                end = if (foldMode == FoldMode.MAIN) 88.dp else 24.dp,
                                                top = 24.dp,
                                                bottom = 24.dp
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("비어 있는 대시보드입니다", color = colors.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                            Text("화면을 길게 누르거나 + 버튼을 눌러 위젯을 배치해 보세요", color = colors.muted, fontSize = 13.sp)
                                        }
                                    }
                                } else if (foldMode == FoldMode.MAIN) {
                                    val tabHasMori = tabBlocks.any { it.type == BlockType.MORI_VOICE_CARD }
                                    val emptyHomeDoubleTapMod = if (state.voiceSettings.moriEmptyHomeDoubleTap && !editMode && tabHasMori) {
                                        Modifier.pointerInput(tab.id, editMode, tabBlocks) {
                                            detectTapGestures(
                                                onDoubleTap = {
                                                    viewModel.toggleMoriVoiceConversation(tabBlocks.first { it.type == BlockType.MORI_VOICE_CARD }.id) { msg ->
                                                        viewModel.showToast(msg)
                                                        showVoiceSettingsSheet = true
                                                    }
                                                }
                                            )
                                        }
                                    } else Modifier
                                    val leftRows = packBlocksIntoRows(tabBlocks.filter { it.column == 0 })
                                    val rightRows = packBlocksIntoRows(tabBlocks.filter { it.column == 1 })
                                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                                        // Same 10 + 28 dp as contentPadding below.
                                        val viewportHeight = (maxHeight - 38.dp).coerceAtLeast(0.dp)
                                        LazyColumn(
                                            state = pageList,
                                            contentPadding = PaddingValues(start = 18.dp, end = 80.dp, top = 10.dp, bottom = 28.dp),
                                            modifier = Modifier.fillMaxSize().then(emptyHomeDoubleTapMod)
                                        ) {
                                            item {
                                                BalancedBentoTwoColumnLayout(
                                                    leftRows = leftRows,
                                                    rightRows = rightRows,
                                                    horizontalGap = cardGap + 2.dp,
                                                    verticalGap = cardGap,
                                                    viewportHeight = viewportHeight,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        // It clips, which would cut off a card held outside the grid.
                                                        .then(
                                                            if (editMode) Modifier else Modifier.animateContentSize(
                                                                spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                                                            )
                                                        )
                                                ) { row, baseIdx, fillH ->
                                                    Box(Modifier.zIndex(liftedZ(row)), propagateMinConstraints = true) {
                                                        RenderPackedRow(row, baseIdx, fillAssignedHeight = fillH)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    val tabHasMori = tabBlocks.any { it.type == BlockType.MORI_VOICE_CARD }
                                    val emptyHomeDoubleTapMod = if (state.voiceSettings.moriEmptyHomeDoubleTap && !editMode && tabHasMori) {
                                        Modifier.pointerInput(tab.id, editMode, tabBlocks) {
                                            detectTapGestures(
                                                onDoubleTap = {
                                                    viewModel.toggleMoriVoiceConversation(tabBlocks.first { it.type == BlockType.MORI_VOICE_CARD }.id) { msg ->
                                                        viewModel.showToast(msg)
                                                        showVoiceSettingsSheet = true
                                                    }
                                                }
                                            )
                                        }
                                    } else Modifier
                                    val coverRows = packBlocksIntoRows(tabBlocks)
                                    LazyColumn(
                                        state = pageList,
                                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
                                        verticalArrangement = Arrangement.spacedBy(cardGap),
                                        modifier = Modifier.fillMaxSize().then(emptyHomeDoubleTapMod)
                                    ) {
                                        items(coverRows, key = { it.key() }) { row ->
                                            Box(
                                                // In edit mode the drag state glides the cards itself.
                                                modifier = if (editMode) Modifier.zIndex(liftedZ(row)) else Modifier.animateItem(
                                                    placementSpec = spring(
                                                        dampingRatio = 0.78f,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            ) {
                                                RenderPackedRow(row, 2)
                                            }
                                        }
                                    }
                                }

                                if (foldMode == FoldMode.MAIN && selectedBlock != null && tab.id == activeTab.id) {
                                    androidx.compose.runtime.DisposableEffect(drag, selectedBlock.id) {
                                        drag.watch(selectedBlock.id)
                                        onDispose { drag.watch(null) }
                                    }
                                    WidgetActionBar(
                                        block = selectedBlock,
                                        foldMode = foldMode,
                                        onResize = { drag.rearrange { viewModel.toggleBlockWidthSpan(selectedBlock.id) } },
                                        onSwapColumn = { drag.rearrange { viewModel.swapBlockColumn(selectedBlock.id) } },
                                        onEdit = { editingBlockId = selectedBlock.id },
                                        onDelete = { deletingBlockId = selectedBlock.id },
                                        modifier = Modifier.besideSelectedWidget(drag, selectedBlock, endInset = 80.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (foldMode == FoldMode.MAIN) {
                    // iPhone Duo Style Trailing Right-Side Liquid Glass Vertical Rail (Unfolded Main Screen)
                    val glassFill = if (colors.isDark) {
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF3E424C).copy(alpha = 0.74f),
                                Color(0xFF1E2128).copy(alpha = 0.82f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.86f),
                                Color(0xFFEEF1F7).copy(alpha = 0.72f)
                            )
                        )
                    }
                    val glassRim = if (colors.isDark) {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.34f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.98f),
                                Color.Black.copy(alpha = 0.11f)
                            )
                        )
                    }
                    val activeGlassFill = if (colors.isDark) {
                        Color.White.copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.96f)
                    }
                    val activeGlassRim = if (colors.isDark) {
                        Color.White.copy(alpha = 0.36f)
                    } else {
                        Color.Black.copy(alpha = 0.08f)
                    }
                    val activeIconTint = if (colors.isDark) Color.White else colors.ink
                    val inactiveIconTint = if (colors.isDark) Color.White.copy(alpha = 0.62f) else colors.ink.copy(alpha = 0.56f)

                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(end = 12.dp, top = 12.dp, bottom = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top Grouped Liquid Glass Toolbar Capsule (Theme/Settings + Edit Mode)
                        Column(
                            modifier = Modifier
                                .width(54.dp)
                                .shadow(14.dp, CircleShape, clip = false)
                                .clip(CircleShape)
                                .background(glassFill)
                                .border(1.dp, glassRim, CircleShape)
                                .padding(vertical = 6.dp, horizontal = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .clickable { showSettingsSheet = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "테마 · 설정",
                                    tint = inactiveIconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            // Editing ends with the one "완료" button at the top.
                            if (!editMode || activeTab.isAppsDrawer) {
                                Box(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .height(1.dp)
                                        .background(if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f))
                                )
                                val editBg by animateColorAsState(
                                    targetValue = if (editMode) (if (colors.isMatrix) colors.signalRed else colors.accent) else Color.Transparent,
                                    label = "duo-edit-bg"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(editBg)
                                        .clickable { viewModel.toggleEditMode() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (editMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                                        contentDescription = "배치 편집",
                                        tint = if (editMode) Color.White else inactiveIconTint,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }

                        // Open space between top toolbar group and bottom tab bar group (iPhone Duo HIG)
                        Spacer(Modifier.weight(1f))

                        // Bottom Vertical Tab Bar Liquid Glass Capsule (with optional macOS Dock vertical swipe magnification!)
                        var railDragY by remember { mutableStateOf<Float?>(null) }
                        var railHeightPx by remember { mutableStateOf(1f) }
                        var lastRailHoverIdx by remember { mutableStateOf(-1) }
                        val railPointerIdx: Float? = railDragY?.let { y ->
                            if (tabs.isEmpty()) null
                            else ((y / railHeightPx.coerceAtLeast(1f)) * tabs.size - 0.5f).coerceIn(-0.4f, tabs.size - 0.6f)
                        }
                        val railHoveredIdx: Int? = railPointerIdx?.let {
                            kotlin.math.round(it).toInt().coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                        }

                        Box(contentAlignment = Alignment.CenterEnd) {
                            if (state.dockSwipeMode && railHoveredIdx != null && railHoveredIdx in tabs.indices) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = (-66).dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.darkCard)
                                        .border(1.dp, colors.accent, RoundedCornerShape(999.dp))
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = tabs[railHoveredIdx].title,
                                        color = colors.darkCardFg,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .width(54.dp)
                                    .onGloballyPositioned { coords ->
                                        railHeightPx = coords.size.height.toFloat().coerceAtLeast(1f)
                                    }
                                    .then(
                                        if (state.dockSwipeMode) {
                                            Modifier.pointerInput(tabs.size, state.dockSwipeMode) {
                                                detectVerticalDragGestures(
                                                    onDragStart = { offset ->
                                                        railDragY = offset.y
                                                        val idx = ((offset.y / railHeightPx.coerceAtLeast(1f)) * tabs.size)
                                                            .toInt().coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                                                        lastRailHoverIdx = idx
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    },
                                                    onVerticalDrag = { change, _ ->
                                                        change.consume()
                                                        val y = change.position.y.coerceIn(0f, railHeightPx)
                                                        railDragY = y
                                                        val idx = ((y / railHeightPx.coerceAtLeast(1f)) * tabs.size)
                                                            .toInt().coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                                                        if (idx != lastRailHoverIdx) {
                                                            lastRailHoverIdx = idx
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        val target = lastRailHoverIdx
                                                        railDragY = null
                                                        lastRailHoverIdx = -1
                                                        if (target in tabs.indices) {
                                                            scope.launch { pagerState.animateScrollToPage(target) }
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        railDragY = null
                                                        lastRailHoverIdx = -1
                                                    }
                                                )
                                            }
                                        } else Modifier
                                    )
                                    .shadow(16.dp, CircleShape, clip = false)
                                    .clip(CircleShape)
                                    .background(glassFill)
                                    .border(1.dp, glassRim, CircleShape)
                                    .padding(vertical = 6.dp, horizontal = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                tabs.forEachIndexed { idx, tab ->
                                    val active = idx == pagerState.currentPage
                                    val isHovered = railHoveredIdx == idx
                                    val magTarget = if (state.dockSwipeMode) computeDockMagnification(railPointerIdx, idx) else 1f
                                    val magScale by animateFloatAsState(
                                        targetValue = magTarget,
                                        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                                        label = "rail-mag-$idx"
                                    )
                                    val pillSize by animateDpAsState(
                                        targetValue = if (active) 44.dp else 42.dp,
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                                        label = "duo-tab-size"
                                    )
                                    val pillBg by animateColorAsState(
                                        targetValue = if (active || isHovered) activeGlassFill else Color.Transparent,
                                        label = "duo-tab-bg"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(pillSize)
                                            .graphicsLayer {
                                                scaleX = magScale
                                                scaleY = magScale
                                                translationX = -(magScale - 1f) * 26f
                                            }
                                            .then(if (active && !colors.isDark) Modifier.shadow(4.dp, CircleShape, clip = false) else Modifier)
                                            .clip(CircleShape)
                                            .background(pillBg)
                                            .border(
                                                width = if (active || isHovered) 0.8.dp else 0.dp,
                                                color = if (isHovered) colors.accent else if (active) activeGlassRim else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = tabIconVector(tab.iconKey),
                                            contentDescription = tab.title,
                                            tint = if (active || isHovered) activeIconTint else inactiveIconTint,
                                            modifier = Modifier.size(21.dp)
                                        )
                                        if (active && colors.isMatrix) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.signalRed)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!editMode || activeTab.isAppsDrawer) {
                            Spacer(Modifier.height(10.dp))

                            // Detached Circular Action Button below Tab Capsule (iPhone Duo style)
                            val actionTint = if (colors.isMatrix) colors.signalRed else colors.darkCard
                            val actionFg = if (colors.isMatrix) Color.White else colors.darkCardFg
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .shadow(14.dp, CircleShape, clip = false)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                actionTint.copy(alpha = 0.96f),
                                                actionTint
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        brush = Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.08f))
                                        ),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        if (activeTab.isAppsDrawer) showSettingsSheet = true
                                        else if (editMode) viewModel.toggleEditMode(false)
                                        else showAddSheet = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        activeTab.isAppsDrawer -> Icons.Rounded.Tune
                                        editMode -> Icons.Rounded.Check
                                        else -> Icons.Rounded.Add
                                    },
                                    contentDescription = "추가 및 편집",
                                    tint = actionFg,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        }
                    }
                } else {
                    // Cover Screen: Floating Icon-Only Bottom Dock (with optional macOS Dock horizontal swipe magnification!) + Action FAB
                    val dockShape = if (colors.isMatrix) RoundedCornerShape(18.dp) else CircleShape
                    val itemShape = if (colors.isMatrix) RoundedCornerShape(13.dp) else CircleShape
                    var dockDragX by remember { mutableStateOf<Float?>(null) }
                    var dockWidthPx by remember { mutableStateOf(1f) }
                    var lastDockHoverIdx by remember { mutableStateOf(-1) }
                    val dockPointerIdx: Float? = dockDragX?.let { x ->
                        if (tabs.isEmpty()) null
                        else ((x / dockWidthPx.coerceAtLeast(1f)) * tabs.size - 0.5f).coerceIn(-0.4f, tabs.size - 0.6f)
                    }
                    val dockHoveredIdx: Int? = dockPointerIdx?.let {
                        kotlin.math.round(it).toInt().coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                    }

                    // The selected widget's buttons take the dock's place, within reach of the thumb.
                    if (selectedBlock != null) WidgetActionBar(
                        block = selectedBlock,
                        foldMode = foldMode,
                        onResize = { glide { viewModel.toggleBlockWidthSpan(selectedBlock.id) } },
                        onSwapColumn = {},
                        onEdit = { editingBlockId = selectedBlock.id },
                        onDelete = { deletingBlockId = selectedBlock.id },
                        onClose = { selectedBlockId = null },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 14.dp, start = 16.dp, end = 16.dp)
                    ) else Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 14.dp, start = 16.dp, end = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.dockSwipeMode && dockHoveredIdx != null && dockHoveredIdx in tabs.indices) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.darkCard)
                                    .border(1.dp, colors.accent, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = tabs[dockHoveredIdx].title,
                                    color = colors.darkCardFg,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .onGloballyPositioned { coords ->
                                        measuredDockTopYPx = coords.boundsInRoot().top
                                        dockWidthPx = coords.size.width.toFloat().coerceAtLeast(1f)
                                    }
                                    .then(
                                        if (state.dockSwipeMode) {
                                            Modifier.pointerInput(tabs.size, state.dockSwipeMode) {
                                                detectHorizontalDragGestures(
                                                    onDragStart = { offset ->
                                                        dockDragX = offset.x
                                                        val idx = ((offset.x / dockWidthPx.coerceAtLeast(1f)) * tabs.size)
                                                            .toInt().coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                                                        lastDockHoverIdx = idx
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    },
                                                    onHorizontalDrag = { change, _ ->
                                                        change.consume()
                                                        val x = change.position.x.coerceIn(0f, dockWidthPx)
                                                        dockDragX = x
                                                        val idx = ((x / dockWidthPx.coerceAtLeast(1f)) * tabs.size)
                                                            .toInt().coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                                                        if (idx != lastDockHoverIdx) {
                                                            lastDockHoverIdx = idx
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        val target = lastDockHoverIdx
                                                        dockDragX = null
                                                        lastDockHoverIdx = -1
                                                        if (target in tabs.indices) {
                                                            scope.launch { pagerState.animateScrollToPage(target) }
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        dockDragX = null
                                                        lastDockHoverIdx = -1
                                                    }
                                                )
                                            }
                                        } else Modifier
                                    )
                                    .shadow(12.dp, dockShape, clip = false)
                                    .clip(dockShape)
                                    .background(colors.dockBg)
                                    .border(1.dp, colors.border, dockShape)
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                tabs.forEachIndexed { idx, tab ->
                                    val active = idx == pagerState.currentPage
                                    val isHovered = dockHoveredIdx == idx
                                    val magTarget = if (state.dockSwipeMode) computeDockMagnification(dockPointerIdx, idx) else 1f
                                    val magScale by animateFloatAsState(
                                        targetValue = magTarget,
                                        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                                        label = "dock-mag-$idx"
                                    )
                                    val pillSize by animateDpAsState(
                                        targetValue = if (active) 46.dp else 44.dp,
                                        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
                                        label = "tab-pill-size"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(pillSize)
                                            .graphicsLayer {
                                                scaleX = magScale
                                                scaleY = magScale
                                                translationY = -(magScale - 1f) * 28f
                                            }
                                            .clip(itemShape)
                                            .background(if (active || isHovered) colors.pill else Color.Transparent)
                                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = tabIconVector(tab.iconKey),
                                            contentDescription = tab.title,
                                            tint = if (active || isHovered) colors.pillFg else colors.muted,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        if (active && colors.isMatrix) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(5.dp)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.signalRed)
                                            )
                                        }
                                    }
                                }
                            }

                            if (!editMode || activeTab.isAppsDrawer) {
                                val fabBg = if (colors.isMatrix) colors.signalRed else colors.darkCard
                                val fabFg = if (colors.isMatrix) Color.White else colors.darkCardFg
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .shadow(12.dp, dockShape, clip = false)
                                        .clip(dockShape)
                                        .background(fabBg)
                                        .clickable {
                                            if (activeTab.isAppsDrawer) showSettingsSheet = true
                                            else if (editMode) viewModel.toggleEditMode(false)
                                            else showAddSheet = true
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when {
                                            activeTab.isAppsDrawer -> Icons.Rounded.Tune
                                            editMode -> Icons.Rounded.Check
                                            else -> Icons.Rounded.Add
                                        },
                                        contentDescription = "추가 및 편집",
                                        tint = fabFg,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.companionEnabled && !activeTab.isAppsDrawer) {
                val voiceReady = remember(state.voiceSettings, voiceKeyVersion, voiceProviderStatuses) {
                    viewModel.isVoiceDoubleTapReady()
                }
                val occludableIds = remember(state.blocks) {
                    state.blocks
                        .filter { it.type == BlockType.PINNED_APPS || it.type == BlockType.APP_FOLDER }
                        .map { it.id }
                        .toSet()
                }
                LauncherCompanionLayer(
                    enabled = state.companionEnabled,
                    interactive = state.companionInteractive,
                    character = state.companionCharacter,
                    activeCharacters = state.activeCompanionCharacters(),
                    outfit = state.companionOutfit,
                    heightDp = state.companionHeightDp,
                    catHeightDp = state.companionCatHeightDp,
                    customName = state.companionCustomName,
                    activityLevel = state.companionActivityLevel,
                    reducedMotion = state.companionReducedMotion,
                    debugOverlay = state.companionDebugOverlay,
                    excludedBlockIds = state.companionExcludedBlockIds.toSet(),
                    occludableBlockIds = occludableIds,
                    foldMode = foldMode,
                    activeTabId = activeTab.id,
                    isEditing = editMode,
                    isPageScrolling = pagerState.isScrollInProgress,
                    cardCornerRadiusDp = colors.cardRadius.value,
                    statusBarTopPx = statusBarTopPx,
                    dockTopOffsetDp = if (foldMode == FoldMode.MAIN) 22f else 84f,
                    measuredDockTopYPx = if (foldMode == FoldMode.MAIN) null else measuredDockTopYPx,
                    widgetBoundsByTab = widgetBoundsByTab,
                    passivePointerEvent = passivePointerEvent,
                    demoTriggerNonce = demoTriggerTick,
                    voiceUi = voiceUi,
                    voiceDoubleTapEnabled = voiceReady,
                    onVoiceDoubleTap = { viewModel.toggleVoiceConversation() },
                    onVoiceDoubleTapFor = { ch -> viewModel.toggleVoiceConversation(ch) },
                    onVoiceToggleMute = { viewModel.toggleVoiceMute() },
                    onVoiceStop = { viewModel.stopVoiceConversation("manual_stop") },
                    onApproveCalendarMutation = { viewModel.approvePendingCalendarMutation() },
                    onRejectCalendarMutation = { viewModel.rejectPendingCalendarMutation() },
                    onDismissNearbyPlacesPopup = { viewModel.dismissNearbyPlacesPopup() }
                )
            }

            if (updateUi.latestRelease != null &&
                !updateUi.bannerDismissed &&
                !editMode &&
                (updateUi.phase == com.personal.foldbento.data.AppUpdatePhase.AVAILABLE ||
                    updateUi.phase == com.personal.foldbento.data.AppUpdatePhase.DOWNLOADING ||
                    updateUi.phase == com.personal.foldbento.data.AppUpdatePhase.READY_TO_INSTALL ||
                    updateUi.phase == com.personal.foldbento.data.AppUpdatePhase.NEEDS_INSTALL_PERMISSION)
            ) {
                val rel = updateUi.latestRelease!!
                val isDownloading = updateUi.phase == com.personal.foldbento.data.AppUpdatePhase.DOWNLOADING
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = with(LocalDensity.current) { statusBarTopPx.toDp() } + 8.dp, start = 16.dp, end = 16.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.darkCard)
                        .border(1.2.dp, colors.accent, RoundedCornerShape(999.dp))
                        .clickable(enabled = !isDownloading) { viewModel.downloadAndInstallAppUpdate() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isDownloading) {
                            "${rel.tagName} 다운로드 ${(updateUi.downloadProgress * 100f).toInt()}%"
                        } else {
                            "새 버전 ${rel.tagName} 출시 · 탭하여 업데이트"
                        },
                        color = colors.darkCardFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (!isDownloading) {
                        Text(
                            text = "✕",
                            color = colors.darkCardFg.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable { viewModel.dismissUpdateBanner() }
                                .padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            // v4.0: AI 대화 종료 후 원탭 액션 카드 (+ 할일 / + 메모 / 닫기)
            val postChatAction = voiceUi.pendingPostChatAction
            if (postChatAction != null &&
                !editMode &&
                !activeTab.isAppsDrawer &&
                !voiceUi.sessionState.isActive
            ) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = with(LocalDensity.current) { statusBarTopPx.toDp() } +
                                if (updateUi.latestRelease != null && !updateUi.bannerDismissed) 52.dp else 8.dp,
                            start = 14.dp,
                            end = 14.dp
                        ),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.darkCard.copy(alpha = 0.96f),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, colors.accent.copy(alpha = 0.75f)),
                    shadowElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "AI 대화 기록 · ${postChatAction.summaryText}",
                                color = colors.darkCardFg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.accent)
                                    .clickable { viewModel.savePostChatAsTodo() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "+ 할일",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = androidx.compose.ui.graphics.Color.White
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.darkCardFg.copy(alpha = 0.14f))
                                    .clickable { viewModel.savePostChatAsMemo() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "+ 메모",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.darkCardFg
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.dismissPostChatAction() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "닫기",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.darkCardFg.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    } // normal home

    openedFolderId?.let { folderId ->
        val folder = state.blocks.firstOrNull { it.id == folderId }
        if (folder != null) {
            FolderPopupDialog(
                folder = folder,
                appsByPackage = appsByPackage,
                onLaunchApp = { pkg ->
                    viewModel.recordRecentApp(pkg)
                    viewModel.appsRepo.launchApp(pkg)
                },
                onReorderApps = { reordered -> viewModel.updateBlock(folder.id) { it.copy(appPackages = reordered) } },
                onEditFolder = { openedFolderId = null; editingBlockId = folder.id },
                onDismiss = { openedFolderId = null }
            )
        } else openedFolderId = null
    }

    if (showAddSheet) {
        AddBlockBottomSheet(
            foldMode = foldMode,
            tabTitle = activeTab.title,
            editMode = editMode,
            onToggleEditMode = { viewModel.toggleEditMode() },
            onOpenSettings = { showSettingsSheet = true },
            onAddMatrixMonthCalendar = { mirror ->
                viewModel.addBlock(
                    foldMode = foldMode,
                    tabId = activeTab.id,
                    type = BlockType.CALENDAR_CARD,
                    calendarDisplayStyle = com.personal.foldbento.model.CalendarDisplayStyle.MONTH_GRID,
                    mirrorToOtherFold = mirror
                )
            },
            onAddLargeCalendar = { mirror ->
                viewModel.addBlock(
                    foldMode = foldMode,
                    tabId = activeTab.id,
                    type = BlockType.CALENDAR_CARD,
                    calendarDisplayStyle = com.personal.foldbento.model.CalendarDisplayStyle.LARGE_SCHEDULE,
                    mirrorToOtherFold = mirror
                )
            },
            onSelectBlockType = { type, mirror ->
                if (type == BlockType.SYSTEM_WIDGET) {
                    showWidgetPicker = true
                } else {
                    val created = viewModel.addBlock(
                        foldMode = foldMode,
                        tabId = activeTab.id,
                        type = type,
                        mirrorToOtherFold = mirror
                    )
                    if (type in listOf(
                            BlockType.APP_FOLDER, BlockType.PINNED_APPS,
                            BlockType.CUSTOM_TITLE, BlockType.WEATHER_CARD,
                            BlockType.DDAY_CARD, BlockType.MEMO_CARD,
                            BlockType.HABIT_TRACKER, BlockType.WEB_SHORTCUT,
                            BlockType.CLIPBOARD_SNIPPETS,
                            BlockType.PROJECT_TRACKER, BlockType.UP_NEXT_TIMELINE,
                            BlockType.METRIC_COUNTER
                        )
                    ) {
                        editingBlockId = created.id
                    }
                }
            },
            onDismiss = { showAddSheet = false }
        )
    }

    if (showWidgetPicker) {
        val widgets = remember { viewModel.widgetHostManager.getInstalledWidgets() }
        WidgetPickerDialog(
            widgets = widgets,
            onPick = { info -> showWidgetPicker = false; onStartWidgetPick(info, foldMode, activeTab.id) },
            onDismiss = { showWidgetPicker = false }
        )
    }

    editingBlockId?.let { blkId ->
        val block = state.blocks.firstOrNull { it.id == blkId }
        if (block != null) {
            BlockEditorBottomSheet(
                block = block,
                tabs = tabs,
                installedApps = installedApps,
                suggestedTodoApps = suggestedTodoApps,
                hasLocationPermission = hasLocationPermission,
                isCompanionExcluded = block.id in state.companionExcludedBlockIds,
                onPickPhotos = onPickPhotosForBlock,
                onRequestMediaPermission = onRequestMediaPermission,
                onRequestLocationPermission = onRequestLocationPermission,
                onRefreshWeather = { city -> viewModel.refreshWeatherForCity(city) },
                onRefreshCurrentLocation = { viewModel.refreshCurrentLocationWeather(force = true) },
                onUpdateBlock = { updated -> viewModel.updateBlock(updated.id) { updated } },
                onToggleCompanionExcluded = { viewModel.toggleCompanionExcludedBlock(block.id) },
                onDuplicateBlock = { viewModel.duplicateBlock(block.id) },
                onMoveBlockToTab = { targetTabId -> viewModel.moveBlockToTab(block.id, targetTabId) },
                voiceSettings = state.voiceSettings,
                voicePreview = voicePreview,
                onPreviewVoice = viewModel::previewVoice,
                onStopPreview = viewModel::stopVoicePreview,
                onDismiss = { editingBlockId = null }
            )
        } else editingBlockId = null
    }

    if (showSettingsSheet) {
        val voiceSummary = remember(state.voiceSettings, voiceProviderStatuses, voiceKeyVersion) {
            if (!state.voiceSettings.enabled) {
                "꺼짐 (기본값 · 선택 기능)"
            } else {
                val p = state.voiceSettings.provider
                val st = voiceProviderStatuses[p] ?: com.personal.foldbento.voice.VoiceConnectionStatus.UNREGISTERED
                val cal = if (state.voiceSettings.scheduleReadEnabled) " · 일정 읽기 ON" else ""
                "${p.displayName} (${st.labelKr})$cal"
            }
        }
        SettingsBottomSheet(
            styleMode = state.styleMode,
            matrixBackground = state.matrixBackground,
            themePreset = state.themePreset,
            darkModeOption = state.darkMode,
            cardSurfaceStyle = state.cardSurfaceStyle,
            cardSpacingMode = state.cardSpacingMode,
            wallpaperPath = state.wallpaperPath,
            wallpaperBlurDp = state.wallpaperBlurDp,
            wallpaperDimAlpha = state.wallpaperDimAlpha,
            companionEnabled = state.companionEnabled,
            companionInteractive = state.companionInteractive,
            companionCharacter = state.companionCharacter,
            companionCharacters = state.activeCompanionCharacters(),
            companionOutfit = state.companionOutfit,
            companionHeightDp = state.companionHeightDp,
            companionCatHeightDp = state.companionCatHeightDp,
            companionCustomName = state.companionCustomName,
            companionActivityLevel = state.companionActivityLevel,
            companionReducedMotion = state.companionReducedMotion,
            companionDebugOverlay = state.companionDebugOverlay,
            hiddenAppCount = state.hiddenPackages.size,
            globalAppBoxStyle = state.globalAppBoxStyle,
            foldMode = foldMode,
            activeTabId = activeTab.id,
            tabs = tabs,
            onSelectStyleMode = { viewModel.setStyleMode(it) },
            onSelectMatrixBg = { viewModel.setMatrixBackground(it) },
            onSelectTheme = { viewModel.setThemePreset(it) },
            onSelectDarkMode = { viewModel.setDarkMode(it) },
            onSelectCardSurfaceStyle = { viewModel.setCardSurfaceStyle(it) },
            onSelectCardSpacingMode = { viewModel.setCardSpacingMode(it) },
            onPickWallpaper = onPickWallpaper,
            onClearWallpaper = { viewModel.clearWallpaper() },
            onSelectWallpaperBlur = { viewModel.setWallpaperBlur(it) },
            onSelectWallpaperDim = { viewModel.setWallpaperDim(it) },
            onToggleCompanionEnabled = { viewModel.setCompanionEnabled(it) },
            onToggleCompanionInteractive = { viewModel.setCompanionInteractive(it) },
            onSelectCompanionCharacter = { viewModel.toggleCompanionCharacter(it) },
            onToggleAllCompanionCharacters = { viewModel.toggleAllCompanionCharacters() },
            onSelectCompanionOutfit = { viewModel.setCompanionOutfit(it) },
            onSelectCompanionHeightDp = { viewModel.setCompanionHeightDp(it) },
            onSelectCompanionCatHeightDp = { viewModel.setCompanionCatHeightDp(it) },
            onUpdateCompanionCustomName = { viewModel.setCompanionCustomName(it) },
            onSelectCompanionActivityLevel = { viewModel.setCompanionActivityLevel(it) },
            onToggleCompanionReducedMotion = { viewModel.setCompanionReducedMotion(it) },
            onToggleCompanionDebugOverlay = { viewModel.setCompanionDebugOverlay(it) },
            onPlayCompanionDemo = { demoTriggerTick++ },
            voiceAiEnabled = state.voiceSettings.enabled,
            voiceAiStatusLabel = voiceSummary,
            onOpenVoiceSettings = {
                viewModel.clearVoiceVerifyFeedback()
                showVoiceSettingsSheet = true
            },
            onUnhideAllApps = { viewModel.unhideAllApps() },
            onSelectGlobalAppBoxStyle = { viewModel.setGlobalAppBoxStyle(it) },
            onAddTab = { title, icon -> viewModel.addCustomTab(title, icon) },
            onDeleteTab = { viewModel.deleteTab(it) },
            onCopyLayoutToOtherFold = { viewModel.copyTabLayoutToOtherFold(foldMode, activeTab.id) },
            onResetAulumuDefault = { viewModel.resetToAulumuDefault() },
            onExportBackup = { showBackupSave = true },
            onImportBackup = onImportBackup,
            onOpenHomeSettings = onOpenHomeSettings,
            onOpenSimpleMode = {
                showSettingsSheet = false
                viewModel.toggleEditMode(false)
                pickingSimple = true
            },
            dockSwipeMode = state.dockSwipeMode,
            onToggleDockSwipeMode = { viewModel.setDockSwipeMode(it) },
            appUpdateUi = updateUi,
            onCheckAppUpdate = { viewModel.checkForAppUpdate(silent = false) },
            onDownloadInstallUpdate = { viewModel.downloadAndInstallAppUpdate() },
            monochromeAppIcons = state.monochromeAppIcons,
            onToggleMonochromeAppIcons = { viewModel.setMonochromeAppIcons(it) },
            layoutPresets = state.layoutPresets,
            onSaveLayoutPreset = { slotId, defaultName -> viewModel.saveLayoutPreset(slotId, defaultName) },
            onLoadLayoutPreset = { slotId -> viewModel.loadLayoutPreset(slotId) },
            autoTimeRoutineEnabled = state.autoTimeRoutineEnabled,
            autoMorningTabId = state.autoMorningTabId,
            autoEveningTabId = state.autoEveningTabId,
            onUpdateAutoTimeRoutine = { enabled, morningTab, eveningTab ->
                viewModel.updateAutoTimeRoutine(enabled, morningTab, eveningTab)
            },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showBackupSave) {
        com.personal.foldbento.ui.BackupSaveDialog(
            onSave = { showBackupSave = false; onExportBackup(it) },
            onDismiss = { showBackupSave = false }
        )
    }
    lockedFile?.let { file ->
        com.personal.foldbento.ui.BackupUnlockDialog(file.busy, file.wrong, viewModel::unlockBackup, viewModel::closeLockedBackup)
    }

    if (showVoiceSettingsSheet) {
        val localModelImportProgress by viewModel.localModelImportProgress.collectAsState()
        com.personal.foldbento.voice.VoiceSettingsBottomSheet(
            settings = state.voiceSettings,
            companionEnabled = state.companionEnabled,
            providerStatuses = voiceProviderStatuses,
            hasKeyForProvider = { viewModel.hasVoiceKey(it) },
            isKeyPersistedForProvider = { viewModel.isVoiceKeyPersisted(it) },
            keyVersion = voiceKeyVersion,
            hasMicPermission = hasMicPermission,
            hasCalendarPermission = hasCalendarPermission,
            visibleCalendars = visibleCalendars,
            verifyFeedback = voiceVerifyFeedback,
            memoryCount = voiceMemoryCount,
            memoryEntries = voiceMemoryEntries,
            localModelImportProgress = localModelImportProgress,
            onUpdateSettings = { viewModel.updateVoiceSettings(it) },
            onSaveApiKey = { provider, key -> viewModel.saveVoiceApiKey(provider, key) },
            onDeleteApiKey = { provider -> viewModel.deleteVoiceApiKey(provider) },
            onVerifyConnection = { provider, draft -> viewModel.verifyVoiceConnection(provider, draft) },
            onPickLocalModelFile = onPickLocalModelFile,
            onDeleteLocalModel = { viewModel.deleteLocalModel() },
            onRequestMicPermission = onRequestMicPermission,
            onRequestCalendarPermission = onRequestCalendarPermission,
            onRefreshCalendars = { viewModel.refreshVisibleDeviceCalendars() },
            onClearConversationMemory = { viewModel.clearVoiceConversationMemory() },
            onToggleMemoryPin = { viewModel.toggleVoiceMemoryPin(it) },
            onDeleteMemoryEntry = { viewModel.deleteVoiceMemoryEntry(it) },
            onTestSpeaker = { viewModel.testVoiceSpeaker() },
            voicePreview = voicePreview,
            onPreviewVoice = viewModel::previewVoice,
            onStopPreview = viewModel::stopVoicePreview,
            onEnableCompanion = { viewModel.setCompanionEnabled(true) },
            onDismiss = { showVoiceSettingsSheet = false }
        )
    }
}
