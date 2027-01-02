package com.personal.foldbento.ui

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Slider
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.personal.foldbento.voice.avatarName
import com.personal.foldbento.voice.withCharacter
import androidx.compose.runtime.key
import com.personal.foldbento.companion.CompanionPreviewThumbnail
import com.personal.foldbento.data.KoreaCities
import com.personal.foldbento.data.KoreanSearchUtil
import com.personal.foldbento.model.AppBoxStyle
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.canCollapse
import com.personal.foldbento.model.CalendarDisplayStyle
import com.personal.foldbento.model.CalendarSource
import com.personal.foldbento.model.CalendarThemeMode
import com.personal.foldbento.model.CardSpacingMode
import com.personal.foldbento.model.CardStyle
import com.personal.foldbento.model.CardSurfaceStyle
import com.personal.foldbento.model.ClockDisplayStyle
import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.CompanionOutfit
import com.personal.foldbento.model.DarkModeOption
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.DashboardTab
import com.personal.foldbento.model.DeviceStatsStyle
import com.personal.foldbento.model.FocusTimerStyle
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.other
import com.personal.foldbento.model.screenName
import com.personal.foldbento.model.FolderLayoutStyle
import com.personal.foldbento.model.HabitDisplayStyle
import com.personal.foldbento.model.InstalledApp
import com.personal.foldbento.model.MatrixBackground
import com.personal.foldbento.model.MediaDisplayStyle
import com.personal.foldbento.model.MetricDisplayStyle
import com.personal.foldbento.model.PhotoMode
import com.personal.foldbento.model.ProjectStep
import com.personal.foldbento.model.StyleMode
import com.personal.foldbento.model.TabIconKey
import com.personal.foldbento.model.ThemePreset
import com.personal.foldbento.model.ThemeSwitchStyle
import com.personal.foldbento.model.TodoDisplayStyle
import com.personal.foldbento.model.UpNextDisplayStyle
import com.personal.foldbento.model.WeatherDisplayStyle
import com.personal.foldbento.model.TitleLayoutStyle
import com.personal.foldbento.model.TodoSource
import com.personal.foldbento.theme.BentoColors
import com.personal.foldbento.theme.LocalBentoColors
import java.time.LocalDate

private data class PopupSurfaceStyle(
    val sheetBg: Color,
    val dialogBg: Color,
    val border: Color,
    val scrim: Color,
    val handleColor: Color,
    val headerBg: Color
)

private fun popupStyleFor(colors: BentoColors): PopupSurfaceStyle {
    return if (colors.isDark) {
        // Distinct elevated cool-slate navy against deep obsidian dark launcher background
        PopupSurfaceStyle(
            sheetBg = Color(0xFF212632),
            dialogBg = Color(0xFF232836),
            border = Color.White.copy(alpha = 0.24f),
            scrim = Color.Black.copy(alpha = 0.54f),
            handleColor = Color.White.copy(alpha = 0.44f),
            headerBg = Color(0xFF2B3140)
        )
    } else {
        // Crisp elevated white sheet with cool-slate header & clear depth scrim against light launcher background
        PopupSurfaceStyle(
            sheetBg = Color(0xFFFDFEFF),
            dialogBg = Color(0xFFFFFFFF),
            border = Color(0xFF141824).copy(alpha = 0.18f),
            scrim = Color(0xFF0D121E).copy(alpha = 0.34f),
            handleColor = Color(0xFF141824).copy(alpha = 0.30f),
            headerBg = Color(0xFFEAF0F8)
        )
    }
}

@Composable
private fun PopupSheetDragHandle(popup: PopupSurfaceStyle) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(popup.border)
        )
        Box(
            modifier = Modifier
                .padding(top = 10.dp, bottom = 10.dp)
                .width(42.dp)
                .height(4.5.dp)
                .clip(CircleShape)
                .background(popup.handleColor)
        )
    }
}

fun tabIconVector(key: TabIconKey): ImageVector = when (key) {
    TabIconKey.HOME -> Icons.Rounded.Home
    TabIconKey.DIARY -> Icons.Rounded.CalendarMonth
    TabIconKey.FOCUS -> Icons.Rounded.Bolt
    TabIconKey.APPS -> Icons.Rounded.Apps
    TabIconKey.STAR -> Icons.Rounded.StarBorder
    TabIconKey.BOOK -> Icons.Rounded.AutoStories
    TabIconKey.WORK -> Icons.Rounded.WorkOutline
    TabIconKey.MEDIA -> Icons.Rounded.PlayCircleOutline
    TabIconKey.HEART -> Icons.Rounded.FavoriteBorder
    TabIconKey.FOLDER -> Icons.Rounded.FolderOpen
}

@Composable
fun FolderPopupDialog(
    folder: DashboardBlock,
    appsByPackage: Map<String, InstalledApp>,
    onLaunchApp: (String) -> Unit,
    onReorderApps: (List<String>) -> Unit,
    onEditFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalBentoColors.current
    val popup = remember(colors.isDark) { popupStyleFor(colors) }
    val haptic = LocalHapticFeedback.current
    val orderedPackages = remember(folder.appPackages) {
        mutableStateListOf<String>().apply { addAll(folder.appPackages) }
    }
    val resolved = orderedPackages.mapNotNull { appsByPackage[it] }
    // 2x bigger folder icons when largeFolderIcons = true (58dp vs 42dp)
    val popupIconSize = if (folder.largeFolderIcons) 58.dp else 42.dp

    var draggingPkg by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableStateOf(0f) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    val dialogShape = RoundedCornerShape(if (colors.isMatrix) 22.dp else 28.dp)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(24.dp, dialogShape, clip = false)
                .clip(dialogShape)
                .background(popup.dialogBg)
                .border(1.5.dp, popup.border, dialogShape)
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (colors.isMatrix) "MODULE // FOLDER" else "APP GROUP FOLDER",
                        color = colors.muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = if (colors.isMatrix) FontFamily.Monospace else FontFamily.Default
                    )
                    Text(
                        text = folder.title.ifBlank { "앱 그룹" },
                        color = colors.ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onEditFolder, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Edit, "폴더 편집", tint = colors.ink, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, "닫기", tint = colors.muted, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(10.dp))

            if (resolved.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surface)
                        .clickable(onClick = onEditFolder)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("폴더가 비어 있습니다 · 탭해 앱 추가", color = colors.muted, fontSize = 13.sp)
                }
            } else {
                val cellThresholdPx = 190f
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.heightIn(max = 390.dp)
                ) {
                    items(resolved.size, key = { idx -> resolved[idx].packageName }) { idx ->
                        val app = resolved[idx]
                        val isDragging = draggingPkg == app.packageName
                        val tileShape = when (folder.appBoxStyle) {
                            AppBoxStyle.CIRCLE -> CircleShape
                            else -> RoundedCornerShape(if (colors.isMatrix) 14.dp else 18.dp)
                        }
                        val boxMod = when (folder.appBoxStyle) {
                            AppBoxStyle.ICON_ONLY -> Modifier
                            AppBoxStyle.CIRCLE -> Modifier
                            AppBoxStyle.SQUARE -> Modifier
                                .clip(tileShape)
                                .background(if (isDragging) colors.accentSoft else colors.surface)
                                .border(
                                    width = if (isDragging) 1.5.dp else 1.dp,
                                    color = if (isDragging) colors.accent else colors.border,
                                    shape = tileShape
                                )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationX = dragOffsetX
                                        translationY = dragOffsetY
                                        scaleX = 1.07f
                                        scaleY = 1.07f
                                        shadowElevation = 18f
                                    }
                                }
                                .then(boxMod)
                                .clickable {
                                    onDismiss()
                                    onLaunchApp(app.packageName)
                                }
                                .pointerInput(app.packageName) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggingPkg = app.packageName
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                        },
                                        onDragEnd = {
                                            draggingPkg = null
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                            onReorderApps(orderedPackages.toList())
                                        },
                                        onDragCancel = {
                                            draggingPkg = null
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetX += dragAmount.x
                                            dragOffsetY += dragAmount.y
                                            val curIdx = orderedPackages.indexOf(app.packageName)
                                            if (curIdx >= 0) {
                                                var targetIdx = curIdx
                                                if (dragOffsetX > cellThresholdPx && (curIdx % 3) < 2 && curIdx + 1 < orderedPackages.size) {
                                                    targetIdx = curIdx + 1
                                                    dragOffsetX -= cellThresholdPx
                                                } else if (dragOffsetX < -cellThresholdPx && (curIdx % 3) > 0) {
                                                    targetIdx = curIdx - 1
                                                    dragOffsetX += cellThresholdPx
                                                } else if (dragOffsetY > cellThresholdPx && curIdx + 3 < orderedPackages.size) {
                                                    targetIdx = curIdx + 3
                                                    dragOffsetY -= cellThresholdPx
                                                } else if (dragOffsetY < -cellThresholdPx && curIdx - 3 >= 0) {
                                                    targetIdx = curIdx - 3
                                                    dragOffsetY += cellThresholdPx
                                                }
                                                if (targetIdx != curIdx) {
                                                    val moved = orderedPackages.removeAt(curIdx)
                                                    orderedPackages.add(targetIdx, moved)
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                    )
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (folder.appBoxStyle == AppBoxStyle.CIRCLE) {
                                Box(
                                    modifier = Modifier
                                        .size(popupIconSize + 18.dp)
                                        .clip(CircleShape)
                                        .background(if (isDragging) colors.accentSoft else colors.surface)
                                        .border(1.dp, if (isDragging) colors.accent else colors.border, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppIconImage(drawable = app.icon, label = app.label, size = popupIconSize)
                                }
                            } else {
                                AppIconImage(drawable = app.icon, label = app.label, size = popupIconSize)
                            }
                            if (folder.showAppLabels) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = app.label,
                                    color = colors.ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "앱을 꾹 눌러 드래그하면 순서를 바꿀 수 있습니다",
                    color = colors.muted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBlockBottomSheet(
    foldMode: FoldMode,
    tabTitle: String,
    editMode: Boolean,
    onToggleEditMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectBlockType: (BlockType, Boolean) -> Unit,
    onAddMatrixMonthCalendar: (Boolean) -> Unit = {},
    onAddLargeCalendar: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalBentoColors.current
    val popup = remember(colors.isDark) { popupStyleFor(colors) }
    val foldLabel = if (foldMode == FoldMode.MAIN) "펼침 (Main)" else "닫힘 (Cover)"
    var mirrorToOtherFold by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = popup.sheetBg,
        scrimColor = popup.scrim,
        dragHandle = { PopupSheetDragHandle(popup) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(popup.headerBg)
                    .border(1.dp, popup.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("위젯 · 카드 추가", color = colors.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("$tabTitle · $foldLabel 전용 레이아웃", color = colors.muted, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onToggleEditMode(); onDismiss() }) {
                        Text(if (editMode) "편집 끝" else "배치 편집", fontSize = 12.sp)
                    }
                    Button(
                        onClick = { onDismiss(); onOpenSettings() },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.darkCard, contentColor = colors.darkCardFg)
                    ) { Text("테마·설정", fontSize = 12.sp) }
                }
            }

            // Mirror to both Cover & Main toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (mirrorToOtherFold) colors.accentSoft else colors.surface)
                    .border(
                        1.dp,
                        if (mirrorToOtherFold) colors.accent else colors.border,
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { mirrorToOtherFold = !mirrorToOtherFold }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "접힘 · 펼침 양쪽 화면에 동시 추가",
                        color = colors.ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (mirrorToOtherFold) "ON · 지금 추가하는 위젯이 닫힘/펼침 모두에 배치됩니다" else "OFF · 현재 화면($foldLabel)에만 추가합니다",
                        color = colors.muted,
                        fontSize = 11.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (mirrorToOtherFold) colors.accent else colors.surfaceAlt)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (mirrorToOtherFold) "ON" else "OFF",
                        color = if (mirrorToOtherFold) colors.accentFg else colors.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Highlighted Bauman Matrix Monthly Calendar quick add
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.darkCard)
                    .border(1.5.dp, colors.accent, RoundedCornerShape(16.dp))
                    .clickable { onDismiss(); onAddMatrixMonthCalendar(mirrorToOtherFold) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (colors.isMatrix) colors.signalRed else colors.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bauman 월간 달력 (매트릭스 · NEW)", color = colors.darkCardFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("일~토 매트릭스 달력 · 일정 도트 표시 · 연결된 캘린더 앱 원탭 실행", color = colors.darkCardFg.copy(alpha = 0.74f), fontSize = 11.sp)
                }
            }

            // Highlighted Large Schedule Calendar quick add
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.darkCard)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .clickable { onDismiss(); onAddLargeCalendar(mirrorToOtherFold) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (colors.isMatrix) colors.signalRed else colors.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("대형 스케줄 달력 (카드형)", color = colors.darkCardFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("라이트·다크 테마 자동 연동 · 세로 날짜 타임라인 대형 일정 보드", color = colors.darkCardFg.copy(alpha = 0.72f), fontSize = 11.sp)
                }
            }

            val options = listOf(
                Triple(BlockType.MORI_VOICE_CARD, Icons.Rounded.RecordVoiceOver, "모리 · 도윤 · 음성 대화 (NEW)" to "두 인물 중 고르는 2.5D 실사 음성 위젯 · 두 번 톡톡으로 홈에서 음성 대화 · 1탭 아침 브리핑"),
                Triple(BlockType.CLIPBOARD_SNIPPETS, Icons.Rounded.ContentCopy, "자주 쓰는 문구 · 원탭 복사 (NEW)" to "계좌번호·집 주소·이메일을 매트릭스 버튼으로 1탭 복사 (마스킹 지원)"),
                Triple(BlockType.MARKET_TICKER, Icons.Rounded.CurrencyExchange, "환율 · 시세 미니 티커 (NEW)" to "달러·엔화·유로 환율 & BTC 시세를 무료 실시간 매트릭스 숫자로 표시"),
                Triple(BlockType.VOICE_MEMO_CARD, Icons.Rounded.Mic, "음성 → 즉시 메모 (NEW)" to "마이크 1탭으로 말하면 바로 텍스트 메모 저장 · 할일 변환 지원"),
                Triple(BlockType.PROJECT_TRACKER, Icons.Rounded.TaskAlt, "Bauman 프로젝트 진행률" to "진행률 링(%) · 완료 수 · 다음 단계 1탭 체크 · 마감일 표시"),
                Triple(BlockType.UP_NEXT_TIMELINE, Icons.Rounded.Schedule, "Bauman 다음 일정 · 타임라인" to "카운트다운 카드 / 하루 타임라인 바 선택 (캘린더 실시간 연동)"),
                Triple(BlockType.METRIC_COUNTER, Icons.Rounded.DonutLarge, "Bauman 목표 카운터 · 게이지" to "반원 아크 / 대형 % / 진행 바 선택 (칼로리·물·독서 등 1탭 기록)"),
                Triple(BlockType.HABIT_TRACKER, Icons.Rounded.GridView, "Bauman 습관 트래커 (4가지 스타일)" to "14일 도트 · 월간 스트릭 캘린더 · 원탭 스위치 · 목표 링 선택"),
                Triple(BlockType.CLOCK_DATE, Icons.Rounded.Timer, "시계 · 날짜 (3가지 스타일)" to "디지털 텔레메트리 · 아날로그 다이얼 · 플립 데이트 선택"),
                Triple(BlockType.WEATHER_CARD, Icons.Rounded.WbSunny, "Bauman 날씨 위젯 (2가지 스타일)" to "현재 위치 자동 연동 · 써멀 바 카드 / 슬림 컴팩트 바 선택"),
                Triple(BlockType.MEDIA_PLAYER, Icons.Rounded.PlayCircleOutline, "미디어 플레이어 (3가지 스타일)" to "데크 카드 · 이퀄라이저 바 · 슬림 웨이브폼 선택"),
                Triple(BlockType.DEVICE_STATS, Icons.Rounded.Speed, "기기 상태 · 배터리 (3가지 스타일)" to "시스템 바 · 충전 블록 게이지 · 터빈 링 다이얼 선택"),
                Triple(BlockType.TODO_CARD, Icons.Rounded.CheckCircleOutline, "할 일 연동 카드 (3가지 스타일)" to "체크리스트 · 세그먼트 달성 바 · 컴팩트 리스트 선택"),
                Triple(BlockType.FOCUS_TIMER, Icons.Rounded.Bolt, "타이머 · 알람 · 스톱워치" to "가로 스와이프 전환 · 위젯 내 시간 직접 수정 · 완료 알림음"),
                Triple(BlockType.THEME_SWITCH, Icons.Rounded.Contrast, "테마 스위치 (2가지 스타일)" to "풀 컨트롤 패널 · 나이트 모드 슬림 스위치 선택"),
                Triple(BlockType.QUICK_SEARCH, Icons.Rounded.Search, "유니버설 퀵 서치" to "홈에서 초성·한영오타 앱 검색 · 구글/네이버 웹 검색 바로 실행"),
                Triple(BlockType.WEB_SHORTCUT, Icons.Rounded.Link, "Bauman 듀얼 앱 키 · 바로가기 (1/4폭)" to "1/4폭 매트릭스 텍스트 버튼 · 탭 1번 앱 / ↓스와이프 2번 앱(노란 점) · 웹 URL"),
                Triple(BlockType.SYSTEM_WIDGET, Icons.Rounded.Widgets, "외부 안드로이드 위젯" to "네이버 캘린더·리마인더·노션 등 실제 시스템 위젯"),
                Triple(BlockType.APP_FOLDER, Icons.Rounded.CreateNewFolder, "앱 그룹 폴더 (통합형)" to "크기·레이아웃·박스모양(정사각/원형/아이콘만) 자유 조정"),
                Triple(BlockType.PINNED_APPS, Icons.Rounded.Apps, "고정 앱 (퀵런치)" to "전화(커스텀 전화앱)·카톡·문자 등 박스 스타일 선택"),
                Triple(BlockType.PHOTO_GALLERY, Icons.Rounded.PhotoLibrary, "갤러리 / 랜덤 포토" to "원하는 사진 선택 또는 기기 갤러리 랜덤 표시"),
                Triple(BlockType.CUSTOM_TITLE, Icons.Rounded.Title, "커스텀 타이틀" to "BAUMAN 스타일 대형 텍스트·서브텍스트 자유 입력"),
                Triple(BlockType.CALENDAR_CARD, Icons.Rounded.CalendarMonth, "달력 연동 카드 (주간 컴팩트)" to "기본/네이버 캘린더 (편집에서 대형 스케줄 모드 전환 가능)"),
                Triple(BlockType.DDAY_CARD, Icons.Rounded.Event, "D-DAY 카운트다운" to "목표 날짜까지 남은 일수 카운터 (반폭 추천)"),
                Triple(BlockType.MEMO_CARD, Icons.AutoMirrored.Rounded.Notes, "빠른 메모 카드" to "바탕화면에서 탭해 바로 적는 미니 메모장")
            )

            options.forEach { (type, icon, texts) ->
                val highlight = type in listOf(
                    BlockType.MORI_VOICE_CARD,
                    BlockType.CLIPBOARD_SNIPPETS,
                    BlockType.MARKET_TICKER,
                    BlockType.VOICE_MEMO_CARD
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .clickable { onDismiss(); onSelectBlockType(type, mirrorToOtherFold) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (highlight) colors.darkCard else colors.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (highlight) colors.darkCardFg else colors.ink,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(texts.first, color = colors.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(texts.second, color = colors.muted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetPickerDialog(
    widgets: List<AppWidgetProviderInfo>,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalBentoColors.current
    val popup = remember(colors.isDark) { popupStyleFor(colors) }
    val pm = LocalContext.current.packageManager
    var query by remember { mutableStateOf("") }

    val filtered = remember(widgets, query) {
        widgets.filter { info ->
            val label = runCatching { info.loadLabel(pm) }.getOrDefault("")
            val appName = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
            }.getOrDefault("")
            query.isBlank() ||
                KoreanSearchUtil.matches(label, query) ||
                KoreanSearchUtil.matches(appName, query)
        }
    }

    val dialogShape = RoundedCornerShape(26.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .shadow(24.dp, dialogShape, clip = false)
                .clip(dialogShape)
                .background(popup.dialogBg)
                .border(1.5.dp, popup.border, dialogShape)
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Android 위젯 선택", color = colors.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "닫기", tint = colors.muted) }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("위젯 검색 (네이버, 캘린더, 리마인더, 날씨...)", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(filtered) { info ->
                    val label = remember(info) { runCatching { info.loadLabel(pm) }.getOrDefault("위젯") }
                    val appName = remember(info) {
                        runCatching {
                            pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                        }.getOrDefault(info.provider.packageName)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .clickable { onPick(info) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, color = colors.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(appName, color = colors.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("${info.minWidth}×${info.minHeight}dp", color = colors.muted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullInstalledAppPickerList(
    apps: List<InstalledApp>,
    selectedPackages: Set<String>,
    onToggleApp: (InstalledApp) -> Unit,
    listHeight: androidx.compose.ui.unit.Dp = 280.dp
) {
    val colors = LocalBentoColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "전체 앱 ${apps.size}개 · 스크롤 또는 초성 검색",
                color = colors.muted,
                fontSize = 11.sp
            )
            if (selectedPackages.isNotEmpty()) {
                Text(
                    text = "선택됨 ${selectedPackages.size}개",
                    color = colors.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(listHeight)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceAlt.copy(alpha = 0.45f))
                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            items(apps, key = { it.packageName }) { app ->
                val picked = app.packageName in selectedPackages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (picked) colors.accentSoft else colors.surface)
                        .clickable { onToggleApp(app) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIconImage(drawable = app.icon, label = app.label, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = app.label,
                        color = colors.ink,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (picked) Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * REAL-TIME LIVE PREVIEW BOTTOM SHEET EDITOR!
 * Uses a near-transparent scrim so the actual launcher stays visible above the sheet and updates instantaneously on every change.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BlockEditorBottomSheet(
    block: DashboardBlock,
    tabs: List<DashboardTab>,
    installedApps: List<InstalledApp>,
    suggestedTodoApps: List<InstalledApp>,
    hasLocationPermission: Boolean = false,
    isCompanionExcluded: Boolean = false,
    onPickPhotos: (String) -> Unit,
    onRequestMediaPermission: () -> Unit,
    onRequestLocationPermission: () -> Unit = {},
    onRefreshWeather: (String) -> Unit,
    onRefreshCurrentLocation: () -> Unit = {},
    onUpdateBlock: (DashboardBlock) -> Unit,
    onDuplicateBlock: () -> Unit,
    onMoveBlockToTab: (String) -> Unit,
    onToggleCompanionExcluded: () -> Unit = {},
    voiceSettings: com.personal.foldbento.voice.VoiceSettings = com.personal.foldbento.voice.VoiceSettings(),
    voicePreview: com.personal.foldbento.voice.VoicePreviewUi = com.personal.foldbento.voice.VoicePreviewUi(),
    onPreviewVoice: (com.personal.foldbento.voice.VoiceProvider, String) -> Unit = { _, _ -> },
    onStopPreview: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val colors = LocalBentoColors.current
    val popup = remember(colors.isDark) { popupStyleFor(colors) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val appsMap = remember(installedApps) { installedApps.associateBy { it.packageName } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = popup.sheetBg,
        scrimColor = popup.scrim,
        dragHandle = { PopupSheetDragHandle(popup) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val (widgetIcon, widgetTypeName) = when (block.type) {
                BlockType.CUSTOM_TITLE -> Icons.Rounded.Title to "커스텀 타이틀"
                BlockType.CLOCK_DATE -> Icons.Rounded.Timer to "시계 · 날짜 · 배터리 링"
                BlockType.WEATHER_CARD -> Icons.Rounded.WbSunny to "Bauman 날씨 위젯"
                BlockType.MEDIA_PLAYER -> Icons.Rounded.PlayCircleOutline to "미디어 플레이어"
                BlockType.THEME_SWITCH -> Icons.Rounded.Contrast to "테마 스위치"
                BlockType.PINNED_APPS -> Icons.Rounded.Apps to "고정 앱 (퀵런치)"
                BlockType.APP_FOLDER -> Icons.Rounded.CreateNewFolder to "앱 그룹 폴더"
                BlockType.CALENDAR_CARD -> Icons.Rounded.CalendarMonth to when (block.calendarDisplayStyle) {
                    CalendarDisplayStyle.MONTH_GRID -> "Bauman 월간 달력 (매트릭스)"
                    CalendarDisplayStyle.LARGE_SCHEDULE -> "대형 스케줄 달력"
                    CalendarDisplayStyle.COMPACT_WEEK -> "달력 연동 카드"
                }
                BlockType.TODO_CARD -> Icons.Rounded.CheckCircleOutline to "할 일 연동 카드"
                BlockType.MEMO_CARD -> Icons.AutoMirrored.Rounded.Notes to "빠른 메모 카드"
                BlockType.DDAY_CARD -> Icons.Rounded.Event to "D-DAY 카운트다운"
                BlockType.PHOTO_GALLERY -> Icons.Rounded.PhotoLibrary to "갤러리 / 랜덤 포토"
                BlockType.FOCUS_TIMER -> Icons.Rounded.Bolt to "집중 타이머"
                BlockType.SYSTEM_WIDGET -> Icons.Rounded.Widgets to "외부 안드로이드 위젯"
                BlockType.QUICK_SEARCH -> Icons.Rounded.Search to "유니버설 퀵 서치"
                BlockType.HABIT_TRACKER -> Icons.Rounded.GridView to "Bauman 습관 트래커"
                BlockType.DEVICE_STATS -> Icons.Rounded.Speed to "기기 상태 · 배터리"
                BlockType.WEB_SHORTCUT -> Icons.Rounded.Link to "웹앱 · 원탭 바로가기"
                BlockType.PROJECT_TRACKER -> Icons.Rounded.TaskAlt to "Bauman 프로젝트 진행률"
                BlockType.UP_NEXT_TIMELINE -> Icons.Rounded.Schedule to "Bauman 다음 일정 · 타임라인"
                BlockType.METRIC_COUNTER -> Icons.Rounded.DonutLarge to "Bauman 목표 카운터 · 게이지"
                BlockType.MORI_VOICE_CARD -> Icons.Rounded.RecordVoiceOver to "${block.avatarName} · 음성 대화"
                BlockType.CLIPBOARD_SNIPPETS -> Icons.Rounded.ContentCopy to "자주 쓰는 문구 · 원탭 복사"
                BlockType.MARKET_TICKER -> Icons.Rounded.CurrencyExchange to "환율 · 시세 미니 티커"
                BlockType.VOICE_MEMO_CARD -> Icons.Rounded.Mic to "음성 → 즉시 메모"
            }
            val currentTitlePreview = block.title.replace("\n", " ").trim().takeIf { it.isNotBlank() && it != widgetTypeName }
                ?: block.widgetLabel.takeIf { it.isNotBlank() }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(popup.headerBg)
                    .border(1.dp, popup.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.darkCard),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(widgetIcon, null, tint = colors.darkCardFg, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = "$widgetTypeName 편집",
                            color = colors.ink,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (currentTitlePreview != null) "현재 제목: $currentTitlePreview · 실시간 반영" else "변경 사항이 위 런처 화면에 즉시 반영됩니다",
                            color = colors.muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.darkCard, contentColor = colors.darkCardFg)
                ) { Text("완료", fontSize = 12.sp) }
            }

            // Universal Live Width Span Control (1/2 vs Full) for ALL blocks!
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("가로 폭", color = colors.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                listOf(1 to "반폭 (1/2)", 2 to "전체폭").forEach { (span, lbl) ->
                    val active = block.widthSpan == span
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) colors.darkCard else colors.surface)
                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                            .clickable { onUpdateBlock(block.copy(widthSpan = span)) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Quick Widget Actions: Duplicate, Companion Surface Exclusion, & Move to Another Tab
            val otherTabs = remember(tabs, block.tabId) {
                tabs.filter { !it.isAppsDrawer && it.id != block.tabId }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (block.type != BlockType.SYSTEM_WIDGET) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .clickable { onDuplicateBlock(); onDismiss() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, tint = colors.ink, modifier = Modifier.size(13.dp))
                        Text("복제", color = colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (block.type.canCollapse) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (block.collapsed) colors.darkCard else colors.surface)
                            .border(1.dp, if (block.collapsed) colors.accent else colors.border, RoundedCornerShape(10.dp))
                            .clickable { onUpdateBlock(block.copy(collapsed = !block.collapsed)) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (block.collapsed) "접어 두는 중 · 눌러서 펼치기" else "작게 접어 두기",
                            color = if (block.collapsed) colors.darkCardFg else colors.ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                // Individual widget collision exclusion for transparent/frameless widgets (Spec Section 4)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isCompanionExcluded) colors.darkCard else colors.surface)
                        .border(
                            1.dp,
                            if (isCompanionExcluded) colors.accent else colors.border,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onToggleCompanionExcluded() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        if (isCompanionExcluded) Icons.Rounded.Close else Icons.Rounded.CheckCircleOutline,
                        null,
                        tint = if (isCompanionExcluded) colors.accent else colors.muted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        if (isCompanionExcluded) "캐릭터 발판 제외됨" else "캐릭터 발판 제외 (투명 위젯)",
                        color = if (isCompanionExcluded) colors.darkCardFg else colors.ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                otherTabs.forEach { targetTab ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .clickable { onMoveBlockToTab(targetTab.id); onDismiss() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(tabIconVector(targetTab.iconKey), null, tint = colors.accent, modifier = Modifier.size(13.dp))
                        Text("${targetTab.title} 탭으로 이동", color = colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            when (block.type) {
                BlockType.PINNED_APPS, BlockType.APP_FOLDER -> {
                    var query by remember { mutableStateOf("") }
                    val filtered = remember(installedApps, query) {
                        if (query.isBlank()) installedApps else installedApps.filter { KoreanSearchUtil.matches(it.label, query) }
                    }

                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("이름") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // App Box Style Selector (정사각형 / 원형 / 아이콘만) — LIVE!
                    Text("앱 박스 스타일", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppBoxStyle.entries.forEach { st ->
                            val active = block.appBoxStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(appBoxStyle = st)) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    // Folder Layout & 2x Icon Size + Label Toggle — LIVE!
                    if (block.type == BlockType.APP_FOLDER) {
                        Text("폴더 레이아웃 스타일 (전체폭일 때 확장/가로 지원)", color = colors.muted, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FolderLayoutStyle.entries.forEach { fl ->
                                val active = block.folderLayoutStyle == fl
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) colors.accent else colors.surface)
                                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                        .clickable { onUpdateBlock(block.copy(folderLayoutStyle = fl)) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(fl.label, color = if (active) colors.accentFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (block.type == BlockType.APP_FOLDER) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (block.largeFolderIcons) colors.darkCard else colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(largeFolderIcons = !block.largeFolderIcons)) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (block.largeFolderIcons) "아이콘 크게 (2x) ON" else "아이콘 보통 크기",
                                    color = if (block.largeFolderIcons) colors.darkCardFg else colors.ink,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (block.showAppLabels) colors.darkCard else colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .clickable { onUpdateBlock(block.copy(showAppLabels = !block.showAppLabels)) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (block.showAppLabels) "앱 이름 표시 ON" else "앱 이름 숨김",
                                color = if (block.showAppLabels) colors.darkCardFg else colors.ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Selected apps chips (tap to remove immediately)
                    if (block.appPackages.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(block.appPackages, key = { it }) { pkg ->
                                val app = appsMap[pkg]
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.darkCard)
                                        .clickable { onUpdateBlock(block.copy(appPackages = block.appPackages - pkg)) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(app?.label ?: pkg.substringAfterLast('.'), color = colors.darkCardFg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Icon(Icons.Rounded.Close, "제거", tint = colors.darkCardFg, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("앱 검색해 추가/교체 (예: T전화, 카톡, ㅋㅌ...)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FullInstalledAppPickerList(
                        apps = filtered,
                        selectedPackages = block.appPackages.toSet(),
                        onToggleApp = { app ->
                            val picked = app.packageName in block.appPackages
                            val next = if (picked) block.appPackages - app.packageName else block.appPackages + app.packageName
                            onUpdateBlock(block.copy(appPackages = next))
                        },
                        listHeight = 300.dp
                    )
                }

                BlockType.WEATHER_CARD -> {
                    var cityInput by remember(block.id) { mutableStateOf(block.weatherCity) }
                    var appQuery by remember { mutableStateOf("") }
                    val weatherApps = remember(installedApps, appQuery, block.weatherAppPackage) {
                        if (appQuery.isBlank()) {
                            val prio = installedApps.filter {
                                it.label.contains("날씨", true) || it.label.contains("weather", true) ||
                                    it.label.contains("기상", true) || it.label.contains("미세", true) ||
                                    it.packageName == block.weatherAppPackage
                            }
                            (prio + installedApps).distinctBy { it.packageName }
                        } else {
                            installedApps.filter { KoreanSearchUtil.matches(it.label, appQuery) }
                        }
                    }

                    Text("위젯 스타일", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WeatherDisplayStyle.entries.forEach { st ->
                            val active = block.weatherDisplayStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(weatherDisplayStyle = st)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Text("위치 방식 (실시간 자동 또는 도시 선택)", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to "◎ 현재 위치 (자동)", false to "도시 직접 선택").forEach { (useLive, label) ->
                            val active = block.weatherUseCurrentLocation == useLive
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable {
                                        onUpdateBlock(block.copy(weatherUseCurrentLocation = useLive))
                                        if (useLive) {
                                            if (!hasLocationPermission) onRequestLocationPermission()
                                            else onRefreshCurrentLocation()
                                        } else {
                                            onRefreshWeather(block.weatherCity.ifBlank { "서울" })
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) colors.darkCardFg else colors.ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (block.weatherUseCurrentLocation) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (hasLocationPermission) {
                                    "대략적 위치(네트워크/셀)로 현재 지역의 실시간 기온을 자동 조회합니다. 배터리 소모가 거의 없습니다."
                                } else {
                                    "현재 위치의 날씨를 자동으로 표시하려면 대략적 위치 권한이 필요합니다."
                                },
                                color = colors.muted,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                            if (!hasLocationPermission) {
                                Button(
                                    onClick = onRequestLocationPermission,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                                ) {
                                    Text("위치 권한 허용하기 (대략적 위치)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onRefreshCurrentLocation,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("◎ 지금 현재 위치로 날씨 새로고침", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    } else {
                        Text("지역 선택 (실시간 기온 표시)", color = colors.muted, fontSize = 12.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            KoreaCities.presets.forEach { preset ->
                                val active = block.weatherCity == preset.nameKr
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) colors.darkCard else colors.surface)
                                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                        .clickable {
                                            cityInput = preset.nameKr
                                            onUpdateBlock(
                                                block.copy(
                                                    weatherUseCurrentLocation = false,
                                                    weatherCity = preset.nameKr,
                                                    title = "WTH // ${preset.code}"
                                                )
                                            )
                                            onRefreshWeather(preset.nameKr)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(preset.nameKr, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = cityInput,
                                onValueChange = { cityInput = it },
                                label = { Text("직접 지역 입력") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val trimmed = cityInput.trim()
                                    if (trimmed.isNotBlank()) {
                                        onUpdateBlock(block.copy(weatherUseCurrentLocation = false, weatherCity = trimmed))
                                        onRefreshWeather(trimmed)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                            ) { Text("조회", fontSize = 12.sp) }
                        }
                    }

                    Text("탭 시 실행할 날씨 앱 연결", color = colors.muted, fontSize = 12.sp)
                    OutlinedTextField(
                        value = appQuery,
                        onValueChange = { appQuery = it },
                        placeholder = { Text("날씨 앱 검색 (예: 삼성 날씨, 네이버, 웨더...)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FullInstalledAppPickerList(
                        apps = weatherApps,
                        selectedPackages = setOfNotNull(block.weatherAppPackage.takeIf { it.isNotBlank() }),
                        onToggleApp = { app -> onUpdateBlock(block.copy(weatherAppPackage = app.packageName)) },
                        listHeight = 250.dp
                    )
                }

                BlockType.CUSTOM_TITLE -> {
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("큰 텍스트 (예: BAUMAN, MY DIARY)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = block.subtitle,
                        onValueChange = { onUpdateBlock(block.copy(subtitle = it)) },
                        label = { Text("서브 텍스트") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TitleLayoutStyle.entries.forEach { l ->
                            val active = block.titleLayout == l
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .clickable { onUpdateBlock(block.copy(titleLayout = l)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(l.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardStyle.entries.forEach { s ->
                            val active = block.cardStyle == s
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .clickable { onUpdateBlock(block.copy(cardStyle = s)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(s.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }

                BlockType.CLOCK_DATE -> {
                    Text("시계 스타일", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ClockDisplayStyle.entries.forEach { st ->
                            val active = block.clockDisplayStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(clockDisplayStyle = st)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("상단 태그") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = block.subtitle,
                        onValueChange = { onUpdateBlock(block.copy(subtitle = it)) },
                        label = { Text("보조 텍스트") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to "24시간제", false to "12시간제").forEach { (is24, lbl) ->
                            val active = block.use24Hour == is24
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .clickable { onUpdateBlock(block.copy(use24Hour = is24)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(lbl, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }

                BlockType.MEMO_CARD -> {
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("메모 제목") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = block.memoText,
                        onValueChange = { onUpdateBlock(block.copy(memoText = it)) },
                        label = { Text("메모 내용") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                BlockType.DDAY_CARD -> {
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("D-DAY 목표 이름") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = block.ddayTargetIso,
                        onValueChange = { onUpdateBlock(block.copy(ddayTargetIso = it)) },
                        label = { Text("목표 날짜 (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7L to "+7일", 14L to "+14일", 30L to "+30일", 100L to "+100일").forEach { (days, lbl) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .clickable { onUpdateBlock(block.copy(ddayTargetIso = LocalDate.now().plusDays(days).toString())) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(lbl, color = colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }

                BlockType.CALENDAR_CARD -> {
                    var appQuery by remember { mutableStateOf("") }
                    val filteredCalApps = remember(installedApps, appQuery, block.customCalendarPackage) {
                        if (appQuery.isBlank()) {
                            val prio = installedApps.filter {
                                it.label.contains("캘린더", true) || it.label.contains("calendar", true) ||
                                    it.label.contains("일정", true) || it.packageName == block.customCalendarPackage
                            }
                            (prio + installedApps).distinctBy { it.packageName }
                        } else {
                            installedApps.filter { KoreanSearchUtil.matches(it.label, appQuery) }
                        }
                    }
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("달력 위젯 타이틀") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("달력 표시 모드", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalendarDisplayStyle.entries.forEach { style ->
                            val active = block.calendarDisplayStyle == style
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.accent else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(calendarDisplayStyle = style)) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = style.label,
                                    color = if (active) colors.accentFg else colors.ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (block.calendarDisplayStyle == CalendarDisplayStyle.LARGE_SCHEDULE ||
                        block.calendarDisplayStyle == CalendarDisplayStyle.MONTH_GRID
                    ) {
                        Text("달력 카드 색상 (기본: 테마 자동 연동)", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CalendarThemeMode.entries.forEach { mode ->
                                val active = block.calendarThemeMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) colors.darkCard else colors.surface)
                                        .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                        .clickable {
                                            onUpdateBlock(
                                                block.copy(
                                                    calendarThemeMode = mode,
                                                    calendarLargeLight = mode == CalendarThemeMode.LIGHT
                                                )
                                            )
                                        }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        color = if (active) colors.darkCardFg else colors.ink,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalendarSource.entries.forEach { src ->
                            val active = block.calendarSource == src
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .clickable { onUpdateBlock(block.copy(calendarSource = src, customCalendarPackage = "")) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(src.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    OutlinedTextField(
                        value = appQuery,
                        onValueChange = { appQuery = it },
                        placeholder = { Text("또는 실행할 캘린더 앱 직접 검색...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FullInstalledAppPickerList(
                        apps = filteredCalApps,
                        selectedPackages = setOfNotNull(block.customCalendarPackage.takeIf { it.isNotBlank() }),
                        onToggleApp = { app ->
                            val active = block.customCalendarPackage == app.packageName
                            onUpdateBlock(block.copy(customCalendarPackage = if (active) "" else app.packageName))
                        },
                        listHeight = 250.dp
                    )
                }

                BlockType.TODO_CARD -> {
                    var appQuery by remember { mutableStateOf("") }
                    val candidates = remember(installedApps, suggestedTodoApps, appQuery) {
                        if (appQuery.isBlank()) (suggestedTodoApps + installedApps).distinctBy { it.packageName }
                        else installedApps.filter { KoreanSearchUtil.matches(it.label, appQuery) }
                    }
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("할 일 위젯 타이틀") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TodoSource.entries.forEach { src ->
                            val active = block.todoSource == src
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .clickable { onUpdateBlock(block.copy(todoSource = src)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(src.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    if (block.todoSource == TodoSource.BUILTIN) {
                        Text("할 일 표시 스타일", color = colors.muted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TodoDisplayStyle.entries.forEach { st ->
                                val active = block.todoDisplayStyle == st
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) colors.darkCard else colors.surface)
                                        .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                        .clickable { onUpdateBlock(block.copy(todoDisplayStyle = st)) }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                        val isShared = block.todoListId == "default"
                        Text("할 일 목록 범위 (위젯별 독립 리스트 지원)", color = colors.muted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(true to "공용 리스트 (기본)", false to "이 위젯 전용").forEach { (shared, lbl) ->
                                val active = isShared == shared
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) colors.accent else colors.surface)
                                        .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                        .clickable {
                                            val nextId = if (shared) "default" else "list_${block.id.take(6)}"
                                            onUpdateBlock(block.copy(todoListId = nextId))
                                        }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(lbl, color = if (active) colors.accentFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    if (block.todoSource == TodoSource.EXTERNAL) {
                        OutlinedTextField(
                            value = appQuery,
                            onValueChange = { appQuery = it },
                            placeholder = { Text("연결할 할일/메모 앱 검색...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FullInstalledAppPickerList(
                            apps = candidates,
                            selectedPackages = setOfNotNull(block.externalTodoPackage.takeIf { it.isNotBlank() }),
                            onToggleApp = { app -> onUpdateBlock(block.copy(externalTodoPackage = app.packageName)) },
                            listHeight = 250.dp
                        )
                    }
                }

                BlockType.PHOTO_GALLERY -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PhotoMode.entries.forEach { m ->
                            val active = block.photoMode == m
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .clickable { onUpdateBlock(block.copy(photoMode = m)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(m.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    if (block.photoMode == PhotoMode.PICKED) {
                        Button(
                            onClick = { onDismiss(); onPickPhotos(block.id) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                        ) { Text("사진 선택하기 (1장 또는 여러 장)") }
                    } else {
                        OutlinedButton(onClick = onRequestMediaPermission, modifier = Modifier.fillMaxWidth()) {
                            Text("기기 갤러리 접근 권한 확인/허용")
                        }
                    }
                    OutlinedTextField(
                        value = block.photoCaption,
                        onValueChange = { onUpdateBlock(block.copy(photoCaption = it)) },
                        label = { Text("사진 위 문구") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                BlockType.MEDIA_PLAYER -> {
                    var query by remember { mutableStateOf("") }
                    val filteredMusic = remember(installedApps, query, block.mediaAppPackage) {
                        if (query.isBlank()) {
                            val prio = installedApps.filter {
                                it.label.contains("music", true) || it.label.contains("뮤직", true) ||
                                    it.label.contains("spotify", true) || it.label.contains("멜론", true) ||
                                    it.label.contains("유튜브", true) || it.label.contains("flo", true) ||
                                    it.packageName == block.mediaAppPackage
                            }
                            (prio + installedApps).distinctBy { it.packageName }
                        } else {
                            installedApps.filter { KoreanSearchUtil.matches(it.label, query) }
                        }
                    }
                    Text("미디어 플레이어 스타일", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MediaDisplayStyle.entries.forEach { st ->
                            val active = block.mediaDisplayStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(mediaDisplayStyle = st)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("연결할 음악 앱 검색...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FullInstalledAppPickerList(
                        apps = filteredMusic,
                        selectedPackages = setOfNotNull(block.mediaAppPackage.takeIf { it.isNotBlank() }),
                        onToggleApp = { app -> onUpdateBlock(block.copy(mediaAppPackage = app.packageName)) },
                        listHeight = 260.dp
                    )
                }

                BlockType.SYSTEM_WIDGET -> {
                    OutlinedTextField(
                        value = block.widgetLabel,
                        onValueChange = { onUpdateBlock(block.copy(widgetLabel = it)) },
                        label = { Text("위젯 상단 태그 이름") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Bauman 스타일화 옵션 (실시간 적용)", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (block.widgetAulumuFrame) colors.darkCard else colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .clickable { onUpdateBlock(block.copy(widgetAulumuFrame = !block.widgetAulumuFrame)) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (block.widgetAulumuFrame) "Bauman 프레임 ON" else "기본 심플 프레임",
                                color = if (block.widgetAulumuFrame) colors.darkCardFg else colors.ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (block.widgetMonochrome) colors.accent else colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .clickable { onUpdateBlock(block.copy(widgetMonochrome = !block.widgetMonochrome)) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (block.widgetMonochrome) "모노크롬 스킨 ON" else "원본 컬러 유지",
                                color = if (block.widgetMonochrome) colors.accentFg else colors.ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("높이: ${block.heightDp}dp", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { onUpdateBlock(block.copy(heightDp = (block.heightDp - 40).coerceAtLeast(110))) }) { Text("−40") }
                        OutlinedButton(onClick = { onUpdateBlock(block.copy(heightDp = (block.heightDp + 40).coerceAtMost(520))) }) { Text("+40") }
                    }
                }

                BlockType.HABIT_TRACKER,
                BlockType.WEB_SHORTCUT,
                BlockType.DEVICE_STATS,
                BlockType.FOCUS_TIMER,
                BlockType.THEME_SWITCH,
                BlockType.PROJECT_TRACKER,
                BlockType.UP_NEXT_TIMELINE,
                BlockType.METRIC_COUNTER,
                BlockType.MORI_VOICE_CARD,
                BlockType.CLIPBOARD_SNIPPETS,
                BlockType.MARKET_TICKER,
                BlockType.VOICE_MEMO_CARD,
                BlockType.QUICK_SEARCH -> BlockEditorExtendedTypeContent(
                    block = block,
                    installedApps = installedApps,
                    onUpdateBlock = onUpdateBlock,
                    voiceSettings = voiceSettings,
                    voicePreview = voicePreview,
                    onPreviewVoice = onPreviewVoice,
                    onStopPreview = onStopPreview,
                )

                else -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockEditorExtendedTypeContent(
    block: DashboardBlock,
    installedApps: List<InstalledApp>,
    onUpdateBlock: (DashboardBlock) -> Unit,
    voiceSettings: com.personal.foldbento.voice.VoiceSettings,
    voicePreview: com.personal.foldbento.voice.VoicePreviewUi,
    onPreviewVoice: (com.personal.foldbento.voice.VoiceProvider, String) -> Unit,
    onStopPreview: () -> Unit
) {
    val colors = LocalBentoColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (block.type) {
                BlockType.HABIT_TRACKER -> {
                    Text("습관 위젯 스타일 (4가지)", color = colors.muted, fontSize = 12.sp)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HabitDisplayStyle.entries.forEach { st ->
                            val active = block.habitDisplayStyle == st
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(habitDisplayStyle = st)) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("습관 이름 (예: 운동, 독서 20분, 물 2L)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = block.subtitle,
                        onValueChange = { onUpdateBlock(block.copy(subtitle = it)) },
                        label = { Text("보조 메모 / 주기 (예: 매일 루틴)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (block.habitDisplayStyle == HabitDisplayStyle.GOAL_RING) {
                        Text("목표 연속 일수 (${block.habitGoalDays}일)", color = colors.muted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(14, 30, 60, 100).forEach { days ->
                                val active = block.habitGoalDays == days
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) colors.accent else colors.surface)
                                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                        .clickable { onUpdateBlock(block.copy(habitGoalDays = days)) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) { Text("${days}일", color = if (active) colors.accentFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                    if (block.habitCompletedDates.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onUpdateBlock(block.copy(habitCompletedDates = emptyList())) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("체크 기록 초기화 (현재 ${block.habitCompletedDates.size}일 달성)", fontSize = 12.sp)
                        }
                    }
                }

                BlockType.WEB_SHORTCUT -> {
                    var appQuery by remember { mutableStateOf("") }
                    var pickerSlot by remember { mutableStateOf(0) } // 0 = 1st tap app, 1 = 2nd swipe-down app
                    val filteredApps = remember(installedApps, appQuery) {
                        if (appQuery.isBlank()) installedApps
                        else installedApps.filter { KoreanSearchUtil.matches(it.label, appQuery) }
                    }
                    val primaryAppLabel = installedApps.firstOrNull { it.packageName == block.shortcutPackage }?.label
                    val secondaryAppLabel = installedApps.firstOrNull { it.packageName == block.shortcutSwipePackage }?.label

                    Text("버튼 가로 폭", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0 to "1/4폭 (미니 키)", 1 to "반폭 (1/2)", 2 to "전체폭").forEach { (spanVal, lbl) ->
                            val active = block.widthSpan == spanVal
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        onUpdateBlock(
                                            block.copy(
                                                widthSpan = spanVal,
                                                shortcutMatrixTextMode = if (spanVal == 0) true else block.shortcutMatrixTextMode
                                            )
                                        )
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bauman 매트릭스 텍스트 스타일", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("앱 아이콘 숨김 · 1번 앱 이름만 표시 · 2번 앱 연결 시 노란 점(●)", color = colors.muted, fontSize = 10.sp)
                        }
                        Switch(
                            checked = block.shortcutMatrixTextMode || block.widthSpan == 0,
                            onCheckedChange = { checked -> onUpdateBlock(block.copy(shortcutMatrixTextMode = checked)) }
                        )
                    }

                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("표시할 1번 앱 텍스트명 (비우면 앱 이름 자동 표시)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(
                            0 to "1번 앱 (탭) · ${primaryAppLabel ?: "미선택"}",
                            1 to "2번 앱 (↓스와이프) · ${secondaryAppLabel ?: "없음"}"
                        ).forEach { (slot, labelText) ->
                            val active = pickerSlot == slot
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) colors.accent else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(10.dp))
                                    .clickable { pickerSlot = slot }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = labelText,
                                    color = if (active) colors.accentFg else colors.ink,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = appQuery,
                        onValueChange = { appQuery = it },
                        placeholder = {
                            Text(
                                if (pickerSlot == 0) "1번 앱(탭 실행) 검색..." else "2번 앱(아래로 스와이프 실행) 검색...",
                                fontSize = 12.sp
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (pickerSlot == 1 && block.shortcutSwipePackage.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onUpdateBlock(block.copy(shortcutSwipePackage = "")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("2번 앱(아래로 스와이프) 연결 해제", fontSize = 12.sp)
                        }
                    } else if (pickerSlot == 0 && block.shortcutPackage.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onUpdateBlock(block.copy(shortcutPackage = "")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("1번 앱 해제 (웹 URL 모드 사용)", fontSize = 12.sp)
                        }
                    }

                    val activePkg = if (pickerSlot == 0) block.shortcutPackage else block.shortcutSwipePackage
                    FullInstalledAppPickerList(
                        apps = filteredApps,
                        selectedPackages = setOfNotNull(activePkg.takeIf { it.isNotBlank() }),
                        onToggleApp = { app ->
                            val isSelected = activePkg == app.packageName
                            if (pickerSlot == 0) {
                                onUpdateBlock(
                                    block.copy(
                                        shortcutPackage = if (isSelected) "" else app.packageName,
                                        title = if (!isSelected && (block.title.isBlank() || block.title == "바로가기")) app.label else block.title
                                    )
                                )
                            } else {
                                onUpdateBlock(
                                    block.copy(
                                        shortcutSwipePackage = if (isSelected) "" else app.packageName
                                    )
                                )
                            }
                        },
                        listHeight = 220.dp
                    )

                    if (!block.shortcutMatrixTextMode && block.widthSpan != 0) {
                        OutlinedTextField(
                            value = block.shortcutUrl,
                            onValueChange = { onUpdateBlock(block.copy(shortcutUrl = it)) },
                            label = { Text("또는 웹 URL (예: https://plan.leender.app/)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                BlockType.DEVICE_STATS -> {
                    Text("배터리 · 기기 상태 스타일", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DeviceStatsStyle.entries.forEach { st ->
                            val active = block.deviceStatsStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(deviceStatsStyle = st)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("위젯 상단 라벨") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                BlockType.FOCUS_TIMER -> {
                    Text("타이머 스타일", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusTimerStyle.entries.forEach { st ->
                            val active = block.focusTimerStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(focusTimerStyle = st)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("세션 이름 (예: 독서 20분, 딥워크)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("집중 시간 (${block.focusDurationMinutes}분)", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 20, 25, 45, 60).forEach { mins ->
                            val active = block.focusDurationMinutes == mins
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) colors.accent else colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .clickable { onUpdateBlock(block.copy(focusDurationMinutes = mins)) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) { Text("${mins}분", color = if (active) colors.accentFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }

                BlockType.THEME_SWITCH -> {
                    Text("테마 스위치 스타일", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeSwitchStyle.entries.forEach { st ->
                            val active = block.themeSwitchStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(themeSwitchStyle = st)) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                BlockType.PROJECT_TRACKER -> {
                    var stepDraft by remember(block.id) { mutableStateOf("") }
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("프로젝트 이름 (예: 도쿄 여행, 홈 오피스)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = block.subtitle,
                            onValueChange = { onUpdateBlock(block.copy(subtitle = it)) },
                            label = { Text("상단 라벨") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = block.projectDueLabel,
                            onValueChange = { onUpdateBlock(block.copy(projectDueLabel = it)) },
                            label = { Text("마감일 (예: 토요일, D-7)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardStyle.entries.forEach { s ->
                            val active = block.cardStyle == s
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(cardStyle = s)) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(s.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    Text("단계 목록 (${block.projectSteps.count { it.done }} / ${block.projectSteps.size} 완료)", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = stepDraft,
                            onValueChange = { stepDraft = it },
                            placeholder = { Text("새 단계 추가...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val clean = stepDraft.trim()
                                if (clean.isNotEmpty()) {
                                    val added = ProjectStep(java.util.UUID.randomUUID().toString(), clean, false)
                                    onUpdateBlock(block.copy(projectSteps = block.projectSteps + added))
                                    stepDraft = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                        ) { Icon(Icons.Rounded.Add, "추가", modifier = Modifier.size(18.dp)) }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        block.projectSteps.forEach { step ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .clickable {
                                        onUpdateBlock(
                                            block.copy(
                                                projectSteps = block.projectSteps.map {
                                                    if (it.id == step.id) it.copy(done = !it.done) else it
                                                }
                                            )
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(if (step.done) colors.accent else colors.surfaceAlt),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (step.done) Icon(Icons.Rounded.Check, null, tint = colors.accentFg, modifier = Modifier.size(13.dp))
                                    }
                                    Text(
                                        text = step.title,
                                        color = if (step.done) colors.muted else colors.ink,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onUpdateBlock(block.copy(projectSteps = block.projectSteps.filterNot { it.id == step.id }))
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, "삭제", tint = colors.muted, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }

                BlockType.UP_NEXT_TIMELINE -> {
                    Text("다음 일정 스타일", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UpNextDisplayStyle.entries.forEach { st ->
                            val active = block.upNextDisplayStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(upNextDisplayStyle = st)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(CardStyle.DARK to "다크 카드", CardStyle.LIGHT to "라이트 카드").forEach { (cs, lbl) ->
                            val active = block.cardStyle == cs
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(cardStyle = cs)) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(lbl, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("위젯 제목") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("연결할 캘린더 앱", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalendarSource.entries.forEach { src ->
                            val active = block.calendarSource == src
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .clickable { onUpdateBlock(block.copy(calendarSource = src, customCalendarPackage = "")) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(src.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }

                BlockType.METRIC_COUNTER -> {
                    Text("게이지 · 카운터 스타일", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetricDisplayStyle.entries.forEach { st ->
                            val active = block.metricDisplayStyle == st
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateBlock(block.copy(metricDisplayStyle = st)) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                    Text("빠른 프리셋", color = colors.muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            Triple("물 마시기", "잔", Triple(3, 8, 1)),
                            Triple("활동 칼로리", "kcal", Triple(650, 1000, 50)),
                            Triple("독서량", "쪽", Triple(15, 30, 5))
                        ).forEach { (t, u, nums) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        onUpdateBlock(
                                            block.copy(
                                                title = t,
                                                metricUnit = u,
                                                metricValue = nums.first,
                                                metricTarget = nums.second,
                                                metricStep = nums.third
                                            )
                                        )
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(t, color = colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = block.title,
                            onValueChange = { onUpdateBlock(block.copy(title = it)) },
                            label = { Text("항목 이름") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = block.metricUnit,
                            onValueChange = { onUpdateBlock(block.copy(metricUnit = it)) },
                            label = { Text("단위") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = block.metricValue.toString(),
                            onValueChange = { s -> s.filter(Char::isDigit).toIntOrNull()?.let { onUpdateBlock(block.copy(metricValue = it)) } },
                            label = { Text("현재값") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = block.metricTarget.toString(),
                            onValueChange = { s -> s.filter(Char::isDigit).toIntOrNull()?.takeIf { it > 0 }?.let { onUpdateBlock(block.copy(metricTarget = it)) } },
                            label = { Text("목표값") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = block.metricStep.toString(),
                            onValueChange = { s -> s.filter(Char::isDigit).toIntOrNull()?.takeIf { it > 0 }?.let { onUpdateBlock(block.copy(metricStep = it)) } },
                            label = { Text("증감") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    OutlinedButton(
                        onClick = { onUpdateBlock(block.copy(metricValue = 0)) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("오늘 카운트 0으로 초기화", fontSize = 12.sp) }
                }

                BlockType.MORI_VOICE_CARD -> {
                    Text("캐릭터", color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    com.personal.foldbento.voice.AvatarCharacterPicker(
                        selected = block.moriCharacter,
                        onSelect = { if (it != block.moriCharacter) { onStopPreview(); onUpdateBlock(block.withCharacter(it)) } }
                    )
                    Text(
                        text = "위젯마다 다른 캐릭터를 둘 수 있습니다. 대화 기억은 캐릭터마다 따로이고, \"기억해 줘\"라고 한 내용은 함께 압니다. 카드 안을 두 번 톡톡하면 대화가 시작되고, 다시 두 번 누르면 종료됩니다.",
                        color = colors.muted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )

                    Text("AI 연결 방식", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    val providerOptions = listOf(
                        "" to "기본 따름",
                        "GEMINI_LIVE" to "Gemini",
                        "OPENAI_REALTIME" to "GPT",
                        "LOCAL_GEMMA" to "로컬 AI"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        providerOptions.forEach { (code, label) ->
                            val active = block.moriProviderOverride == code
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        onUpdateBlock(
                                            block.copy(
                                                moriProviderOverride = code,
                                                moriVoiceOverride = if (code != block.moriProviderOverride) "" else block.moriVoiceOverride
                                            )
                                        )
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) colors.darkCardFg else colors.ink,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    val moriProvider = com.personal.foldbento.voice.VoiceProvider.entries
                        .firstOrNull { it.name == block.moriProviderOverride } ?: voiceSettings.provider
                    if (!moriProvider.isLocalOnDevice) {
                        Text("${block.avatarName} 목소리", color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        val ownVoice = block.moriCharacter.defaultVoice(moriProvider)
                        key(block.moriCharacter) { com.personal.foldbento.voice.VoicePicker(
                            provider = moriProvider,
                            selected = block.moriVoiceOverride.takeIf { it in moriProvider.supportedVoices }.orEmpty(),
                            preview = voicePreview,
                            onPreview = { onPreviewVoice(moriProvider, it) },
                            onStop = onStopPreview,
                            onApply = { onUpdateBlock(block.copy(moriVoiceOverride = it)) },
                            inheritedVoice = ownVoice.ifBlank { voiceSettings.copy(provider = moriProvider).activeVoice() },
                            inheritedLabel = if (ownVoice.isBlank()) "공통 설정" else "기본"
                        ) }
                    }

                    OutlinedTextField(
                        value = block.moriPersonaName,
                        onValueChange = { onUpdateBlock(block.copy(moriPersonaName = it.take(20))) },
                        label = { Text("아바타 이름", fontSize = 12.sp) },
                        placeholder = { Text(block.moriCharacter.defaultName, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("말투 · 관계 프리셋", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    val tonePresets = com.personal.foldbento.voice.VoiceTonePreset.entries
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tonePresets.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { preset ->
                                    val active = block.moriTonePreset == preset
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) colors.darkCard else colors.surface)
                                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(10.dp))
                                            .clickable { onUpdateBlock(block.copy(moriTonePreset = preset)) }
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = preset.label,
                                            color = if (active) colors.darkCardFg else colors.ink,
                                            fontSize = 11.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = block.moriPersonalityNote,
                        onValueChange = { onUpdateBlock(block.copy(moriPersonalityNote = it.take(140))) },
                        label = { Text("성격 한 줄 메모 (선택)", fontSize = 12.sp) },
                        placeholder = { Text("예: 오랜 친구처럼 편하게 공감하고 농담도 해줘", fontSize = 11.5.sp) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "입 움직임 강도: ${String.format(java.util.Locale.US, "%.2f", block.moriMouthStrength.coerceIn(0.5f, 1.2f))}x",
                        color = colors.ink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = block.moriMouthStrength.coerceIn(0.5f, 1.2f),
                        onValueChange = { v ->
                            val snapped = kotlin.math.round(v * 20f) / 20f
                            onUpdateBlock(block.copy(moriMouthStrength = snapped.coerceIn(0.5f, 1.2f)))
                        },
                        valueRange = 0.5f..1.2f
                    )
                    val curOffset = block.moriSyncOffsetMs.coerceIn(-50, 150)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "립싱크 타이밍 보정: ${if (curOffset > 0) "+${curOffset}ms" else "${curOffset}ms"}",
                            color = colors.ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (curOffset != 0) {
                            androidx.compose.material3.TextButton(onClick = { onUpdateBlock(block.copy(moriSyncOffsetMs = 0)) }) {
                                Text("0ms 초기화", fontSize = 11.sp)
                            }
                        }
                    }
                    Text(
                        text = "블루투스 이어폰 등 소리가 늦게 들리면 +쪽으로 올려 입과 소리를 맞추세요.",
                        color = colors.muted,
                        fontSize = 10.5.sp
                    )
                    Slider(
                        value = curOffset.toFloat(),
                        onValueChange = { v ->
                            val snapped = (kotlin.math.round(v / 10f) * 10).toInt().coerceIn(-50, 150)
                            onUpdateBlock(block.copy(moriSyncOffsetMs = snapped))
                        },
                        valueRange = -50f..150f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("동작 줄이기 (저전력 모드)", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("대기 시 움직임을 최소화하고 발화 입모양만 반응", color = colors.muted, fontSize = 10.5.sp)
                        }
                        Switch(
                            checked = block.moriReducedMotion,
                            onCheckedChange = { on -> onUpdateBlock(block.copy(moriReducedMotion = on)) }
                        )
                    }

                    Text("표정 풍부함", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("차분", "보통", "풍부").forEachIndexed { level, label ->
                            val active = block.moriExpressiveness == level
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) colors.darkCard else colors.surface)
                                    .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(10.dp))
                                    .clickable { onUpdateBlock(block.copy(moriExpressiveness = level)) }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) colors.darkCardFg else colors.ink,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("자동 제스처", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("들을 때 끄덕임, 생각할 때 시선 돌리기, 문장 끝 끄덕임", color = colors.muted, fontSize = 10.5.sp)
                        }
                        Switch(
                            checked = block.moriAutoGesture,
                            enabled = !block.moriReducedMotion,
                            onCheckedChange = { on -> onUpdateBlock(block.copy(moriAutoGesture = on)) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("대기 중 혼자 행동", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("20~60초마다 둘러보기, 하품, 기지개, 미소", color = colors.muted, fontSize = 10.5.sp)
                        }
                        Switch(
                            checked = block.moriIdlePlay,
                            enabled = !block.moriReducedMotion,
                            onCheckedChange = { on -> onUpdateBlock(block.copy(moriIdlePlay = on)) }
                        )
                    }
                }

                BlockType.CLIPBOARD_SNIPPETS -> {
                    var newLabel by remember(block.id) { mutableStateOf("") }
                    var newVal by remember(block.id) { mutableStateOf("") }
                    var newMasked by remember(block.id) { mutableStateOf(false) }

                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("위젯 제목") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("항목 추가 (기기 내부에만 저장)", color = colors.muted, fontSize = 11.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newLabel,
                            onValueChange = { newLabel = it.take(20) },
                            label = { Text("이름", fontSize = 11.sp) },
                            placeholder = { Text("예: 계좌번호", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newVal,
                            onValueChange = { newVal = it.take(120) },
                            label = { Text("복사할 내용", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Switch(checked = newMasked, onCheckedChange = { newMasked = it })
                            Text("화면 마스킹 (••••)", color = colors.ink, fontSize = 11.5.sp)
                        }
                        Button(
                            onClick = {
                                if (newLabel.isNotBlank() && newVal.isNotBlank()) {
                                    val item = com.personal.foldbento.model.ClipboardSnippetItem(
                                        id = java.util.UUID.randomUUID().toString(),
                                        label = newLabel.trim(),
                                        value = newVal.trim(),
                                        masked = newMasked
                                    )
                                    onUpdateBlock(block.copy(clipboardSnippets = block.clipboardSnippets + item))
                                    newLabel = ""
                                    newVal = ""
                                    newMasked = false
                                }
                            },
                            enabled = newLabel.isNotBlank() && newVal.isNotBlank()
                        ) { Text("추가", fontSize = 11.5.sp) }
                    }
                    block.clipboardSnippets.forEach { sn ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sn.label, color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(if (sn.masked) "••••${sn.value.takeLast(4)}" else sn.value, color = colors.muted, fontSize = 10.5.sp, maxLines = 1)
                            }
                            IconButton(
                                onClick = {
                                    onUpdateBlock(block.copy(clipboardSnippets = block.clipboardSnippets.filterNot { it.id == sn.id }))
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, "삭제", tint = colors.muted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                BlockType.MARKET_TICKER -> {
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("위젯 제목") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("표시할 환율 · 시세 선택", color = colors.muted, fontSize = 11.5.sp)
                    val curSyms = block.marketSymbols.ifEmpty { com.personal.foldbento.data.MarketTickerRepository.ALL_SUPPORTED_SYMBOLS }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        com.personal.foldbento.data.MarketTickerRepository.ALL_SUPPORTED_SYMBOLS.forEach { sym ->
                            val selected = sym in curSyms
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.darkCard else colors.surface)
                                    .border(1.dp, if (selected) colors.accent else colors.border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        val next = if (selected) (curSyms - sym).ifEmpty { listOf(sym) } else curSyms + sym
                                        onUpdateBlock(block.copy(marketSymbols = next))
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sym.substringBefore("/"),
                                    color = if (selected) colors.darkCardFg else colors.ink,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                BlockType.VOICE_MEMO_CARD -> {
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("위젯 제목") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { onUpdateBlock(block.copy(voiceMemoEntries = emptyList())) },
                        enabled = block.voiceMemoEntries.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("저장된 음성 메모 전체 비우기 (${block.voiceMemoEntries.size}건)", fontSize = 11.5.sp) }
                }

                BlockType.QUICK_SEARCH -> {
                    OutlinedTextField(
                        value = block.title,
                        onValueChange = { onUpdateBlock(block.copy(title = it)) },
                        label = { Text("위젯 상단 라벨") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                else -> Unit
        }
    }
}

private enum class SettingsCategoryTab(val label: String) {
    DESIGN("디자인"),
    COMPANION("캐릭터"),
    TABS("탭 · 배치"),
    SYSTEM("관리")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsBottomSheet(
    styleMode: StyleMode,
    matrixBackground: MatrixBackground,
    themePreset: ThemePreset,
    darkModeOption: DarkModeOption,
    cardSurfaceStyle: CardSurfaceStyle,
    cardSpacingMode: CardSpacingMode,
    wallpaperPath: String,
    wallpaperBlurDp: Int,
    wallpaperDimAlpha: Float,
    companionEnabled: Boolean = false,
    companionInteractive: Boolean = false,
    companionCharacter: CompanionCharacter = CompanionCharacter.BAUMAN_BOT,
    companionCharacters: List<CompanionCharacter> = listOf(companionCharacter),
    companionOutfit: CompanionOutfit = CompanionOutfit.NATURAL,
    companionHeightDp: Float = 80f,
    companionCatHeightDp: Float = 68f,
    companionCustomName: String = "",
    companionActivityLevel: Float = 0.30f,
    companionReducedMotion: Boolean = false,
    companionDebugOverlay: Boolean = false,
    hiddenAppCount: Int,
    globalAppBoxStyle: AppBoxStyle,
    foldMode: FoldMode,
    activeTabId: String,
    tabs: List<DashboardTab>,
    onSelectStyleMode: (StyleMode) -> Unit,
    onSelectMatrixBg: (MatrixBackground) -> Unit,
    onSelectTheme: (ThemePreset) -> Unit,
    onSelectDarkMode: (DarkModeOption) -> Unit,
    onSelectCardSurfaceStyle: (CardSurfaceStyle) -> Unit,
    onSelectCardSpacingMode: (CardSpacingMode) -> Unit,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onSelectWallpaperBlur: (Int) -> Unit,
    onSelectWallpaperDim: (Float) -> Unit,
    onToggleCompanionEnabled: (Boolean) -> Unit = {},
    onToggleCompanionInteractive: (Boolean) -> Unit = {},
    onSelectCompanionCharacter: (CompanionCharacter) -> Unit = {},
    onToggleAllCompanionCharacters: () -> Unit = {},
    onSelectCompanionOutfit: (CompanionOutfit) -> Unit = {},
    onSelectCompanionHeightDp: (Float) -> Unit = {},
    onSelectCompanionCatHeightDp: (Float) -> Unit = {},
    onUpdateCompanionCustomName: (String) -> Unit = {},
    onSelectCompanionActivityLevel: (Float) -> Unit = {},
    onToggleCompanionReducedMotion: (Boolean) -> Unit = {},
    onToggleCompanionDebugOverlay: (Boolean) -> Unit = {},
    onPlayCompanionDemo: () -> Unit = {},
    voiceAiEnabled: Boolean = false,
    voiceAiStatusLabel: String = "꺼짐 (선택 기능)",
    onOpenVoiceSettings: () -> Unit = {},
    onUnhideAllApps: () -> Unit,
    onSelectGlobalAppBoxStyle: (AppBoxStyle) -> Unit,
    onAddTab: (String, TabIconKey) -> Unit,
    onDeleteTab: (String) -> Unit,
    onCopyLayoutToOtherFold: () -> Unit,
    onResetAulumuDefault: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenSimpleMode: () -> Unit = {},
    dockSwipeMode: Boolean = false,
    onToggleDockSwipeMode: (Boolean) -> Unit = {},
    monochromeAppIcons: Boolean = false,
    onToggleMonochromeAppIcons: (Boolean) -> Unit = {},
    layoutPresets: List<com.personal.foldbento.model.LayoutPresetSlot> = emptyList(),
    onSaveLayoutPreset: (String, String) -> Unit = { _, _ -> },
    onLoadLayoutPreset: (String) -> Unit = {},
    autoTimeRoutineEnabled: Boolean = false,
    autoMorningTabId: String = "",
    autoEveningTabId: String = "",
    onUpdateAutoTimeRoutine: (Boolean, String, String) -> Unit = { _, _, _ -> },
    appUpdateUi: com.personal.foldbento.data.AppUpdateUiState = com.personal.foldbento.data.AppUpdateUiState(),
    onCheckAppUpdate: () -> Unit = {},
    onDownloadInstallUpdate: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val colors = LocalBentoColors.current
    val popup = remember(colors.isDark) { popupStyleFor(colors) }
    var activeCategory by remember { mutableStateOf(SettingsCategoryTab.DESIGN) }
    var showCompanionAdvanced by remember { mutableStateOf(false) }
    var confirmPresetReset by remember { mutableStateOf(false) }
    var newTabName by remember { mutableStateOf("") }
    var newTabIcon by remember { mutableStateOf(TabIconKey.STAR) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = popup.sheetBg,
        scrimColor = popup.scrim,
        dragHandle = { PopupSheetDragHandle(popup) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact sticky header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(popup.headerBg)
                    .border(1.dp, popup.border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("런처 설정", color = colors.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("홈 화면을 보며 실시간 반영", color = colors.muted, fontSize = 11.sp)
                }
                OutlinedButton(onClick = onDismiss) { Text("닫기", fontSize = 12.sp) }
            }

            // Sticky 4-category segmented bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.surfaceAlt)
                    .border(1.dp, colors.border, RoundedCornerShape(13.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SettingsCategoryTab.entries.forEach { tab ->
                    val selected = activeCategory == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.darkCard else Color.Transparent)
                            .clickable { activeCategory = tab }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) colors.darkCardFg else colors.muted,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Tab body (concise, focused scroll area)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (activeCategory) {
                    SettingsCategoryTab.DESIGN -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.darkCard)
                                .clickable(onClick = onOpenSimpleMode)
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("심플모드", color = colors.darkCardFg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "하루 · 조각 · 한마디 중에서 고르는 정해진 홈 화면",
                                    color = colors.darkCardFg.copy(alpha = 0.72f),
                                    fontSize = 12.sp
                                )
                            }
                            Text("고르기", color = colors.darkCardFg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        // Style Mode + Dark Mode
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("스타일 · 밝기", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StyleMode.entries.forEach { mode ->
                                    val active = styleMode == mode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) colors.darkCard else colors.surface)
                                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                            .clickable { onSelectStyleMode(mode) }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(mode.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DarkModeOption.entries.forEach { opt ->
                                    val active = darkModeOption == opt
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) colors.darkCard else colors.surface)
                                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                            .clickable { onSelectDarkMode(opt) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text(opt.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                        }

                        // Background Pattern or Color Palette
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (styleMode == StyleMode.MATRIX) "배경 패턴" else "컬러 팔레트",
                                color = colors.ink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (styleMode == StyleMode.MATRIX) {
                                    MatrixBackground.entries.forEach { bg ->
                                        val active = matrixBackground == bg
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (active) colors.accent else colors.surface)
                                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                                .clickable { onSelectMatrixBg(bg) }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) { Text(bg.label, color = if (active) colors.accentFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                    }
                                } else {
                                    ThemePreset.entries.forEach { preset ->
                                        val active = themePreset == preset
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (active) colors.accent else colors.surface)
                                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                                .clickable { onSelectTheme(preset) }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) { Text(preset.label, color = if (active) colors.accentFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                    }
                                }
                            }
                        }

                        // Monochrome Matrix App Icons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, if (monochromeAppIcons) colors.accent else colors.border, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("앱 아이콘 매트릭스 모노크롬 필터", color = colors.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (monochromeAppIcons) "ON · 모든 외부 앱 아이콘을 흑백 매트릭스 톤으로 통일" else "OFF · 원본 컬러 아이콘 표시",
                                    color = if (monochromeAppIcons) colors.accent else colors.muted,
                                    fontSize = 10.5.sp
                                )
                            }
                            Switch(checked = monochromeAppIcons, onCheckedChange = onToggleMonochromeAppIcons)
                        }

                        // Card Surface, Spacing & App Box Shape
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("카드 질감 · 간격 · 아이콘 모양", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CardSurfaceStyle.entries.forEach { st ->
                                    val active = cardSurfaceStyle == st
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) colors.darkCard else colors.surface)
                                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                                            .clickable { onSelectCardSurfaceStyle(st) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text(st.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CardSpacingMode.entries.forEach { sp ->
                                    val active = cardSpacingMode == sp
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) colors.darkCard else colors.surface)
                                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                            .clickable { onSelectCardSpacingMode(sp) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text(sp.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppBoxStyle.entries.forEach { box ->
                                    val active = globalAppBoxStyle == box
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) colors.darkCard else colors.surface)
                                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                            .clickable { onSelectGlobalAppBoxStyle(box) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text(box.label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                        }

                        // Compact Custom Wallpaper Card
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Wallpaper, null, tint = colors.ink, modifier = Modifier.size(16.dp))
                                    Text("배경화면 사진", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                if (wallpaperPath.isNotBlank()) {
                                    Text("적용 중", color = colors.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { onPickWallpaper() },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.darkCard, contentColor = colors.darkCardFg)
                                ) { Text(if (wallpaperPath.isBlank()) "사진 선택" else "사진 변경", fontSize = 12.sp) }
                                if (wallpaperPath.isNotBlank()) {
                                    OutlinedButton(onClick = onClearWallpaper, modifier = Modifier.weight(1f)) {
                                        Text("기본 복원", fontSize = 12.sp)
                                    }
                                }
                            }
                            if (wallpaperPath.isNotBlank()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0 to "블러 0", 8 to "블러 8", 18 to "블러 18").forEach { (blur, lbl) ->
                                        val active = wallpaperBlurDp == blur
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (active) colors.accent else colors.surfaceAlt)
                                                .clickable { onSelectWallpaperBlur(blur) }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) { Text(lbl, color = if (active) colors.accentFg else colors.ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0f to "어둡기 0%", 0.25f to "어둡기 25%", 0.50f to "어둡기 50%").forEach { (dim, lbl) ->
                                        val active = kotlin.math.abs(wallpaperDimAlpha - dim) < 0.05f
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (active) colors.darkCard else colors.surfaceAlt)
                                                .clickable { onSelectWallpaperDim(dim) }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) { Text(lbl, color = if (active) colors.darkCardFg else colors.ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                                    }
                                }
                            }
                        }
                    }

                    SettingsCategoryTab.COMPANION -> {
                        // Clean Companion Master Card
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surface)
                                .border(1.dp, if (companionEnabled) colors.accent else colors.border, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val activeRoster = remember(companionCharacters, companionCharacter) {
                                companionCharacters.distinct().ifEmpty { listOf(companionCharacter) }
                            }
                            val allSelected = activeRoster.size >= CompanionCharacter.entries.size
                            val rosterTitle = when {
                                activeRoster.size == 1 -> "런처 캐릭터 (${activeRoster.first().label})"
                                activeRoster.size == 2 -> "런처 캐릭터 (${activeRoster.joinToString(" · ") { it.label }})"
                                else -> "런처 캐릭터 (${activeRoster.size}마리 동시 활동)"
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rosterTitle, color = colors.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (companionEnabled) "실사 60fps · 여러 마리 동시 활동 가능 · 더블탭 음성 대화" else "꺼짐 · 켜면 홈 화면에서 함께 움직입니다",
                                        color = colors.muted,
                                        fontSize = 11.sp
                                    )
                                }
                                Switch(checked = companionEnabled, onCheckedChange = onToggleCompanionEnabled)
                            }

                            if (companionEnabled) {
                                val hasRobot = CompanionCharacter.BAUMAN_BOT in activeRoster
                                val hasCats = activeRoster.any { it != CompanionCharacter.BAUMAN_BOT }
                                val onlyCats = hasCats && !hasRobot

                                // Multi-select header + Select All toggle
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "동시 활동 캐릭터 (${activeRoster.size}/${CompanionCharacter.entries.size} · 다중 선택)",
                                        color = colors.muted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (allSelected) colors.accent else colors.surfaceAlt)
                                            .border(1.dp, if (allSelected) colors.accent else colors.border, RoundedCornerShape(8.dp))
                                            .clickable(onClick = onToggleAllCompanionCharacters)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (allSelected) "1마리만" else "모두 부르기",
                                            color = if (allSelected) colors.accentFg else colors.ink,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // 4 Real Photographic Multi-Select Thumbnails
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CompanionCharacter.entries.forEach { ch ->
                                        val active = ch in activeRoster
                                        val previewOutfit = if (active) companionOutfit else CompanionOutfit.NATURAL
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (active) colors.darkCard else colors.surfaceAlt)
                                                .border(
                                                    width = if (active) 1.6.dp else 1.dp,
                                                    color = if (active) colors.accent else colors.border,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable { onSelectCompanionCharacter(ch) }
                                                .padding(vertical = 7.dp, horizontal = 4.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                CompanionPreviewThumbnail(
                                                    character = ch,
                                                    outfit = previewOutfit,
                                                    modifier = Modifier.size(40.dp, 44.dp)
                                                )
                                                Text(
                                                    text = ch.label,
                                                    color = if (active) colors.darkCardFg else colors.ink,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (active) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.accent),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "✓",
                                                        color = colors.accentFg,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // 4 Outfits
                                val visibleOutfits: List<Pair<CompanionOutfit, String>> = if (onlyCats) {
                                    val hoodieName = when (activeRoster.first()) {
                                        CompanionCharacter.CAT_BLACK -> "연보라 후드"
                                        CompanionCharacter.CAT_KOSHORT -> "세이지 후드"
                                        CompanionCharacter.CAT_CHEESE -> "하늘색 후드"
                                        else -> "니트 후드"
                                    }
                                    listOf(
                                        CompanionOutfit.NATURAL to "기본",
                                        CompanionOutfit.CLASSIC_SUIT to "정장",
                                        CompanionOutfit.CHIC_HOODIE to hoodieName,
                                        CompanionOutfit.WARM_OUTING to "배낭 여행복"
                                    )
                                } else {
                                    listOf(
                                        CompanionOutfit.NATURAL to if (hasCats) "기본 · 후드" else "니트 후드",
                                        CompanionOutfit.CLASSIC_SUIT to "차콜 정장",
                                        CompanionOutfit.WARM_OUTING to "배낭 여행복",
                                        CompanionOutfit.YELLOW_RAINCOAT to if (hasCats) "후드 · 우비" else "노란 우비"
                                    )
                                }
                                Text("의상", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    visibleOutfits.forEach { (fit, labelText) ->
                                        val active = companionOutfit == fit || (!onlyCats && fit == CompanionOutfit.NATURAL && companionOutfit == CompanionOutfit.CHIC_HOODIE)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (active) colors.darkCard else colors.surfaceAlt)
                                                .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(10.dp))
                                                .clickable { onSelectCompanionOutfit(fit) }
                                                .padding(vertical = 7.dp, horizontal = 3.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = labelText,
                                                color = if (active) colors.darkCardFg else colors.ink,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Size & Activity
                                val curHeightDp = if (onlyCats) companionCatHeightDp else companionHeightDp
                                val sizePresets = listOf(
                                    Triple("작게", 56f, 48f),
                                    Triple("기본", 80f, 68f),
                                    Triple("크게", 96f, 84f),
                                    Triple("최대", 112f, 100f)
                                )
                                Text("크기 (${curHeightDp.toInt()}dp) · 활동량 (${(companionActivityLevel * 100).toInt()}%)", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    sizePresets.forEach { (lbl, robotDp, catDp) ->
                                        val targetRef = if (onlyCats) catDp else robotDp
                                        val active = kotlin.math.abs(curHeightDp - targetRef) < 4f
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (active) colors.darkCard else colors.surfaceAlt)
                                                .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                                                .clickable {
                                                    if (hasRobot) onSelectCompanionHeightDp(robotDp)
                                                    if (hasCats) onSelectCompanionCatHeightDp(catDp)
                                                }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) { Text(lbl, color = if (active) colors.darkCardFg else colors.ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0.15f to "느긋", 0.25f to "차분", 0.40f to "탐험", 0.60f to "활발").forEach { (lvl, lbl) ->
                                        val active = kotlin.math.abs(companionActivityLevel - lvl) < 0.06f
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (active) colors.darkCard else colors.surfaceAlt)
                                                .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                                                .clickable { onSelectCompanionActivityLevel(lvl) }
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) { Text(lbl, color = if (active) colors.darkCardFg else colors.ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                                    }
                                }

                                // Direct touch drag/push toggle
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("드래그 · 밀기 반응", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text("끄면 탭 반응만 동작하고 스와이프는 위젯으로 통과", color = colors.muted, fontSize = 10.sp)
                                    }
                                    Switch(checked = companionInteractive, onCheckedChange = onToggleCompanionInteractive)
                                }

                                // Collapsible Advanced / Diagnostics section (tucked away by default!)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surfaceAlt)
                                        .clickable { showCompanionAdvanced = !showCompanionAdvanced }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("고급 · 이름 · 진단 도구", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Text(if (showCompanionAdvanced) "접기 ▲" else "펼치기 ▼", color = colors.muted, fontSize = 10.sp)
                                }

                                if (showCompanionAdvanced) {
                                    OutlinedTextField(
                                        value = companionCustomName,
                                        onValueChange = onUpdateCompanionCustomName,
                                        label = { Text("호칭 이름 (기본: ${companionCharacter.label})", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("움직임 줄이기 (저전력 정지 모드)", color = colors.ink, fontSize = 12.sp)
                                        Switch(checked = companionReducedMotion, onCheckedChange = onToggleCompanionReducedMotion)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { onPlayCompanionDemo(); onDismiss() },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("▶ 20초 데모", fontSize = 11.sp) }
                                        OutlinedButton(
                                            onClick = { onToggleCompanionDebugOverlay(!companionDebugOverlay) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text(if (companionDebugOverlay) "디버그 ON" else "디버그 OFF", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }

                        // Compact Voice AI Entry Card
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, if (voiceAiEnabled) colors.accent else colors.border, RoundedCornerShape(14.dp))
                                .clickable {
                                    onDismiss()
                                    onOpenVoiceSettings()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("AI 음성 대화 · 일정 · 검색", color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = voiceAiStatusLabel,
                                    color = if (voiceAiEnabled) colors.accent else colors.muted,
                                    fontSize = 11.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (voiceAiEnabled) colors.accent else colors.surfaceAlt)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("열기", color = if (voiceAiEnabled) colors.accentFg else colors.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    SettingsCategoryTab.TABS -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, if (dockSwipeMode) colors.accent else colors.border, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("독 탭 선택 방식 · 스와이프 확대 (macOS)", color = colors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (dockSwipeMode) "ON · 독/우측 레일을 문지르면 아이콘이 확대되며 선택됩니다" else "OFF · 기본 탭(터치) 선택 방식",
                                    color = if (dockSwipeMode) colors.accent else colors.muted,
                                    fontSize = 11.sp
                                )
                            }
                            Switch(checked = dockSwipeMode, onCheckedChange = onToggleDockSwipeMode)
                        }

                        // Layout Presets (A / B / C)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("레이아웃 프리셋 슬롯 (A · B · C)", color = colors.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text("업무용 · 휴일용 · 미니멀 홈 배치를 통째로 저장하고 1탭 전환", color = colors.muted, fontSize = 10.5.sp)
                            val slots = listOf("A" to "A · 업무", "B" to "B · 휴일", "C" to "C · 미니멀")
                            slots.forEach { (slotId, slotName) ->
                                val saved = layoutPresets.firstOrNull { it.slotId == slotId }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surfaceAlt)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(slotName, color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = if (saved != null) "저장됨 (${saved.blocks.size}개 위젯)" else "비어 있음",
                                            color = if (saved != null) colors.accent else colors.muted,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { onSaveLayoutPreset(slotId, slotName) },
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) { Text("저장", fontSize = 11.sp) }
                                        Button(
                                            onClick = { onLoadLayoutPreset(slotId) },
                                            enabled = saved != null,
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) { Text("불러오기", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }

                        // Smart Time-Based Routine (Auto Light/Dark + Optional Tab)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, if (autoTimeRoutineEnabled) colors.accent else colors.border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("시간대 자동 테마 · 탭 루틴", color = colors.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                    Text("07~19시 라이트 · 19~07시 다크 모드 자동 전환", color = colors.muted, fontSize = 10.5.sp)
                                }
                                Switch(
                                    checked = autoTimeRoutineEnabled,
                                    onCheckedChange = { on -> onUpdateAutoTimeRoutine(on, autoMorningTabId, autoEveningTabId) }
                                )
                            }
                            if (autoTimeRoutineEnabled) {
                                val homeTabs = tabs.filterNot { it.isAppsDrawer }
                                Text("오전·주간 자동 시작 탭", color = colors.muted, fontSize = 11.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                    (listOf("" to "유지") + homeTabs.map { it.id to it.title }).forEach { (id, label) ->
                                        val active = autoMorningTabId == id
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (active) colors.darkCard else colors.surfaceAlt)
                                                .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                                                .clickable { onUpdateAutoTimeRoutine(true, id, autoEveningTabId) }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) { Text(label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 10.5.sp, maxLines = 1) }
                                    }
                                }
                                Text("저녁·야간 자동 시작 탭", color = colors.muted, fontSize = 11.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                    (listOf("" to "유지") + homeTabs.map { it.id to it.title }).forEach { (id, label) ->
                                        val active = autoEveningTabId == id
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (active) colors.darkCard else colors.surfaceAlt)
                                                .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(9.dp))
                                                .clickable { onUpdateAutoTimeRoutine(true, autoMorningTabId, id) }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) { Text(label, color = if (active) colors.darkCardFg else colors.ink, fontSize = 10.5.sp, maxLines = 1) }
                                    }
                                }
                            }
                        }

                        // Tab Management
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("${foldMode.screenName} 화면 탭 (${tabs.size}/6)", color = colors.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("지금 보는 화면의 탭만 바뀝니다. ${foldMode.other.screenName} 화면의 탭은 그대로입니다.", color = colors.muted, fontSize = 12.sp, lineHeight = 17.sp)
                            tabs.forEach { tab ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(tabIconVector(tab.iconKey), null, tint = colors.ink, modifier = Modifier.size(16.dp))
                                        Text(tab.title, color = colors.ink, fontSize = 13.sp)
                                    }
                                    if (!tab.isAppsDrawer && tabs.size > 2) {
                                        IconButton(onClick = { onDeleteTab(tab.id) }, modifier = Modifier.size(26.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, "탭 삭제", tint = colors.muted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                            if (tabs.size < 6) {
                                OutlinedTextField(
                                    value = newTabName,
                                    onValueChange = { newTabName = it },
                                    placeholder = { Text("새 탭 이름", fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(TabIconKey.STAR, TabIconKey.BOOK, TabIconKey.WORK, TabIconKey.MEDIA, TabIconKey.HEART, TabIconKey.FOLDER).forEach { key ->
                                            val active = newTabIcon == key
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(if (active) colors.darkCard else colors.surfaceAlt)
                                                    .clickable { newTabIcon = key },
                                                contentAlignment = Alignment.Center
                                            ) { Icon(tabIconVector(key), null, tint = if (active) colors.darkCardFg else colors.ink, modifier = Modifier.size(16.dp)) }
                                        }
                                    }
                                    Button(
                                        onClick = { onAddTab(newTabName, newTabIcon); newTabName = "" },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.darkCard, contentColor = colors.darkCardFg)
                                    ) { Text("추가", fontSize = 11.sp) }
                                }
                            }
                        }

                        // Fold layout copy & hidden apps restore
                        val copyLabel = "현재 탭을 ${foldMode.other.screenName} 화면으로 복사"
                        OutlinedButton(onClick = { onCopyLayoutToOtherFold(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                            Text(copyLabel, fontSize = 12.sp)
                        }
                        if (hiddenAppCount > 0) {
                            OutlinedButton(onClick = onUnhideAllApps, modifier = Modifier.fillMaxWidth()) {
                                Text("숨긴 앱 ${hiddenAppCount}개 모두 복원", fontSize = 12.sp)
                            }
                        }
                    }

                    SettingsCategoryTab.SYSTEM -> {
                        // GitHub Releases In-App Updater Card
                        val isChecking = appUpdateUi.phase == com.personal.foldbento.data.AppUpdatePhase.CHECKING
                        val isDownloading = appUpdateUi.phase == com.personal.foldbento.data.AppUpdatePhase.DOWNLOADING
                        val hasUpdate = appUpdateUi.latestRelease != null && (
                            appUpdateUi.phase == com.personal.foldbento.data.AppUpdatePhase.AVAILABLE ||
                                appUpdateUi.phase == com.personal.foldbento.data.AppUpdatePhase.DOWNLOADING ||
                                appUpdateUi.phase == com.personal.foldbento.data.AppUpdatePhase.READY_TO_INSTALL ||
                                appUpdateUi.phase == com.personal.foldbento.data.AppUpdatePhase.NEEDS_INSTALL_PERMISSION
                            )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, if (hasUpdate) colors.accent else colors.border, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "GitHub 자동 업데이트 (v${appUpdateUi.currentVersionName.ifBlank { "3.3.0" }})",
                                        color = colors.ink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = appUpdateUi.message.ifBlank { "${appUpdateUi.repoSlug} 연결됨" },
                                        color = if (hasUpdate) colors.accent else colors.muted,
                                        fontSize = 11.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(colors.surfaceAlt)
                                        .border(1.dp, colors.border, RoundedCornerShape(9.dp))
                                        .clickable(enabled = !isChecking && !isDownloading, onClick = onCheckAppUpdate)
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (isChecking) "확인 중..." else "업데이트 확인",
                                        color = colors.ink,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (isDownloading) {
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { appUpdateUi.downloadProgress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                                    color = colors.accent,
                                    trackColor = colors.surfaceAlt
                                )
                            }

                            if (hasUpdate && !isDownloading) {
                                val release = appUpdateUi.latestRelease!!
                                val btnLabel = when (appUpdateUi.phase) {
                                    com.personal.foldbento.data.AppUpdatePhase.READY_TO_INSTALL,
                                    com.personal.foldbento.data.AppUpdatePhase.NEEDS_INSTALL_PERMISSION ->
                                        "${release.tagName} 지금 설치"
                                    else -> "${release.tagName} 다운로드 및 업데이트"
                                }
                                Button(
                                    onClick = onDownloadInstallUpdate,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                                ) {
                                    Text(btnLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Button(
                            onClick = { onDismiss(); onOpenHomeSettings() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentFg)
                        ) { Text("안드로이드 기본 홈 앱 설정 열기", fontSize = 12.sp, fontWeight = FontWeight.Bold) }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f)) { Text("백업 저장", fontSize = 12.sp) }
                            OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) { Text("백업 복원", fontSize = 12.sp) }
                        }

                        if (!confirmPresetReset) {
                            OutlinedButton(
                                onClick = { confirmPresetReset = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("BAUMAN 기본 레이아웃으로 초기화", fontSize = 12.sp, color = Color(0xFFEF4444))
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x1AEF4444))
                                    .border(1.dp, Color(0x66EF4444), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("현재 배치를 초기화할까요?", color = colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { confirmPresetReset = false }) { Text("취소", fontSize = 11.sp) }
                                    Button(
                                        onClick = { confirmPresetReset = false; onResetAulumuDefault(); onDismiss() },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444), contentColor = Color.White)
                                    ) { Text("초기화", fontSize = 11.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
