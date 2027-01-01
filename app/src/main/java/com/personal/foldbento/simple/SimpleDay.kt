package com.personal.foldbento.simple

import com.personal.foldbento.data.WeatherSnapshot
import com.personal.foldbento.model.CalendarEventItem
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** A calendar entry in local time. */
internal data class SimpleEvent(
    val id: Long,
    val title: String,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val allDay: Boolean,
    val place: String
)

/** What the three simple screens show about the schedule. */
internal data class SimpleSchedule(
    /** Today's entries that are not over: all-day ones first, then by start time. */
    val today: List<SimpleEvent>,
    /** The next later day that has entries, within the loaded range. */
    val laterDate: LocalDate?,
    val later: List<SimpleEvent>
) {
    fun ongoing(now: LocalDateTime): SimpleEvent? = today.firstOrNull { !it.allDay && !it.start.isAfter(now) }
    fun next(now: LocalDateTime): SimpleEvent? = today.firstOrNull { !it.allDay && it.start.isAfter(now) }
}

internal fun simpleSchedule(
    byDate: Map<LocalDate, List<CalendarEventItem>>,
    now: LocalDateTime,
    zone: ZoneId = ZoneId.systemDefault()
): SimpleSchedule {
    fun on(date: LocalDate) = byDate[date].orEmpty().map {
        SimpleEvent(
            it.id, it.title.trim().ifBlank { "제목 없는 일정" },
            LocalDateTime.ofInstant(Instant.ofEpochMilli(it.startMillis), zone),
            LocalDateTime.ofInstant(Instant.ofEpochMilli(it.endMillis), zone),
            it.allDay, it.location.trim()
        )
    }.sortedWith(compareBy<SimpleEvent> { !it.allDay }.thenBy { it.start })

    val day = now.toLocalDate()
    val laterDate = byDate.filter { it.key.isAfter(day) && it.value.isNotEmpty() }.keys.minOrNull()
    return SimpleSchedule(
        today = on(day).filter { it.allDay || it.end.isAfter(now) },
        laterDate = laterDate,
        later = laterDate?.let(::on).orEmpty()
    )
}

private val COUNT = listOf("", "한", "두", "세", "네", "다섯", "여섯", "일곱", "여덟", "아홉", "열")

internal fun remainingLine(schedule: SimpleSchedule): String = when (val n = schedule.today.size) {
    0 -> "오늘 남은 일정이 없어요"
    in 1..10 -> "오늘 남은 일정 ${COUNT[n]} 개"
    else -> "오늘 남은 일정 ${n}개"
}

internal fun dateLine(date: LocalDate): String =
    "${date.monthValue}월 ${date.dayOfMonth}일 ${date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.KOREAN)}"

internal fun clockText(time: LocalDateTime): String = "%d:%02d".format(time.hour, time.minute)

internal fun durationLine(event: SimpleEvent): String {
    if (event.allDay) return "종일"
    val minutes = Duration.between(event.start, event.end).toMinutes().coerceAtLeast(0)
    val h = minutes / 60
    val m = minutes % 60
    return when {
        minutes == 0L -> clockText(event.start)
        h == 0L -> "${m}분"
        m == 0L -> "${h}시간"
        else -> "${h}시간 ${m}분"
    }
}

/** True/false when the last sound is known (Hangul syllable or digit), null for other scripts. */
private fun endsWithConsonant(word: String): Boolean? {
    val c = word.trimEnd().lastOrNull() ?: return null
    return when (c) {
        in '가'..'힣' -> (c - '가') % 28 != 0
        '0', '1', '3', '6', '7', '8' -> true
        '2', '4', '5', '9' -> false
        else -> null
    }
}

private fun shorten(title: String, max: Int = 26): String =
    if (title.length <= max) title else title.take(max - 1).trimEnd() + "…"

/** "회의가 있어요." with the right particle; unknown endings get a neutral noun instead of "이(가)". */
private fun hasEvent(title: String): String {
    val t = shorten(title)
    return when (endsWithConsonant(t)) {
        true -> "${t}이\u00A0있어요."
        false -> "${t}가\u00A0있어요."
        null -> "$t 일정이\u00A0있어요."
    }
}

private fun spokenTime(t: LocalDateTime): String {
    val half = if (t.hour < 12) "오전" else "오후"
    val h = if (t.hour % 12 == 0) 12 else t.hour % 12
    return if (t.minute == 0) "$half ${h}시" else "$half ${h}시 ${t.minute}분"
}

internal fun weatherSentence(w: WeatherSnapshot?): String? {
    if (w == null || !w.loaded) return null
    val sky = when (w.conditionKr) {
        "대체로 맑음" -> "대체로 맑고"
        "흐림" -> "흐리고"
        "안개" -> "안개가 끼고"
        "이슬비" -> "이슬비가 오고"
        "비" -> "비가 오고"
        "눈" -> "눈이 오고"
        "뇌우" -> "천둥 비가 오고"
        else -> "맑고"
    }
    val city = w.cityName.trim()
    val place = when {
        city.isEmpty() || city == "현재 위치" -> "지금 여기는"
        endsWithConsonant(city) == true -> "${city}은"
        endsWithConsonant(city) == false -> "${city}는"
        else -> "$city 날씨는"
    }
    val degrees = if (w.tempC < 0) "영하\u00A0${-w.tempC}도" else "${w.tempC}도"
    return "$place $sky ${degrees}예요."
}

internal fun scheduleSentence(schedule: SimpleSchedule, now: LocalDateTime): String {
    val next = schedule.next(now)
    if (next != null) {
        // Count from the minute on the clock, so "36분 뒤" always matches the time shown below it.
        val minutes = Duration.between(now.withSecond(0).withNano(0), next.start).toMinutes()
        val whenText = when {
            minutes < 1 -> "곧"
            minutes <= 60 -> "${minutes}분 뒤에"
            else -> "${spokenTime(next.start)}에"
        }
        return "$whenText\n${hasEvent(next.title)}"
    }
    schedule.ongoing(now)?.let { return "지금은 ${shorten(it.title)} 시간이에요." }
    schedule.today.firstOrNull { it.allDay }?.let { return "오늘은 종일 ${hasEvent(it.title)}" }
    val later = schedule.later.firstOrNull()
    if (later != null && schedule.laterDate == now.toLocalDate().plusDays(1)) {
        val at = if (later.allDay) "내일은" else "내일 ${spokenTime(later.start)}에"
        return "오늘 일정은 없어요. $at ${hasEvent(later.title)}"
    }
    return "오늘 남은 일정은 없어요."
}

/** Word joiners keep a Korean word on one line; Android otherwise breaks between any two syllables. */
internal fun keepWords(text: String): String = buildString {
    text.forEachIndexed { i, c ->
        append(c)
        val n = text.getOrNull(i + 1)
        if (n != null && !c.isWhitespace() && !n.isWhitespace()) append('\u2060')
    }
}
