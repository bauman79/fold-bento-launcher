package com.personal.foldbento

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.ProjectStep
import com.personal.foldbento.model.TodoItem
import com.personal.foldbento.voice.DeviceControlEngine
import com.personal.foldbento.voice.DeviceControlHost
import com.personal.foldbento.voice.LocalIntentRouter
import com.personal.foldbento.voice.LocalRoutedIntent
import com.personal.foldbento.voice.MEMO_PLACEHOLDER
import com.personal.foldbento.voice.WidgetCommands
import com.personal.foldbento.voice.WidgetEdit
import com.personal.foldbento.voice.WidgetOutcome
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class V470Test {
    private val today = LocalDate.of(2027, 1, 2)
    private fun block(id: String, type: BlockType, title: String, fold: FoldMode = FoldMode.COVER) =
        DashboardBlock(id = id, foldMode = fold, tabId = "home", type = type, title = title)

    private val run1 = block("h1", BlockType.HABIT_TRACKER, "운동").copy(habitCompletedDates = listOf("2026-12-31"))
    private val water = block("c1", BlockType.METRIC_COUNTER, "물 마시기").copy(metricValue = 4, metricStep = 1, metricTarget = 8, metricUnit = "잔")
    private val memo = block("m1", BlockType.MEMO_CARD, "메모").copy(memoText = "현장 사진 정리해서 공유")
    private val dday = block("d1", BlockType.DDAY_CARD, "공모 제출").copy(ddayTargetIso = "2027-01-15")
    private val project = block("p1", BlockType.PROJECT_TRACKER, "마스터플랜").copy(
        projectSteps = listOf(ProjectStep("1", "현황 조사", true), ProjectStep("2", "대안 작성"), ProjectStep("3", "보고서"))
    )
    private val all = listOf(run1, water, memo, dday, project)
    private val todos = listOf(TodoItem("t1", "회의록 공유"), TodoItem("t2", "장보기"))

    private fun say(action: String, target: String = "", text: String = "", number: Int? = null, date: String = "", blocks: List<DashboardBlock> = all, ok: Boolean = false): WidgetOutcome =
        WidgetCommands.run(
            JSONObject().put("action", action).put("target", target).put("text", text).put("date", date).apply { if (number != null) put("number", number) },
            blocks, todos, FoldMode.COVER, today, ok
        )

    private fun WidgetOutcome.on(id: String, blocks: List<DashboardBlock> = all) = WidgetCommands.apply(edit!!, blocks).first { it.id == id }

    @Test
    fun spokenChanges_reachTheRightWidget() {
        assertEquals(listOf("2026-12-31", "2027-01-02"), say("complete_habit", "운동").on("h1").habitCompletedDates)
        assertEquals(5, say("add_count", "물").on("c1").metricValue)
        assertEquals(0, say("add_count", "물 마시기", number = -9).on("c1").metricValue)
        assertEquals(8000, say("set_count", "물 마시기", number = 8000).on("c1").metricValue)
        assertEquals("현장 사진 정리해서 공유\n부품 번호 A-204", say("add_memo", text = "부품 번호 A-204").on("m1").memoText)
        assertEquals("2027-01-18", say("set_dday", "공모", date = "2027-01-18").on("d1").ddayTargetIso)
        assertEquals("공모 제출 1.15 → 1.18", say("set_dday", "공모", date = "2027-01-18").note)
        assertEquals(listOf(true, true, false), say("complete_step", "대안 작성").on("p1").projectSteps.map { it.done })
        assertEquals("회의록 작성", WidgetCommands.applyTodos(say("rename_todo", "회의록", "회의록 작성").edit!!, todos)[0].title)
    }

    @Test
    fun theFirstMemo_replacesTheHint() {
        val fresh = listOf(memo.copy(memoText = MEMO_PLACEHOLDER))
        assertEquals("우유", say("add_memo", text = "우유", blocks = fresh).on("m1", fresh).memoText)
    }

    @Test
    fun unclearOrMissing_changesNothingAndSaysWhatThereIs() {
        val two = all + block("h2", BlockType.HABIT_TRACKER, "저녁 운동")
        assertEquals("운동", two.first { it.id == say("complete_habit", "운동", blocks = two).edit!!.blocks.single().first.id }.title)
        val unclear = say("complete_habit", blocks = two)
        assertEquals("ambiguous", unclear.status)
        assertEquals(listOf("운동", "저녁 운동"), unclear.names)
        val other = say("complete_habit", "수영")
        assertEquals("not_found", other.status)
        assertNull(other.edit)
        assertEquals(listOf("운동"), other.names)
        assertEquals("no_widget", say("add_memo", text = "우유", blocks = listOf(run1)).status)
        assertEquals("error", say("set_dday", "공모", date = "내일").status)
        assertEquals("error", say("complete_habit", "운동", date = "2027-01-03").status)
        assertNull(say("complete_habit", "운동", date = "2026-12-31").edit) // already checked
    }

    @Test
    fun deleting_waitsForTheTap() {
        val ask = say("delete_memo", "메모")
        assertTrue(ask.needsConfirm)
        assertEquals(listOf("현장 사진 정리해서 공유"), ask.lost)
        assertEquals("", say("delete_memo", "메모", ok = true).on("m1").memoText)
        val lines = all.map { if (it.id == "m1") it.copy(memoText = "우유\n부품 번호 A-204") else it }
        assertEquals("우유", say("delete_memo", text = "부품 번호", blocks = lines, ok = true).on("m1", lines).memoText)
        assertTrue(say("delete_todo", "장보기").needsConfirm)
        assertEquals("error", say("delete_todo").status)
    }

    @Test
    fun undo_putsBackContentButKeepsWhatWasDoneByHandSince() {
        val edit = say("add_memo", text = "우유").edit!!
        val after = WidgetCommands.apply(edit, all)
        assertEquals(all, WidgetCommands.undo(edit, after))
        val moved = after.map { if (it.id == "m1") it.copy(order = 9, title = "장보기 메모") else it }
        assertEquals("현장 사진 정리해서 공유", WidgetCommands.undo(edit, moved).first { it.id == "m1" }.memoText)
        assertEquals(9, WidgetCommands.undo(edit, moved).first { it.id == "m1" }.order)
        val typed = after.map { if (it.id == "m1") it.copy(memoText = it.memoText + "\n손으로 쓴 줄") else it }
        assertEquals(typed, WidgetCommands.undo(edit, typed))
        val gone: WidgetEdit = say("delete_todo", "장보기", ok = true).edit!!
        assertEquals(1, WidgetCommands.applyTodos(gone, todos).size)
        assertEquals(todos, WidgetCommands.undoTodos(gone, WidgetCommands.applyTodos(gone, todos)))
    }

    @Test
    fun theOtherScreensCopy_changesToo() {
        val both = all + run1.copy(id = "h9", foldMode = FoldMode.MAIN) + memo.copy(id = "m9", foldMode = FoldMode.MAIN, memoText = "다른 메모")
        assertEquals(setOf("h1", "h9"), say("complete_habit", "운동", blocks = both).edit!!.blocks.map { it.first.id }.toSet())
        assertEquals(setOf("m1"), say("add_memo", text = "우유", blocks = both).edit!!.blocks.map { it.first.id }.toSet())
    }

    @Test
    fun onDevicePhrases_onlyActOnWhatWasDone() {
        fun local(s: String) = WidgetCommands.localPhrase(s, all)
        assertEquals("complete_habit", local("오늘 운동 했어")!!.getString("action"))
        assertEquals("complete_habit", local("운동 완료")!!.getString("action"))
        assertEquals("운동", local("점심에 헬스장 다녀왔어")!!.getString("target"))
        listOf("헬스장 가야 해", "운동 해야 하는데", "운동 했어?", "운동 못 했어", "오늘 뭐 했어").forEach { assertNull(it, local(it)) }
        assertEquals(2, local("물 마시기 2잔 추가해줘")!!.getInt("number"))
        assertEquals("부품 번호 A-204", local("부품 번호 A-204라고 메모해줘")!!.getString("text"))
        assertEquals("우유 사기", local("메모에 우유 사기 적어줘")!!.getString("text"))
        assertEquals("undo_last", local("방금 거 되돌려줘")!!.getString("action"))
        assertEquals("대안 작성", local("대안 작성 끝냈어")!!.getString("target"))
    }

    @Test
    fun music_isSearchedByNameAndStoppedWithoutToggling() {
        fun args(s: String) = JSONObject((LocalIntentRouter.route(s) as LocalRoutedIntent.DeviceControl).argsJson)
        assertEquals("아이유 밤편지", args("아이유 밤편지 틀어줘").getString("text"))
        assertEquals("play_music", args("재즈 음악 틀어줘").getString("action"))
        assertEquals("재즈", args("재즈 음악 틀어줘").getString("text"))
        assertEquals("play", args("노래 틀어줘").getString("value"))
        assertEquals("pause", args("음악 멈춰").getString("value"))

        val asked = mutableListOf<String>()
        val host = object : DeviceControlHost {
            override fun addTodoItem(text: String) = text
            override fun completeTodoItem(query: String): String? = null
            override fun setDarkMode(mode: String) = mode
            override fun switchTabByName(query: String): String? = null
            override fun launchAppByName(query: String): String? = null
            override fun buildDailyBriefingPayload() = JSONObject()
            override fun musicApp(name: String): Pair<String, String>? { asked += name; return if (name == "멜론") null else "com.spotify.music" to "Spotify" }
        }
        val engine = DeviceControlEngine(context = null, host = host)
        val ok = JSONObject(engine.executeToolCall("""{"action":"play_music","text":"아이유 밤편지"}"""))
        assertEquals("ok", ok.getString("status"))
        assertTrue(ok.getString("message").contains("Spotify"))
        assertEquals("error", JSONObject(engine.executeToolCall("""{"action":"play_music","text":"아이유","target":"멜론"}""")).getString("status"))
        assertEquals(listOf("", "멜론"), asked)
    }

    @Test
    fun theToolIsDescribedToTheModel() {
        val p = WidgetCommands.parametersJson(today).toString()
        assertTrue(p.contains("2027-01-02"))
        assertFalse(WidgetCommands.PROMPT.isBlank())
        assertEquals("not_found", JSONObject(say("complete_habit", "수영").toJson()).getString("status"))
        val read = JSONObject(say("read_widgets").toJson()).getJSONObject("widgets")
        assertEquals("운동", read.getJSONArray("habit").getJSONObject(0).getString("name"))
        assertEquals(2, read.getJSONArray("project").getJSONObject(0).getJSONArray("remaining_steps").length())
    }
}
