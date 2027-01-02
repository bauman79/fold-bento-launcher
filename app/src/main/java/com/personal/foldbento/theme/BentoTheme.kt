package com.personal.foldbento.theme

import android.app.Activity
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.DisposableEffect
import com.personal.foldbento.model.CardSurfaceStyle
import com.personal.foldbento.model.DarkModeOption
import com.personal.foldbento.model.MatrixBackground
import com.personal.foldbento.model.StyleMode
import com.personal.foldbento.model.ThemePreset

/** At or below this the battery is drawn as a warning. */
const val LOW_BATTERY_PCT = 20

/** The last three days and the day itself are shown as a warning; before and after, the count is calm. */
fun isDdayUrgent(daysLeft: Long): Boolean = daysLeft in 0L..3L

data class BentoColors(
    val isDark: Boolean,
    val isMatrix: Boolean,
    val matrixBg: MatrixBackground,
    val cardSurfaceStyle: CardSurfaceStyle = CardSurfaceStyle.SOLID,
    val cardRadius: Dp,
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val ink: Color,
    val muted: Color,
    val darkCard: Color,
    val darkCardFg: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentFg: Color,
    val pill: Color,
    val pillFg: Color,
    val dockBg: Color,
    val border: Color,
    val signalRed: Color = Color(0xFFE63B32),
    val naverGreen: Color = Color(0xFF03C75A)
) {
    // The accent colour means "now", "today", the main add button or a warning, and nothing else.
    // Everything that only has to stand out from its card (progress, switches, play buttons) uses these.
    /** Strong fill on a [surface] card, with [onSolid] for what is drawn on it. */
    val solid: Color get() = ink
    val onSolid: Color get() = if (isDark) Color(0xFF14171B) else Color.White
    /** What is drawn on a [darkCardFg] button inside a dark card. */
    val onDarkSolid: Color get() = Color(0xFF14171B)
    /** Filled part of a progress bar or ring on a [surface] card. */
    val progress: Color get() = ink.copy(alpha = 0.82f)

    /** The point colour, moved away from the card when a palette's accent would vanish on it. */
    fun pointOn(card: Color): Color {
        val base = if (isMatrix) signalRed else accent
        val solidCard = card.copy(alpha = 1f)
        val away = if (solidCard.luminance() < 0.3f) Color.White else Color.Black
        var mixed = base
        var step = 0
        while (contrast(mixed, solidCard) < 2.8f && step < 8) mixed = lerp(base, away, ++step * 0.1f)
        return mixed
    }
}

/** WCAG contrast of two opaque colours. */
fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + 0.05f
    val y = b.luminance() + 0.05f
    return if (x > y) x / y else y / x
}

/** White where it can be read, otherwise near black. */
fun onPoint(fill: Color): Color = if (contrast(Color.White, fill) >= 3f) Color.White else Color(0xFF14171B)

/** True inside a widget whose point colour is switched on. */
val LocalWidgetPoint = compositionLocalOf { false }

/** [calm], or the point colour when the widget has it switched on. */
@Composable
fun pointOr(calm: Color, card: Color): Color =
    if (LocalWidgetPoint.current) LocalBentoColors.current.pointOn(card) else calm

@Composable
fun onPointOr(calm: Color, card: Color): Color =
    if (LocalWidgetPoint.current) onPoint(LocalBentoColors.current.pointOn(card)) else calm

internal fun paletteFor(
    styleMode: StyleMode,
    matrixBg: MatrixBackground,
    preset: ThemePreset,
    dark: Boolean
): BentoColors {
    if (styleMode == StyleMode.MATRIX) {
        return if (dark) {
            // AULUMU Carbon Dark
            BentoColors(
                isDark = true,
                isMatrix = true,
                matrixBg = matrixBg,
                cardRadius = 18.dp,
                bg = Color(0xFF0D0E10),
                surface = Color(0xFF16181C),
                surfaceAlt = Color(0xFF1F2228),
                ink = Color(0xFFF2F4F7),
                muted = Color(0xFF888F9A),
                darkCard = Color(0xFF0B0C0E),
                darkCardFg = Color(0xFFF2F4F7),
                accent = Color(0xFFE63B32),
                accentSoft = Color(0xFF2B1A1A),
                accentFg = Color(0xFFFFFFFF),
                pill = Color(0xFFF2F4F7),
                pillFg = Color(0xFF0D0E10),
                dockBg = Color(0xEB16181C),
                border = Color(0x24FFFFFF)
            )
        } else {
            // AULUMU Titanium Light (matches HTML preview screenshot 1:1)
            BentoColors(
                isDark = false,
                isMatrix = true,
                matrixBg = matrixBg,
                cardRadius = 18.dp,
                bg = Color(0xFFE4E6EA),
                surface = Color(0xFFF3F4F6),
                surfaceAlt = Color(0xFFDCDFE5),
                ink = Color(0xFF14161A),
                muted = Color(0xFF606670),
                darkCard = Color(0xFF15171B),
                darkCardFg = Color(0xFFF3F4F6),
                accent = Color(0xFFE0352B),
                accentSoft = Color(0xFFF6D9D7),
                accentFg = Color(0xFFFFFFFF),
                pill = Color(0xFF14161A),
                pillFg = Color(0xFFF4F5F7),
                dockBg = Color(0xEEF3F4F6),
                border = Color(0x1E14161A)
            )
        }
    }

    return when (preset) {
        ThemePreset.FOREST -> if (!dark) {
            BentoColors(
                isDark = false,
                isMatrix = false,
                matrixBg = matrixBg,
                cardRadius = 24.dp,
                bg = Color(0xFFF5F3EE),
                surface = Color(0xFFFFFFFF),
                surfaceAlt = Color(0xFFEAECE6),
                ink = Color(0xFF1C2620),
                muted = Color(0xFF6A746D),
                darkCard = Color(0xFF1F3529),
                darkCardFg = Color(0xFFF5F3EE),
                accent = Color(0xFF2E523E),
                accentSoft = Color(0xFFDCE4DA),
                accentFg = Color(0xFFFFFFFF),
                pill = Color(0xFF1C2620),
                pillFg = Color(0xFFF5F3EE),
                dockBg = Color(0xEBFFFFFF),
                border = Color(0x161C2620)
            )
        } else {
            BentoColors(
                isDark = true,
                isMatrix = false,
                matrixBg = matrixBg,
                cardRadius = 24.dp,
                bg = Color(0xFF101613),
                surface = Color(0xFF1A231E),
                surfaceAlt = Color(0xFF24302A),
                ink = Color(0xFFF1F3EE),
                muted = Color(0xFF9AA89F),
                darkCard = Color(0xFF233D2F),
                darkCardFg = Color(0xFFF5F7F3),
                accent = Color(0xFF7CB292),
                accentSoft = Color(0xFF273A2F),
                accentFg = Color(0xFF101613),
                pill = Color(0xFF7CB292),
                pillFg = Color(0xFF101613),
                dockBg = Color(0xE81C2620),
                border = Color(0x22FFFFFF)
            )
        }

        ThemePreset.HONEY -> if (!dark) {
            BentoColors(
                isDark = false,
                isMatrix = false,
                matrixBg = matrixBg,
                cardRadius = 24.dp,
                bg = Color(0xFFF8F6F1),
                surface = Color(0xFFFFFFFF),
                surfaceAlt = Color(0xFFF0ECE2),
                ink = Color(0xFF1B1B1D),
                muted = Color(0xFF737069),
                darkCard = Color(0xFF1D1D1F),
                darkCardFg = Color(0xFFFAF8F4),
                accent = Color(0xFFF2CB57),
                accentSoft = Color(0xFFFBF0CC),
                accentFg = Color(0xFF1B1B1D),
                pill = Color(0xFFF2CB57),
                pillFg = Color(0xFF1B1B1D),
                dockBg = Color(0xEBFFFFFF),
                border = Color(0x141B1B1D)
            )
        } else {
            BentoColors(
                isDark = true,
                isMatrix = false,
                matrixBg = matrixBg,
                cardRadius = 24.dp,
                bg = Color(0xFF131315),
                surface = Color(0xFF1E1E21),
                surfaceAlt = Color(0xFF2A292E),
                ink = Color(0xFFF6F4EE),
                muted = Color(0xFFA09D96),
                darkCard = Color(0xFF2B2820),
                darkCardFg = Color(0xFFFAF6EB),
                accent = Color(0xFFF2CB57),
                accentSoft = Color(0xFF39321C),
                accentFg = Color(0xFF131315),
                pill = Color(0xFFF2CB57),
                pillFg = Color(0xFF131315),
                dockBg = Color(0xE8202024),
                border = Color(0x22FFFFFF)
            )
        }

        ThemePreset.TERRACOTTA -> if (!dark) {
            BentoColors(
                isDark = false,
                isMatrix = false,
                matrixBg = matrixBg,
                cardRadius = 24.dp,
                bg = Color(0xFFF4F2ED),
                surface = Color(0xFFFFFFFF),
                surfaceAlt = Color(0xFFECE8E0),
                ink = Color(0xFF1A1A1C),
                muted = Color(0xFF6F6C68),
                darkCard = Color(0xFF1B1B1D),
                darkCardFg = Color(0xFFF6F4EF),
                accent = Color(0xFFDF6246),
                accentSoft = Color(0xFFF9E2DC),
                accentFg = Color(0xFFFFFFFF),
                pill = Color(0xFFDF6246),
                pillFg = Color(0xFFFFFFFF),
                dockBg = Color(0xEBFFFFFF),
                border = Color(0x141A1A1C)
            )
        } else {
            BentoColors(
                isDark = true,
                isMatrix = false,
                matrixBg = matrixBg,
                cardRadius = 24.dp,
                bg = Color(0xFF141312),
                surface = Color(0xFF201E1D),
                surfaceAlt = Color(0xFF2C2927),
                ink = Color(0xFFF5F2EC),
                muted = Color(0xFFA69F99),
                darkCard = Color(0xFF2F2320),
                darkCardFg = Color(0xFFFAF4F2),
                accent = Color(0xFFE7795F),
                accentSoft = Color(0xFF3C2621),
                accentFg = Color(0xFF141312),
                pill = Color(0xFFE7795F),
                pillFg = Color(0xFF141312),
                dockBg = Color(0xE822201E),
                border = Color(0x22FFFFFF)
            )
        }
    }
}

val LocalBentoColors = staticCompositionLocalOf {
    paletteFor(StyleMode.COLOR, MatrixBackground.CARBON, ThemePreset.FOREST, false)
}

/**
 * Vector-drawn background texture for Matrix (Aulumu) mode: Carbon Weave, Tech Grid, or Matte.
 */
@Composable
fun MatrixBackgroundOverlay(modifier: Modifier = Modifier) {
    val colors = LocalBentoColors.current
    if (!colors.isMatrix || colors.matrixBg == MatrixBackground.MATTE) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        when (colors.matrixBg) {
            MatrixBackground.CARBON -> {
                val step = 22f
                val strokeA = if (colors.isDark) {
                    Color.White.copy(alpha = 0.095f)
                } else {
                    Color.Black.copy(alpha = 0.055f)
                }
                val strokeB = if (colors.isDark) {
                    Color.Black.copy(alpha = 0.48f)
                } else {
                    Color.White.copy(alpha = 0.48f)
                }
                val highlight = if (colors.isDark) {
                    Color(0xFF3A414E).copy(alpha = 0.26f)
                } else {
                    Color.Black.copy(alpha = 0.028f)
                }
                var x = -h
                while (x < w + h) {
                    // 135-degree weave + subtle specular sheen
                    drawLine(strokeA, Offset(x, 0f), Offset(x + h, h), strokeWidth = 5.5f)
                    drawLine(highlight, Offset(x + 7f, 0f), Offset(x + 7f + h, h), strokeWidth = 2.5f)
                    // 45-degree counter-weave for crisp diamond carbon texture
                    drawLine(strokeB, Offset(x + h, 0f), Offset(x, h), strokeWidth = 4.5f)
                    x += step
                }
            }
            MatrixBackground.GRID -> {
                val step = 44f
                val minorLine = if (colors.isDark) {
                    Color.White.copy(alpha = 0.11f)
                } else {
                    Color(0xFF14161A).copy(alpha = 0.12f)
                }
                val majorLine = if (colors.isDark) {
                    Color.White.copy(alpha = 0.20f)
                } else {
                    Color(0xFF14161A).copy(alpha = 0.21f)
                }
                val dotColor = if (colors.isDark) {
                    Color.White.copy(alpha = 0.30f)
                } else {
                    Color(0xFF14161A).copy(alpha = 0.32f)
                }
                var xi = 0
                var x = 0f
                while (x <= w) {
                    val isMajor = xi % 4 == 0
                    drawLine(
                        color = if (isMajor) majorLine else minorLine,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = if (isMajor) 2.2f else 1.5f
                    )
                    x += step
                    xi++
                }
                var yi = 0
                var y = 0f
                while (y <= h) {
                    val isMajor = yi % 4 == 0
                    drawLine(
                        color = if (isMajor) majorLine else minorLine,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (isMajor) 2.2f else 1.5f
                    )
                    y += step
                    yi++
                }
                // Architectural registration dots at major intersections
                var gx = 0f
                while (gx <= w) {
                    var gy = 0f
                    while (gy <= h) {
                        drawCircle(color = dotColor, radius = 2.8f, center = Offset(gx, gy))
                        gy += step * 4f
                    }
                    gx += step * 4f
                }
            }
            MatrixBackground.MATTE -> Unit
        }
    }
}

/** Icon colour a full-screen page asks for when its edges differ from the theme background. */
data class SystemBarIcons(val darkStatus: Boolean, val darkNavigation: Boolean)

val LocalSystemBarIcons = staticCompositionLocalOf<MutableState<SystemBarIcons?>> { mutableStateOf(null) }

/** Dark icons on a light background, light icons on a dark one. */
private fun applySystemBarIcons(view: View, icons: SystemBarIcons) {
    val window = (view.context as? Activity)?.window ?: return
    val controller = WindowCompat.getInsetsController(window, view)
    controller.isAppearanceLightStatusBars = icons.darkStatus
    controller.isAppearanceLightNavigationBars = icons.darkNavigation
}

/**
 * Makes the system draw the icons again after it lost their colour. It ignores a value it already
 * holds, and it only ever sees the last value of a frame, so the opposite has to go out in a frame
 * of its own: a callback posted from inside a frame runs in the next one, after this one was sent.
 */
internal fun resendSystemBarIcons(view: View, wanted: () -> SystemBarIcons) {
    view.postOnAnimation {
        val now = wanted()
        applySystemBarIcons(view, SystemBarIcons(!now.darkStatus, !now.darkNavigation))
        view.postOnAnimation { applySystemBarIcons(view, wanted()) }
    }
}

@Composable
fun FoldBentoTheme(
    styleMode: StyleMode,
    matrixBackground: MatrixBackground,
    preset: ThemePreset,
    darkModeOption: DarkModeOption,
    cardSurfaceStyle: CardSurfaceStyle = CardSurfaceStyle.SOLID,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (darkModeOption) {
        DarkModeOption.SYSTEM -> systemDark
        DarkModeOption.LIGHT -> false
        DarkModeOption.DARK -> true
    }
    val baseColors = paletteFor(styleMode, matrixBackground, preset, useDark)
    val colors = when (cardSurfaceStyle) {
        CardSurfaceStyle.SOLID -> baseColors.copy(cardSurfaceStyle = CardSurfaceStyle.SOLID)
        CardSurfaceStyle.GLASS -> baseColors.copy(
            cardSurfaceStyle = CardSurfaceStyle.GLASS,
            surface = baseColors.surface.copy(alpha = if (useDark) 0.72f else 0.78f),
            surfaceAlt = baseColors.surfaceAlt.copy(alpha = if (useDark) 0.64f else 0.68f),
            darkCard = baseColors.darkCard.copy(alpha = 0.84f),
            dockBg = baseColors.dockBg.copy(alpha = if (useDark) 0.76f else 0.82f),
            border = if (useDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.78f)
        )
        CardSurfaceStyle.CLEAR -> baseColors.copy(
            cardSurfaceStyle = CardSurfaceStyle.CLEAR,
            surface = baseColors.surface.copy(alpha = if (useDark) 0.44f else 0.52f),
            surfaceAlt = baseColors.surfaceAlt.copy(alpha = if (useDark) 0.42f else 0.48f),
            darkCard = baseColors.darkCard.copy(alpha = 0.66f),
            dockBg = baseColors.dockBg.copy(alpha = if (useDark) 0.62f else 0.70f),
            border = if (useDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.84f)
        )
    }

    val view = LocalView.current
    val pageIcons = remember { mutableStateOf<SystemBarIcons?>(null) }
    val barIcons = pageIcons.value ?: SystemBarIcons(!useDark, !useDark)
    if (!view.isInEditMode) {
        SideEffect { applySystemBarIcons(view, barIcons) }
        // The system can drop the icon colour while the launcher is in the background. Coming back
        // is the only time it is sent again: closing the notification shade must not blink.
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val latestIcons = rememberUpdatedState(barIcons)
        DisposableEffect(view, lifecycle) {
            var away = false
            fun back() {
                if (!away || !view.hasWindowFocus() || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
                away = false
                resendSystemBarIcons(view) { latestIcons.value }
            }
            val onLifecycle = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) away = true
                if (event == Lifecycle.Event.ON_RESUME) view.post { back() }
            }
            val onFocus = ViewTreeObserver.OnWindowFocusChangeListener { if (it) back() }
            val observer = view.viewTreeObserver
            lifecycle.addObserver(onLifecycle)
            observer.addOnWindowFocusChangeListener(onFocus)
            onDispose {
                lifecycle.removeObserver(onLifecycle)
                (if (observer.isAlive) observer else view.viewTreeObserver).removeOnWindowFocusChangeListener(onFocus)
            }
        }
    }

    val m3Scheme = if (useDark) {
        darkColorScheme(
            primary = colors.solid,
            onPrimary = colors.onSolid,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceAlt,
            secondaryContainer = colors.surfaceAlt,
            surfaceContainerHighest = colors.surfaceAlt,
            onSurfaceVariant = colors.muted
        )
    } else {
        lightColorScheme(
            primary = colors.solid,
            onPrimary = colors.onSolid,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceAlt,
            secondaryContainer = colors.surfaceAlt,
            surfaceContainerHighest = colors.surfaceAlt,
            onSurfaceVariant = colors.muted
        )
    }

    CompositionLocalProvider(LocalBentoColors provides colors, LocalSystemBarIcons provides pageIcons) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
