package com.personal.foldbento.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.view.Display
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** CameraX analysis stream only: no photo or video capture use case, no file access. */
class CameraXLookCamera(private val context: Context) : LookCamera {

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private class Request(
        val facing: CameraFacing,
        val wantsFrame: () -> Boolean,
        val onFrame: (ByteArray) -> Unit,
        val onFailure: (String) -> Unit
    )

    private val main = Handler(Looper.getMainLooper())
    private val worker by lazy { Executors.newSingleThreadExecutor() }
    private val prefs = context.getSharedPreferences("mori_camera", Context.MODE_PRIVATE)

    private val _preview = MutableStateFlow<Bitmap?>(null)
    override val preview: StateFlow<Bitmap?> = _preview.asStateFlow()
    private val _canSwitchLens = MutableStateFlow(false)
    override val canSwitchLens: StateFlow<Boolean> = _canSwitchLens.asStateFlow()

    // The newest request wins. Anything still running for an older one sees that it is stale.
    @Volatile private var current: Request? = null
    private var owner: Owner? = null

    override fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    override fun start(facing: CameraFacing, wantsFrame: () -> Boolean, onFrame: (ByteArray) -> Unit, onFailure: (String) -> Unit) {
        val request = Request(facing, wantsFrame, onFrame, onFailure)
        current = request
        main.post { open(request) }
    }

    override fun stop() {
        current = null
        _preview.value = null
        main.post { if (current == null) close() }
    }

    override fun switchLens() {
        val request = current?.takeIf { it.facing == CameraFacing.FRONT } ?: return
        main.post {
            if (current !== request) return@post
            prefs.edit().putInt(lensKey(), prefs.getInt(lensKey(), 0) + 1).apply()
            open(request)
        }
    }

    /** The folded and the unfolded screen face different front cameras, so each remembers its own choice. */
    private fun lensKey() = if (context.resources.configuration.smallestScreenWidthDp >= 580) "front_main" else "front_cover"

    private fun open(request: Request) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (current !== request) return@addListener
            runCatching { bind(future.get(), request) }.onFailure { fail(request) }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bind(provider: ProcessCameraProvider, request: Request) {
        close()
        val lens = if (request.facing == CameraFacing.FRONT) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        val cameras = provider.availableCameraInfos.filter { it.lensFacing == lens }
        if (cameras.isEmpty()) return fail(request)
        val chosen: CameraInfo? = if (request.facing == CameraFacing.FRONT) cameras[prefs.getInt(lensKey(), 0).mod(cameras.size)] else null
        _canSwitchLens.value = request.facing == CameraFacing.FRONT && cameras.size > 1
        val selector = CameraSelector.Builder().requireLensFacing(lens).apply {
            if (chosen != null) addCameraFilter { infos -> infos.filter { it == chosen }.ifEmpty { infos } }
        }.build()

        val rotation = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: 0
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder().setResolutionStrategy(
                    ResolutionStrategy(Size(1024, 768), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                ).build()
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setTargetRotation(rotation)
            .build()
        var lastPreview = 0L
        analysis.setAnalyzer(worker) { image ->
            image.use {
                if (current !== request) return@use
                val now = android.os.SystemClock.elapsedRealtime()
                val send = request.wantsFrame()
                val show = now - lastPreview >= PREVIEW_INTERVAL_MS
                if (!send && !show) return@use
                runCatching {
                    val frame = upright(image)
                    if (show) {
                        lastPreview = now
                        val small = scaled(frame, PREVIEW_SIDE, mirror = request.facing == CameraFacing.FRONT)
                        if (current === request) _preview.value = small
                    }
                    if (send && current === request) request.onFrame(jpeg(labelled(frame, request.facing)))
                }
            }
        }

        val next = Owner()
        owner = next
        next.registry.currentState = Lifecycle.State.RESUMED
        val camera = provider.bindToLifecycle(next, selector, analysis)
        camera.cameraInfo.cameraState.observe(next) { state ->
            // Another app took the camera, a policy blocks it, or it broke: turn off instead of retrying unseen.
            if (state.error != null && current === request) fail(request)
        }
    }

    private fun fail(request: Request) {
        if (current !== request) return
        stop()
        request.onFailure("카메라를 열 수 없어요. 다른 앱이 쓰고 있는지 확인해 주세요.")
    }

    private fun close() {
        owner?.registry?.currentState = Lifecycle.State.DESTROYED // CameraX unbinds on destroy
        owner = null
        _canSwitchLens.value = false
        _preview.value = null
    }

    private fun upright(image: ImageProxy): Bitmap {
        val raw = image.toBitmap()
        val scale = (FRAME_SIDE.toFloat() / maxOf(raw.width, raw.height)).coerceAtMost(1f)
        val m = Matrix().apply {
            postScale(scale, scale)
            postRotate(image.imageInfo.rotationDegrees.toFloat())
        }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    }

    private fun scaled(src: Bitmap, side: Int, mirror: Boolean): Bitmap {
        val k = side.toFloat() / maxOf(src.width, src.height)
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postScale(if (mirror) -k else k, k) }, true)
    }

    /** The label tells the AI which way it is looking, whichever provider is used. */
    private fun labelled(src: Bitmap, facing: CameraFacing): Bitmap {
        val out = if (src.isMutable) src else src.copy(Bitmap.Config.ARGB_8888, true)
        val text = if (facing == CameraFacing.FRONT) "전면 카메라 (사용자)" else "후면 카메라 (사용자가 보는 곳)"
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 20f }
        val canvas = Canvas(out)
        paint.color = Color.argb(150, 0, 0, 0)
        canvas.drawRect(0f, 0f, paint.measureText(text) + 16f, 30f, paint)
        paint.color = Color.WHITE
        canvas.drawText(text, 8f, 22f, paint)
        return out
    }

    private fun jpeg(bitmap: Bitmap): ByteArray =
        ByteArrayOutputStream(96 * 1024).also { bitmap.compress(Bitmap.CompressFormat.JPEG, 72, it) }.toByteArray()

    override fun offFrame(): ByteArray? = runCatching {
        val bmp = Bitmap.createBitmap(384, 384, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 48f; textAlign = Paint.Align.CENTER }
        Canvas(bmp).apply { drawColor(Color.BLACK); drawText("카메라 꺼짐", 192f, 208f, paint) }
        jpeg(bmp)
    }.getOrNull()

    private companion object {
        const val FRAME_SIDE = 768
        const val PREVIEW_SIDE = 240
        const val PREVIEW_INTERVAL_MS = 200L
    }
}
