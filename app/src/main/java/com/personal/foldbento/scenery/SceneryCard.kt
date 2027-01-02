package com.personal.foldbento.scenery

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.personal.foldbento.data.FoundPlace
import com.personal.foldbento.data.KoreaCities
import com.personal.foldbento.data.WeatherRepository
import com.personal.foldbento.data.WeatherSnapshot
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.ui.RollText
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun FloatArray.color() = Color(this[0].coerceIn(0f, 1f), this[1].coerceIn(0f, 1f), this[2].coerceIn(0f, 1f))

/** Height of the day's temperature line. */
private val CURVE = 40.dp

/** A little 3D place under the weather and the hour that it really has there. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SceneryCard(
    block: DashboardBlock,
    snapshot: WeatherSnapshot?,
    needsLocationPermission: Boolean,
    compact: Boolean,
    editMode: Boolean,
    active: Boolean,
    reducedMotion: Boolean,
    fillHeight: Boolean,
    onRequestLocationPermission: () -> Unit,
    onRefresh: () -> Unit,
    onOpenWeather: () -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    nowMs: () -> Long = System::currentTimeMillis
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val snap = snapshot ?: WeatherSnapshot(cityName = if (block.weatherUseCurrentLocation) "현재 위치" else block.weatherCity.ifBlank { "서울" })
    val latestRefresh by rememberUpdatedState(onRefresh)
    LaunchedEffect(block.weatherKey, needsLocationPermission) {
        if (!needsLocationPermission && snapshot?.loaded != true) latestRefresh()
    }

    var tick by remember { mutableLongStateOf(nowMs()) }
    LaunchedEffect(active) {
        while (active) {
            tick = nowMs()
            delay(60_000 - tick % 60_000 + 20)
        }
    }
    val clock = placeClock(tick, snap.utcOffsetSec)
    val nowHour = clock.hourOfDay()

    // Dragging the day's line shows another hour; it goes back to now by itself.
    var preview by remember { mutableStateOf<Float?>(null) }
    var holding by remember { mutableStateOf(false) }
    LaunchedEffect(preview, holding) {
        if (preview != null && !holding) { delay(4000); preview = null }
    }
    val hour = preview ?: nowHour
    val weather = snap.at(preview, nowHour)
    val look = remember(snap.sunrise, snap.sunset, hour, weather) {
        SceneryLook.of(hour, snap.sunrise, snap.sunset, weather.code, weather.windKmh, weather.tempC, weather.snowCm)
    }
    val scenery = block.scenery.orFor(snap.cityName, snap.elevation)
    val top = if (look.lightInk()) Color.White else Color(0xFF16202B)
    val low = if (look.lightInkBelow()) Color.White else Color(0xFF16202B)

    val condition = remember(weather.code) { WeatherRepository.conditionOf(weather.code) }
    val temp = weather.tempC.roundToInt()
    val time = if (block.use24Hour) String.format(Locale.KOREA, "%d:%02d", clock.get(Calendar.HOUR_OF_DAY), clock.get(Calendar.MINUTE))
    else String.format(Locale.KOREA, "%d:%02d", clock.get(Calendar.HOUR).let { if (it == 0) 12 else it }, clock.get(Calendar.MINUTE))
    val half = if (block.use24Hour) "" else if (clock.get(Calendar.AM_PM) == Calendar.AM) "오전" else "오후"
    val date = "${clock.get(Calendar.MONTH) + 1}월 ${clock.get(Calendar.DAY_OF_MONTH)}일 " + "일월화수목금토"[clock.get(Calendar.DAY_OF_WEEK) - 1] + "요일"
    // Somewhere else the clock is not the one on the wall here; say so.
    val away = snap.utcOffsetSec != null && snap.utcOffsetSec * 1000L != java.util.TimeZone.getDefault().getOffset(tick).toLong()

    var view by remember { mutableStateOf<SceneryView?>(null) }
    var drawn by remember { mutableStateOf<Boolean?>(null) }
    DisposableEffect(Unit) { onDispose { view?.dispose(); view = null } }

    val spoken = "${snap.cityName} $time, " + (if (snap.loaded) "$temp 도, $condition, 최고 ${snap.highC}도, 최저 ${snap.lowC}도" else "날씨를 불러오지 못함") + ", ${scenery.label} 모형"
    val height = sceneryHeightDp(block.heightDp, compact).dp
    Box(
        modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.heightIn(min = height) else Modifier.height(height))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(look.skyTop.color(), look.skyBottom.color())))
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = if (needsLocationPermission) "위치 권한 허용" else "한 바퀴 돌려 보기",
                onClick = {
                    when {
                        editMode -> onConfigure()
                        needsLocationPermission -> onRequestLocationPermission()
                        else -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); view?.spin() }
                    }
                },
                onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onLongPress() }
            )
            .semantics { contentDescription = spoken }
    ) {
        AndroidView(
            factory = { SceneryView(it).apply { listen { ok -> drawn = ok }; view = this } },
            update = {
                it.setStill(reducedMotion)
                it.show(scenery, look, compact)
                it.setActive(active && !editMode)
            },
            modifier = Modifier.fillMaxSize()
        )
        if (drawn == false) Text(
            "이 폰에서는 모형을 그릴 수 없어요", color = top.copy(alpha = .75f), fontSize = 13.sp,
            modifier = Modifier.align(Alignment.Center)
        )

        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = if (compact) 12.dp else 16.dp, top = if (compact) 4.dp else 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top
        ) {
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .clickable(onClickLabel = "지역 고르기", onClick = onConfigure)
                    .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 6.dp)
            ) {
                Text(
                    (if (block.weatherUseCurrentLocation) "◎ " else "") + snap.cityName, color = top, fontSize = if (compact) 15.sp else 19.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    when {
                        needsLocationPermission -> "눌러서 위치 허용"
                        !snap.loaded -> "날씨 불러오는 중"
                        compact -> condition
                        else -> "$condition · 최고 ${snap.highC}° 최저 ${snap.lowC}°"
                    },
                    color = top.copy(alpha = .85f), fontSize = if (compact) 12.sp else 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (snap.loaded && !needsLocationPermission) Text(
                "$temp°", color = top, fontSize = if (compact) 26.sp else 42.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp, maxLines = 1,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "날씨 앱 열기", onClick = onOpenWeather).padding(horizontal = 4.dp, vertical = if (compact) 2.dp else 0.dp)
            )
        }

        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = if (compact) 12.dp else 16.dp).padding(bottom = if (compact) 9.dp else 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.Bottom) {
                    if (half.isNotEmpty() && preview == null) Text(half, color = low, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 3.dp, end = 4.dp))
                    val digits = LocalTextStyle.current.merge(TextStyle(fontSize = if (compact) 19.sp else 25.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                    val hourShown = preview
                    if (hourShown != null) Text("${hourShown.roundToInt() % 24}시", color = low, style = digits, maxLines = 1) else RollText(time, low, digits)
                    if (away && !compact && preview == null) Text("현지", color = low.copy(alpha = .8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 5.dp, bottom = 4.dp))
                }
                if (!compact) Text(
                    if (preview != null) "$condition 예보" else date, color = low.copy(alpha = .85f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            if (!compact && snap.hours.size >= 25) DayLine(
                snap, hour, low,
                onHour = { preview = it; holding = true; view?.wake() },
                onDone = { holding = false },
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
            )
        }
    }
}

/** Today's temperature from midnight to midnight, rain and snow under it. Dragging it looks at that hour. */
@Composable
private fun DayLine(snap: WeatherSnapshot, hour: Float, ink: Color, onHour: (Float) -> Unit, onDone: () -> Unit, modifier: Modifier) {
    val latestHour by rememberUpdatedState(onHour)
    val latestDone by rememberUpdatedState(onDone)
    var x by remember { mutableFloatStateOf(0f) }
    val temps = remember(snap.hours) { snap.hours.take(25).map { it.tempC } }
    val lowest = temps.min()
    val span = (temps.max() - lowest).coerceAtLeast(4f)
    Canvas(
        modifier.height(CURVE).clearAndSetSemantics { }.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { x = it.x; latestHour((x / size.width * 24).coerceIn(0f, 24f)) },
                onDragEnd = { latestDone() }, onDragCancel = { latestDone() }
            ) { change, by -> change.consume(); x += by; latestHour((x / size.width * 24).coerceIn(0f, 24f)) }
        }
    ) {
        val topY = 6.dp.toPx(); val lowY = size.height - 10.dp.toPx()
        fun at(h: Float): Offset {
            val i = h.toInt().coerceIn(0, 23); val f = h - i
            val t = temps[i] + (temps[i + 1] - temps[i]) * f
            return Offset(size.width * h / 24, lowY - (t - lowest) / span * (lowY - topY))
        }
        val line = Path().apply {
            var p = at(0f); moveTo(p.x, p.y)
            for (i in 1..24) { val q = at(i.toFloat()); val mid = (p.x + q.x) / 2; cubicTo(mid, p.y, mid, q.y, q.x, q.y); p = q }
        }
        val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
        val dot = at(hour).copy()
        clipRect(right = dot.x) { drawPath(line, ink.copy(alpha = .35f), style = stroke) }
        clipRect(left = dot.x) { drawPath(line, ink.copy(alpha = .9f), style = stroke) }
        for (i in 0..23) if (isWet(snap.hours[i].code)) drawLine(
            ink.copy(alpha = if (i + 1 < hour) .3f else .8f), Offset(size.width * (i + .25f) / 24, size.height - 2.dp.toPx()), Offset(size.width * (i + .75f) / 24, size.height - 2.dp.toPx()), 3.dp.toPx(), StrokeCap.Round
        )
        drawCircle(ink, 5.dp.toPx(), dot)
        drawCircle(if (ink == Color.White) Color(0xFF2B3350) else Color.White, 2.2.dp.toPx(), dot)
    }
}

/** Where and which model. Opened by the place name on the card and by the widget's editor. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SceneryEditor(
    block: DashboardBlock,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onRefresh: (String) -> Unit,
    onUpdateBlock: (DashboardBlock) -> Unit,
    search: suspend (String) -> List<FoundPlace> = { WeatherRepository().searchPlaces(it) }
) {
    val colors = LocalBentoColors.current
    val scope = rememberCoroutineScope()
    var query by remember(block.id) { mutableStateOf("") }
    var found by remember(block.id) { mutableStateOf<List<FoundPlace>>(emptyList()) }
    var note by remember(block.id) { mutableStateOf("") }

    fun pick(next: DashboardBlock) { onUpdateBlock(next); onRefresh(next.weatherKey) }
    fun look() {
        val word = query.trim()
        if (word.isEmpty()) return
        found = emptyList(); note = "찾는 중"
        scope.launch {
            val result = runCatching { search(word) }
            found = result.getOrDefault(emptyList())
            note = when {
                result.isFailure -> "인터넷에 연결되지 않아 찾지 못했어요"
                found.isEmpty() -> "'$word'에 맞는 곳이 없어요. 도시 이름만 적어 보세요"
                else -> ""
            }
        }
    }

    @Composable
    fun Chip(text: String, on: Boolean, onClick: () -> Unit) = Box(
        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp)).background(if (on) colors.solid else colors.surface)
            .border(1.dp, if (on) colors.solid else colors.border, RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (on) colors.onSolid else colors.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("지역", color = colors.muted, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("◎ 지금 위치", block.weatherUseCurrentLocation) {
                pick(block.copy(weatherUseCurrentLocation = true))
                if (!hasLocationPermission) onRequestLocationPermission()
            }
            if (!block.weatherUseCurrentLocation && KoreaCities.presets.none { it.nameKr == block.weatherCity }) Chip(block.weatherCity, true) {}
            KoreaCities.presets.forEach { city ->
                Chip(city.nameKr, !block.weatherUseCurrentLocation && block.weatherCity == city.nameKr) {
                    pick(block.copy(weatherUseCurrentLocation = false, weatherCity = city.nameKr, weatherSpot = ""))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                query, { query = it }, placeholder = { Text("다른 도시 찾기 (강릉, 파리, 뉴욕)", fontSize = 14.sp) }, singleLine = true, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { look() })
            )
            Button({ look() }, colors = ButtonDefaults.buttonColors(containerColor = colors.solid, contentColor = colors.onSolid)) { Text("찾기", fontSize = 14.sp) }
        }
        if (note.isNotEmpty()) Text(note, color = colors.muted, fontSize = 13.sp, lineHeight = 18.sp)
        found.forEach { place ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(12.dp))
                    .clickable {
                        pick(block.copy(weatherUseCurrentLocation = false, weatherCity = place.name, weatherSpot = String.format(Locale.US, "%.4f,%.4f", place.lat, place.lon)))
                        found = emptyList(); query = ""
                    }.padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(place.name, color = colors.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(place.area, color = colors.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
            }
        }
        Text("모형", color = colors.muted, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Scenery.entries.forEach { s -> Chip(s.label, block.scenery == s) { onUpdateBlock(block.copy(scenery = s)) } }
        }
        Text(
            "모형은 그 도시를 그대로 옮긴 지도가 아니라 분위기를 살린 7가지예요. '지역에 맞게'를 고르면 도시 이름으로 알아서 골라요.",
            color = colors.muted, fontSize = 13.sp, lineHeight = 18.sp
        )
        Text("시계", color = colors.muted, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("24시간", block.use24Hour) { onUpdateBlock(block.copy(use24Hour = true)) }
            Chip("오전 · 오후", !block.use24Hour) { onUpdateBlock(block.copy(use24Hour = false)) }
        }
    }
}
