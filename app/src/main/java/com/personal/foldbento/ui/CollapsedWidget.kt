package com.personal.foldbento.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.data.MarketTickerSnapshot
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.TodoItem
import com.personal.foldbento.model.TodoSource
import com.personal.foldbento.theme.LocalBentoColors

/** Titles the app itself wrote in earlier versions. A title typed by the user is never replaced. */
private val BUILT_IN_TITLES = setOf(
    "자주 쓰는 문구 · 복사", "QUICK MEMO", "음성 즉시 메모", "TASKS // TODO"
)

/** Short Korean title that also fits a folded half-width tile. */
internal fun widgetTitle(block: DashboardBlock): String =
    block.title.trim().takeUnless { it.isBlank() || it in BUILT_IN_TITLES } ?: when (block.type) {
        BlockType.CLIPBOARD_SNIPPETS -> "원탭 복사"
        BlockType.MEMO_CARD -> "메모"
        BlockType.VOICE_MEMO_CARD -> "음성 메모"
        BlockType.MARKET_TICKER -> "환율 · 시세"
        BlockType.TODO_CARD -> "오늘의 할 일"
        else -> ""
    }

/** First written line of a memo. */
internal fun memoSummary(text: String): String =
    text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "비어 있음"

internal fun todoSummary(todos: List<TodoItem>, listId: String, source: TodoSource): String {
    if (source == TodoSource.EXTERNAL) return "외부 앱 연결"
    val own = todos.filter { it.listId.ifBlank { "default" } == listId.ifBlank { "default" } }
    val left = own.filter { !it.done }
    return when {
        own.isEmpty() -> "비어 있음"
        left.isEmpty() -> "모두 완료"
        left.size == 1 -> left.first().title
        else -> "${left.size}개 남음"
    }
}

/** First quote that has a value, e.g. "미국 달러 1,450원". */
internal fun marketSummary(symbols: List<String>, snapshot: MarketTickerSnapshot): String =
    symbols.firstNotNullOfOrNull { snapshot.quotes[it] }
        ?.let { "${it.labelKr} ${it.formattedPrice}${it.unit}" } ?: "연결 대기 중"

/** A folded widget: icon, name and one line. Tapping it opens the full card. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CollapsedWidgetTile(
    icon: ImageVector,
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
    highlighted: Boolean = false,
    onExpand: () -> Unit,
    onLongPress: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val ink = if (dark) colors.darkCardFg else colors.ink
    val sub = if (dark) colors.darkCardFg.copy(alpha = 0.72f) else colors.muted
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(if (dark) colors.darkCard else colors.surface)
            .border(1.dp, if (highlighted) colors.accent else colors.border, shape)
            .combinedClickable(
                onClickLabel = "펼치기",
                onClick = onExpand,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(start = 14.dp, end = if (trailing == null) 10.dp else 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, null, tint = if (dark) colors.darkCardFg else colors.ink, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(text = summary, color = sub, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) trailing()
        else Icon(Icons.Rounded.ExpandMore, null, tint = sub, modifier = Modifier.size(20.dp))
    }
}

/** Folds an open card. The touch area is larger than the arrow. */
@Composable
internal fun CollapseButton(onCollapse: () -> Unit, tint: Color) {
    Box(
        modifier = Modifier
            .offset(x = 8.dp)
            .size(40.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onCollapse),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.ExpandLess, "접기", tint = tint, modifier = Modifier.size(22.dp))
    }
}
