package com.personal.foldbento.voice

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The phone's own clock, for every voice AI. A language model has none and otherwise guesses. */
object PhoneClock {
    const val TOOL_NAME = "get_current_time"
    const val TOOL_DESCRIPTION = "지금 시각·날짜·요일을 이 폰의 시계에서 읽는다. 다른 나라 시각은 timezone을 넣는다."

    enum class Ask { TIME, DATE }

    private val DATE = DateTimeFormatter.ofPattern("yyyy년 M월 d일 EEEE", Locale.KOREAN)

    fun parametersJson(): JSONObject = JSONObject()
        .put("type", "object")
        .put(
            "properties",
            JSONObject().put(
                "timezone",
                JSONObject().put("type", "string").put("description", "다른 도시를 물을 때만 넣는 IANA 시간대 (예: America/New_York). 평소에는 넣지 않는다.")
            )
        )
        .put("required", JSONArray())

    fun today(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): java.time.LocalDate = at(nowMillis, zone).toLocalDate()

    private fun at(nowMillis: Long, zone: ZoneId): ZonedDateTime = Instant.ofEpochMilli(nowMillis).atZone(zone)

    /** Written out by hand: "오전 12시" for midnight is read two ways, and the phone's locale must not change it. */
    fun time(t: ZonedDateTime): String {
        val part = when (t.hour) { 0 -> "밤"; 12 -> "낮"; in 1..11 -> "오전"; else -> "오후" }
        val hour = if (t.hour % 12 == 0) 12 else t.hour % 12
        return "$part ${hour}시" + if (t.minute == 0) " 정각" else " ${t.minute}분"
    }

    fun describe(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        at(nowMillis, zone).let { "${it.format(DATE)} ${time(it)}" }

    fun execute(argumentsJson: String, nowMillis: Long, phoneZone: ZoneId = ZoneId.systemDefault()): String {
        val asked = runCatching { JSONObject(argumentsJson).optString("timezone") }.getOrDefault("").trim()
        val zone = if (asked.isEmpty() || asked == "null") phoneZone else runCatching { ZoneId.of(asked) }.getOrNull()
            ?: return JSONObject().put("status", "unknown_timezone")
                .put("message", "그 지역의 시간대를 찾지 못했다. 짐작하지 말고 모른다고 하거나 도시를 다시 묻는다.").toString()
        val t = at(nowMillis, zone)
        return JSONObject().put("status", "ok").put("source", "phone_clock")
            .put("date", t.format(DATE)).put("time", time(t)).put("time_24h", "%02d:%02d".format(Locale.ROOT, t.hour, t.minute))
            .put("timezone", zone.id).toString()
    }

    fun promptClause(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        "이 대화를 시작할 때 폰 시계는 ${describe(nowMillis, zone)}(${zone.id})이었다. 오늘·어제·내일은 이 날짜로 센다. " +
            "지금 시각·날짜·요일을 묻거나 말해야 할 때는 반드시 $TOOL_NAME 도구로 폰 시계를 읽고 그 값 그대로 말한다. 짐작하거나 웹에서 검색하지 않는다. " +
            "기억 속 대화에 나온 시각은 이미 지난 시각이다."

    private val CALL = Regex("^\\S{1,6}[아야]\\s+")
    private val TIME = Regex("(지금|현재)?(시간|시각)?(이|은)?(지금|현재)?(몇시|시간|시각)(쯤)?(몇분)?(이야|야|이에요|예요|에요|인가요|인가|이지|지|니|이니|냐|됐어|됐니|됐어요|됐나|인지)?(좀)?(알려줘|알려줘요|알려주세요|말해줘)?")
    private val DAY = Regex("(오늘|지금)(은|이)?(날짜|며칠|몇일|몇월며칠|몇월몇일|무슨요일|무슨날짜)(가|이)?(며칠|몇일|어떻게돼)?(이야|야|이에요|예요|에요|인가요|인가|이지|지|니|이니|냐|인지)?(좀)?(알려줘|알려줘요|알려주세요|말해줘)?")

    /** Only a plain question about now; "회의 몇 시야?" or "뉴욕은 몇 시야?" is something else. */
    fun asked(utterance: String): Ask? {
        fun compact(s: String) = s.replace(Regex("[\\s?!.,~]"), "")
        val said = utterance.trim()
        val forms = setOf(compact(said), compact(said.replace(CALL, "")))
        return when {
            forms.any { it != "시간" && it != "시각" && TIME.matches(it) } -> Ask.TIME
            forms.any { DAY.matches(it) } -> Ask.DATE
            else -> null
        }
    }

    fun answer(ask: Ask, nowMillis: Long, casual: Boolean, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = at(nowMillis, zone)
        val end = if (casual) "이야" else "이에요"
        return when (ask) {
            Ask.TIME -> "지금 ${time(t)}$end."
            Ask.DATE -> "오늘은 ${t.format(DATE)}$end."
        }
    }
}
