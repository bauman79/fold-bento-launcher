package com.personal.foldbento.voice

import android.content.Context
import com.personal.foldbento.data.KoreaCities
import com.personal.foldbento.data.WeatherRepository
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

data class HourlyWeatherPoint(
    val dateIso: String,               // YYYY-MM-DD in target location's timezone
    val hour: Int,                     // 0..23
    val tempC: Int,
    val precipProbPct: Int?,           // Nullable: ONLY mention probability when present in actual forecast!
    val precipMm: Double,
    val windKmh: Double,
    val weatherCode: Int,
    val conditionKr: String
)

data class DailyWeatherSummary(
    val dateIso: String,
    val maxC: Int,
    val minC: Int,
    val maxPrecipProbPct: Int?,
    val weatherCode: Int,
    val conditionKr: String
)

data class DetailedWeatherForecast(
    val regionName: String,
    val timezoneId: String,
    val observedAtIso: String,
    val currentTempC: Int,
    val currentConditionKr: String,
    val currentWindKmh: Double,
    val currentHumidityPct: Int?,
    val hourly: List<HourlyWeatherPoint>,
    val daily: List<DailyWeatherSummary>,
    val sourceLabel: String = "Open-Meteo 공식 기상 예보",
    val sourceUrl: String = "https://open-meteo.com/"
)

data class WeatherQueryArgs(
    val location: String? = null,      // Explicit city/district or "current" / "여기"
    val day: String? = null,           // "today" | "tomorrow" | "day_after_tomorrow" | "YYYY-MM-DD"
    val period: String? = null,        // "now" | "morning" | "afternoon" | "evening" | "commute" | "all"
    val targetHour: Int? = null        // Optional specific hour 0..23 (e.g. "오후 3시" -> 15)
)

data class WeatherToolResult(
    val status: String,
    val payloadJson: String,
    val grounding: VoiceGroundingInfo? = null
)

interface WeatherDataSource {
    fun hasCoarseLocationPermission(): Boolean
    fun resolveCurrentCoarseCityName(): String?
    fun fetchDetailedForecast(regionQuery: String): Result<DetailedWeatherForecast>
}

/**
 * Reuses the launcher's existing Open-Meteo + coarse-location geocoding pipeline (Live Search Spec Section 2),
 * upgraded to fetch 3-day hourly precipitation probability, rain volume, temperature, and wind speed.
 * Never scrapes widgets or sends raw GPS/exact addresses to public web search.
 */
class OpenMeteoWeatherDataSource(
    private val context: Context,
    private val weatherRepo: WeatherRepository
) : WeatherDataSource {

    companion object {
        private val EXTRA_KOREA_CITIES = mapOf(
            "삼척" to Triple("삼척", 37.4499, 129.1653),
            "강릉" to Triple("강릉", 37.7519, 128.8761),
            "속초" to Triple("속초", 38.2070, 128.5918),
            "춘천" to Triple("춘천", 37.8813, 127.7298),
            "세종" to Triple("세종", 36.4800, 127.2890),
            "청주" to Triple("청주", 36.6424, 127.4890),
            "천안" to Triple("천안", 36.8151, 127.1139),
            "전주" to Triple("전주", 35.8242, 127.1480),
            "여수" to Triple("여수", 34.7604, 127.6622),
            "포항" to Triple("포항", 36.0190, 129.3435),
            "울산" to Triple("울산", 35.5384, 129.3114),
            "창원" to Triple("창원", 35.2280, 128.6811),
            "용인" to Triple("용인", 37.2411, 127.1776),
            "고양" to Triple("고양", 37.6584, 126.8320)
        )
    }

    override fun hasCoarseLocationPermission(): Boolean =
        weatherRepo.hasLocationPermission(context)

    override fun resolveCurrentCoarseCityName(): String? {
        if (!hasCoarseLocationPermission()) return null
        return runCatching {
            val snap = runBlocking { weatherRepo.fetchWeatherForCurrentLocation(context, forceRefresh = false) }
            snap.cityName.takeIf { it.isNotBlank() && it != "현재 위치" && it != "위치 확인중" }
        }.getOrNull()
    }

    override fun fetchDetailedForecast(regionQuery: String): Result<DetailedWeatherForecast> = runCatching {
        val clean = regionQuery.trim().ifBlank { "서울" }
        val coords = resolveRegionCoords(clean)
            ?: throw IllegalArgumentException("지역 '$clean'의 좌표를 찾을 수 없습니다.")

        val url = "https://api.open-meteo.com/v1/forecast?latitude=${coords.second}&longitude=${coords.third}" +
            "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
            "&hourly=temperature_2m,precipitation_probability,precipitation,weather_code,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=3"

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            requestMethod = "GET"
        }
        val body = try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }

        val root = JSONObject(body)
        val tz = root.optString("timezone", "Asia/Seoul")
        val current = root.getJSONObject("current")
        val curTemp = current.optDouble("temperature_2m", 0.0).roundToInt()
        val curCode = current.optInt("weather_code", 0)
        val curWind = current.optDouble("wind_speed_10m", 0.0)
        val curHum = if (current.has("relative_humidity_2m") && !current.isNull("relative_humidity_2m")) {
            current.optInt("relative_humidity_2m")
        } else null
        val observedAt = current.optString("time", "")

        val hourlyObj = root.getJSONObject("hourly")
        val hTimes = hourlyObj.getJSONArray("time")
        val hTemps = hourlyObj.getJSONArray("temperature_2m")
        val hProbs = hourlyObj.optJSONArray("precipitation_probability")
        val hPrecips = hourlyObj.optJSONArray("precipitation")
        val hCodes = hourlyObj.getJSONArray("weather_code")
        val hWinds = hourlyObj.optJSONArray("wind_speed_10m")

        val hourlyList = mutableListOf<HourlyWeatherPoint>()
        for (i in 0 until hTimes.length()) {
            val tStr = hTimes.optString(i, "")
            if (tStr.length < 13) continue
            val dateIso = tStr.substring(0, 10)
            val hour = tStr.substring(11, 13).toIntOrNull() ?: continue
            val code = hCodes.optInt(i, 0)
            val prob = if (hProbs != null && !hProbs.isNull(i)) hProbs.optInt(i) else null
            hourlyList.add(
                HourlyWeatherPoint(
                    dateIso = dateIso,
                    hour = hour,
                    tempC = hTemps.optDouble(i, 0.0).roundToInt(),
                    precipProbPct = prob,
                    precipMm = hPrecips?.optDouble(i, 0.0) ?: 0.0,
                    windKmh = hWinds?.optDouble(i, 0.0) ?: 0.0,
                    weatherCode = code,
                    conditionKr = wmoCodeToKorean(code)
                )
            )
        }

        val dailyObj = root.getJSONObject("daily")
        val dTimes = dailyObj.getJSONArray("time")
        val dMax = dailyObj.getJSONArray("temperature_2m_max")
        val dMin = dailyObj.getJSONArray("temperature_2m_min")
        val dCodes = dailyObj.getJSONArray("weather_code")
        val dProbs = dailyObj.optJSONArray("precipitation_probability_max")

        val dailyList = mutableListOf<DailyWeatherSummary>()
        for (i in 0 until dTimes.length()) {
            val code = dCodes.optInt(i, 0)
            val prob = if (dProbs != null && !dProbs.isNull(i)) dProbs.optInt(i) else null
            dailyList.add(
                DailyWeatherSummary(
                    dateIso = dTimes.optString(i, ""),
                    maxC = dMax.optDouble(i, 0.0).roundToInt(),
                    minC = dMin.optDouble(i, 0.0).roundToInt(),
                    maxPrecipProbPct = prob,
                    weatherCode = code,
                    conditionKr = wmoCodeToKorean(code)
                )
            )
        }

        DetailedWeatherForecast(
            regionName = coords.first,
            timezoneId = tz,
            observedAtIso = observedAt,
            currentTempC = curTemp,
            currentConditionKr = wmoCodeToKorean(curCode),
            currentWindKmh = curWind,
            currentHumidityPct = curHum,
            hourly = hourlyList,
            daily = dailyList
        )
    }

    private fun resolveRegionCoords(query: String): Triple<String, Double, Double>? {
        val cleaned = query.replace("시", "").replace("군", "").trim()
        KoreaCities.presets.firstOrNull {
            it.nameKr.equals(query, true) || it.nameKr.equals(cleaned, true) || it.code.equals(query, true)
        }?.let { return Triple(it.nameKr, it.lat, it.lon) }

        EXTRA_KOREA_CITIES[query]?.let { return it }
        EXTRA_KOREA_CITIES[cleaned]?.let { return it }

        // Fallback to Open-Meteo Korean geocoding API
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$enc&count=1&language=ko&format=json"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            val body = try {
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
            val arr = JSONObject(body).optJSONArray("results") ?: return null
            if (arr.length() == 0) return null
            val first = arr.getJSONObject(0)
            Triple(first.optString("name", query), first.getDouble("latitude"), first.getDouble("longitude"))
        }.getOrNull()
    }

    private fun wmoCodeToKorean(code: Int): String = when (code) {
        0 -> "맑음"
        1, 2 -> "대체로 맑음"
        3 -> "흐림"
        45, 48 -> "안개"
        51, 53, 55, 56, 57 -> "이슬비"
        61, 63, 65, 66, 67, 80, 81, 82 -> "비"
        71, 73, 75, 77, 85, 86 -> "눈"
        95, 96, 99 -> "뇌우"
        else -> "맑음"
    }
}

/**
 * Pure Kotlin `get_weather` tool engine (Live Search Spec Section 2 & 3):
 * - Region priority: explicit query -> active session follow-up region -> configured default region -> coarse location.
 * - Handles follow-up questions ("그럼 내일은?", "오후 3시쯤은?", "그 시간에 바람은?") using session memory.
 * - Distinguishes current observation vs future hourly forecast and never fabricates rain probabilities.
 */
class WeatherQueryEngine(
    private val dataSource: WeatherDataSource,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val kstZone: ZoneId = ZoneId.of("Asia/Seoul")
) {
    companion object {
        const val TOOL_NAME = "get_weather"
    }

    private var lastRegion: String? = null
    private var lastDateIso: String? = null
    private var lastPeriod: String? = null

    fun resetSessionMemory() {
        lastRegion = null
        lastDateIso = null
        lastPeriod = null
    }

    fun parseArgs(rawJson: String): WeatherQueryArgs {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: JSONObject()
        val loc = obj.optString("location", "").trim().takeIf { it.isNotEmpty() }
        val day = obj.optString("day", "").trim().takeIf { it.isNotEmpty() }
        val period = obj.optString("period", "").trim().lowercase().takeIf {
            it in setOf("now", "morning", "afternoon", "evening", "commute", "all")
        }
        val hour = if (obj.has("hour") && !obj.isNull("hour")) obj.optInt("hour", -1).takeIf { it in 0..23 } else null
        return WeatherQueryArgs(location = loc, day = day, period = period, targetHour = hour)
    }

    fun executeToolCall(args: WeatherQueryArgs, settings: VoiceSettings): WeatherToolResult {
        val explicitLoc = args.location?.trim()
        val askedCurrentLocation = explicitLoc != null && (
            explicitLoc.equals("current", true) ||
                explicitLoc.contains("여기") ||
                explicitLoc.contains("현재 위치") ||
                explicitLoc.contains("내 위치")
            )

        val defaultRegion = settings.defaultWeatherRegion.trim()
        val targetRegion: String = when {
            askedCurrentLocation -> {
                if (!dataSource.hasCoarseLocationPermission()) {
                    val fallbackMsg = if (defaultRegion.isNotBlank()) {
                        "현재 위치 권한이 꺼져 있어요. 설정한 지역(${defaultRegion})으로 확인할까요?"
                    } else {
                        "현재 위치 권한이 꺼져 있어요. 어느 지역 날씨를 확인해 드릴까요?"
                    }
                    return WeatherToolResult(
                        status = "location_permission_needed",
                        payloadJson = JSONObject()
                            .put("status", "location_permission_needed")
                            .put("message", fallbackMsg)
                            .toString()
                    )
                }
                dataSource.resolveCurrentCoarseCityName() ?: defaultRegion.ifBlank { "서울" }
            }
            !explicitLoc.isNullOrBlank() -> explicitLoc
            !lastRegion.isNullOrBlank() -> lastRegion!!
            dataSource.hasCoarseLocationPermission() -> dataSource.resolveCurrentCoarseCityName()
                ?: defaultRegion.ifBlank { "서울" }
            defaultRegion.isNotBlank() -> defaultRegion
            else -> {
                return WeatherToolResult(
                    status = "region_required",
                    payloadJson = JSONObject()
                        .put("status", "region_required")
                        .put("message", "어느 지역(시·군·구)의 날씨를 확인해 드릴까요?")
                        .toString()
                )
            }
        }

        val forecastResult = dataSource.fetchDetailedForecast(targetRegion)
        if (forecastResult.isFailure) {
            return WeatherToolResult(
                status = "weather_unavailable",
                payloadJson = JSONObject()
                    .put("status", "weather_unavailable")
                    .put("region", targetRegion)
                    .put("message", "지금 $targetRegion 최신 날씨 예보를 불러오지 못했어요.")
                    .toString()
            )
        }

        val forecast = forecastResult.getOrThrow()
        val targetZone = runCatching { ZoneId.of(forecast.timezoneId) }.getOrElse { kstZone }
        val localToday = Instant.ofEpochMilli(nowMillisProvider()).atZone(targetZone).toLocalDate()

        val targetDate: LocalDate = when (args.day?.lowercase()) {
            null -> {
                if (explicitLoc == null && lastDateIso != null && (args.period != null || args.targetHour != null)) {
                    runCatching { LocalDate.parse(lastDateIso) }.getOrElse { localToday }
                } else {
                    localToday
                }
            }
            "today", "오늘" -> localToday
            "tomorrow", "내일" -> localToday.plusDays(1)
            "day_after_tomorrow", "모레" -> localToday.plusDays(2)
            else -> runCatching { LocalDate.parse(args.day) }.getOrElse { localToday }
        }
        val targetDateIso = targetDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val effectivePeriod = args.period ?: if (args.targetHour == null && args.day == null) lastPeriod ?: "all" else "all"

        // Save follow-up context for the active session
        lastRegion = forecast.regionName
        lastDateIso = targetDateIso
        lastPeriod = effectivePeriod

        val dayHourly = forecast.hourly.filter { it.dateIso == targetDateIso }
        val filteredHours = when {
            args.targetHour != null -> dayHourly.filter { it.hour in (args.targetHour - 1)..(args.targetHour + 1) }
            effectivePeriod == "morning" -> dayHourly.filter { it.hour in 6..11 }
            effectivePeriod == "commute" -> dayHourly.filter { it.hour in 7..9 || it.hour in 17..19 }
            effectivePeriod == "afternoon" -> dayHourly.filter { it.hour in 12..17 }
            effectivePeriod == "evening" -> dayHourly.filter { it.hour in 18..23 }
            else -> dayHourly
        }

        val rainHours = filteredHours.filter {
            it.precipMm > 0.05 || (it.precipProbPct != null && it.precipProbPct >= 40) || it.weatherCode >= 51
        }
        val maxPrecipProb = filteredHours.mapNotNull { it.precipProbPct }.maxOrNull()
        val maxWindKmh = filteredHours.maxOfOrNull { it.windKmh } ?: forecast.currentWindKmh
        val minTemp = filteredHours.minOfOrNull { it.tempC }
        val maxTemp = filteredHours.maxOfOrNull { it.tempC }
        val daySummary = forecast.daily.firstOrNull { it.dateIso == targetDateIso }
        val umbrellaRecommended = rainHours.isNotEmpty() || (maxPrecipProb != null && maxPrecipProb >= 40)

        val rainHoursArr = JSONArray()
        rainHours.take(6).forEach { h ->
            val obj = JSONObject()
                .put("hour", "${h.hour}시")
                .put("condition", h.conditionKr)
                .put("temp_c", h.tempC)
                .put("precip_mm", (h.precipMm * 10).roundToInt() / 10.0)
                .put("wind_kmh", h.windKmh.roundToInt())
            if (h.precipProbPct != null) obj.put("precip_prob_pct", h.precipProbPct)
            rainHoursArr.put(obj)
        }

        val sampleHoursArr = JSONArray()
        filteredHours.filterIndexed { idx, _ -> idx % 2 == 0 || filteredHours.size <= 4 }.take(6).forEach { h ->
            val obj = JSONObject()
                .put("hour", "${h.hour}시")
                .put("temp_c", h.tempC)
                .put("condition", h.conditionKr)
                .put("wind_kmh", h.windKmh.roundToInt())
            if (h.precipProbPct != null) obj.put("precip_prob_pct", h.precipProbPct)
            sampleHoursArr.put(obj)
        }

        val root = JSONObject()
            .put("status", "ok")
            .put("region", forecast.regionName)
            .put("timezone", forecast.timezoneId)
            .put("observed_at", forecast.observedAtIso)
            .put("forecast_date", targetDateIso)
            .put("period", effectivePeriod)
            .put(
                "current_observation",
                JSONObject()
                    .put("temp_c", forecast.currentTempC)
                    .put("condition", forecast.currentConditionKr)
                    .put("wind_kmh", forecast.currentWindKmh.roundToInt())
                    .apply { if (forecast.currentHumidityPct != null) put("humidity_pct", forecast.currentHumidityPct) }
            )
            .put("umbrella_recommended", umbrellaRecommended)
            .put("max_wind_kmh", maxWindKmh.roundToInt())
            .put("rain_hours", rainHoursArr)
            .put("hourly_forecast", sampleHoursArr)
            .put("source", forecast.sourceLabel)
            .put("safety_note", "현장 안전 여부는 단정하지 말고 기온·강수·바람 시간대만 객관적으로 안내하세요.")

        if (maxPrecipProb != null) root.put("max_precip_prob_pct", maxPrecipProb)
        if (minTemp != null && maxTemp != null) {
            root.put("period_temp_range_c", "${minTemp}~${maxTemp}")
        }
        if (daySummary != null) {
            root.put("daily_min_c", daySummary.minC).put("daily_max_c", daySummary.maxC)
        }

        val periodKr = when (effectivePeriod) {
            "morning" -> "오전"
            "afternoon" -> "오후"
            "evening" -> "저녁"
            "commute" -> "출퇴근"
            else -> "종일"
        }
        val obsDisplay = forecast.observedAtIso.replace("T", " ").take(16)
        val grounding = VoiceGroundingInfo(
            headerLabel = "${forecast.regionName} · $targetDateIso $periodKr 예보",
            timestampLabel = if (obsDisplay.isNotBlank()) "기준 시각: $obsDisplay (${forecast.timezoneId})" else "기준 시각: 실시간",
            sources = listOf(
                VoiceCitationSource(
                    title = forecast.sourceLabel,
                    url = forecast.sourceUrl,
                    subtitle = "${forecast.regionName} 현재 ${forecast.currentTempC}°C ${forecast.currentConditionKr}"
                )
            )
        )

        return WeatherToolResult(
            status = "ok",
            payloadJson = root.toString(),
            grounding = grounding
        )
    }
}
