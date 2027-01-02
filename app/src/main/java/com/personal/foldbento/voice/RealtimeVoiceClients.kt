package com.personal.foldbento.voice

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject

/**
 * Configuration passed when establishing a live voice session with Gemini Live or OpenAI Realtime.
 */
data class VoiceSessionConfig(
    val provider: VoiceProvider,
    val model: String,
    val voice: String,
    val systemInstruction: String,
    val scheduleToolEnabled: Boolean,
    val scheduleWriteToolEnabled: Boolean = false,
    val weatherToolEnabled: Boolean = true,
    val nearbyPlacesToolEnabled: Boolean = true,
    val deviceControlToolEnabled: Boolean = true,
    val webSearchEnabled: Boolean = false,
    val memoryToolEnabled: Boolean = true,
    val sharedToolEnabled: Boolean = false,
    val cameraToolEnabled: Boolean = false,
    /** Off only where nobody answers tool calls (the voice preview). */
    val clockToolEnabled: Boolean = true
)

/**
 * Result of an explicit public web search request (OpenAI Responses `web_search` or Gemini fallback).
 */
data class WebSearchResult(
    val status: String,
    val summaryText: String,
    val grounding: VoiceGroundingInfo? = null
)

/**
 * Events emitted from a realtime voice provider back to VoiceSessionController.
 */
interface RealtimeVoiceListener {
    fun onSessionReady(sessionId: Long)
    fun onAudioDelta(sessionId: Long, pcm24kBytes: ByteArray)
    fun onUserTranscript(sessionId: Long, text: String)
    fun onAssistantTranscriptDelta(sessionId: Long, delta: String)
    fun onGroundingMetadata(sessionId: Long, grounding: VoiceGroundingInfo) {}
    fun onAssistantTurnComplete(sessionId: Long)
    fun onUserBargeIn(sessionId: Long)
    fun onToolCall(sessionId: Long, callId: String, toolName: String, argumentsJson: String)
    fun onError(sessionId: Long, status: VoiceConnectionStatus, messageKr: String)
    fun onClosed(sessionId: Long)
}

/**
 * Common transport interface for Gemini Live, OpenAI Realtime, and JVM test mocks.
 */
interface RealtimeVoiceClient {
    fun connect(sessionId: Long, apiKey: String, config: VoiceSessionConfig, listener: RealtimeVoiceListener)
    fun sendAudioPcm(pcm16Bytes: ByteArray)
    /** A typed line the model should answer aloud. */
    fun sendText(text: String) {}
    /** One camera frame. Returns false when it was dropped (not connected, or the network is behind). */
    fun sendCameraFrame(jpeg: ByteArray): Boolean = false
    /** The camera was turned off; [offFrame] is a picture that says so. */
    fun endCamera(offFrame: ByteArray?) {}
    fun sendToolResult(callId: String, toolName: String, payloadJson: String, triggerModelResponse: Boolean)
    fun cancelResponse()
    fun close()
}

/**
 * Lightweight, zero-recording, zero-calendar connection check (Spec Section 2: "연결 확인").
 * Uses HTTPS GET against official model listing endpoints with strict TLS verification.
 */
object VoiceConnectionVerifier {
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun verify(provider: VoiceProvider, apiKey: String): Pair<VoiceConnectionStatus, String> {
        if (provider == VoiceProvider.LOCAL_GEMMA) {
            return VoiceConnectionStatus.READY to "로컬 AI (Gemma 3n)는 API 키가 필요 없습니다."
        }
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return VoiceConnectionStatus.UNREGISTERED to "API 키가 입력되지 않았습니다."

        val req = when (provider) {
            VoiceProvider.GEMINI_LIVE -> Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100")
                .header("x-goog-api-key", trimmed)
                .get()
                .build()
            VoiceProvider.OPENAI_REALTIME -> Request.Builder()
                .url("https://api.openai.com/v1/models")
                .header("Authorization", "Bearer $trimmed")
                .get()
                .build()
            VoiceProvider.LOCAL_GEMMA -> return VoiceConnectionStatus.READY to "로컬 AI"
        }

        return runCatching {
            client.newCall(req).execute().use { resp ->
                val bodyStr = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                when (resp.code) {
                    in 200..299 -> {
                        if (provider == VoiceProvider.GEMINI_LIVE && bodyStr.isNotBlank()) {
                            val liveModels = extractGeminiBidiModels(bodyStr)
                            val detail = if (liveModels.isNotEmpty()) {
                                " · 지원 Live 모델: ${liveModels.take(3).joinToString(", ")}"
                            } else ""
                            VoiceConnectionStatus.READY to "연결 확인 완료 (${provider.displayName}$detail)"
                        } else {
                            VoiceConnectionStatus.READY to "연결 확인 완료 (${provider.displayName})"
                        }
                    }
                    401, 403 -> VoiceConnectionStatus.AUTH_FAILED to "API 키 인증에 실패했습니다 (${resp.code}). 키와 권한을 확인해 주세요."
                    429 -> VoiceConnectionStatus.QUOTA_EXCEEDED to "API 사용량 한도를 초과했습니다 (429)."
                    else -> VoiceConnectionStatus.NETWORK_ERROR to "서버 응답 오류 (${resp.code})"
                }
            }
        }.getOrElse {
            VoiceConnectionStatus.NETWORK_ERROR to "네트워크에 연결할 수 없습니다."
        }
    }

    private fun extractGeminiBidiModels(jsonStr: String): List<String> = runCatching {
        val root = JSONObject(jsonStr)
        val arr = root.optJSONArray("models") ?: return emptyList()
        val found = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
            var supportsBidi = false
            for (j in 0 until methods.length()) {
                if (methods.optString(j).equals("bidiGenerateContent", ignoreCase = true)) {
                    supportsBidi = true
                    break
                }
            }
            if (supportsBidi) {
                found.add(m.optString("name", "").removePrefix("models/"))
            }
        }
        found
    }.getOrDefault(emptyList())
}

/**
 * Official OpenAI Responses API `web_search` runner for OpenAI Realtime sessions (Live Search Spec Section 1 #5).
 * Uses ONLY the user's existing OpenAI API key and minimal public search query (never sends schedules/keys/GPS).
 */
object OpenAiWebSearchRunner {
    const val TOOL_NAME = "web_search"
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun search(apiKey: String, publicQuery: String): WebSearchResult {
        val cleanQuery = publicQuery
            .replace(Regex("(AIza[0-9A-Za-z_-]{10,}|sk-[0-9A-Za-z_-]{10,})"), "")
            .trim()
            .take(180)
        if (cleanQuery.isBlank()) {
            return WebSearchResult("invalid_query", "검색어가 비어 있습니다.")
        }

        val bodyObj = JSONObject()
            .put("model", "gpt-4.1-mini")
            .put("tools", JSONArray().put(JSONObject().put("type", "web_search")))
            .put("input", "한국어로 최신 공식 자료를 중심으로 핵심 사실, 날짜/마감일만 2~3문장으로 간결히 요약해 주세요. 질문: $cleanQuery")

        val req = Request.Builder()
            .url("https://api.openai.com/v1/responses")
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .post(bodyObj.toString().toRequestBody(jsonMedia))
            .build()

        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val code = when (resp.code) {
                        401, 403 -> "auth_failed"
                        429 -> "quota_exceeded"
                        else -> "network_error"
                    }
                    return WebSearchResult(code, "지금 최신 자료를 확인하지 못했어요 (${resp.code}).")
                }
                val raw = resp.body?.string().orEmpty()
                parseResponsesApiResult(raw, cleanQuery)
            }
        }.getOrElse {
            WebSearchResult("network_error", "네트워크 연결 문제로 최신 자료를 확인하지 못했어요.")
        }
    }

    internal fun parseResponsesApiResult(rawJson: String, query: String): WebSearchResult {
        val root = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return WebSearchResult("no_grounding", "지금 최신 자료를 확인하지 못했어요.")
        val texts = StringBuilder()
        val sources = mutableListOf<VoiceCitationSource>()
        val seenUrls = mutableSetOf<String>()

        val outputArr = root.optJSONArray("output")
        if (outputArr != null) {
            for (i in 0 until outputArr.length()) {
                val item = outputArr.optJSONObject(i) ?: continue
                val contentArr = item.optJSONArray("content") ?: continue
                for (j in 0 until contentArr.length()) {
                    val c = contentArr.optJSONObject(j) ?: continue
                    val t = c.optString("text", "").trim()
                    if (t.isNotEmpty()) {
                        if (texts.isNotEmpty()) texts.append(" ")
                        texts.append(t)
                    }
                    val annArr = c.optJSONArray("annotations") ?: continue
                    for (k in 0 until annArr.length()) {
                        val ann = annArr.optJSONObject(k) ?: continue
                        val url = ann.optString("url", "").trim()
                        val title = ann.optString("title", "").trim().ifBlank { url }
                        if (url.startsWith("http") && seenUrls.add(url)) {
                            sources.add(VoiceCitationSource(title = title.take(64), url = url))
                        }
                    }
                }
            }
        }
        val summary = texts.toString().ifBlank { root.optString("output_text", "").trim() }
        if (summary.isBlank() && sources.isEmpty()) {
            return WebSearchResult("no_grounding", "지금 최신 자료를 확인하지 못했어요.")
        }
        val ts = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("Asia/Seoul")).format(Instant.now())
        val grounding = VoiceGroundingInfo(
            headerLabel = "웹 검색 근거",
            timestampLabel = "조회 시각: $ts KST",
            searchQueries = listOf(query),
            sources = sources.take(5)
        )
        return WebSearchResult("ok", summary.take(500), grounding)
    }
}

/**
 * Shared read-only tool JSON schemas (`get_schedule`, `get_weather`, `manage_memory`, `web_search`).
 */
internal object VoiceToolSchemas {
    fun scheduleParametersJson(): JSONObject = JSONObject()
        .put("type", "object")
        .put(
            "properties",
            JSONObject()
                .put(
                    "kind",
                    JSONObject()
                        .put("type", "string")
                        .put("enum", JSONArray(listOf("list", "next", "free_slots", "conflicts")))
                        .put("description", "조회 종류: list(목록), next(다음 일정 남은 시간), free_slots(빈 시간), conflicts(겹치는 일정)")
                )
                .put("day", JSONObject().put("type", "string").put("description", "상대 날짜(today, tomorrow, yesterday, friday 등) 또는 YYYY-MM-DD"))
                .put("start_date", JSONObject().put("type", "string").put("description", "범위 시작일 YYYY-MM-DD"))
                .put("end_date", JSONObject().put("type", "string").put("description", "범위 종료일 YYYY-MM-DD (최대 31일)"))
                .put(
                    "period",
                    JSONObject()
                        .put("type", "string")
                        .put("enum", JSONArray(listOf("all", "morning", "afternoon", "evening")))
                        .put("description", "시간대 필터")
                )
                .put("limit", JSONObject().put("type", "integer").put("description", "최대 반환 건수 (1~5)"))
        )
        .put("required", JSONArray(listOf("kind")))

    fun weatherParametersJson(): JSONObject = JSONObject()
        .put("type", "object")
        .put(
            "properties",
            JSONObject()
                .put("location", JSONObject().put("type", "string").put("description", "조회할 시·군·구 또는 도시명 (예: 서울, 삼척, 도쿄). 현재 위치 요청 시 'current'"))
                .put("day", JSONObject().put("type", "string").put("description", "today, tomorrow, day_after_tomorrow 또는 YYYY-MM-DD"))
                .put(
                    "period",
                    JSONObject()
                        .put("type", "string")
                        .put("enum", JSONArray(listOf("now", "morning", "afternoon", "evening", "commute", "all")))
                        .put("description", "시간대 필터")
                )
                .put("hour", JSONObject().put("type", "integer").put("description", "특정 시각 (0~23, 예: 오후 3시 -> 15)"))
        )

    const val MEMORY_DESCRIPTION = "기기에 저장된 장기 기억을 찾고, 새 사실을 기억하고, 사용자가 요청한 기억만 삭제한다."

    const val CAMERA_TOOL_NAME = "camera_look"
    const val CAMERA_DESCRIPTION = "사용자가 자기 모습이나 주변을 보여 주려 할 때 카메라를 켠다. 그만 보라고 하면 끈다."

    fun cameraParametersJson(): JSONObject = JSONObject()
        .put("type", "object")
        .put(
            "properties",
            JSONObject().put(
                "facing",
                JSONObject()
                    .put("type", "string")
                    .put("enum", JSONArray(listOf("front", "back", "off")))
                    .put("description", "front(사용자 얼굴), back(폰 반대편, 사용자가 보는 것), off(끄기)")
            )
        )
        .put("required", JSONArray(listOf("facing")))

    fun memoryParametersJson(): JSONObject = JSONObject()
        .put("type", "object")
        .put(
            "properties",
            JSONObject()
                .put(
                    "action",
                    JSONObject()
                        .put("type", "string")
                        .put("enum", JSONArray(listOf("remember", "search", "forget", "clear_recent", "clear_all", "status")))
                        .put(
                            "description",
                            "remember(오래 기억할 사실을 text에 한 문장으로 저장), search(예전 대화 찾기), forget(query에 맞는 기억만 삭제), " +
                                "clear_recent(방금·최근 대화 삭제), clear_all(모든 기억 삭제), status(기억 개수 확인)"
                        )
                )
                .put("text", JSONObject().put("type", "string").put("description", "remember: 저장할 사실 한 문장"))
                .put("query", JSONObject().put("type", "string").put("description", "search·forget: 찾을 핵심 낱말 1~3개"))
                .put("date_from", JSONObject().put("type", "string").put("description", "search: 시작 날짜 YYYY-MM-DD (선택)"))
                .put("date_to", JSONObject().put("type", "string").put("description", "search: 끝 날짜 YYYY-MM-DD (선택)"))
                .put("count", JSONObject().put("type", "integer").put("description", "clear_recent 시 지울 최근 대화 개수 (기본 1)"))
        )
        .put("required", JSONArray(listOf("action")))

    fun webSearchParametersJson(): JSONObject = JSONObject()
        .put("type", "object")
        .put(
            "properties",
            JSONObject()
                .put("query", JSONObject().put("type", "string").put("description", "공개 웹 검색어 (개인 일정·이름·주소·키 제외)"))
        )
        .put("required", JSONArray(listOf("query")))

    fun manageScheduleParametersJson(): JSONObject = JSONObject()
        .put("type", "object")
        .put(
            "properties",
            JSONObject()
                .put(
                    "action",
                    JSONObject()
                        .put("type", "string")
                        .put("enum", JSONArray(listOf("add", "update", "delete")))
                        .put("description", "add(일정 추가), update(기존 일정 시간·제목·장소 수정), delete(일정 삭제)")
                )
                .put("title", JSONObject().put("type", "string").put("description", "추가할 일정 제목 또는 수정·삭제할 기존 일정 제목"))
                .put("new_title", JSONObject().put("type", "string").put("description", "update 시 변경할 새 제목 (선택)"))
                .put("date", JSONObject().put("type", "string").put("description", "날짜: today, tomorrow, friday 또는 YYYY-MM-DD"))
                .put("start_time", JSONObject().put("type", "string").put("description", "시작 시각 24시간 HH:mm (예: 15:00)"))
                .put("end_time", JSONObject().put("type", "string").put("description", "종료 시각 24시간 HH:mm (예: 16:00, 미지정 시 1시간)"))
                .put("all_day", JSONObject().put("type", "boolean").put("description", "종일 일정 여부"))
                .put("location", JSONObject().put("type", "string").put("description", "장소 (선택)"))
        )
        .put("required", JSONArray(listOf("action", "title")))

    fun nearbyPlacesParametersJson(): JSONObject = JSONObject()
        .put("type", "object")
        .put(
            "properties",
            JSONObject()
                .put("query", JSONObject().put("type", "string").put("description", "찾을 장소 종류나 조건 (예: 맛집, 점심 한식, 조용한 카페, 라멘)"))
                .put("location", JSONObject().put("type", "string").put("description", "특정 지역명 (생략하거나 '여기'면 기기 현재 위치 자동 사용)"))
        )
        .put("required", JSONArray(listOf("query")))
}

/**
 * Google Gemini Live API (BidiGenerateContent WebSocket) client (Voice Spec Section 4 + Live Search Section 1).
 * - Official endpoint: wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=...
 * - Combines built-in `{"googleSearch": {}}` (when `webSearchEnabled == true`) with custom `functionDeclarations`!
 * - Handles BOTH Binary (`ByteString`) AND Text (`String`) WebSocket frames!
 * - Collects `serverContent.groundingMetadata` (search queries, web citations, Google Search Entry Point HTML).
 */
class GeminiLiveClient(
    private val okHttp: OkHttpClient = defaultVoiceOkHttp()
) : RealtimeVoiceClient {

    companion object {
        fun buildAudioInputJson(pcm16Bytes: ByteArray): String {
            val b64 = Base64.getEncoder().encodeToString(pcm16Bytes)
            return JSONObject().put(
                "realtimeInput",
                JSONObject().put(
                    "audio",
                    JSONObject()
                        .put("mimeType", "audio/pcm;rate=16000")
                        .put("data", b64)
                )
            ).toString()
        }

        fun buildTextInputJson(text: String): String =
            JSONObject().put("realtimeInput", JSONObject().put("text", text)).toString()

        fun buildCameraInputJson(jpeg: ByteArray): String = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "video",
                JSONObject()
                    .put("mimeType", "image/jpeg")
                    .put("data", Base64.getEncoder().encodeToString(jpeg))
            )
        ).toString()

        /**
         * Builds the official `BidiGenerateContentSetup` JSON payload (exposed for deterministic JVM unit tests!).
         */
        fun buildSetupJson(config: VoiceSessionConfig): String {
            val modelPath = if (config.model.startsWith("models/")) config.model else "models/${config.model}"
            val setupObj = JSONObject()
                .put("model", modelPath)
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("responseModalities", JSONArray(listOf("AUDIO")))
                        .put(
                            "speechConfig",
                            JSONObject().put(
                                "voiceConfig",
                                JSONObject().put(
                                    "prebuiltVoiceConfig",
                                    JSONObject().put("voiceName", config.voice)
                                )
                            )
                        )
                )
                .put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", config.systemInstruction))
                    )
                )
                .put("inputAudioTranscription", JSONObject())
                .put("outputAudioTranscription", JSONObject())

            val toolsArr = JSONArray()
            if (config.webSearchEnabled) {
                // Official Gemini Live BidiGenerateContent built-in Google Search grounding tool!
                toolsArr.put(JSONObject().put("googleSearch", JSONObject()))
            }

            val fnDecls = JSONArray()
            if (config.clockToolEnabled) fnDecls.put(
                JSONObject()
                    .put("name", PhoneClock.TOOL_NAME)
                    .put("description", PhoneClock.TOOL_DESCRIPTION)
                    .put("parameters", PhoneClock.parametersJson())
            )
            if (config.weatherToolEnabled) {
                fnDecls.put(
                    JSONObject()
                        .put("name", WeatherQueryEngine.TOOL_NAME)
                        .put("description", "특정 지역과 날짜·시간대의 실제 현재 기온과 시간별 강수·바람 예보를 조회한다.")
                        .put("parameters", VoiceToolSchemas.weatherParametersJson())
                )
            }
            if (config.scheduleToolEnabled) {
                fnDecls.put(
                    JSONObject()
                        .put("name", ScheduleQueryEngine.TOOL_NAME)
                        .put("description", "기기 캘린더에서 사용자의 개인 일정을 읽기 전용으로 조회한다.")
                        .put("parameters", VoiceToolSchemas.scheduleParametersJson())
                )
            }
            if (config.scheduleWriteToolEnabled) {
                fnDecls.put(
                    JSONObject()
                        .put("name", ScheduleQueryEngine.WRITE_TOOL_NAME)
                        .put("description", "사용자 승인 카드를 띄워 기기 구글 캘린더에 일정을 추가·수정·삭제한다.")
                        .put("parameters", VoiceToolSchemas.manageScheduleParametersJson())
                )
            }
            if (config.nearbyPlacesToolEnabled) {
                fnDecls.put(
                    JSONObject()
                        .put("name", NearbyPlaceQueryEngine.TOOL_NAME)
                        .put("description", "현재 위치 주변 맛집·카페·식당을 검색해 홈런처 위 팝업 카드로 보여준다.")
                        .put("parameters", VoiceToolSchemas.nearbyPlacesParametersJson())
                )
            }
            if (config.deviceControlToolEnabled) {
                fnDecls.put(
                    JSONObject()
                        .put("name", DeviceControlEngine.TOOL_NAME)
                        .put("description", "할일 추가·완료, 테마 전환, 탭 이동, 앱 실행, 알람·타이머, 전화/문자 창 열기, 음악 찾아 틀기와 재생·볼륨 제어, 일일 브리핑을 수행한다.")
                        .put("parameters", DeviceControlEngine.parametersJson())
                )
                fnDecls.put(
                    JSONObject()
                        .put("name", WidgetCommands.TOOL_NAME)
                        .put("description", WidgetCommands.TOOL_DESCRIPTION)
                        .put("parameters", WidgetCommands.parametersJson())
                )
            }
            if (config.memoryToolEnabled) {
                fnDecls.put(
                    JSONObject()
                        .put("name", BaseConversationMemoryStore.TOOL_NAME)
                        .put("description", VoiceToolSchemas.MEMORY_DESCRIPTION)
                        .put("parameters", VoiceToolSchemas.memoryParametersJson())
                )
            }
            if (config.sharedToolEnabled) {
                fnDecls.put(
                    JSONObject()
                        .put("name", SharedContent.TOOL_NAME)
                        .put("description", SharedContent.TOOL_DESCRIPTION)
                        .put("parameters", SharedContent.parametersJson())
                )
            }
            if (config.cameraToolEnabled) {
                fnDecls.put(
                    JSONObject()
                        .put("name", VoiceToolSchemas.CAMERA_TOOL_NAME)
                        .put("description", VoiceToolSchemas.CAMERA_DESCRIPTION)
                        .put("parameters", VoiceToolSchemas.cameraParametersJson())
                )
                // Frames fill the context quickly (audio + video sessions end after about two minutes without this).
                setupObj.put("contextWindowCompression", JSONObject().put("slidingWindow", JSONObject()))
            }
            if (fnDecls.length() > 0) {
                toolsArr.put(JSONObject().put("functionDeclarations", fnDecls))
            }
            if (toolsArr.length() > 0) {
                setupObj.put("tools", toolsArr)
            }

            return JSONObject().put("setup", setupObj).toString()
        }

        /**
         * Parses a Gemini BidiGenerateContent JSON message (decoded from Binary or Text frame)
         * including `setupComplete`, `serverContent` audio/transcripts/`groundingMetadata`, `toolCall`, and `goAway`.
         */
        fun dispatchServerMessage(
            sessionId: Long,
            rawJson: String,
            listener: RealtimeVoiceListener
        ): Boolean {
            val msg = runCatching { JSONObject(rawJson) }.getOrNull() ?: return false

            if (msg.has("setupComplete")) {
                listener.onSessionReady(sessionId)
                return true
            }

            if (msg.has("goAway")) {
                listener.onError(
                    sessionId,
                    VoiceConnectionStatus.NETWORK_ERROR,
                    "서버 세션 시간이 만료되어 연결을 종료했습니다. 다시 더블탭해 주세요."
                )
                return false
            }

            msg.optJSONObject("serverContent")?.let { sc ->
                if (sc.optBoolean("interrupted", false)) {
                    listener.onUserBargeIn(sessionId)
                }
                sc.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let {
                    listener.onUserTranscript(sessionId, it)
                }
                sc.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let {
                    listener.onAssistantTranscriptDelta(sessionId, it)
                }
                sc.optJSONObject("groundingMetadata")?.let { gm ->
                    parseGeminiGroundingMetadata(gm)?.let { info ->
                        listener.onGroundingMetadata(sessionId, info)
                    }
                }
                sc.optJSONObject("modelTurn")?.optJSONArray("parts")?.let { parts ->
                    for (i in 0 until parts.length()) {
                        val p = parts.optJSONObject(i) ?: continue
                        val inline = p.optJSONObject("inlineData")
                        if (inline != null) {
                            val b64 = inline.optString("data", "")
                            if (b64.isNotEmpty()) {
                                runCatching { Base64.getDecoder().decode(b64) }.getOrNull()?.let { pcm ->
                                    listener.onAudioDelta(sessionId, pcm)
                                }
                            }
                        }
                        p.optString("text", "").takeIf { it.isNotBlank() }?.let { t ->
                            listener.onAssistantTranscriptDelta(sessionId, t)
                        }
                    }
                }
                if (sc.optBoolean("turnComplete", false)) {
                    listener.onAssistantTurnComplete(sessionId)
                }
            }

            msg.optJSONObject("toolCall")?.optJSONArray("functionCalls")?.let { calls ->
                for (i in 0 until calls.length()) {
                    val c = calls.optJSONObject(i) ?: continue
                    val id = c.optString("id", "gemini_call_$i")
                    val name = c.optString("name", "")
                    val args = c.optJSONObject("args")?.toString() ?: "{}"
                    listener.onToolCall(sessionId, id, name, args)
                }
            }
            return false
        }

        internal fun parseGeminiGroundingMetadata(gm: JSONObject): VoiceGroundingInfo? {
            val queries = mutableListOf<String>()
            gm.optJSONArray("webSearchQueries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val q = arr.optString(i, "").trim()
                    if (q.isNotEmpty()) queries.add(q)
                }
            }
            val sources = mutableListOf<VoiceCitationSource>()
            val seen = mutableSetOf<String>()
            gm.optJSONArray("groundingChunks")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val web = arr.optJSONObject(i)?.optJSONObject("web") ?: continue
                    val uri = web.optString("uri", "").trim()
                    val title = web.optString("title", "").trim().ifBlank { uri }
                    if (uri.startsWith("http") && seen.add(uri)) {
                        sources.add(VoiceCitationSource(title = title.take(64), url = uri))
                    }
                }
            }
            val entryHtml = gm.optJSONObject("searchEntryPoint")?.optString("renderedContent", "").orEmpty().trim()
            if (queries.isEmpty() && sources.isEmpty() && entryHtml.isEmpty()) return null
            val ts = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("Asia/Seoul")).format(Instant.now())
            return VoiceGroundingInfo(
                headerLabel = "Google 검색 근거",
                timestampLabel = "조회 시각: $ts KST",
                searchQueries = queries.take(4),
                sources = sources.take(6),
                googleSearchEntryPointHtml = entryHtml
            )
        }
    }

    private var webSocket: WebSocket? = null
    private var activeSessionId: Long = 0L
    private var setupComplete: Boolean = false
    private var closedByClient: Boolean = false

    override fun connect(
        sessionId: Long,
        apiKey: String,
        config: VoiceSessionConfig,
        listener: RealtimeVoiceListener
    ) {
        close()
        activeSessionId = sessionId
        setupComplete = false
        closedByClient = false

        val encodedKey = URLEncoder.encode(apiKey.trim(), StandardCharsets.UTF_8.name())
        val req = Request.Builder()
            .url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$encodedKey")
            .header("x-goog-api-key", apiKey.trim())
            .build()

        webSocket = okHttp.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                ws.send(buildSetupJson(config))
            }

            override fun onMessage(ws: WebSocket, text: String) {
                if (activeSessionId != sessionId) return
                if (dispatchServerMessage(sessionId, text, listener)) {
                    setupComplete = true
                }
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                if (activeSessionId != sessionId) return
                val decoded = runCatching { bytes.utf8() }.getOrNull() ?: return
                if (dispatchServerMessage(sessionId, decoded, listener)) {
                    setupComplete = true
                }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (activeSessionId != sessionId || closedByClient) return
                val (st, msg) = classifyHttpFailure(response?.code)
                listener.onError(sessionId, st, msg)
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                if (activeSessionId != sessionId || closedByClient) return
                if (code != 1000) {
                    val (st, msg) = classifyWebSocketClose(code, reason)
                    listener.onError(sessionId, st, msg)
                }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (activeSessionId != sessionId || closedByClient) return
                if (code != 1000) {
                    val (st, msg) = classifyWebSocketClose(code, reason)
                    listener.onError(sessionId, st, msg)
                } else {
                    listener.onClosed(sessionId)
                }
            }
        })
    }

    override fun sendAudioPcm(pcm16Bytes: ByteArray) {
        if (!setupComplete) return
        val ws = webSocket ?: return
        ws.send(buildAudioInputJson(pcm16Bytes))
    }

    override fun sendText(text: String) {
        webSocket?.send(buildTextInputJson(text))
    }

    override fun sendCameraFrame(jpeg: ByteArray): Boolean {
        val ws = webSocket?.takeIf { setupComplete } ?: return false
        if (ws.queueSize() > MAX_QUEUED_BYTES_FOR_FRAME) return false
        return ws.send(buildCameraInputJson(jpeg))
    }

    override fun endCamera(offFrame: ByteArray?) {
        if (offFrame != null) sendCameraFrame(offFrame)
    }

    override fun sendToolResult(
        callId: String,
        toolName: String,
        payloadJson: String,
        triggerModelResponse: Boolean
    ) {
        val ws = webSocket ?: return
        val parsedResp = runCatching { JSONObject(payloadJson) }.getOrElse {
            JSONObject().put("result", payloadJson)
        }
        val fnResp = JSONObject()
            .put("id", callId)
            .put("name", toolName)
            .put("response", parsedResp)
        val msg = JSONObject().put(
            "toolResponse",
            JSONObject().put("functionResponses", JSONArray().put(fnResp))
        )
        ws.send(msg.toString())
    }

    override fun cancelResponse() {
        // Gemini Live cancels automatically on client barge-in.
    }

    override fun close() {
        closedByClient = true
        setupComplete = false
        runCatching { webSocket?.close(1000, "session_end") }
        webSocket = null
    }
}

/**
 * OpenAI GPT Realtime API (WebSocket) client (Voice Spec Section 4 + Live Search Section 1 #5).
 * - Official endpoint: wss://api.openai.com/v1/realtime?model=... (GA session format; the beta format was retired in 2026)
 * - Supports `get_weather`, `get_schedule`, `manage_memory`, and `web_search` (via OpenAI Responses API).
 */
class OpenAiRealtimeClient(
    private val okHttp: OkHttpClient = defaultVoiceOkHttp()
) : RealtimeVoiceClient {

    companion object {
        private const val RESPONSE_CREATE = """{"type":"response.create"}"""

        fun buildSessionUpdateJson(config: VoiceSessionConfig): String {
            val pcm24k = { JSONObject().put("type", "audio/pcm").put("rate", 24_000) }
            val sessionObj = JSONObject()
                .put("type", "realtime")
                .put("output_modalities", JSONArray(listOf("audio")))
                .put("instructions", config.systemInstruction)
                .put(
                    "audio",
                    JSONObject()
                        .put(
                            "input",
                            JSONObject()
                                .put("format", pcm24k())
                                // Without this the user's own words never reach subtitles, voice commands or memory.
                                .put(
                                    "transcription",
                                    JSONObject().put("model", "gpt-transcribe").put("languages", JSONArray(listOf("ko")))
                                )
                                .put(
                                    "turn_detection",
                                    JSONObject().put("type", "server_vad").put("interrupt_response", true)
                                )
                        )
                        .put("output", JSONObject().put("format", pcm24k()).put("voice", config.voice))
                )

            val toolsArr = JSONArray()
            if (config.clockToolEnabled) toolsArr.put(
                JSONObject()
                    .put("type", "function")
                    .put("name", PhoneClock.TOOL_NAME)
                    .put("description", PhoneClock.TOOL_DESCRIPTION)
                    .put("parameters", PhoneClock.parametersJson())
            )
            if (config.weatherToolEnabled) {
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", WeatherQueryEngine.TOOL_NAME)
                        .put("description", "특정 지역과 날짜·시간대의 실제 현재 기온과 시간별 강수·바람 예보를 조회한다.")
                        .put("parameters", VoiceToolSchemas.weatherParametersJson())
                )
            }
            if (config.scheduleToolEnabled) {
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", ScheduleQueryEngine.TOOL_NAME)
                        .put("description", "기기 캘린더에서 사용자의 개인 일정을 읽기 전용으로 조회한다.")
                        .put("parameters", VoiceToolSchemas.scheduleParametersJson())
                )
            }
            if (config.scheduleWriteToolEnabled) {
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", ScheduleQueryEngine.WRITE_TOOL_NAME)
                        .put("description", "사용자 승인 카드를 띄워 기기 구글 캘린더에 일정을 추가·수정·삭제한다.")
                        .put("parameters", VoiceToolSchemas.manageScheduleParametersJson())
                )
            }
            if (config.nearbyPlacesToolEnabled) {
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", NearbyPlaceQueryEngine.TOOL_NAME)
                        .put("description", "현재 위치 주변 맛집·카페·식당을 검색해 홈런처 위 팝업 카드로 보여준다.")
                        .put("parameters", VoiceToolSchemas.nearbyPlacesParametersJson())
                )
            }
            if (config.deviceControlToolEnabled) {
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", DeviceControlEngine.TOOL_NAME)
                        .put("description", "할일 추가·완료, 테마 전환, 탭 이동, 앱 실행, 알람·타이머, 전화/문자 창 열기, 음악 찾아 틀기와 재생·볼륨 제어, 일일 브리핑을 수행한다.")
                        .put("parameters", DeviceControlEngine.parametersJson())
                )
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", WidgetCommands.TOOL_NAME)
                        .put("description", WidgetCommands.TOOL_DESCRIPTION)
                        .put("parameters", WidgetCommands.parametersJson())
                )
            }
            if (config.webSearchEnabled) {
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", OpenAiWebSearchRunner.TOOL_NAME)
                        .put("description", "최신 공개 정보·공고·뉴스·정책을 공식 웹 검색으로 확인한다.")
                        .put("parameters", VoiceToolSchemas.webSearchParametersJson())
                )
            }
            if (config.memoryToolEnabled) {
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", BaseConversationMemoryStore.TOOL_NAME)
                        .put("description", VoiceToolSchemas.MEMORY_DESCRIPTION)
                        .put("parameters", VoiceToolSchemas.memoryParametersJson())
                )
            }
            if (config.sharedToolEnabled) {
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", SharedContent.TOOL_NAME)
                        .put("description", SharedContent.TOOL_DESCRIPTION)
                        .put("parameters", SharedContent.parametersJson())
                )
            }
            if (config.cameraToolEnabled) {
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put("name", VoiceToolSchemas.CAMERA_TOOL_NAME)
                        .put("description", VoiceToolSchemas.CAMERA_DESCRIPTION)
                        .put("parameters", VoiceToolSchemas.cameraParametersJson())
                )
            }
            if (toolsArr.length() > 0) {
                sessionObj.put("tools", toolsArr)
                sessionObj.put("tool_choice", "auto")
            }

            return JSONObject().put("type", "session.update").put("session", sessionObj).toString()
        }

        fun buildTextItemJson(text: String): String = JSONObject()
            .put("type", "conversation.item.create")
            .put(
                "item",
                JSONObject().put("type", "message").put("role", "user")
                    .put("content", JSONArray().put(JSONObject().put("type", "input_text").put("text", text)))
            ).toString()

        fun buildCameraItemJson(itemId: String, jpeg: ByteArray): String = JSONObject()
            .put("type", "conversation.item.create")
            .put(
                "item",
                JSONObject()
                    .put("id", itemId)
                    .put("type", "message")
                    .put("role", "user")
                    .put(
                        "content",
                        JSONArray().put(
                            JSONObject()
                                .put("type", "input_image")
                                .put("image_url", "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg))
                        )
                    )
            ).toString()

        fun buildDeleteItemJson(itemId: String): String =
            JSONObject().put("type", "conversation.item.delete").put("item_id", itemId).toString()
    }

    private var webSocket: WebSocket? = null
    private var cameraItemId: String? = null
    private var cameraItemSeq: Int = 0
    private var gate = OpenAiResponseGate()
    private var activeSessionId: Long = 0L
    private var readySent: Boolean = false
    private var closedByClient: Boolean = false

    override fun connect(
        sessionId: Long,
        apiKey: String,
        config: VoiceSessionConfig,
        listener: RealtimeVoiceListener
    ) {
        close()
        activeSessionId = sessionId
        readySent = false
        closedByClient = false
        cameraItemId = null
        gate = OpenAiResponseGate()

        val req = Request.Builder()
            .url("wss://api.openai.com/v1/realtime?model=${config.model}")
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .build()

        webSocket = okHttp.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                ws.send(buildSessionUpdateJson(config))
            }

            private fun handleMessage(ws: WebSocket, rawText: String) {
                val msg = runCatching { JSONObject(rawText) }.getOrNull() ?: return
                when (msg.optString("type", "")) {
                    "session.updated" -> {
                        if (!readySent) {
                            readySent = true
                            listener.onSessionReady(sessionId)
                        }
                    }
                    "response.created" -> gate.created()
                    "input_audio_buffer.speech_started" -> {
                        gate.interrupted()
                        listener.onUserBargeIn(sessionId)
                    }
                    "conversation.item.input_audio_transcription.completed" -> {
                        val tr = msg.optString("transcript", "").trim()
                        if (tr.isNotEmpty()) listener.onUserTranscript(sessionId, tr)
                    }
                    "response.audio.delta", "response.output_audio.delta" -> {
                        val b64 = msg.optString("delta", "")
                        if (b64.isNotEmpty()) {
                            runCatching { Base64.getDecoder().decode(b64) }.getOrNull()?.let { pcm ->
                                listener.onAudioDelta(sessionId, pcm)
                            }
                        }
                    }
                    "response.audio_transcript.delta", "response.output_audio_transcript.delta" -> {
                        val delta = msg.optString("delta", "")
                        if (delta.isNotEmpty()) listener.onAssistantTranscriptDelta(sessionId, delta)
                    }
                    "response.done" -> {
                        if (gate.done()) ws.send(RESPONSE_CREATE)
                        // A response that only calls tools is not the end of the turn: the spoken answer follows.
                        val response = msg.optJSONObject("response")
                        val output = response?.optJSONArray("output")
                        val callsTool = output != null && (0 until output.length()).any {
                            output.optJSONObject(it)?.optString("type") == "function_call"
                        }
                        if (!callsTool || response?.optString("status") != "completed") listener.onAssistantTurnComplete(sessionId)
                    }
                    "response.function_call_arguments.done" -> {
                        val callId = msg.optString("call_id", "oai_call")
                        val name = msg.optString("name", "")
                        val args = msg.optString("arguments", "{}")
                        gate.called(callId)
                        listener.onToolCall(sessionId, callId, name, args)
                    }
                    "error" -> {
                        val errObj = msg.optJSONObject("error")
                        val code = errObj?.optString("code", "").orEmpty()
                        // Harmless: nothing was being said when the user spoke, or an old picture was already gone.
                        if (code == "response_cancel_not_active" || code.startsWith("item_delete")) return
                        val st = when {
                            "invalid_api_key" in code || "auth" in code -> VoiceConnectionStatus.AUTH_FAILED
                            "rate_limit" in code || "quota" in code -> VoiceConnectionStatus.QUOTA_EXCEEDED
                            else -> VoiceConnectionStatus.NETWORK_ERROR
                        }
                        listener.onError(sessionId, st, errObj?.optString("message")?.take(90) ?: "OpenAI 연결 오류가 발생했습니다.")
                    }
                }
            }

            override fun onMessage(ws: WebSocket, text: String) {
                if (activeSessionId != sessionId) return
                handleMessage(ws, text)
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                if (activeSessionId != sessionId) return
                runCatching { bytes.utf8() }.getOrNull()?.let { handleMessage(ws, it) }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (activeSessionId != sessionId || closedByClient) return
                val (st, msg) = classifyHttpFailure(response?.code)
                listener.onError(sessionId, st, msg)
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                if (activeSessionId != sessionId || closedByClient) return
                if (code != 1000) {
                    val (st, msg) = classifyWebSocketClose(code, reason)
                    listener.onError(sessionId, st, msg)
                }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (activeSessionId != sessionId || closedByClient) return
                if (code != 1000) {
                    val (st, msg) = classifyWebSocketClose(code, reason)
                    listener.onError(sessionId, st, msg)
                } else {
                    listener.onClosed(sessionId)
                }
            }
        })
    }

    override fun sendAudioPcm(pcm16Bytes: ByteArray) {
        if (!readySent) return
        val ws = webSocket ?: return
        val b64 = Base64.getEncoder().encodeToString(pcm16Bytes)
        ws.send(JSONObject().put("type", "input_audio_buffer.append").put("audio", b64).toString())
    }

    override fun sendText(text: String) {
        val ws = webSocket ?: return
        ws.send(buildTextItemJson(text))
        ws.send(RESPONSE_CREATE)
    }

    /** Images stay in the conversation and are billed again every turn, so only the newest one is kept. */
    override fun sendCameraFrame(jpeg: ByteArray): Boolean = synchronized(this) {
        val ws = webSocket?.takeIf { readySent } ?: return false
        if (ws.queueSize() > MAX_QUEUED_BYTES_FOR_FRAME) return false
        val id = "cam_${++cameraItemSeq}"
        if (!ws.send(buildCameraItemJson(id, jpeg))) return false
        cameraItemId?.let { ws.send(buildDeleteItemJson(it)) }
        cameraItemId = id
        true
    }

    override fun endCamera(offFrame: ByteArray?) = synchronized(this) {
        cameraItemId?.let { webSocket?.send(buildDeleteItemJson(it)) }
        cameraItemId = null
    }

    override fun sendToolResult(
        callId: String,
        toolName: String,
        payloadJson: String,
        triggerModelResponse: Boolean
    ) {
        val ws = webSocket ?: return
        val itemCreate = JSONObject()
            .put("type", "conversation.item.create")
            .put(
                "item",
                JSONObject()
                    .put("type", "function_call_output")
                    .put("call_id", callId)
                    .put("output", payloadJson)
            )
        ws.send(itemCreate.toString())
        if (gate.answered(callId, triggerModelResponse)) ws.send(RESPONSE_CREATE)
    }

    override fun cancelResponse() {
        runCatching { webSocket?.send(JSONObject().put("type", "response.cancel").toString()) }
    }

    override fun close() {
        closedByClient = true
        readySent = false
        runCatching { webSocket?.close(1000, "session_end") }
        webSocket = null
    }
}

/**
 * OpenAI allows one response at a time. Asking for the next one while the current one is still open,
 * or once per parallel tool call, is an error, so the request waits until everything is answered.
 */
internal class OpenAiResponseGate {
    private var active = false
    private var wanted = false
    private val openCalls = HashSet<String>()

    @Synchronized fun created() { active = true }
    @Synchronized fun called(callId: String) { openCalls.add(callId) }

    /** These return true when `response.create` must be sent now. */
    @Synchronized fun done(): Boolean { active = false; return take() }
    @Synchronized fun answered(callId: String, speak: Boolean): Boolean {
        if (openCalls.remove(callId) && speak) wanted = true
        return take()
    }

    /** The user spoke: the server starts the next response by itself. */
    @Synchronized fun interrupted() { openCalls.clear(); wanted = false }

    private fun take(): Boolean {
        if (active || !wanted || openCalls.isNotEmpty()) return false
        wanted = false
        active = true
        return true
    }
}

/** A slow network must delay pictures, never the user's voice queued behind them. */
private const val MAX_QUEUED_BYTES_FOR_FRAME = 300_000L

private fun classifyHttpFailure(httpCode: Int?): Pair<VoiceConnectionStatus, String> = when (httpCode) {
    401, 403 -> VoiceConnectionStatus.AUTH_FAILED to "인증 실패 (${httpCode}). API 키를 다시 확인해 주세요."
    429 -> VoiceConnectionStatus.QUOTA_EXCEEDED to "사용량 한도를 초과했습니다 (429)."
    else -> VoiceConnectionStatus.NETWORK_ERROR to "음성 서버 연결이 끊겼습니다."
}

private fun classifyWebSocketClose(code: Int, rawReason: String): Pair<VoiceConnectionStatus, String> {
    val safeReason = rawReason
        .replace(Regex("AIza[0-9A-Za-z_-]{10,}"), "***")
        .replace(Regex("sk-[0-9A-Za-z_-]{10,}"), "***")
        .trim()
        .take(72)
    val lower = safeReason.lowercase()
    return when {
        "api key" in lower || "unauthenticated" in lower || "permission" in lower ->
            VoiceConnectionStatus.AUTH_FAILED to "API 키 인증·권한 오류 ($code): $safeReason"
        "quota" in lower || "rate" in lower || "resource_exhausted" in lower ->
            VoiceConnectionStatus.QUOTA_EXCEEDED to "사용량 한도 초과 ($code): $safeReason"
        code == 1007 ->
            VoiceConnectionStatus.NETWORK_ERROR to "세션 설정 오류 (1007)${if (safeReason.isNotEmpty()) ": $safeReason" else ""}"
        code == 1008 ->
            VoiceConnectionStatus.NETWORK_ERROR to "모델/정책 거부 (1008)${if (safeReason.isNotEmpty()) ": $safeReason" else ". 설정에서 모델을 변경해 보세요."}"
        else ->
            VoiceConnectionStatus.NETWORK_ERROR to "음성 연결 종료 ($code)${if (safeReason.isNotEmpty()) ": $safeReason" else ""}"
    }
}

private fun defaultVoiceOkHttp(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(0, TimeUnit.SECONDS) // Required for persistent WebSockets
    .pingInterval(20, TimeUnit.SECONDS)
    .build()
