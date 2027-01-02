package com.personal.foldbento.ui

import android.graphics.Paint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.mutableStateOf
import com.personal.foldbento.data.MediaControlHelper
import com.personal.foldbento.data.WeatherSnapshot
import com.personal.foldbento.model.CalendarEventItem
import com.personal.foldbento.model.CardStyle
import com.personal.foldbento.model.DarkModeOption
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.InstalledApp
import com.personal.foldbento.model.MetricDisplayStyle
import com.personal.foldbento.model.TodoItem
import com.personal.foldbento.model.UpNextDisplayStyle
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.theme.onPointOr
import com.personal.foldbento.theme.pointOr
import com.personal.foldbento.theme.LOW_BATTERY_PCT
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ============================================================================
// 1. CLOCK_DATE STYLES — Analog Dial & Mechanical Flip Date (Bauman Edition)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ClockAnalogDialCard(
    nowTime: LocalTime,
    nowDate: LocalDate,
    isHalfWidth: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val dialSize = if (isHalfWidth) 136.dp else 156.dp
    val accentRed = if (colors.isMatrix) colors.signalRed else colors.accent
    val tickColor = colors.ink
    val mutedTick = colors.muted.copy(alpha = 0.55f)
    val dateLabel = remember(nowDate) {
        nowDate.format(DateTimeFormatter.ofPattern("EEE dd", Locale.ENGLISH)).uppercase()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!isHalfWidth) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AnalogClockFaceCanvas(
                    nowTime = nowTime,
                    tickColor = tickColor,
                    mutedTick = mutedTick,
                    accentRed = accentRed,
                    modifier = Modifier.size(dialSize)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "BAUMAN // CHRONO",
                        color = colors.muted,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = nowTime.format(DateTimeFormatter.ofPattern("HH:mm")),
                        color = colors.ink,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = nowDate.format(DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)),
                        color = colors.muted,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnalogClockFaceCanvas(
                    nowTime = nowTime,
                    tickColor = tickColor,
                    mutedTick = mutedTick,
                    accentRed = accentRed,
                    modifier = Modifier.size(dialSize)
                )
                Text(
                    text = dateLabel,
                    color = colors.muted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AnalogClockFaceCanvas(
    nowTime: LocalTime,
    tickColor: Color,
    mutedTick: Color,
    accentRed: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = min(cx, cy) - 4f

        // 60 Precision minute/hour ticks
        for (i in 0 until 60) {
            val angle = (i * 6.0 - 90.0) * PI / 180.0
            val isMajor = i % 5 == 0
            val inner = radius - if (isMajor) radius * 0.16f else radius * 0.08f
            val sx = cx + (cos(angle) * inner).toFloat()
            val sy = cy + (sin(angle) * inner).toFloat()
            val ex = cx + (cos(angle) * radius).toFloat()
            val ey = cy + (sin(angle) * radius).toFloat()
            drawLine(
                color = if (isMajor) tickColor else mutedTick,
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = if (isMajor) 2.6f else 1.3f,
                cap = StrokeCap.Round
            )
        }

        // Bold industrial numerals 1..12
        val textPaint = Paint().apply {
            isAntiAlias = true
            color = tickColor.toArgb()
            textAlign = Paint.Align.CENTER
            textSize = radius * 0.21f
            isFakeBoldText = true
        }
        val numRadius = radius * 0.72f
        for (h in 1..12) {
            val angle = (h * 30.0 - 90.0) * PI / 180.0
            val nx = cx + (cos(angle) * numRadius).toFloat()
            val ny = cy + (sin(angle) * numRadius).toFloat() + textPaint.textSize * 0.35f
            drawContext.canvas.nativeCanvas.drawText(h.toString(), nx, ny, textPaint)
        }

        val hours = (nowTime.hour % 12) + nowTime.minute / 60f
        val minutes = nowTime.minute + nowTime.second / 60f
        val seconds = nowTime.second.toFloat()

        // Hour hand
        val hAngle = (hours * 30.0 - 90.0) * PI / 180.0
        drawLine(
            color = tickColor,
            start = Offset(cx, cy),
            end = Offset(cx + (cos(hAngle) * radius * 0.45f).toFloat(), cy + (sin(hAngle) * radius * 0.45f).toFloat()),
            strokeWidth = 5.5f,
            cap = StrokeCap.Round
        )

        // Minute hand
        val mAngle = (minutes * 6.0 - 90.0) * PI / 180.0
        drawLine(
            color = tickColor,
            start = Offset(cx, cy),
            end = Offset(cx + (cos(mAngle) * radius * 0.68f).toFloat(), cy + (sin(mAngle) * radius * 0.68f).toFloat()),
            strokeWidth = 3.8f,
            cap = StrokeCap.Round
        )

        // Signal-Red Second hand
        val sAngle = (seconds * 6.0 - 90.0) * PI / 180.0
        drawLine(
            color = accentRed,
            start = Offset(cx - (cos(sAngle) * radius * 0.16f).toFloat(), cy - (sin(sAngle) * radius * 0.16f).toFloat()),
            end = Offset(cx + (cos(sAngle) * radius * 0.76f).toFloat(), cy + (sin(sAngle) * radius * 0.76f).toFloat()),
            strokeWidth = 2.0f,
            cap = StrokeCap.Round
        )

        drawCircle(color = accentRed, radius = 5f, center = Offset(cx, cy))
        drawCircle(color = tickColor, radius = 2.2f, center = Offset(cx, cy))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ClockFlipDateCard(
    nowTime: LocalTime,
    nowDate: LocalDate,
    use24Hour: Boolean,
    isHalfWidth: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val dayStr = nowDate.dayOfMonth.toString().padStart(2, '0')
    val monthWeek = remember(nowDate) {
        nowDate.format(DateTimeFormatter.ofPattern("MMM · EEE", Locale.ENGLISH)).uppercase()
    }
    val timeStr = remember(nowTime, use24Hour) {
        nowTime.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "a h:mm", Locale.KOREAN))
    }
    val accent = if (colors.isMatrix) colors.signalRed else colors.accent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.darkCard)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape((colors.cardRadius - 6.dp).coerceAtLeast(10.dp)))
                .background(if (colors.isDark) Color(0xFF1F232C) else Color(0xFFFAFAFC))
                .border(1.dp, colors.border, RoundedCornerShape((colors.cardRadius - 6.dp).coerceAtLeast(10.dp)))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = monthWeek,
                    color = colors.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = timeStr,
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dayStr,
                    color = if (colors.isDark) Color(0xFFF4F6FA) else Color(0xFF14171F),
                    fontSize = if (isHalfWidth) 58.sp else 68.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = (-3).sp
                )
                // Mechanical split-flap center hinge line
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(if (colors.isDark) Color(0xFF0E1015).copy(alpha = 0.85f) else Color(0xFFE0E4EC))
                )
            }

            Text(
                text = nowDate.format(DateTimeFormatter.ofPattern("yyyy년 M월 EEEE", Locale.KOREAN)),
                color = colors.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ============================================================================
// 2. WEATHER_CARD STYLE — Slim Compact Weather Bar (Bauman Edition)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WeatherSlimPillCard(
    block: DashboardBlock,
    snap: WeatherSnapshot,
    hasLocationPermission: Boolean,
    modifier: Modifier = Modifier,
    onBodyClick: () -> Unit,
    onRefresh: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val useDark = block.cardStyle == CardStyle.DARK || colors.isDark
    val bg = if (useDark) colors.darkCard else colors.surface
    val fg = if (useDark) colors.darkCardFg else colors.ink
    val subFg = fg.copy(alpha = 0.62f)
    val strong = fg
    val locText = if (block.weatherUseCurrentLocation) "◎ ${snap.cityName}" else snap.cityName
    val isClear = snap.conditionKr.contains("맑") || snap.conditionTech.contains("CLR", true)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onBodyClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = if (block.weatherUseCurrentLocation && !hasLocationPermission) "--°" else "${snap.tempC}°C",
                color = fg,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
            Column(modifier = Modifier.clickable(onClick = onRefresh)) {
                Text(
                    text = if (block.weatherUseCurrentLocation && !hasLocationPermission) "위치 권한 필요" else locText,
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${snap.conditionKr} · H${snap.highC}° L${snap.lowC}°",
                    color = subFg,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(strong.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            AnimatedBaumanWeatherIcon(
                snap = snap,
                tint = fg,
                accentColor = strong,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

internal enum class WeatherVisualKind {
    SUN, MOON, CLOUD, RAIN, SNOW, WIND
}

internal fun resolveWeatherVisualKind(
    weatherCode: Int,
    conditionKr: String,
    conditionTech: String,
    hourOfDay: Int
): WeatherVisualKind {
    val kr = conditionKr.trim()
    val tech = conditionTech.trim().uppercase()
    return when {
        weatherCode in 71..77 || weatherCode in 85..86 || kr.contains("눈") || tech.contains("SNOW") -> WeatherVisualKind.SNOW
        weatherCode in 51..67 || weatherCode in 80..82 || weatherCode in 95..99 ||
            kr.contains("비") || kr.contains("소나기") || tech.contains("RAIN") || tech.contains("STORM") -> WeatherVisualKind.RAIN
        weatherCode == 45 || weatherCode == 48 || kr.contains("바람") || kr.contains("안개") || tech.contains("WIND") || tech.contains("FOG") -> WeatherVisualKind.WIND
        weatherCode in 1..3 || kr.contains("구름") || kr.contains("흐") || tech.contains("CLD") || tech.contains("OVC") -> WeatherVisualKind.CLOUD
        else -> if (hourOfDay in 6..18) WeatherVisualKind.SUN else WeatherVisualKind.MOON
    }
}

private const val WEATHER_LOOPS = 2

/** Repeats only while [running]; otherwise nothing is redrawn. */
@Composable
private fun playingPhase(running: Boolean, millis: Int): Float {
    if (!running) return 0f
    val phase by rememberInfiniteTransition(label = "playing").animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Restart),
        label = "playing-phase"
    )
    return phase
}

/**
 * Subtle, architectural Bauman-style animated weather icon supporting Sun, Moon, Cloud, Rain, Snow, and Wind.
 */
@Composable
internal fun AnimatedBaumanWeatherIcon(
    snap: WeatherSnapshot,
    tint: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val hour = remember(snap.weatherCode, snap.conditionKr) { java.time.LocalTime.now().hour }
    val kind = remember(snap.weatherCode, snap.conditionKr, snap.conditionTech, hour) {
        resolveWeatherVisualKind(snap.weatherCode, snap.conditionKr, snap.conditionTech, hour)
    }
    // Moves for a moment each time the home screen comes up, then rests: an endless loop would redraw
    // the screen at full rate for as long as it is on.
    var phase by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.LaunchedEffect(owner, kind) {
        owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            repeat(WEATHER_LOOPS) {
                androidx.compose.animation.core.animate(
                    0f, 1f, animationSpec = tween(4800, easing = LinearEasing)
                ) { v, _ -> phase = v }
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val twoPi = (kotlin.math.PI * 2.0).toFloat()
        val wave = kotlin.math.sin(phase * twoPi)

        fun drawMinimalCloud(offsetX: Float, baseY: Float, scale: Float, cloudColor: Color) {
            val rMain = w * 0.19f * scale
            val rLeft = w * 0.14f * scale
            val rRight = w * 0.13f * scale
            val center = cx + offsetX
            drawCircle(cloudColor, radius = rMain, center = Offset(center - rMain * 0.12f, baseY - rMain * 0.25f))
            drawCircle(cloudColor, radius = rLeft, center = Offset(center - rMain * 0.95f, baseY + rMain * 0.08f))
            drawCircle(cloudColor, radius = rRight, center = Offset(center + rMain * 0.88f, baseY + rMain * 0.12f))
            drawRoundRect(
                color = cloudColor,
                topLeft = Offset(center - rMain * 1.45f, baseY - rMain * 0.05f),
                size = Size(rMain * 2.9f, rMain * 0.88f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(rMain * 0.45f, rMain * 0.45f)
            )
        }

        when (kind) {
            WeatherVisualKind.SUN -> {
                val sunColor = Color(0xFFFFB020)
                val r = w * (0.21f + wave * 0.015f)
                drawCircle(sunColor.copy(alpha = 0.20f), radius = r * 1.45f, center = Offset(cx, cy))
                drawCircle(sunColor, radius = r, center = Offset(cx, cy))
                val rotOffset = phase * twoPi * 0.25f
                for (i in 0 until 8) {
                    val ang = rotOffset + i * (twoPi / 8f)
                    val r0 = r * 1.32f
                    val r1 = r * (1.72f + if (i % 2 == 0) wave * 0.08f else -wave * 0.08f)
                    drawLine(
                        color = sunColor.copy(alpha = 0.88f),
                        start = Offset(cx + kotlin.math.cos(ang) * r0, cy + kotlin.math.sin(ang) * r0),
                        end = Offset(cx + kotlin.math.cos(ang) * r1, cy + kotlin.math.sin(ang) * r1),
                        strokeWidth = (w * 0.065f).coerceAtLeast(1.8f),
                        cap = StrokeCap.Round
                    )
                }
            }

            WeatherVisualKind.MOON -> {
                val moonColor = Color(0xFFFDE68A)
                val tiltY = wave * h * 0.03f
                val moonR = w * 0.26f
                val moonCenter = Offset(cx - w * 0.04f, cy + tiltY)
                drawCircle(moonColor, radius = moonR, center = moonCenter)
                // Crescent cutout using subtle ambient tint contrast
                drawCircle(
                    color = Color(0xFF1A1E28).copy(alpha = 0.82f),
                    radius = moonR * 0.82f,
                    center = Offset(moonCenter.x + moonR * 0.44f, moonCenter.y - moonR * 0.24f)
                )
                // Two gently twinkling stars
                val starAlpha1 = 0.35f + 0.65f * ((wave + 1f) * 0.5f)
                val starAlpha2 = 0.35f + 0.65f * (1f - (wave + 1f) * 0.5f)
                drawCircle(moonColor.copy(alpha = starAlpha1), radius = w * 0.045f, center = Offset(cx + w * 0.28f, cy - h * 0.24f))
                drawCircle(moonColor.copy(alpha = starAlpha2), radius = w * 0.032f, center = Offset(cx + w * 0.16f, cy + h * 0.22f))
            }

            WeatherVisualKind.CLOUD -> {
                val drift = wave * w * 0.065f
                drawMinimalCloud(offsetX = -drift * 0.6f, baseY = cy - h * 0.08f, scale = 0.82f, cloudColor = tint.copy(alpha = 0.38f))
                drawMinimalCloud(offsetX = drift, baseY = cy + h * 0.08f, scale = 1.05f, cloudColor = tint.copy(alpha = 0.88f))
            }

            WeatherVisualKind.RAIN -> {
                val drift = wave * w * 0.035f
                drawMinimalCloud(offsetX = drift, baseY = cy - h * 0.14f, scale = 0.96f, cloudColor = tint.copy(alpha = 0.86f))
                val rainColor = Color(0xFF38BDF8)
                val dropCols = listOf(-0.20f, 0.0f, 0.20f)
                dropCols.forEachIndexed { idx, xFrac ->
                    val p = (phase * 2.4f + idx * 0.33f) % 1f
                    val startX = cx + w * xFrac - p * w * 0.07f
                    val startY = cy + h * 0.08f + p * h * 0.30f
                    val dropAlpha = (1f - kotlin.math.abs(p - 0.5f) * 2f).coerceIn(0.15f, 0.95f)
                    drawLine(
                        color = rainColor.copy(alpha = dropAlpha),
                        start = Offset(startX, startY),
                        end = Offset(startX - w * 0.045f, startY + h * 0.13f),
                        strokeWidth = (w * 0.06f).coerceAtLeast(1.8f),
                        cap = StrokeCap.Round
                    )
                }
            }

            WeatherVisualKind.SNOW -> {
                val drift = wave * w * 0.03f
                drawMinimalCloud(offsetX = drift, baseY = cy - h * 0.14f, scale = 0.96f, cloudColor = tint.copy(alpha = 0.85f))
                val snowColor = Color(0xFFBAE6FD)
                val cols = listOf(-0.22f, 0.0f, 0.22f)
                cols.forEachIndexed { idx, xFrac ->
                    val p = (phase * 1.5f + idx * 0.35f) % 1f
                    val sway = kotlin.math.sin((phase + idx * 0.25f) * twoPi) * w * 0.05f
                    val sx = cx + w * xFrac + sway
                    val sy = cy + h * 0.08f + p * h * 0.34f
                    val alpha = (1f - kotlin.math.abs(p - 0.5f) * 2f).coerceIn(0.2f, 0.95f)
                    drawCircle(snowColor.copy(alpha = alpha), radius = (w * 0.055f).coerceAtLeast(1.8f), center = Offset(sx, sy))
                }
            }

            WeatherVisualKind.WIND -> {
                val windColor = accentColor.copy(alpha = 0.88f)
                val lines = listOf(
                    Triple(0.30f, 0.72f, 0.0f),
                    Triple(0.50f, 0.86f, 0.33f),
                    Triple(0.70f, 0.64f, 0.66f)
                )
                lines.forEach { (yFrac, lenFrac, shift) ->
                    val slide = kotlin.math.sin((phase + shift) * twoPi) * w * 0.09f
                    val x0 = w * 0.12f + slide
                    val x1 = (x0 + w * lenFrac * 0.72f).coerceAtMost(w * 0.92f)
                    val y = h * yFrac
                    drawLine(
                        color = windColor,
                        start = Offset(x0.coerceAtLeast(w * 0.06f), y),
                        end = Offset(x1, y),
                        strokeWidth = (w * 0.065f).coerceAtLeast(1.8f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

// ============================================================================
// 3. MEDIA_PLAYER STYLES — Equalizer Bar & Slim Waveform (Bauman Edition)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MediaEqualizerCard(
    isPlaying: Boolean,
    appLabel: String,
    isHalfWidth: Boolean,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    onBodyClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val strong = pointOr(colors.darkCardFg, colors.darkCard)

    val phase = playingPhase(isPlaying, 1400)

    val barCount = if (isHalfWidth) 10 else 16
    val baseHeights = remember {
        listOf(0.28f, 0.55f, 0.85f, 0.96f, 0.72f, 0.90f, 0.98f, 0.64f, 0.45f, 0.78f, 0.92f, 0.58f, 0.36f, 0.74f, 0.50f, 0.30f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.darkCard)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onBodyClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Equalizer LED bars
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isHalfWidth) 36.dp else 44.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (i in 0 until barCount) {
                val base = baseHeights[i % baseHeights.size]
                val animated = if (isPlaying) {
                    (0.25f + 0.75f * ((sin(phase + i * 0.75f) + 1f) / 2f) * base).coerceIn(0.18f, 1f)
                } else {
                    (base * 0.42f).coerceIn(0.16f, 0.52f)
                }
                val isHot = i < (barCount * 0.65f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(animated)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (isPlaying && isHot) strong
                            else if (isHot) strong.copy(alpha = 0.62f)
                            else colors.darkCardFg.copy(alpha = 0.22f)
                        )
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isPlaying) "LIVE AUDIO" else "STANDBY",
                    color = colors.darkCardFg.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = appLabel,
                    color = colors.darkCardFg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isHalfWidth) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onPrev),
                        contentAlignment = Alignment.Center
                    ) { Text("⏮", color = colors.darkCardFg, fontSize = 13.sp) }
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(strong)
                        .clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "재생/일시정지",
                        tint = onPointOr(colors.onDarkSolid, colors.darkCard),
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (!isHalfWidth) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onNext),
                        contentAlignment = Alignment.Center
                    ) { Text("⏭", color = colors.darkCardFg, fontSize = 13.sp) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MediaWaveformSlimCard(
    isPlaying: Boolean,
    appLabel: String,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    onBodyClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val strong = pointOr(colors.darkCardFg, colors.darkCard)
    val waveShift = playingPhase(isPlaying, 1600)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.darkCard)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onBodyClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(strong)
                .clickable(onClick = onPlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "재생",
                tint = onPointOr(colors.onDarkSolid, colors.darkCard),
                modifier = Modifier.size(16.dp)
            )
        }

        // Center industrial audio waveform
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
        ) {
            val midY = size.height / 2f
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 2f
            )
            val bars = 28
            val step = size.width / bars
            for (i in 0 until bars) {
                val normPos = i.toFloat() / bars
                val envelope = sin(normPos * PI).toFloat()
                val rawAmp = if (isPlaying) {
                    (0.25f + 0.75f * kotlin.math.abs(sin(waveShift + i * 0.55f))) * envelope
                } else {
                    (0.2f + 0.55f * kotlin.math.abs(sin(i * 0.8f))) * envelope
                }
                val h = (rawAmp * size.height * 0.48f).coerceAtLeast(2f)
                val x = i * step + step * 0.5f
                drawLine(
                    color = if (normPos < 0.65f) strong else Color.White.copy(alpha = 0.4f),
                    start = Offset(x, midY - h),
                    end = Offset(x, midY + h),
                    strokeWidth = (step * 0.45f).coerceIn(2f, 5f),
                    cap = StrokeCap.Round
                )
            }
        }

        Text(
            text = if (isPlaying) "PLAY" else appLabel.take(6).uppercase(),
            color = colors.darkCardFg.copy(alpha = 0.82f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

// ============================================================================
// 4. THEME_SWITCH STYLE — Slim Night Mode Toggle Pill (Bauman Edition)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ThemeNightPillCard(
    darkModeOption: DarkModeOption,
    modifier: Modifier = Modifier,
    onSelectDarkMode: (DarkModeOption) -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val isNight = colors.isDark
    val shape = RoundedCornerShape(colors.cardRadius)
    val bg by animateColorAsState(if (isNight) colors.darkCard else colors.surface, label = "night-bg")
    val fg = if (isNight) colors.darkCardFg else colors.ink
    val strong = fg
    val thumbOffset by animateDpAsState(if (isNight) 22.dp else 2.dp, label = "night-thumb")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectDarkMode(if (isNight) DarkModeOption.LIGHT else DarkModeOption.DARK)
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isNight) strong.copy(alpha = 0.22f) else colors.surfaceAlt),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isNight) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    contentDescription = "테마",
                    tint = if (isNight) strong else colors.ink,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = if (isNight) "Night" else "Day",
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when (darkModeOption) {
                        DarkModeOption.SYSTEM -> if (isNight) "시스템 연동 · 다크" else "시스템 연동 · 라이트"
                        DarkModeOption.DARK -> "다크"
                        DarkModeOption.LIGHT -> "라이트"
                    },
                    color = fg.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 12.sp
                )
            }
        }

        // Tactile Bauman pill toggle
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(26.dp)
                .clip(CircleShape)
                .background(if (isNight) strong else colors.surfaceAlt)
                .border(1.dp, if (isNight) Color.Transparent else colors.border, CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = thumbOffset)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (isNight) colors.onDarkSolid else Color.White)
            )
        }
    }
}

// ============================================================================
// 5. TODO_CARD STYLES — Segmented Progress Bar & Compact Slip (Bauman Edition)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TodoSegmentedBarCard(
    block: DashboardBlock,
    scopedTodos: List<TodoItem>,
    modifier: Modifier = Modifier,
    onToggleTodo: (String) -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val strong = colors.progress
    val total = scopedTodos.size
    val doneCount = scopedTodos.count { it.done }
    val pct = if (total == 0) 0 else ((doneCount * 100f) / total).roundToInt()
    val nextTodo = scopedTodos.firstOrNull { !it.done }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {
                    if (nextTodo != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleTodo(nextTodo.id)
                    } else {
                        onConfigure()
                    }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = strong,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "$pct%",
                    color = colors.ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
            Text(
                text = block.title.ifBlank { "할 일" },
                color = colors.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onConfigure)
            )
        }

        Spacer(Modifier.height(10.dp))

        // 4 Chunky rounded capsule bars (like the 57% 4-pillar chart in Image 1)
        val segments = 4
        val exactFill = (pct / 100f) * segments
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (i in 0 until segments) {
                val fill = (exactFill - i).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceAlt),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (fill > 0.02f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fill)
                                .clip(RoundedCornerShape(10.dp))
                                .background(pointOr(strong, colors.surface))
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = if (nextTodo != null) {
                "오늘 $doneCount / $total 완료 · 다음: ${nextTodo.title}"
            } else if (total > 0) {
                "오늘 $total 개 모두 완료!"
            } else {
                "편집에서 체크리스트 스타일로 추가하세요"
            },
            color = colors.muted,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TodoCompactSlipCard(
    block: DashboardBlock,
    scopedTodos: List<TodoItem>,
    modifier: Modifier = Modifier,
    onToggleTodo: (String) -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val remaining = scopedTodos.count { !it.done }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onConfigure,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = block.title.ifBlank { "할 일" },
                color = colors.ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.darkCard),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$remaining",
                    color = colors.darkCardFg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (scopedTodos.isEmpty()) {
                Text("항목 없음", color = colors.muted, fontSize = 14.sp)
            } else {
                scopedTodos.take(5).forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleTodo(item.id)
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (item.done) colors.muted.copy(alpha = 0.4f) else colors.ink)
                        )
                        Text(
                            text = item.title,
                            color = if (item.done) colors.muted else colors.ink,
                            fontSize = 14.sp,
                            fontWeight = if (item.done) FontWeight.Normal else FontWeight.Medium,
                            textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "남은 항목 ${remaining}개 · 탭해 완료",
            color = colors.muted,
            fontSize = 12.sp
        )
    }
}

// ============================================================================
// 6. FOCUS_TIMER STYLE — Arc Ring Countdown (Bauman Edition)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FocusArcRingCard(
    block: DashboardBlock,
    remainingSec: Int,
    totalSec: Int,
    running: Boolean,
    isHalfWidth: Boolean,
    modifier: Modifier = Modifier,
    onToggleRun: () -> Unit,
    onReset: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val strong = colors.darkCardFg
    val point = pointOr(strong, colors.darkCard)
    val progress = (remainingSec.toFloat() / totalSec.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(progress, label = "focus-arc")
    val mm = (remainingSec / 60).toString().padStart(2, '0')
    val ss = (remainingSec % 60).toString().padStart(2, '0')

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.darkCard)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleRun()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = block.subtitle.ifBlank { "FOCUS" },
                color = colors.darkCardFg.copy(alpha = 0.58f),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = block.title.ifBlank { "${totalSec / 60}분 집중" },
                color = colors.darkCardFg,
                fontSize = if (isHalfWidth) 17.sp else 18.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (running) "$mm:$ss 남음 · 진행 중" else "${remainingSec / 60}분 남음 · 탭해 시작",
                color = strong,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onReset),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Refresh, "리셋", tint = colors.darkCardFg, modifier = Modifier.size(15.dp))
            }

            Box(
                modifier = Modifier.size(if (isHalfWidth) 58.dp else 66.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sw = 12f
                    val inset = sw / 2f + 2f
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = point,
                        startAngle = -90f,
                        sweepAngle = (360f * animProgress).coerceAtLeast(8f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                }
                Icon(
                    imageVector = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "시작/정지",
                    tint = colors.darkCardFg,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// ============================================================================
// 7. HABIT_TRACKER STYLES — Monthly Streak Calendar, Toggle Tile & Goal Ring
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HabitStreakCalendarCard(
    block: DashboardBlock,
    today: LocalDate,
    completedSet: Set<String>,
    streak: Int,
    modifier: Modifier = Modifier,
    onToggleDate: (String) -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val strong = colors.darkCardFg
    val monthHeader = remember(today) {
        today.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
    }
    val daysInMonth = today.lengthOfMonth()
    val maxCells = min(daysInMonth, 24) // crisp 6x4 numbered circle grid like Image 1 (or up to 30 in 6x5)
    val displayDays = remember(today) {
        val total = today.lengthOfMonth()
        val startDay = if (today.dayOfMonth > 24) (total - 23).coerceAtLeast(1) else 1
        (startDay until (startDay + maxCells).coerceAtMost(total + 1)).map { d -> today.withDayOfMonth(d) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.darkCard)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f).clickable(onClick = onConfigure)) {
                Text(
                    text = block.title.ifBlank { "Habit streak" },
                    color = colors.darkCardFg,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "연속 ${streak}일 달성 중",
                    color = pointOr(strong, colors.darkCard),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            if (block.widthSpan != 1) Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = monthHeader,
                    color = colors.darkCardFg.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            displayDays.chunked(6).forEach { weekRow ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    weekRow.forEach { d ->
                        val iso = d.toString()
                        val checked = iso in completedSet
                        val isToday = d == today
                        val bg = when {
                            checked -> strong
                            isToday -> Color.White.copy(alpha = 0.22f)
                            else -> Color.White.copy(alpha = 0.10f)
                        }
                        val fg = when {
                            checked -> colors.onDarkSolid
                            isToday -> colors.darkCardFg
                            else -> colors.darkCardFg.copy(alpha = 0.50f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(bg)
                                .then(
                                    if (isToday) Modifier.border(2.dp, if (colors.isMatrix) colors.signalRed else colors.accent, CircleShape)
                                    else Modifier
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleDate(iso)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${d.dayOfMonth}",
                                color = fg,
                                fontSize = if (block.widthSpan == 1) 12.sp else 14.sp,
                                lineHeight = 14.sp,
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    repeat(6 - weekRow.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HabitToggleTileCard(
    block: DashboardBlock,
    doneToday: Boolean,
    streak: Int,
    modifier: Modifier = Modifier,
    onToggleToday: () -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val strong = colors.solid
    val thumbOffset by animateDpAsState(if (doneToday) 22.dp else 2.dp, label = "habit-sw")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleToday()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (doneToday) strong else colors.surfaceAlt),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = if (doneToday) colors.onSolid else colors.muted,
                    modifier = Modifier.size(19.dp)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "편집",
                tint = colors.muted,
                modifier = Modifier
                    .size(15.dp)
                    .clickable(onClick = onConfigure)
            )
        }

        Spacer(Modifier.height(10.dp))

        Column {
            Text(
                text = block.title.ifBlank { "Gym" },
                color = colors.ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${block.subtitle.ifBlank { "매일 루틴" }} · ${streak}일 연속",
                color = colors.muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (doneToday) "DONE" else "TODAY",
                color = if (doneToday) strong else colors.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(24.dp)
                    .clip(CircleShape)
                    .background(if (doneToday) pointOr(strong, colors.surface) else colors.surfaceAlt)
                    .border(1.dp, if (doneToday) Color.Transparent else colors.border, CircleShape)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = thumbOffset)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (doneToday) onPointOr(colors.onSolid, colors.surface) else Color.White)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HabitGoalRingCard(
    block: DashboardBlock,
    doneToday: Boolean,
    streak: Int,
    modifier: Modifier = Modifier,
    onToggleToday: () -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val strong = colors.darkCardFg
    val point = pointOr(strong, colors.darkCard)
    val goal = block.habitGoalDays.coerceAtLeast(1)
    val progress = (streak.toFloat() / goal).coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(progress, label = "habit-ring")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.darkCard)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleToday()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.clickable(onClick = onConfigure)) {
            Text(
                text = "HABIT · GOAL ${goal}D",
                color = colors.darkCardFg.copy(alpha = 0.56f),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = block.title.ifBlank { "매일 습관" },
                color = colors.darkCardFg,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Day $streak / $goal · ${if (doneToday) "오늘 완료" else "탭해 체크"}",
                color = if (doneToday) strong else colors.darkCardFg.copy(alpha = 0.72f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(56.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sw = 11f
                    val inset = sw / 2f + 2f
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = point,
                        startAngle = -90f,
                        sweepAngle = (360f * animProgress).coerceAtLeast(10f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "달성",
                    tint = if (doneToday) strong else colors.darkCardFg.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ============================================================================
// 8. DEVICE_STATS STYLES — Charge Block & Dark Turbine Radial Gauge
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DeviceChargeBlockCard(
    batteryPct: Int,
    isCharging: Boolean,
    ramUsedPct: Int,
    modifier: Modifier = Modifier,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val strong = if (batteryPct <= LOW_BATTERY_PCT) colors.signalRed else colors.solid
    val onFill = if (batteryPct <= LOW_BATTERY_PCT) Color.White else colors.onSolid
    val fillFrac by animateFloatAsState((batteryPct / 100f).coerceIn(0.12f, 1f), label = "bat-blk")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = if (batteryPct <= LOW_BATTERY_PCT) strong else pointOr(strong, colors.surface),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "$batteryPct%",
                color = colors.ink,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0%", color = colors.muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text("RAM $ramUsedPct%", color = colors.muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text("100%", color = colors.muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        }

        Spacer(Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceAlt)
                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fillFrac)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(strong, strong.copy(alpha = 0.82f))
                        )
                    )
            )
            // A short fill has no room for the words, so they stand beside it.
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                val beside = maxWidth * fillFrac < 88.dp
                val words = if (beside) colors.ink else onFill
                Column(Modifier.align(Alignment.BottomStart).padding(start = (if (beside) maxWidth * fillFrac else 0.dp) + 10.dp, bottom = 8.dp)) {
                    Text(
                        text = if (isCharging) "Charging" else "Battery",
                        color = words,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = if (isCharging) "FAST PWR" else if (batteryPct <= LOW_BATTERY_PCT) "LOW PWR" else "NOMINAL",
                        color = words.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DeviceRadialGaugeCard(
    batteryPct: Int,
    isCharging: Boolean,
    storageFreeGb: Int,
    modifier: Modifier = Modifier,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val strong = if (batteryPct <= LOW_BATTERY_PCT) colors.signalRed else colors.darkCardFg
    val point = if (batteryPct <= LOW_BATTERY_PCT) strong else pointOr(strong, colors.darkCard)
    val sweep by animateFloatAsState((batteryPct / 100f) * 300f, label = "turbine-bat")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.darkCard)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "⚡ $batteryPct%",
                color = colors.darkCardFg,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "${storageFreeGb}GB",
                color = colors.darkCardFg.copy(alpha = 0.55f),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sw = 12f
                    val inset = sw / 2f + 2f
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    drawArc(
                        color = Color.White.copy(alpha = 0.14f),
                        startAngle = 120f,
                        sweepAngle = 300f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = point,
                        startAngle = 120f,
                        sweepAngle = sweep.coerceAtLeast(12f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "전원",
                    tint = strong,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isCharging) "Charging..." else if (batteryPct <= LOW_BATTERY_PCT) "Charge soon" else "Power OK",
                color = colors.darkCardFg.copy(alpha = 0.65f),
                fontSize = 12.sp
            )
            Text(
                text = if (batteryPct <= LOW_BATTERY_PCT) "LOW" else "SYS",
                color = if (batteryPct <= LOW_BATTERY_PCT) strong else colors.darkCardFg.copy(alpha = 0.55f),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// ============================================================================
// 9. NEW WIDGET: PROJECT_TRACKER — Bauman Project Milestone Progress Card
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ProjectTrackerCard(
    block: DashboardBlock,
    isHalfWidth: Boolean,
    modifier: Modifier = Modifier,
    onCompleteNextStep: () -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val isDarkCard = block.cardStyle == CardStyle.DARK
    val bg = when (block.cardStyle) {
        CardStyle.DARK -> colors.darkCard
        CardStyle.ACCENT -> colors.accent
        CardStyle.LIGHT -> colors.surface
    }
    val fg = when (block.cardStyle) {
        CardStyle.DARK -> colors.darkCardFg
        CardStyle.ACCENT -> colors.accentFg
        CardStyle.LIGHT -> colors.ink
    }
    val strong = fg
    val point = pointOr(strong, bg)
    val subFg = fg.copy(alpha = 0.62f)

    val total = block.projectSteps.size
    val done = block.projectSteps.count { it.done }
    val pct = if (total == 0) 0 else ((done * 100f) / total).roundToInt()
    val nextStep = block.projectSteps.firstOrNull { !it.done }
    val animFrac by animateFloatAsState(if (total == 0) 0f else done.toFloat() / total, label = "proj-pct")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onConfigure,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = block.subtitle.takeUnless { it.isBlank() || it == "PROJECT" } ?: "프로젝트",
                    color = subFg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = block.title.ifBlank { "프로젝트 진행률" },
                    color = fg,
                    fontSize = if (isHalfWidth) 17.sp else 21.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Crisp Circular Progress Ring (like Image 1 "22%")
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (nextStep != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCompleteNextStep()
                        } else {
                            onConfigure()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sw = 7f
                    val inset = sw / 2f + 2f
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    drawArc(
                        color = fg.copy(alpha = 0.16f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = point,
                        startAngle = -90f,
                        sweepAngle = (360f * animFrac).coerceAtLeast(if (done > 0) 14f else 0f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "$pct%",
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Divider hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(fg.copy(alpha = 0.10f))
        )

        Spacer(Modifier.height(10.dp))

        // 3-Column Bauman Telemetry Footer: Done | Next (1-tap check!) | Due
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            // The ring above already shows the share that is done.
            if (!isHalfWidth) Column {
                Text("완료", color = subFg, fontSize = 12.sp)
                Text(
                    text = "$done / $total",
                    color = fg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (isHalfWidth) 0.dp else 12.dp, end = if (isHalfWidth) 6.dp else 12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        if (nextStep != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCompleteNextStep()
                        } else onConfigure()
                    }
            ) {
                Text(if (nextStep == null) "상태" else if (isHalfWidth) "다음 단계" else "다음 단계 (탭해 완료)", color = subFg, fontSize = 12.sp, maxLines = 1)
                Text(
                    text = nextStep?.title ?: if (total > 0) "모든 단계 완료 ✓" else "단계 추가하기",
                    color = fg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (block.projectDueLabel.isNotBlank()) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("마감", color = subFg, fontSize = 12.sp)
                    Text(
                        text = block.projectDueLabel,
                        color = strong,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// ============================================================================
// 10. NEW WIDGET: UP_NEXT_TIMELINE — Live Calendar Countdown & Day Timeline
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun UpNextTimelineCard(
    block: DashboardBlock,
    todayEvents: List<CalendarEventItem>,
    hasPermission: Boolean,
    modifier: Modifier = Modifier,
    onRequestPermission: () -> Unit,
    onOpenCalendar: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val accent = if (colors.isMatrix) colors.signalRed else colors.accent
    val isDark = block.cardStyle == CardStyle.DARK
    val bg = if (isDark) colors.darkCard else colors.surface
    val fg = if (isDark) colors.darkCardFg else colors.ink
    val subFg = fg.copy(alpha = 0.62f)

    var nowMillis by remember { mutableIntStateOf(0) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                nowMillis++
                delay(30_000L)
            }
        }
    }

    val now = remember(nowMillis) { System.currentTimeMillis() }
    val zone = ZoneId.systemDefault()
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val todayDate = LocalDate.now()

    val timedEvents = remember(todayEvents) {
        todayEvents.filter { !it.allDay }.sortedBy { it.startMillis }
    }
    val nextEvent = remember(timedEvents, now) {
        timedEvents.firstOrNull { it.startMillis >= now - 15 * 60_000L } ?: todayEvents.firstOrNull()
    }

    val countdownLabel = remember(nextEvent, now) {
        if (nextEvent == null) "오늘 남은 일정 없음"
        else if (nextEvent.allDay) "종일 일정"
        else {
            val diffMin = ((nextEvent.startMillis - now) / 60_000L).toInt()
            when {
                diffMin <= 0 -> "진행 중"
                diffMin < 60 -> "${diffMin}분 후 시작"
                else -> {
                    val h = diffMin / 60
                    val m = diffMin % 60
                    if (m == 0) "${h}시간 후" else "${h}시간 ${m}분 후"
                }
            }
        }
    }

    val eventTimeText = remember(nextEvent) {
        if (nextEvent == null) "--:--"
        else if (nextEvent.allDay) "ALL DAY"
        else Instant.ofEpochMilli(nextEvent.startMillis).atZone(zone).toLocalTime().format(timeFmt)
    }

    if (block.upNextDisplayStyle == UpNextDisplayStyle.DAY_TIMELINE) {
        // Image 1 Right-side Day Timeline Bar style!
        val nowTime = LocalTime.now()
        val dayStartMin = 7 * 60f
        val dayEndMin = 23 * 60f
        val nowFrac = ((nowTime.hour * 60 + nowTime.minute - dayStartMin) / (dayEndMin - dayStartMin)).coerceIn(0f, 1f)
        val eventFracs = remember(timedEvents) {
            timedEvents.map { ev ->
                val lt = Instant.ofEpochMilli(ev.startMillis).atZone(zone).toLocalTime()
                ((lt.hour * 60 + lt.minute - dayStartMin) / (dayEndMin - dayStartMin)).coerceIn(0.04f, 0.96f)
            }
        }

        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(bg)
                .border(1.dp, colors.border, shape)
                .combinedClickable(
                    onClick = { if (!hasPermission) onRequestPermission() else onOpenCalendar() },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = block.title.ifBlank { "오늘 타임라인" },
                    color = subFg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = todayDate.format(DateTimeFormatter.ofPattern("EEEE · M월 d일", Locale.KOREAN)),
                    color = fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(12.dp))

            // Horizontal Bauman Day Timeline Track with Event Nodes
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                val cy = size.height / 2f
                drawLine(
                    color = fg.copy(alpha = 0.20f),
                    start = Offset(6f, cy),
                    end = Offset(size.width - 6f, cy),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
                val nowX = 6f + (size.width - 12f) * nowFrac
                drawLine(
                    color = fg.copy(alpha = 0.72f),
                    start = Offset(6f, cy),
                    end = Offset(nowX, cy),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
                eventFracs.forEach { f ->
                    val ex = 6f + (size.width - 12f) * f
                    drawCircle(
                        color = if (f <= nowFrac) fg else fg.copy(alpha = 0.45f),
                        radius = 6f,
                        center = Offset(ex, cy)
                    )
                }
                // Live current-time marker
                drawCircle(color = fg, radius = 7.5f, center = Offset(nowX, cy))
                drawCircle(color = accent, radius = 4f, center = Offset(nowX, cy))
            }

            Spacer(Modifier.height(12.dp))

            if (!hasPermission) {
                Text("탭해 캘린더 권한 허용", color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text("다음 일정", color = subFg, fontSize = 12.sp)
                        Text(
                            text = eventTimeText,
                            color = fg,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    if (nextEvent != null) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(fg)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = nextEvent.title,
                                color = bg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    } else {
        // Image 1 Top-Left "Up next in 10 mins · 21:30 Night routine" style!
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(bg)
                .border(1.dp, colors.border, shape)
                .combinedClickable(
                    onClick = { if (!hasPermission) onRequestPermission() else onOpenCalendar() },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    }
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Schedule, null, tint = subFg, modifier = Modifier.size(13.dp))
                    Text(
                        text = block.subtitle.ifBlank { "UP NEXT" },
                        color = subFg,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (!hasPermission) "권한 필요" else countdownLabel,
                    color = fg,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(14.dp))

            if (!hasPermission) {
                Text("탭해 캘린더 연동하기", color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = eventTimeText,
                            color = fg,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = nextEvent?.title ?: "여유로운 하루입니다",
                            color = fg,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (todayEvents.size > 1) {
                        Text(
                            text = "+${todayEvents.size - 1}",
                            color = subFg,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 11. NEW WIDGET: METRIC_COUNTER — Semi-Arc Gauge / Big % KPI / Progress Bar
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MetricCounterCard(
    block: DashboardBlock,
    modifier: Modifier = Modifier,
    onAdjust: (Int) -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val strong = colors.solid
    val point = pointOr(strong, colors.surface)
    val target = block.metricTarget.coerceAtLeast(1)
    val value = block.metricValue.coerceAtLeast(0)
    val step = block.metricStep.coerceAtLeast(1)
    val frac = (value.toFloat() / target).coerceIn(0f, 1f)
    val pct = ((value * 100f) / target).roundToInt().coerceAtLeast(0)
    val animFrac by animateFloatAsState(frac, label = "metric-frac")
    val formattedVal = remember(value) { String.format(Locale.US, "%,d", value) }

    when (block.metricDisplayStyle) {
        MetricDisplayStyle.BIG_PERCENT -> {
            // Image 2 "PERFORMANCE 65%" bold industrial dark KPI tile
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(colors.darkCard)
                    .border(1.dp, colors.border, shape)
                    .combinedClickable(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAdjust(step)
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).clickable(onClick = onConfigure)) {
                        Text(
                            text = block.title.ifBlank { "PERFORMANCE" }.uppercase(),
                            color = colors.darkCardFg,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$formattedVal / $target ${block.metricUnit}",
                            color = colors.darkCardFg.copy(alpha = 0.56f),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAdjust(-step)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Remove, "감소", tint = colors.darkCardFg, modifier = Modifier.size(14.dp))
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "$pct%",
                    color = pointOr(colors.darkCardFg, colors.darkCard),
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = (-1.5).sp
                )

                Text(
                    text = "탭하면 +$step ${block.metricUnit}",
                    color = colors.darkCardFg.copy(alpha = 0.52f),
                    fontSize = 12.sp
                )
            }
        }

        MetricDisplayStyle.PROGRESS_BAR -> {
            // Horizontal Goal Progress Bar (Image 1 "Day 48 / Goal 60" style)
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.dp, colors.border, shape)
                    .combinedClickable(
                        onClick = onConfigure,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = block.title.ifBlank { "목표 카운터" },
                            color = colors.ink,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$formattedVal / $target ${block.metricUnit} ($pct%)",
                            color = colors.muted,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceAlt)
                                .clickable { onAdjust(-step) },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.Remove, "감소", tint = colors.ink, modifier = Modifier.size(15.dp)) }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(strong)
                                .clickable { onAdjust(step) },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.Add, "증가", tint = colors.onSolid, modifier = Modifier.size(15.dp)) }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceAlt)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animFrac.coerceAtLeast(0.04f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(point)
                    )
                }
            }
        }

        MetricDisplayStyle.SEMI_ARC -> {
            // Image 2 "1,258 KCal" semi-circular arc gauge!
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.dp, colors.border, shape)
                    .combinedClickable(
                        onClick = onConfigure,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    )
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Canvas(modifier = Modifier.size(124.dp, 88.dp)) {
                        val sw = 16f
                        val inset = sw / 2f + 2f
                        val arcDiameter = min(size.width - inset * 2f, (size.height - inset) * 2f)
                        val left = (size.width - arcDiameter) / 2f
                        val arcSize = Size(arcDiameter, arcDiameter)
                        drawArc(
                            color = colors.surfaceAlt,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(left, inset),
                            size = arcSize,
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = point,
                            startAngle = 180f,
                            sweepAngle = (180f * animFrac).coerceAtLeast(10f),
                            useCenter = false,
                            topLeft = Offset(left, inset),
                            size = arcSize,
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formattedVal,
                            color = colors.ink,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = block.metricUnit.ifBlank { block.title.ifBlank { "GOAL" } },
                            color = colors.muted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceAlt)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAdjust(-step)
                            },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Remove, "감소", tint = colors.ink, modifier = Modifier.size(15.dp)) }

                    Text(
                        text = block.title.ifBlank { "$pct%" },
                        color = colors.muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(strong)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAdjust(step)
                            },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Add, "증가", tint = colors.onSolid, modifier = Modifier.size(15.dp)) }
                }
            }
        }
    }
}
