package com.personal.foldbento

import com.personal.foldbento.ui.formatChronoCountdown
import com.personal.foldbento.ui.formatStopwatchTenths
import com.personal.foldbento.voice.DeviceControlEngine
import com.personal.foldbento.voice.DeviceControlHost
import com.personal.foldbento.voice.VoiceSystemPromptBuilder
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V360FeaturesTest {

    @Test
    fun deviceControlEngine_executesTodoThemeTabAppAndBriefingActions() {
        val todos = mutableListOf("기존 할일")
        var currentTheme = "system"
        var currentTab = "홈"
        var launchedApp = ""

        val host = object : DeviceControlHost {
            override fun addTodoItem(text: String): String {
                todos.add(text)
                return text
            }

            override fun completeTodoItem(query: String): String? =
                todos.firstOrNull { it.contains(query) }

            override fun setDarkMode(mode: String): String {
                currentTheme = mode
                return "다크"
            }

            override fun switchTabByName(query: String): String? {
                currentTab = query
                return query
            }

            override fun launchAppByName(query: String): String? {
                launchedApp = query
                return query
            }

            override fun buildDailyBriefingPayload(): JSONObject = JSONObject()
                .put("status", "ok")
                .put("pending_todo_count", todos.size)
                .put("pending_todos", JSONArray(todos))
                .put("today_event_count", 1)
                .put("weather", "서울 12°C 맑음")
        }

        val engine = DeviceControlEngine(context = null, host = host)

        val r1 = JSONObject(engine.executeToolCall("""{"action":"add_todo","text":"세금계산서 발행"}"""))
        assertEquals("ok", r1.getString("status"))
        assertTrue(todos.contains("세금계산서 발행"))

        val r2 = JSONObject(engine.executeToolCall("""{"action":"set_theme","value":"dark"}"""))
        assertEquals("ok", r2.getString("status"))
        assertEquals("dark", currentTheme)

        val r3 = JSONObject(engine.executeToolCall("""{"action":"switch_tab","target":"다이어리"}"""))
        assertEquals("ok", r3.getString("status"))
        assertEquals("다이어리", currentTab)

        val r4 = JSONObject(engine.executeToolCall("""{"action":"launch_app","target":"유튜브"}"""))
        assertEquals("ok", r4.getString("status"))
        assertEquals("유튜브", launchedApp)

        val r5 = JSONObject(engine.executeToolCall("""{"action":"get_briefing"}"""))
        assertEquals("ok", r5.getString("status"))
        assertEquals(2, r5.getInt("pending_todo_count"))
    }

    @Test
    fun chronoFormatters_formatCountdownAndStopwatchTenthsCleanly() {
        assertEquals("25:00", formatChronoCountdown(25 * 60))
        assertEquals("1:05:09", formatChronoCountdown(3600 + 5 * 60 + 9))
        assertEquals("00:00", formatChronoCountdown(-5))

        assertEquals("00:00.0", formatStopwatchTenths(0L))
        assertEquals("01:23.4", formatStopwatchTenths(834L))
        assertEquals("1:00:05.7", formatStopwatchTenths(36057L))
    }

    @Test
    fun voiceSystemPrompt_includesControlDeviceInstructions() {
        val prompt = VoiceSystemPromptBuilder.build(
            characterName = "바우만",
            scheduleEnabled = true,
            shareScheduleWithCloud = false,
            webSearchEnabled = true,
            defaultWeatherRegion = "서울",
            memoryEnabled = true,
            scheduleWriteEnabled = true
        )
        assertTrue(prompt.contains("control_device"))
    }
}
