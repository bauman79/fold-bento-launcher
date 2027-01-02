package com.personal.foldbento.ui

import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.LocalTextStyle
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.data.MarketTickerSnapshot
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.voice.AndroidKoreanSpeechRecognizer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun copyToClipboard(context: Context, label: String, value: String) {
    runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, value))
    }
}

private fun maskSnippetValue(value: String): String {
    val clean = value.trim()
    if (clean.length <= 4) return "••••"
    return "••••" + clean.takeLast(4)
}

/**
 * 1. CLIPBOARD_SNIPPETS — 1-tap Bauman Matrix copy buttons for frequent phrases, bank accounts, addresses.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClipboardSnippetsCard(
    block: DashboardBlock,
    isHalfWidth: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    modifier: Modifier = Modifier,
    onCopyFeedback: (String) -> Unit,
    onConfigure: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)

    if (block.isCollapsed()) {
        CollapsedWidgetTile(
            icon = Icons.Rounded.ContentCopy,
            title = widgetTitle(block),
            summary = if (block.clipboardSnippets.isEmpty()) "비어 있음" else "문구 ${block.clipboardSnippets.size}개",
            modifier = modifier,
            onExpand = onToggleCollapsed,
            onLongPress = onLongPress
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = { if (block.clipboardSnippets.isEmpty()) onConfigure() },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = widgetTitle(block),
                color = colors.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            CollapseButton(onToggleCollapsed, tint = colors.muted)
        }

        if (block.clipboardSnippets.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceAlt)
                    .clickable { onConfigure() }
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("편집에서 계좌·주소·자주 쓰는 문구를 추가하세요", color = colors.muted, fontSize = 15.sp)
            }
        } else {
            block.clipboardSnippets.chunked(if (isHalfWidth) 1 else 2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { item ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.surfaceAlt)
                                .border(1.dp, colors.border, RoundedCornerShape(11.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    copyToClipboard(context, item.label, item.value)
                                    onCopyFeedback("'${item.label}' 복사됨")
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.label,
                                    color = colors.ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "복사",
                                    tint = colors.ink,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (item.masked) maskSnippetValue(item.value) else item.value,
                                color = colors.muted,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (pair.size == 1 && !isHalfWidth) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 2. MARKET_TICKER — Free zero-key live FX & BTC Bauman Matrix numeric ticker.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MarketTickerCard(
    block: DashboardBlock,
    isHalfWidth: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    snapshot: MarketTickerSnapshot,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val symbols = block.marketSymbols.ifEmpty { listOf("USD/KRW", "JPY100/KRW", "EUR/KRW", "BTC/USD") }

    if (block.isCollapsed()) {
        CollapsedWidgetTile(
            icon = Icons.Rounded.CurrencyExchange,
            title = widgetTitle(block),
            summary = marketSummary(symbols, snapshot),
            modifier = modifier,
            dark = true,
            onExpand = onToggleCollapsed,
            onLongPress = onLongPress
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.darkCard)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onRefresh,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = widgetTitle(block),
                    color = colors.darkCardFg,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (snapshot.updatedAtLabel.isNotBlank()) Text(
                    text = snapshot.updatedAtLabel,
                    color = colors.darkCardFg.copy(alpha = 0.72f),
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onRefresh() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "새로고침",
                    tint = colors.darkCardFg,
                    modifier = Modifier.size(20.dp)
                )
            }
            CollapseButton(onToggleCollapsed, tint = colors.darkCardFg.copy(alpha = 0.72f))
        }

        if (snapshot.quotes.isEmpty()) {
            Text(
                text = snapshot.errorText.ifBlank { "시세 불러오는 중..." },
                color = colors.darkCardFg.copy(alpha = 0.72f),
                fontSize = 15.sp
            )
        } else {
            symbols.chunked(if (isHalfWidth) 1 else 2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { sym ->
                        val q = snapshot.quotes[sym]
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.darkCardFg.copy(alpha = 0.06f))
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = q?.labelKr ?: sym,
                                color = colors.darkCardFg.copy(alpha = 0.72f),
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                            RollText(
                                if (q != null) "${q.formattedPrice}${q.unit}" else "--", colors.darkCardFg,
                                LocalTextStyle.current.merge(TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                            )
                        }
                    }
                    if (pair.size == 1 && !isHalfWidth) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 3. VOICE_MEMO_CARD — 1-tap Korean speech-to-text instant memo card (0 API cost).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoiceMemoCard(
    block: DashboardBlock,
    onToggleCollapsed: () -> Unit = {},
    hasMicPermission: Boolean,
    modifier: Modifier = Modifier,
    onRequestMicPermission: () -> Unit,
    onAddVoiceMemo: (String) -> Unit,
    onDeleteVoiceMemo: (String) -> Unit,
    onPromoteToTodo: (String) -> Unit,
    onCopyFeedback: (String) -> Unit,
    onLongPress: () -> Unit
) {
    val colors = LocalBentoColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(colors.cardRadius)
    val recognizer = remember { AndroidKoreanSpeechRecognizer(context.applicationContext) }
    var isRecording by remember(block.id) { mutableStateOf(false) }
    var livePartial by remember(block.id) { mutableStateOf("") }

    DisposableEffect(block.id) {
        onDispose { recognizer.stop() }
    }

    val timeFmt = remember { DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("Asia/Seoul")) }

    val micButton: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (isRecording) Color(0xFFE03E36) else colors.darkCard)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (isRecording) {
                        recognizer.stop()
                        isRecording = false
                        livePartial = ""
                    } else {
                        if (!hasMicPermission) {
                            onRequestMicPermission()
                            return@clickable
                        }
                        isRecording = true
                        livePartial = ""
                        recognizer.startListening(
                            onPartial = { livePartial = it },
                            onRms = {},
                            onFinalResult = { text ->
                                isRecording = false
                                livePartial = ""
                                if (text.isNotBlank()) onAddVoiceMemo(text)
                            },
                            onError = {
                                isRecording = false
                                livePartial = ""
                            }
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                contentDescription = if (isRecording) "녹음 중지" else "음성 메모 시작",
                tint = if (isRecording) Color.White else colors.darkCardFg,
                modifier = Modifier.size(22.dp)
            )
        }
    }

    if (block.isCollapsed()) {
        CollapsedWidgetTile(
            icon = Icons.Rounded.GraphicEq,
            title = widgetTitle(block),
            summary = when {
                isRecording -> livePartial.ifBlank { "말씀하세요" }
                block.voiceMemoEntries.isEmpty() -> "눌러서 말하기"
                else -> block.voiceMemoEntries.first().text
            },
            modifier = modifier,
            highlighted = isRecording,
            onExpand = onToggleCollapsed,
            onLongPress = onLongPress,
            trailing = micButton
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, if (isRecording) colors.accent else colors.border, shape)
            .combinedClickable(
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = widgetTitle(block),
                    color = colors.ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isRecording) livePartial.ifBlank { "말씀하세요. 끝나면 저장돼요" } else "마이크를 누르고 말하면 저장돼요",
                    color = if (isRecording) colors.accent else colors.muted,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            micButton()
            CollapseButton(onToggleCollapsed, tint = colors.muted)
        }

        if (block.voiceMemoEntries.isEmpty()) {
            Text(
                text = "아직 저장된 음성 메모가 없습니다.",
                color = colors.muted,
                fontSize = 15.sp
            )
        } else {
            block.voiceMemoEntries.take(4).forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceAlt)
                        .clickable {
                            copyToClipboard(context, "음성 메모", entry.text)
                            onCopyFeedback("음성 메모 복사됨")
                        }
                        .padding(start = 12.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.text,
                            color = colors.ink,
                            fontSize = 15.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = timeFmt.format(Instant.ofEpochMilli(entry.createdAtMillis)),
                            color = colors.muted,
                            fontSize = 13.5.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onPromoteToTodo(entry.text) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AddTask, "할일로 추가", tint = colors.ink, modifier = Modifier.size(20.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onDeleteVoiceMemo(entry.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, "삭제", tint = colors.muted, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
