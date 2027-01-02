package com.personal.foldbento.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.voice.SharedCard
import com.personal.foldbento.voice.SharedCard.Stage
import com.personal.foldbento.voice.SharedKind
import kotlinx.coroutines.delay

/** A card nobody talks about any more leaves the home screen after this long. */
private const val LEFT_ALONE_MS = 180_000L

/** What is being looked at together, above the dock. [onSeen] gets the minutes watched, or null for all of it. */
@Composable
internal fun SharedCardBar(
    card: SharedCard,
    talking: Boolean,
    homeInFront: Boolean,
    userWords: String,
    /** What the avatar is saying right now, blank while it is silent. */
    avatarWords: String,
    onSeen: (Int?) -> Unit,
    onTalk: () -> Unit,
    onRetry: () -> Unit,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalBentoColors.current
    val shape = RoundedCornerShape(20.dp)
    var picking by remember(card.id, card.stage) { mutableStateOf(false) }
    LaunchedEffect(card.id, card.stage, talking, homeInFront) {
        if (homeInFront && !talking && card.stage != Stage.READING) { delay(LEFT_ALONE_MS); onClose() }
    }
    val kind = card.item.kind
    var reply by remember(card.id, talking) { mutableStateOf("") }
    LaunchedEffect(avatarWords) { if (avatarWords.isNotBlank()) reply = avatarWords }
    Column(
        modifier.widthIn(max = 440.dp).fillMaxWidth().shadow(12.dp, shape, clip = false).clip(shape)
            .background(colors.surface).border(1.dp, colors.border, shape)
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(72.dp, 54.dp).clip(RoundedCornerShape(10.dp)).background(colors.surfaceAlt), Alignment.Center) {
                card.thumb?.let { Image(it.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
                    ?: Icon(
                        when (kind) {
                            SharedKind.VIDEO -> Icons.Rounded.PlayArrow
                            SharedKind.MUSIC -> Icons.Rounded.MusicNote
                            SharedKind.IMAGE -> Icons.Rounded.Image
                            else -> Icons.AutoMirrored.Rounded.Article
                        }, null, Modifier.size(28.dp), tint = colors.ink
                    )
            }
            Column(Modifier.weight(1f)) {
                Text(card.title, color = colors.ink, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val status = when (card.stage) {
                    Stage.ASK -> "어디까지 봤나요?"
                    Stage.READING -> when (kind) { SharedKind.MUSIC -> "듣는 중"; SharedKind.VIDEO, SharedKind.IMAGE -> "보는 중"; else -> "읽는 중" }
                    Stage.READY -> card.seenMinutes?.let { "${it}분까지만 이야기해요" } ?: when (kind) { SharedKind.MUSIC -> "다 들었어요"; SharedKind.VIDEO, SharedKind.IMAGE -> "다 봤어요"; else -> "다 읽었어요" }
                    Stage.FAILED -> card.message
                }
                Text(listOf(card.source, status).filter { it.isNotBlank() }.joinToString(" · "), color = colors.muted, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
        if (card.stage == Stage.READING) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)), color = colors.solid, trackColor = colors.surfaceAlt)
        if (card.stage == Stage.FAILED && (kind == SharedKind.PAGE || kind == SharedKind.VIDEO)) {
            Text(
                // A time past the end may be why; asking for the whole video is the user's choice, never a silent retry.
                if (card.seenMinutes != null) "고른 시간이 영상보다 길 수도 있어요. 끝까지 봤다면 '다 봤어'를 눌러 주세요." else "보던 화면을 캡처해서 공유하면 그 화면을 보고 이야기할 수 있어요.", color = colors.ink, fontSize = 15.sp, lineHeight = 21.sp)
        }
        if (talking && card.stage == Stage.READY && (userWords.isNotBlank() || reply.isNotBlank())) Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (userWords.isNotBlank()) Text("나: $userWords", color = colors.muted, fontSize = 15.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (reply.isNotBlank()) Text(reply, color = colors.ink, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (picking) {
            var minutes by remember(card.id) { mutableIntStateOf(card.seenMinutes ?: ((card.item.startSec + 59) / 60).coerceAtLeast(5)) }
            fun move(by: Int) { minutes = (minutes + by).coerceIn(1, 600) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(-10, -1).forEach { Step(it) { move(it) } }
                Text("${minutes}분까지", Modifier.weight(1f), color = colors.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
                listOf(1, 10).forEach { Step(it) { move(it) } }
            }
            Buttons("취소" to { picking = false }, "여기까지 봤어" to { onSeen(minutes) })
        } else when (card.stage) {
            Stage.ASK -> Buttons("보는 중" to { picking = true }, "다 봤어" to { onSeen(null) })
            Stage.READING -> Buttons("그만 보기" to onClose, null)
            Stage.FAILED -> if (kind == SharedKind.PAGE) Buttons("닫기" to onClose, "다시 하기" to onRetry, "페이지 열기" to onOpen)
            else if (card.seenMinutes != null) Buttons("닫기" to onClose, "시간 고치기" to { picking = true }, "다 봤어" to { onSeen(null) })
            else Buttons("닫기" to onClose, "다시 하기" to onRetry)
            Stage.READY -> when {
                !talking && card.seenMinutes != null -> Buttons("그만 보기" to onClose, "더 봤어" to { picking = true }, "이야기하기" to onTalk)
                !talking -> Buttons("그만 보기" to onClose, "이야기하기" to onTalk)
                card.item.url.isNotBlank() -> Buttons((if (kind == SharedKind.VIDEO) "이어서 보기" else "페이지 열기") to onOpen, "그만 보기" to onClose)
                else -> Buttons("그만 보기" to onClose, null)
            }
        }
    }
}

@Composable
private fun Step(by: Int, onClick: () -> Unit) {
    val colors = LocalBentoColors.current
    NoticeButton(if (by > 0) "+$by" else "−${-by}", colors.surfaceAlt, colors.ink, Modifier.widthIn(min = 52.dp), onClick, 8)
}

@Composable
private fun Buttons(vararg items: Pair<String, () -> Unit>?) {
    val colors = LocalBentoColors.current
    val shown = items.filterNotNull()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEachIndexed { i, (text, run) ->
            val strong = i == items.lastIndex
            NoticeButton(text, if (strong) colors.solid else colors.surfaceAlt, if (strong) colors.onSolid else colors.ink, Modifier.weight(1f), run, 6)
        }
    }
}
