package com.personal.foldbento.voice

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.foldbento.theme.LocalBentoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Head of the 1031 x 1526 portrait. */
private val HEAD = Rect(128, 40, 904, 816)
private const val HEAD_PX = 388

private fun loadHead(assets: android.content.res.AssetManager, character: AvatarCharacter): Bitmap? = runCatching {
    val file = "${character.assets}/neutral." + if (character == AvatarCharacter.MORI) "png" else "webp"
    val whole = assets.open(file).use { BitmapFactory.decodeStream(it) }
    // Averaged down from full size: skipping pixels while decoding leaves specks in the hair.
    whole?.let {
        val half = Matrix().apply { setScale(HEAD_PX / HEAD.width().toFloat(), HEAD_PX / HEAD.height().toFloat()) }
        Bitmap.createBitmap(it, HEAD.left, HEAD.top, HEAD.width(), HEAD.height(), half, true).also { head -> if (head !== it) it.recycle() }
    }
}.getOrNull()

/** Two faces side by side; a tap puts that one on the widget. */
@Composable
fun AvatarCharacterPicker(selected: AvatarCharacter, onSelect: (AvatarCharacter) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalBentoColors.current
    val assets = LocalContext.current.assets
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AvatarCharacter.entries.forEach { character ->
            val on = character == selected
            val head by produceState<Bitmap?>(null, character) { value = withContext(Dispatchers.IO) { loadHead(assets, character) } }
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier.weight(1f).clip(shape).background(if (on) colors.darkCard else colors.surface)
                    .border(if (on) 2.dp else 1.dp, if (on) colors.accent else colors.border, shape)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(character) }
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val fg = if (on) colors.darkCardFg else colors.ink
                Box(Modifier.padding(bottom = 4.dp).size(84.dp).clip(CircleShape).background(colors.surfaceAlt)) {
                    head?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), filterQuality = FilterQuality.Medium) }
                }
                Text(character.defaultName, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(character.summaryKr, color = fg.copy(alpha = .78f), fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
            }
        }
    }
}
