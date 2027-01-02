package com.personal.foldbento.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.theme.LocalBentoColors
import com.personal.foldbento.voice.VoiceNotice
import kotlinx.coroutines.delay

/** How long the way back stays on screen. */
internal const val VOICE_UNDO_MS = 10_000L

/** Kept inside the card, which a column may clip; the lighter line within sets it off from a dark card. */
internal fun Modifier.changedByVoice(on: Boolean, shape: Shape, color: Color, between: Color): Modifier = if (!on) this else drawWithContent {
    drawContent()
    fun line(inset: Float, width: Float, c: Color) {
        val outline = shape.createOutline(Size(size.width - inset * 2, size.height - inset * 2), layoutDirection, this)
        translate(inset, inset) { drawOutline(outline, c, style = Stroke(width)) }
    }
    line(3.5.dp.toPx(), 2.dp.toPx(), between)
    line(1.5.dp.toPx(), 3.dp.toPx(), color)
}

/**
 * The on-screen side of a spoken request: the way back after a change, the question before a deletion,
 * and the search page when the music app did not start playing.
 */
@Composable
internal fun VoiceNoticeBar(
    notice: VoiceNotice,
    homeInFront: Boolean,
    isMusicPlaying: () -> Boolean,
    onUndo: () -> Unit,
    onDelete: () -> Unit,
    onOpenMusic: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMusic by remember(notice.id) { mutableStateOf(false) }
    LaunchedEffect(notice.id, homeInFront) {
        if (!homeInFront) return@LaunchedEffect
        when (notice.kind) {
            VoiceNotice.Kind.CHANGED -> { delay(VOICE_UNDO_MS); onDismiss() }
            VoiceNotice.Kind.MUSIC -> {
                delay(1_500L) // the music app is still coming to the front, or has just handed back
                if (isMusicPlaying()) onDismiss() else { showMusic = true; delay(VOICE_UNDO_MS); onDismiss() }
            }
            VoiceNotice.Kind.CONFIRM_DELETE -> Unit
        }
    }
    if (notice.kind == VoiceNotice.Kind.MUSIC && !showMusic) return

    val colors = LocalBentoColors.current
    val shape = RoundedCornerShape(18.dp)
    val body = modifier
        .widthIn(max = 440.dp)
        .fillMaxWidth()
        .shadow(12.dp, shape, clip = false)
        .clip(shape)
        .background(colors.darkCard)
        .border(1.dp, colors.darkCardFg.copy(alpha = 0.18f), shape)
        // A tap between the buttons must not reach the widget underneath.
        .pointerInput(Unit) { detectTapGestures { } }
        .semantics { liveRegion = LiveRegionMode.Polite }

    if (notice.kind == VoiceNotice.Kind.CONFIRM_DELETE) {
        Column(body.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(notice.title, color = colors.darkCardFg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                notice.lines.take(5).forEach {
                    Text(it, color = colors.darkCardFg.copy(alpha = 0.82f), fontSize = 15.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (notice.lines.size > 5) Text("외 ${notice.lines.size - 5}줄", color = colors.darkCardFg.copy(alpha = 0.7f), fontSize = 14.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NoticeButton("취소", colors.darkCardFg.copy(alpha = 0.16f), colors.darkCardFg, Modifier.weight(1f), onDismiss)
                NoticeButton("지우기", Color(0xFFD92D27), Color.White, Modifier.weight(1f), onDelete)
            }
        }
    } else {
        val music = notice.kind == VoiceNotice.Kind.MUSIC
        Row(body.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (music) Text("재생이 안 됐나요?", color = colors.darkCardFg.copy(alpha = 0.72f), fontSize = 13.sp)
                Text(notice.title, color = colors.darkCardFg, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            NoticeButton(if (music) "직접 고르기" else "되돌리기", colors.darkCardFg, colors.darkCard, Modifier, if (music) onOpenMusic else onUndo)
        }
    }
}

@Composable
internal fun NoticeButton(text: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> Unit, side: Int = 16) = Box(
    modifier.clip(RoundedCornerShape(12.dp)).background(bg).clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = side.dp),
    contentAlignment = Alignment.Center
) {
    Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
}
