package com.personal.foldbento.simple

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Dehaze
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.SentimentSatisfiedAlt
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.data.WeatherSnapshot
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.SimpleStyle
import com.personal.foldbento.theme.SystemBarIcons
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle as DayNameStyle
import java.util.Locale

/** Colours of one simple screen. [top] is the surface behind the clock. */
internal data class SimplePalette(
    val bg: Color,
    val ink: Color,
    val sub: Color,
    val top: Color,
    val topInk: Color,
    val card: Color,
    val accent: Color,
    val accentInk: Color,
    val soft: Color,
    val low: Color,
    val dock: Color,
    val line: Color,
    val icons: SystemBarIcons
)

private fun c(hex: Long) = Color(0xFF000000 or hex)

internal fun simplePalette(style: SimpleStyle, alt: Boolean): SimplePalette = when (style) {
    SimpleStyle.DAY -> if (!alt) SimplePalette(
        bg = c(0xF5F7F8), ink = c(0x153F4E), sub = c(0x54707A), top = c(0x17495A), topInk = c(0xFFFFFF),
        card = c(0xFFFFFF), accent = c(0xF5AC50), accentInk = c(0x14313B), soft = c(0xFDEEDD),
        low = c(0xF5AC50), dock = c(0x14313B), line = c(0xB45F00), icons = SystemBarIcons(true, true)
    ) else SimplePalette(
        bg = c(0x0F2830), ink = c(0xF3F7F8), sub = c(0xA9C1C9), top = c(0xF5AC50), topInk = c(0x14313B),
        card = c(0x183741), accent = c(0xF5AC50), accentInk = c(0x14313B), soft = c(0x1D414D),
        low = c(0x14313B), dock = c(0xFFFFFF), line = c(0xF5AC50), icons = SystemBarIcons(false, false)
    )
    SimpleStyle.PIECE -> if (!alt) SimplePalette(
        bg = c(0x221F19), ink = c(0xFFFFFF), sub = c(0xE5D9B6), top = c(0xF4B50F), topInk = c(0x1C1808),
        card = c(0x4F4018), accent = c(0xF8C437), accentInk = c(0x1C1808), soft = c(0x4F4018),
        low = c(0x3D3C3B), dock = c(0x565453), line = c(0xF8C437), icons = SystemBarIcons(true, false)
    ) else SimplePalette(
        bg = c(0x12172B), ink = c(0xFFFFFF), sub = c(0xCDD8FF), top = c(0x86A6FF), topInk = c(0x0C1230),
        card = c(0x2A3A72), accent = c(0x9DB7FF), accentInk = c(0x0C1230), soft = c(0x2A3A72),
        low = c(0x262D49), dock = c(0x3B4468), line = c(0x9DB7FF), icons = SystemBarIcons(true, false)
    )
    SimpleStyle.SAY -> if (!alt) SimplePalette(
        bg = c(0xFFFFFF), ink = c(0x1C1508), sub = c(0x5C5548), top = c(0xFF9A0A), topInk = c(0x1C1508),
        card = c(0xECECF0), accent = c(0xFF9A0A), accentInk = c(0x1C1508), soft = c(0xECECF0),
        low = c(0xFFFFFF), dock = c(0xECECF0), line = c(0x1C1508), icons = SystemBarIcons(true, true)
    ) else SimplePalette(
        bg = c(0xF2F4F3), ink = c(0x10221D), sub = c(0x4A5E57), top = c(0x12604F), topInk = c(0xFFFFFF),
        card = c(0xDBE3E0), accent = c(0x12604F), accentInk = c(0xFFFFFF), soft = c(0xDBE3E0),
        low = c(0xF2F4F3), dock = c(0xDBE3E0), line = c(0xFFFFFF), icons = SystemBarIcons(false, true)
    )
}

/** Real values shown on the screens. A missing value is left out, never replaced by a sample. */
internal data class SimpleUi(
    val now: LocalDateTime,
    val schedule: SimpleSchedule,
    val calendarReady: Boolean,
    val weather: WeatherSnapshot?,
    val battery: Int?,
    val playing: Boolean,
    val musicApp: String?
) {
    val weatherOk: WeatherSnapshot? get() = weather?.takeIf { it.loaded }
}

internal class SimpleActions(
    val drawer: () -> Unit = {},
    val phone: () -> Unit = {},
    val message: () -> Unit = {},
    val camera: () -> Unit = {},
    val mori: () -> Unit = {},
    val friend: String = "모리",
    /** Opens the calendar, or asks for access to it. */
    val calendar: () -> Unit = {},
    val playPause: () -> Unit = {},
    val nextTrack: () -> Unit = {},
    val openMusic: () -> Unit = {}
)

private val LocalEdges = staticCompositionLocalOf { 36.dp to 20.dp }

/**
 * Lays a screen out on a canvas of at least [minW] x [minH] and scales it to the real size, so the
 * fixed composition fits every phone, both fold states and the small preview alike.
 */
@Composable
private fun SimpleCanvas(
    minW: Dp,
    minH: Dp,
    preview: Boolean,
    modifier: Modifier,
    content: @Composable BoxScope.(w: Dp, h: Dp) -> Unit
) {
    BoxWithConstraints(modifier) {
        val scale = minOf(maxWidth / minW, maxHeight / minH).coerceAtMost(1.15f)
        val outer = LocalDensity.current
        val inner = Density(outer.density * scale, if (preview) 1f else outer.fontScale.coerceAtMost(1.15f))
        val edges = if (preview) 36.dp to 20.dp else with(inner) {
            WindowInsets.statusBars.getTop(inner).toDp() to WindowInsets.navigationBars.getBottom(inner).toDp()
        }
        val w = maxWidth / scale
        val h = maxHeight / scale
        CompositionLocalProvider(LocalDensity provides inner, LocalEdges provides edges) {
            Box(Modifier.fillMaxSize()) { content(w, h) }
        }
    }
}

@Composable
internal fun SimpleHome(
    style: SimpleStyle,
    alt: Boolean,
    foldMode: FoldMode,
    ui: SimpleUi,
    actions: SimpleActions,
    modifier: Modifier = Modifier,
    preview: Boolean = false
) {
    val p = simplePalette(style, alt)
    CompositionLocalProvider(LocalContentColor provides p.ink) {
        BoxWithConstraints(modifier.background(p.bg)) {
            val open = foldMode == FoldMode.MAIN
            val (minW, minH) = when {
                !open -> 390.dp to 844.dp
                maxWidth >= maxHeight -> 820.dp to 660.dp
                else -> 680.dp to 860.dp
            }
            SimpleCanvas(minW, minH, preview, Modifier.fillMaxSize()) { w, h ->
                when (style) {
                    SimpleStyle.DAY -> if (open) DayOpen(p, ui, actions) else DayCover(p, ui, actions)
                    SimpleStyle.PIECE -> if (open) PieceOpen(p, ui, actions, w, h) else PieceCover(p, ui, actions, w, h)
                    SimpleStyle.SAY -> if (open) SayOpen(p, ui, actions, w, h) else SayCover(p, ui, actions, w, h)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- shared parts

/** Text that must keep its place in the composition: sized in dp, so it ignores the font setting. */
@Composable
private fun Big(text: String, size: Dp, modifier: Modifier = Modifier, color: Color = Color.Unspecified, weight: FontWeight = FontWeight.Medium) {
    val sp = with(LocalDensity.current) { size.toSp() }
    Text(
        text, modifier, color = color, maxLines = 1, softWrap = false,
        style = TextStyle(
            fontSize = sp, lineHeight = sp * 1.1f, fontWeight = weight, letterSpacing = sp * -0.02f,
            fontFeatureSettings = "tnum"
        )
    )
}

@Composable
private fun T(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    weight: FontWeight = FontWeight.Normal,
    lines: Int = 1,
    align: TextAlign? = null
) = Text(
    if (lines > 1) keepWords(text) else text, modifier, color = color, maxLines = lines, overflow = TextOverflow.Ellipsis, textAlign = align,
    style = TextStyle(fontSize = size, lineHeight = size * 1.35f, fontWeight = weight)
)

@Composable
private fun IconTap(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.Unspecified,
    box: Dp = 52.dp,
    size: Dp = 26.dp,
    back: Color = Color.Transparent
) {
    Box(
        Modifier.size(box).clip(CircleShape).background(back).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = if (tint == Color.Unspecified) LocalContentColor.current else tint, modifier = Modifier.size(size))
    }
}

private fun weatherIcon(w: WeatherSnapshot): ImageVector = when (w.conditionKr) {
    "대체로 맑음" -> Icons.Outlined.WbCloudy
    "흐림" -> Icons.Outlined.Cloud
    "안개" -> Icons.Outlined.Dehaze
    "이슬비", "비" -> Icons.Outlined.WaterDrop
    "눈" -> Icons.Outlined.AcUnit
    "뇌우" -> Icons.Outlined.Thunderstorm
    else -> Icons.Outlined.WbSunny
}

private fun musicState(ui: SimpleUi) = if (ui.playing) "재생 중" else "멈춤"

private const val CONNECT = "캘린더를 연결하면 일정이 보여요"

// ---------------------------------------------------------------- 하루

@Composable
private fun DayHead(ui: SimpleUi) = Column {
    Big(clockText(ui.now), 56.dp)
    T(if (ui.calendarReady) remainingLine(ui.schedule) else dateLine(ui.now.toLocalDate()), 18.sp, weight = FontWeight.Medium)
}

@Composable
private fun DayDock(p: SimplePalette, a: SimpleActions) = Row(
    Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically
) {
    IconTap(Icons.Outlined.Phone, "전화", a.phone)
    IconTap(Icons.Outlined.ChatBubbleOutline, "메시지", a.message)
    IconTap(Icons.Outlined.Apps, "앱서랍 열기", a.drawer, tint = p.accentInk, box = 64.dp, size = 30.dp, back = p.accent)
    IconTap(Icons.Outlined.PhotoCamera, "카메라", a.camera)
    IconTap(Icons.Outlined.SentimentSatisfiedAlt, "${a.friend} 대화", a.mori)
}

@Composable
private fun HeroTitle(ui: SimpleUi, withCity: Boolean) = Row(
    Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically
) {
    T("${ui.now.monthValue}월", 19.sp, weight = FontWeight.SemiBold)
    ui.weatherOk?.let { T(listOfNotNull(it.cityName.takeIf { withCity }, it.conditionKr, "${it.tempC}°").joinToString(" "), 16.sp) }
}

@Composable
private fun DayNumber(p: SimplePalette, n: Int, today: Boolean, size: Dp) = Box(
    Modifier.size(size).clip(CircleShape).background(if (today) p.low else Color.Transparent),
    contentAlignment = Alignment.Center
) {
    T("$n", 17.sp, color = if (today) p.dock else Color.Unspecified, weight = if (today) FontWeight.Bold else FontWeight.Medium)
}

@Composable
private fun DayCover(p: SimplePalette, ui: SimpleUi, a: SimpleActions) {
    val (top, bottom) = LocalEdges.current
    Column(
        Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = top + 16.dp, bottom = bottom + 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        DayHead(ui)
        CompositionLocalProvider(LocalContentColor provides p.topInk) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(p.top)
                    .clickable(onClickLabel = "캘린더 열기", onClick = a.calendar)
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HeroTitle(ui, withCity = false)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    val today = ui.now.toLocalDate()
                    repeat(5) { i ->
                        val d = today.plusDays(i.toLong())
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            T(d.dayOfWeek.getDisplayName(DayNameStyle.SHORT, Locale.KOREAN), 15.sp)
                            DayNumber(p, d.dayOfMonth, i == 0, 42.dp)
                        }
                    }
                }
            }
        }
        DayTimeline(p, ui, a, Modifier.weight(1f))
        DayDock(p, a)
    }
}

@Composable
private fun DayTimeline(p: SimplePalette, ui: SimpleUi, a: SimpleActions, modifier: Modifier) {
    val scroll = rememberScrollState()
    Column(
        modifier.fillMaxWidth().verticalScroll(scroll, enabled = scroll.maxValue > 0),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!ui.calendarReady) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.soft)
                    .clickable(onClick = a.calendar).padding(18.dp)
            ) { T("$CONNECT. 눌러서 연결하기", 16.sp, weight = FontWeight.SemiBold, lines = 2) }
            return@Column
        }
        val before = ui.schedule.today.filter { it.allDay || !it.start.isAfter(ui.now) }
        before.forEach { EventRow(p, it, p.soft, a) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            T(clockText(ui.now), 15.sp, Modifier.width(48.dp), p.line, FontWeight.SemiBold)
            Box(Modifier.size(9.dp).border(2.dp, p.line, CircleShape))
            Box(Modifier.weight(1f).height(2.dp).background(p.line))
        }
        (ui.schedule.today - before.toSet()).forEachIndexed { i, e -> EventRow(p, e, if (i == 0) p.soft else p.card, a) }
        ui.schedule.laterDate?.let { d ->
            val day = if (d == ui.now.toLocalDate().plusDays(1)) "내일 " else ""
            T(day + dateLine(d), 15.sp, Modifier.padding(top = 6.dp), p.sub, FontWeight.SemiBold)
            ui.schedule.later.forEach { EventRow(p, it, p.card, a) }
        }
    }
}

@Composable
private fun EventRow(p: SimplePalette, e: SimpleEvent, back: Color, a: SimpleActions) = Row(
    horizontalArrangement = Arrangement.spacedBy(14.dp)
) {
    T(if (e.allDay) "종일" else clockText(e.start), 15.sp, Modifier.width(48.dp).padding(top = 13.dp), p.sub)
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(back)
            .clickable(onClickLabel = "캘린더 열기", onClick = a.calendar)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        T(e.title, 17.sp, weight = FontWeight.SemiBold, lines = 2)
        val detail = listOfNotNull(durationLine(e).takeUnless { e.allDay }, e.place.takeIf { it.isNotBlank() })
        if (detail.isNotEmpty()) T(detail.joinToString(" · "), 14.sp, color = p.sub)
    }
}

@Composable
private fun DayOpen(p: SimplePalette, ui: SimpleUi, a: SimpleActions) {
    val (top, bottom) = LocalEdges.current
    Row(
        Modifier.fillMaxSize().padding(start = 36.dp, end = 36.dp, top = top + 18.dp, bottom = bottom + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(36.dp)
    ) {
        val scroll = rememberScrollState()
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll, enabled = scroll.maxValue > 0),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            DayHead(ui)
            CompositionLocalProvider(LocalContentColor provides p.topInk) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(p.top)
                        .clickable(onClickLabel = "캘린더 열기", onClick = a.calendar).padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroTitle(ui, withCity = true)
                    Month(p, ui.now.toLocalDate())
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ui.battery?.let {
                    Column(Modifier.weight(1f).height(92.dp).clip(RoundedCornerShape(24.dp)).background(p.soft).padding(horizontal = 16.dp, vertical = 14.dp)) {
                        T("배터리", 15.sp)
                        Big("$it%", 32.dp)
                    }
                }
                Row(
                    Modifier.weight(1.4f).height(92.dp).clip(RoundedCornerShape(24.dp)).background(p.card)
                        .clickable(onClickLabel = "음악 앱 열기", onClick = a.openMusic).padding(start = 16.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        T(ui.musicApp ?: "음악", 15.sp, weight = FontWeight.SemiBold, lines = 2)
                        T(musicState(ui), 14.sp, color = p.sub)
                    }
                    PlayButton(p, ui, a)
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            T(dateLine(ui.now.toLocalDate()), 22.sp, Modifier.padding(top = 14.dp), weight = FontWeight.SemiBold)
            DayTimeline(p, ui, a, Modifier.weight(1f))
            DayDock(p, a)
        }
    }
}

@Composable
private fun Month(p: SimplePalette, today: LocalDate) = Column {
    Row(Modifier.fillMaxWidth()) {
        DayOfWeek.entries.forEach {
            T(it.getDisplayName(DayNameStyle.SHORT, Locale.KOREAN), 14.sp, Modifier.weight(1f), align = TextAlign.Center)
        }
    }
    val first = today.withDayOfMonth(1)
    val lead = first.dayOfWeek.value - 1
    val weeks = (lead + today.lengthOfMonth() + 6) / 7
    repeat(weeks) { w ->
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { i ->
                val n = w * 7 + i - lead + 1
                Box(Modifier.weight(1f).height(41.dp), contentAlignment = Alignment.Center) {
                    if (n in 1..today.lengthOfMonth()) DayNumber(p, n, n == today.dayOfMonth, 38.dp)
                }
            }
        }
    }
}

@Composable
private fun PlayButton(p: SimplePalette, ui: SimpleUi, a: SimpleActions) = IconTap(
    if (ui.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
    if (ui.playing) "일시정지" else "재생", a.playPause, tint = p.accentInk, back = p.accent
)

// ---------------------------------------------------------------- 조각

/** Shape filled from the top; its left part ends at [left], its right part at [right]. */
private fun topPiece(w: Float, step: Float, left: Float, right: Float, r: Float) = Path().apply {
    moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, right - r)
    quadraticTo(w, right, w - r, right); lineTo(step + r, right)
    quadraticTo(step, right, step, right + r); lineTo(step, left - r)
    quadraticTo(step, left, step - r, left); lineTo(r, left)
    quadraticTo(0f, left, 0f, left - r); close()
}

/** Shape filled from the bottom with its edge at [left], then [right]. */
private fun lowPiece(w: Float, h: Float, step: Float, left: Float, right: Float, r: Float) = Path().apply {
    val mid = (left + right) / 2
    moveTo(0f, h); lineTo(0f, left + r)
    quadraticTo(0f, left, r, left); lineTo(step - r, left)
    quadraticTo(step, left, step, mid)
    quadraticTo(step, right, step + r, right); lineTo(w - r, right)
    quadraticTo(w, right, w, right + r); lineTo(w, h); close()
}

@Composable
private fun PieceDock(p: SimplePalette, a: SimpleActions, modifier: Modifier) = Row(
    modifier.height(72.dp).clip(CircleShape).background(p.dock).padding(horizontal = 10.dp),
    Arrangement.SpaceEvenly, Alignment.CenterVertically
) {
    IconTap(Icons.Outlined.Phone, "전화", a.phone)
    IconTap(Icons.Outlined.ChatBubbleOutline, "메시지", a.message)
    IconTap(Icons.Outlined.SentimentSatisfiedAlt, "${a.friend} 대화", a.mori, tint = p.accent, size = 30.dp)
    IconTap(Icons.Outlined.PhotoCamera, "카메라", a.camera)
    IconTap(Icons.Outlined.Apps, "앱서랍 열기", a.drawer)
}

@Composable
private fun WeatherPiece(p: SimplePalette, ui: SimpleUi, modifier: Modifier) = Column(
    modifier.clip(RoundedCornerShape(28.dp)).background(p.card).padding(20.dp),
    verticalArrangement = Arrangement.SpaceBetween
) {
    val w = ui.weatherOk
    Icon(w?.let(::weatherIcon) ?: Icons.Outlined.Cloud, null, tint = p.accent, modifier = Modifier.size(50.dp))
    if (w == null) T("날씨를 아직 받지 못했어요", 15.sp, color = p.sub, lines = 2)
    else Column {
        Big("${w.tempC}°", 46.dp, weight = FontWeight.SemiBold)
        T("${w.conditionKr} · ${w.cityName}", 15.sp, color = p.sub)
    }
}

@Composable
private fun MusicPiece(p: SimplePalette, ui: SimpleUi, a: SimpleActions, modifier: Modifier) = Column(
    modifier.clip(RoundedCornerShape(28.dp)).background(p.card).padding(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceBetween
) {
    Box(
        Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp)).background(p.top)
            .clickable(onClickLabel = "음악 앱 열기", onClick = a.openMusic),
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Outlined.MusicNote, null, tint = p.topInk, modifier = Modifier.size(42.dp)) }
    Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        T(ui.musicApp ?: "음악", 15.sp, weight = FontWeight.SemiBold, lines = 2, align = TextAlign.Center)
        T(musicState(ui), 13.sp, color = p.sub)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        PlayButton(p, ui, a)
        IconTap(Icons.Rounded.SkipNext, "다음 곡", a.nextTrack, box = 42.dp)
    }
}

@Composable
private fun BatteryPill(ui: SimpleUi, back: Color, ink: Color, modifier: Modifier) {
    val level = ui.battery ?: return
    Box(
        modifier.size(128.dp, 56.dp).clip(CircleShape).background(back).semantics { contentDescription = "배터리 ${level}퍼센트" },
        contentAlignment = Alignment.Center
    ) { Big("$level%", 22.dp, color = ink, weight = FontWeight.Bold) }
}

@Composable
private fun MoriCall(a: SimpleActions, modifier: Modifier) = Box(
    modifier.height(52.dp).clip(CircleShape).clickable(onClick = a.mori),
    contentAlignment = Alignment.Center
) { T("${a.friend}에게 말 걸기", 16.sp, weight = FontWeight.Medium) }

/** Time and title of the next entry, or why there is none. */
private fun nextLines(ui: SimpleUi): Pair<String, String> {
    if (!ui.calendarReady) return "일정" to "캘린더 연결하기"
    val e = ui.schedule.next(ui.now) ?: ui.schedule.ongoing(ui.now) ?: ui.schedule.today.firstOrNull()
    if (e != null) return (if (e.allDay) "종일" else clockText(e.start)) to e.title
    val later = ui.schedule.later.firstOrNull() ?: return "오늘" to "남은 일정 없음"
    val d = ui.schedule.laterDate ?: return "오늘" to "남은 일정 없음"
    return (if (d == ui.now.toLocalDate().plusDays(1)) "내일" else "${d.monthValue}월 ${d.dayOfMonth}일") to later.title
}

@Composable
private fun BoxScope.PieceCover(p: SimplePalette, ui: SimpleUi, a: SimpleActions, w: Dp, h: Dp) {
    val (top, bottom) = LocalEdges.current
    val k = h / 844.dp
    val step = w * (226f / 390f)
    val lowStep = w * (176f / 390f)
    Canvas(Modifier.fillMaxSize()) {
        drawPath(topPiece(size.width, step.toPx(), (348.dp * k).toPx(), (248.dp * k).toPx(), 37.dp.toPx()), p.top)
        drawPath(lowPiece(size.width, size.height, lowStep.toPx(), (682.dp * k).toPx(), (618.dp * k).toPx(), 34.dp.toPx()), p.low)
    }
    Column(
        Modifier.fillMaxWidth().padding(top = maxOf(top + 30.dp, 74.dp * k)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Big(clockText(ui.now), 84.dp, color = p.topInk, weight = FontWeight.SemiBold)
        T(dateLine(ui.now.toLocalDate()), 18.sp, color = p.topInk, weight = FontWeight.SemiBold)
    }
    val (at, what) = nextLines(ui)
    Column(
        Modifier.offset(y = 262.dp * k).padding(start = 14.dp).width(step - 28.dp)
            .clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = "캘린더 열기", onClick = a.calendar)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        T(at, 16.sp, color = p.topInk, weight = FontWeight.SemiBold)
        T(what, 16.sp, color = p.topInk, weight = FontWeight.SemiBold, lines = 2)
    }
    WeatherPiece(p, ui, Modifier.offset(24.dp, 374.dp * k).size(step - 42.dp, 196.dp * k))
    MusicPiece(p, ui, a, Modifier.offset(step + 20.dp, 274.dp * k).size(w - step - 44.dp, 296.dp * k))
    BatteryPill(ui, p.low, p.ink, Modifier.offset(24.dp, 598.dp * k))
    val dockY = minOf(726.dp * k, h - bottom - 84.dp)
    MoriCall(a, Modifier.offset(lowStep + 14.dp, (618.dp * k + dockY) / 2 - 26.dp).width(w - lowStep - 28.dp))
    PieceDock(p, a, Modifier.offset(24.dp, dockY).width(w - 48.dp))
}

@Composable
private fun BoxScope.PieceOpen(p: SimplePalette, ui: SimpleUi, a: SimpleActions, w: Dp, h: Dp) {
    val (top, bottom) = LocalEdges.current
    val step = w * 0.5f
    val tall = h > w
    val leftEnd = h * if (tall) 0.64f else 0.57f
    val rightEnd = h * if (tall) 0.42f else 0.30f
    val dockY = h - bottom - 92.dp
    val lowRight = dockY - 20.dp
    val lowLeft = lowRight - 62.dp
    Canvas(Modifier.fillMaxSize()) {
        drawPath(topPiece(size.width, step.toPx(), leftEnd.toPx(), rightEnd.toPx(), 46.dp.toPx()), p.top)
        drawPath(lowPiece(size.width, size.height, step.toPx(), lowLeft.toPx(), lowRight.toPx(), 31.dp.toPx()), p.low)
    }
    Column(Modifier.width(step).height(leftEnd).padding(start = 40.dp, end = 32.dp, top = top + 22.dp, bottom = 22.dp)) {
        Big(clockText(ui.now), 112.dp, color = p.topInk, weight = FontWeight.SemiBold)
        T(dateLine(ui.now.toLocalDate()), 21.sp, color = p.topInk, weight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        val (at, what) = nextLines(ui)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = "캘린더 열기", onClick = a.calendar)
        ) {
            T("$at  $what", 19.sp, color = p.topInk, weight = FontWeight.SemiBold, lines = 2)
        }
    }
    Column(
        Modifier.align(Alignment.TopEnd).width(step).height(rightEnd).padding(end = 40.dp, top = top + 26.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.SpaceBetween
    ) {
        BatteryPill(ui, p.low, p.ink, Modifier)
        if (ui.calendarReady) T(remainingLine(ui.schedule), 17.sp, color = p.topInk, weight = FontWeight.Medium)
    }
    Row(
        Modifier.offset(step + 24.dp, rightEnd + 24.dp).size(w - step - 60.dp, lowRight - rightEnd - 48.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        WeatherPiece(p, ui, Modifier.weight(1f).fillMaxHeight())
        MusicPiece(p, ui, a, Modifier.weight(1f).fillMaxHeight())
    }
    MoriCall(a, Modifier.offset(40.dp, lowLeft + 14.dp).width(step - 80.dp))
    PieceDock(p, a, Modifier.offset(36.dp, dockY).width(w - 72.dp))
}

// ---------------------------------------------------------------- 한마디

private fun saySentence(ui: SimpleUi): String = listOfNotNull(
    weatherSentence(ui.weather),
    if (ui.calendarReady) scheduleSentence(ui.schedule, ui.now) else "$CONNECT."
).joinToString("\n")

/** A long sentence takes a smaller size so that it always fits above the button. */
private fun saySize(text: String, large: Int): Dp = when {
    text.length <= 34 -> large.dp
    text.length <= 52 -> (large * 0.86f).dp
    else -> (large * 0.74f).dp
}

@Composable
private fun SayText(ui: SimpleUi, large: Int, a: SimpleActions, modifier: Modifier = Modifier) {
    val text = saySentence(ui)
    val sp = with(LocalDensity.current) { saySize(text, large).toSp() }
    Text(
        keepWords(text),
        modifier.semantics { contentDescription = text }.clickable(onClickLabel = "캘린더 열기", onClick = a.calendar),
        style = TextStyle(fontSize = sp, lineHeight = sp * 1.36f, fontWeight = FontWeight.ExtraBold, letterSpacing = sp * -0.03f)
    )
}

@Composable
private fun QuoteMark(color: Color, size: Dp) = Canvas(Modifier.size(size, size * (40f / 52f))) {
    val k = this.size.width / 52f
    val mark = Path().apply {
        for (x in listOf(0f, 30f)) {
            moveTo(x * k, 40f * k); lineTo(x * k, 20f * k)
            cubicTo(x * k, 8f * k, (x + 8f) * k, 1f * k, (x + 21f) * k, 0f)
            lineTo((x + 21f) * k, 9f * k)
            cubicTo((x + 15f) * k, 10f * k, (x + 12f) * k, 13f * k, (x + 12f) * k, 18f * k)
            lineTo((x + 21f) * k, 18f * k); lineTo((x + 21f) * k, 40f * k); close()
        }
    }
    drawPath(mark, color)
}

@Composable
private fun BatteryLine(p: SimplePalette, ui: SimpleUi) = Row(
    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically
) {
    Box(Modifier.weight(1f).height(1.5.dp).background(p.line))
    ui.battery?.let {
        Box(
            Modifier.size(58.dp).border(1.5.dp, p.line, CircleShape).semantics { contentDescription = "배터리 ${it}퍼센트" },
            contentAlignment = Alignment.Center
        ) { Big("$it%", 16.dp, weight = FontWeight.Bold) }
    }
}

@Composable
private fun SayReply(p: SimplePalette, a: SimpleActions, modifier: Modifier) = Row(
    modifier.height(50.dp).clip(CircleShape).border(1.5.dp, p.line, CircleShape).clickable(onClick = a.mori)
        .padding(start = 12.dp, end = 18.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
    Icon(Icons.Outlined.SentimentSatisfiedAlt, null, Modifier.size(26.dp))
    T("${a.friend}에게 대답하기", 16.sp, weight = FontWeight.Bold)
}

@Composable
private fun SayDock(p: SimplePalette, ui: SimpleUi, a: SimpleActions, modifier: Modifier) = Row(
    modifier, Arrangement.SpaceBetween, Alignment.CenterVertically
) {
    Box(Modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(p.card).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
        Big(clockText(ui.now), 24.dp, weight = FontWeight.Bold)
    }
    Row {
        IconTap(Icons.Outlined.Phone, "전화", a.phone)
        IconTap(Icons.Outlined.ChatBubbleOutline, "메시지", a.message)
        IconTap(Icons.Outlined.PhotoCamera, "카메라", a.camera)
        IconTap(Icons.Outlined.Apps, "앱서랍 열기", a.drawer)
    }
}

/** Panel whose lower left corner is a large arc. */
@Composable
private fun SayPanel(p: SimplePalette, end: Dp, radius: Dp) = Canvas(Modifier.fillMaxSize()) {
    val r = radius.toPx()
    val b = end.toPx()
    drawPath(Path().apply {
        moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, b); lineTo(r, b)
        cubicTo(r * 0.448f, b, 0f, b - r * 0.448f, 0f, b - r); close()
    }, p.top)
}

@Composable
private fun BoxScope.SayCover(p: SimplePalette, ui: SimpleUi, a: SimpleActions, w: Dp, h: Dp) {
    val (top, bottom) = LocalEdges.current
    val end = h - bottom - 98.dp
    SayPanel(p, end, 104.dp)
    CompositionLocalProvider(LocalContentColor provides p.topInk) {
        Column(
            Modifier.padding(start = 34.dp, end = 30.dp, top = maxOf(top + 30.dp, 112.dp * (h / 844.dp))).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            QuoteMark(p.topInk, 52.dp)
            SayText(ui, 38, a)
            BatteryLine(p, ui)
            T(dateLine(ui.now.toLocalDate()), 18.sp, weight = FontWeight.Bold)
        }
        SayReply(p, a, Modifier.align(Alignment.TopEnd).offset((-26).dp, end - 74.dp))
    }
    SayDock(p, ui, a, Modifier.offset(y = end + 20.dp).width(w).padding(start = 24.dp, end = 12.dp))
}

@Composable
private fun BoxScope.SayOpen(p: SimplePalette, ui: SimpleUi, a: SimpleActions, w: Dp, h: Dp) {
    val (top, bottom) = LocalEdges.current
    val end = h - bottom - 98.dp
    SayPanel(p, end, 150.dp)
    CompositionLocalProvider(LocalContentColor provides p.topInk) {
        Row(
            Modifier.width(w).height(end).padding(start = 56.dp, end = 44.dp, top = top + 44.dp, bottom = 30.dp),
            horizontalArrangement = Arrangement.spacedBy(44.dp)
        ) {
            Column(Modifier.weight(1.6f), verticalArrangement = Arrangement.spacedBy(26.dp)) {
                QuoteMark(p.topInk, 64.dp)
                SayText(ui, if (w > h) 52 else 46, a)
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                T(dateLine(ui.now.toLocalDate()), 20.sp, weight = FontWeight.Bold)
                BatteryLine(p, ui)
                ui.schedule.today.take(4).forEach { e ->
                    Column(Modifier.fillMaxWidth().clickable(onClickLabel = "캘린더 열기", onClick = a.calendar)) {
                        T(if (e.allDay) "종일" else clockText(e.start), 15.sp, weight = FontWeight.Medium)
                        T(e.title, 18.sp, weight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.weight(1f))
                SayReply(p, a, Modifier.align(Alignment.End))
            }
        }
    }
    SayDock(p, ui, a, Modifier.offset(y = end + 20.dp).width(w).padding(start = 44.dp, end = 30.dp))
}
