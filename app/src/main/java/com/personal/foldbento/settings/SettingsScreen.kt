package com.personal.foldbento.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.data.AppUpdatePhase
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.model.StyleMode
import com.personal.foldbento.model.on
import com.personal.foldbento.model.screenName
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.ui.LauncherViewModel
import com.personal.foldbento.voice.AvatarCharacter
import com.personal.foldbento.voice.LocalModelStorage
import com.personal.foldbento.voice.VoiceConnectionStatus
import com.personal.foldbento.voice.VoiceProvider
import com.personal.foldbento.voice.avatarProfile

/** [parent] is where "back" goes; null closes the settings. */
enum class SettingsPage(val title: String, private val parentName: String? = "LIST") {
    LIST("설정", null),
    LOOK("화면 모양"),
    CARDS("카드와 아이콘", "LOOK"),
    TABS("탭과 배치"),
    PRESETS("배치 저장함", "TABS"),
    FRIENDS("모리와 도윤"),
    AI("대화와 AI"),
    VOICE("공통 목소리", "AI"),
    PLANS("일정과 검색"),
    MEMORY("기억"),
    PETS("로봇 · 고양이 · 사무라이"),
    ADMIN("백업과 업데이트");

    val parent: SettingsPage? get() = parentName?.let(::valueOf)
    val top: SettingsPage get() = parent?.takeIf { it != LIST }?.top ?: this
    /** The home screen stays visible beside these, because they change how it looks. */
    val showsHome: Boolean get() = top == LOOK
}

/** What only the activity or the home screen can do. */
class SettingsHost(
    val pickWallpaper: () -> Unit,
    val pickLocalModel: () -> Unit,
    val requestMic: () -> Unit,
    val requestCalendar: () -> Unit,
    val requestSteps: () -> Unit,
    val requestMusicAccess: () -> Unit,
    val saveBackup: () -> Unit,
    val loadBackup: () -> Unit,
    val openHomeSettings: () -> Unit,
    val openSimpleMode: () -> Unit,
    val playPetDemo: () -> Unit
)

internal class SettingsContext(
    val state: LauncherState,
    val vm: LauncherViewModel,
    val host: SettingsHost,
    val fold: FoldMode,
    val activeTabId: String,
    val open: (SettingsPage) -> Unit,
    val close: () -> Unit
)

@Composable
fun SettingsScreen(
    page: SettingsPage?,
    onPage: (SettingsPage?) -> Unit,
    state: LauncherState,
    viewModel: LauncherViewModel,
    foldMode: FoldMode,
    activeTabId: String,
    host: SettingsHost
) {
    // Keeps drawing the last page while it slides away.
    var last by remember { mutableStateOf(SettingsPage.LIST) }
    if (page != null && page != last) last = page
    AnimatedVisibility(
        visible = page != null,
        enter = slideInVertically { it / 6 } + fadeIn(),
        exit = slideOutVertically { it / 6 } + fadeOut()
    ) {
        val cx = SettingsContext(state, viewModel, host, foldMode, activeTabId, { onPage(it) }, { onPage(null) })
        val listScroll = rememberScrollState()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            BackHandler(enabled = page != null) {
                val up = last.parent
                onPage(if (wide && up == SettingsPage.LIST) null else up)
            }
            if (wide) WideSettings(cx, if (last == SettingsPage.LIST) SettingsPage.LOOK else last, listScroll, if (maxWidth < 760.dp) 272 else 304)
            else NarrowSettings(cx, last, listScroll)
        }
    }
}

/** The home screen that is left visible; a tap on it goes back to it. */
@Composable
private fun HomeWindow(modifier: Modifier, onTap: () -> Unit) =
    Box(modifier.pointerInput(Unit) { detectTapGestures { onTap() } })

@Composable
private fun NarrowSettings(cx: SettingsContext, page: SettingsPage, listScroll: ScrollState) {
    val colors = LocalBentoColors.current
    // In simple mode these settings do not change what is behind, so nothing is shown there.
    val showsHome = page.showsHome && !cx.state.simpleMode.enabled
    val share by animateFloatAsState(if (showsHome) 0.60f else 1f, label = "settings-height")
    val corner = if (showsHome) 26.dp else 0.dp
    Column(Modifier.fillMaxSize()) {
        if (share < 0.999f) HomeWindow(Modifier.fillMaxWidth().weight(1f - share), cx.close)
        val shape = RoundedCornerShape(topStart = corner, topEnd = corner)
        val sides = WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom + if (showsHome) WindowInsetsSides.Horizontal else WindowInsetsSides.Top
        Box(
            Modifier.fillMaxWidth().weight(share)
                .then(if (showsHome) Modifier.shadow(18.dp, shape) else Modifier)
                .clip(shape).background(colors.page).pointerInput(Unit) { detectTapGestures {} }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(sides))
        ) {
            if (page == SettingsPage.LIST) SettingsList(cx, null, listScroll) else PageBody(cx, page, back = true)
        }
    }
}

@Composable
private fun WideSettings(cx: SettingsContext, page: SettingsPage, listScroll: ScrollState, listWidth: Int) {
    val colors = LocalBentoColors.current
    // In simple mode these settings do not change what is behind, so nothing is shown there.
    val showsHome = page.showsHome && !cx.state.simpleMode.enabled
    Row(Modifier.fillMaxSize()) {
        Box(
            Modifier.width(listWidth.dp).fillMaxHeight().background(colors.page).pointerInput(Unit) { detectTapGestures {} }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
        ) { SettingsList(cx, page.top, listScroll) }
        Box(Modifier.width(1.dp).fillMaxHeight().background(colors.line.compositeOver(colors.page)))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            if (showsHome) HomeWindow(Modifier.fillMaxWidth().weight(0.36f), cx.close)
            val sides = WindowInsetsSides.End + WindowInsetsSides.Bottom + if (showsHome) WindowInsetsSides.End else WindowInsetsSides.Top
            Box(
                Modifier.fillMaxWidth().weight(if (showsHome) 0.64f else 1f).background(colors.page).pointerInput(Unit) { detectTapGestures {} }
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(sides)),
                contentAlignment = Alignment.TopCenter
            ) { Box(Modifier.widthIn(max = 720.dp)) { PageBody(cx, page, back = page.parent != SettingsPage.LIST) } }
        }
    }
}

@Composable
private fun PageBody(cx: SettingsContext, page: SettingsPage, back: Boolean) {
    val colors = LocalBentoColors.current
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = if (back) 6.dp else 20.dp, end = 16.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (back) Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "뒤로", role = Role.Button) { cx.open(page.parent ?: SettingsPage.LIST) },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "뒤로", tint = colors.ink, modifier = Modifier.size(30.dp)) }
            Text(page.title, color = colors.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).semantics { heading() })
        }
        key(page) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (page) {
                    SettingsPage.LIST -> Unit
                    SettingsPage.LOOK -> LookPage(cx)
                    SettingsPage.CARDS -> CardsPage(cx)
                    SettingsPage.TABS -> TabsPage(cx)
                    SettingsPage.PRESETS -> PresetsPage(cx)
                    SettingsPage.FRIENDS -> FriendsPage(cx)
                    SettingsPage.AI -> AiPage(cx)
                    SettingsPage.VOICE -> CommonVoicePage(cx)
                    SettingsPage.PLANS -> PlansPage(cx)
                    SettingsPage.MEMORY -> MemoryPage(cx)
                    SettingsPage.PETS -> PetsPage(cx)
                    SettingsPage.ADMIN -> AdminPage(cx)
                }
            }
        }
    }
}

@Composable
private fun SettingsList(cx: SettingsContext, selected: SettingsPage?, scroll: ScrollState) {
    val colors = LocalBentoColors.current
    val s = cx.state
    val statuses by cx.vm.voiceProviderStatuses.collectAsState()
    val keyVersion by cx.vm.voiceKeyVersion.collectAsState()
    val memories by cx.vm.voiceMemoryCount.collectAsState()
    val update by cx.vm.updateUiState.collectAsState()
    val ai = remember(s.voiceSettings, statuses, keyVersion) {
        if (s.voiceSettings.enabled) "${s.voiceSettings.provider.shortName} · ${aiState(cx, statuses)}" else "꺼짐"
    }
    val names = AvatarCharacter.entries.map { s.blocks.avatarProfile(it)?.name?.ifBlank { null } ?: it.defaultName }
    val renamed = names != AvatarCharacter.entries.map { it.defaultName }

    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("설정", color = colors.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).semantics { heading() })
            Pill("닫기", onClick = cx.close)
        }
        @Composable
        fun item(page: SettingsPage, icon: ImageVector, sub: String) =
            SettingRow(page.title, sub, icon, selected = selected == page, onClick = { cx.open(page) })

        SectionLabel("화면")
        SettingsCard {
            item(SettingsPage.LOOK, Icons.Outlined.Palette, (if (s.styleMode == StyleMode.MATRIX) "매트릭스" else "컬러") + " · " + s.darkMode.shortName)
            Line()
            item(SettingsPage.TABS, Icons.Outlined.Dashboard, "${cx.fold.screenName} 화면 · 탭 ${s.tabs.on(cx.fold).size}개")
            Line()
            SettingRow("심플모드", if (s.simpleMode.enabled) "${s.simpleMode.style.label} 사용 중" else "쓰지 않음", Icons.AutoMirrored.Outlined.Notes, onClick = cx.host.openSimpleMode)
        }
        SectionLabel("친구와 대화")
        SettingsCard {
            item(SettingsPage.FRIENDS, Icons.Outlined.PersonOutline, if (renamed) names.joinToString(" · ") else "이름 · 말투 · 목소리")
            Line()
            item(SettingsPage.AI, Icons.Outlined.MicNone, ai)
            Line()
            item(SettingsPage.PLANS, Icons.Outlined.CalendarToday, "일정 읽기 ${if (s.voiceSettings.scheduleReadEnabled) "켜짐" else "꺼짐"} · 검색 ${if (s.voiceSettings.webSearchEnabled) "켜짐" else "꺼짐"}")
            Line()
            item(SettingsPage.MEMORY, Icons.Outlined.BookmarkBorder, if (s.voiceSettings.conversationMemoryEnabled) "저장된 기억 ${memories}개" else "꺼짐 · 저장된 기억 ${memories}개")
            Line()
            item(SettingsPage.PETS, Icons.Outlined.SmartToy, if (s.companionEnabled) s.activeCompanionCharacters().let { if (it.size > 2) "${it.size}마리 나와 있음" else it.joinToString(" · ") { c -> c.label } } else "꺼짐")
        }
        SectionLabel("관리")
        SettingsCard {
            item(
                SettingsPage.ADMIN, Icons.Outlined.Sync,
                "v${update.currentVersionName}" + when (update.phase) {
                    AppUpdatePhase.UP_TO_DATE -> " · 최신"
                    AppUpdatePhase.AVAILABLE, AppUpdatePhase.READY_TO_INSTALL, AppUpdatePhase.NEEDS_INSTALL_PERMISSION -> " · 새 버전 있음"
                    AppUpdatePhase.DOWNLOADING -> " · 받는 중"
                    else -> ""
                }
            )
        }
        Spacer(Modifier.size(4.dp))
    }
}

internal val VoiceProvider.shortName: String
    get() = when (this) {
        VoiceProvider.GEMINI_LIVE -> "Gemini"
        VoiceProvider.OPENAI_REALTIME -> "GPT"
        VoiceProvider.LOCAL_GEMMA -> "로컬 AI"
    }

/** Whether the chosen AI can be used, in the user's words. */
internal fun aiState(cx: SettingsContext, statuses: Map<VoiceProvider, VoiceConnectionStatus>): String {
    val provider = cx.state.voiceSettings.provider
    if (provider.isLocalOnDevice) {
        return if (LocalModelStorage.validateModelFile(cx.state.voiceSettings.localModelPath).isValid) "모델 준비됨" else "모델 파일 없음"
    }
    return when (val status = statuses[provider] ?: VoiceConnectionStatus.UNREGISTERED) {
        VoiceConnectionStatus.READY -> "연결됨"
        VoiceConnectionStatus.UNREGISTERED -> if (cx.vm.hasVoiceKey(provider)) "키 등록됨" else "API 키 없음"
        else -> status.labelKr
    }
}
