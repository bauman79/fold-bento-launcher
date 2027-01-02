package com.personal.foldbento.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.theme.LocalBentoColors
import kotlin.math.roundToInt

/** What tapping the size button does next; a full-width card can only get smaller. */
internal fun sizeActionLabel(block: DashboardBlock): String = if (block.widthSpan >= 2) "좁게" else "넓게"

internal fun canSwapColumn(block: DashboardBlock, foldMode: FoldMode): Boolean =
    foldMode == FoldMode.MAIN && block.widthSpan >= 2

internal fun hasHeightHandle(block: DashboardBlock): Boolean =
    block.type == BlockType.SYSTEM_WIDGET || block.type == BlockType.PHOTO_GALLERY || block.type == BlockType.SCENERY_CARD

/**
 * Top-left corner, in page coordinates, of a [bar] belonging to [card]: just below the card, above it when the page
 * ends there, and always inside the page. Null when the card is scrolled out of sight.
 */
internal fun actionBarPlace(card: Rect, bar: Size, page: Size, endInset: Float, margin: Float, overlap: Float): androidx.compose.ui.geometry.Offset? {
    if (card.bottom <= 0f || card.top >= page.height) return null
    val x = (card.center.x - bar.width / 2).coerceIn(margin, (page.width - endInset - bar.width).coerceAtLeast(margin))
    val lowest = (page.height - margin - bar.height).coerceAtLeast(margin)
    val below = card.bottom - overlap
    val above = card.top + overlap - bar.height
    val y = if (below <= lowest) below else if (above >= margin) above else lowest
    return androidx.compose.ui.geometry.Offset(x, y.coerceAtLeast(margin))
}

/** Keeps the bar at the selected card while the page scrolls or the cards glide. */
internal fun Modifier.besideSelectedWidget(state: WidgetDragState, block: DashboardBlock, endInset: Dp): Modifier =
    layout { measurable, constraints ->
        val bar = measurable.measure(Constraints())
        layout(constraints.maxWidth, constraints.maxHeight) {
            val slot = state.watchedSlot ?: return@layout
            val origin = state.page?.takeIf { it.isAttached }?.positionInRoot() ?: return@layout
            val at = actionBarPlace(
                card = slot.translate(state.shift(block.id, slot.topLeft) - origin),
                bar = Size(bar.width.toFloat(), bar.height.toFloat()),
                page = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()),
                endInset = endInset.toPx(),
                margin = 10.dp.toPx(),
                // A card with a height handle keeps its lower corner free.
                overlap = if (hasHeightHandle(block)) (-4).dp.toPx() else 14.dp.toPx()
            ) ?: return@layout
            bar.place(at.x.roundToInt(), at.y.roundToInt())
        }
    }

/** The actions of the one selected widget. [onClose] is given where the bar stands in for the dock. */
@Composable
internal fun WidgetActionBar(
    block: DashboardBlock,
    foldMode: FoldMode,
    onResize: () -> Unit,
    onSwapColumn: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(20.dp)
    val cell = if (onClose != null) 64.dp else 56.dp
    Row(
        modifier = modifier
            .shadow(12.dp, shape, clip = false)
            .clip(shape)
            .background(Color(0xF7181B23))
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            // A tap between the buttons must not reach the card underneath.
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(horizontal = 4.dp, vertical = if (onClose != null) 2.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onClose != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClickLabel = "선택 해제", role = Role.Button, onClick = onClose)
                    .height(50.dp)
                    .padding(start = 10.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Close, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
                Text(
                    text = blockTypeKoreanLabel(block),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 84.dp)
                )
            }
        }
        val size = sizeActionLabel(block)
        WidgetAction(if (size == "좁게") Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull, size, Color.White, cell, onResize)
        if (canSwapColumn(block, foldMode)) WidgetAction(Icons.Rounded.SwapHoriz, "옆 열로", Color.White, cell, onSwapColumn)
        WidgetAction(Icons.Rounded.Edit, "편집", Color.White, cell, onEdit)
        WidgetAction(Icons.Rounded.DeleteOutline, "삭제", Color(0xFFFF8A82), cell, onDelete)
    }
}

@Composable
private fun WidgetAction(icon: ImageVector, label: String, tint: Color, width: Dp, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(width)
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = tint, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
internal fun DeleteWidgetDialog(block: DashboardBlock, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val colors = LocalBentoColors.current
    val displayTitle = block.title.replace("\n", " ").trim().takeIf { it.isNotBlank() }
    val typeLabel = blockTypeKoreanLabel(block)
    val labelSummary = if (displayTitle != null && displayTitle != typeLabel) "$typeLabel ($displayTitle)" else typeLabel
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (colors.isDark) Color(0xFF242936) else Color(0xFFFFFFFF),
        titleContentColor = colors.ink,
        textContentColor = colors.muted,
        title = {
            Text(
                text = "위젯을 삭제할까요?",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "'$labelSummary' 위젯을 현재 화면에서 제거합니다. 삭제 후 상단 되돌리기(↩)로 복구할 수도 있습니다.",
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onDelete()
                }
            ) {
                Text("삭제", color = Color(0xFFD9534F), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소", color = colors.ink, fontWeight = FontWeight.Medium)
            }
        }
    )
}
