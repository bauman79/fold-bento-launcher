package com.personal.foldbento.voice

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class V4110PhoneStatusTest {
    private val today = LocalDate.of(2027, 1, 2)
    private fun lines(name: String) = checkNotNull(javaClass.classLoader?.getResource(name)).readText().lines().filter { it.isNotBlank() && !it.startsWith("#") }

    @Test fun everyHolidayUntil2049MatchesAnIndependentCalendar() {
        val expected = lines("korean_holidays.txt").map { it.split(",") }.filterNot { it[1] == "E" && it[0] >= "2029" }.associate { LocalDate.parse(it[0]) to (it[1] == "1") }
        // Elections after 2029 (E) can still move, so the app does not promise them.
        for (year in KoreanCalendar.YEARS) {
            val mine = KoreanCalendar.holidays(year).groupBy { it.date }.mapValues { (_, v) -> v.all { it.name.endsWith("대체공휴일") } }
            val theirs = expected.filterKeys { it.year == year }
            assertEquals("$year", theirs.toSortedMap().toString(), mine.toSortedMap().toString())
        }
    }

    @Test fun lunarDatesMatchBothWays() = lines("korean_lunar.txt").forEach { row ->
        val (date, y, m, d, leap) = row.split(",")
        val l = KoreanCalendar.Lunar(y.toInt(), m.toInt(), d.toInt(), leap == "1")
        assertEquals(row, l, KoreanCalendar.lunarOf(LocalDate.parse(date)))
        assertEquals(row, LocalDate.parse(date), KoreanCalendar.solarOf(l.year, l.month, l.day, l.leap))
    }

    @Test fun calendarToolAnswers() {
        fun ask(json: String) = JSONObject(KoreanCalendar.execute(json, today))
        val next = ask("""{"action":"holidays"}""")
        assertTrue(next.getJSONArray("long_breaks").getString(0), next.getJSONArray("long_breaks").getString(0).startsWith("2027년 2월 6일 토요일부터 2월 9일 화요일까지 4일 (설날"))
        assertTrue(next.getString("note").contains("임시공휴일"))
        assertEquals("2027년 9월 1일 수요일", ask("""{"action":"lunar_to_solar","month":8,"day":1}""").getString("solar"))
        // A late lunar month still belongs to the lunar year that began last February.
        assertEquals("2027년 1월 22일 금요일", ask("""{"action":"lunar_to_solar","month":12,"day":15}""").getString("solar"))
        assertEquals("no_such_day", ask("""{"action":"lunar_to_solar","month":13,"day":1}""").getString("status"))
        assertEquals("out_of_range", ask("""{"action":"holidays","year":2060}""").getString("status"))
        assertEquals("bad_date", ask("""{"action":"date","date":"내일"}""").getString("status"))
        assertEquals("노동절 대체공휴일", ask("""{"action":"date","date":"2027-05-03"}""").getString("holiday"))
        assertFalse(ask("""{"action":"date","date":"2024-05-03"}""").has("holiday"))
    }

    @Test fun localAiAnswersPlainCalendarQuestions() {
        fun ask(s: String) = KoreanCalendar.localAnswer(s, today, true)
        assertEquals("추석은 9월 15일 수요일이야.", ask("올해 추석 며칠이야?"))
        assertEquals("한가위는 9월 15일 수요일이야.", ask("한가위 언제야"))
        assertEquals("설날 연휴는 2월 6일 토요일부터 2월 9일 화요일까지 4일이야.", ask("설날 연휴 언제부터야?"))
        assertEquals("다음 연휴는 설날, 2월 6일 토요일부터 2월 9일 화요일까지 4일이야.", ask("이번 연휴 언제야?"))
        assertEquals("다음 공휴일은 2월 6일 토요일, 설날 연휴야.", ask("다음 공휴일 언제야"))
        assertEquals("오늘은 음력 11월 25일이야.", ask("오늘 음력으로 며칠이야?"))
        listOf("추석에 뭐 할까", "추석 일정 언제야", "작년 추석 언제였어", "연휴 잘 보냈어?", "내년 설날 언제야").forEach { assertNull(it, ask(it)) }
    }

    private open class Phone : PhoneStatusReader {
        override fun battery(): Reading<BatteryState> = Reading.Ok(BatteryState(42, true, false, false, 75))
        override fun nextAlarmMillis(): Reading<Long> = Reading.Ok(at(3, 7, 0))
        override fun sound(): Reading<SoundState> = Reading.Ok(SoundState("진동", true, 0, 50, null))
        override fun network(): Reading<NetworkState> = Reading.Ok(NetworkState(false, false, "네트워크", true))
        override fun music(): Reading<TrackState> = Reading.Ok(TrackState("밤편지", "아이유", "Spotify", false))
        override fun stepsToday(): Reading<Long> = Reading.Ok(6321)
    }

    companion object {
        private val seoul = ZoneId.of("Asia/Seoul")
        private fun at(day: Int, h: Int, m: Int) = ZonedDateTime.of(2027, 1, day, h, m, 0, 0, seoul).toInstant().toEpochMilli()
    }

    private fun say(t: PhoneTopic, phone: PhoneStatusReader? = Phone(), casual: Boolean = false) = PhoneStatus.answer(t, phone, at(2, 15, 0), casual, seoul)

    @Test fun saysWhatThePhoneSays() {
        assertEquals("배터리는 42퍼센트예요. 충전 중이에요. 다 차려면 약 1시간 15분 남았어요.", say(PhoneTopic.BATTERY))
        assertTrue(say(PhoneTopic.ALARM).startsWith("다음 알람은 내일 오전 7시 정각이에요."))
        assertEquals("진동 모드예요. 미디어 음량은 0퍼센트, 벨소리는 50퍼센트예요. 방해 금지가 켜져 있어요. 연결된 이어폰은 없어요.", say(PhoneTopic.SOUND))
        assertEquals("비행기 모드라서 인터넷이 꺼져 있어요.", say(PhoneTopic.NETWORK))
        assertEquals("Spotify에서 아이유의 '밤편지', 지금은 멈춰 있어요.", say(PhoneTopic.MUSIC))
        assertEquals("오늘은 지금까지 6,321걸음 걸었어.", say(PhoneTopic.STEPS, casual = true))
        assertEquals("배터리는 42퍼센트야. 충전 중이야. 다 차려면 약 1시간 15분 남았어.", say(PhoneTopic.BATTERY, casual = true))
    }

    @Test fun whatCannotBeReadIsNeverInvented() {
        val broken = object : Phone() {
            override fun battery(): Reading<BatteryState> = throw SecurityException("no")
            override fun music(): Reading<TrackState> = Reading.No(Missing.NEEDS_PERMISSION)
            override fun stepsToday(): Reading<Long> = Reading.No(Missing.NOTHING)
        }
        fun tool(topic: String, phone: PhoneStatusReader?) = JSONObject(PhoneStatus.execute("""{"topic":"$topic"}""", phone, at(2, 15, 0), seoul))
        assertEquals("unavailable", tool("battery", broken).getString("status"))
        assertTrue(tool("music", broken).getString("result").contains("알림 접근"))
        assertTrue(tool("steps", broken).getString("result").contains("헬스 커넥트"))
        assertEquals("unavailable", tool("alarm", null).getString("status"))
        assertEquals("unknown_topic", tool("sms", broken).getString("status"))
        assertEquals("ok", tool("music", Phone()).getString("status"))
        // Both are off until the user turns them on.
        assertFalse(VoiceSettings().nowPlayingEnabled || VoiceSettings().stepsEnabled)
    }

    @Test fun localAiTellsQuestionsFromCommands() {
        mapOf(
            "배터리 얼마나 남았어?" to PhoneTopic.BATTERY, "배터리 몇 퍼센트야" to PhoneTopic.BATTERY, "내일 알람 맞춰져 있어?" to PhoneTopic.ALARM, "다음 알람 몇 시야" to PhoneTopic.ALARM,
            "왜 소리가 안 나지?" to PhoneTopic.SOUND, "지금 무음이야?" to PhoneTopic.SOUND, "인터넷 연결돼 있어?" to PhoneTopic.NETWORK, "와이파이 왜 안 돼" to PhoneTopic.NETWORK,
            "이 노래 뭐야?" to PhoneTopic.MUSIC, "지금 노래 제목 알려줘" to PhoneTopic.MUSIC, "오늘 얼마나 걸었어?" to PhoneTopic.STEPS, "오늘 몇 걸음 걸었어" to PhoneTopic.STEPS
        ).forEach { (said, topic) -> assertEquals(said, topic, PhoneStatus.asked(said)) }
        listOf(
            "7시 알람 맞춰줘", "볼륨 올려줘", "소리 키워줘", "이 노래 틀어줘", "배터리 교체해야겠다", "인터넷에서 맛집 찾아줘", "어제 몇 걸음 걸었어", "음악 멈춰", "노래 추천해줘", "운동하고 많이 걸었어"
        ).forEach { assertNull(it, PhoneStatus.asked(it)) }
    }

    @Test fun cloudVoicesKnowAllThreeTools() {
        val c = VoiceSessionConfig(provider = VoiceProvider.GEMINI_LIVE, model = "m", voice = "v", systemInstruction = "s", scheduleToolEnabled = false)
        listOf(GeminiLiveClient.buildSetupJson(c), OpenAiRealtimeClient.buildSessionUpdateJson(c)).forEach { json ->
            listOf(PhoneClock.TOOL_NAME, KoreanCalendar.TOOL_NAME, PhoneStatus.TOOL_NAME).forEach { assertTrue(it, json.contains(it)) }
        }
    }
}
