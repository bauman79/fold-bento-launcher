package com.personal.foldbento

import com.personal.foldbento.companion.CatBehaviorState
import com.personal.foldbento.companion.CatCompanionEngine
import com.personal.foldbento.companion.CatTuning
import com.personal.foldbento.companion.CompanionBehaviorState
import com.personal.foldbento.companion.CompanionEngine
import com.personal.foldbento.companion.CompanionStage
import com.personal.foldbento.companion.CompanionTuning
import com.personal.foldbento.companion.WidgetSurface
import com.personal.foldbento.companion.WorldRect
import com.personal.foldbento.data.buildMonthCalendarCells
import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.CalendarDisplayStyle
import com.personal.foldbento.model.CompanionCharacter
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class V310FeaturesTest {

    private fun testStage(): CompanionStage = CompanionStage(
        widthPx = 1080f,
        heightPx = 2340f,
        density = 3.0f,
        safeTopPx = 120f,
        floorYPx = 2060f,
        safeLeftPx = 0f,
        safeRightPx = 1080f,
        hingeBand = null,
        widgets = listOf(
            WidgetSurface(
                id = "calendar_card",
                rect = WorldRect(left = 48f, top = 1480f, right = 1032f, bottom = 1920f),
                cornerRadiusPx = 42f,
                excluded = false
            )
        )
    )

    @Test
    fun monthlyCalendarCellsMatchSundayFirstGrid() {
        // December 2026: Dec 1 is Tuesday (col 2), 31 days -> 35 slots (5 rows x 7 cols)
        val dec2026 = buildMonthCalendarCells(YearMonth.of(2026, 12))
        assertEquals(35, dec2026.size)
        assertNull(dec2026[0]) // Sun
        assertNull(dec2026[1]) // Mon
        assertEquals(LocalDate.of(2026, 12, 1), dec2026[2])
        assertEquals(LocalDate.of(2026, 12, 31), dec2026[32])
        assertNull(dec2026[33])
        assertNull(dec2026[34])

        // February 2026: Feb 1 is Sunday (col 0), 28 days -> exact 28 slots (4 rows x 7 cols)
        val feb2026 = buildMonthCalendarCells(YearMonth.of(2026, 2))
        assertEquals(28, feb2026.size)
        assertEquals(LocalDate.of(2026, 2, 1), feb2026.first())
        assertEquals(LocalDate.of(2026, 2, 28), feb2026.last())

        // Leap year February 2028: 29 days -> 35 slots
        val feb2028 = buildMonthCalendarCells(YearMonth.of(2028, 2))
        assertEquals(35, feb2028.size)
        assertEquals(29, feb2028.filterNotNull().size)
    }

    @Test
    fun matrixMonthCalendarBlockSerializesCleanly() {
        val json = Json { ignoreUnknownKeys = true }
        val block = DashboardBlock(
            id = "cal-matrix-1",
            foldMode = FoldMode.COVER,
            tabId = "diary",
            type = BlockType.CALENDAR_CARD,
            title = "월간 달력",
            calendarDisplayStyle = CalendarDisplayStyle.MONTH_GRID,
            customCalendarPackage = "com.nhn.android.calendar"
        )
        val encoded = json.encodeToString(block)
        val decoded = json.decodeFromString<DashboardBlock>(encoded)
        assertEquals(CalendarDisplayStyle.MONTH_GRID, decoded.calendarDisplayStyle)
        assertEquals("com.nhn.android.calendar", decoded.customCalendarPackage)
    }

    @Test
    fun robotWalkPhaseIsMonotonicAndActiveModeMovesPromptly() {
        val stage = testStage()
        val activeTuning = CompanionTuning(activityLevel = 0.60f, reducedMotion = false)
        val engine = CompanionEngine(2026L)

        var movedOutOfObserve = false
        var prevPhase = 0f
        var maxGaitBlend = 0f
        var sawMonotonicPhaseAdvance = false

        // Simulate 6 seconds at 60fps in 활발 (0.60f) mode
        repeat(360) {
            val snap = engine.step(1f / 60f, stage, activeTuning)
            assertTrue("walkPhaseRad must never decrease (no jitter jump)", snap.walkPhaseRad >= prevPhase - 0.001f)
            if (snap.walkPhaseRad > prevPhase + 0.05f) {
                sawMonotonicPhaseAdvance = true
            }
            prevPhase = snap.walkPhaseRad
            if (snap.gaitBlend > maxGaitBlend) maxGaitBlend = snap.gaitBlend
            if (snap.state != CompanionBehaviorState.OBSERVE) {
                movedOutOfObserve = true
            }
        }

        assertTrue("Robot in 활발 mode should start moving autonomously within 6s", movedOutOfObserve)
        assertTrue("Robot walking should advance monotonic walkPhaseRad smoothly", sawMonotonicPhaseAdvance)
        assertTrue("Robot gaitBlend should ramp up cleanly during walk (max=$maxGaitBlend)", maxGaitBlend > 0.5f)
    }

    @Test
    fun catWalkPhaseIsMonotonicAndActiveModeMovesPromptly() {
        val stage = testStage()
        val activeTuning = CatTuning(activityLevel = 0.60f, reducedMotion = false)
        val engine = CatCompanionEngine(initialBreed = CompanionCharacter.CAT_BLACK, initialSeed = 2026L)

        var moved = false
        var prevPhase = 0f
        var maxBlend = 0f

        repeat(420) {
            val snap = engine.step(1f / 60f, stage, activeTuning)
            assertTrue("Cat gaitPhaseRad must be monotonic", snap.gaitPhaseRad >= prevPhase - 0.001f)
            prevPhase = snap.gaitPhaseRad
            if (snap.gaitBlend > maxBlend) maxBlend = snap.gaitBlend
            if (snap.state != CatBehaviorState.OBSERVE && snap.state != CatBehaviorState.LOAF_REST) {
                moved = true
            }
        }

        assertTrue("Cat in 활발 mode should start moving promptly", moved)
        assertTrue("Cat gaitBlend should ramp up cleanly while moving (max=$maxBlend)", maxBlend > 0.35f)
    }
}
