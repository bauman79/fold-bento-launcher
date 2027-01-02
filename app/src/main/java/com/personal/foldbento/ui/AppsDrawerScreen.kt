package com.personal.foldbento.ui

import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.personal.foldbento.data.KoreanSearchUtil
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.InstalledApp
import com.personal.foldbento.theme.LocalBentoColors

private object AppIconBitmapCache {
    private val cache = LruCache<Int, ImageBitmap>(200)

    fun getOrRender(drawable: Drawable): ImageBitmap? {
        val key = System.identityHashCode(drawable)
        cache.get(key)?.let { return it }
        val rendered = runCatching { drawable.toBitmap(96, 96).asImageBitmap() }.getOrNull() ?: return null
        cache.put(key, rendered)
        return rendered
    }
}

val LocalMonochromeAppIcons = androidx.compose.runtime.compositionLocalOf { false }

private val MONOCHROME_ICON_FILTER = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
    androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }
)

@Composable
fun AppIconImage(
    drawable: Drawable?,
    label: String,
    size: Dp = 44.dp
) {
    val colors = LocalBentoColors.current
    val monochrome = LocalMonochromeAppIcons.current
    val imageBitmap: ImageBitmap? = remember(drawable) {
        drawable?.let { AppIconBitmapCache.getOrRender(it) }
    }
    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
            contentDescription = label,
            colorFilter = if (monochrome) MONOCHROME_ICON_FILTER else null,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(14.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label.take(1).uppercase(),
                color = colors.ink,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppsDrawerScreen(
    apps: List<InstalledApp>,
    foldMode: FoldMode,
    recentPackages: List<String> = emptyList(),
    hiddenPackages: List<String> = emptyList(),
    onLaunchApp: (InstalledApp) -> Unit,
    onPinToHome: (InstalledApp) -> Unit,
    onOpenAppInfo: (InstalledApp) -> Unit,
    onUninstallApp: (InstalledApp) -> Unit,
    onToggleHideApp: (InstalledApp) -> Unit = {},
    onUnhideAllApps: () -> Unit = {}
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var isSearchActive by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    val hiddenSet = remember(hiddenPackages) { hiddenPackages.toSet() }
    val visibleApps = remember(apps, hiddenSet) { apps.filterNot { it.packageName in hiddenSet } }
    val appsByPkg = remember(apps) { apps.associateBy { it.packageName } }
    val recentApps = remember(recentPackages, appsByPkg, hiddenSet) {
        recentPackages.filterNot { it in hiddenSet }.mapNotNull { appsByPkg[it] }.take(if (foldMode == FoldMode.MAIN) 6 else 5)
    }
    val filtered = remember(visibleApps, query) {
        if (query.isBlank()) visibleApps else visibleApps.filter { KoreanSearchUtil.matches(it.label, query, it.packageName) }
    }
    val columns = if (foldMode == FoldMode.MAIN) 5 else 4
    val endPadding = if (foldMode == FoldMode.MAIN) 80.dp else 16.dp
    val bottomPadding = if (foldMode == FoldMode.MAIN) 28.dp else 110.dp

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            runCatching { searchFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = endPadding)
    ) {
        Spacer(Modifier.height(6.dp))
        // Minimal search capsule (tap-to-type so keyboard never auto-pops!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                .clickable(enabled = !isSearchActive) { isSearchActive = true }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "검색",
                tint = colors.muted,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (!isSearchActive) {
                    Text(
                        text = "앱 검색 (초성 지원: ㅋㅌ, ㄴㅇㅂ...)",
                        color = colors.muted,
                        fontSize = 16.sp
                    )
                } else {
                    if (query.isEmpty()) {
                        Text(
                            text = "앱 이름 또는 초성 입력...",
                            color = colors.muted,
                            fontSize = 16.sp
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.ink, fontSize = 16.sp),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                    )
                }
            }
            if (isSearchActive || query.isNotEmpty()) {
                IconButton(
                    onClick = {
                        query = ""
                        isSearchActive = false
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "닫기",
                        tint = colors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (query.isEmpty() && recentApps.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (colors.isMatrix) "RECENT // 최근 실행" else "최근 실행한 앱",
                color = colors.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                recentApps.forEach { app ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = { onLaunchApp(app) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPinToHome(app)
                                }
                            )
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppIconImage(drawable = app.icon, label = app.label, size = 36.dp)
                        Spacer(Modifier.height(4.dp))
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
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "전체 앱 ${filtered.size}개 · 길게 눌러 고정·숨김·삭제",
                color = colors.muted,
                fontSize = 14.sp
            )
            if (hiddenPackages.isNotEmpty()) {
                Text(
                    text = "숨긴 앱 ${hiddenPackages.size}개 복원",
                    color = colors.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .combinedClickable(onClick = onUnhideAllApps)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.packageName }) { app ->
                var menuOpen by remember { mutableStateOf(false) }
                Box {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                            .combinedClickable(
                                onClick = { onLaunchApp(app) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuOpen = true
                                }
                            )
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppIconImage(drawable = app.icon, label = app.label, size = 42.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = app.label,
                            color = colors.ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = if (colors.isDark) Color(0xFF252A36) else Color(0xFFFFFFFF)
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            text = { Text("홈 화면에 고정") },
                            onClick = {
                                menuOpen = false
                                onPinToHome(app)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            text = { Text("앱 정보") },
                            onClick = {
                                menuOpen = false
                                onOpenAppInfo(app)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            text = { Text("앱 서랍에서 숨기기") },
                            onClick = {
                                menuOpen = false
                                onToggleHideApp(app)
                            }
                        )
                        if (app.canUninstall) {
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFD9534F),
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                text = {
                                    Text(
                                        text = "앱 삭제",
                                        color = Color(0xFFD9534F),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onUninstallApp(app)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
