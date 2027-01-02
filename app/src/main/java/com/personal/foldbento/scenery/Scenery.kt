package com.personal.foldbento.scenery

import com.personal.foldbento.data.HourWeather
import com.personal.foldbento.data.WeatherSnapshot
import java.util.Calendar
import java.util.TimeZone

/** The little places. [asset] is a mesh built by tools/diorama. */
enum class Scenery(val label: String, val asset: String) {
    AUTO("지역에 맞게", ""),
    SEOUL("서울", "seoul"),
    BUSAN("부산", "busan"),
    JEJU("제주", "jeju"),
    HANOK("한옥마을", "hanok"),
    CITY("도시", "city"),
    COAST("바닷가", "coast"),
    MOUNTAIN("산골", "mountain")
}

private val HANOK_TOWNS = listOf("전주", "경주", "안동", "공주", "부여", "수원", "남원", "나주", "강진", "영주", "순천")
private val COAST_TOWNS = listOf(
    "인천", "강릉", "속초", "양양", "동해", "삼척", "울진", "영덕", "포항", "울산", "통영", "거제", "남해", "여수", "완도",
    "진도", "목포", "군산", "태안", "보령", "울릉", "고성", "나폴리", "산토리니", "니스", "시드니", "오키나와", "나하", "호놀룰루", "리스본"
)
private val MOUNTAIN_TOWNS = listOf(
    "평창", "태백", "정선", "인제", "홍천", "무주", "구례", "장수", "봉화", "청송", "체르마트", "인터라켄", "그린델발트", "삿포로", "카트만두"
)

/** The place that suits a town: by name first, then by how high it lies. */
fun sceneryFor(town: String, elevation: Float = 0f): Scenery {
    fun one(names: List<String>) = names.any { town.contains(it) }
    return when {
        // 광주광역시 is not 전주, 해운대 is not in the list of towns: districts of the big three come first.
        town.contains("서울") || Regex("(강남|서초|송파|마포|종로|용산|성북|은평|영등포|노원|관악|동작|강동|강북|도봉|중랑|성동|광진|구로|금천|양천|서대문|동대문)구").containsMatchIn(town) -> Scenery.SEOUL
        town.contains("부산") || town.contains("해운대") || town.contains("수영구") -> Scenery.BUSAN
        town.contains("제주") || town.contains("서귀포") -> Scenery.JEJU
        one(HANOK_TOWNS) -> Scenery.HANOK
        one(MOUNTAIN_TOWNS) -> Scenery.MOUNTAIN
        one(COAST_TOWNS) -> Scenery.COAST
        elevation >= 500f -> Scenery.MOUNTAIN
        else -> Scenery.CITY
    }
}

fun Scenery.orFor(town: String, elevation: Float): Scenery = if (this == Scenery.AUTO) sceneryFor(town, elevation) else this

/** The wall clock of the place. */
fun placeClock(nowMs: Long, utcOffsetSec: Int?): Calendar {
    val zone = utcOffsetSec?.let { java.util.SimpleTimeZone(it * 1000, "place") } ?: TimeZone.getDefault()
    return Calendar.getInstance(zone).apply { timeInMillis = nowMs }
}

fun Calendar.hourOfDay(): Float = get(Calendar.HOUR_OF_DAY) + get(Calendar.MINUTE) / 60f

/** What the weather is at [hour] today. Null [hour] means now, which is measured rather than forecast. */
fun WeatherSnapshot.at(hour: Float?, clockHour: Float): HourWeather {
    val h = (hour ?: clockHour).coerceIn(0f, 24f)
    val i = h.toInt()
    val a = hours.getOrNull(i)
    if (hour == null || a == null) return HourWeather(tempC.toFloat(), weatherCode, windKmh, a?.snowCm ?: 0f)
    val b = hours.getOrNull(i + 1) ?: a
    val f = h - i
    return HourWeather(a.tempC + (b.tempC - a.tempC) * f, a.code, a.windKmh + (b.windKmh - a.windKmh) * f, a.snowCm)
}

fun isWet(code: Int): Boolean = code in 51..99

/** A half-width card is never so tall that the place drowns in sky. */
fun sceneryHeightDp(heightDp: Int, compact: Boolean): Int = heightDp.coerceIn(if (compact) 170 else 240, if (compact) 250 else 520)
