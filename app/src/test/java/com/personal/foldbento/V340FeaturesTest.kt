package com.personal.foldbento

import com.personal.foldbento.model.BlockType
import com.personal.foldbento.model.DashboardBlock
import com.personal.foldbento.model.FoldMode
import com.personal.foldbento.model.LauncherState
import com.personal.foldbento.ui.WeatherVisualKind
import com.personal.foldbento.ui.resolveWeatherVisualKind
import com.personal.foldbento.voice.CalendarMutationAction
import com.personal.foldbento.voice.DeviceCalendarInfo
import com.personal.foldbento.voice.ScheduleDataSource
import com.personal.foldbento.voice.ScheduleInstanceRecord
import com.personal.foldbento.voice.ScheduleQueryEngine
import com.personal.foldbento.voice.VoiceSettings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class V340FeaturesTest {

    private class FakeWritableCalendarSource : ScheduleDataSource {
        var insertedCount = 0
        var updatedCount = 0
        var deletedCount = 0
        val events = mutableListOf(
            ScheduleInstanceRecord(
                eventId = 501L,
                calendarId = 1L,
                accountKey = "me@gmail.com",
                title = "팀 회의",
                startMillis = ZonedDateTime.of(2026, 12, 30, 14, 0, 0, 0, ZoneId.of("Asia/Seoul")).toInstant().toEpochMilli(),
                endMillis = ZonedDateTime.of(2026, 12, 30, 15, 0, 0, 0, ZoneId.of("Asia/Seoul")).toInstant().toEpochMilli(),
                allDay = false
            )
        )

        override fun hasCalendarPermission(): Boolean = true
        override fun hasWriteCalendarPermission(): Boolean = true
        override fun isDeviceLocked(): Boolean = false
        override fun listVisibleCalendars(): List<DeviceCalendarInfo> = listOf(
            DeviceCalendarInfo(1L, "내 구글 캘린더", "me@gmail.com", "com.google", true, 0xFF38BDF8.toInt())
        )
        override fun queryInstances(startMillis: Long, endMillis: Long, allowedCalendarIds: Set<Long>): Result<List<ScheduleInstanceRecord>> =
            Result.success(events.toList())
        override fun insertEvent(calendarId: Long, title: String, startMillis: Long, endMillis: Long, allDay: Boolean, location: String): Result<Long> {
            insertedCount++
            return Result.success(900L + insertedCount)
        }
        override fun updateEvent(eventId: Long, title: String?, startMillis: Long?, endMillis: Long?, location: String?): Result<Boolean> {
            updatedCount++
            return Result.success(true)
        }
        override fun deleteEvent(eventId: Long): Result<Boolean> {
            deletedCount++
            return Result.success(true)
        }
    }

    @Test
    fun calendarWriteRequiresExplicitApprovalBeforeMutating() {
        val fake = FakeWritableCalendarSource()
        val nowMs = ZonedDateTime.of(2026, 12, 30, 9, 0, 0, 0, ZoneId.of("Asia/Seoul")).toInstant().toEpochMilli()
        val engine = ScheduleQueryEngine(fake, nowMillisProvider = { nowMs }, zoneProvider = { ZoneId.of("Asia/Seoul") })
        val settings = VoiceSettings(scheduleReadEnabled = true, scheduleWriteEnabled = true)

        // 1. Proposal must NOT write to calendar yet!
        val (addProposal, addResp) = engine.prepareMutationProposal(
            callId = "c1",
            rawJson = """{"action":"add","title":"치과 예약","date":"tomorrow","start_time":"15:00","end_time":"16:00"}""",
            settings = settings
        )
        assertNotNull(addProposal)
        assertEquals(CalendarMutationAction.ADD, addProposal!!.action)
        assertTrue(addResp.contains("awaiting_user_approval"))
        assertEquals(0, fake.insertedCount)

        // 2. Only explicit commit writes to CalendarContract!
        val commitAdd = engine.commitMutation(addProposal)
        assertTrue(commitAdd.isSuccess)
        assertEquals(1, fake.insertedCount)

        // 3. Update & Delete proposals match existing event and commit cleanly
        val (updProposal, _) = engine.prepareMutationProposal(
            callId = "c2",
            rawJson = """{"action":"update","title":"팀 회의","date":"today","start_time":"16:00"}""",
            settings = settings
        )
        assertNotNull(updProposal)
        assertEquals(501L, updProposal!!.targetEventId)
        assertEquals(0, fake.updatedCount)
        assertTrue(engine.commitMutation(updProposal).isSuccess)
        assertEquals(1, fake.updatedCount)

        val (delProposal, _) = engine.prepareMutationProposal(
            callId = "c3",
            rawJson = """{"action":"delete","title":"팀 회의","date":"today"}""",
            settings = settings
        )
        assertNotNull(delProposal)
        assertTrue(engine.commitMutation(delProposal!!).isSuccess)
        assertEquals(1, fake.deletedCount)
    }

    @Test
    fun fourUnitBentoGridPacksQuarterHalfAndFullBlocksCleanly() {
        fun blk(id: String, span: Int) = DashboardBlock(
            id = id,
            foldMode = FoldMode.COVER,
            tabId = "home",
            widthSpan = span,
            type = BlockType.WEB_SHORTCUT
        )
        val blocks = listOf(
            blk("q1", 0), blk("q2", 0), blk("q3", 0), blk("q4", 0), // 4 quarters -> 1 row
            blk("q5", 0), blk("q6", 0), blk("h1", 1),               // 2 quarters + 1 half -> 1 row
            blk("f1", 2),                                           // 1 full -> 1 row
            blk("h2", 1), blk("h3", 1)                              // 2 halves -> 1 row
        )
        val rows = packBlocksIntoRows(blocks)
        assertEquals(4, rows.size)
        assertEquals(4, (rows[0] as PackedRow.Multi).items.size)
        assertEquals(3, (rows[1] as PackedRow.Multi).items.size)
        assertTrue(rows[2] is PackedRow.Full)
        assertEquals(2, (rows[3] as PackedRow.Multi).items.size)
    }

    @Test
    fun dualAppKeyAndDockSwipeModeSerializeCleanly() {
        val json = Json { ignoreUnknownKeys = true }
        val keyBlock = DashboardBlock(
            id = "dual-1",
            foldMode = FoldMode.COVER,
            tabId = "home",
            widthSpan = 0,
            type = BlockType.WEB_SHORTCUT,
            title = "TALK",
            shortcutPackage = "com.kakao.talk",
            shortcutSwipePackage = "com.samsung.android.messaging",
            shortcutMatrixTextMode = true
        )
        val state = LauncherState(dockSwipeMode = true, blocks = listOf(keyBlock))
        val decoded = json.decodeFromString<LauncherState>(json.encodeToString(state))
        assertTrue(decoded.dockSwipeMode)
        val decodedKey = decoded.blocks.first()
        assertEquals(0, decodedKey.widthSpan)
        assertEquals("com.kakao.talk", decodedKey.shortcutPackage)
        assertEquals("com.samsung.android.messaging", decodedKey.shortcutSwipePackage)
        assertTrue(decodedKey.shortcutMatrixTextMode)
    }

    @Test
    fun macOsDockMagnificationPeaksAtHoveredIconAndDecaysSmoothly() {
        assertEquals(1.0f, computeDockMagnification(null, 0), 0.001f)
        val focused = computeDockMagnification(1.0f, 1)
        val neighbor = computeDockMagnification(1.0f, 2)
        val far = computeDockMagnification(1.0f, 4)
        assertTrue("Focused icon should magnify (~1.42x), got $focused", focused > 1.38f)
        assertTrue("Neighbor icon should gently swell (1.08..1.25x), got $neighbor", neighbor in 1.08f..1.25f)
        assertEquals(1.0f, far, 0.001f)
    }

    @Test
    fun weatherVisualKindResolvesAllSixAnimatedConditions() {
        assertEquals(WeatherVisualKind.SUN, resolveWeatherVisualKind(0, "맑음", "CLEAR", hourOfDay = 13))
        assertEquals(WeatherVisualKind.MOON, resolveWeatherVisualKind(0, "맑음", "CLEAR", hourOfDay = 22))
        assertEquals(WeatherVisualKind.CLOUD, resolveWeatherVisualKind(2, "구름 조금", "PARTLY", hourOfDay = 14))
        assertEquals(WeatherVisualKind.RAIN, resolveWeatherVisualKind(61, "비", "RAIN", hourOfDay = 14))
        assertEquals(WeatherVisualKind.SNOW, resolveWeatherVisualKind(73, "눈", "SNOW", hourOfDay = 14))
        assertEquals(WeatherVisualKind.WIND, resolveWeatherVisualKind(45, "바람", "WIND", hourOfDay = 14))
    }
}
