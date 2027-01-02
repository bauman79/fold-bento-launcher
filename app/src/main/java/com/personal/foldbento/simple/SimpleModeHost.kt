package com.personal.foldbento.simple

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.personal.foldbento.data.AppUpdatePhase
import com.personal.foldbento.data.AppUpdateUiState
import com.personal.foldbento.data.WeatherSnapshot
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.CalendarEventItem
import com.personal.foldbento.model.CalendarSource
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.InstalledApp
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.ui.LauncherViewModel
import com.personal.foldbento.voice.AvatarCharacter
import com.personal.foldbento.voice.MoriCameraUi
import com.personal.foldbento.voice.avatarName
import com.personal.foldbento.voice.MoriVoiceWidgetCard
import com.personal.foldbento.voice.VoiceUiSnapshot
import dev.mori.b4.MoriTurn
import kotlinx.coroutines.delay
import java.time.LocalDate

/** Connects the simple screens to the launcher's data and actions. */
@Composable
internal fun SimpleModeHost(
    viewModel: LauncherViewModel,
    foldMode: FoldMode,
    state: LauncherState,
    installedApps: List<InstalledApp>,
    upcomingEvents: Map<LocalDate, List<CalendarEventItem>>,
    hasCalendarPermission: Boolean,
    weatherMap: Map<String, WeatherSnapshot>,
    voiceUi: VoiceUiSnapshot,
    activeTurn: MoriTurn?,
    speaker: AvatarCharacter?,
    isMicCapturing: Boolean,
    camera: MoriCameraUi,
    updateUi: AppUpdateUiState,
    homeActive: Boolean,
    settingsOpen: Boolean,
    homePresses: Int,
    /** Goes up when the style picker is asked for from the settings. */
    pickerAsks: Int,
    onRequestCalendarPermission: () -> Unit,
    onPullDown: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onPickerClosed: () -> Unit
) {
    val context = LocalContext.current
    val settings = state.simpleMode
    val now = rememberMinute()
    val battery = rememberBatteryLevel()
    val playing by viewModel.mediaControlHelper.isPlayingFlow.collectAsState()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.mediaControlHelper.syncPlayingState()
                delay(2500L)
            }
        }
    }
    val musicApp = remember(installedApps) {
        val pkg = viewModel.mediaControlHelper.detectDefaultMusicPackage(installedApps.map { it.packageName }.toSet())
        installedApps.firstOrNull { it.packageName == pkg }
    }
    val schedule = remember(upcomingEvents, now) { simpleSchedule(upcomingEvents, now) }
    val ui = SimpleUi(
        now = now,
        schedule = schedule,
        calendarReady = hasCalendarPermission,
        weather = weatherMap[remember(state.blocks, weatherMap) { viewModel.simpleWeatherKey() }],
        battery = battery,
        playing = playing,
        musicApp = musicApp?.label
    )

    var page by remember { mutableStateOf(if (settings.enabled) SimplePage.HOME else SimplePage.PICKER) }
    val currentPage by rememberUpdatedState(page)
    fun go(next: SimplePage) {
        if (currentPage == SimplePage.MORI && next != SimplePage.MORI) viewModel.stopVoiceConversation("simple_talk_closed")
        page = next
        if (next == SimplePage.HOME && !settings.enabled) onPickerClosed()
    }
    val pressesAtOpen = remember { homePresses }
    LaunchedEffect(homePresses) { if (homePresses != pressesAtOpen && page != SimplePage.HOME) go(SimplePage.HOME) }
    val asksAtOpen = remember { pickerAsks }
    LaunchedEffect(pickerAsks) { if (pickerAsks != asksAtOpen) go(SimplePage.PICKER) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (page != SimplePage.HOME) go(SimplePage.HOME) }

    fun launch(app: InstalledApp) {
        viewModel.recordRecentApp(app.packageName)
        viewModel.appsRepo.launchApp(app.packageName, app.activityName)
    }
    fun failed(name: String) = viewModel.showToast("$name 앱을 찾지 못했어요")
    fun toggleTalk() = viewModel.toggleMoriVoiceConversation(null) { message ->
        viewModel.showToast(message)
        go(SimplePage.HOME)
        onOpenVoiceSettings()
    }

    val actions = SimpleActions(
        drawer = { go(SimplePage.DRAWER) },
        phone = { if (!openDialer(context)) failed("전화") },
        message = { if (!openMessages(context)) failed("메시지") },
        camera = { if (!openCamera(context)) failed("카메라") },
        mori = { go(SimplePage.MORI) },
        friend = state.blocks.firstOrNull { it.type == BlockType.MORI_VOICE_CARD }?.avatarName ?: AvatarCharacter.MORI.defaultName,
        calendar = {
            if (!hasCalendarPermission) onRequestCalendarPermission()
            else {
                val block = state.blocks.firstOrNull { it.type == BlockType.CALENDAR_CARD }
                val opened = viewModel.appsRepo.openCalendarApp(
                    block?.calendarSource ?: CalendarSource.DEFAULT, block?.customCalendarPackage.orEmpty()
                )
                if (!opened) failed("캘린더")
            }
        },
        playPause = { viewModel.mediaControlHelper.playPause() },
        nextTrack = { viewModel.mediaControlHelper.next() },
        openMusic = { musicApp?.let(::launch) ?: failed("음악") }
    )

    val release = updateUi.latestRelease
    val updateLabel = when {
        release == null -> null
        updateUi.phase == AppUpdatePhase.DOWNLOADING -> "${release.tagName} 받는 중 ${(updateUi.downloadProgress * 100).toInt()}%"
        updateUi.phase == AppUpdatePhase.AVAILABLE || updateUi.phase == AppUpdatePhase.READY_TO_INSTALL ||
            updateUi.phase == AppUpdatePhase.NEEDS_INSTALL_PERMISSION -> "새 버전 ${release.tagName} 설치"
        else -> null
    }

    SimpleModeScreen(
        settings = settings,
        page = page,
        covered = settingsOpen,
        onPage = ::go,
        foldMode = foldMode,
        ui = ui,
        actions = actions,
        apps = installedApps,
        hiddenPackages = state.hiddenPackages,
        updateLabel = updateLabel,
        onUpdate = { if (updateUi.phase != AppUpdatePhase.DOWNLOADING) viewModel.downloadAndInstallAppUpdate() },
        onLaunchApp = ::launch,
        onAppInfo = { viewModel.appsRepo.openAppInfo(it.packageName) },
        onChoose = {
            viewModel.setSimpleMode(it)
            page = SimplePage.HOME
            onPickerClosed()
        },
        onLeave = {
            viewModel.setSimpleMode(settings.copy(enabled = false))
            onPickerClosed()
        },
        onPullDown = onPullDown
    ) { palette ->
        val block = remember(state.blocks) {
            state.blocks.firstOrNull { it.type == BlockType.MORI_VOICE_CARD }
                ?: DashboardBlock(id = "simple_mori", foldMode = foldMode, tabId = "", type = BlockType.MORI_VOICE_CARD)
        }
        LaunchedEffect(Unit) { if (!voiceUi.sessionState.isActive) toggleTalk() }
        SimpleTalkPage(
            p = palette,
            name = block.avatarName,
            statusText = voiceUi.errorText.ifBlank {
                voiceUi.subtitleText.ifBlank {
                    if (voiceUi.sessionState.isActive) voiceUi.sessionState.labelKr else "얼굴을 누르면 다시 이야기할 수 있어요"
                }
            },
            pending = voiceUi.pendingCalendarMutation,
            places = voiceUi.nearbyPlacesPopup,
            onApprove = { viewModel.approvePendingCalendarMutation() },
            onReject = { viewModel.rejectPendingCalendarMutation() },
            onDismissPlaces = { viewModel.dismissNearbyPlacesPopup() },
            onClose = { go(SimplePage.HOME) }
        ) {
            MoriVoiceWidgetCard(
                block = block,
                colors = LocalBentoColors.current,
                editMode = false,
                isHomeActive = homeActive,
                globalReducedMotion = state.companionReducedMotion,
                voiceUi = voiceUi,
                activeMoriTurn = activeTurn,
                isAudioRecordCapturing = isMicCapturing,
                speaker = speaker,
                speakerElsewhere = true,
                onToggleVoice = { toggleTalk() },
                onStopVoice = { viewModel.stopVoiceConversation("mori_manual_stop") },
                onMorningBriefing = { viewModel.speakMorningBriefingNow(block.moriCharacter) },
                camera = camera,
                onLongPressEdit = {}
            )
        }
    }
}
