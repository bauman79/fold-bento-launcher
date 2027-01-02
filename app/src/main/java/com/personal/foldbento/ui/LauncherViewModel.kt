package com.personal.foldbento.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.foldbento.voice.AvatarCharacter
import com.personal.foldbento.voice.avatarName
import com.personal.foldbento.voice.characterForNewWidget
import com.personal.foldbento.voice.dressed
import com.personal.foldbento.voice.restoreLayout
import com.personal.foldbento.voice.MEMO_PLACEHOLDER
import com.personal.foldbento.voice.MusicSearch
import com.personal.foldbento.voice.TodoEdit
import com.personal.foldbento.voice.VoiceNotice
import com.personal.foldbento.voice.WidgetCommands
import com.personal.foldbento.voice.WidgetEdit
import com.personal.foldbento.voice.SharedCard
import com.personal.foldbento.voice.SharedContent
import com.personal.foldbento.voice.SharedItem
import com.personal.foldbento.voice.SharedKind
import com.personal.foldbento.voice.SharedReadException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import com.personal.foldbento.voice.AvatarProfile
import com.personal.foldbento.voice.avatarProfile
import com.personal.foldbento.voice.withAvatarProfile
import com.personal.foldbento.voice.withAvatarUpdate
import com.personal.foldbento.data.CalendarReader
import com.personal.foldbento.data.GalleryManager
import com.personal.foldbento.data.InstalledAppsRepository
import com.personal.foldbento.data.LauncherRepository
import com.personal.foldbento.data.MediaControlHelper
import com.personal.foldbento.data.WeatherRepository
import com.personal.foldbento.data.WeatherSnapshot
import com.personal.foldbento.model.AppBoxStyle
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.CalendarDisplayStyle
import com.personal.foldbento.model.CalendarEventItem
import com.personal.foldbento.model.CalendarSource
import com.personal.foldbento.model.CardSpacingMode
import com.personal.foldbento.model.CardStyle
import com.personal.foldbento.model.CardSurfaceStyle
import com.personal.foldbento.model.DarkModeOption
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.DashboardTab
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.canDeleteTab
import com.personal.foldbento.model.on
import com.personal.foldbento.model.other
import com.personal.foldbento.model.screenName
import com.personal.foldbento.model.withLayoutOf
import com.personal.foldbento.model.withTabOn
import com.personal.foldbento.model.withoutTab
import com.personal.foldbento.model.FolderLayoutStyle
import com.personal.foldbento.model.InstalledApp
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.model.MatrixBackground
import com.personal.foldbento.model.PhotoMode
import com.personal.foldbento.model.StyleMode
import com.personal.foldbento.model.TabIconKey
import com.personal.foldbento.model.ThemePreset
import com.personal.foldbento.model.TitleLayoutStyle
import com.personal.foldbento.model.TodoItem
import com.personal.foldbento.model.TodoSource
import com.personal.foldbento.widget.WidgetHostManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    val appsRepo = InstalledAppsRepository(application)
    val calendarReader = CalendarReader(application)
    val galleryManager = GalleryManager(application)
    val mediaControlHelper = MediaControlHelper(application)
    val weatherRepo = WeatherRepository()
    val launcherRepo = LauncherRepository(application)
    val widgetHostManager = WidgetHostManager(application)

    // Voice AI Companion, Weather Grounding, 30-Day Local Memory & Read-Only Schedule Query
    val voiceKeyVault = com.personal.foldbento.voice.SecureApiKeyVault(application)
    val scheduleDataSource = com.personal.foldbento.voice.AndroidCalendarDataSource(application)
    val scheduleQueryEngine = com.personal.foldbento.voice.ScheduleQueryEngine(scheduleDataSource)
    val weatherDataSource = com.personal.foldbento.voice.OpenMeteoWeatherDataSource(application, weatherRepo)
    val weatherQueryEngine = com.personal.foldbento.voice.WeatherQueryEngine(weatherDataSource)
    val nearbyPlaceQueryEngine = com.personal.foldbento.voice.NearbyPlaceQueryEngine(application, weatherRepo)
    val deviceControlEngine = com.personal.foldbento.voice.DeviceControlEngine(
        context = application,
        host = object : com.personal.foldbento.voice.DeviceControlHost {
            override fun addTodoItem(text: String): String {
                val item = com.personal.foldbento.model.TodoItem(id = UUID.randomUUID().toString(), title = text.trim())
                applyVoiceEdit(WidgetEdit(todos = listOf(TodoEdit(null, item))), "할일 추가")
                return text
            }

            override fun completeTodoItem(query: String): String? {
                val target = _state.value.todos.firstOrNull { !it.done && it.title.contains(query, ignoreCase = true) }
                    ?: return null
                applyVoiceEdit(WidgetEdit(todos = listOf(TodoEdit(target, target.copy(done = true)))), "할일 완료")
                return target.title
            }

            override fun setDarkMode(mode: String): String {
                val opt = when {
                    mode.contains("dark") || mode.contains("다크") || mode.contains("어둡") -> DarkModeOption.DARK
                    mode.contains("light") || mode.contains("라이트") || mode.contains("밝") -> DarkModeOption.LIGHT
                    else -> DarkModeOption.SYSTEM
                }
                setDarkMode(opt)
                return when (opt) {
                    DarkModeOption.DARK -> "다크"
                    DarkModeOption.LIGHT -> "라이트"
                    DarkModeOption.SYSTEM -> "시스템"
                }
            }

            override fun switchTabByName(query: String): String? {
                val tabs = _state.value.tabs.on(shownFold)
                val byIdx = query.toIntOrNull()?.let { idx -> tabs.getOrNull(idx - 1) }
                val matched = byIdx
                    ?: tabs.firstOrNull { it.title.equals(query, ignoreCase = true) || it.id.equals(query, ignoreCase = true) }
                    ?: tabs.firstOrNull { it.title.contains(query, ignoreCase = true) }
                    ?: return null
                selectTab(matched.id)
                return matched.title
            }

            override fun launchAppByName(query: String): String? {
                val apps = _installedApps.value
                val matched = com.personal.foldbento.data.KoreanSearchUtil.findBestApp(apps, query)
                    ?: return null
                appsRepo.launchApp(matched.packageName, matched.activityName)
                return matched.label
            }

            override fun updateWidget(args: org.json.JSONObject): String = updateWidgetByVoice(args)

            override fun localWidgetCommand(utterance: String) = WidgetCommands.localPhrase(utterance, _state.value.blocks)

            override fun musicApp(name: String): Pair<String, String>? {
                val apps = _installedApps.value
                if (name.isNotBlank()) return com.personal.foldbento.data.KoreanSearchUtil.findBestApp(apps, name)?.let { it.packageName to it.label }
                val installed = apps.associateBy { it.packageName }
                val chosen = _state.value.blocks.filter { it.type == BlockType.MEDIA_PLAYER }.map { it.mediaAppPackage }
                return (chosen + MusicSearch.SPOTIFY + mediaControlHelper.detectDefaultMusicPackage(installed.keys))
                    .firstNotNullOfOrNull { installed[it] }?.let { it.packageName to it.label }
            }

            override fun onMusicRequested(packageName: String, appLabel: String, query: String) {
                _voiceNotice.value = VoiceNotice(noticeSeq.incrementAndGet(), VoiceNotice.Kind.MUSIC, query, listOf(packageName, appLabel))
            }

            override fun buildDailyBriefingPayload(): org.json.JSONObject {
                val pendingTodos = _state.value.todos.filter { !it.done }
                val todayEvents = _calendarEvents.value
                val weather = _weatherMap.value.values.firstOrNull()
                val timeFmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                val zone = java.time.ZoneId.systemDefault()
                val eventSummaries = todayEvents.take(5).map { ev ->
                    val tLabel = if (ev.allDay) "종일" else java.time.Instant.ofEpochMilli(ev.startMillis).atZone(zone).format(timeFmt)
                    "$tLabel ${ev.title}".trim()
                }
                return org.json.JSONObject()
                    .put("status", "ok")
                    .put("pending_todo_count", pendingTodos.size)
                    .put("pending_todos", org.json.JSONArray(pendingTodos.take(5).map { it.title }))
                    .put("today_event_count", todayEvents.size)
                    .put("today_events", org.json.JSONArray(eventSummaries))
                    .put(
                        "weather",
                        if (weather != null) "${weather.cityName} ${weather.tempC}°C ${weather.conditionKr}"
                        else "날씨 정보 없음"
                    )
            }
        }
    )
    val conversationMemoryStore = com.personal.foldbento.voice.LocalFileConversationMemoryStore(application)
    val localLlmRunner = com.personal.foldbento.voice.UnifiedLocalLlmRunner(application)
    val localSpeechRecognizer = com.personal.foldbento.voice.AndroidKoreanSpeechRecognizer(application)
    val voiceAudioEngine = com.personal.foldbento.voice.AndroidVoiceAudioEngine(application)
    private val lookCamera = com.personal.foldbento.voice.CameraXLookCamera(application)

    val voiceSessionController = com.personal.foldbento.voice.VoiceSessionController(
        keyStore = voiceKeyVault,
        scheduleEngine = scheduleQueryEngine,
        audioEngine = voiceAudioEngine,
        scope = viewModelScope,
        weatherEngine = weatherQueryEngine,
        nearbyPlaceEngine = nearbyPlaceQueryEngine,
        deviceControlEngine = deviceControlEngine,
        localLlmRunner = localLlmRunner,
        localSpeechRecognizer = localSpeechRecognizer,
        memoryStore = conversationMemoryStore,
        sharedLook = { lookAgain(it) },
        lookCamera = lookCamera,
        phoneStatus = com.personal.foldbento.voice.AndroidPhoneStatusReader(application) { _state.value.voiceSettings }
    )

    private val voicePreviewer = com.personal.foldbento.voice.VoicePreviewer(
        voiceAudioEngine, java.io.File(application.cacheDir, "voice_preview"), viewModelScope
    )
    val voicePreview: StateFlow<com.personal.foldbento.voice.VoicePreviewUi> = voicePreviewer.ui

    private val _localModelImportProgress = MutableStateFlow<Float?>(null)
    val localModelImportProgress: StateFlow<Float?> = _localModelImportProgress.asStateFlow()

    /** Without the sound level, which changes 25 times a second and would redraw the whole home screen. */
    val voiceUiState: StateFlow<com.personal.foldbento.voice.VoiceUiSnapshot> = voiceSessionController.uiState
        .map { it.copy(amplitude = 0f) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.personal.foldbento.voice.VoiceUiSnapshot())
    val voiceLevel: StateFlow<Float> = voiceSessionController.uiState
        .map { it.amplitude }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0f)
    val voiceProviderStatuses: StateFlow<Map<com.personal.foldbento.voice.VoiceProvider, com.personal.foldbento.voice.VoiceConnectionStatus>> =
        voiceSessionController.providerStatuses
    val voiceMemoryCount: StateFlow<Int> = voiceSessionController.memoryCount

    private val _hasRecordAudioPermission = MutableStateFlow(voiceAudioEngine.hasRecordPermission())
    val hasRecordAudioPermission: StateFlow<Boolean> = _hasRecordAudioPermission.asStateFlow()

    private val _visibleDeviceCalendars = MutableStateFlow<List<com.personal.foldbento.voice.DeviceCalendarInfo>>(emptyList())
    val visibleDeviceCalendars: StateFlow<List<com.personal.foldbento.voice.DeviceCalendarInfo>> = _visibleDeviceCalendars.asStateFlow()

    private val _voiceVerifyFeedback = MutableStateFlow<String?>(null)
    val voiceVerifyFeedback: StateFlow<String?> = _voiceVerifyFeedback.asStateFlow()

    private val _voiceKeyVersion = MutableStateFlow(0)
    val voiceKeyVersion: StateFlow<Int> = _voiceKeyVersion.asStateFlow()

    private val initialSavedState: LauncherState? = launcherRepo.loadSavedStateSync()
    private val _state = MutableStateFlow(initialSavedState ?: LauncherState())
    val state: StateFlow<LauncherState> = _state.asStateFlow()

    private val stateLock = Any()

    private class VoiceStep(val edits: List<WidgetEdit>, val notes: List<String>, val at: Long)

    private val voiceSteps = ArrayDeque<VoiceStep>()
    private var pendingDelete: org.json.JSONObject? = null
    private val noticeSeq = java.util.concurrent.atomic.AtomicLong()
    private val _voiceNotice = MutableStateFlow<VoiceNotice?>(null)
    val voiceNotice: StateFlow<VoiceNotice?> = _voiceNotice.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialSavedState?.tabs?.firstOrNull()?.id ?: "home")
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _editMode = MutableStateFlow(false)
    val editMode: StateFlow<Boolean> = _editMode.asStateFlow()

    /** The screen in use, for commands that name a tab without saying which screen. */
    private var shownFold = FoldMode.COVER

    fun onFoldShown(foldMode: FoldMode) {
        shownFold = foldMode
    }

    /** [tabs] is set only when the step changed the tabs, so undoing another step leaves them alone. */
    private class UndoStep(val blocks: List<DashboardBlock>, val contentToo: Boolean, val tabs: List<DashboardTab>?)

    private val undoStack = ArrayDeque<UndoStep>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _calendarEvents = MutableStateFlow<List<CalendarEventItem>>(emptyList())
    val calendarEvents: StateFlow<List<CalendarEventItem>> = _calendarEvents.asStateFlow()

    private val _upcomingCalendarEvents = MutableStateFlow<Map<LocalDate, List<CalendarEventItem>>>(emptyMap())
    val upcomingCalendarEvents: StateFlow<Map<LocalDate, List<CalendarEventItem>>> = _upcomingCalendarEvents.asStateFlow()

    private val _hasCalendarPermission = MutableStateFlow(calendarReader.hasCalendarPermission())
    val hasCalendarPermission: StateFlow<Boolean> = _hasCalendarPermission.asStateFlow()

    data class PhoneAccess(val steps: Boolean, val music: Boolean)
    private val _phoneAccess = MutableStateFlow(PhoneAccess(steps = false, music = false))
    val phoneAccess: StateFlow<PhoneAccess> = _phoneAccess.asStateFlow()

    private val _hasMediaPermission = MutableStateFlow(galleryManager.hasMediaImagesPermission())
    val hasMediaPermission: StateFlow<Boolean> = _hasMediaPermission.asStateFlow()

    private val _hasLocationPermission = MutableStateFlow(weatherRepo.hasLocationPermission(application))
    val hasLocationPermission: StateFlow<Boolean> = _hasLocationPermission.asStateFlow()

    private val _deviceRandomPhotos = MutableStateFlow<Map<String, Uri?>>(emptyMap())
    val deviceRandomPhotos: StateFlow<Map<String, Uri?>> = _deviceRandomPhotos.asStateFlow()

    private val _pickedPhotoIndices = MutableStateFlow<Map<String, Int>>(emptyMap())
    val pickedPhotoIndices: StateFlow<Map<String, Int>> = _pickedPhotoIndices.asStateFlow()

    private val _weatherMap = MutableStateFlow<Map<String, WeatherSnapshot>>(emptyMap())
    val weatherMap: StateFlow<Map<String, WeatherSnapshot>> = _weatherMap.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val appUpdater = com.personal.foldbento.data.GitHubAppUpdater(application)
    private val _updateUiState = MutableStateFlow(
        com.personal.foldbento.data.AppUpdateUiState(
            currentVersionName = appUpdater.getCurrentVersionName()
        )
    )
    val updateUiState: StateFlow<com.personal.foldbento.data.AppUpdateUiState> = _updateUiState.asStateFlow()
    private var updateJob: kotlinx.coroutines.Job? = null

    init {
        initialize()
    }

    private fun initialize() {
        if (launcherRepo.recoveredFromBackup) showToast("저장 파일이 손상되어 이전 저장본으로 되돌렸습니다")
        viewModelScope.launch {
            // 1. Refresh lightweight data immediately while saved dashboard is already rendered!
            refreshCalendarEvents()
            refreshAllRandomGalleryBlocks()
            refreshAllWeatherBlocks()

            // 2. Load installed apps asynchronously (never blocks dashboard rendering!)
            val apps = appsRepo.loadInstalledApps()
            _installedApps.value = apps

            // 3. Only run full migration/starter-layout generation if needed
            if (initialSavedState == null || initialSavedState.version < 4) {
                val loaded = launcherRepo.loadState(apps, appsRepo, mediaControlHelper, weatherRepo)
                _state.value = loaded
                if (loaded.tabs.none { it.id == _activeTabId.value }) {
                    _activeTabId.value = loaded.tabs.first().id
                }
                refreshAllWeatherBlocks()
            }

            kotlinx.coroutines.delay(4000L)
            checkForAppUpdate(silent = true)
        }
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        if (_updateUiState.value.phase == com.personal.foldbento.data.AppUpdatePhase.DOWNLOADING) return
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            val currentVer = appUpdater.getCurrentVersionName()
            if (!silent) {
                _updateUiState.value = _updateUiState.value.copy(
                    currentVersionName = currentVer,
                    phase = com.personal.foldbento.data.AppUpdatePhase.CHECKING,
                    message = "GitHub 최신 버전 확인 중..."
                )
            }
            val result = appUpdater.fetchLatestRelease()
            result.onSuccess { release ->
                val isNewer = com.personal.foldbento.data.GitHubReleaseParser.isNewerVersion(release.tagName, currentVer)
                if (isNewer) {
                    _updateUiState.value = _updateUiState.value.copy(
                        currentVersionName = currentVer,
                        phase = com.personal.foldbento.data.AppUpdatePhase.AVAILABLE,
                        latestRelease = release,
                        message = "새 버전 ${release.tagName} 출시됨 (현재 v$currentVer)",
                        bannerDismissed = false
                    )
                } else {
                    _updateUiState.value = _updateUiState.value.copy(
                        currentVersionName = currentVer,
                        phase = if (silent) com.personal.foldbento.data.AppUpdatePhase.IDLE else com.personal.foldbento.data.AppUpdatePhase.UP_TO_DATE,
                        latestRelease = release,
                        message = if (silent) "" else "현재 최신 버전입니다 (v$currentVer)"
                    )
                }
            }.onFailure { err ->
                if (!silent) {
                    _updateUiState.value = _updateUiState.value.copy(
                        currentVersionName = currentVer,
                        phase = com.personal.foldbento.data.AppUpdatePhase.ERROR,
                        message = err.message ?: "업데이트 확인 실패"
                    )
                }
            }
        }
    }

    fun downloadAndInstallAppUpdate() {
        val release = _updateUiState.value.latestRelease
        if (release == null) {
            checkForAppUpdate(silent = false)
            return
        }
        val cachedApk = appUpdater.updateApkFile()
        if (_updateUiState.value.phase == com.personal.foldbento.data.AppUpdatePhase.READY_TO_INSTALL ||
            _updateUiState.value.phase == com.personal.foldbento.data.AppUpdatePhase.NEEDS_INSTALL_PERMISSION
        ) {
            if (cachedApk.exists()) {
                triggerApkInstall(cachedApk, release)
                return
            }
        }
        if (_updateUiState.value.phase == com.personal.foldbento.data.AppUpdatePhase.DOWNLOADING) return

        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            _updateUiState.value = _updateUiState.value.copy(
                phase = com.personal.foldbento.data.AppUpdatePhase.DOWNLOADING,
                downloadProgress = 0f,
                downloadedBytes = 0L,
                totalBytes = release.apkSizeBytes,
                message = "${release.tagName} 다운로드 중..."
            )
            val result = appUpdater.downloadApk(release) { progress, downloaded, total ->
                val pct = (progress * 100f).toInt().coerceIn(0, 100)
                _updateUiState.value = _updateUiState.value.copy(
                    phase = com.personal.foldbento.data.AppUpdatePhase.DOWNLOADING,
                    downloadProgress = progress,
                    downloadedBytes = downloaded,
                    totalBytes = total,
                    message = "${release.tagName} 다운로드 중... $pct%"
                )
            }
            result.onSuccess { file ->
                triggerApkInstall(file, release)
            }.onFailure { err ->
                _updateUiState.value = _updateUiState.value.copy(
                    phase = com.personal.foldbento.data.AppUpdatePhase.ERROR,
                    message = err.message ?: "APK 다운로드 실패"
                )
            }
        }
    }

    private fun triggerApkInstall(file: java.io.File, release: com.personal.foldbento.data.GitHubReleaseInfo) {
        if (!appUpdater.canRequestPackageInstalls()) {
            _updateUiState.value = _updateUiState.value.copy(
                phase = com.personal.foldbento.data.AppUpdatePhase.NEEDS_INSTALL_PERMISSION,
                downloadProgress = 1f,
                message = "이 출처(Fold Bento) 설치 허용 후 '지금 설치'를 눌러주세요"
            )
            appUpdater.openInstallPermissionSettings()
            return
        }
        val launched = appUpdater.launchApkInstaller(file)
        _updateUiState.value = _updateUiState.value.copy(
            phase = if (launched) com.personal.foldbento.data.AppUpdatePhase.READY_TO_INSTALL else com.personal.foldbento.data.AppUpdatePhase.ERROR,
            downloadProgress = 1f,
            message = if (launched) "${release.tagName} 설치 창을 열었습니다" else "설치 화면을 열지 못했습니다"
        )
    }

    fun dismissUpdateBanner() {
        _updateUiState.value = _updateUiState.value.copy(bannerDismissed = true)
    }

    /** Puts the first layout back. To-dos, memories, AI settings, saved layouts and the look stay; it can be undone. */
    fun resetLayout() {
        viewModelScope.launch {
            val fresh = launcherRepo.createInitialAulumuState(_installedApps.value, appsRepo, mediaControlHelper, weatherRepo)
            stopVoiceConversation("layout_reset")
            pushUndoSnapshot(contentToo = true, tabsToo = true)
            updateState { it.withLayoutOf(fresh) }
            _activeTabId.value = _state.value.tabs.on(shownFold).first().id
            refreshAllRandomGalleryBlocks()
            refreshAllWeatherBlocks()
            showToast("처음 배치로 되돌렸습니다")
        }
    }

    fun reloadInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = appsRepo.loadInstalledApps()
        }
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun selectTab(tabId: String) {
        _activeTabId.value = tabId
    }

    fun toggleEditMode(enabled: Boolean? = null) {
        val next = enabled ?: !_editMode.value
        _editMode.value = next
        if (next) voiceSessionController.stopSession("edit_mode")
    }

    fun setStyleMode(mode: StyleMode) {
        updateState { it.copy(styleMode = mode) }
    }

    fun setMatrixBackground(bg: MatrixBackground) {
        updateState { it.copy(matrixBackground = bg) }
    }

    fun setThemePreset(preset: ThemePreset) {
        updateState { it.copy(themePreset = preset) }
    }

    fun setSimpleMode(settings: com.personal.foldbento.model.SimpleModeSettings) {
        val wasOn = _state.value.simpleMode.enabled
        updateState { it.copy(simpleMode = settings) }
        if (settings.enabled && !wasOn) refreshAllWeatherBlocks()
    }

    /** Weather shown in simple mode: the place of the first weather widget, else here, else Seoul. */
    fun simpleWeatherKey(): String {
        val block = _state.value.blocks.let { all -> all.firstOrNull { it.type == BlockType.WEATHER_CARD } ?: all.firstOrNull { it.type == BlockType.SCENERY_CARD } }
        val here = WeatherRepository.CURRENT_LOCATION_KEY
        return when {
            block != null && !block.weatherUseCurrentLocation -> block.weatherKey
            weatherRepo.hasLocationPermission(getApplication()) -> here
            else -> "서울"
        }
    }

    fun setDarkMode(option: DarkModeOption) {
        updateState { it.copy(darkMode = option) }
    }

    fun setCardSurfaceStyle(style: CardSurfaceStyle) {
        updateState { it.copy(cardSurfaceStyle = style) }
    }

    fun setCardSpacingMode(mode: CardSpacingMode) {
        updateState { it.copy(cardSpacingMode = mode) }
    }

    fun importWallpaper(uri: Uri) {
        viewModelScope.launch {
            val path = galleryManager.importWallpaper(uri)
            if (!path.isNullOrBlank()) {
                updateState { it.copy(wallpaperPath = path) }
                showToast("배경화면을 적용했습니다")
            } else {
                showToast("배경화면 불러오기에 실패했습니다")
            }
        }
    }

    fun clearWallpaper() {
        galleryManager.clearWallpaper()
        updateState { it.copy(wallpaperPath = "") }
        showToast("기본 배경으로 복원했습니다")
    }

    fun setWallpaperBlur(blurDp: Int) {
        updateState { it.copy(wallpaperBlurDp = blurDp.coerceIn(0, 24)) }
    }

    fun setWallpaperDim(alpha: Float) {
        updateState { it.copy(wallpaperDimAlpha = alpha.coerceIn(0f, 0.7f)) }
    }

    fun setCompanionEnabled(enabled: Boolean) {
        if (!enabled) voiceSessionController.stopSession("companion_disabled")
        updateState { it.copy(companionEnabled = enabled) }
    }

    fun setCompanionInteractive(interactive: Boolean) {
        updateState { it.copy(companionInteractive = interactive) }
    }

    fun setCompanionCharacter(character: com.personal.foldbento.model.CompanionCharacter) {
        toggleCompanionCharacter(character)
    }

    fun toggleCompanionCharacter(character: com.personal.foldbento.model.CompanionCharacter) {
        updateState { st ->
            val current = st.activeCompanionCharacters()
            val next = if (character in current) {
                if (current.size > 1) current - character else current
            } else {
                current + character
            }
            val primary = if (character in next) character else next.first()
            st.copy(
                companionCharacter = primary,
                companionCharacters = next
            )
        }
    }

    fun toggleAllCompanionCharacters() {
        updateState { st ->
            val current = st.activeCompanionCharacters()
            val all = com.personal.foldbento.model.CompanionCharacter.entries.toList()
            val next = if (current.size >= all.size) listOf(st.companionCharacter) else all
            st.copy(
                companionCharacter = next.first(),
                companionCharacters = next
            )
        }
    }

    fun setCompanionOutfit(outfit: com.personal.foldbento.model.CompanionOutfit) {
        updateState { it.copy(companionOutfit = outfit) }
    }

    fun setCompanionHeightDp(heightDp: Float) {
        updateState { it.copy(companionHeightDp = heightDp.coerceIn(56f, 112f)) }
    }

    fun setCompanionCatHeightDp(heightDp: Float) {
        updateState { it.copy(companionCatHeightDp = heightDp.coerceIn(48f, 100f)) }
    }

    fun setCompanionCustomName(name: String) {
        updateState { it.copy(companionCustomName = name.take(16)) }
    }

    fun setCompanionActivityLevel(level: Float) {
        updateState { it.copy(companionActivityLevel = level.coerceIn(0.10f, 0.80f)) }
    }

    fun setCompanionReducedMotion(reduced: Boolean) {
        updateState { it.copy(companionReducedMotion = reduced) }
    }

    fun setCompanionDebugOverlay(debug: Boolean) {
        updateState { it.copy(companionDebugOverlay = debug) }
    }

    fun toggleCompanionExcludedBlock(blockId: String) {
        updateState { st ->
            val next = if (blockId in st.companionExcludedBlockIds) {
                st.companionExcludedBlockIds - blockId
            } else {
                st.companionExcludedBlockIds + blockId
            }
            st.copy(companionExcludedBlockIds = next)
        }
    }

    fun recordRecentApp(packageName: String) {
        if (packageName.isBlank()) return
        updateState { st ->
            val updated = (listOf(packageName) + st.recentPackages.filterNot { it == packageName }).take(8)
            st.copy(recentPackages = updated)
        }
    }

    fun toggleHideApp(packageName: String) {
        updateState { st ->
            val hidden = if (packageName in st.hiddenPackages) {
                st.hiddenPackages - packageName
            } else {
                st.hiddenPackages + packageName
            }
            st.copy(hiddenPackages = hidden)
        }
    }

    fun unhideAllApps() {
        updateState { it.copy(hiddenPackages = emptyList()) }
        showToast("숨긴 앱을 모두 복원했습니다")
    }

    fun setGlobalAppBoxStyle(style: AppBoxStyle) {
        updateState { st ->
            st.copy(
                globalAppBoxStyle = style,
                blocks = st.blocks.map { blk ->
                    if (blk.type == BlockType.PINNED_APPS || blk.type == BlockType.APP_FOLDER) {
                        blk.copy(appBoxStyle = style)
                    } else blk
                }
            )
        }
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        refreshCalendarEvents()
    }

    private fun phoneAccess() = PhoneAccess(
        steps = com.personal.foldbento.voice.AndroidPhoneStatusReader.mayReadSteps(getApplication()),
        music = com.personal.foldbento.voice.AndroidPhoneStatusReader.maySeeMusic(getApplication())
    )

    /** Both are given outside this app, so they are read again whenever it comes back. */
    fun refreshPhoneAccess() {
        _phoneAccess.value = phoneAccess()
    }

    fun onPermissionsUpdated() {
        refreshPhoneAccess()
        _hasCalendarPermission.value = calendarReader.hasCalendarPermission()
        _hasMediaPermission.value = galleryManager.hasMediaImagesPermission()
        _hasLocationPermission.value = weatherRepo.hasLocationPermission(getApplication())
        _hasRecordAudioPermission.value = voiceAudioEngine.hasRecordPermission()
        refreshCalendarEvents()
        if (_state.value.voiceSettings.scheduleReadEnabled && _hasCalendarPermission.value) {
            refreshVisibleDeviceCalendars()
        }
        refreshAllRandomGalleryBlocks()
        refreshAllWeatherBlocks(forceCurrentLocation = true)
    }

    fun refreshCalendarEvents() {
        viewModelScope.launch {
            _hasCalendarPermission.value = calendarReader.hasCalendarPermission()
            _calendarEvents.value = calendarReader.loadEventsForDate(_selectedDate.value)
            val baseDate = minOf(LocalDate.now(), _selectedDate.value)
            _upcomingCalendarEvents.value = calendarReader.loadUpcomingEvents(baseDate, days = 16)
        }
    }

    fun refreshWeatherForCity(city: String) {
        if (city == WeatherRepository.CURRENT_LOCATION_KEY) {
            refreshCurrentLocationWeather(force = true)
            return
        }
        val clean = city.trim().ifBlank { "서울" }
        viewModelScope.launch {
            val snap = weatherRepo.fetchWeather(clean)
            _weatherMap.update { it + (clean to snap) }
        }
    }

    fun refreshCurrentLocationWeather(force: Boolean = false) {
        viewModelScope.launch {
            _hasLocationPermission.value = weatherRepo.hasLocationPermission(getApplication())
            if (!_hasLocationPermission.value) return@launch
            val snap = weatherRepo.fetchWeatherForCurrentLocation(getApplication(), forceRefresh = force)
            _weatherMap.update { it + (WeatherRepository.CURRENT_LOCATION_KEY to snap) }
        }
    }

    fun refreshAllWeatherBlocks(forceCurrentLocation: Boolean = false) {
        val weatherBlocks = _state.value.blocks.filter { it.type == BlockType.WEATHER_CARD || it.type == BlockType.SCENERY_CARD }
        if (weatherBlocks.any { it.weatherUseCurrentLocation }) {
            refreshCurrentLocationWeather(force = forceCurrentLocation)
        }
        val cities = weatherBlocks
            .filterNot { it.weatherUseCurrentLocation }
            .map { it.weatherKey }
            .distinct()
        cities.forEach { refreshWeatherForCity(it) }
        if (_state.value.simpleMode.enabled) {
            val key = simpleWeatherKey()
            if (key == WeatherRepository.CURRENT_LOCATION_KEY) {
                if (weatherBlocks.none { it.weatherUseCurrentLocation }) refreshCurrentLocationWeather()
            } else if (key !in cities) {
                refreshWeatherForCity(key)
            }
        }
    }

    private fun refreshAllRandomGalleryBlocks() {
        viewModelScope.launch {
            if (!galleryManager.hasMediaImagesPermission()) return@launch
            val photoBlocks = _state.value.blocks.filter {
                it.type == BlockType.PHOTO_GALLERY && it.photoMode == PhotoMode.DEVICE_RANDOM
            }
            photoBlocks.forEach { block ->
                if (_deviceRandomPhotos.value[block.id] == null) {
                    val uri = galleryManager.pickRandomDevicePhotoUri()
                    _deviceRandomPhotos.update { it + (block.id to uri) }
                }
            }
        }
    }

    fun shuffleGalleryBlock(blockId: String) {
        val block = _state.value.blocks.firstOrNull { it.id == blockId } ?: return
        if (block.photoMode == PhotoMode.DEVICE_RANDOM) {
            viewModelScope.launch {
                val uri = galleryManager.pickRandomDevicePhotoUri()
                _deviceRandomPhotos.update { it + (blockId to uri) }
            }
        } else if (block.pickedImagePaths.size > 1) {
            val current = _pickedPhotoIndices.value[blockId] ?: 0
            val next = (current + 1) % block.pickedImagePaths.size
            _pickedPhotoIndices.update { it + (blockId to next) }
        }
    }

    fun importPickedImages(blockId: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val paths = galleryManager.importPickedImages(uris)
            if (paths.isNotEmpty()) {
                updateBlock(blockId) { blk ->
                    blk.copy(
                        photoMode = PhotoMode.PICKED,
                        pickedImagePaths = paths
                    )
                }
                _pickedPhotoIndices.update { it + (blockId to 0) }
                showToast("사진 ${paths.size}장을 갤러리 카드에 저장했습니다")
            }
        }
    }

    fun addBlock(
        foldMode: FoldMode,
        tabId: String,
        type: BlockType,
        appWidgetId: Int = -1,
        widgetLabel: String = "",
        calendarDisplayStyle: CalendarDisplayStyle = CalendarDisplayStyle.COMPACT_WEEK,
        mirrorToOtherFold: Boolean = false
    ): DashboardBlock {
        pushUndoSnapshot()
        val created = createBlockInstance(foldMode, tabId, type, appWidgetId, widgetLabel, calendarDisplayStyle)
        val extraMirror = if (mirrorToOtherFold && type != BlockType.SYSTEM_WIDGET) {
            val otherFold = foldMode.other
            val otherCol = if (otherFold == FoldMode.MAIN) {
                val cur = _state.value.blocks.filter { it.foldMode == otherFold && it.tabId == tabId }
                if (cur.count { it.column == 1 } < cur.count { it.column == 0 }) 1 else 0
            } else 0
            val otherOrder = (_state.value.blocks
                .filter { it.foldMode == otherFold && it.tabId == tabId && it.column == otherCol }
                .maxOfOrNull { it.order } ?: -1) + 1
            created.copy(
                id = UUID.randomUUID().toString(),
                foldMode = otherFold,
                column = otherCol,
                order = otherOrder
            )
        } else null

        updateState {
            val base = if (extraMirror != null) it.withTabOn(tabId, extraMirror.foldMode) else it
            base.copy(blocks = it.blocks + listOfNotNull(created, extraMirror))
        }
        if (type == BlockType.PHOTO_GALLERY) shuffleGalleryBlock(created.id)
        if (type == BlockType.WEATHER_CARD || type == BlockType.SCENERY_CARD) refreshWeatherForCity(created.weatherKey)
        return created
    }

    private fun createBlockInstance(
        foldMode: FoldMode,
        tabId: String,
        type: BlockType,
        appWidgetId: Int = -1,
        widgetLabel: String = "",
        calendarDisplayStyle: CalendarDisplayStyle = CalendarDisplayStyle.COMPACT_WEEK
    ): DashboardBlock {
        val currentInTab = _state.value.blocks.filter { it.foldMode == foldMode && it.tabId == tabId }
        val targetCol = if (foldMode == FoldMode.MAIN) {
            val leftCount = currentInTab.count { it.column == 0 }
            val rightCount = currentInTab.count { it.column == 1 }
            if (rightCount < leftCount) 1 else 0
        } else 0
        val nextOrder = (currentInTab.filter { it.column == targetCol }.maxOfOrNull { it.order } ?: -1) + 1
        val pkgSet = _installedApps.value.map { it.packageName }.toSet()
        val boxStyle = _state.value.globalAppBoxStyle

        return when (type) {
            BlockType.CUSTOM_TITLE -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "BAUMAN",
                subtitle = "직접 수정할 수 있는 타이틀 카드",
                cardStyle = CardStyle.LIGHT,
                titleLayout = TitleLayoutStyle.POSTER
            )
            BlockType.CLOCK_DATE -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "BAUMAN // BOARD-01",
                subtitle = "SYS NOMINAL",
                use24Hour = true
            )
            BlockType.WEATHER_CARD -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 1,
                type = type,
                title = "WTH // SEOUL",
                weatherCity = "서울",
                weatherAppPackage = weatherRepo.detectDefaultWeatherPackage(pkgSet)
            )
            BlockType.SCENERY_CARD -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                weatherCity = "서울",
                weatherAppPackage = weatherRepo.detectDefaultWeatherPackage(pkgSet),
                heightDp = 340
            )
            BlockType.MEDIA_PLAYER -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "MEDIA // DECK",
                mediaAppPackage = mediaControlHelper.detectDefaultMusicPackage(pkgSet)
            )
            BlockType.PINNED_APPS -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "QUICK LAUNCH",
                appPackages = appsRepo.detectSuggestedHomePackages(_installedApps.value),
                appBoxStyle = boxStyle
            )
            BlockType.APP_FOLDER -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 1,
                type = type,
                title = "새 그룹 폴더",
                appPackages = _installedApps.value.take(4).map { it.packageName },
                appBoxStyle = boxStyle,
                folderLayoutStyle = FolderLayoutStyle.COMPACT_2X2,
                largeFolderIcons = true
            )
            BlockType.CALENDAR_CARD -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = when (calendarDisplayStyle) {
                    CalendarDisplayStyle.LARGE_SCHEDULE -> "오늘의 일정을\n확인하세요"
                    CalendarDisplayStyle.MONTH_GRID -> "월간 달력"
                    CalendarDisplayStyle.COMPACT_WEEK -> "달력"
                },
                calendarSource = CalendarSource.DEFAULT,
                calendarDisplayStyle = calendarDisplayStyle
            )
            BlockType.TODO_CARD -> {
                val hasDefaultTodo = _state.value.blocks.any { it.type == BlockType.TODO_CARD && it.todoListId == "default" }
                DashboardBlock(
                    id = UUID.randomUUID().toString(),
                    foldMode = foldMode,
                    tabId = tabId,
                    column = targetCol,
                    order = nextOrder,
                    widthSpan = 2,
                    type = type,
                    title = "할 일",
                    todoSource = TodoSource.BUILTIN,
                    todoListId = if (hasDefaultTodo) "list_${UUID.randomUUID().toString().take(6)}" else "default"
                )
            }
            BlockType.MEMO_CARD -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 1,
                type = type,
                title = "QUICK MEMO",
                memoText = MEMO_PLACEHOLDER
            )
            BlockType.DDAY_CARD -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 1,
                type = type,
                title = "목표 D-DAY",
                ddayTargetIso = LocalDate.now().plusDays(14).toString()
            )
            BlockType.PHOTO_GALLERY -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "CAM-01 // GALLERY",
                photoMode = PhotoMode.DEVICE_RANDOM,
                photoCaption = "오늘의 한 장",
                heightDp = 175
            )
            BlockType.FOCUS_TIMER -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "CHRONO // 25M",
                subtitle = "DEEP FOCUS SESSION",
                cardStyle = CardStyle.DARK
            )
            BlockType.THEME_SWITCH -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 1,
                type = type,
                title = "테마 스위치"
            )
            BlockType.SYSTEM_WIDGET -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = widgetLabel.ifBlank { "외부 위젯" },
                appWidgetId = appWidgetId,
                widgetLabel = widgetLabel,
                heightDp = 220
            )
            BlockType.QUICK_SEARCH -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "QUICK SEARCH"
            )
            BlockType.HABIT_TRACKER -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "운동",
                subtitle = "HABIT // DOT MATRIX"
            )
            BlockType.DEVICE_STATS -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 1,
                type = type,
                title = "SYS // TELEMETRY"
            )
            BlockType.WEB_SHORTCUT -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 1,
                type = type,
                title = "LEENDER",
                subtitle = "웹앱 · 바로가기",
                shortcutUrl = "https://plan.leender.app/"
            )
            BlockType.PROJECT_TRACKER -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "개인 프로젝트",
                subtitle = "PROJECT",
                cardStyle = CardStyle.DARK,
                projectDueLabel = "이번 주",
                projectSteps = listOf(
                    com.personal.foldbento.model.ProjectStep(UUID.randomUUID().toString(), "기획 및 아이디어 정리", done = true),
                    com.personal.foldbento.model.ProjectStep(UUID.randomUUID().toString(), "핵심 시안 완성", done = false),
                    com.personal.foldbento.model.ProjectStep(UUID.randomUUID().toString(), "최종 점검 및 마무리", done = false)
                )
            )
            BlockType.UP_NEXT_TIMELINE -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 1,
                type = type,
                title = "다음 일정",
                subtitle = "UP NEXT",
                cardStyle = CardStyle.DARK,
                calendarSource = CalendarSource.DEFAULT,
                upNextDisplayStyle = com.personal.foldbento.model.UpNextDisplayStyle.COUNTDOWN_CARD
            )
            BlockType.METRIC_COUNTER -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 1,
                type = type,
                title = "오늘의 목표",
                subtitle = "DAILY METRIC",
                metricDisplayStyle = com.personal.foldbento.model.MetricDisplayStyle.SEMI_ARC,
                metricValue = 650,
                metricTarget = 1000,
                metricStep = 50,
                metricUnit = "kcal"
            )
            BlockType.MORI_VOICE_CARD -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 1,
                type = type,
                title = "모리 · 음성 대화",
                subtitle = "MORI B4",
                moriMouthStrength = 1.0f,
                moriReducedMotion = false
            ).let { _state.value.blocks.dressed(it, _state.value.blocks.characterForNewWidget(foldMode)) }
            BlockType.CLIPBOARD_SNIPPETS -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "자주 쓰는 문구 · 복사",
                subtitle = "1-TAP COPY",
                clipboardSnippets = listOf(
                    com.personal.foldbento.model.ClipboardSnippetItem(
                        id = UUID.randomUUID().toString(),
                        label = "이메일",
                        value = "example@gmail.com",
                        masked = false
                    ),
                    com.personal.foldbento.model.ClipboardSnippetItem(
                        id = UUID.randomUUID().toString(),
                        label = "계좌번호 (예시)",
                        value = "110-123-456789",
                        masked = true
                    )
                )
            )
            BlockType.MARKET_TICKER -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "환율 · 시세",
                subtitle = "FX / BTC",
                marketSymbols = listOf("USD/KRW", "JPY100/KRW", "EUR/KRW", "BTC/USD")
            )
            BlockType.VOICE_MEMO_CARD -> DashboardBlock(
                id = UUID.randomUUID().toString(),
                foldMode = foldMode,
                tabId = tabId,
                column = targetCol,
                order = nextOrder,
                widthSpan = 2,
                type = type,
                title = "음성 즉시 메모",
                subtitle = "VOICE MEMO"
            )
        }
    }

    fun toggleNextProjectStep(blockId: String) {
        updateBlock(blockId) { blk ->
            val nextIdx = blk.projectSteps.indexOfFirst { !it.done }
            if (nextIdx >= 0) {
                blk.copy(
                    projectSteps = blk.projectSteps.mapIndexed { idx, step ->
                        if (idx == nextIdx) step.copy(done = true) else step
                    }
                )
            } else {
                blk
            }
        }
    }

    fun adjustMetricValue(blockId: String, delta: Int) {
        updateBlock(blockId) { blk ->
            val nextVal = (blk.metricValue + delta).coerceAtLeast(0)
            blk.copy(metricValue = nextVal)
        }
    }

    private fun updateWidgetByVoice(args: org.json.JSONObject, confirmed: Boolean = false): String = synchronized(stateLock) {
        if (args.optString("action") == WidgetCommands.UNDO) {
            val undone = undoVoiceChange() ?: return """{"status":"error","message":"되돌릴 것이 없습니다."}"""
            return org.json.JSONObject().put("status", "ok").put("message", "되돌렸습니다: $undone").toString()
        }
        val st = _state.value
        val out = WidgetCommands.run(args, st.blocks, st.todos, shownFold, confirmed = confirmed)
        if (out.needsConfirm) {
            pendingDelete = args
            _voiceNotice.value = VoiceNotice(
                noticeSeq.incrementAndGet(), VoiceNotice.Kind.CONFIRM_DELETE, out.note, out.lost,
                out.edit?.blocks.orEmpty().map { it.first.id }.toSet()
            )
        } else if (out.edit != null) applyVoiceEdit(out.edit, out.note)
        return out.toJson()
    }

    /** Changes made in one breath share one line on screen and go back together. */
    private fun applyVoiceEdit(edit: WidgetEdit, note: String) = synchronized(stateLock) {
        updateState { it.copy(blocks = WidgetCommands.apply(edit, it.blocks), todos = WidgetCommands.applyTodos(edit, it.todos)) }
        val now = android.os.SystemClock.elapsedRealtime()
        val last = voiceSteps.lastOrNull()?.takeIf { now - it.at < 3_000L && _voiceNotice.value?.kind == VoiceNotice.Kind.CHANGED }
        if (last != null) voiceSteps.removeLast()
        val step = VoiceStep(last?.edits.orEmpty() + edit, last?.notes.orEmpty() + note, now)
        voiceSteps.addLast(step)
        while (voiceSteps.size > 10) voiceSteps.removeFirst()
        // A question about deleting stays until it is answered.
        if (_voiceNotice.value?.kind != VoiceNotice.Kind.CONFIRM_DELETE) _voiceNotice.value = VoiceNotice(
            noticeSeq.incrementAndGet(), VoiceNotice.Kind.CHANGED, step.notes.distinct().joinToString(" · "),
            blockIds = step.edits.flatMap { e -> e.blocks.map { it.first.id } }.toSet()
        )
    }

    /** Returns what was taken back, or null when nothing was changed by voice in the last ten minutes. */
    fun undoVoiceChange(): String? = synchronized(stateLock) {
        val step = voiceSteps.removeLastOrNull()?.takeIf { android.os.SystemClock.elapsedRealtime() - it.at < 600_000L } ?: return null
        updateState { st ->
            step.edits.asReversed().fold(st) { s, e -> s.copy(blocks = WidgetCommands.undo(e, s.blocks), todos = WidgetCommands.undoTodos(e, s.todos)) }
        }
        if (_voiceNotice.value?.kind == VoiceNotice.Kind.CHANGED) _voiceNotice.value = null
        step.notes.distinct().joinToString(", ")
    }

    fun confirmVoiceDelete() {
        val args = synchronized(stateLock) { pendingDelete.also { pendingDelete = null; _voiceNotice.value = null } } ?: return
        updateWidgetByVoice(args, confirmed = true)
    }

    fun dismissVoiceNotice(id: Long) = synchronized(stateLock) {
        if (_voiceNotice.value?.id == id) {
            _voiceNotice.value = null
            pendingDelete = null
        }
    }

    fun openMusicSearch(packageName: String, query: String) {
        runCatching { getApplication<Application>().startActivity(MusicSearch.searchIntent(packageName, query)) }
            .onFailure { appsRepo.launchApp(packageName) }
    }

    private fun pushUndoSnapshot(contentToo: Boolean = false, tabsToo: Boolean = false) {
        undoStack.addLast(UndoStep(_state.value.blocks, contentToo, _state.value.tabs.takeIf { tabsToo }))
        while (undoStack.size > 15) undoStack.removeFirst()
        _canUndo.value = undoStack.isNotEmpty()
    }

    fun undoLayoutChange() {
        val prev = undoStack.removeLastOrNull() ?: return
        _canUndo.value = undoStack.isNotEmpty()
        updateState {
            it.copy(
                blocks = if (prev.contentToo) prev.blocks else restoreLayout(prev.blocks, it.blocks),
                tabs = prev.tabs ?: it.tabs
            )
        }
        showToast("이전 배치로 되돌렸습니다")
    }

    fun updateBlock(blockId: String, transform: (DashboardBlock) -> DashboardBlock) {
        val before = _state.value.blocks.firstOrNull { it.id == blockId }
        updateState { st ->
            st.copy(blocks = st.blocks.firstOrNull { it.id == blockId }?.let { st.blocks.withAvatarUpdate(transform(it)) } ?: st.blocks)
        }
        val after = _state.value.blocks.firstOrNull { it.id == blockId }
        if (after?.moriCharacter != before?.moriCharacter && voiceOwnedByMori &&
            before?.moriCharacter == voiceSessionController.speaker.value
        ) {
            // The running talk still has the previous character's voice and words.
            voiceOwnedByMori = false
            voiceSessionController.stopSession("character_changed")
        }
    }

    fun setDockSwipeMode(enabled: Boolean) {
        updateState { it.copy(dockSwipeMode = enabled) }
    }

    fun toggleBlockCollapsed(blockId: String) {
        updateBlock(blockId) { it.copy(collapsed = !it.collapsed) }
    }

    fun toggleBlockWidthSpan(blockId: String) {
        pushUndoSnapshot()
        updateBlock(blockId) { blk ->
            val next = if (blk.type == BlockType.WEB_SHORTCUT) {
                when (blk.widthSpan) {
                    0 -> 1
                    1 -> 2
                    else -> 0
                }
            } else {
                if (blk.widthSpan == 1) 2 else 1
            }
            blk.copy(widthSpan = next)
        }
    }

    fun deleteBlock(blockId: String) {
        val target = _state.value.blocks.firstOrNull { it.id == blockId } ?: return
        pushUndoSnapshot()
        if (target.type == BlockType.SYSTEM_WIDGET && target.appWidgetId >= 0) {
            widgetHostManager.deleteWidgetId(target.appWidgetId)
        }
        if (target.type == BlockType.MORI_VOICE_CARD && voiceOwnedByMori) {
            stopVoiceConversation("mori_widget_deleted")
        }
        updateState { st ->
            st.copy(blocks = st.blocks.filterNot { it.id == blockId })
        }
    }

    fun duplicateBlock(blockId: String) {
        val target = _state.value.blocks.firstOrNull { it.id == blockId } ?: return
        if (target.type == BlockType.SYSTEM_WIDGET) {
            showToast("외부 안드로이드 위젯은 복제할 수 없습니다")
            return
        }
        pushUndoSnapshot()
        val nextOrder = (_state.value.blocks
            .filter { it.foldMode == target.foldMode && it.tabId == target.tabId && it.column == target.column }
            .maxOfOrNull { it.order } ?: -1) + 1
        val copy = target.copy(
            id = UUID.randomUUID().toString(),
            order = nextOrder
        )
        updateState { it.copy(blocks = it.blocks + copy) }
        showToast("위젯을 복제했습니다")
    }

    fun moveBlockToTab(blockId: String, targetTabId: String) {
        val target = _state.value.blocks.firstOrNull { it.id == blockId } ?: return
        if (target.tabId == targetTabId) return
        pushUndoSnapshot()
        val nextOrder = (_state.value.blocks
            .filter { it.foldMode == target.foldMode && it.tabId == targetTabId && it.column == 0 }
            .maxOfOrNull { it.order } ?: -1) + 1
        updateBlock(blockId) { it.copy(tabId = targetTabId, column = 0, order = nextOrder) }
        val tabName = _state.value.tabs.firstOrNull { it.id == targetTabId }?.title ?: "다른 탭"
        showToast("'$tabName' 탭으로 이동했습니다")
    }

    fun moveBlock(blockId: String, delta: Int) {
        val target = _state.value.blocks.firstOrNull { it.id == blockId } ?: return
        val siblings = _state.value.blocks
            .filter {
                it.foldMode == target.foldMode && it.tabId == target.tabId &&
                    (target.foldMode == FoldMode.COVER || it.column == target.column)
            }
            .sortedBy { it.order }
            .toMutableList()
        val idx = siblings.indexOfFirst { it.id == blockId }
        val newIdx = (idx + delta).coerceIn(0, siblings.lastIndex)
        if (idx == -1 || idx == newIdx) return
        pushUndoSnapshot()
        val moved = siblings.removeAt(idx)
        siblings.add(newIdx, moved)
        val reindexed = siblings.mapIndexed { i, b -> b.id to i }.toMap()
        updateState { st ->
            st.copy(blocks = st.blocks.map { b -> reindexed[b.id]?.let { b.copy(order = it) } ?: b })
        }
    }

    internal fun dropWidget(blockId: String, spot: DropSpot) {
        val next = _state.value.blocks.withWidgetDropped(blockId, spot)
        if (next == _state.value.blocks) return
        pushUndoSnapshot()
        updateState { it.copy(blocks = it.blocks.withWidgetDropped(blockId, spot)) }
    }

    fun swapBlockColumn(blockId: String) {
        val target = _state.value.blocks.firstOrNull { it.id == blockId } ?: return
        pushUndoSnapshot()
        val nextCol = if (target.column == 0) 1 else 0
        val nextOrder = (_state.value.blocks
            .filter { it.foldMode == target.foldMode && it.tabId == target.tabId && it.column == nextCol }
            .maxOfOrNull { it.order } ?: -1) + 1
        updateState { st ->
            st.copy(
                blocks = st.blocks.map {
                    if (it.id == blockId) it.copy(column = nextCol, order = nextOrder) else it
                }
            )
        }
    }

    fun adjustBlockHeight(blockId: String, deltaDp: Int) {
        updateBlock(blockId) { blk ->
            blk.copy(heightDp = (blk.heightDp + deltaDp).coerceIn(110, 520))
        }
    }

    fun setBlockHeightDp(blockId: String, newHeightDp: Int) {
        updateBlock(blockId) { blk ->
            blk.copy(heightDp = newHeightDp.coerceIn(110, 520))
        }
    }

    fun toggleHabitDate(blockId: String, dateIso: String = LocalDate.now().toString()) {
        updateBlock(blockId) { blk ->
            val current = blk.habitCompletedDates
            val next = if (dateIso in current) current - dateIso else (current + dateIso).takeLast(90)
            blk.copy(habitCompletedDates = next)
        }
    }

    fun pinAppToTab(packageName: String, foldMode: FoldMode) {
        val shown = _state.value.tabs.on(foldMode).filterNot { it.isAppsDrawer }
        val tabId = (shown.firstOrNull { it.id == "home" } ?: shown.firstOrNull())?.id ?: return
        val existingPinned = _state.value.blocks.firstOrNull {
            it.foldMode == foldMode && it.tabId == tabId && it.type == BlockType.PINNED_APPS
        }
        if (existingPinned != null) {
            if (packageName in existingPinned.appPackages) {
                showToast("이미 홈에 고정된 앱입니다")
                return
            }
            updateBlock(existingPinned.id) { it.copy(appPackages = it.appPackages + packageName) }
            showToast("홈 화면에 고정했습니다")
        } else {
            val created = addBlock(foldMode, tabId, BlockType.PINNED_APPS)
            updateBlock(created.id) { it.copy(appPackages = listOf(packageName)) }
            showToast("홈에 고정 앱 카드를 추가했습니다")
        }
    }

    /** Adds the tab to one screen only: the folded and unfolded screens each have their own tabs. */
    fun addCustomTab(title: String, iconKey: TabIconKey, foldMode: FoldMode) {
        val id = "tab_${UUID.randomUUID().toString().take(6)}"
        val newTab = DashboardTab(id = id, title = title.ifBlank { "보드" }, iconKey = iconKey, onlyOn = foldMode)
        updateState { st ->
            val appsIdx = st.tabs.indexOfFirst { it.isAppsDrawer }
            val updated = st.tabs.toMutableList()
            if (appsIdx >= 0) updated.add(appsIdx, newTab) else updated.add(newTab)
            st.copy(tabs = updated)
        }
        if (foldMode == shownFold) _activeTabId.value = id
        addBlock(foldMode, id, BlockType.CUSTOM_TITLE)
        showToast("${foldMode.screenName} 화면에 새 탭을 추가했습니다")
    }

    fun deleteTab(tabId: String, foldMode: FoldMode) {
        val before = _state.value
        if (!before.canDeleteTab(tabId, foldMode)) {
            showToast("기본 필수 탭은 삭제할 수 없습니다")
            return
        }
        pushUndoSnapshot(tabsToo = true)
        val removed = before.blocks.filter { it.tabId == tabId && it.foldMode == foldMode }
        removed.filter { it.type == BlockType.SYSTEM_WIDGET && it.appWidgetId >= 0 }
            .forEach { widgetHostManager.deleteWidgetId(it.appWidgetId) }
        if (removed.any { it.type == BlockType.MORI_VOICE_CARD } && voiceOwnedByMori) stopVoiceConversation("mori_widget_deleted")

        updateState { it.withoutTab(tabId, foldMode) }
        if (_activeTabId.value == tabId) {
            _activeTabId.value = _state.value.tabs.on(foldMode).first().id
        }
        showToast("${foldMode.screenName} 화면에서 탭을 지웠습니다")
    }

    fun copyTabLayoutToOtherFold(fromFold: FoldMode, tabId: String) {
        val toFold = fromFold.other
        val sourceBlocks = _state.value.blocks
            .filter { it.foldMode == fromFold && it.tabId == tabId && it.type != BlockType.SYSTEM_WIDGET }
            .sortedWith(compareBy({ it.column }, { it.order }))

        pushUndoSnapshot(tabsToo = true)
        val cloned = sourceBlocks.mapIndexed { idx, blk ->
            blk.copy(
                id = UUID.randomUUID().toString(),
                foldMode = toFold,
                column = if (toFold == FoldMode.MAIN) idx % 2 else 0,
                order = if (toFold == FoldMode.MAIN) idx / 2 else idx
            )
        }
        updateState { st ->
            val kept = st.blocks.filterNot {
                it.foldMode == toFold && it.tabId == tabId && it.type != BlockType.SYSTEM_WIDGET
            }
            st.withTabOn(tabId, toFold).copy(blocks = kept + cloned)
        }
        showToast("${toFold.screenName} 화면으로 복사했습니다")
    }

    fun addTodo(title: String, note: String = "", listId: String = "default") {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val item = TodoItem(
            id = UUID.randomUUID().toString(),
            title = clean,
            note = note.trim(),
            listId = listId
        )
        updateState { it.copy(todos = listOf(item) + it.todos) }
    }

    fun toggleTodo(id: String) {
        updateState { st ->
            st.copy(todos = st.todos.map { if (it.id == id) it.copy(done = !it.done) else it })
        }
    }

    fun updateTodo(id: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        updateState { st ->
            st.copy(todos = st.todos.map { if (it.id == id) it.copy(title = clean) else it })
        }
    }

    fun deleteTodo(id: String) {
        updateState { st ->
            st.copy(todos = st.todos.filterNot { it.id == id })
        }
    }

    /** With a password the file also holds the memories; without one it is plain and leaves them out. */
    suspend fun exportBackup(password: String?): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        if (password == null) launcherRepo.exportJson(_state.value)
        else com.personal.foldbento.data.LockedBackup.lock(
            com.personal.foldbento.data.BackupContent(_state.value, conversationMemoryStore.listMemories()), password
        )
    }

    internal data class LockedFile(val raw: String, val busy: Boolean = false, val wrong: Boolean = false)
    private val _lockedFile = MutableStateFlow<LockedFile?>(null)
    /** A locked backup the user picked, waiting for its password. */
    internal val lockedFile: StateFlow<LockedFile?> = _lockedFile.asStateFlow()

    fun openBackup(raw: String) {
        if (com.personal.foldbento.data.LockedBackup.isLocked(raw)) _lockedFile.value = LockedFile(raw) else importBackupJson(raw)
    }

    fun closeLockedBackup() {
        _lockedFile.value = null
    }

    fun unlockBackup(password: String) {
        val file = _lockedFile.value?.takeIf { !it.busy } ?: return
        _lockedFile.value = file.copy(busy = true)
        viewModelScope.launch {
            val content = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                com.personal.foldbento.data.LockedBackup.unlock(file.raw, password)
            }
            if (_lockedFile.value?.raw != file.raw) return@launch // closed meanwhile
            if (content == null || content.state.tabs.isEmpty()) {
                _lockedFile.value = file.copy(wrong = true)
                return@launch
            }
            _lockedFile.value = null
            val added = conversationMemoryStore.merge(content.memories)
            voiceSessionController.refreshMemoryCount()
            applyRestored(content.state)
            showToast(if (content.memories.isEmpty()) "백업을 복원했습니다" else "백업을 복원했습니다 · 기억 ${added}건을 더했습니다")
        }
    }

    private fun applyRestored(restored: LauncherState) {
        pushUndoSnapshot(contentToo = true)
        updateState { restored }
        if (restored.tabs.none { it.id == _activeTabId.value }) {
            _activeTabId.value = restored.tabs.first().id
        }
        refreshAllWeatherBlocks()
    }

    fun importBackupJson(raw: String) {
        launcherRepo.importJson(raw)
            .onSuccess { restored ->
                applyRestored(restored)
                showToast("레이아웃 백업을 복원했습니다")
            }
            .onFailure {
                showToast("백업 파일을 읽을 수 없습니다")
            }
    }

    // ===== Voice AI Companion & Read-Only Calendar Controls (Spec Sections 1, 2, 3, 5) =====

    fun hasVoiceKey(provider: com.personal.foldbento.voice.VoiceProvider): Boolean =
        voiceKeyVault.hasKey(provider)

    fun isVoiceKeyPersisted(provider: com.personal.foldbento.voice.VoiceProvider): Boolean =
        voiceKeyVault.isPersistedOnDevice(provider)

    fun isVoiceDoubleTapReady(): Boolean =
        voiceSessionController.isReadyForDoubleTap(_state.value.voiceSettings)

    fun updateVoiceSettings(transform: (com.personal.foldbento.voice.VoiceSettings) -> com.personal.foldbento.voice.VoiceSettings) {
        val old = _state.value.voiceSettings
        val next = transform(old)
        if (old.enabled && !next.enabled) {
            voiceSessionController.stopSession("voice_disabled")
        } else if (old.provider != next.provider) {
            voiceSessionController.stopSession("provider_switched")
        }
        if (old.cameraLookEnabled && !next.cameraLookEnabled) voiceSessionController.stopCamera()
        if (old.saveKeyOnDevice && !next.saveKeyOnDevice) {
            // Immediately wipe encrypted key file from disk when switching back to memory-only mode!
            voiceKeyVault.clearAllPersistedKeys()
            _voiceKeyVersion.update { it + 1 }
        } else if (!old.saveKeyOnDevice && next.saveKeyOnDevice) {
            // Persist any currently loaded memory keys cleanly with Keystore AES-256-GCM
            com.personal.foldbento.voice.VoiceProvider.entries.forEach { p ->
                val cur = voiceKeyVault.getKey(p)
                if (!cur.isNullOrBlank()) voiceKeyVault.setKey(p, cur, persistOnDevice = true)
            }
            _voiceKeyVersion.update { it + 1 }
        }
        updateState { it.copy(voiceSettings = next) }
        voiceAudioEngine.setOutputGain(next.outputGain)
        if (next.scheduleReadEnabled && scheduleDataSource.hasCalendarPermission()) {
            refreshVisibleDeviceCalendars()
        }
    }

    fun saveVoiceApiKey(provider: com.personal.foldbento.voice.VoiceProvider, rawKey: String) {
        val persist = _state.value.voiceSettings.saveKeyOnDevice
        voiceSessionController.onKeyUpdated(provider, rawKey, persistOnDevice = persist)
        _voiceKeyVersion.update { it + 1 }
        _voiceVerifyFeedback.value = if (rawKey.trim().isNotEmpty()) {
            if (persist) "${provider.displayName} 키가 이 기기에 암호화 저장되었습니다."
            else "${provider.displayName} 키가 메모리에 적용되었습니다 (앱 종료 시 삭제)."
        } else {
            "${provider.displayName} 키가 삭제되었습니다."
        }
    }

    fun deleteVoiceApiKey(provider: com.personal.foldbento.voice.VoiceProvider) {
        voiceSessionController.onKeyDeleted(provider)
        _voiceKeyVersion.update { it + 1 }
        _voiceVerifyFeedback.value = "${provider.displayName} 자격 증명을 이 기기에서 삭제했습니다. 원래 발급받은 API 키는 제공사 콘솔에서 별도 폐기·재발급할 수 있습니다."
    }

    fun clearVoiceVerifyFeedback() {
        _voiceVerifyFeedback.value = null
    }

    /**
     * Lightweight HTTPS GET /models check: ZERO mic recording, ZERO calendar access, ZERO paid voice session.
     */
    fun verifyVoiceConnection(provider: com.personal.foldbento.voice.VoiceProvider, candidateKey: String = "") {
        val keyToCheck = candidateKey.trim().ifBlank { voiceKeyVault.getKey(provider).orEmpty() }
        if (keyToCheck.isBlank()) {
            voiceSessionController.setProviderStatus(provider, com.personal.foldbento.voice.VoiceConnectionStatus.UNREGISTERED)
            _voiceVerifyFeedback.value = "먼저 ${provider.displayName} API 키를 입력해 주세요."
            return
        }
        voiceSessionController.setProviderStatus(provider, com.personal.foldbento.voice.VoiceConnectionStatus.CHECKING)
        _voiceVerifyFeedback.value = "${provider.displayName} 연결 확인 중..."
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val (status, msg) = com.personal.foldbento.voice.VoiceConnectionVerifier.verify(provider, keyToCheck)
            voiceSessionController.setProviderStatus(provider, status)
            _voiceVerifyFeedback.value = msg
        }
    }

    fun refreshVisibleDeviceCalendars() {
        if (!scheduleDataSource.hasCalendarPermission()) {
            _visibleDeviceCalendars.value = emptyList()
            return
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _visibleDeviceCalendars.value = scheduleDataSource.listVisibleCalendars()
        }
    }

    val moriSpeaker: StateFlow<AvatarCharacter?> = voiceSessionController.speaker
    val moriActiveTurn: StateFlow<dev.mori.b4.MoriTurn?> = voiceAudioEngine.moriActiveTurn
    val isMicActivelyCapturing: StateFlow<Boolean> = voiceAudioEngine.isMicActivelyCapturing

    @Volatile
    private var voiceOwnedByMori: Boolean = false

    @Volatile
    private var lastMoriToggleMs: Long = 0L

    fun toggleVoiceConversation(targetCharacter: com.personal.foldbento.model.CompanionCharacter? = null) {
        val st = _state.value
        val active = st.activeCompanionCharacters()
        val chosen = targetCharacter ?: st.companionCharacter
        val name = if (active.size == 1) {
            st.companionCustomName.trim().ifBlank { chosen.label }
        } else {
            chosen.label
        }
        voiceOwnedByMori = false
        voicePreviewer.stop()
        voiceSessionController.toggleSession(
            settings = st.voiceSettings,
            characterName = name,
            tonePreset = st.voiceSettings.companionTonePreset,
            personalityNote = st.voiceSettings.companionPersonalityNote
        )
    }

    /**
     * Single shared-controller toggle invoked by MoriWidget double-tap, accessibility click,
     * or opt-in empty-home double-tap. Resolves per-widget AI provider/voice/persona overrides,
     * debounces rapid taps, and never starts a session when disabled, unconfigured, or mic denied.
     */
    fun toggleMoriVoiceConversation(
        blockId: String? = null,
        switchCharacter: Boolean = false,
        onNeedsSetup: (String) -> Unit = {}
    ): Boolean {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastMoriToggleMs < 350L) return false
        lastMoriToggleMs = now

        val st = _state.value
        val currentState = voiceSessionController.uiState.value.sessionState
        if (currentState.isActive) {
            val tapped = st.blocks.firstOrNull { it.id == blockId }?.moriCharacter
            val speaking = voiceSessionController.speaker.value
            voiceOwnedByMori = false
            voiceSessionController.stopSession("mori_user_toggle_off")
            // Tapping the other face means "now you": go on and start with that one.
            if (!switchCharacter || tapped == null || speaking == null || tapped == speaking) return false
        }
        if (!st.voiceSettings.enabled) {
            onNeedsSetup("AI 음성 대화가 꺼져 있습니다. 설정에서 켜주세요.")
            return false
        }

        val moriBlock = if (!blockId.isNullOrBlank()) {
            st.blocks.firstOrNull { it.id == blockId && it.type == BlockType.MORI_VOICE_CARD }
        } else {
            st.blocks.firstOrNull { it.type == BlockType.MORI_VOICE_CARD }
        }
        val effectiveSettings = resolveEffectiveMoriVoiceSettings(st.voiceSettings, moriBlock)
        val character = moriBlock?.moriCharacter ?: AvatarCharacter.MORI
        val personaName = moriBlock?.avatarName ?: character.defaultName
        val tonePreset = moriBlock?.moriTonePreset ?: com.personal.foldbento.voice.VoiceTonePreset.WARM_POLITE
        val personalityNote = moriBlock?.moriPersonalityNote?.trim().orEmpty()

        if (!voiceSessionController.isReadyForDoubleTap(effectiveSettings)) {
            val msg = if (effectiveSettings.provider == com.personal.foldbento.voice.VoiceProvider.LOCAL_GEMMA) {
                "${personaName} 위젯에 지정된 로컬 AI 모델 파일이 연결되지 않았습니다. 음성 설정에서 모델을 선택해 주세요."
            } else {
                "${personaName} 위젯에 지정된 ${effectiveSettings.provider.displayName} API 키를 음성 설정에서 먼저 등록해 주세요."
            }
            onNeedsSetup(msg)
            return false
        }
        if (!voiceAudioEngine.hasRecordPermission()) {
            onNeedsSetup("마이크 권한이 필요합니다. 음성 설정에서 허용해 주세요.")
            return false
        }
        voicePreviewer.stop()
        val started = voiceSessionController.toggleSession(
            settings = effectiveSettings,
            characterName = personaName,
            tonePreset = tonePreset,
            personalityNote = personalityNote,
            avatarPersona = true,
            character = character
        )
        voiceOwnedByMori = started
        return started
    }

    // ===== Looking at something together: what another app shared =====

    private val sharedReader = com.personal.foldbento.voice.SharedContentReader()
    private val _sharedCard = MutableStateFlow<SharedCard?>(null)
    val sharedCard: StateFlow<SharedCard?> = _sharedCard.asStateFlow()
    val homeInFront = MutableStateFlow(false)
    private val sharedSeq = java.util.concurrent.atomic.AtomicLong()
    private val sharedLock = kotlinx.coroutines.sync.Mutex()
    private var sharedJob: kotlinx.coroutines.Job? = null
    private var sharedWith = AvatarCharacter.MORI
    @Volatile private var sharedNotes = ""
    @Volatile private var sharedParts: List<org.json.JSONObject> = emptyList()
    @Volatile private var sharedUpload: com.personal.foldbento.voice.SharedContentReader.Upload? = null
    private var sharedUri: Uri? = null
    private var sharedMime = ""

    private fun geminiKey() = voiceKeyVault.getKey(com.personal.foldbento.voice.VoiceProvider.GEMINI_LIVE).orEmpty()

    private fun updateShared(id: Long, change: (SharedCard) -> SharedCard) = _sharedCard.update { if (it?.id == id) change(it) else it }

    fun receiveShared(text: String, subject: String, uri: Uri?, mime: String, doyun: Boolean) {
        val item = when {
            uri != null && mime.startsWith("image/") -> SharedItem(SharedKind.IMAGE, title = "공유한 화면")
            uri != null && mime.startsWith("audio/") -> SharedItem(SharedKind.MUSIC, title = subject.ifBlank { "공유한 노래" })
            else -> SharedContent.parseText(text, subject.trim())
        }
        if (item == null) return showToast("볼 수 있는 링크나 사진, 음악이 아니에요")
        closeShared()
        sharedWith = if (doyun) AvatarCharacter.DOYUN else AvatarCharacter.MORI
        sharedUri = uri
        sharedMime = mime
        val host = item.url.substringAfter("://", "").substringBefore("/").removePrefix("www.")
        val card = SharedCard(
            sharedSeq.incrementAndGet(), item, item.title.ifBlank { if (item.kind == SharedKind.VIDEO) "유튜브 영상" else host }, if (item.kind == SharedKind.VIDEO) "유튜브" else host,
            if (item.kind == SharedKind.VIDEO) SharedCard.Stage.ASK else SharedCard.Stage.READING
        )
        _sharedCard.value = card
        if (item.kind != SharedKind.VIDEO) return readShared(card.id)
        val naming = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val title = sharedReader.videoTitle(item.url)
            if (title.isNotBlank()) updateShared(card.id) { it.copy(title = title) }
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val thumb = sharedReader.picture("https://i.ytimg.com/vi/${item.url.takeLast(11)}/mqdefault.jpg")
            updateShared(card.id) { it.copy(thumb = thumb) }
        }
        sharedJob = viewModelScope.launch {
            kotlinx.coroutines.withTimeoutOrNull(2_500L) { naming.join() }
            talkIfHome(card.id)
        }
    }

    private fun readShared(id: Long) {
        updateShared(id) { it.copy(stage = SharedCard.Stage.READING, message = "") }
        sharedJob?.cancel()
        sharedReader.cancel()
        sharedJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val ok = lookAtShared(id)
            if (ok || _sharedCard.value?.item?.kind == SharedKind.PAGE || voiceSessionController.uiState.value.sessionState.isActive) talkIfHome(id)
        }
    }

    /** Reads, or reads again after the user watched further. The card tells how it went. */
    private suspend fun lookAtShared(id: Long): Boolean = sharedLock.withLock {
        updateShared(id) { it.copy(stage = SharedCard.Stage.READING) }
        val card = _sharedCard.value?.takeIf { it.id == id } ?: return false
        runCatching {
            val item = card.item
            if (item.kind == SharedKind.PAGE || item.kind == SharedKind.TEXT) {
                if (item.text.isNotBlank()) return@runCatching item.text
                val page = sharedReader.page(item.url)
                updateShared(id) { it.copy(title = page.title.ifBlank { it.title }, source = page.site.ifBlank { it.source }) }
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    if (page.image.startsWith("http")) sharedReader.picture(page.image)?.let { p -> updateShared(id) { it.copy(thumb = p) } }
                }
                return@runCatching page.text.take(SharedContent.MAX_TEXT) + if (page.text.length > SharedContent.MAX_TEXT) "\n(글이 길어 앞부분만 읽었다. 뒷부분은 모른다.)" else ""
            }
            val key = geminiKey().ifBlank { throw SharedReadException("음성 AI 설정에서 제미나이 API 키를 넣어야 볼 수 있어요.") }
            when {
                item.kind == SharedKind.VIDEO -> sharedParts = listOf(sharedReader.videoPart(item.url, card.seenMinutes))
                sharedParts.isNotEmpty() -> Unit
                item.kind == SharedKind.IMAGE -> loadSharedImage(id)
                else -> loadSharedMusic(id, key)
            }
            val title = _sharedCard.value?.takeIf { it.id == id }?.title ?: throw kotlinx.coroutines.CancellationException()
            sharedReader.ask(key, item.kind, sharedParts, SharedContent.notesPrompt(item, title, card.seenMinutes, ""))
        }.onSuccess { notes ->
            if (_sharedCard.value?.id != id) return false
            sharedNotes = notes
            updateShared(id) { it.copy(stage = SharedCard.Stage.READY, message = "") }
        }.onFailure { e ->
            if (e is kotlinx.coroutines.CancellationException) throw e
            val say = (e as? SharedReadException)?.message ?: if (e is java.io.IOException) "인터넷 연결을 확인해 주세요." else "내용을 읽지 못했어요."
            updateShared(id) { it.copy(stage = SharedCard.Stage.FAILED, message = say) }
        }.isSuccess
    }

    private fun loadSharedImage(id: Long) {
        val uri = sharedUri ?: throw SharedReadException("사진을 열 수 없어요.")
        val image = runCatching {
            android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(getApplication<Application>().contentResolver, uri)) { d, info, _ ->
                d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                d.setTargetSampleSize((info.size.width / 1080).coerceAtLeast(1))
            }
        }.getOrNull() ?: throw SharedReadException("사진을 열 수 없어요.")
        sharedParts = sharedReader.imageParts(image)
        val side = minOf(image.width, image.height)
        updateShared(id) { it.copy(thumb = android.graphics.Bitmap.createScaledBitmap(android.graphics.Bitmap.createBitmap(image, 0, 0, side, side * 3 / 4), 288, 216, true)) }
    }

    private fun loadSharedMusic(id: Long, key: String) {
        val app = getApplication<Application>()
        val uri = sharedUri ?: throw SharedReadException("음악 파일을 열 수 없어요.")
        val file = java.io.File.createTempFile("shared", null, app.cacheDir)
        try {
            runCatching {
                app.contentResolver.openInputStream(uri)!!.use { from ->
                    file.outputStream().use { to ->
                        val buffer = ByteArray(65_536)
                        var total = 0L
                        while (true) {
                            val n = from.read(buffer)
                            if (n < 0) break
                            total += n
                            if (total > 200_000_000L) throw SharedReadException("음악 파일이 너무 커요.")
                            to.write(buffer, 0, n)
                        }
                    }
                }
            }.onFailure { throw it as? SharedReadException ?: SharedReadException("음악 파일을 열 수 없어요. 휴대폰에 저장된 곡인지 확인해 주세요.") }
            runCatching {
                val tags = android.media.MediaMetadataRetriever()
                try {
                    tags.setDataSource(file.path)
                    val title = tags.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
                    val artist = tags.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
                    val cover = tags.embeddedPicture?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }
                        ?.let { android.graphics.Bitmap.createScaledBitmap(it, 288, 288, true) }
                    updateShared(id) { it.copy(title = title.ifBlank { it.title }, source = artist, thumb = cover) }
                } finally {
                    tags.release()
                }
            }
            val upload = sharedReader.upload(key, file, sharedMime)
            if (_sharedCard.value?.id != id) {
                sharedReader.delete(key, upload)
                throw kotlinx.coroutines.CancellationException()
            }
            sharedUpload = upload
            sharedParts = listOf(upload.part)
        } finally {
            file.delete()
        }
    }

    private suspend fun talkIfHome(id: Long) {
        // The home screen is still coming to the front when something has just been shared.
        kotlinx.coroutines.withTimeoutOrNull(5_000L) { homeInFront.first { it } } ?: return
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { if (_sharedCard.value?.id == id) talkAboutShared() }
    }

    fun talkAboutShared() {
        val card = _sharedCard.value ?: return
        if (voiceSessionController.tell(SharedContent.update(card, sharedNotes))) return
        val st = _state.value
        if (!st.voiceSettings.enabled) return showToast("AI 음성 대화가 꺼져 있습니다. 설정에서 켜주세요.")
        if (!voiceAudioEngine.hasRecordPermission()) return showToast("마이크 권한이 필요합니다. 음성 설정에서 허용해 주세요.")
        val block = st.blocks.firstOrNull { it.type == BlockType.MORI_VOICE_CARD && it.moriCharacter == sharedWith }
        var settings = resolveEffectiveMoriVoiceSettings(st.voiceSettings, block)
        // The on-device model has no room for a whole article, so this talk goes to Gemini.
        if (settings.provider == com.personal.foldbento.voice.VoiceProvider.LOCAL_GEMMA) {
            settings = resolveEffectiveMoriVoiceSettings(
                st.voiceSettings.copy(provider = com.personal.foldbento.voice.VoiceProvider.GEMINI_LIVE), block?.copy(moriProviderOverride = "")
            )
        }
        if (!voiceSessionController.isReadyForDoubleTap(settings)) return showToast("음성 AI 설정에서 ${settings.provider.displayName} API 키를 넣어야 이야기할 수 있어요")
        stopVoiceConversation("shared_content")
        voiceOwnedByMori = voiceSessionController.startSession(
            settings = settings,
            characterName = block?.avatarName ?: sharedWith.defaultName,
            tonePreset = block?.moriTonePreset ?: com.personal.foldbento.voice.VoiceTonePreset.WARM_POLITE,
            personalityNote = block?.moriPersonalityNote?.trim().orEmpty(),
            avatarPersona = true,
            character = sharedWith,
            sharedClause = SharedContent.clause(card, sharedNotes),
            kickoff = SharedContent.kickoff(card)
        )
    }

    /** The user's tap on how far they watched. */
    fun watchedShared(minutes: Int?) {
        val card = _sharedCard.value ?: return
        if (card.stage == SharedCard.Stage.READY && card.seenMinutes == minutes) return talkAboutShared()
        updateShared(card.id) { it.copy(seenMinutes = minutes) }
        readShared(card.id)
    }

    fun retryShared() {
        val card = _sharedCard.value ?: return
        readShared(card.id)
    }

    fun openShared() {
        val url = _sharedCard.value?.item?.url?.takeIf { it.isNotBlank() } ?: return
        runCatching { getApplication<Application>().startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { showToast("열 수 있는 앱이 없어요") }
    }

    fun closeShared() {
        if (_sharedCard.value == null) return
        sharedJob?.cancel()
        sharedReader.cancel()
        _sharedCard.value = null
        sharedNotes = ""
        sharedParts = emptyList()
        sharedUri = null
        val upload = sharedUpload
        sharedUpload = null
        stopVoiceConversation("shared_closed")
        if (upload != null) viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { sharedReader.delete(geminiKey(), upload) }
    }

    /** The assistant's own second look, during a talk. */
    private fun lookAgain(args: org.json.JSONObject): String = kotlinx.coroutines.runBlocking {
        fun say(status: String, text: String) = org.json.JSONObject().put("status", status).put("content", text).toString()
        val card = _sharedCard.value ?: return@runBlocking say("closed", "사용자가 공유한 것을 닫았다.")
        val minutes = if (args.isNull("watched_minutes")) null else args.optInt("watched_minutes").takeIf { it > 0 }
        val all = args.optBoolean("watched_all")
        if (card.item.kind == SharedKind.VIDEO && (all || minutes != null)) {
            updateShared(card.id) { it.copy(seenMinutes = if (all) null else minutes, stage = SharedCard.Stage.READING) }
            val ok = lookAtShared(card.id)
            val now = _sharedCard.value ?: return@runBlocking say("closed", "사용자가 공유한 것을 닫았다.")
            return@runBlocking if (ok) say("ok", SharedContent.clause(now, sharedNotes)) else say("error", now.message)
        }
        if (card.stage == SharedCard.Stage.ASK) return@runBlocking say("need_watched", "어디까지 봤는지 먼저 물어야 한다.")
        if (card.item.kind == SharedKind.PAGE || card.item.kind == SharedKind.TEXT) return@runBlocking say("ok", sharedNotes.ifBlank { card.message })
        runCatching {
            say("ok", sharedReader.ask(geminiKey(), card.item.kind, sharedParts, SharedContent.notesPrompt(card.item, card.title, card.seenMinutes, args.optString("question").ifBlank { "전체 내용" })))
        }.getOrElse { say("error", (it as? SharedReadException)?.message ?: "다시 보지 못했다.") }
    }

    /** "도윤에게 보여주기" is offered only while Doyun lives on the home screen. */
    private fun offerDoyunInShareList(there: Boolean) {
        val app = getApplication<Application>()
        runCatching {
            val name = android.content.ComponentName(app, "com.personal.foldbento.ShareToDoyun")
            val wanted = if (there) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            if (app.packageManager.getComponentEnabledSetting(name) != wanted) app.packageManager.setComponentEnabledSetting(name, wanted, android.content.pm.PackageManager.DONT_KILL_APP)
        }
    }

    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) {
            _state.map { st -> st.blocks.any { it.type == BlockType.MORI_VOICE_CARD && it.moriCharacter == AvatarCharacter.DOYUN } }
                .distinctUntilChanged().collect { offerDoyunInShareList(it) }
        }
    }

    fun toggleVoiceMute() {
        voiceSessionController.toggleMute()
    }

    val cameraState = voiceSessionController.cameraState
    val cameraPreview = lookCamera.preview
    val canSwitchCameraLens = lookCamera.canSwitchLens

    /** The user's tap on the Mori card. [facing] null turns the camera off. */
    fun lookWithCamera(facing: com.personal.foldbento.voice.CameraFacing?) {
        if (facing == null) voiceSessionController.stopCamera() else voiceSessionController.lookWithCamera(facing)
    }

    /** The user accepted the notice that frames go to the AI provider. */
    fun acceptCameraNotice(facing: com.personal.foldbento.voice.CameraFacing) {
        updateVoiceSettings { it.copy(cameraLookEnabled = true) }
        voiceSessionController.allowCamera()
        voiceSessionController.lookWithCamera(facing)
    }

    fun stopVoiceConversation(reason: String = "manual") {
        voiceOwnedByMori = false
        voicePreviewer.stop()
        voiceSessionController.stopSession(reason)
    }

    fun approvePendingCalendarMutation() {
        voiceSessionController.approvePendingCalendarMutation { success, msg ->
            viewModelScope.launch {
                showToast(msg)
                if (success) {
                    refreshCalendarEvents()
                }
            }
        }
    }

    fun rejectPendingCalendarMutation() {
        voiceSessionController.rejectPendingCalendarMutation()
        showToast("캘린더 변경을 취소했습니다")
    }

    fun dismissNearbyPlacesPopup() {
        voiceSessionController.dismissNearbyPlacesPopup()
    }

    fun importLocalModelUri(uri: Uri) {
        if (_localModelImportProgress.value != null) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _localModelImportProgress.value = 0.02f
            val res = com.personal.foldbento.voice.LocalModelStorage.importFromUri(
                context = getApplication(),
                uri = uri,
                onProgress = { p -> _localModelImportProgress.value = p }
            )
            _localModelImportProgress.value = null
            res.onSuccess { imported ->
                voiceSessionController.unloadLocalModelNow()
                updateVoiceSettings {
                    it.copy(
                        provider = com.personal.foldbento.voice.VoiceProvider.LOCAL_GEMMA,
                        localModelPath = imported.absolutePath,
                        localModelName = imported.displayName
                    )
                }
                voiceSessionController.setProviderStatus(
                    com.personal.foldbento.voice.VoiceProvider.LOCAL_GEMMA,
                    com.personal.foldbento.voice.VoiceConnectionStatus.READY
                )
                val sizeStr = com.personal.foldbento.voice.LocalModelStorage.formatSize(imported.sizeBytes)
                showToast("로컬 모델 연결 완료: ${imported.displayName} ($sizeStr)")
            }.onFailure { err ->
                showToast(err.message ?: "로컬 모델 파일을 불러오지 못했습니다")
            }
        }
    }

    fun deleteLocalModel() {
        val path = _state.value.voiceSettings.localModelPath
        voiceSessionController.stopSession("local_model_deleted")
        voiceSessionController.unloadLocalModelNow()
        com.personal.foldbento.voice.LocalModelStorage.deleteModelFile(path)
        updateVoiceSettings {
            it.copy(localModelPath = "", localModelName = "")
        }
        voiceSessionController.setProviderStatus(
            com.personal.foldbento.voice.VoiceProvider.LOCAL_GEMMA,
            com.personal.foldbento.voice.VoiceConnectionStatus.UNREGISTERED
        )
        showToast("로컬 모델 파일을 삭제했습니다")
    }

    fun previewVoice(provider: com.personal.foldbento.voice.VoiceProvider, voice: String) {
        if (voiceSessionController.uiState.value.sessionState.isActive) {
            showToast("대화를 끝낸 뒤 들어볼 수 있어요")
            return
        }
        val settings = _state.value.voiceSettings
        voicePreviewer.play(
            provider, settings.copy(provider = provider).activeModel(), voice,
            voiceKeyVault.getKey(provider).orEmpty(), settings.outputGain
        )
    }

    fun stopVoicePreview() = voicePreviewer.stop()

    fun testVoiceSpeaker() {
        voicePreviewer.stop()
        voiceAudioEngine.setOutputGain(_state.value.voiceSettings.outputGain)
        voiceAudioEngine.playTestTone { diag ->
            viewModelScope.launch {
                showToast(diag)
            }
        }
    }

    val voiceMemoryEntries: StateFlow<List<com.personal.foldbento.voice.ConversationMemoryEntry>> =
        voiceSessionController.memoryEntries

    private val marketTickerRepo = com.personal.foldbento.data.MarketTickerRepository()
    private val _marketTicker = MutableStateFlow(com.personal.foldbento.data.MarketTickerSnapshot())
    val marketTicker: StateFlow<com.personal.foldbento.data.MarketTickerSnapshot> = _marketTicker.asStateFlow()

    private var lastAppliedRoutineKey: String = ""

    fun refreshMarketTicker() {
        val hasTickerBlock = _state.value.blocks.any { it.type == BlockType.MARKET_TICKER }
        if (!hasTickerBlock && _marketTicker.value.quotes.isNotEmpty()) return
        viewModelScope.launch {
            _marketTicker.value = _marketTicker.value.copy(isLoading = true)
            _marketTicker.value = marketTickerRepo.fetchLatest()
        }
    }

    fun toggleVoiceMemoryPin(id: String) {
        voiceSessionController.toggleMemoryPin(id)
    }

    fun deleteVoiceMemoryEntry(id: String) {
        voiceSessionController.deleteMemoryEntry(id)
        showToast("선택한 기억을 삭제했습니다")
    }

    fun deleteVoiceMemories(ids: Collection<String>) {
        val deleted = voiceSessionController.deleteMemoryEntries(ids)
        showToast("기억 ${deleted}개를 지웠습니다")
    }

    /** Name, tone, note or voice of one character, on every widget that has it. */
    fun updateAvatarProfile(character: AvatarCharacter, transform: (AvatarProfile) -> AvatarProfile) {
        updateState { st ->
            val now = st.blocks.avatarProfile(character) ?: return@updateState st
            st.copy(blocks = st.blocks.withAvatarProfile(character, transform(now)))
        }
    }

    fun dismissPostChatAction() {
        voiceSessionController.dismissPostChatAction()
    }

    fun savePostChatAsTodo() {
        val action = voiceSessionController.uiState.value.pendingPostChatAction ?: return
        addTodo(action.suggestedTodo, note = "AI 대화 저장", listId = "default")
        voiceSessionController.dismissPostChatAction()
        showToast("할일에 저장했습니다: ${action.suggestedTodo.take(24)}")
    }

    fun savePostChatAsMemo() {
        val action = voiceSessionController.uiState.value.pendingPostChatAction ?: return
        val memoBlock = _state.value.blocks.firstOrNull { it.type == BlockType.MEMO_CARD }
        if (memoBlock != null) {
            val appended = if (memoBlock.memoText.isBlank()) action.suggestedMemo
            else "${memoBlock.memoText.trim()}\n---\n${action.suggestedMemo}"
            updateBlock(memoBlock.id) { it.copy(memoText = appended) }
            showToast("메모 카드에 저장했습니다")
        } else {
            val voiceMemo = _state.value.blocks.firstOrNull { it.type == BlockType.VOICE_MEMO_CARD }
            if (voiceMemo != null) {
                addVoiceMemoEntry(voiceMemo.id, action.suggestedMemo)
            } else {
                addTodo(action.suggestedTodo, note = action.suggestedMemo.take(80), listId = "default")
                showToast("메모 카드가 없어 할일에 저장했습니다")
            }
        }
        voiceSessionController.dismissPostChatAction()
    }

    fun speakMorningBriefingNow(character: AvatarCharacter? = null) {
        val pendingTodos = _state.value.todos.filter { !it.done }
        val todayEvents = _calendarEvents.value
        val weather = _weatherMap.value.values.firstOrNull()
        val text = buildMorningBriefingText(
            weatherCity = weather?.cityName,
            weatherTempC = weather?.tempC,
            weatherCondition = weather?.conditionKr,
            eventTitles = todayEvents.take(3).map { it.title },
            pendingTodoCount = pendingTodos.size,
            firstTodoTitle = pendingTodos.firstOrNull()?.title
        )
        voicePreviewer.stop()
        voiceSessionController.speakOneShotBriefing(text, _state.value.voiceSettings.outputGain, character)
    }

    fun addVoiceMemoEntry(blockId: String, text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val entry = com.personal.foldbento.model.VoiceMemoEntry(
            id = UUID.randomUUID().toString(),
            text = clean,
            createdAtMillis = System.currentTimeMillis()
        )
        updateBlock(blockId) { blk ->
            blk.copy(voiceMemoEntries = (listOf(entry) + blk.voiceMemoEntries).take(20))
        }
        showToast("음성 메모를 저장했습니다")
    }

    fun deleteVoiceMemoEntry(blockId: String, entryId: String) {
        updateBlock(blockId) { blk ->
            blk.copy(voiceMemoEntries = blk.voiceMemoEntries.filterNot { it.id == entryId })
        }
    }

    fun setMonochromeAppIcons(enabled: Boolean) {
        updateState { it.copy(monochromeAppIcons = enabled) }
    }

    fun saveLayoutPreset(slotId: String, defaultName: String) {
        val st = _state.value
        val newSlot = com.personal.foldbento.model.LayoutPresetSlot(
            slotId = slotId,
            name = defaultName,
            blocks = st.blocks,
            tabs = st.tabs,
            savedAtMillis = System.currentTimeMillis()
        )
        updateState { cur ->
            val kept = cur.layoutPresets.filterNot { it.slotId == slotId }
            cur.copy(layoutPresets = (kept + newSlot).sortedBy { it.slotId })
        }
        showToast("프리셋 '$defaultName'에 현재 레이아웃을 저장했습니다")
    }

    fun loadLayoutPreset(slotId: String) {
        val slot = _state.value.layoutPresets.firstOrNull { it.slotId == slotId }
        if (slot == null || slot.blocks.isEmpty()) {
            showToast("저장된 프리셋이 없습니다. 먼저 저장해 주세요.")
            return
        }
        pushUndoSnapshot(contentToo = true, tabsToo = true)
        updateState { cur ->
            cur.copy(
                blocks = slot.blocks,
                tabs = if (slot.tabs.isNotEmpty()) slot.tabs else cur.tabs
            )
        }
        showToast("프리셋 '${slot.name}' 레이아웃을 불러왔습니다")
    }

    fun updateAutoTimeRoutine(enabled: Boolean, morningTabId: String = _state.value.autoMorningTabId, eveningTabId: String = _state.value.autoEveningTabId) {
        lastAppliedRoutineKey = ""
        updateState {
            it.copy(
                autoTimeRoutineEnabled = enabled,
                autoMorningTabId = morningTabId,
                autoEveningTabId = eveningTabId
            )
        }
        if (enabled) applyAutoTimeRoutineIfNeeded()
    }

    fun applyAutoTimeRoutineIfNeeded(hourOfDay: Int = java.time.LocalTime.now().hour) {
        val st = _state.value
        if (!st.autoTimeRoutineEnabled) return
        val isDaytime = isDaytimeRoutineHour(hourOfDay)
        val periodKey = "${java.time.LocalDate.now()}_${if (isDaytime) "DAY" else "NIGHT"}"
        if (periodKey == lastAppliedRoutineKey) return
        lastAppliedRoutineKey = periodKey

        val desiredDark = if (isDaytime) DarkModeOption.LIGHT else DarkModeOption.DARK
        if (st.darkMode != desiredDark) {
            setDarkMode(desiredDark)
        }
        val targetTab = if (isDaytime) st.autoMorningTabId else st.autoEveningTabId
        if (targetTab.isNotBlank() && st.tabs.on(shownFold).any { it.id == targetTab && !it.isAppsDrawer }) {
            selectTab(targetTab)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voicePreviewer.stop()
        voiceSessionController.stopSession("viewmodel_cleared")
    }

    private var saveJob: kotlinx.coroutines.Job? = null

    /** Locked because the assistant can ask for several changes at once, each from its own thread. */
    private fun updateState(transform: (LauncherState) -> LauncherState) = synchronized(stateLock) {
        val next = transform(_state.value)
        _state.value = next
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            kotlinx.coroutines.delay(160L)
            launcherRepo.saveState(_state.value)
        }
    }
}

/**
 * Resolves the effective [com.personal.foldbento.voice.VoiceSettings] for a Mori widget,
 * applying optional per-widget AI provider and dedicated voice overrides while preserving
 * all shared keys, local model path, calendar, search, and memory settings.
 */
fun resolveEffectiveMoriVoiceSettings(
    base: com.personal.foldbento.voice.VoiceSettings,
    block: DashboardBlock?
): com.personal.foldbento.voice.VoiceSettings {
    if (block == null) return base
    val providerOverride = block.moriProviderOverride.trim()
        .takeIf { it.isNotBlank() }
        ?.let { name -> com.personal.foldbento.voice.VoiceProvider.entries.firstOrNull { it.name == name } }
    val effectiveProvider = providerOverride ?: base.provider
    // The user's pick, then the character's own voice, then the common setting.
    val voiceOverride = block.moriVoiceOverride.trim().takeIf { it in effectiveProvider.supportedVoices }
        ?: block.moriCharacter.defaultVoice(effectiveProvider)
    return base.copy(
        provider = effectiveProvider,
        geminiVoice = if (effectiveProvider == com.personal.foldbento.voice.VoiceProvider.GEMINI_LIVE && voiceOverride.isNotBlank()) {
            voiceOverride.takeIf { it in effectiveProvider.supportedVoices } ?: base.geminiVoice
        } else base.geminiVoice,
        openAiVoice = if (effectiveProvider == com.personal.foldbento.voice.VoiceProvider.OPENAI_REALTIME && voiceOverride.isNotBlank()) {
            voiceOverride.takeIf { it in effectiveProvider.supportedVoices } ?: base.openAiVoice
        } else base.openAiVoice
    )
}

internal fun isDaytimeRoutineHour(hourOfDay: Int): Boolean = hourOfDay in 7..18

internal fun buildMorningBriefingText(
    weatherCity: String?,
    weatherTempC: Int?,
    weatherCondition: String?,
    eventTitles: List<String>,
    pendingTodoCount: Int,
    firstTodoTitle: String?
): String = buildString {
    append("오늘 하루 브리핑입니다. ")
    if (!weatherCity.isNullOrBlank() && weatherTempC != null) {
        append("${weatherCity} 현재 날씨는 ${weatherTempC}도 ${weatherCondition.orEmpty()}입니다. ")
    }
    if (eventTitles.isNotEmpty()) {
        append("오늘 일정은 ${eventTitles.joinToString(", ")} 등 ${eventTitles.size}건이 있습니다. ")
    } else {
        append("오늘 등록된 일정은 없습니다. ")
    }
    if (pendingTodoCount > 0) {
        append("남은 할일은 ${pendingTodoCount}개")
        if (!firstTodoTitle.isNullOrBlank()) append("이며, 먼저 '${firstTodoTitle}'부터 확인해 보세요.")
        else append("입니다.")
    } else {
        append("남은 할일이 모두 완료되었습니다.")
    }
}.trim()


