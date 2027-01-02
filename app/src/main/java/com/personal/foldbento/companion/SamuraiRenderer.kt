package com.personal.foldbento.companion

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The swordsman's pictures, read once for as long as he is on the screen. */
class SamuraiPictures(private val context: Context) {
    private val loaded = mutableStateMapOf<String, ImageBitmap>()
    operator fun get(name: String): ImageBitmap? = loaded[name]

    suspend fun load(names: List<String>) = names.forEach { name ->
        if (name !in loaded) withContext(Dispatchers.IO) {
            runCatching { context.assets.open("samurai/$name.webp").use { BitmapFactory.decodeStream(it) }.asImageBitmap() }.getOrNull()
        }?.let { loaded[name] = it }
    }

    companion object {
        /** What he needs first comes first. */
        val ALL = (listOf(SamuraiPose.FOLD_ARMS) + SamuraiPose.entries).distinct().map { it.file } + listOf("straw_whole", "straw_top", "straw_base")
    }
}

@Composable
fun rememberSamuraiPictures(names: List<String> = SamuraiPictures.ALL, wanted: Boolean = true): SamuraiPictures {
    val context = LocalContext.current.applicationContext
    // Forgotten when he leaves, so he costs no memory while away.
    val pictures = remember(context, wanted) { SamuraiPictures(context) }
    LaunchedEffect(pictures) { if (wanted) pictures.load(names) }
    return pictures
}

private fun DrawScope.picture(image: ImageBitmap, left: Float, top: Float, scale: Float, alpha: Float = 1f) =
    withTransform({ translate(left, top); scale(scale, scale, Offset.Zero) }) { drawImage(image, alpha = alpha) }

fun DrawScope.drawSamurai(f: SamuraiFrame, pictures: SamuraiPictures, still: Boolean = false) {
    val k = f.tall / SAMURAI_TALL
    f.straw?.let { drawStraw(it, k, f.tall, pictures) }
    if (!f.hidden) {
        if (f.grounded) {
            val wide = f.tall * if (f.pose == SamuraiPose.SIT_ON_EDGE) 0f else .36f
            drawOval(Color.Black.copy(alpha = .16f), Offset(f.x - wide / 2, f.y - f.tall * .012f), Size(wide, f.tall * .03f))
        }
        val w = f.window ?: WorldRect(-size.width, -size.height, size.width * 2, size.height * 2)
        clipRect(w.left, w.top, w.right, w.bottom) {
            fun one(p: SamuraiPose, alpha: Float) {
                val image = pictures[p.file] ?: return
                withTransform({
                    translate(f.x, f.y); scale(f.facing * k, k * f.stretch, Offset.Zero); translate(-p.ax.toFloat(), -p.ay.toFloat())
                }) { drawImage(image, alpha = alpha) }
            }
            f.before?.let { one(it, 1f) }
            one(f.pose, f.taken)
        }
    }
    if (f.slash >= 0f && !still) drawSlash(f)
}

private fun DrawScope.drawStraw(b: Straw, k: Float, tall: Float, pictures: SamuraiPictures) {
    val high = STRAW_TALL * k
    // It drops in and gives a little.
    val fall = (b.since / .26f).coerceAtMost(1f)
    val down = (1 - fall * fall) * tall * 1.1f
    val give = if (b.since in .26f..0.50f) sin((b.since - .26f) / .24f * PI.toFloat()) * .06f else 0f
    val fade = if (b.fallen > 1.7f) ((SamuraiEngine.STRAW_GONE - b.fallen) / .9f).coerceIn(0f, 1f) else 1f
    drawOval(Color.Black.copy(alpha = .16f * fall * fade), Offset(b.x - high * .17f, b.y - high * .012f), Size(high * .34f, high * .04f))
    if (!b.cut) {
        val image = pictures["straw_whole"] ?: return
        withTransform({ translate(b.x, b.y - down); scale(k * (1 + give), k * (1 - give), Offset.Zero) }) { drawImage(image, Offset(-image.width / 2f, -image.height + 3f)) }
        return
    }
    // The pictures slope down to the left; the top must slide off on the side away from him.
    pictures["straw_base"]?.let { image ->
        withTransform({ translate(b.x, b.y); scale(-b.away * k, k, Offset.Zero) }) { drawImage(image, Offset(-image.width / 2f, -image.height + 3f), alpha = fade) }
    }
    pictures["straw_top"]?.let { image ->
        val t = b.fallen.coerceAtLeast(0f)
        val slide = (t / .28f).coerceAtMost(1f).let { it * it }
        val tip = ((t - .2f) / .5f).coerceIn(0f, 1f).let { it * it }
        val x = b.x + b.away * high * (.10f * slide + .30f * tip)
        val y = b.y - high + high * (.05f * slide + .68f * tip) + image.height * k / 2
        withTransform({ translate(x, y); rotate(b.away * 96f * tip, Offset.Zero); scale(-b.away * k, k, Offset.Zero) }) { drawImage(image, Offset(-image.width / 2f, -image.height / 2f), alpha = fade) }
    }
}

/** The blade's path, and a few straws on the wind. */
private fun DrawScope.drawSlash(f: SamuraiFrame) {
    val b = f.straw ?: return
    val p = f.slash
    val c = Offset(f.x + f.facing * f.tall * .22f, f.y - f.tall * .52f)
    val r = f.tall * .56f
    val end = -95f + 165f * (p / .35f).coerceAtMost(1f)
    val start = (-95f + 165f * ((p - .2f) / .5f).coerceIn(0f, 1f)).coerceAtMost(end)
    fun at(deg: Float, rad: Float): Offset { val a = deg * PI.toFloat() / 180; return Offset(c.x + f.facing * cos(a) * rad, c.y + sin(a) * rad * .92f) }
    if (end - start > 1f) {
        val path = Path(); val n = 18
        for (i in 0..n) { val q = at(start + (end - start) * i / n, r); if (i == 0) path.moveTo(q.x, q.y) else path.lineTo(q.x, q.y) }
        for (i in n downTo 0) { val u = i / n.toFloat(); val q = at(start + (end - start) * u, r * (1 - .17f * sin(u * PI.toFloat()))); path.lineTo(q.x, q.y) }
        path.close()
        val a = 1 - ((p - .5f) / .5f).coerceIn(0f, 1f)
        drawPath(path, Brush.radialGradient(listOf(Color(0xFFE5121B).copy(alpha = 0f), Color(0xFFE5121B).copy(alpha = .75f * a), Color.White.copy(alpha = a)), c, r))
    }
    for (i in 0..11) {
        val a = (i * 2.399f); val far = f.tall * (.10f + .34f * p) * (.5f + (i * 37 % 10) / 10f)
        val q = Offset(b.x + cos(a) * far + b.away * f.tall * .12f * p, f.y - f.tall * .40f + sin(a) * far * .7f + f.tall * .30f * p * p)
        val l = f.tall * .025f; val turn = a + p * 7
        drawLine(Color(0xFFF2BE4B).copy(alpha = 1 - p), q - Offset(cos(turn) * l, sin(turn) * l), q + Offset(cos(turn) * l, sin(turn) * l), f.tall * .008f, StrokeCap.Round)
    }
}
