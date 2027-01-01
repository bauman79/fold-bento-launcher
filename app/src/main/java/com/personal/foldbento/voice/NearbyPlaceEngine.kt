package com.personal.foldbento.voice

import android.content.Context
import android.location.Geocoder
import android.location.LocationManager
import com.personal.foldbento.data.WeatherRepository
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class NearbyPlaceItem(
    val name: String,
    val category: String = "",
    val distanceHint: String = "",
    val highlight: String = "",
    val address: String = "",
    val mapQuery: String = name
)

data class NearbyPlacesPopup(
    val regionName: String,
    val queryTopic: String,
    val items: List<NearbyPlaceItem>,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class NearbyPlaceToolResult(
    val status: String,
    val popup: NearbyPlacesPopup?,
    val payloadJson: String
)

/**
 * Resolves nearby restaurants / cafes / places around the user's current location using the
 * already-configured Gemini Search Grounding (or OpenAI Web Search) API key — zero extra map API key needed!
 * Results render as a Bauman Matrix popup card right inside the home launcher without switching apps.
 */
class NearbyPlaceQueryEngine(
    private val context: Context? = null,
    private val weatherRepo: WeatherRepository? = null,
    private val locationResolverOverride: (() -> String?)? = null,
    private val searchExecutorOverride: ((VoiceProvider, String, String, String) -> String?)? = null
) {
    companion object {
        const val TOOL_NAME = "recommend_nearby_places"
        private val jsonMedia = "application/json; charset=utf-8".toMediaType()
        private val httpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(24, TimeUnit.SECONDS)
                .build()
        }

        /**
         * Robustly parses a JSON array/object of nearby places from Gemini/OpenAI grounded text
         * (tolerates ```json fences, leading prose, or partial formatting).
         */
        fun parsePlacesFromModelText(rawText: String, regionName: String): List<NearbyPlaceItem> {
            val cleaned = rawText
                .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
                .replace("```", "")
                .trim()
            if (cleaned.isBlank()) return emptyList()

            val jsonObj = extractJsonObject(cleaned)
            val arr: JSONArray? = jsonObj?.optJSONArray("places")
                ?: extractJsonArray(cleaned)

            if (arr != null) {
                val out = mutableListOf<NearbyPlaceItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name", "").trim()
                    if (name.isBlank()) continue
                    val category = o.optString("category", "").trim().take(24)
                    val dist = o.optString("distance_hint", o.optString("distance", "")).trim().take(24)
                    val highlight = o.optString("highlight", o.optString("reason", "")).trim().take(90)
                    val address = o.optString("address", "").trim().take(64)
                    val mapQuery = if (address.isNotBlank()) "$name $address" else "$regionName $name"
                    out.add(
                        NearbyPlaceItem(
                            name = name.take(40),
                            category = category,
                            distanceHint = dist,
                            highlight = highlight,
                            address = address,
                            mapQuery = mapQuery.trim()
                        )
                    )
                }
                if (out.isNotEmpty()) return out.take(5)
            }
            return emptyList()
        }

        private fun extractJsonObject(text: String): JSONObject? {
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            return runCatching { JSONObject(text.substring(start, end + 1)) }.getOrNull()
        }

        private fun extractJsonArray(text: String): JSONArray? {
            val start = text.indexOf('[')
            val end = text.lastIndexOf(']')
            if (start < 0 || end <= start) return null
            return runCatching { JSONArray(text.substring(start, end + 1)) }.getOrNull()
        }
    }

    fun executeToolCall(
        argumentsJson: String,
        provider: VoiceProvider,
        apiKey: String,
        settings: VoiceSettings
    ): NearbyPlaceToolResult {
        val obj = runCatching { JSONObject(argumentsJson) }.getOrNull() ?: JSONObject()
        val topic = obj.optString("query", obj.optString("category", "맛집")).trim().ifBlank { "맛집" }.take(60)
        val explicitRegion = obj.optString("location", "").trim()
        val regionName = when {
            explicitRegion.isNotBlank() && explicitRegion != "현재 위치" && explicitRegion != "여기" -> explicitRegion
            else -> resolveCurrentRegionName() ?: settings.defaultWeatherRegion.ifBlank { "서울" }
        }

        val rawResponse = if (searchExecutorOverride != null) {
            searchExecutorOverride.invoke(provider, apiKey, regionName, topic)
        } else {
            runGroundedPlaceSearch(provider, apiKey, regionName, topic)
        }

        if (rawResponse.isNullOrBlank()) {
            return NearbyPlaceToolResult(
                status = "search_failed",
                popup = null,
                payloadJson = JSONObject()
                    .put("status", "search_failed")
                    .put("message", "${regionName} 주변 ${topic} 정보를 지금 불러오지 못했습니다.")
                    .toString()
            )
        }

        val items = parsePlacesFromModelText(rawResponse, regionName)
        if (items.isEmpty()) {
            return NearbyPlaceToolResult(
                status = "no_results",
                popup = null,
                payloadJson = JSONObject()
                    .put("status", "no_results")
                    .put("region", regionName)
                    .put("message", "${regionName} 주변에서 조건에 맞는 ${topic} 목록을 찾지 못했습니다.")
                    .toString()
            )
        }

        val popup = NearbyPlacesPopup(
            regionName = regionName,
            queryTopic = topic,
            items = items
        )
        val namesSummary = items.take(4).joinToString(", ") { item ->
            if (item.category.isNotBlank()) "${item.name}(${item.category})" else item.name
        }
        val payload = JSONObject()
            .put("status", "ok")
            .put("region", regionName)
            .put("topic", topic)
            .put("popup_shown", true)
            .put("count", items.size)
            .put("summary", "${regionName} 주변 ${topic} ${items.size}곳을 홈 화면 팝업에 띄웠습니다: $namesSummary")
            .toString()

        return NearbyPlaceToolResult(status = "ok", popup = popup, payloadJson = payload)
    }

    @android.annotation.SuppressLint("MissingPermission") // checked just below, and a refusal is caught
    private fun resolveCurrentRegionName(): String? {
        locationResolverOverride?.let { return it() }
        val ctx = context ?: return null
        val repo = weatherRepo
        if (repo != null && !repo.hasLocationPermission(ctx)) return null

        // 1. Try fine/coarse LocationManager + Android Geocoder for neighborhood-level precision (e.g. 강남구 역삼동)
        runCatching {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val providers = lm?.getProviders(true).orEmpty()
            val loc = providers.mapNotNull { p ->
                runCatching { lm?.getLastKnownLocation(p) }.getOrNull()
            }.maxByOrNull { it.time }
            if (loc != null) {
                @Suppress("DEPRECATION")
                val addresses = Geocoder(ctx, Locale.KOREA).getFromLocation(loc.latitude, loc.longitude, 1)
                val addr = addresses?.firstOrNull()
                if (addr != null) {
                    val parts = listOfNotNull(
                        addr.locality?.takeIf { it.isNotBlank() },
                        addr.subLocality?.takeIf { it.isNotBlank() },
                        addr.thoroughfare?.takeIf { it.isNotBlank() }
                    ).distinct()
                    if (parts.isNotEmpty()) {
                        return parts.take(2).joinToString(" ")
                    }
                }
            }
        }

        // 2. Fallback to WeatherRepository cached city name
        if (repo != null) {
            runCatching {
                val snap = runBlocking { repo.fetchWeatherForCurrentLocation(ctx, forceRefresh = false) }
                if (snap.cityName.isNotBlank() && snap.cityName != "현재 위치" && snap.cityName != "위치 확인중") {
                    return snap.cityName
                }
            }
        }
        return null
    }

    private fun runGroundedPlaceSearch(
        provider: VoiceProvider,
        apiKey: String,
        regionName: String,
        topic: String
    ): String? {
        if (apiKey.isBlank()) return null
        val prompt = """
            현재 위치: $regionName
            요청: $topic 추천 (실존하는 인기 장소 4곳)
            반드시 아래 JSON 형식만 출력하세요 (다른 설명 금지):
            {"places":[{"name":"상호명","category":"업종(예: 한식/카페/일식)","distance_hint":"지역/역 근처(예: 역삼역 도보 5분)","highlight":"대표 메뉴 또는 한줄 특징(25자 이내)","address":"간단 도로명 또는 동 주소"}]}
        """.trimIndent()

        return when (provider) {
            VoiceProvider.GEMINI_LIVE -> callGeminiGroundedPlaces(apiKey, prompt)
            VoiceProvider.OPENAI_REALTIME -> callOpenAiGroundedPlaces(apiKey, prompt)
            VoiceProvider.LOCAL_GEMMA -> if (apiKey.isNotBlank()) callGeminiGroundedPlaces(apiKey, prompt) else null
        }
    }

    private fun callGeminiGroundedPlaces(apiKey: String, prompt: String): String? {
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
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${apiKey.trim()}")
            .post(bodyObj.toString().toRequestBody(jsonMedia))
            .build()

        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty()
                val root = JSONObject(raw)
                val candidates = root.optJSONArray("candidates") ?: return null
                val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return null
                buildString {
                    for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
                    }
                }.trim()
            }
        }.getOrNull()
    }

    private fun callOpenAiGroundedPlaces(apiKey: String, prompt: String): String? {
        val bodyObj = JSONObject()
            .put("model", "gpt-4.1-mini")
            .put("tools", JSONArray().put(JSONObject().put("type", "web_search")))
            .put("input", prompt)

        val req = Request.Builder()
            .url("https://api.openai.com/v1/responses")
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .post(bodyObj.toString().toRequestBody(jsonMedia))
            .build()

        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty()
                val root = JSONObject(raw)
                val outArr = root.optJSONArray("output")
                val sb = StringBuilder()
                if (outArr != null) {
                    for (i in 0 until outArr.length()) {
                        val content = outArr.optJSONObject(i)?.optJSONArray("content") ?: continue
                        for (j in 0 until content.length()) {
                            sb.append(content.optJSONObject(j)?.optString("text", "").orEmpty())
                        }
                    }
                }
                sb.toString().ifBlank { root.optString("output_text", "") }.trim()
            }
        }.getOrNull()
    }
}
