package com.personal.foldbento.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

const val DEFAULT_GITHUB_UPDATE_REPO = "bauman79/fold-bento-launcher"

data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
)

enum class AppUpdatePhase {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    NEEDS_INSTALL_PERMISSION,
    ERROR
}

data class AppUpdateUiState(
    val repoSlug: String = DEFAULT_GITHUB_UPDATE_REPO,
    val currentVersionName: String = "",
    val phase: AppUpdatePhase = AppUpdatePhase.IDLE,
    val latestRelease: GitHubReleaseInfo? = null,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val message: String = "",
    val bannerDismissed: Boolean = false
)

object GitHubReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return cleaned.split(".")
            .mapNotNull { part -> part.filter { it.isDigit() }.toIntOrNull() }
            .ifEmpty { listOf(0) }
    }

    fun isNewerVersion(remoteTag: String, currentVersionName: String): Boolean {
        val remote = parseVersionParts(remoteTag)
        val local = parseVersionParts(currentVersionName)
        val len = maxOf(remote.size, local.size)
        for (i in 0 until len) {
            val r = remote.getOrElse(i) { 0 }
            val l = local.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    fun parseLatestReleaseJson(rawJson: String): GitHubReleaseInfo? {
        return runCatching {
            val obj = json.parseToJsonElement(rawJson).jsonObject
            val tag = obj["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (tag.isBlank()) return null
            val name = obj["name"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { tag }
            val body = obj["body"]?.jsonPrimitive?.content?.trim().orEmpty()
            val htmlUrl = obj["html_url"]?.jsonPrimitive?.content?.trim().orEmpty()
            val assets = obj["assets"]?.jsonArray.orEmpty()
            val apkAsset = assets.firstOrNull { elem ->
                val assetName = elem.jsonObject["name"]?.jsonPrimitive?.content.orEmpty()
                assetName.endsWith(".apk", ignoreCase = true)
            }?.jsonObject

            val downloadUrl: String
            val apkName: String
            val apkSize: Long
            if (apkAsset != null) {
                downloadUrl = apkAsset["browser_download_url"]?.jsonPrimitive?.content?.trim().orEmpty()
                apkName = apkAsset["name"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "update.apk" }
                apkSize = apkAsset["size"]?.jsonPrimitive?.longOrNull ?: 0L
            } else {
                val urlMatch = Regex("""(?i)APK_URL:\s*(https://\S+\.apk)""").find(body)
                downloadUrl = urlMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
                apkName = downloadUrl.substringAfterLast('/').ifBlank { "FoldBentoLauncher-$tag.apk" }
                apkSize = 0L
            }
            if (downloadUrl.isBlank()) return null

            GitHubReleaseInfo(
                tagName = tag,
                title = name,
                notes = body,
                htmlUrl = htmlUrl,
                apkDownloadUrl = downloadUrl,
                apkFileName = apkName,
                apkSizeBytes = apkSize
            )
        }.getOrNull()
    }
}

class GitHubAppUpdater(
    private val context: Context,
    private val repoSlug: String = DEFAULT_GITHUB_UPDATE_REPO
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun getCurrentVersionName(): String = runCatching {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        pkgInfo.versionName.orEmpty().ifBlank { "3.3.0" }
    }.getOrDefault("3.3.0")

    fun updateApkFile(): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        return File(dir, "fold-bento-update.apk")
    }

    suspend fun fetchLatestRelease(): Result<GitHubReleaseInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.github.com/repos/$repoSlug/releases/latest"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "FoldBentoLauncher")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    error("아직 GitHub 릴리스가 없습니다")
                }
                if (!resp.isSuccessful) {
                    error("GitHub 응답 오류 (HTTP ${resp.code})")
                }
                val body = resp.body?.string().orEmpty()
                GitHubReleaseParser.parseLatestReleaseJson(body)
                    ?: error("릴리스에 APK 파일이 없습니다")
            }
        }
    }

    suspend fun downloadApk(
        release: GitHubReleaseInfo,
        onProgress: (progress: Float, downloaded: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val targetFile = updateApkFile()
            val tempFile = File(targetFile.parentFile, "fold-bento-update.apk.part")
            val req = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("User-Agent", "FoldBentoLauncher")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("APK 다운로드 실패 (HTTP ${resp.code})")
                }
                val body = resp.body ?: error("다운로드 본문이 비어 있습니다")
                val total = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastEmit = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 80L || (total > 0L && downloaded >= total)) {
                                lastEmit = now
                                val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                onProgress(frac, downloaded, total)
                            }
                        }
                        output.flush()
                        val finalFrac = if (total > 0L) 1f else 0f
                        onProgress(finalFrac, downloaded, total)
                    }
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings() {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
