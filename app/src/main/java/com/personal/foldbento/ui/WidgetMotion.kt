package com.personal.foldbento.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs

// Small movements for the moment something changes. Nothing here runs on by itself, and nothing runs when a card is first drawn.

/** "움직임 줄이기" is on: every change is shown at once. */
val LocalStillWidgets = staticCompositionLocalOf { false }

/** Counts from the last number to this one. A step of one or two has nothing to count through and shows at once. */
@Composable
internal fun rolling(value: Int): Int {
    val last = remember { intArrayOf(value, value) }
    if (last[1] != value) { last[0] = last[1]; last[1] = value }
    val shown by animateIntAsState(value, if (LocalStillWidgets.current || abs(last[1] - last[0]) <= 2) snap() else tween(550, easing = FastOutSlowInEasing), label = "count")
    return shown
}

/** One bounce at the moment [on] becomes true. */
internal fun Modifier.pop(on: Boolean): Modifier = composed {
    val still = LocalStillWidgets.current
    val size = remember { Animatable(1f) }
    var was by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !was && !still) { size.snapTo(.55f); size.animateTo(1f, spring(dampingRatio = .38f, stiffness = Spring.StiffnessMediumLow)) } else size.snapTo(1f)
        was = on
    }
    graphicsLayer { scaleX = size.value; scaleY = size.value }
}

/** A line that is drawn through the words when they are done, as with a pen. */
@Composable
internal fun StrikeText(text: String, done: Boolean, color: Color, style: TextStyle, maxLines: Int, modifier: Modifier = Modifier) {
    val drawn by animateFloatAsState(if (done) 1f else 0f, if (LocalStillWidgets.current) snap() else tween(if (done) 320 else 140), label = "strike")
    var lines by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, onTextLayout = { lines = it },
        modifier = modifier.drawWithContent {
            drawContent()
            val l = lines ?: return@drawWithContent
            if (drawn <= 0f) return@drawWithContent
            val all = (0 until l.lineCount).sumOf { (l.getLineRight(it) - l.getLineLeft(it)).toDouble() }.toFloat()
            var left = all * drawn
            for (i in 0 until l.lineCount) {
                val a = l.getLineLeft(i); val w = (l.getLineRight(i) - a).coerceAtMost(left)
                if (w <= 0f) break
                val y = l.getLineTop(i) + (l.getLineBottom(i) - l.getLineTop(i)) * .54f
                drawLine(color, Offset(a, y), Offset(a + w, y), 1.4.dp.toPx())
                left -= w
            }
        }
    )
}

/** Only the characters that changed turn over. */
@Composable
internal fun RollText(text: String, color: Color, style: TextStyle, modifier: Modifier = Modifier) {
    if (LocalStillWidgets.current) { Text(text, color = color, style = style, maxLines = 1, modifier = modifier); return }
    Row(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) {
        // Counted from the right, so a new digit in front does not move the others' places.
        text.forEachIndexed { i, c ->
            key(text.length - i) {
                AnimatedContent(
                    c, label = "digit", modifier = Modifier.clipToBounds(),
                    transitionSpec = { (slideInVertically(tween(380)) { it } + fadeIn(tween(380))) togetherWith (slideOutVertically(tween(380)) { -it } + fadeOut(tween(260))) using SizeTransform(clip = false) }
                ) { Text(it.toString(), color = color, style = style, maxLines = 1, softWrap = false) }
            }
        }
    }
}

/** The next photo fades in and draws back a little, then rests. */
@Composable
internal fun SettlingPhoto(model: Any, modifier: Modifier = Modifier, photo: @Composable (Any) -> Unit) {
    if (LocalStillWidgets.current) { Box(modifier) { photo(model) }; return }
    val first = remember { model }
    Crossfade(model, modifier, tween(700), label = "photo") { shown ->
        val zoom = remember(shown) { Animatable(if (shown == first) 1f else 1.10f) }
        LaunchedEffect(shown) { zoom.animateTo(1f, tween(5200, easing = LinearOutSlowInEasing)) }
        Box(Modifier.graphicsLayer { scaleX = zoom.value; scaleY = zoom.value }) { photo(shown) }
    }
}
