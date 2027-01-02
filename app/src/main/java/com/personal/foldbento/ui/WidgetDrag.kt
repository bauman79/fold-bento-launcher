package com.personal.foldbento.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Where a dragged widget would land: next to [anchorId], or alone in an empty [column]. */
internal data class DropSpot(val anchorId: String?, val before: Boolean, val column: Int, val lineFrom: Offset, val lineTo: Offset)

/** One row of widgets as it stands on the screen, in reading order. */
internal data class DropRow(val ids: List<String>, val rects: List<Rect>, val full: Boolean) {
    val top get() = rects.minOf { it.top }
    val bottom get() = rects.maxOf { it.bottom }
    val left get() = rects.minOf { it.left }
    val right get() = rects.maxOf { it.right }
}

/**
 * Picks the place under the finger. The layout stands still during a drag, so the same finger position
 * always means the same place.
 */
internal fun findDropSpot(
    rows: List<DropRow>, column: Int, draggedId: String, draggedFull: Boolean, finger: Offset, gap: Float, emptyColumn: Rect
): DropSpot? {
    val row = rows.minByOrNull { maxOf(it.top - finger.y, finger.y - it.bottom, 0f) }
        ?: return DropSpot(null, true, column, emptyColumn.topLeft, emptyColumn.topRight)
    val inside = finger.y in row.top..row.bottom
    val spot = if (draggedFull || row.full || !inside) {
        val before = finger.y < (row.top + row.bottom) / 2
        val y = if (before) row.top - gap / 2 else row.bottom + gap / 2
        DropSpot(if (before) row.ids.first() else row.ids.last(), before, column, Offset(row.left, y), Offset(row.right, y))
    } else {
        val i = row.rects.indices.minBy { maxOf(row.rects[it].left - finger.x, finger.x - row.rects[it].right, 0f) }
        val r = row.rects[i]
        val before = finger.x < r.center.x
        val x = if (before) r.left - gap / 2 else r.right + gap / 2
        DropSpot(row.ids[i], before, column, Offset(x, r.top), Offset(x, r.bottom))
    }
    val ids = rows.flatMap { it.ids }
    return spot.takeUnless { draggedId in ids && ids.reordered(draggedId, spot) == ids }
}

private fun List<String>.reordered(id: String, spot: DropSpot): List<String> {
    if (spot.anchorId == id) return this
    val rest = filter { it != id }
    val at = rest.indexOf(spot.anchorId).let { if (it < 0) rest.size else if (spot.before) it else it + 1 }
    return rest.take(at) + id + rest.drop(at)
}

/** The folded screen is one list; only the unfolded one has two columns. */
internal fun List<DashboardBlock>.withWidgetDropped(id: String, spot: DropSpot): List<DashboardBlock> {
    val moved = firstOrNull { it.id == id } ?: return this
    val twoColumns = moved.foldMode == FoldMode.MAIN
    val ids = filter { it.foldMode == moved.foldMode && it.tabId == moved.tabId && (!twoColumns || it.column == spot.column) }
        .sortedBy { it.order }.map { it.id }.reordered(id, spot)
    val order = ids.withIndex().associate { it.value to it.index }
    return map { b ->
        val o = order[b.id] ?: return@map b
        if (b.id == id && twoColumns) b.copy(order = o, column = spot.column) else b.copy(order = o)
    }
}

/** How fast (px/s) the page scrolls while a widget is held near its top or bottom edge. */
internal fun edgeScrollSpeed(y: Float, top: Float, bottom: Float, zone: Float, max: Float): Float {
    val z = minOf(zone, (bottom - top) / 4)
    if (z <= 0f) return 0f
    return when {
        y < top + z -> -max * ((top + z - y) / z).coerceAtMost(1f)
        y > bottom - z -> max * ((y - bottom + z) / z).coerceAtMost(1f)
        else -> 0f
    }
}

/**
 * Moves widgets of one page in edit mode. A held widget stays exactly under the finger and nothing else moves;
 * a line shows where it will land. Every change of order then glides from the old places to the new ones.
 * All positions are in root coordinates, so scrolling the page under the finger needs no correction.
 */
@Stable
internal class WidgetDragState(private val scope: CoroutineScope, val list: LazyListState) {
    var heldId by mutableStateOf<String?>(null)
        private set
    /** Held, or still gliding to its place: drawn above the others. */
    var liftedId by mutableStateOf<String?>(null)
        private set
    var spot by mutableStateOf<DropSpot?>(null)
        private set
    var page by mutableStateOf<LayoutCoordinates?>(null)

    /** Finds the place for (widget, finger). Replaced on each composition with the current rows. */
    var locate: (String, Offset) -> DropSpot? = { _, _ -> null }
    var onDrop: (String, DropSpot) -> Unit = { _, _ -> }
    var onSpotChange: () -> Unit = {}

    val slots = HashMap<String, Rect>()

    /** The selected widget's place, observable so that its buttons can stay beside it. */
    var watchedSlot by mutableStateOf<Rect?>(null)
        private set
    private var watchedId: String? = null

    fun watch(id: String?) {
        watchedId = id
        watchedSlot = slots[id]
    }

    fun place(id: String, at: Rect) {
        slots[id] = at
        if (id == watchedId) watchedSlot = at
    }

    private var finger by mutableStateOf(Offset.Zero)
    private var grip = Offset.Zero
    private var from by mutableStateOf<Map<String, Offset>>(emptyMap())
    private var progress by mutableFloatStateOf(1f)
    private var glide: Job? = null

    val fingerY get() = finger.y

    /** How far the widget is drawn from its slot. */
    fun shift(id: String, slot: Offset): Offset {
        if (id == heldId) return finger - grip - slot
        if (progress >= 1f) return Offset.Zero
        val start = from[id] ?: return Offset.Zero
        return (start - slot) * (1f - progress)
    }

    fun hold(id: String, at: Offset) {
        val slot = slots[id]?.topLeft ?: return
        grip = at - slot - shift(id, slot)
        finger = at
        heldId = id
        liftedId = id
        spot = null
    }

    fun move(to: Offset) {
        if (heldId == null) return
        finger = to
        retarget()
    }

    fun retarget() {
        val id = heldId ?: return
        val next = locate(id, finger)
        val moved = next?.anchorId != spot?.anchorId || next?.before != spot?.before || next?.column != spot?.column
        if (next != spot) spot = next
        if (moved && next != null) onSpotChange()
    }

    fun release(drop: Boolean) {
        val id = heldId ?: return
        // The page may have scrolled since the finger last moved.
        val target = if (drop) locate(id, finger) else null
        if (target == null) rearrange {} else rearrange(rowsLeavingAbove(id)) { onDrop(id, target) }
    }

    /**
     * How many rows disappear above the visible part when [id] leaves its place: one for a full card that was
     * carried down from above, unknown for a small one, whose neighbours regroup.
     */
    private fun rowsLeavingAbove(id: String): Int? {
        val p = page?.takeIf { it.isAttached } ?: return 0
        val slot = slots[id] ?: return null
        return if (slot.bottom > p.positionInRoot().y) 0 else if (slot.width > p.size.width * 0.6f) 1 else null
    }

    /** Runs [change] and lets every widget glide from where it is seen now to its new place. */
    fun rearrange(rowsLeavingAbove: Int? = 0, change: () -> Unit) {
        from = slots.mapValues { (id, r) -> r.topLeft + shift(id, r.topLeft) }
        progress = 0f
        heldId = null
        spot = null
        // Without a request the list follows its first visible row, even when that very row is the one moving.
        when (rowsLeavingAbove) {
            0 -> list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
            1 -> list.requestScrollToItem((list.firstVisibleItemIndex - 1).coerceAtLeast(0), list.firstVisibleItemScrollOffset)
            else -> Unit
        }
        change()
        glide?.cancel()
        glide = scope.launch {
            animate(0f, 1f, animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { v, _ -> progress = v }
            progress = 1f
            if (heldId == null) liftedId = null
        }
    }

    /** The widget left the screen for another reason, such as folding the phone. */
    fun forget(id: String) {
        slots.remove(id)
        if (id == watchedId) watchedSlot = null
        if (heldId == id) {
            heldId = null
            liftedId = null
            spot = null
        }
    }
}

/** Put on the widget's own place: reports the place and draws the widget where the finger or the glide wants it. */
internal fun Modifier.widgetSlot(state: WidgetDragState, id: String): Modifier = this
    .onGloballyPositioned { c ->
        if (c.isAttached) {
            val p = c.positionInRoot()
            state.place(id, Rect(p, Offset(p.x + c.size.width, p.y + c.size.height)))
        }
    }
    .layout { measurable, constraints ->
        val p = measurable.measure(constraints)
        layout(p.width, p.height) {
            val slot = coordinates?.takeIf { it.isAttached }?.positionInRoot()
            p.placeWithLayer(0, 0) {
                val by = if (slot == null) Offset.Zero else state.shift(id, slot)
                translationX = by.x
                translationY = by.y
            }
        }
    }

/** Put on the page: draws the landing line above everything. */
internal fun Modifier.dropLine(state: WidgetDragState, color: Color): Modifier = this
    .onGloballyPositioned { state.page = it }
    .drawWithContent {
        drawContent()
        val s = state.spot ?: return@drawWithContent
        val origin = state.page?.takeIf { it.isAttached }?.positionInRoot() ?: return@drawWithContent
        drawLine(Color.White, s.lineFrom - origin, s.lineTo - origin, 8.dp.toPx(), StrokeCap.Round)
        drawLine(color, s.lineFrom - origin, s.lineTo - origin, 5.dp.toPx(), StrokeCap.Round)
    }

@Composable
internal fun WidgetEdgeScroll(state: WidgetDragState) {
    val density = LocalDensity.current
    val held = state.heldId
    LaunchedEffect(held) {
        if (held == null) return@LaunchedEffect
        val zone = with(density) { 88.dp.toPx() }
        val max = with(density) { 760.dp.toPx() }
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
            last = now
            val page = state.page?.takeIf { it.isAttached } ?: continue
            val top = page.positionInRoot().y
            val speed = edgeScrollSpeed(state.fingerY, top, top + page.size.height, zone, max)
            if (speed != 0f) {
                state.list.scrollBy(speed * seconds)
                state.retarget()
            }
        }
    }
}
