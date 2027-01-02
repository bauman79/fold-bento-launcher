package com.personal.foldbento.voice

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Korean public holidays, substitute holidays, long breaks and lunar dates, all worked out on the phone.
 * Temporary holidays are announced by the government and cannot be known here; every answer about holidays says so.
 */
object KoreanCalendar {
    const val TOOL_NAME = "get_korean_calendar"
    const val TOOL_DESCRIPTION = "한국 공휴일·대체공휴일·연휴와 음력 날짜를 계산한다. 설날·추석·부처님오신날 날짜, 다음 쉬는 날, 음력 생일의 양력 날짜도 여기서 확인한다."

    /** Holidays with the 2026 rules (Labor Day and Constitution Day included) up to where the lunar table ends. */
    val YEARS = 2026..2049

    data class Holiday(val date: LocalDate, val name: String)
    data class Break(val from: LocalDate, val to: LocalDate, val names: List<String>) {
        val days: Int get() = (ChronoUnit.DAYS.between(from, to) + 1).toInt()
    }
    data class Lunar(val year: Int, val month: Int, val day: Int, val leap: Boolean) {
        override fun toString() = "음력 ${if (leap) "윤" else ""}${month}월 ${day}일"
    }

    // ===== Lunar dates =====

    /** Lunar year : 1 for each 30-day month, 0 for 29 : the month that is repeated as a leap month (0 = none). KASI data. */
    private const val MONTHS = "2025:1010010101110:6,2026:101001010111:0,2027:010100100111:0,2028:0110100100110:5," +
        "2029:110110010011:0,2030:010110101010:0,2031:1010101101010:3,2032:100101101101:0," +
        "2033:0100101011101:11,2034:010010101110:0,2035:101001001101:0,2036:1101001001101:6," +
        "2037:110100100101:0,2038:110101010010:0,2039:1101101010100:5,2040:101101101010:0," +
        "2041:100101101101:0,2042:0100101011011:2,2043:010010011011:0,2044:1010010010111:7," +
        "2045:101001001011:0,2046:101100100101:0,2047:1011010100101:5,2048:011011010100:0," +
        "2049:101011011010:0"
    private val FIRST_DAY = LocalDate.of(2025, 1, 29)

    private class Month(val year: Int, val month: Int, val leap: Boolean, val start: LocalDate, val length: Int)

    private val months: List<Month> by lazy {
        var start = FIRST_DAY
        MONTHS.split(",").flatMap { row ->
            val (year, lengths, repeated) = row.split(":")
            var month = 0
            var wasRepeated = false
            lengths.map { c ->
                val leap = month > 0 && month == repeated.toInt() && !wasRepeated
                if (leap) wasRepeated = true else month++
                Month(year.toInt(), month, leap, start, if (c == '1') 30 else 29).also { start = start.plusDays(it.length.toLong()) }
            }
        }
    }

    fun lunarOf(date: LocalDate): Lunar? {
        val m = months.lastOrNull { !it.start.isAfter(date) } ?: return null
        val day = ChronoUnit.DAYS.between(m.start, date).toInt() + 1
        return if (day <= m.length) Lunar(m.year, m.month, day, m.leap) else null
    }

    fun solarOf(year: Int, month: Int, day: Int, leap: Boolean = false): LocalDate? =
        months.firstOrNull { it.year == year && it.month == month && it.leap == leap && day in 1..it.length }?.start?.plusDays(day - 1L)

    // ===== Holidays =====

    private enum class Kind { NO_SUBSTITUTE, NATIONAL, FEAST }

    /** Dates fixed by the election law; later ones are added when they are certain. */
    private val ELECTIONS = mapOf(LocalDate.of(2026, 6, 3) to "지방선거일", LocalDate.of(2028, 4, 12) to "국회의원 선거일")

    private val cache = HashMap<Int, List<Holiday>>()

    fun holidays(year: Int): List<Holiday> = synchronized(cache) { cache.getOrPut(year) { if (year in YEARS) work(year) else emptyList() } }

    private fun work(year: Int): List<Holiday> {
        class Day(val date: LocalDate, val name: String, val kind: Kind)
        fun day(m: Int, d: Int, name: String, kind: Kind = Kind.NATIONAL) = Day(LocalDate.of(year, m, d), name, kind)
        fun feast(name: String, d: LocalDate) = listOf(
            Day(d.minusDays(1), "$name 연휴", Kind.FEAST), Day(d, name, Kind.FEAST), Day(d.plusDays(1), "$name 연휴", Kind.FEAST)
        )
        val days = (
            listOf(
                day(1, 1, "신정", Kind.NO_SUBSTITUTE), day(3, 1, "삼일절"), day(5, 1, "노동절"), day(5, 5, "어린이날"),
                day(6, 6, "현충일", Kind.NO_SUBSTITUTE), day(7, 17, "제헌절"), day(8, 15, "광복절"), day(10, 3, "개천절"),
                day(10, 9, "한글날"), day(12, 25, "성탄절"), Day(checkNotNull(solarOf(year, 4, 8)), "부처님오신날", Kind.NATIONAL)
            ) + feast("설날", checkNotNull(solarOf(year, 1, 1))) + feast("추석", checkNotNull(solarOf(year, 8, 15))) +
                ELECTIONS.filterKeys { it.year == year }.map { Day(it.key, it.value, Kind.NO_SUBSTITUTE) }
            ).sortedBy { it.date }
        val taken = days.map { it.date }.toMutableSet()
        val extra = mutableListOf<Holiday>()
        days.groupBy { it.date }.forEach { (date, same) ->
            val weekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
            val cause = same.firstOrNull {
                when {
                    it.kind == Kind.NO_SUBSTITUTE -> false
                    weekend -> it.kind == Kind.NATIONAL || date.dayOfWeek == DayOfWeek.SUNDAY
                    else -> same.size > 1
                }
            } ?: return@forEach
            val day = generateSequence(date.plusDays(1)) { it.plusDays(1) }
                .first { it !in taken && it.dayOfWeek != DayOfWeek.SATURDAY && it.dayOfWeek != DayOfWeek.SUNDAY }
            taken += day
            extra += Holiday(day, "${cause.name.removeSuffix(" 연휴")} 대체공휴일")
        }
        return (days.map { Holiday(it.date, it.name) } + extra).sortedBy { it.date }
    }

    fun upcoming(from: LocalDate, months: Long = 12): List<Holiday> =
        (from.year..from.year + 1).flatMap { holidays(it) }.filter { !it.date.isBefore(from) && it.date.isBefore(from.plusMonths(months)) }

    private fun off(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY || holidays(d.year).any { it.date == d }

    /** Three days off or more in a row, weekends included. One that has already begun counts from its first day. */
    fun breaks(from: LocalDate, months: Long = 12): List<Break> =
        upcoming(from, months).map { h ->
            val start = generateSequence(h.date) { it.minusDays(1) }.takeWhile(::off).last()
            val end = generateSequence(h.date) { it.plusDays(1) }.takeWhile(::off).last()
            start to end
        }.distinct().map { (a, b) ->
            Break(a, b, holidays(a.year).plus(if (b.year != a.year) holidays(b.year) else emptyList()).filter { it.date in a..b }.map { it.name.removeSuffix(" 연휴") }.distinct())
        }.filter { it.days >= 3 }

    // ===== Words =====

    private val FULL = DateTimeFormatter.ofPattern("yyyy년 M월 d일 EEEE", Locale.KOREAN)
    private val SHORT = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)
    private fun words(d: LocalDate, today: LocalDate) = d.format(if (d.year == today.year) SHORT else FULL)
    private fun span(b: Break, today: LocalDate) = "${words(b.from, today)}부터 ${words(b.to, today)}까지 ${b.days}일"

    fun parametersJson(): JSONObject {
        fun p(type: String, d: String) = JSONObject().put("type", type).put("description", d)
        return JSONObject().put("type", "object").put(
            "properties",
            JSONObject()
                .put("action", p("string", "holidays(공휴일과 연휴 목록), date(어떤 날의 요일·음력·공휴일 여부), lunar_to_solar(음력을 양력으로)").put("enum", JSONArray(listOf("holidays", "date", "lunar_to_solar"))))
                .put("year", p("integer", "holidays나 lunar_to_solar에서 사용자가 해를 말했을 때만 넣는다. 없으면 오늘부터 앞으로를 본다."))
                .put("date", p("string", "action이 date일 때 양력 날짜 YYYY-MM-DD. 없으면 오늘"))
                .put("month", p("integer", "lunar_to_solar의 음력 월"))
                .put("day", p("integer", "lunar_to_solar의 음력 일"))
                .put("leap_month", p("boolean", "윤달이라고 말했을 때만 true"))
        ).put("required", JSONArray(listOf("action")))
    }

    private const val TEMPORARY = "정부가 따로 정하는 임시공휴일은 들어 있지 않다."
    private fun problem(status: String, message: String) = JSONObject().put("status", status).put("message", message).toString()

    fun execute(argumentsJson: String, today: LocalDate): String {
        val a = runCatching { JSONObject(argumentsJson) }.getOrNull() ?: JSONObject()
        val year = a.optInt("year", 0)
        if (year != 0 && year !in YEARS) return problem("out_of_range", "${YEARS.first}년부터 ${YEARS.last}년까지만 계산할 수 있다. 짐작해서 말하지 않는다.")
        return when (a.optString("action")) {
            "date" -> {
                val d = a.optString("date").trim().let { if (it.isEmpty() || it == "null") today else runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?: return problem("bad_date", "날짜를 알아듣지 못했다. 다시 묻는다.")
                val names = holidays(d.year).filter { it.date == d }.map { it.name }
                JSONObject().put("status", "ok").put("date", d.format(FULL)).put("days_from_today", ChronoUnit.DAYS.between(today, d))
                    .put("lunar", lunarOf(d)?.toString() ?: "계산할 수 없음")
                    .apply { if (d.year in YEARS) put("holiday", names.joinToString().ifEmpty { "공휴일 아님" }).put("note", TEMPORARY) }.toString()
            }
            "lunar_to_solar" -> {
                val m = a.optInt("month", 0)
                val d = a.optInt("day", 0)
                val leap = a.optBoolean("leap_month", false)
                val found = if (year != 0) solarOf(year, m, d, leap)
                else (today.year - 1..today.year + 1).firstNotNullOfOrNull { y -> solarOf(y, m, d, leap)?.takeUnless { it.isBefore(today) } }
                found ?: return problem("no_such_day", "그해에는 그 음력 날짜가 없거나 계산할 수 없다. 짐작해서 말하지 않는다.")
                JSONObject().put("status", "ok").put("lunar", Lunar(0, m, d, leap).toString()).put("solar", found.format(FULL))
                    .put("days_from_today", ChronoUnit.DAYS.between(today, found)).toString()
            }
            else -> {
                val from = if (year == 0) today else LocalDate.of(year, 1, 1)
                JSONObject().put("status", "ok").put("today", today.format(FULL))
                    .put("holidays", JSONArray(upcoming(from).map { "${it.date.format(FULL)} ${it.name}" }))
                    .put("long_breaks", JSONArray(breaks(from).map { "${it.from.format(FULL)}부터 ${it.to.format(SHORT)}까지 ${it.days}일 (${it.names.joinToString()})" }))
                    .put("note", TEMPORARY + if (from.year >= 2029) " 2030년 이후의 선거일도 들어 있지 않다." else "").toString()
            }
        }
    }

    private val NAMED = mapOf(
        "설날" to "설날", "추석" to "추석", "한가위" to "추석", "부처님오신날" to "부처님오신날", "석가탄신일" to "부처님오신날", "어린이날" to "어린이날",
        "노동절" to "노동절", "제헌절" to "제헌절", "광복절" to "광복절", "개천절" to "개천절", "한글날" to "한글날", "현충일" to "현충일", "삼일절" to "삼일절",
        "크리스마스" to "성탄절", "성탄절" to "성탄절"
    )
    private val WHEN = Regex("언제|며칠|몇일|몇월|무슨요일")

    /** Whether the last syllable ends in a consonant, which decides the particle. */
    private fun final(word: String) = (word.last() - '가') % 28 != 0

    /** The on-device AI cannot call tools, so plain questions are answered directly. Null when it is about something else. */
    fun localAnswer(utterance: String, today: LocalDate, casual: Boolean): String? {
        val u = utterance.replace(Regex("[\\s?!.,~]"), "")
        fun ends(word: String) = word + when { final(word) -> if (casual) "이야." else "이에요."; casual -> "야."; else -> "예요." }
        if (Regex("오늘(은|이)?음력(으로)?(은|이)?(언제|며칠|몇일|몇월).*").matches(u)) return lunarOf(today)?.let { ends("오늘은 $it") }
        if (!WHEN.containsMatchIn(u) || Regex("일정|약속|회의|작년|지난|내년|내후년|20\\d\\d년").containsMatchIn(u)) return null
        NAMED.entries.firstOrNull { u.contains(it.key) }?.let { (said, name) ->
            val h = upcoming(today, 13).firstOrNull { it.name == name } ?: return null
            // "추석 연휴 언제부터야" asks for the whole break.
            val b = if (u.contains("연휴")) breaks(today, 13).firstOrNull { h.date in it.from..it.to } else null
            return if (b != null) ends("$said 연휴는 ${span(b, today)}") else if (h.date == today) ends("오늘이 $said") else ends("$said${if (final(said)) "은" else "는"} ${words(h.date, today)}")
        }
        if (Regex("^(이번|다음|제일가까운|가까운|앞으로)?(황금)?연휴(는|가|이)?(언제|며칠|몇일).*").containsMatchIn(u))
            return breaks(today).firstOrNull()?.let { ends("다음 연휴는 ${it.names.first()}, ${span(it, today)}") }
        if (Regex("^(이번|다음|제일가까운|가까운)?(공휴일|쉬는날|빨간날)(은|이)?(언제|며칠|몇일).*").containsMatchIn(u))
            return upcoming(today).firstOrNull()?.let { ends("다음 공휴일은 ${words(it.date, today)}, ${it.name}") }
        return null
    }
}
