package com.personal.foldbento

import com.personal.foldbento.data.MarketTickerSnapshot
import com.personal.foldbento.data.WeatherSnapshot
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.CalendarEventItem
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.model.SimpleModeSettings
import com.personal.foldbento.model.SimpleStyle
import com.personal.foldbento.model.TodoItem
import com.personal.foldbento.model.TodoSource
import com.personal.foldbento.simple.clockText
import com.personal.foldbento.simple.dateLine
import com.personal.foldbento.simple.durationLine
import com.personal.foldbento.simple.isLight
import com.personal.foldbento.simple.keepWords
import com.personal.foldbento.simple.remainingLine
import com.personal.foldbento.simple.scheduleSentence
import com.personal.foldbento.simple.simplePalette
import com.personal.foldbento.simple.simpleSchedule
import com.personal.foldbento.simple.weatherSentence
import com.personal.foldbento.ui.BentoRowSpec
import com.personal.foldbento.ui.balanceBentoColumns
import com.personal.foldbento.ui.marketSummary
import com.personal.foldbento.ui.memoSummary
import com.personal.foldbento.ui.todoSummary
import com.personal.foldbento.ui.widgetTitle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class V430SimpleModeTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val day = LocalDate.of(2027, 1, 1)
    private val now = day.atTime(10, 24, 40)

    private fun event(title: String, start: LocalDateTime, minutes: Long = 60, allDay: Boolean = false) =
        CalendarEventItem(
            title.hashCode().toLong(), title, start.atZone(zone).toInstant().toEpochMilli(),
            start.plusMinutes(minutes).atZone(zone).toInstant().toEpochMilli(), allDay
        )

    private fun schedule(vararg e: Pair<LocalDate, CalendarEventItem>, at: LocalDateTime = now) =
        simpleSchedule(e.groupBy({ it.first }, { it.second }), at, zone)

    private fun say(vararg e: Pair<LocalDate, CalendarEventItem>, at: LocalDateTime = now) =
        scheduleSentence(schedule(*e, at = at), at).replace('\u00A0', ' ').replace('\n', ' ')

    private fun block(type: BlockType, collapsed: Boolean = false, span: Int = 2, title: String = "") =
        DashboardBlock(id = type.name, foldMode = FoldMode.COVER, tabId = "home", type = type, widthSpan = span, collapsed = collapsed, title = title)

    @Test
    fun scheduleDropsFinishedEntriesAndSortsAllDayFirst() {
        val s = schedule(
            day to event("끝난 회의", day.atTime(9, 0)),
            day to event("저녁", day.atTime(18, 30)),
            day to event("진행 중", day.atTime(10, 0)),
            day to event("휴가", day.atStartOfDay(), 1440, allDay = true),
            day.plusDays(3) to event("답사", day.plusDays(3).atTime(9, 0))
        )
        assertEquals(listOf("휴가", "진행 중", "저녁"), s.today.map { it.title })
        assertEquals("진행 중", s.ongoing(now)?.title)
        assertEquals("저녁", s.next(now)?.title)
        assertEquals(day.plusDays(3), s.laterDate)
        assertEquals("오늘 남은 일정 세 개", remainingLine(s))
        assertEquals("오늘 남은 일정이 없어요", remainingLine(schedule()))
    }

    @Test
    fun sentenceMatchesTheMinuteOnTheClock() {
        assertEquals("36분 뒤에 도면 검토가 있어요.", say(day to event("도면 검토", day.atTime(11, 0))))
        assertEquals("1분 뒤에 회의가 있어요.", say(day to event("회의", day.atTime(10, 25)), at = day.atTime(10, 24, 59)))
        assertEquals("오후 3시에 현장이 있어요.", say(day to event("현장", day.atTime(15, 0))))
        assertEquals("오후 12시 30분에 점심이 있어요.", say(day to event("점심", day.atTime(12, 30))))
        assertEquals("지금은 회의 시간이에요.", say(day to event("회의", day.atTime(10, 0))))
        assertEquals("오늘은 종일 워크숍이 있어요.", say(day to event("워크숍", day.atStartOfDay(), 1440, true)))
        assertEquals("오늘 일정은 없어요. 내일 오전 9시에 답사가 있어요.", say(day.plusDays(1) to event("답사", day.plusDays(1).atTime(9, 0))))
        assertEquals("오늘 남은 일정은 없어요.", say(day.plusDays(2) to event("답사", day.plusDays(2).atTime(9, 0))))
    }

    @Test
    fun particlesAreNeverGuessedForForeignEndings() {
        assertEquals("오후 3시에 PT 일정이 있어요.", say(day to event("PT", day.atTime(15, 0))))
        assertEquals("오후 3시에 회의 1이 있어요.", say(day to event("회의 1", day.atTime(15, 0))))
        assertEquals("오후 3시에 회의 2가 있어요.", say(day to event("회의 2", day.atTime(15, 0))))
        val long = say(day to event("아주 긴 제목".repeat(10), day.atTime(15, 0)))
        assertTrue(long, long.length < 50 && long.endsWith("… 일정이 있어요."))
    }

    @Test
    fun weatherIsSilentUntilRealDataArrives() {
        assertNull(weatherSentence(null))
        assertNull(weatherSentence(WeatherSnapshot(loaded = false)))
        fun w(city: String, t: Int, sky: String) =
            weatherSentence(WeatherSnapshot(cityName = city, tempC = t, conditionKr = sky, loaded = true))!!.replace('\u00A0', ' ')
        assertEquals("서울은 맑고 2도예요.", w("서울", 2, "맑음"))
        assertEquals("제주는 비가 오고 11도예요.", w("제주", 11, "비"))
        assertEquals("지금 여기는 눈이 오고 영하 3도예요.", w("현재 위치", -3, "눈"))
    }

    @Test
    fun smallTexts() {
        assertEquals("1월 1일 금요일", dateLine(day))
        assertEquals("9:05", clockText(day.atTime(9, 5)))
        assertEquals("1시간 30분", durationLine(schedule(day to event("a", day.atTime(18, 30), 90)).today.single()))
        assertEquals("가\u2060나 다", keepWords("가나 다"))
    }

    @Test
    fun oldBackupsLoadAndNewFieldsSurvive() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val old = json.decodeFromString<LauncherState>("""{"version":9,"blocks":[{"id":"m","foldMode":"COVER","tabId":"home","type":"MEMO_CARD"}]}""")
        assertEquals(SimpleModeSettings(), old.simpleMode)
        assertFalse(old.blocks.single().isCollapsed())
        val now = old.copy(simpleMode = SimpleModeSettings(true, SimpleStyle.SAY, true), blocks = old.blocks.map { it.copy(collapsed = true) })
        assertEquals(now, json.decodeFromString<LauncherState>(json.encodeToString(now)))
    }

    @Test
    fun everyPaletteIsReadable() {
        fun lum(c: androidx.compose.ui.graphics.Color): Double {
            fun f(v: Float) = if (v <= 0.03928f) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
            return 0.2126 * f(c.red) + 0.7152 * f(c.green) + 0.0722 * f(c.blue)
        }
        fun contrast(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Double {
            val (hi, lo) = listOf(lum(a), lum(b)).sortedDescending()
            return (hi + 0.05) / (lo + 0.05)
        }
        for (style in SimpleStyle.entries) for (alt in listOf(false, true)) {
            val p = simplePalette(style, alt)
            val pairs = listOf(p.ink to p.bg, p.sub to p.bg, p.topInk to p.top, p.ink to p.card, p.sub to p.card, p.ink to p.soft, p.sub to p.soft, p.accentInk to p.accent)
            pairs.forEachIndexed { i, (a, b) -> assertTrue("$style alt=$alt pair $i ${contrast(a, b)}", contrast(a, b) >= 4.5) }
            val behindStatus = if (style == SimpleStyle.DAY) p.bg else p.top
            assertEquals("$style alt=$alt status icons", isLight(behindStatus), p.icons.darkStatus)
        }
    }

    @Test
    fun foldedWidgetsShareARowAndALoneOneFillsIt() {
        val memo = block(BlockType.MEMO_CARD, collapsed = true)
        val copy = block(BlockType.CLIPBOARD_SNIPPETS, collapsed = true)
        val rows = packBlocksIntoRows(listOf(copy, memo))
        assertEquals(1, rows.size)
        assertFalse(rows.single().isLoneTile())
        val opened = packBlocksIntoRows(listOf(copy.copy(collapsed = false), memo))
        assertTrue(opened[0] is PackedRow.Full)
        assertTrue(opened[1].isLoneTile())
        assertEquals("only widgets opened on demand fold", 4, block(BlockType.WEATHER_CARD, collapsed = true).gridUnits())
        assertEquals("a half card opens to its own width", 2, block(BlockType.MEMO_CARD, span = 1).gridUnits())
    }

    @Test
    fun tilesAreNotStretchedAndNothingIsHiddenWhileThereIsRoom() {
        val (tiles, _) = balanceBentoColumns(listOf(BentoRowSpec(64)), listOf(BentoRowSpec(150)), 10, 700, 110)
        assertEquals(64, tiles.single())
        val (_, list) = balanceBentoColumns(listOf(BentoRowSpec(300, grow = 20)), listOf(BentoRowSpec(400, floor = 260, grow = 200)), 10, 700, 110)
        assertEquals("a scrolling list keeps all rows on a roomy screen", 400, list.single())
    }

    @Test
    fun tileTextsAreShortAndKeepUserTitles() {
        assertEquals("메모", widgetTitle(block(BlockType.MEMO_CARD, title = "QUICK MEMO")))
        assertEquals("원탭 복사", widgetTitle(block(BlockType.CLIPBOARD_SNIPPETS, title = "자주 쓰는 문구 · 복사")))
        assertEquals("내 계좌", widgetTitle(block(BlockType.CLIPBOARD_SNIPPETS, title = "내 계좌")))
        assertEquals("첫 줄", memoSummary("\n  첫 줄 \n둘째"))
        assertEquals("비어 있음", memoSummary("  "))
        val todos = listOf(TodoItem("1", "도면"), TodoItem("2", "우유"), TodoItem("3", "끝", done = true), TodoItem("4", "다른 목록", listId = "x"))
        assertEquals("2개 남음", todoSummary(todos, "", TodoSource.BUILTIN))
        assertEquals("다른 목록", todoSummary(todos, "x", TodoSource.BUILTIN))
        assertEquals("모두 완료", todoSummary(listOf(TodoItem("3", "끝", done = true)), "default", TodoSource.BUILTIN))
        assertEquals("연결 대기 중", marketSummary(listOf("USD/KRW"), MarketTickerSnapshot()))
    }
}
