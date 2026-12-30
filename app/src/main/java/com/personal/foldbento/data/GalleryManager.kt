package com.personal.foldbento.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class GalleryManager(private val context: Context) {

    private val galleryDir: File by lazy {
        File(context.filesDir, "gallery").apply { mkdirs() }
    }

    fun hasMediaImagesPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun requiredMediaPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    /**
     * Uses ImageDecoder (API 29+) so EXIF orientation from Galaxy cameras is automatically respected!
     */
    suspend fun importPickedImages(uris: List<Uri>): List<String> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri ->
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxDim = 1440
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxDim || h > maxDim) {
                        val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                        decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                    }
                }
                val outFile = File(galleryDir, "photo_${UUID.randomUUID()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
                bmp.recycle()
                outFile.absolutePath
            }.getOrNull()
        }
    }

    suspend fun importWallpaper(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val wallDir = File(context.filesDir, "wallpaper").apply { mkdirs() }
            wallDir.listFiles()?.forEach { runCatching { it.delete() } }
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxDim = 2048
                val w = info.size.width
                val h = info.size.height
                if (w > maxDim || h > maxDim) {
                    val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                    decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                }
            }
            val outFile = File(wallDir, "wall_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            bmp.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    fun clearWallpaper() {
        runCatching {
            File(context.filesDir, "wallpaper").listFiles()?.forEach { it.delete() }
        }
    }

    suspend fun pickRandomDevicePhotoUri(): Uri? = withContext(Dispatchers.IO) {
        if (!hasMediaImagesPermission()) return@withContext null
        val ids = mutableListOf<Long>()
        runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                null,
                null,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                var count = 0
                while (cursor.moveToNext() && count < 400) {
                    ids.add(cursor.getLong(idCol))
                    count++
                }
            }
        }
        if (ids.isEmpty()) return@withContext null
        val pickedId = ids.random()
        ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, pickedId)
    }
}
