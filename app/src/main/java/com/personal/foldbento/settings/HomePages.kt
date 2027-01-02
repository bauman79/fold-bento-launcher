package com.personal.foldbento.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.personal.foldbento.data.AppUpdatePhase
import com.personal.foldbento.model.AppBoxStyle
import com.personal.foldbento.model.CardSpacingMode
import com.personal.foldbento.model.CardSurfaceStyle
import com.personal.foldbento.model.DarkModeOption
import com.personal.foldbento.model.MatrixBackground
import com.personal.foldbento.model.StyleMode
import com.personal.foldbento.model.TabIconKey
import com.personal.foldbento.model.ThemePreset
import com.personal.foldbento.model.canDeleteTab
import com.personal.foldbento.model.on
import com.personal.foldbento.model.other
import com.personal.foldbento.model.screenName
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.ui.tabIconVector
import kotlin.math.abs

internal val DarkModeOption.shortName: String get() = if (this == DarkModeOption.SYSTEM) "자동" else label

@Composable
internal fun LookPage(cx: SettingsContext) {
    val s = cx.state
    val vm = cx.vm
    val photo = s.wallpaperPath.isNotBlank()
    SettingsCard {
        SegmentRow("스타일", listOf(StyleMode.MATRIX to "매트릭스", StyleMode.COLOR to "컬러"), s.styleMode) { vm.setStyleMode(it) }
        Line()
        SegmentRow("밝기", DarkModeOption.entries.map { it to it.shortName }, s.darkMode) { vm.setDarkMode(it) }
        if (s.styleMode == StyleMode.COLOR) {
            Line()
            SegmentRow("색", ThemePreset.entries.map { it to it.label }, s.themePreset) { vm.setThemePreset(it) }
        }
        Line()
        // "My photo" is the null choice.
        val plain = if (s.styleMode == StyleMode.MATRIX) {
            listOf(MatrixBackground.CARBON to "카본", MatrixBackground.GRID to "그리드", MatrixBackground.MATTE to "무지")
        } else listOf(s.matrixBackground to "기본")
        SegmentRow<MatrixBackground?>("배경", plain + (null to "내 사진"), if (photo) null else s.matrixBackground) { pick ->
            if (pick == null) { if (!photo) cx.host.pickWallpaper() } else {
                if (photo) vm.clearWallpaper()
                vm.setMatrixBackground(pick)
            }
        }
        if (photo) {
            SettingRow("사진 바꾸기", "위에서 다른 배경을 누르면 사진이 빠집니다", onClick = cx.host.pickWallpaper)
            SegmentRow("사진 흐림", listOf(0 to "없음", 8 to "조금", 18 to "많이"), s.wallpaperBlurDp) { vm.setWallpaperBlur(it) }
            val dims = listOf(0f to "없음", 0.25f to "25%", 0.50f to "50%")
            SegmentRow("사진 어둡게", dims, dims.firstOrNull { abs(it.first - s.wallpaperDimAlpha) < 0.05f }?.first) { vm.setWallpaperDim(it) }
        }
    }
    SettingsCard {
        SettingRow("카드와 아이콘", "${s.cardSurfaceStyle.label} · ${s.cardSpacingMode.label} · ${s.globalAppBoxStyle.label}", onClick = { cx.open(SettingsPage.CARDS) })
        Line()
        SwitchRow("앱 아이콘 흑백", null, s.monochromeAppIcons) { vm.setMonochromeAppIcons(it) }
        Line()
        SwitchRow("시간대별 자동 전환", "07~19시 라이트 · 19~07시 다크", s.autoTimeRoutineEnabled) {
            vm.updateAutoTimeRoutine(it, s.autoMorningTabId, s.autoEveningTabId)
        }
        if (s.autoTimeRoutineEnabled) {
            val tabs = listOf("" to "그대로") + s.tabs.on(cx.fold).filterNot { it.isAppsDrawer }.map { it.id to it.title }
            ChipRow("아침 7시에 열 탭", tabs, s.autoMorningTabId) { vm.updateAutoTimeRoutine(true, it, s.autoEveningTabId) }
            ChipRow("저녁 7시에 열 탭", tabs, s.autoEveningTabId) { vm.updateAutoTimeRoutine(true, s.autoMorningTabId, it) }
        }
    }
}

@Composable
internal fun CardsPage(cx: SettingsContext) {
    val s = cx.state
    SettingsCard {
        SegmentRow("카드 질감", CardSurfaceStyle.entries.map { it to it.label }, s.cardSurfaceStyle) { cx.vm.setCardSurfaceStyle(it) }
        Line()
        SegmentRow("카드 간격", CardSpacingMode.entries.map { it to it.label }, s.cardSpacingMode) { cx.vm.setCardSpacingMode(it) }
        Line()
        SegmentRow("앱 아이콘 모양", AppBoxStyle.entries.map { it to it.label }, s.globalAppBoxStyle) { cx.vm.setGlobalAppBoxStyle(it) }
    }
}

private const val MAX_TABS = 6
private val newTabIcons = listOf(
    TabIconKey.STAR to "별", TabIconKey.BOOK to "책", TabIconKey.WORK to "가방", TabIconKey.MEDIA to "음악", TabIconKey.HEART to "하트", TabIconKey.FOLDER to "폴더"
)

@Composable
internal fun TabsPage(cx: SettingsContext) {
    val s = cx.state
    val colors = LocalBentoColors.current
    var fold by remember(cx.fold) { mutableStateOf(cx.fold) }
    var deleting by remember(fold) { mutableStateOf<String?>(null) }
    var adding by remember(fold) { mutableStateOf(false) }
    var copying by remember(fold) { mutableStateOf(false) }
    val tabs = s.tabs.on(fold)
    val other = fold.other.screenName

    Segments(listOf(cx.fold, cx.fold.other).sorted().map { it to "${it.screenName} 화면" }, fold) { fold = it }
    SectionLabel("탭 ${tabs.size} / $MAX_TABS")
    SettingsCard {
        tabs.forEachIndexed { i, tab ->
            if (i > 0) Line()
            val widgets = s.blocks.count { it.tabId == tab.id && it.foldMode == fold }
            val asking = deleting == tab.id
            SettingRow(
                tab.title,
                when {
                    asking -> "위젯 ${widgets}개도 함께 지워집니다. $other 화면은 그대로입니다."
                    tab.isAppsDrawer -> "앱 서랍"
                    else -> "위젯 ${widgets}개"
                },
                icon = tabIconVector(tab.iconKey),
                trailing = if (!asking && s.canDeleteTab(tab.id, fold)) ({ Pill("삭제", Modifier.semantics { contentDescription = "${tab.title} 탭 삭제" }, danger = true) { deleting = tab.id } }) else ({})
            )
            if (asking) PillLine {
                Pill("취소") { deleting = null }
                Pill("탭 삭제", strong = true, danger = true) { deleting = null; cx.vm.deleteTab(tab.id, fold) }
            }
        }
        if (tabs.size < MAX_TABS) {
            Line()
            SettingRow("＋ 탭 추가", "${fold.screenName} 화면에만 생깁니다", onClick = { adding = !adding })
            if (adding) {
                var name by remember { mutableStateOf("") }
                var icon by remember { mutableStateOf(TabIconKey.STAR) }
                FieldLine {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Field(name, { name = it.take(12) }, "새 탭 이름", Modifier.fillMaxWidth(), "보드")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            newTabIcons.forEach { (key, label) ->
                                val on = key == icon
                                Box(
                                    Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(if (on) colors.solid else colors.trough)
                                        .clickable(role = Role.RadioButton) { icon = key }.semantics { selected = on },
                                    contentAlignment = Alignment.Center
                                ) { Icon(tabIconVector(key), label, tint = if (on) colors.onSolid else colors.ink, modifier = Modifier.size(21.dp)) }
                            }
                        }
                        Row { Spacer(Modifier.weight(1f)); Pill("추가", strong = true) { cx.vm.addCustomTab(name.trim(), icon, fold); adding = false } }
                    }
                }
            }
        }
    }
    SectionLabel("배치")
    SettingsCard {
        SettingRow(
            "$other 화면으로 탭 복사",
            if (copying) "고르면 $other 화면에 있던 그 탭의 위젯이 바뀝니다" else "${fold.screenName} 화면의 탭 하나를 그대로 옮깁니다",
            onClick = { copying = !copying }
        )
        if (copying) ChipRow("", tabs.filterNot { it.isAppsDrawer }.map { it.id to it.title }, null) { copying = false; cx.vm.copyTabLayoutToOtherFold(fold, it) }
        Line()
        SettingRow(
            "배치 저장함",
            presetSlots.joinToString(" · ") { (id, name) -> if (s.layoutPresets.any { it.slotId == id }) "$id $name" else "$id 비어 있음" },
            onClick = { cx.open(SettingsPage.PRESETS) }
        )
        Line()
        SettingRow(
            "숨긴 앱", if (s.hiddenPackages.isEmpty()) "없음" else "${s.hiddenPackages.size}개",
            trailing = { if (s.hiddenPackages.isNotEmpty()) Pill("모두 보이기") { cx.vm.unhideAllApps() } }
        )
        Line()
        SwitchRow("밀어서 탭 고르기", "탭 줄을 문지르면 아이콘이 커지며 골라집니다", s.dockSwipeMode) { cx.vm.setDockSwipeMode(it) }
    }
}

private val presetSlots = listOf("A" to "업무", "B" to "휴일", "C" to "미니멀")

@Composable
internal fun PresetsPage(cx: SettingsContext) {
    var overwriting by remember { mutableStateOf<String?>(null) }
    val day = remember { java.time.format.DateTimeFormatter.ofPattern("M월 d일").withZone(java.time.ZoneId.systemDefault()) }
    SettingsCard {
        presetSlots.forEachIndexed { i, (id, name) ->
            val saved = cx.state.layoutPresets.firstOrNull { it.slotId == id }
            val asking = overwriting == id
            if (i > 0) Line()
            fun save() { overwriting = null; cx.vm.saveLayoutPreset(id, "$id · $name") }
            SettingRow(
                "$id · $name",
                when {
                    asking -> "저장해 둔 배치를 지금 배치로 바꿀까요?"
                    saved == null -> "비어 있음"
                    else -> "위젯 ${saved.blocks.size}개" + if (saved.savedAtMillis > 0) " · ${day.format(java.time.Instant.ofEpochMilli(saved.savedAtMillis))} 저장" else ""
                }
            )
            PillLine {
                if (asking) {
                    Pill("취소") { overwriting = null }
                    Pill("바꾸기", strong = true) { save() }
                } else {
                    Pill("지금 배치 저장") { if (saved == null) save() else overwriting = id }
                    Pill("불러오기", strong = true, enabled = saved != null) { cx.vm.loadLayoutPreset(id) }
                }
            }
        }
    }
    Note("접은 화면과 펼친 화면의 탭, 위젯을 통째로 저장합니다. 불러온 뒤에는 배치 편집의 '되돌리기'로 취소할 수 있습니다.")
}

@Composable
internal fun AdminPage(cx: SettingsContext) {
    val update by cx.vm.updateUiState.collectAsState()
    val colors = LocalBentoColors.current
    val context = LocalContext.current
    val isHome = remember {
        runCatching { context.getSystemService(android.app.role.RoleManager::class.java).isRoleHeld(android.app.role.RoleManager.ROLE_HOME) }.getOrNull()
    }
    val release = update.latestRelease
    val downloading = update.phase == AppUpdatePhase.DOWNLOADING
    val ready = update.phase == AppUpdatePhase.READY_TO_INSTALL || update.phase == AppUpdatePhase.NEEDS_INSTALL_PERMISSION
    SettingsCard {
        SettingRow(
            "업데이트", if (update.phase == AppUpdatePhase.UP_TO_DATE) "v${update.currentVersionName} · 최신" else update.message.ifBlank { "v${update.currentVersionName}" },
            trailing = {
                val checking = update.phase == AppUpdatePhase.CHECKING
                Pill(if (checking) "확인 중" else "확인", enabled = !checking && !downloading) { cx.vm.checkForAppUpdate(silent = false) }
            }
        )
        if (downloading) LinearProgressIndicator(
            progress = { update.downloadProgress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), color = colors.solid, trackColor = colors.trough
        )
        if (release != null && (ready || update.phase == AppUpdatePhase.AVAILABLE)) PillLine {
            Pill(if (ready) "${release.tagName} 지금 설치" else "${release.tagName} 내려받아 설치", Modifier.weight(1f), strong = true) { cx.vm.downloadAndInstallAppUpdate() }
        }
        Line()
        SettingRow(
            "기본 홈 앱", when (isHome) { true -> "이 런처 사용 중"; false -> "다른 런처 사용 중 · 눌러서 바꾸기"; null -> "안드로이드 설정 열기" },
            onClick = { cx.close(); cx.host.openHomeSettings() }
        )
    }
    SectionLabel("백업")
    SettingsCard {
        SettingRow("백업 저장", "비밀번호를 걸면 기억도 함께 · API 키는 넣지 않음", onClick = cx.host.saveBackup)
        Line()
        SettingRow("백업 불러오기", "저장해 둔 파일로 되돌리기", onClick = cx.host.loadBackup)
    }
    SectionLabel("초기화")
    SettingsCard {
        DangerRow(
            "기본 배치로 초기화", "탭과 위젯만 처음으로 · 한 번 더 물어봅니다",
            "지금 탭과 위젯, 위젯에 적은 내용이 사라집니다. 할 일, 기억, AI 설정, 저장한 배치는 남습니다.", "초기화"
        ) { cx.vm.resetLayout(); cx.close() }
    }
}
