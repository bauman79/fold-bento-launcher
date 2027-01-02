package com.personal.foldbento.voice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.theme.LocalBentoColors

/**
 * Tap a voice to hear it, then press the button to use it. Nothing changes before that.
 * [inheritedVoice] is set where "same as the common setting" is a choice; [selected] is then blank for it.
 */
@Composable
fun VoicePicker(
    provider: VoiceProvider,
    selected: String,
    preview: VoicePreviewUi,
    onPreview: (String) -> Unit,
    onStop: () -> Unit,
    onApply: (String) -> Unit,
    inheritedVoice: String? = null,
    inheritedLabel: String = "공통 설정"
) {
    val colors = LocalBentoColors.current
    val voices = VoiceCatalog.of(provider)
    val inUse = selected.ifBlank { inheritedVoice.orEmpty() }
    val grouped = voices.any { it.female != null }
    var female by remember(provider) { mutableStateOf(voices.firstOrNull { it.id == inUse }?.female ?: true) }
    var picked by remember(provider, selected) { mutableStateOf(inUse) }
    DisposableEffect(provider) { onDispose(onStop) }

    @Composable
    fun Chip(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) = Box(
        modifier.heightIn(min = 42.dp).clip(RoundedCornerShape(11.dp))
            .background(if (on) colors.darkCard else colors.surfaceAlt)
            .border(1.dp, if (on) colors.accent else colors.border, RoundedCornerShape(11.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (on) colors.darkCardFg else colors.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("누르면 바로 들려요. 마음에 들면 밑에 뜨는 버튼으로 적용하세요.", color = colors.muted, fontSize = 12.sp, lineHeight = 17.sp)
        if (grouped) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("여자 목소리 ${voices.count { it.female == true }}", female, Modifier.weight(1f)) { female = true }
            Chip("남자 목소리 ${voices.count { it.female == false }}", !female, Modifier.weight(1f)) { female = false }
        }
        voices.filter { !grouped || it.female == female }.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { voice ->
                    val on = picked == voice.id
                    val mine = preview.voice == voice.id
                    val busy = mine && (preview.loading || preview.playing)
                    val fg = if (on) colors.darkCardFg else colors.ink
                    Row(
                        Modifier.weight(1f).heightIn(min = 54.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (on) colors.darkCard else colors.surfaceAlt)
                            .border(1.dp, if (on) colors.accent else colors.border, RoundedCornerShape(12.dp))
                            .clickable(onClickLabel = if (busy) "멈추기" else "들어보기", role = Role.Button) {
                                picked = voice.id
                                if (busy) onStop() else onPreview(voice.id)
                            }
                            .semantics { stateDescription = if (inUse == voice.id) "사용 중" else if (on) "고름" else "" }
                            .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(voice.id, color = fg, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val hint = if (inUse == voice.id) "사용 중" else voice.hintKr
                            if (hint.isNotBlank()) Text(hint, color = fg.copy(alpha = .78f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (mine && preview.loading) CircularProgressIndicator(Modifier.size(18.dp), color = fg, strokeWidth = 2.dp)
                        else Icon(if (busy) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, tint = fg, modifier = Modifier.size(22.dp))
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            if (preview.message.isNotBlank() && pair.any { it.id == preview.voice }) Text(preview.message, color = colors.accent, fontSize = 12.5.sp, lineHeight = 17.sp)
            if (picked != inUse && pair.any { it.id == picked }) Box(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(colors.accent)
                    .clickable(role = Role.Button) { onApply(picked) }.padding(12.dp),
                contentAlignment = Alignment.Center
            ) { Text("$picked 목소리로 적용", color = colors.accentFg, fontSize = 14.5.sp, fontWeight = FontWeight.Bold) }
        }
        if (inheritedVoice != null && selected.isNotBlank()) Chip("$inheritedLabel 목소리로 되돌리기 ($inheritedVoice)", false, Modifier.fillMaxWidth()) { onApply("") }
    }
}
