package com.personal.foldbento.simple

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.provider.MediaStore
import android.provider.Telephony
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.personal.foldbento.data.KoreanSearchUtil
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.InstalledApp
import com.personal.foldbento.model.SimpleModeSettings
import com.personal.foldbento.model.SimpleStyle
import com.personal.foldbento.theme.LocalSystemBarIcons
import com.personal.foldbento.theme.SystemBarIcons
import com.personal.foldbento.ui.AppIconImage
import com.personal.foldbento.voice.NearbyPlacesPopup
import com.personal.foldbento.voice.PendingCalendarMutation
import kotlinx.coroutines.delay
import java.time.LocalDateTime

internal enum class SimplePage { HOME, DRAWER, PICKER, MORI }

/** Time rounded to the minute it is read in; refreshed on every minute while visible. */
@Composable
internal fun rememberMinute(): LocalDateTime {
    val owner = LocalLifecycleOwner.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = LocalDateTime.now()
                delay(60_000L - (now.second * 1000L + now.nano / 1_000_000L) + 20L)
            }
        }
    }
    return now
}

@Composable
internal fun rememberBatteryLevel(): Int? {
    val context = LocalContext.current
    var level by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(context) {
        fun read(intent: Intent?) {
            val raw = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (raw >= 0 && scale > 0) level = raw * 100 / scale
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = read(intent)
        }
        read(
            ContextCompat.registerReceiver(
                context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return level
}

private fun Context.start(intent: Intent): Boolean =
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

internal fun openDialer(context: Context) = context.start(Intent(Intent.ACTION_DIAL))

internal fun openMessages(context: Context): Boolean {
    val own = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()
        ?.let { context.packageManager.getLaunchIntentForPackage(it) }
    return (own != null && context.start(own)) ||
        context.start(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING))
}

internal fun openCamera(context: Context) = context.start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))

/** The whole simple mode: chosen screen, app drawer, screen picker and the talk page. */
@Composable
internal fun SimpleModeScreen(
    settings: SimpleModeSettings,
    page: SimplePage,
    onPage: (SimplePage) -> Unit,
    foldMode: FoldMode,
    ui: SimpleUi,
    actions: SimpleActions,
    apps: List<InstalledApp>,
    hiddenPackages: List<String>,
    updateLabel: String?,
    onUpdate: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onChoose: (SimpleModeSettings) -> Unit,
    onLeave: () -> Unit,
    onPullDown: () -> Unit,
    /** The settings lie on top and choose the colour of the status bar icons. */
    covered: Boolean = false,
    talk: @Composable (SimplePalette) -> Unit
) {
    val palette = simplePalette(settings.style, settings.alt)
    val bars = LocalSystemBarIcons.current
    val wanted = if (covered) null else when (page) {
        SimplePage.HOME -> palette.icons
        SimplePage.PICKER -> SystemBarIcons(darkStatus = false, darkNavigation = false)
        else -> isLight(palette.bg).let { SystemBarIcons(it, it) }
    }
    DisposableEffect(wanted) {
        bars.value = wanted
        onDispose { bars.value = null }
    }
    BackHandler { if (page != SimplePage.HOME) onPage(SimplePage.HOME) }

    val haptic = LocalHapticFeedback.current
    val latestPage by rememberUpdatedState(onPage)
    val latestPull by rememberUpdatedState(onPullDown)
    Box(Modifier.fillMaxSize().background(palette.bg)) {
        SimpleHome(
            settings.style, settings.alt, foldMode, ui, actions,
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestPage(SimplePage.PICKER)
                    })
                }
                .pointerInput(Unit) {
                    var drag = 0f
                    val need = 64.dp.toPx()
                    detectVerticalDragGestures(
                        onDragStart = { drag = 0f },
                        onDragEnd = {
                            if (drag < -need) latestPage(SimplePage.DRAWER) else if (drag > need) latestPull()
                        }
                    ) { change, amount -> change.consume(); drag += amount }
                }
        )
        when (page) {
            SimplePage.HOME -> Unit
            SimplePage.DRAWER -> SimpleDrawer(
                palette, apps, hiddenPackages, updateLabel, onUpdate,
                onLaunch = onLaunchApp, onAppInfo = onAppInfo,
                onPicker = { onPage(SimplePage.PICKER) }, onLeave = onLeave, onClose = { onPage(SimplePage.HOME) }
            )
            SimplePage.PICKER -> SimplePicker(settings, foldMode, ui, actions.friend, onChoose, onLeave) { onPage(SimplePage.HOME) }
            SimplePage.MORI -> talk(palette)
        }
    }
}

internal fun isLight(color: Color): Boolean = color.red * 0.299f + color.green * 0.587f + color.blue * 0.114f > 0.55f

/** Full-screen layer that keeps touches away from the screen below it. */
@Composable
private fun Layer(color: Color, content: @Composable () -> Unit) = Box(
    Modifier.fillMaxSize().background(color)
        .pointerInput(Unit) { detectTapGestures { } }
        .windowInsetsPadding(WindowInsets.statusBars)
        .windowInsetsPadding(WindowInsets.navigationBars)
) { content() }

@Composable
private fun CloseTap(ink: Color, label: String, onClick: () -> Unit) = Box(
    Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = label, onClick = onClick),
    contentAlignment = Alignment.Center
) { Icon(Icons.Rounded.Close, label, tint = ink, modifier = Modifier.size(26.dp)) }

@Composable
private fun WideButton(text: String, back: Color, ink: Color, modifier: Modifier = Modifier, outline: Color? = null, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 52.dp).clip(CircleShape).background(back)
        .then(if (outline != null) Modifier.border(1.5.dp, outline, CircleShape) else Modifier)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
    contentAlignment = Alignment.Center
) { Text(text, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SimpleDrawer(
    p: SimplePalette,
    apps: List<InstalledApp>,
    hiddenPackages: List<String>,
    updateLabel: String?,
    onUpdate: () -> Unit,
    onLaunch: (InstalledApp) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onPicker: () -> Unit,
    onLeave: () -> Unit,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current
    val shown = remember(apps, hiddenPackages, query) {
        apps.filter { it.packageName !in hiddenPackages && KoreanSearchUtil.matches(it.label, query, it.packageName) }
    }
    Layer(p.bg) {
        Column(
            Modifier.fillMaxSize().imePadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("모든 앱", color = p.ink, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                CloseTap(p.ink, "앱서랍 닫기", onClose)
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).border(1.5.dp, p.ink, CircleShape).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Search, null, tint = p.ink, modifier = Modifier.size(22.dp))
                Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    if (query.isEmpty()) Text("앱 찾기", color = p.sub, fontSize = 17.sp)
                    BasicTextField(
                        query, { query = it }, singleLine = true,
                        textStyle = TextStyle(color = p.ink, fontSize = 17.sp), cursorBrush = SolidColor(p.ink),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { if (query.isNotBlank()) shown.firstOrNull()?.let(onLaunch) }),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "앱 찾기" }
                    )
                }
            }
            LazyVerticalGrid(
                GridCells.Adaptive(78.dp), Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(shown, key = { it.packageName + it.activityName }) { app ->
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onLongClickLabel = "앱 정보",
                                onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onAppInfo(app) },
                                onClick = { onLaunch(app) }
                            ).padding(vertical = 8.dp, horizontal = 2.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(Modifier.clearAndSetSemantics { }) { AppIconImage(app.icon, app.label, 50.dp) }
                        Text(app.label, color = p.ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (shown.isEmpty()) Text("찾는 앱이 없어요", color = p.sub, fontSize = 15.sp)
            if (updateLabel != null) WideButton(updateLabel, p.accent, p.accentInk, Modifier.fillMaxWidth(), onClick = onUpdate)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WideButton("심플모드 바꾸기", p.ink, p.bg, Modifier.weight(1f), onClick = onPicker)
                WideButton("기본 홈으로", Color.Transparent, p.ink, Modifier.weight(1f), outline = p.ink, onClick = onLeave)
            }
        }
    }
}

private val PickerBg = Color(0xFF17181B)
private val PickerSub = Color(0xFFC3C6CC)

/** Choose a screen and its colour with a live preview. Nothing changes until the button is pressed. */
@Composable
internal fun SimplePicker(
    current: SimpleModeSettings,
    foldMode: FoldMode,
    ui: SimpleUi,
    friend: String,
    onChoose: (SimpleModeSettings) -> Unit,
    onLeave: () -> Unit,
    onClose: () -> Unit
) {
    var style by remember { mutableStateOf(current.style) }
    var alt by remember { mutableStateOf(current.alt) }
    Layer(PickerBg) {
        Column(
            Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("심플모드 고르기", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                CloseTap(Color.White, "닫기", onClose)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val ratio = if (foldMode == FoldMode.MAIN) 1.15f else 390f / 844f
                val h = minOf(maxHeight, maxWidth / ratio)
                SimpleHome(
                    style, alt, foldMode, ui, remember(friend) { SimpleActions(friend = friend) },
                    Modifier.size(h * ratio, h).clip(RoundedCornerShape(26.dp)).clearAndSetSemantics { },
                    preview = true
                )
                // The preview is a picture: its buttons must not react.
                Box(Modifier.size(h * ratio, h).pointerInput(Unit) { detectTapGestures { } })
            }
            Text(style.hint, color = PickerSub, fontSize = 15.sp)
            Column(Modifier.widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SimpleStyle.entries.forEach { s -> Choice(s.label, s == style, Modifier.weight(1f)) { style = s } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("기본 색", !alt, Modifier.weight(1f)) { alt = false }
                    Choice("다른 색", alt, Modifier.weight(1f)) { alt = true }
                }
                WideButton(
                    "${style.label} 쓰기", Color(0xFFF5AC50), Color(0xFF14313B), Modifier.fillMaxWidth()
                ) { onChoose(SimpleModeSettings(enabled = true, style = style, alt = alt)) }
                if (current.enabled) WideButton(
                    "기본 홈으로 돌아가기", Color.Transparent, Color.White, Modifier.fillMaxWidth(), onClick = onLeave
                )
            }
        }
    }
}

@Composable
private fun Choice(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) = WideButton(
    text, if (on) Color.White else Color.Transparent, if (on) PickerBg else Color.White,
    modifier.semantics { selected = on }, outline = Color.White, onClick = onClick
)

/** Talk page: the avatar card with the approvals and places a conversation may bring up. */
@Composable
internal fun SimpleTalkPage(
    p: SimplePalette,
    name: String,
    statusText: String,
    pending: PendingCalendarMutation?,
    places: NearbyPlacesPopup?,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDismissPlaces: () -> Unit,
    onClose: () -> Unit,
    avatar: @Composable () -> Unit
) {
    val context = LocalContext.current
    Layer(p.bg) {
        Column(
            Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(name, color = p.ink, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                CloseTap(p.ink, "대화 끝내고 닫기", onClose)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.width(minOf(maxWidth, maxHeight * 0.75f))) { avatar() }
            }
            Text(
                statusText, color = p.ink, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis
            )
            if (pending != null) Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.card).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("${pending.action.labelKr} 승인 요청", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(pending.summaryKr, color = p.ink, fontSize = 16.sp, lineHeight = 23.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WideButton("허용", p.accent, p.accentInk, Modifier.weight(1f), onClick = onApprove)
                    WideButton("취소", Color.Transparent, p.ink, Modifier.weight(1f), outline = p.ink, onClick = onReject)
                }
            } else if (places != null && places.items.isNotEmpty()) Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.card)
                    .heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("${places.regionName} ${places.queryTopic}", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    CloseTap(p.ink, "장소 닫기", onDismissPlaces)
                }
                places.items.forEach { place ->
                    Column(
                        Modifier.fillMaxWidth().clickable(onClickLabel = "지도에서 보기") {
                            context.start(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(place.mapQuery))))
                        }.padding(vertical = 8.dp)
                    ) {
                        Text(place.name, color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        val more = listOf(place.category, place.distanceHint, place.highlight).filter { it.isNotBlank() }
                        if (more.isNotEmpty()) Text(more.joinToString(" · "), color = p.sub, fontSize = 14.sp)
                    }
                }
            }
            Spacer(Modifier.height(0.dp))
        }
    }
}
