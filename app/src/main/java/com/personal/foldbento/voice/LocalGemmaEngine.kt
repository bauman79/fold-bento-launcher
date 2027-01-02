package com.personal.foldbento.voice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import java.io.File
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import net.ladenthin.llama.LlamaModel
import net.ladenthin.llama.parameters.ChatRequest
import net.ladenthin.llama.parameters.ModelParameters
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class LocalModelValidation(
    val isValid: Boolean,
    val fileName: String = "",
    val sizeBytes: Long = 0L,
    val errorMessage: String = ""
)

data class ImportedLocalModel(
    val absolutePath: String,
    val displayName: String,
    val sizeBytes: Long
)

/**
 * Manages user-imported on-device `.task` / `.litertlm` (MediaPipe) and `.gguf` (llama.cpp) model files
 * in app-private storage (`filesDir/local_models/`) so models persist across all future in-app updates.
 */
object LocalModelStorage {
    const val GEMMA_3N_E2B_URL = "https://huggingface.co/google/gemma-3n-E2B-it-litert-preview/tree/main"
    const val GEMMA_3N_E4B_URL = "https://huggingface.co/google/gemma-3n-E4B-it-litert-preview/tree/main"
    const val EXAONE_4_0_1_2B_GGUF_URL = "https://huggingface.co/LGAI-EXAONE/EXAONE-4.0-1.2B-GGUF/tree/main"
    const val EXAONE_3_5_2_4B_GGUF_URL = "https://huggingface.co/LGAI-EXAONE/EXAONE-3.5-2.4B-Instruct-GGUF/tree/main"
    const val HYPERCLOVA_X_1_5B_GGUF_URL = "https://huggingface.co/naver-ellm/HyperCLOVAX-SEED-Text-Instruct-1.5B-GGUF/tree/main"
    private val VALID_EXTENSIONS = setOf("task", "litertlm", "bin", "tflite", "gguf")

    fun isGgufPath(path: String): Boolean = path.trim().lowercase(Locale.ROOT).endsWith(".gguf")

    fun engineLabelForPath(path: String): String =
        if (isGgufPath(path)) "llama.cpp (GGUF)" else "MediaPipe (LiteRT)"

    fun modelsDir(context: Context): File = File(context.filesDir, "local_models").apply { mkdirs() }

    fun validateModelFile(path: String): LocalModelValidation {
        val clean = path.trim()
        if (clean.isBlank()) {
            return LocalModelValidation(false, errorMessage = "로컬 모델 파일이 선택되지 않았습니다.")
        }
        val f = File(clean)
        if (!f.exists() || !f.isFile || !f.canRead()) {
            return LocalModelValidation(false, errorMessage = "선택된 모델 파일을 찾을 수 없습니다.")
        }
        val ext = f.extension.lowercase(Locale.ROOT)
        if (ext !in VALID_EXTENSIONS) {
            return LocalModelValidation(false, f.name, f.length(), "지원하지 않는 모델 형식입니다 (.task / .litertlm / .gguf 지원).")
        }
        if (f.length() < 1024L * 1024L) {
            return LocalModelValidation(false, f.name, f.length(), "모델 파일 크기가 너무 작습니다. 정상 다운로드 여부를 확인해 주세요.")
        }
        return LocalModelValidation(true, f.name, f.length())
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        if (gb >= 1.0) return String.format(Locale.US, "%.2f GB", gb)
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.0f MB", mb)
    }

    fun importFromUri(
        context: Context,
        uri: Uri,
        onProgress: ((Float) -> Unit)? = null
    ): Result<ImportedLocalModel> = runCatching {
        val cr = context.contentResolver
        var fileName = "local-model.gguf"
        var expectedSize = -1L
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val n = c.getString(0)
                if (!n.isNullOrBlank()) fileName = n
                if (!c.isNull(1)) expectedSize = c.getLong(1)
            }
        }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val ext = safeName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        require(ext in VALID_EXTENSIONS) {
            "지원 모델 파일(.gguf, .task, .litertlm)을 선택해 주세요. (선택됨: $fileName)"
        }

        val dir = modelsDir(context)
        // Clean up older imported model files to avoid wasting gigabytes of storage
        dir.listFiles()?.forEach { old ->
            if (old.name != safeName) runCatching { old.delete() }
        }
        val tmpFile = File(dir, "$safeName.tmp")
        val targetFile = File(dir, safeName)

        cr.openInputStream(uri)?.use { input ->
            tmpFile.outputStream().use { output ->
                val buf = ByteArray(1024 * 1024)
                var copied = 0L
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    output.write(buf, 0, read)
                    copied += read
                    if (expectedSize > 0L) {
                        onProgress?.invoke((copied.toFloat() / expectedSize.toFloat()).coerceIn(0f, 1f))
                    }
                }
                output.flush()
            }
        } ?: error("선택한 파일을 읽을 수 없습니다.")

        if (targetFile.exists()) targetFile.delete()
        check(tmpFile.renameTo(targetFile)) { "모델 파일 저장에 실패했습니다." }

        ImportedLocalModel(
            absolutePath = targetFile.absolutePath,
            displayName = fileName,
            sizeBytes = targetFile.length()
        )
    }

    fun deleteModelFile(path: String): Boolean {
        if (path.isBlank()) return false
        return runCatching { File(path).delete() }.getOrDefault(false)
    }
}

/**
 * Zero-API-key online web search helper for Local Gemma 3n mode!
 * Queries Korean Wikipedia REST summary + DuckDuckGo Instant Answer so the local model
 * can answer live factual/online questions without any paid API key.
 */
object FreeOnlineWebSearch {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun search(query: String): WebSearchResult {
        val clean = query.trim().take(120)
        if (clean.isBlank()) return WebSearchResult("invalid_query", "")

        val sources = mutableListOf<VoiceCitationSource>()
        val snippets = mutableListOf<String>()

        // 1. DuckDuckGo Instant Answer JSON (free, no key)
        runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val req = Request.Builder()
                .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                .header("User-Agent", "FoldBentoLauncher/3.7")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val parsed = parseDuckDuckGoJson(resp.body?.string().orEmpty())
                    if (parsed.first.isNotBlank()) snippets.add(parsed.first)
                    sources.addAll(parsed.second)
                }
            }
        }

        // 2. Korean Wikipedia OpenSearch + Summary (free, no key, great for Korean knowledge!)
        runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val searchReq = Request.Builder()
                .url("https://ko.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=2&namespace=0&format=json")
                .header("User-Agent", "FoldBentoLauncher/3.7")
                .get()
                .build()
            val topTitle = client.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) null
                else {
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    arr.optJSONArray(1)?.optString(0)?.takeIf { it.isNotBlank() }
                }
            }
            if (!topTitle.isNullOrBlank()) {
                val encTitle = URLEncoder.encode(topTitle.replace(' ', '_'), "UTF-8")
                val sumReq = Request.Builder()
                    .url("https://ko.wikipedia.org/api/rest_v1/page/summary/$encTitle")
                    .header("User-Agent", "FoldBentoLauncher/3.7")
                    .get()
                    .build()
                client.newCall(sumReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val parsed = parseWikipediaSummaryJson(resp.body?.string().orEmpty())
                        if (parsed.first.isNotBlank()) snippets.add(parsed.first)
                        parsed.second?.let { sources.add(it) }
                    }
                }
            }
        }

        if (snippets.isEmpty()) {
            return WebSearchResult("no_results", "")
        }
        val ts = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("Asia/Seoul")).format(Instant.now())
        val grounding = VoiceGroundingInfo(
            headerLabel = "무료 온라인 검색 근거",
            timestampLabel = "조회 시각: $ts KST",
            searchQueries = listOf(clean),
            sources = sources.distinctBy { it.url }.take(4)
        )
        return WebSearchResult(
            status = "ok",
            summaryText = snippets.joinToString("\n").take(700),
            grounding = grounding
        )
    }

    internal fun parseDuckDuckGoJson(rawJson: String): Pair<String, List<VoiceCitationSource>> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return "" to emptyList()
        val sources = mutableListOf<VoiceCitationSource>()
        val parts = mutableListOf<String>()

        val abstractText = root.optString("AbstractText", "").trim()
        val abstractUrl = root.optString("AbstractURL", "").trim()
        val heading = root.optString("Heading", "").trim()
        if (abstractText.isNotBlank()) {
            parts.add(abstractText)
            if (abstractUrl.startsWith("http")) {
                sources.add(VoiceCitationSource(title = heading.ifBlank { "DuckDuckGo" }, url = abstractUrl))
            }
        }
        val related = root.optJSONArray("RelatedTopics")
        if (related != null && parts.isEmpty()) {
            for (i in 0 until minOf(related.length(), 3)) {
                val item = related.optJSONObject(i) ?: continue
                val t = item.optString("Text", "").trim()
                val u = item.optString("FirstURL", "").trim()
                if (t.isNotBlank()) parts.add(t)
                if (u.startsWith("http")) sources.add(VoiceCitationSource(title = t.take(40), url = u))
            }
        }
        return parts.joinToString(" ").take(450) to sources
    }

    internal fun parseWikipediaSummaryJson(rawJson: String): Pair<String, VoiceCitationSource?> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return "" to null
        val title = root.optString("title", "").trim()
        val extract = root.optString("extract", "").trim()
        val url = root.optJSONObject("content_urls")?.optJSONObject("mobile")?.optString("page", "")
            ?.takeIf { it.startsWith("http") }
            ?: root.optJSONObject("content_urls")?.optJSONObject("desktop")?.optString("page", "").orEmpty()
        val source = if (url.startsWith("http")) VoiceCitationSource(title = "위키백과 · $title", url = url) else null
        return extract.take(450) to source
    }

    /**
     * Free, zero-API-key Google News Korea RSS fetcher for live today's headlines & topic news.
     */
    fun searchNews(topicQuery: String = ""): WebSearchResult {
        val cleanTopic = topicQuery
            .replace(Regex("오늘|주요|최신|뉴스|기사|속보|알려줘|찾아줘|검색해줘|검색"), "")
            .trim()
            .take(60)
        val url = if (cleanTopic.isBlank()) {
            "https://news.google.com/rss?hl=ko&gl=KR&ceid=KR:ko"
        } else {
            val encoded = URLEncoder.encode(cleanTopic, "UTF-8")
            "https://news.google.com/rss/search?q=$encoded&hl=ko&gl=KR&ceid=KR:ko"
        }
        val xml = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FoldBentoLauncher/3.7")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            }
        }.getOrDefault("")

        val items = parseGoogleNewsRssXml(xml)
        if (items.isEmpty()) {
            return WebSearchResult("no_results", "")
        }
        val ts = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("Asia/Seoul")).format(Instant.now())
        val label = if (cleanTopic.isBlank()) "오늘 주요 뉴스 (Google News)" else "'$cleanTopic' 최신 뉴스"
        val grounding = VoiceGroundingInfo(
            headerLabel = label,
            timestampLabel = "조회 시각: $ts KST",
            searchQueries = listOf(cleanTopic.ifBlank { "오늘 주요 뉴스" }),
            sources = items.take(5)
        )
        return WebSearchResult(
            status = "ok",
            summaryText = formatCompactNewsSummaryKr(items, cleanTopic),
            grounding = grounding
        )
    }

    internal fun parseGoogleNewsRssXml(xml: String): List<VoiceCitationSource> {
        if (xml.isBlank()) return emptyList()
        val itemRegex = Regex("<item>(.*?)</item>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val titleRegex = Regex("<title>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val linkRegex = Regex("<link>(.*?)</link>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val sourceRegex = Regex("<source[^>]*>(.*?)</source>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

        val out = mutableListOf<VoiceCitationSource>()
        for (match in itemRegex.findAll(xml)) {
            val block = match.groupValues[1]
            val rawTitle = decodeXmlEntities(titleRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty())
            val rawLink = decodeXmlEntities(linkRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty())
            val rawSource = decodeXmlEntities(sourceRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty())
            if (rawTitle.isBlank()) continue
            val cleanTitle = if (rawSource.isNotBlank() && rawTitle.endsWith(" - $rawSource")) {
                rawTitle.removeSuffix(" - $rawSource").trim()
            } else rawTitle
            out.add(
                VoiceCitationSource(
                    title = cleanTitle.take(80),
                    url = rawLink,
                    subtitle = rawSource.take(24)
                )
            )
            if (out.size >= 5) break
        }
        return out
    }

    internal fun formatCompactNewsSummaryKr(items: List<VoiceCitationSource>, topic: String): String {
        if (items.isEmpty()) return "최신 뉴스를 찾지 못했습니다."
        val header = if (topic.isBlank()) "오늘 주요 뉴스입니다." else "${topic} 관련 최신 뉴스입니다."
        val lines = items.take(3).mapIndexed { idx, src ->
            val press = if (src.subtitle.isNotBlank()) "(${src.subtitle})" else ""
            "${idx + 1}. ${src.title}$press"
        }
        return "$header ${lines.joinToString(" ")}"
    }

    private fun decodeXmlEntities(s: String): String = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
}

/**
 * Optional low-cost Gemini text Google Search assist (ONLY invoked when user explicitly enables
 * `localUseGeminiSearchAssist` AND has a Gemini API key saved).
 */
object GeminiTextSearchAssist {
    private val jsonMedia = okhttp3.MediaType.Companion.run { "application/json; charset=utf-8".toMediaType() }
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun search(apiKey: String, query: String): WebSearchResult {
        val key = apiKey.trim()
        val clean = query.trim().take(160)
        if (key.isBlank() || clean.isBlank()) return WebSearchResult("unavailable", "")

        val prompt = "한국어 존댓말로 최신 정보를 2~3문장 이내로 핵심만 간결히 요약해 주세요. URL은 본문에 쓰지 마세요. 질문: $clean"
        val bodyObj = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )
            )
            .put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$key")
            .post(okhttp3.RequestBody.Companion.run { bodyObj.toString().toRequestBody(jsonMedia) })
            .build()

        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return WebSearchResult("http_${resp.code}", "")
                val root = JSONObject(resp.body?.string().orEmpty())
                val cand = root.optJSONArray("candidates")?.optJSONObject(0) ?: return WebSearchResult("empty", "")
                val parts = cand.optJSONObject("content")?.optJSONArray("parts")
                val text = buildString {
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
                        }
                    }
                }.trim()
                val sources = mutableListOf<VoiceCitationSource>()
                val chunks = cand.optJSONObject("groundingMetadata")?.optJSONArray("groundingChunks")
                if (chunks != null) {
                    for (i in 0 until chunks.length()) {
                        val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                        val u = web.optString("uri", "").trim()
                        val t = web.optString("title", "").trim().ifBlank { u }
                        if (u.startsWith("http")) sources.add(VoiceCitationSource(title = t.take(64), url = u))
                    }
                }
                val ts = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("Asia/Seoul")).format(Instant.now())
                val grounding = VoiceGroundingInfo(
                    headerLabel = "Gemini Google 검색 근거",
                    timestampLabel = "조회 시각: $ts KST",
                    searchQueries = listOf(clean),
                    sources = sources.distinctBy { it.url }.take(5)
                )
                WebSearchResult("ok", text.take(450), grounding)
            }
        }.getOrElse { WebSearchResult("network_error", "") }
    }
}

/**
 * Abstract on-device LLM runner interface (implemented by MediaPipeGemmaInference on Android, mocked in unit tests).
 */
interface LocalLlmRunner {
    fun ensureLoaded(modelPath: String): Result<Unit>
    fun generateResponse(prompt: String): Result<String>
    fun unload()
}

/**
 * Official Google MediaPipe Tasks GenAI (`LlmInference`) wrapper for Gemma 3n `.task` / `.litertlm` files.
 */
class MediaPipeGemmaInference(private val context: Context) : LocalLlmRunner {
    companion object {
        const val MAX_TOTAL_TOKENS = 1024
        const val SAFE_MAX_PROMPT_CHARS = 480
    }

    private val lock = Any()
    private var inference: LlmInference? = null
    private var loadedPath: String = ""

    override fun ensureLoaded(modelPath: String): Result<Unit> = synchronized(lock) {
        if (inference != null && loadedPath == modelPath) return Result.success(Unit)
        val validation = LocalModelStorage.validateModelFile(modelPath)
        if (!validation.isValid) {
            return Result.failure(IllegalStateException(validation.errorMessage))
        }
        unloadInternal()
        return runCatching {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelPath)
                .setMaxTokens(MAX_TOTAL_TOKENS)
                .build()
            inference = LlmInference.createFromOptions(context, options)
            loadedPath = modelPath
        }
    }

    override fun generateResponse(prompt: String): Result<String> = synchronized(lock) {
        val engine = inference ?: return Result.failure(IllegalStateException("로컬 모델이 로드되지 않았습니다."))
        val safePrompt = clampPromptForLocalLlm(prompt, SAFE_MAX_PROMPT_CHARS)
        return runCatching {
            engine.generateResponse(safePrompt).trim()
        }
    }

    override fun unload() = synchronized(lock) {
        unloadInternal()
    }

    private fun unloadInternal() {
        runCatching { inference?.close() }
        inference = null
        loadedPath = ""
    }
}

/**
 * On-device `llama.cpp` runner (`net.ladenthin:llama-android`) for `.gguf` models
 * including LG EXAONE 4.0 / 3.5, Naver HyperCLOVA X SEED, Qwen, Llama, and Gemma GGUF builds.
 */
class LlamaCppGgufInference(private val context: Context) : LocalLlmRunner {
    companion object {
        const val CTX_SIZE = 2048
        const val MAX_PREDICT_TOKENS = 220
        const val SAFE_MAX_GGUF_PROMPT_CHARS = 1800
        private const val GGUF_SYSTEM_PROMPT =
            "당신은 한국어 음성 비서입니다. 자연스럽고 정확한 한국어로 1~3문장 이내로 간결하게 답하세요. " +
                "마크다운 기호나 특수기호는 쓰지 말고 말하듯이 답하세요."
    }

    private val lock = Any()
    private var model: LlamaModel? = null
    private var loadedPath: String = ""

    override fun ensureLoaded(modelPath: String): Result<Unit> = synchronized(lock) {
        if (model != null && loadedPath == modelPath) return Result.success(Unit)
        val validation = LocalModelStorage.validateModelFile(modelPath)
        if (!validation.isValid) {
            return Result.failure(IllegalStateException(validation.errorMessage))
        }
        unloadInternal()
        return runCatching {
            val nativeDir = context.applicationInfo?.nativeLibraryDir.orEmpty()
            if (nativeDir.isNotBlank()) {
                System.setProperty("net.ladenthin.llama.lib.path", nativeDir)
            }
            System.setProperty("net.ladenthin.llama.tmpdir", context.cacheDir.absolutePath)

            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
            val params = ModelParameters()
                .setModel(modelPath)
                .setCtxSize(CTX_SIZE)
                .setThreads(threads)
                .setThreadsBatch(threads)
                .setGpuLayers(0)
                .setReasoningBudget(0)

            model = LlamaModel(params)
            loadedPath = modelPath
        }
    }

    override fun generateResponse(prompt: String): Result<String> = synchronized(lock) {
        val engine = model ?: return Result.failure(IllegalStateException("GGUF 로컬 모델이 로드되지 않았습니다."))
        val safePrompt = clampPromptForLocalLlm(prompt, SAFE_MAX_GGUF_PROMPT_CHARS)
        return runCatching {
            val request = ChatRequest.empty()
                .appendMessage("system", GGUF_SYSTEM_PROMPT)
                .appendMessage("user", safePrompt)
                .withInferenceCustomizer { params ->
                    params
                        .withNPredict(MAX_PREDICT_TOKENS)
                        .withTemperature(0.6f)
                        .withTopP(0.9f)
                        .withRepeatPenalty(1.1f)
                }
            val raw = engine.chat(request).firstContent.orEmpty()
            stripThinkingBlocks(raw)
        }
    }

    override fun unload() = synchronized(lock) {
        unloadInternal()
    }

    private fun unloadInternal() {
        runCatching { model?.close() }
        model = null
        loadedPath = ""
    }
}

/**
 * Unified local LLM router that dispatches `.gguf` files to `llama.cpp` and
 * `.task` / `.litertlm` / `.bin` files to Google MediaPipe Tasks GenAI,
 * automatically unloading the inactive engine to preserve device RAM.
 */
class UnifiedLocalLlmRunner(
    private val mediaPipeRunner: LocalLlmRunner,
    private val ggufRunner: LocalLlmRunner
) : LocalLlmRunner {
    constructor(context: Context) : this(
        mediaPipeRunner = MediaPipeGemmaInference(context),
        ggufRunner = LlamaCppGgufInference(context)
    )

    private val lock = Any()
    private var activeRunner: LocalLlmRunner? = null

    override fun ensureLoaded(modelPath: String): Result<Unit> = synchronized(lock) {
        val target = if (LocalModelStorage.isGgufPath(modelPath)) ggufRunner else mediaPipeRunner
        val other = if (target === ggufRunner) mediaPipeRunner else ggufRunner
        if (activeRunner !== target) {
            runCatching { other.unload() }
        }
        val res = target.ensureLoaded(modelPath)
        if (res.isSuccess) {
            activeRunner = target
        }
        res
    }

    override fun generateResponse(prompt: String): Result<String> = synchronized(lock) {
        val runner = activeRunner ?: return Result.failure(IllegalStateException("로컬 모델이 로드되지 않았습니다."))
        runner.generateResponse(prompt)
    }

    override fun unload() = synchronized(lock) {
        runCatching { mediaPipeRunner.unload() }
        runCatching { ggufRunner.unload() }
        activeRunner = null
    }
}

internal fun stripThinkingBlocks(raw: String): String {
    return raw
        .replace(Regex("<think>[\\s\\S]*?</think>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("<thought>[\\s\\S]*?</thought>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("^<think>[\\s\\S]*$", RegexOption.IGNORE_CASE), "")
        .trim()
}

internal fun clampPromptForLocalLlm(prompt: String, maxChars: Int = MediaPipeGemmaInference.SAFE_MAX_PROMPT_CHARS): String {
    val clean = prompt.trim()
    if (clean.length <= maxChars) return clean
    // Keep the tail (user utterance + response cue) intact while trimming middle reference context!
    val tailKeep = (maxChars / 2).coerceAtLeast(120)
    val headKeep = (maxChars - tailKeep - 6).coerceAtLeast(60)
    return clean.take(headKeep) + "\n...\n" + clean.takeLast(tailKeep)
}

internal fun formatCompactWeatherSummaryKr(payloadJson: String, dayHint: String?): String {
    val obj = runCatching { JSONObject(payloadJson) }.getOrNull() ?: return ""
    if (obj.optString("status") != "ok") {
        return obj.optString("message", "").ifBlank { "날씨 정보를 불러오지 못했습니다." }
    }
    val region = obj.optString("region", "현재 지역")
    val dayLabel = when (dayHint) {
        "tomorrow" -> "내일"
        "day_after_tomorrow" -> "모레"
        else -> "오늘"
    }
    val cur = obj.optJSONObject("current_observation")
    val curTemp = cur?.optInt("temp_c")
    val curCond = cur?.optString("condition", "").orEmpty()
    val minC = if (obj.has("daily_min_c")) obj.optInt("daily_min_c") else null
    val maxC = if (obj.has("daily_max_c")) obj.optInt("daily_max_c") else null
    val maxProb = if (obj.has("max_precip_prob_pct")) obj.optInt("max_precip_prob_pct") else null
    val umbrella = obj.optBoolean("umbrella_recommended", false)

    val hourly = obj.optJSONArray("hourly_forecast")
    val sampleCond = hourly?.optJSONObject(0)?.optString("condition", "").orEmpty().ifBlank { curCond }

    return buildString {
        append("${region} ${dayLabel} 날씨는 ")
        if (dayLabel == "오늘" && curTemp != null && curCond.isNotBlank()) {
            append("현재 ${curTemp}도 ${curCond}")
            if (minC != null && maxC != null) append(", 최저 ${minC}도에서 최고 ${maxC}도")
        } else if (minC != null && maxC != null) {
            append("최저 ${minC}도, 최고 ${maxC}도")
            if (sampleCond.isNotBlank()) append("이며 ${sampleCond}")
        } else if (curTemp != null) {
            append("${curTemp}도 ${curCond}")
        }
        append("입니다. ")
        if (umbrella) {
            if (maxProb != null) append("강수확률 최대 ${maxProb}%로 우산을 챙기시는 게 좋겠습니다.")
            else append("비나 눈 소식이 있어 우산을 챙기시는 게 좋겠습니다.")
        } else {
            append("큰 비 소식은 없어 우산은 필요 없을 것 같습니다.")
        }
    }.trim()
}

/**
 * Fast, deterministic Korean intent router for Local Gemma 3n mode so launcher/device controls,
 * calendar, weather, and free web search work reliably even with compact 2B/4B on-device models.
 */
sealed class LocalRoutedIntent {
    data class DeviceControl(val argsJson: String) : LocalRoutedIntent()
    data class WidgetUpdate(val argsJson: String) : LocalRoutedIntent()
    data class ScheduleQuery(val day: String) : LocalRoutedIntent()
    data class WeatherQuery(val region: String?, val day: String = "today") : LocalRoutedIntent()
    data class NearbyPlaces(val query: String) : LocalRoutedIntent()
    data class OnlineSearch(val query: String) : LocalRoutedIntent()
    data object GeneralChat : LocalRoutedIntent()
}

object LocalIntentRouter {
    fun route(utterance: String): LocalRoutedIntent {
        val u = utterance.trim()
        val low = u.lowercase(Locale.ROOT)

        // 1. Daily briefing
        if (u.contains("브리핑") || u.contains("오늘 요약") || u.contains("하루 요약")) {
            return LocalRoutedIntent.DeviceControl("""{"action":"get_briefing"}""")
        }

        // 2. Theme switch
        if (u.contains("다크모드") || u.contains("다크 모드") || u.contains("어둡게")) {
            return LocalRoutedIntent.DeviceControl("""{"action":"set_theme","value":"dark"}""")
        }
        if (u.contains("라이트모드") || u.contains("라이트 모드") || u.contains("밝게") || u.contains("밝은 테마")) {
            return LocalRoutedIntent.DeviceControl("""{"action":"set_theme","value":"light"}""")
        }

        // 3. Timer / Alarm
        val timerMatch = Regex("(\\d+)\\s*분\\s*(뒤|후)?\\s*타이머").find(u)
            ?: Regex("타이머\\s*(\\d+)\\s*분").find(u)
        if (timerMatch != null) {
            val mins = timerMatch.groupValues[1].toIntOrNull()?.coerceIn(1, 180) ?: 5
            return LocalRoutedIntent.DeviceControl(JSONObject().put("action", "set_timer").put("duration_minutes", mins).toString())
        }
        val alarmMatch = Regex("(오전|오후|아침|저녁|밤)?\\s*(\\d{1,2})\\s*시(?:\\s*(\\d{1,2})\\s*분)?\\s*알람").find(u)
        if (alarmMatch != null) {
            val meridiem = alarmMatch.groupValues[1]
            var hour = alarmMatch.groupValues[2].toIntOrNull() ?: 7
            val minute = alarmMatch.groupValues[3].toIntOrNull() ?: 0
            if ((meridiem == "오후" || meridiem == "저녁" || meridiem == "밤") && hour in 1..11) hour += 12
            if ((meridiem == "오전" || meridiem == "아침") && hour == 12) hour = 0
            return LocalRoutedIntent.DeviceControl(
                JSONObject().put("action", "set_alarm").put("hour", hour.coerceIn(0, 23)).put("minute", minute.coerceIn(0, 59)).toString()
            )
        }

        // 4. Todo add / complete
        if (u.contains("할일") || u.contains("할 일")) {
            if (u.contains("완료") || u.contains("끝냈") || u.contains("체크")) {
                val target = u.replace(Regex("할\\s*일(에서|에)?|완료해줘|완료|체크해줘|체크|끝냈어"), "").trim()
                if (target.isNotBlank()) {
                    return LocalRoutedIntent.DeviceControl(JSONObject().put("action", "complete_todo").put("text", target).toString())
                }
            } else if (u.contains("추가") || u.contains("등록") || u.contains("적어")) {
                val item = u.replace(Regex("할\\s*일(에|으로)?|추가해줘|추가|등록해줘|등록|적어줘|적어"), "").trim()
                if (item.isNotBlank()) {
                    return LocalRoutedIntent.DeviceControl(JSONObject().put("action", "add_todo").put("text", item).toString())
                }
            }
        }

        // 5. Media & volume
        if (u.contains("다음 곡") || u.contains("다음곡") || u.contains("노래 넘겨")) {
            return LocalRoutedIntent.DeviceControl("""{"action":"media_control","value":"next"}""")
        }
        if (u.contains("이전 곡") || u.contains("이전곡")) {
            return LocalRoutedIntent.DeviceControl("""{"action":"media_control","value":"previous"}""")
        }
        if (u.contains("음악 멈춰") || u.contains("노래 멈춰") || u.contains("일시정지")) {
            return LocalRoutedIntent.DeviceControl("""{"action":"media_control","value":"pause"}""")
        }
        Regex("^(?:(.+?)\\s*)?(?:노래|음악)?\\s*(?:좀\\s*)?(?:틀어|재생해)\\s*줘?$").find(u)?.let { m ->
            val query = m.groupValues[1].trim().takeUnless { it in setOf("노래", "음악", "아무거나", "아무") }.orEmpty()
            return LocalRoutedIntent.DeviceControl(
                if (query.isEmpty()) """{"action":"media_control","value":"play"}"""
                else JSONObject().put("action", "play_music").put("text", query).toString()
            )
        }
        if (u.contains("음악 재생") || u.contains("노래 틀어")) {
            return LocalRoutedIntent.DeviceControl("""{"action":"media_control","value":"play"}""")
        }
        if (u.contains("볼륨") || u.contains("소리")) {
            val pctMatch = Regex("(\\d{1,3})\\s*%").find(u)
            when {
                pctMatch != null -> return LocalRoutedIntent.DeviceControl(JSONObject().put("action", "set_volume").put("value", pctMatch.groupValues[1]).toString())
                u.contains("음소거") || u.contains("무음") -> return LocalRoutedIntent.DeviceControl("""{"action":"set_volume","value":"mute"}""")
                u.contains("올려") || u.contains("키워") -> return LocalRoutedIntent.DeviceControl("""{"action":"set_volume","value":"up"}""")
                u.contains("낮춰") || u.contains("줄여") || u.contains("내려") -> return LocalRoutedIntent.DeviceControl("""{"action":"set_volume","value":"down"}""")
            }
        }

        // 6. Call / SMS
        val callMatch = Regex("(.+?)\\s*(한테|에게)?\\s*전화").find(u)
        if (callMatch != null) {
            val who = callMatch.groupValues[1].trim()
            if (who.isNotBlank()) {
                return LocalRoutedIntent.DeviceControl(JSONObject().put("action", "call_contact").put("target", who).toString())
            }
        }
        val smsMatch = Regex("(.+?)\\s*(한테|에게)?\\s*문자").find(u)
        if (smsMatch != null) {
            val who = smsMatch.groupValues[1].trim()
            if (who.isNotBlank()) {
                return LocalRoutedIntent.DeviceControl(JSONObject().put("action", "sms_contact").put("target", who).toString())
            }
        }

        // 7. Tab switch & App launch
        val tabMatch = Regex("(.+?)\\s*탭(으로|에)?\\s*(가줘|이동|열어|보여)").find(u)
        if (tabMatch != null) {
            val tabName = tabMatch.groupValues[1].trim()
            if (tabName.isNotBlank()) {
                return LocalRoutedIntent.DeviceControl(JSONObject().put("action", "switch_tab").put("target", tabName).toString())
            }
        }
        val launchMatch = Regex("(.+?)\\s*(앱)?\\s*(열어줘|열어|실행해줘|실행해|켜줘)$").find(u)
        if (launchMatch != null && !u.contains("날씨") && !u.contains("일정")) {
            val appName = launchMatch.groupValues[1].trim()
            if (appName.length in 1..20) {
                return LocalRoutedIntent.DeviceControl(JSONObject().put("action", "launch_app").put("target", appName).toString())
            }
        }

        // 8. Schedule read
        if (u.contains("일정") || u.contains("스케줄") || u.contains("약속")) {
            val day = when {
                u.contains("내일") -> "tomorrow"
                u.contains("모레") -> "day_after_tomorrow"
                u.contains("어제") -> "yesterday"
                else -> "today"
            }
            return LocalRoutedIntent.ScheduleQuery(day)
        }

        // 9. Weather (Open-Meteo, 0 cost — extracts spoken city OR falls back to current GPS location!)
        if (u.contains("날씨") || u.contains("기온") || u.contains("비 와") || u.contains("비와") || u.contains("미세먼지")) {
            val day = when {
                u.contains("내일") -> "tomorrow"
                u.contains("모레") -> "day_after_tomorrow"
                else -> "today"
            }
            val extractedRegion = extractWeatherLocation(u)
            return LocalRoutedIntent.WeatherQuery(region = extractedRegion, day = day)
        }

        // 10. Nearby places / restaurants
        if (u.contains("맛집") || u.contains("주변 카페") || u.contains("근처 카페") || u.contains("근처 식당") || u.contains("주변 식당")) {
            return LocalRoutedIntent.NearbyPlaces(u)
        }

        // 11. Free online web search & news triggers
        if (u.contains("검색") || u.contains("찾아줘") || u.contains("알려줘") || u.contains("누구") || u.contains("뭐야") || u.contains("무엇") || u.contains("뜻이") || u.contains("뉴스") || u.contains("기사") || u.contains("속보") || low.contains("search")) {
            val q = u.replace(Regex("검색해줘|검색해|찾아줘|알려줘|가 뭐야|이 뭐야|뭐야\\??"), "").trim().ifBlank { u }
            return LocalRoutedIntent.OnlineSearch(q)
        }

        return LocalRoutedIntent.GeneralChat
    }

    internal fun extractWeatherLocation(utterance: String): String? {
        val u = utterance.trim()
        if (u.contains("여기") || u.contains("현재 위치") || u.contains("내 위치") || u.contains("우리 동네") || u.contains("우리동네")) {
            return "current"
        }
        val stripped = u
            .replace(
                Regex("오늘|내일|모레|지금|현재|이번\\s*주|주말|아침|오전|오후|저녁|밤|날씨|기온|온도|미세먼지|비\\s*와|비\\s*오|눈\\s*와|눈\\s*오|우산|챙겨야|어때요|어때|어떨까|어떻게|알려줘요|알려줘|알려\\s*줘|말해줘|보여줘|좀|해줘|인가요|일까|야|요|\\?|!|\\."),
                " "
            )
            .replace(Regex("\\s+"), " ")
            .trim()
        if (stripped.isBlank()) return null
        val token = stripped
            .split(" ")
            .firstOrNull { it.length >= 2 }
            ?.replace(Regex("(에서|에는|에도|의|은|는|이|가|쪽)$"), "")
            ?.trim()
            .orEmpty()
        return token.takeIf { it.length in 2..16 }
    }
}

/**
 * Main-thread Android SpeechRecognizer bridge for zero-cost Korean STT in Local Gemma 3n mode.
 */
class AndroidKoreanSpeechRecognizer(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    fun startListening(
        onPartial: (String) -> Unit,
        onRms: (Float) -> Unit,
        onFinalResult: (String) -> Unit,
        onError: (Int) -> Unit
    ) {
        mainHandler.post {
            stopInternal()
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onError(-1)
                return@post
            }
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {
                    val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRms(norm)
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    onError(error)
                }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                    if (text.isNotBlank()) onFinalResult(text) else onError(SpeechRecognizer.ERROR_NO_MATCH)
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                    if (text.isNotBlank()) onPartial(text)
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            runCatching { sr.startListening(intent) }.onFailure { onError(-2) }
        }
    }

    fun stop() {
        mainHandler.post { stopInternal() }
    }

    private fun stopInternal() {
        runCatching { recognizer?.stopListening() }
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }
}
