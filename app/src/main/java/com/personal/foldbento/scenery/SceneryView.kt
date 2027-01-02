package com.personal.foldbento.scenery

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.PowerManager
import android.view.Surface
import android.view.TextureView
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.exp
import kotlin.math.sin

/**
 * The little place itself. It moves for a while after it comes into view or is touched, then holds still: a picture
 * that nobody looks at any more should not cost battery. The last frame stays on screen.
 */
@SuppressLint("ViewConstructor")
class SceneryView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    private val files = context.applicationContext.assets
    private val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private var active = false
    private var failed = false
    private var disposed = false
    private var surface: SurfaceTexture? = null
    private var worker: Worker? = null
    private var onShown: (Boolean) -> Unit = {}

    @Volatile private var place = ""
    @Volatile private var still = false
    @Volatile private var wanted: SceneryLook? = null
    @Volatile private var compact = false
    /** Nanoseconds until which it moves. */
    @Volatile private var lively = 0L
    @Volatile private var spinAt = 0L
    /** Seconds of movement so far; kept over pauses so nothing jumps. */
    @Volatile private var clock = 20f

    init {
        isOpaque = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        surfaceTextureListener = this
    }

    /** [shown] is told true after the first frame and false when this phone cannot draw it. */
    fun listen(shown: (Boolean) -> Unit) { onShown = shown }

    fun show(scenery: Scenery, look: SceneryLook, compact: Boolean) {
        if (disposed) return
        val moved = place.isNotEmpty() && place != scenery.asset
        place = scenery.asset
        this.compact = compact
        wanted = look
        if (moved) { failed = false; stop(); wake() }
        sync()
        worker?.poke()
    }

    fun setActive(value: Boolean) {
        if (active == value) return
        active = value
        if (value) wake()
        sync()
    }

    /** No sway and no falling drops: one still picture per change. */
    fun setStill(value: Boolean) { still = value }

    /** Keeps it moving for a while. */
    fun wake() {
        lively = System.nanoTime() + LIVELY_NS
        worker?.poke()
    }

    /** One slow turn all the way round. */
    fun spin() {
        if (still) return
        if (System.nanoTime() - spinAt > SPIN_NS) spinAt = System.nanoTime()
        wake()
    }

    fun dispose() {
        disposed = true
        onShown = {}
        sync()
    }

    private fun stop() { worker?.stop(); worker = null }

    private fun sync() {
        val run = active && !disposed && !failed && isAttachedToWindow && windowVisibility == VISIBLE && isShown && surface != null && place.isNotEmpty()
        if (!run) { stop(); return }
        if (worker == null) worker = Worker(surface!!, place).also { it.poke() }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { stop(); super.onDetachedFromWindow() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); if (visibility == VISIBLE) wake(); sync() }
    override fun onSurfaceTextureAvailable(t: SurfaceTexture, w: Int, h: Int) { surface = t; failed = false; sync() }
    override fun onSurfaceTextureSizeChanged(t: SurfaceTexture, w: Int, h: Int) { worker?.poke() }
    override fun onSurfaceTextureUpdated(t: SurfaceTexture) {}
    override fun onSurfaceTextureDestroyed(t: SurfaceTexture): Boolean {
        if (t === surface) { surface = null; stop() }
        // Released after the last drawing and cleaning up, never during a swap.
        GPU.execute { t.release() }
        return false
    }

    private fun saving(): Boolean = power != null && (power.isPowerSaveMode || power.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE)

    private inner class Worker(private val target: SurfaceTexture, private val asset: String) : Runnable {
        private val done = AtomicBoolean()
        private var next: ScheduledFuture<*>? = null
        private var window: GlWindow? = null
        private var gl: SceneryGl? = null
        private var shown: SceneryLook? = null
        private var goal: SceneryLook? = null
        private var last = 0L
        private var told = false
        private var calm = false
        private var calmAt = 0L

        /** Draws soon. Called from any thread; only the drawing thread touches the rest. */
        fun poke() { if (!done.get()) GPU.execute { if (!done.get()) { next?.cancel(false); run() } } }

        fun stop() { done.set(true); GPU.execute { next?.cancel(false); close() } }

        private fun close() {
            runCatching { gl?.release() }; gl = null
            runCatching { window?.close() }; window = null
        }

        override fun run() {
            if (done.get()) return
            try {
                val now = System.nanoTime()
                val look = wanted ?: return
                val win = window ?: GlWindow(target).also { window = it }
                val g = gl ?: files.open("scenery/$asset.bin").use { SceneryGl(it) }.also { it.init(); gl = it }
                if (now >= calmAt) { calmAt = now + 5_000_000_000L; calm = saving() }
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, .1f)
                last = now
                val quiet = still || calm
                if (goal !== look) goal = look
                val current = shown ?: SceneryLook.of(12f, 6f, 18f, 0, 0f, 15f, 0f).also { it.towards(look, 1f); shown = it }
                current.towards(look, if (quiet) 1f else 1 - exp(-dt * 7f))
                val settled = quiet || current.near(look)
                if (!quiet) clock += dt
                val t = clock
                val turning = (now - spinAt) / SPIN_NS.toFloat()
                val spin = if (spinAt == 0L || turning >= 1f || still) 0f else turning * turning * (3 - 2 * turning) * 360f
                val (w, h) = win.size()
                if (w > 0 && h > 0) {
                    val f = frame(w, h, compact, resources.displayMetrics.density)
                    g.draw(current, t, sin(t * .33f) * 6f + spin, w, h, f[0], f[1], f[2])
                    win.swap()
                    if (!told) { told = true; post { if (!done.get()) onShown(true) } }
                }
                if (!done.get() && (!settled || spin != 0f || !quiet && now < lively)) {
                    val cost = (System.nanoTime() - now) / 1_000_000
                    next = GPU.schedule(this, maxOf(2L, FRAME_MS - cost), TimeUnit.MILLISECONDS)
                } else last = 0L
            } catch (e: Throwable) {
                if (e !is Exception && e !is OutOfMemoryError && e !is LinkageError) throw e
                android.util.Log.w("Scenery", "cannot draw: ${e.javaClass.simpleName} ${e.message}")
                close()
                post { if (!done.get()) { failed = true; this@SceneryView.stop(); onShown(false) } }
            }
        }
    }

    companion object {
        private const val LIVELY_NS = 25_000_000_000L
        private const val SPIN_NS = 7_000_000_000L
        private const val FRAME_MS = 33L
        private val GPU = ScheduledThreadPoolExecutor(1) { Thread(it, "Scenery-GL") }.apply {
            setKeepAliveTime(5, TimeUnit.SECONDS); allowCoreThreadTimeOut(true); removeOnCancelPolicy = true
        }

        /** Where the island stands: x and y of its middle (-1..1) and the part of the width it fills. */
        fun frame(w: Int, h: Int, compact: Boolean, density: Float): FloatArray {
            val high = h / density
            // Free room between the letters above and the clock below, in dp.
            val above = if (compact) 44f else 62f
            val below = if (compact) 30f else 66f
            val room = (high - above - below).coerceAtLeast(60f)
            val size = minOf(if (compact) 1.02f else .98f, room * density * 1.36f / w)
            val middle = above + room * .56f
            return floatArrayOf(0f, 1 - 2 * middle / high, size)
        }
    }
}

/** One EGL context on one surface, with smooth edges where the phone can do that. */
private class GlWindow(texture: SurfaceTexture) {
    private val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var surface: EGLSurface = EGL14.EGL_NO_SURFACE
    private val window = Surface(texture)
    private val one = IntArray(1)
    private val two = IntArray(1)

    init {
        try {
            check(EGL14.eglInitialize(display, one, 0, two, 0)) { "display" }
            val config = config(4) ?: config(0) ?: error("config")
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
            check(context != EGL14.EGL_NO_CONTEXT) { "context" }
            surface = EGL14.eglCreateWindowSurface(display, config, window, intArrayOf(EGL14.EGL_NONE), 0)
            check(surface != EGL14.EGL_NO_SURFACE) { "window" }
            check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "bind" }
        } catch (e: RuntimeException) { close(); throw e }
    }

    private fun config(samples: Int): EGLConfig? {
        val want = intArrayOf(
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT, EGL14.EGL_RENDERABLE_TYPE, 0x40,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL14.EGL_SAMPLES, samples, EGL14.EGL_NONE
        )
        val found = arrayOfNulls<EGLConfig>(1)
        return if (EGL14.eglChooseConfig(display, want, 0, found, 0, 1, one, 0) && one[0] > 0) found[0] else null
    }

    fun size(): Pair<Int, Int> {
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_WIDTH, one, 0)
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_HEIGHT, two, 0)
        return one[0] to two[0]
    }

    fun swap() { check(EGL14.eglSwapBuffers(display, surface)) { "swap" } }

    fun close() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
        if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        // The display is shared by everything the app draws, so it is left alone.
        EGL14.eglReleaseThread()
        window.release()
    }
}
