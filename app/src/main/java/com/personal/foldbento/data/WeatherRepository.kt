package com.personal.foldbento.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

data class WeatherSnapshot(
    val cityName: String = "서울",
    val tempC: Int = 4,
    val highC: Int = 7,
    val lowC: Int = -2,
    val weatherCode: Int = 0,
    val conditionKr: String = "맑음",
    val conditionTech: String = "CLEAR",
    val loaded: Boolean = false,
    val windKmh: Float = 6f,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val elevation: Float = 0f,
    /** Seconds between the clock there and UTC; null while unknown. */
    val utcOffsetSec: Int? = null,
    /** Today's sunrise and sunset there, in hours. */
    val sunrise: Float = 6.5f,
    val sunset: Float = 18.5f,
    /** From midnight today, there. Empty while unknown. */
    val hours: List<HourWeather> = emptyList()
)

data class HourWeather(val tempC: Float, val code: Int, val windKmh: Float, val snowCm: Float)

/** A place found by name. */
data class FoundPlace(val name: String, val area: String, val lat: Double, val lon: Double)

data class CityPreset(
    val nameKr: String,
    val code: String,
    val lat: Double,
    val lon: Double
)

object KoreaCities {
    val presets = listOf(
        CityPreset("서울", "SEOUL", 37.5665, 126.9780),
        CityPreset("인천", "INCHEON", 37.4563, 126.7052),
        CityPreset("수원", "SUWON", 37.2636, 127.0286),
        CityPreset("성남", "SEONGNAM", 37.4200, 127.1267),
        CityPreset("부산", "BUSAN", 35.1796, 129.0756),
        CityPreset("대구", "DAEGU", 35.8714, 128.6014),
        CityPreset("대전", "DAEJEON", 36.3504, 127.3845),
        CityPreset("광주", "GWANGJU", 35.1595, 126.8526),
        CityPreset("제주", "JEJU", 33.4996, 126.5312)
    )
}

class WeatherRepository {

    companion object {
        const val CURRENT_LOCATION_KEY = "__CURRENT_LOCATION__"
        fun mapWeatherCode(code: Int): Pair<String, String> = when (code) {
            0 -> "맑음" to "CLEAR"
            1, 2 -> "대체로 맑음" to "PARTLY"
            3 -> "흐림" to "CLOUDY"
            45, 48 -> "안개" to "FOG"
            51, 53, 55, 56, 57 -> "이슬비" to "DRIZZLE"
            61, 63, 65, 66, 67, 80, 81, 82 -> "비" to "RAIN"
            71, 73, 75, 77, 85, 86 -> "눈" to "SNOW"
            95, 96, 99 -> "뇌우" to "STORM"
            else -> "맑음" to "CLEAR"
        }

        fun conditionOf(code: Int): String = mapWeatherCode(code).first
    }

    private val cache = ConcurrentHashMap<String, Pair<Long, WeatherSnapshot>>()

    fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun fetchWeatherForCurrentLocation(
        context: Context,
        forceRefresh: Boolean = false
    ): WeatherSnapshot = withContext(Dispatchers.IO) {
        val cached = cache[CURRENT_LOCATION_KEY]
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached != null && now - cached.first < 10 * 60 * 1000L) {
            return@withContext cached.second
        }
        if (!hasLocationPermission(context)) {
            return@withContext cached?.second ?: WeatherSnapshot(cityName = "현재 위치", loaded = false)
        }

        val location = resolveCoarseLocation(context)
        if (location == null) {
            return@withContext cached?.second ?: WeatherSnapshot(cityName = "위치 확인중", loaded = false)
        }

        val locality = reverseGeocodeKoreanName(context, location.latitude, location.longitude) ?: "현재 위치"
        val snap = fetchForecastByCoords(
            displayName = locality,
            lat = location.latitude,
            lon = location.longitude,
            fallback = cached?.second
        )
        if (snap.loaded) {
            cache[CURRENT_LOCATION_KEY] = now to snap
        }
        snap
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveCoarseLocation(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        val bestLast = providers
            .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }

        // If last known location is fresh (< 15 min), return immediately without waking radios!
        if (bestLast != null && (System.currentTimeMillis() - bestLast.time) < 15 * 60 * 1000L) {
            return bestLast
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProviders = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
                if (runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                    add(LocationManager.NETWORK_PROVIDER)
                }
            }
            for (provider in activeProviders) {
                val fresh = withTimeoutOrNull(6000L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        runCatching {
                            lm.getCurrentLocation(
                                provider,
                                signal,
                                context.mainExecutor
                            ) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (fresh != null) return fresh
            }
        }
        return bestLast
    }

    private suspend fun reverseGeocodeKoreanName(context: Context, lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.KOREA)
        val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(3500L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(lat, lon, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
        } ?: return null

        val raw = listOfNotNull(
            addr.subLocality?.takeIf { it.isNotBlank() },
            addr.locality?.takeIf { it.isNotBlank() },
            addr.subAdminArea?.takeIf { it.isNotBlank() },
            addr.adminArea?.takeIf { it.isNotBlank() }
        ).firstOrNull() ?: return null

        return raw
            .replace("특별시", "")
            .replace("광역시", "")
            .replace("특별자치시", "")
            .replace("특별자치도", "")
            .trim()
            .take(8)
            .ifBlank { "현재 위치" }
    }

    suspend fun fetchWeather(cityQuery: String): WeatherSnapshot = withContext(Dispatchers.IO) {
        val clean = cityQuery.trim().ifBlank { "서울" }
        val cached = cache[clean]
        val now = System.currentTimeMillis()
        if (cached != null && now - cached.first < 15 * 60 * 1000L) {
            return@withContext cached.second
        }

        val preset = KoreaCities.presets.firstOrNull {
            it.nameKr.equals(clean, ignoreCase = true) || it.code.equals(clean, ignoreCase = true)
        }

        // "name@lat,lon": a place picked from a search, where the name alone may mean several.
        val spot = clean.substringAfter('@', "").split(',').mapNotNull { it.toDoubleOrNull() }
        val coords = if (spot.size == 2) {
            Triple(clean.substringBefore('@'), spot[0], spot[1])
        } else if (preset != null) {
            Triple(preset.nameKr, preset.lat, preset.lon)
        } else {
            geocodeCity(clean) ?: Triple("서울", 37.5665, 126.9780)
        }

        val result = fetchForecastByCoords(
            displayName = coords.first,
            lat = coords.second,
            lon = coords.third,
            fallback = cached?.second
        )

        if (result.loaded) {
            cache[clean] = now to result
        }
        result
    }

    private fun fetchForecastByCoords(
        displayName: String,
        lat: Double,
        lon: Double,
        fallback: WeatherSnapshot?
    ): WeatherSnapshot {
        return runCatching {
            val apiUrl =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,weather_code,wind_speed_10m&hourly=temperature_2m,weather_code,wind_speed_10m,snow_depth" +
                    "&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset&timezone=auto&forecast_days=2"
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
            }
            val body = try {
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }

            parseForecast(body, displayName, lat, lon)
        }.getOrElse {
            fallback ?: WeatherSnapshot(cityName = displayName, loaded = false)
        }
    }

    internal fun parseForecast(body: String, displayName: String, lat: Double, lon: Double): WeatherSnapshot {
            val root = JSONObject(body)
            val current = root.getJSONObject("current")
            val daily = root.getJSONObject("daily")
            val temp = Math.round(current.getDouble("temperature_2m")).toInt()
            val code = current.optInt("weather_code", 0)
            val maxArr = daily.getJSONArray("temperature_2m_max")
            val minArr = daily.getJSONArray("temperature_2m_min")
            val high = Math.round(maxArr.getDouble(0)).toInt()
            val low = Math.round(minArr.getDouble(0)).toInt()
            val (kr, tech) = mapWeatherCode(code)

            fun hourOf(key: String, other: Float) = daily.optJSONArray(key)?.optString(0)?.substringAfter('T', "")?.split(':')
                ?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size >= 2 }?.let { it[0] + it[1] / 60f } ?: other
            val hourly = root.optJSONObject("hourly")
            val temps = hourly?.optJSONArray("temperature_2m")
            fun number(key: String, i: Int) = hourly?.optJSONArray(key)?.optDouble(i, 0.0)?.takeIf { it.isFinite() }?.toFloat() ?: 0f
            val hours = (0 until (temps?.length() ?: 0)).map { i ->
                // Snow lies in metres there.
                HourWeather(number("temperature_2m", i), number("weather_code", i).toInt(), number("wind_speed_10m", i), number("snow_depth", i) * 100)
            }

            return WeatherSnapshot(
                windKmh = current.optDouble("wind_speed_10m", 6.0).toFloat(),
                lat = lat, lon = lon,
                elevation = root.optDouble("elevation", 0.0).takeIf { it.isFinite() }?.toFloat() ?: 0f,
                utcOffsetSec = if (root.has("utc_offset_seconds")) root.getInt("utc_offset_seconds") else null,
                sunrise = hourOf("sunrise", 6.5f), sunset = hourOf("sunset", 18.5f), hours = hours,
                cityName = displayName,
                tempC = temp,
                highC = high,
                lowC = low,
                weatherCode = code,
                conditionKr = kr,
                conditionTech = tech,
                loaded = true
            )
    }

    /** Places with that name, best first. Empty when none is found; an [java.io.IOException] when offline. */
    suspend fun searchPlaces(query: String): List<FoundPlace> = withContext(Dispatchers.IO) {
        val conn = (URL("https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(query.trim(), "UTF-8")}&count=6&language=ko&format=json").openConnection() as HttpURLConnection)
            .apply { connectTimeout = 5000; readTimeout = 5000 }
        val body = try { conn.inputStream.bufferedReader().use { it.readText() } } finally { conn.disconnect() }
        val found = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
        (0 until found.length()).map { found.getJSONObject(it) }.map {
            FoundPlace(it.optString("name"), listOf(it.optString("country"), it.optString("admin1")).filter(String::isNotBlank).distinct().joinToString(" "), it.getDouble("latitude"), it.getDouble("longitude"))
        }.distinctBy { it.name to it.area }
    }

    private fun geocodeCity(query: String): Triple<String, Double, Double>? {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=ko&format=json"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            val body = try {
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
            val results = JSONObject(body).optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            val first = results.getJSONObject(0)
            Triple(first.optString("name", query), first.getDouble("latitude"), first.getDouble("longitude"))
        }.getOrNull()
    }

    fun detectDefaultWeatherPackage(installedPackages: Set<String>): String {
        val candidates = listOf(
            "com.sec.android.daemonapp",
            "com.samsung.android.weather",
            "com.naver.android.weather",
            "com.nhn.android.search",
            "com.accuweather.android",
            "com.weather.Weather",
            "com.kweather.weather"
        )
        return candidates.firstOrNull { it in installedPackages } ?: ""
    }
}
