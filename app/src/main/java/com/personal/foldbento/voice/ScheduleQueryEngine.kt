package com.personal.foldbento.voice

import android.Manifest
import android.app.KeyguardManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import org.json.JSONArray
import org.json.JSONObject

/**
 * Calendar data source abstraction (allows JVM unit testing with fake calendars).
 */
interface ScheduleDataSource {
    fun hasCalendarPermission(): Boolean
    fun hasWriteCalendarPermission(): Boolean = false
    fun isDeviceLocked(): Boolean
    fun listVisibleCalendars(): List<DeviceCalendarInfo>
    fun queryInstances(startMillis: Long, endMillis: Long, allowedCalendarIds: Set<Long>): Result<List<ScheduleInstanceRecord>>
    fun insertEvent(
        calendarId: Long,
        title: String,
        startMillis: Long,
        endMillis: Long,
        allDay: Boolean,
        location: String
    ): Result<Long> = Result.failure(UnsupportedOperationException("write not supported"))

    fun updateEvent(
        eventId: Long,
        title: String?,
        startMillis: Long?,
        endMillis: Long?,
        location: String?
    ): Result<Boolean> = Result.failure(UnsupportedOperationException("write not supported"))

    fun deleteEvent(eventId: Long): Result<Boolean> = Result.failure(UnsupportedOperationException("write not supported"))
}

/**
 * Android CalendarContract.Calendars & CalendarContract.Instances reader/writer.
 * Writes are ONLY executed after explicit user approval via PendingCalendarMutation.
 */
class AndroidCalendarDataSource(private val context: Context) : ScheduleDataSource {

    override fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    override fun hasWriteCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    override fun isDeviceLocked(): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return km?.isKeyguardLocked == true
    }

    override fun listVisibleCalendars(): List<DeviceCalendarInfo> {
        if (!hasCalendarPermission()) return emptyList()
        val results = mutableListOf<DeviceCalendarInfo>()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.VISIBLE
        )
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.ACCOUNT_NAME} ASC, ${CalendarContract.Calendars.IS_PRIMARY} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val accNameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                val accTypeIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
                val primaryIdx = cursor.getColumnIndex(CalendarContract.Calendars.IS_PRIMARY)
                val colorIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_COLOR)

                while (cursor.moveToNext()) {
                    val display = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: "기본 캘린더"
                    results.add(
                        DeviceCalendarInfo(
                            id = cursor.getLong(idIdx),
                            displayName = display,
                            accountName = cursor.getString(accNameIdx).orEmpty(),
                            accountType = cursor.getString(accTypeIdx).orEmpty(),
                            isPrimary = if (primaryIdx >= 0) cursor.getInt(primaryIdx) == 1 else false,
                            color = if (colorIdx >= 0) cursor.getInt(colorIdx) else 0xFF38BDF8.toInt()
                        )
                    )
                }
            }
        }
        return results
    }

    override fun queryInstances(
        startMillis: Long,
        endMillis: Long,
        allowedCalendarIds: Set<Long>
    ): Result<List<ScheduleInstanceRecord>> {
        if (!hasCalendarPermission()) return Result.failure(SecurityException("READ_CALENDAR missing"))
        if (isDeviceLocked()) return Result.failure(IllegalStateException("Device is locked"))

        return runCatching {
            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, startMillis)
            ContentUris.appendId(builder, endMillis)

            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Calendars.ACCOUNT_NAME,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.STATUS,
                CalendarContract.Instances.SELF_ATTENDEE_STATUS,
                CalendarContract.Instances.ACCESS_LEVEL
            )

            val out = mutableListOf<ScheduleInstanceRecord>()
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val eventIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val calIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
                val accIdx = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val locIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
                val statusIdx = cursor.getColumnIndex(CalendarContract.Instances.STATUS)
                val attendeeIdx = cursor.getColumnIndex(CalendarContract.Instances.SELF_ATTENDEE_STATUS)
                val accessIdx = cursor.getColumnIndex(CalendarContract.Instances.ACCESS_LEVEL)

                while (cursor.moveToNext()) {
                    val calId = cursor.getLong(calIdIdx)
                    if (allowedCalendarIds.isNotEmpty() && calId !in allowedCalendarIds) continue

                    val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else CalendarContract.Events.STATUS_CONFIRMED
                    val attendee = if (attendeeIdx >= 0) cursor.getInt(attendeeIdx) else CalendarContract.Attendees.ATTENDEE_STATUS_NONE
                    val access = if (accessIdx >= 0) cursor.getInt(accessIdx) else CalendarContract.Events.ACCESS_DEFAULT

                    val isCanceled = status == CalendarContract.Events.STATUS_CANCELED
                    val isDeclined = attendee == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
                    val isPrivate = access == CalendarContract.Events.ACCESS_PRIVATE || access == CalendarContract.Events.ACCESS_CONFIDENTIAL

                    out.add(
                        ScheduleInstanceRecord(
                            eventId = cursor.getLong(eventIdIdx),
                            calendarId = calId,
                            accountKey = if (accIdx >= 0) cursor.getString(accIdx).orEmpty() else "",
                            title = cursor.getString(titleIdx)?.takeIf { it.isNotBlank() } ?: "제목 없는 일정",
                            startMillis = cursor.getLong(beginIdx),
                            endMillis = cursor.getLong(endIdx),
                            allDay = cursor.getInt(allDayIdx) == 1,
                            location = if (locIdx >= 0) cursor.getString(locIdx).orEmpty() else "",
                            isPrivate = isPrivate,
                            isCanceled = isCanceled,
                            isDeclined = isDeclined
                        )
                    )
                }
            }
            out
        }
    }

    override fun insertEvent(
        calendarId: Long,
        title: String,
        startMillis: Long,
        endMillis: Long,
        allDay: Boolean,
        location: String
    ): Result<Long> {
        if (!hasWriteCalendarPermission()) return Result.failure(SecurityException("WRITE_CALENDAR missing"))
        if (isDeviceLocked()) return Result.failure(IllegalStateException("Device is locked"))
        return runCatching {
            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, title.trim().ifBlank { "새 일정" })
                put(CalendarContract.Events.DTSTART, startMillis)
                put(CalendarContract.Events.DTEND, max(startMillis + 15 * 60_000L, endMillis))
                put(CalendarContract.Events.ALL_DAY, if (allDay) 1 else 0)
                put(CalendarContract.Events.EVENT_TIMEZONE, if (allDay) "UTC" else ZoneId.systemDefault().id)
                if (location.isNotBlank()) {
                    put(CalendarContract.Events.EVENT_LOCATION, location.trim())
                }
            }
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                ?: error("일정 등록에 실패했습니다")
            ContentUris.parseId(uri)
        }
    }

    override fun updateEvent(
        eventId: Long,
        title: String?,
        startMillis: Long?,
        endMillis: Long?,
        location: String?
    ): Result<Boolean> {
        if (!hasWriteCalendarPermission()) return Result.failure(SecurityException("WRITE_CALENDAR missing"))
        if (isDeviceLocked()) return Result.failure(IllegalStateException("Device is locked"))
        return runCatching {
            val values = ContentValues().apply {
                if (!title.isNullOrBlank()) put(CalendarContract.Events.TITLE, title.trim())
                if (startMillis != null) put(CalendarContract.Events.DTSTART, startMillis)
                if (endMillis != null) put(CalendarContract.Events.DTEND, endMillis)
                if (location != null) put(CalendarContract.Events.EVENT_LOCATION, location.trim())
            }
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            val rows = context.contentResolver.update(uri, values, null, null)
            rows > 0
        }
    }

    override fun deleteEvent(eventId: Long): Result<Boolean> {
        if (!hasWriteCalendarPermission()) return Result.failure(SecurityException("WRITE_CALENDAR missing"))
        if (isDeviceLocked()) return Result.failure(IllegalStateException("Device is locked"))
        return runCatching {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId)
            val rows = context.contentResolver.delete(uri, null, null)
            rows > 0
        }
    }
}

/**
 * Pure Kotlin calendar tool processor for `get_schedule` and user-approved `manage_schedule`.
 */
class ScheduleQueryEngine(
    private val dataSource: ScheduleDataSource,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val zoneProvider: () -> ZoneId = { ZoneId.systemDefault() }
) {
    companion object {
        const val TOOL_NAME = "get_schedule"
        const val WRITE_TOOL_NAME = "manage_schedule"
        private const val MAX_RANGE_DAYS = 31L
        private const val MAX_LIMIT = 5
    }

    // Per-session deduplication & contextual memory ("첫 회의까지 얼마나 남았어?" -> remembers last queried list!)
    private val handledCallIds = mutableSetOf<String>()
    private var lastQueriedDate: LocalDate? = null
    private var lastQueriedEvents: List<ScheduleInstanceRecord> = emptyList()

    fun resetSessionMemory() {
        handledCallIds.clear()
        lastQueriedDate = null
        lastQueriedEvents = emptyList()
    }

    fun isDuplicateCall(callId: String): Boolean = callId.isNotBlank() && callId in handledCallIds

    /**
     * Parses strictly allow-listed JSON arguments for `get_schedule` (ignores any SQL/URI/account/write keys).
     */
    fun parseArgs(rawJson: String): ScheduleQueryArgs {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: JSONObject()
        val rawKind = obj.optString("kind", "list").trim().lowercase()
        val kind = if (rawKind in setOf("list", "next", "free_slots", "conflicts")) rawKind else "list"
        val day = obj.optString("day", "").trim().takeIf { it.isNotEmpty() }
        val startDate = obj.optString("start_date", obj.optString("startDate", "")).trim().takeIf { it.isNotEmpty() }
        val endDate = obj.optString("end_date", obj.optString("endDate", "")).trim().takeIf { it.isNotEmpty() }
        val period = obj.optString("period", "").trim().lowercase().takeIf { it in setOf("all", "morning", "afternoon", "evening") }
        val limit = obj.optInt("limit", MAX_LIMIT).coerceIn(1, MAX_LIMIT)
        return ScheduleQueryArgs(kind = kind, day = day, startDate = startDate, endDate = endDate, period = period, limit = limit)
    }

    fun executeToolCall(
        callId: String,
        args: ScheduleQueryArgs,
        settings: VoiceSettings
    ): ScheduleToolResult {
        if (callId.isNotBlank()) {
            if (!handledCallIds.add(callId)) {
                return ScheduleToolResult(
                    status = "duplicate_ignored",
                    speakAgain = false,
                    localSpokenText = "",
                    cloudPayloadJson = """{"status":"duplicate_ignored","speak_again":false}"""
                )
            }
        }

        // Strict permission, opt-in & lockscreen validation
        if (!settings.scheduleReadEnabled) {
            return errorResult("schedule_disabled", "일정 읽기 기능이 꺼져 있어요. 설정에서 '내 일정 읽기'를 켜 주세요.", settings)
        }
        if (dataSource.isDeviceLocked()) {
            return errorResult("device_locked", "화면이 잠겨 있어 일정을 조회하지 않았어요.", settings)
        }
        if (!dataSource.hasCalendarPermission()) {
            return errorResult("permission_denied", "캘린더 읽기 권한이 필요해요. 설정에서 권한을 허용해 주세요.", settings)
        }

        val zone = zoneProvider()
        val nowMs = nowMillisProvider()
        val nowZdt = Instant.ofEpochMilli(nowMs).atZone(zone)
        val today = nowZdt.toLocalDate()

        val (startDate, endDate) = resolveDateRange(args, today)
            ?: return errorResult("ambiguous_date", "어느 날짜의 일정을 찾으시는지 한 번 더 말씀해 주세요.", settings)

        // Enforce 31-day maximum span (Spec Section 5 #4)
        val clampedEndDate = if (ChronoUnit.DAYS.between(startDate, endDate) > MAX_RANGE_DAYS - 1) {
            startDate.plusDays(MAX_RANGE_DAYS - 1)
        } else if (endDate.isBefore(startDate)) {
            startDate
        } else {
            endDate
        }

        val (winStartMs, winEndMs) = computeWindowMillis(startDate, clampedEndDate, args.period, zone)
        // Expand query slightly around UTC all-day boundaries then filter accurately
        val queryStartMs = startDate.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val queryEndMs = clampedEndDate.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()

        val allowedIds = settings.selectedCalendarIds.toSet()
        val rawResult = dataSource.queryInstances(queryStartMs, queryEndMs, allowedIds)
        if (rawResult.isFailure) {
            return errorResult("query_failed", "캘린더 일정을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.", settings)
        }

        val filtered = rawResult.getOrThrow()
            .filter { !it.isCanceled && !it.isDeclined }
            .filter { ev ->
                if (ev.allDay) {
                    val evStartDate = Instant.ofEpochMilli(ev.startMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    val evEndExclusive = Instant.ofEpochMilli(ev.endMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    val evEndInclusive = if (evEndExclusive.isAfter(evStartDate)) evEndExclusive.minusDays(1) else evStartDate
                    !evEndInclusive.isBefore(startDate) && !evStartDate.isAfter(clampedEndDate)
                } else {
                    ev.endMillis > winStartMs && ev.startMillis < winEndMs
                }
            }
            .sortedWith(compareBy<ScheduleInstanceRecord> { !it.allDay }.thenBy { it.startMillis }.thenBy { it.calendarId })

        val capped = filtered.take(args.limit.coerceIn(1, MAX_LIMIT))

        return when (args.kind) {
            "next" -> handleNextEvent(filtered, nowMs, zone, startDate, settings)
            "free_slots" -> handleFreeSlots(filtered, winStartMs, winEndMs, zone, startDate, args.period, settings)
            "conflicts" -> handleConflicts(filtered, zone, startDate, settings)
            else -> handleListEvents(capped, filtered.size, zone, startDate, clampedEndDate, args.period, settings)
        }
    }

    private fun handleListEvents(
        events: List<ScheduleInstanceRecord>,
        totalCount: Int,
        zone: ZoneId,
        startDate: LocalDate,
        endDate: LocalDate,
        period: String?,
        settings: VoiceSettings
    ): ScheduleToolResult {
        lastQueriedDate = startDate
        lastQueriedEvents = events

        val localText = if (events.isEmpty()) {
            "${describeDateWindowKr(startDate, endDate, period)}에 예정된 일정이 없어요."
        } else {
            val parts = events.map { ev -> formatEventKr(ev, zone, settings.speakScheduleTitles) }
            val extra = if (totalCount > events.size) " 외 ${totalCount - events.size}건이 더 있어요." else " 있어요."
            "${parts.joinToString(", ")}이${if (extra.startsWith(" ")) extra else extra}"
                .replace("이 있어요.", " 있어요.")
                .replace("있어요. 있어요.", "있어요.")
        }

        return finalizePrivacyAwareResult(
            kind = "list",
            events = events,
            zone = zone,
            localSpokenText = localText,
            extraCloudFields = mapOf("total_count" to totalCount),
            settings = settings
        )
    }

    private fun handleNextEvent(
        events: List<ScheduleInstanceRecord>,
        nowMs: Long,
        zone: ZoneId,
        queryDate: LocalDate,
        settings: VoiceSettings
    ): ScheduleToolResult {
        // Reuse recent session list when asking follow-up ("첫 회의까지 얼마나 남았어?") on the same date!
        val pool = if (events.isNotEmpty()) events else if (lastQueriedDate == queryDate) lastQueriedEvents else emptyList()
        val timed = pool.filter { !it.allDay }.sortedBy { it.startMillis }
        val ongoing = timed.firstOrNull { it.startMillis <= nowMs && it.endMillis > nowMs }
        val upcoming = timed.firstOrNull { it.startMillis > nowMs }

        val localText = when {
            ongoing != null && upcoming != null -> {
                val minsLeft = max(1L, (upcoming.startMillis - nowMs + 59_999L) / 60_000L)
                val ongoingName = safeTitle(ongoing, settings.speakScheduleTitles)
                val nextName = safeTitle(upcoming, settings.speakScheduleTitles)
                "지금 ${ongoingName}이 진행 중이고, 다음 ${nextName}까지 ${formatDurationKr(minsLeft)} 남았어요."
            }
            ongoing != null -> {
                val minsToEnd = max(1L, (ongoing.endMillis - nowMs + 59_999L) / 60_000L)
                "지금 ${safeTitle(ongoing, settings.speakScheduleTitles)} 일정이 진행 중이며 종료까지 ${formatDurationKr(minsToEnd)} 남았어요."
            }
            upcoming != null -> {
                val minsLeft = max(1L, (upcoming.startMillis - nowMs + 59_999L) / 60_000L)
                "${safeTitle(upcoming, settings.speakScheduleTitles)} 일정까지 ${formatDurationKr(minsLeft)} 남았어요."
            }
            else -> "남아 있는 다음 일정이 없어요."
        }

        val relevant = listOfNotNull(ongoing, upcoming)
        val extra = mutableMapOf<String, Any?>()
        if (upcoming != null) {
            extra["minutes_until_next"] = max(1L, (upcoming.startMillis - nowMs + 59_999L) / 60_000L)
        }
        if (ongoing != null) {
            extra["has_ongoing"] = true
        }
        return finalizePrivacyAwareResult(
            kind = "next",
            events = relevant,
            zone = zone,
            localSpokenText = localText,
            extraCloudFields = extra,
            settings = settings
        )
    }

    private fun handleFreeSlots(
        events: List<ScheduleInstanceRecord>,
        winStartMs: Long,
        winEndMs: Long,
        zone: ZoneId,
        date: LocalDate,
        period: String?,
        settings: VoiceSettings
    ): ScheduleToolResult {
        val busy = events
            .filter { !it.allDay }
            .map { max(it.startMillis, winStartMs) to min(it.endMillis, winEndMs) }
            .filter { it.second > it.first }
            .sortedBy { it.first }

        // Merge overlapping busy blocks
        val merged = mutableListOf<Pair<Long, Long>>()
        for (slot in busy) {
            if (merged.isEmpty() || slot.first > merged.last().second) {
                merged.add(slot)
            } else {
                val last = merged.removeAt(merged.lastIndex)
                merged.add(last.first to max(last.second, slot.second))
            }
        }

        val free = mutableListOf<Pair<Long, Long>>()
        var cursor = winStartMs
        for ((bStart, bEnd) in merged) {
            if (bStart - cursor >= 15 * 60_000L) free.add(cursor to bStart)
            cursor = max(cursor, bEnd)
        }
        if (winEndMs - cursor >= 15 * 60_000L) free.add(cursor to winEndMs)

        val localText = if (free.isEmpty()) {
            "${describeDateWindowKr(date, date, period)}에는 빈 시간이 없어요."
        } else {
            val formatted = free.take(3).joinToString(", ") { (s, e) ->
                "${formatTimeKr(s, zone)}부터 ${formatTimeKr(e, zone)}"
            }
            "${describeDateWindowKr(date, date, period)} 빈 시간은 ${formatted}까지예요."
        }

        if (!settings.shareScheduleWithCloudAi) {
            return ScheduleToolResult(
                status = "handled_on_device",
                speakAgain = false,
                localSpokenText = localText,
                cloudPayloadJson = """{"status":"handled_on_device","speak_again":false}"""
            )
        }

        val slotsArr = JSONArray()
        free.take(5).forEach { (s, e) ->
            slotsArr.put(JSONObject().put("start", formatIsoTime(s, zone)).put("end", formatIsoTime(e, zone)))
        }
        val cloudJson = JSONObject()
            .put("status", "ok")
            .put("kind", "free_slots")
            .put("free_slots", slotsArr)
            .toString()
        return ScheduleToolResult("ok", true, localText, cloudJson)
    }

    private fun handleConflicts(
        events: List<ScheduleInstanceRecord>,
        zone: ZoneId,
        date: LocalDate,
        settings: VoiceSettings
    ): ScheduleToolResult {
        val timed = events.filter { !it.allDay }.sortedBy { it.startMillis }
        val pairs = mutableListOf<Pair<ScheduleInstanceRecord, ScheduleInstanceRecord>>()
        for (i in timed.indices) {
            for (j in i + 1 until timed.size) {
                if (timed[j].startMillis < timed[i].endMillis) {
                    pairs.add(timed[i] to timed[j])
                } else {
                    break
                }
            }
        }
        val localText = if (pairs.isEmpty()) {
            "겹치는 일정은 없어요."
        } else {
            val firstPair = pairs.first()
            val a = safeTitle(firstPair.first, settings.speakScheduleTitles)
            val b = safeTitle(firstPair.second, settings.speakScheduleTitles)
            "겹치는 일정이 ${pairs.size}쌍 있어요. ${formatTimeKr(firstPair.first.startMillis, zone)} ${a}과 ${b} 일정이 겹쳐요."
        }
        val involved = pairs.flatMap { listOf(it.first, it.second) }.distinctBy { it.eventId to it.calendarId }.take(MAX_LIMIT)
        return finalizePrivacyAwareResult(
            kind = "conflicts",
            events = involved,
            zone = zone,
            localSpokenText = localText,
            extraCloudFields = mapOf("conflict_count" to pairs.size),
            settings = settings
        )
    }

    /**
     * Hard privacy boundary (Spec Section 5 #6 & #7):
     * - When shareScheduleWithCloudAi == false (DEFAULT): sends ONLY {"status":"handled_on_device","speak_again":false}.
     *   Zero event titles, locations, or times ever leave the device!
     * - When shareScheduleWithCloudAi == true: strips descriptions/attendees/emails/URLs/accounts,
     *   masks private events as "비공개 일정", and includes location ONLY when shareLocationWithCloudAi == true.
     */
    private fun finalizePrivacyAwareResult(
        kind: String,
        events: List<ScheduleInstanceRecord>,
        zone: ZoneId,
        localSpokenText: String,
        extraCloudFields: Map<String, Any?>,
        settings: VoiceSettings
    ): ScheduleToolResult {
        if (!settings.shareScheduleWithCloudAi) {
            return ScheduleToolResult(
                status = "handled_on_device",
                speakAgain = false,
                localSpokenText = localSpokenText,
                cloudPayloadJson = """{"status":"handled_on_device","speak_again":false}"""
            )
        }

        val itemsArr = JSONArray()
        events.forEach { ev ->
            val obj = JSONObject()
                .put("start", if (ev.allDay) Instant.ofEpochMilli(ev.startMillis).atZone(ZoneOffset.UTC).toLocalDate().toString() else formatIsoTime(ev.startMillis, zone))
                .put("end", if (ev.allDay) Instant.ofEpochMilli(ev.endMillis).atZone(ZoneOffset.UTC).toLocalDate().toString() else formatIsoTime(ev.endMillis, zone))
                .put("all_day", ev.allDay)
                .put("title", safeTitle(ev, settings.speakScheduleTitles))
            if (settings.shareLocationWithCloudAi && !ev.isPrivate && ev.location.isNotBlank()) {
                obj.put("location", ev.location.take(64))
            }
            itemsArr.put(obj)
        }

        val root = JSONObject()
            .put("status", "ok")
            .put("kind", kind)
            .put("speak_again", true)
            .put("events", itemsArr)
        extraCloudFields.forEach { (k, v) -> if (v != null) root.put(k, v) }

        return ScheduleToolResult(
            status = "ok",
            speakAgain = true,
            localSpokenText = localSpokenText,
            cloudPayloadJson = root.toString()
        )
    }

    private fun errorResult(code: String, koreanMsg: String, settings: VoiceSettings): ScheduleToolResult {
        if (!settings.shareScheduleWithCloudAi) {
            return ScheduleToolResult(
                status = code,
                speakAgain = false,
                localSpokenText = koreanMsg,
                cloudPayloadJson = """{"status":"handled_on_device","reason":"$code","speak_again":false}"""
            )
        }
        return ScheduleToolResult(
            status = code,
            speakAgain = true,
            localSpokenText = koreanMsg,
            cloudPayloadJson = JSONObject().put("status", code).put("message", koreanMsg).toString()
        )
    }

    private fun resolveDateRange(args: ScheduleQueryArgs, today: LocalDate): Pair<LocalDate, LocalDate>? {
        if (args.startDate != null) {
            val s = parseIsoDate(args.startDate) ?: return null
            val e = args.endDate?.let { parseIsoDate(it) } ?: s
            return s to e
        }
        val raw = args.day?.lowercase() ?: return (lastQueriedDate ?: today) to (lastQueriedDate ?: today)
        val parsed = when (raw) {
            "today", "오늘" -> today
            "tomorrow", "내일" -> today.plusDays(1)
            "day_after_tomorrow", "모레" -> today.plusDays(2)
            "yesterday", "어제" -> today.minusDays(1)
            "this_week", "이번주", "이번 주" -> return today to today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            "monday", "월요일" -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
            "tuesday", "화요일" -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.TUESDAY))
            "wednesday", "수요일" -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.WEDNESDAY))
            "thursday", "목요일" -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY))
            "friday", "금요일", "이번 주 금요일" -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY))
            "saturday", "토요일" -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
            "sunday", "일요일" -> today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            else -> parseIsoDate(raw)
        } ?: return null
        return parsed to parsed
    }

    private fun parseIsoDate(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()

    private fun computeWindowMillis(
        startDate: LocalDate,
        endDate: LocalDate,
        period: String?,
        zone: ZoneId
    ): Pair<Long, Long> {
        val startTime = when (period) {
            "morning" -> LocalTime.of(6, 0)
            "afternoon" -> LocalTime.of(12, 0)
            "evening" -> LocalTime.of(18, 0)
            else -> LocalTime.MIN
        }
        val endTime = when (period) {
            "morning" -> LocalTime.of(12, 0)
            "afternoon" -> LocalTime.of(18, 0)
            "evening" -> LocalTime.of(23, 59, 59)
            else -> LocalTime.of(23, 59, 59)
        }
        val sMs = ZonedDateTime.of(startDate, startTime, zone).toInstant().toEpochMilli()
        val eMs = ZonedDateTime.of(endDate, endTime, zone).toInstant().toEpochMilli()
        return sMs to max(sMs + 60_000L, eMs)
    }

    private fun safeTitle(ev: ScheduleInstanceRecord, speakTitles: Boolean): String = when {
        ev.isPrivate -> "비공개 일정"
        !speakTitles -> "예정된 일정"
        else -> ev.title.take(48)
    }

    private fun formatEventKr(ev: ScheduleInstanceRecord, zone: ZoneId, speakTitles: Boolean): String {
        val name = safeTitle(ev, speakTitles)
        return if (ev.allDay) "종일 $name" else "${formatTimeKr(ev.startMillis, zone)} $name"
    }

    private fun formatTimeKr(millis: Long, zone: ZoneId): String {
        val zdt = Instant.ofEpochMilli(millis).atZone(zone)
        val ampm = if (zdt.hour < 12) "오전" else "오후"
        val h12 = when {
            zdt.hour == 0 -> 12
            zdt.hour > 12 -> zdt.hour - 12
            else -> zdt.hour
        }
        return if (zdt.minute == 0) "$ampm ${h12}시" else "$ampm ${h12}시 ${zdt.minute}분"
    }

    private fun formatIsoTime(millis: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))

    private fun formatDurationKr(totalMinutes: Long): String {
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}시간 ${mins}분"
            hours > 0 -> "${hours}시간"
            else -> "${mins}분"
        }
    }

    private fun describeDateWindowKr(start: LocalDate, end: LocalDate, period: String?): String {
        val periodKr = when (period) {
            "morning" -> " 오전"
            "afternoon" -> " 오후"
            "evening" -> " 저녁"
            else -> ""
        }
        return if (start == end) "${start.monthValue}월 ${start.dayOfMonth}일$periodKr"
        else "${start.monthValue}월 ${start.dayOfMonth}일부터 ${end.monthValue}월 ${end.dayOfMonth}일"
    }

    /**
     * Prepares a [PendingCalendarMutation] proposal from `manage_schedule` tool arguments
     * WITHOUT modifying the calendar yet. Returns Pair(proposalOrNull, responseJsonForModel).
     */
    fun prepareMutationProposal(
        callId: String,
        rawJson: String,
        settings: VoiceSettings
    ): Pair<PendingCalendarMutation?, String> {
        if (!settings.scheduleWriteEnabled) {
            return null to JSONObject()
                .put("status", "write_disabled")
                .put("message", "일정 수정 기능이 꺼져 있습니다. 음성 AI 설정에서 '캘린더 일정 추가·수정 허용'을 켜 주세요.")
                .toString()
        }
        if (dataSource.isDeviceLocked()) {
            return null to JSONObject()
                .put("status", "device_locked")
                .put("message", "화면이 잠겨 있어 일정을 수정할 수 없습니다.")
                .toString()
        }
        if (!dataSource.hasCalendarPermission() || !dataSource.hasWriteCalendarPermission()) {
            return null to JSONObject()
                .put("status", "permission_denied")
                .put("message", "캘린더 읽기·쓰기 권한이 필요합니다. 음성 AI 설정에서 권한을 허용해 주세요.")
                .toString()
        }

        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: JSONObject()
        val actionStr = obj.optString("action", "add").trim().lowercase()
        val action = when (actionStr) {
            "update", "edit", "modify", "move" -> CalendarMutationAction.UPDATE
            "delete", "remove", "cancel" -> CalendarMutationAction.DELETE
            else -> CalendarMutationAction.ADD
        }
        val title = obj.optString("title", "").trim()
        val newTitle = obj.optString("new_title", obj.optString("newTitle", "")).trim().takeIf { it.isNotEmpty() }
        val dateStr = obj.optString("date", obj.optString("day", "today")).trim()
        val startTimeStr = obj.optString("start_time", obj.optString("startTime", "")).trim()
        val endTimeStr = obj.optString("end_time", obj.optString("endTime", "")).trim()
        val allDay = obj.optBoolean("all_day", obj.optBoolean("allDay", false))
        val location = obj.optString("location", "").trim()

        if (title.isBlank()) {
            return null to JSONObject()
                .put("status", "missing_title")
                .put("message", "일정 제목이 필요합니다.")
                .toString()
        }

        val zone = zoneProvider()
        val today = Instant.ofEpochMilli(nowMillisProvider()).atZone(zone).toLocalDate()
        val targetDate = resolveDateRange(ScheduleQueryArgs(day = dateStr), today)?.first ?: today

        val visibleCals = dataSource.listVisibleCalendars()
        val preferredCal = visibleCals.firstOrNull { it.id in settings.selectedCalendarIds }
            ?: visibleCals.firstOrNull { it.isPrimary && it.accountType.contains("google", ignoreCase = true) }
            ?: visibleCals.firstOrNull { it.isPrimary }
            ?: visibleCals.firstOrNull()
            ?: return null to JSONObject()
                .put("status", "no_calendar")
                .put("message", "저장할 수 있는 기기 캘린더를 찾지 못했습니다.")
                .toString()

        val startTime = parseHmTime(startTimeStr) ?: LocalTime.of(9, 0)
        val endTime = parseHmTime(endTimeStr) ?: startTime.plusHours(1)
        val startMillis = if (allDay) {
            targetDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } else {
            ZonedDateTime.of(targetDate, startTime, zone).toInstant().toEpochMilli()
        }
        val endMillis = if (allDay) {
            targetDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } else {
            val rawEnd = ZonedDateTime.of(targetDate, endTime, zone).toInstant().toEpochMilli()
            if (rawEnd > startMillis) rawEnd else startMillis + 60 * 60_000L
        }

        if (action == CalendarMutationAction.ADD) {
            val timeDesc = if (allDay) "종일" else "${formatTimeKr(startMillis, zone)}~${formatTimeKr(endMillis, zone)}"
            val summary = "${targetDate.monthValue}월 ${targetDate.dayOfMonth}일 $timeDesc · '$title' (${preferredCal.displayName})"
            val proposal = PendingCalendarMutation(
                proposalId = UUID.randomUUID().toString(),
                callId = callId,
                action = action,
                title = title,
                startMillis = startMillis,
                endMillis = endMillis,
                allDay = allDay,
                location = location,
                calendarId = preferredCal.id,
                calendarName = preferredCal.displayName,
                summaryKr = summary
            )
            return proposal to JSONObject()
                .put("status", "awaiting_user_approval")
                .put("action", "add")
                .put("summary", summary)
                .put("message", "사용자의 화면 승인 대기 중입니다. 일정 내용을 짧게 읽어주고 화면의 '허용' 버튼을 눌러 달라고 안내하세요.")
                .toString()
        }

        // UPDATE or DELETE: find matching event on targetDate (or +-7 days window)
        val searchStart = targetDate.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val searchEnd = targetDate.plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        val allowedIds = settings.selectedCalendarIds.toSet()
        val events = dataSource.queryInstances(searchStart, searchEnd, allowedIds).getOrDefault(emptyList())
        val matched = events.firstOrNull { !it.isCanceled && it.title.equals(title, ignoreCase = true) }
            ?: events.firstOrNull { !it.isCanceled && it.title.contains(title, ignoreCase = true) }
            ?: return null to JSONObject()
                .put("status", "event_not_found")
                .put("message", "'$title' 일정을 찾지 못했습니다. 정확한 일정 이름과 날짜를 확인해 주세요.")
                .toString()

        val matchedCalName = visibleCals.firstOrNull { it.id == matched.calendarId }?.displayName ?: preferredCal.displayName
        val finalStart = if (startTimeStr.isNotBlank() || dateStr.isNotBlank()) startMillis else matched.startMillis
        val finalEnd = if (endTimeStr.isNotBlank()) {
            endMillis
        } else if (startTimeStr.isNotBlank() || dateStr.isNotBlank()) {
            val origDur = (matched.endMillis - matched.startMillis).coerceAtLeast(30 * 60_000L)
            finalStart + origDur
        } else {
            matched.endMillis
        }

        val summary = if (action == CalendarMutationAction.DELETE) {
            val origDate = Instant.ofEpochMilli(matched.startMillis).atZone(zone).toLocalDate()
            "${origDate.monthValue}월 ${origDate.dayOfMonth}일 '${matched.title}' 삭제 ($matchedCalName)"
        } else {
            val displayTitle = newTitle ?: matched.title
            val newDate = Instant.ofEpochMilli(finalStart).atZone(zone).toLocalDate()
            "${newDate.monthValue}월 ${newDate.dayOfMonth}일 ${formatTimeKr(finalStart, zone)} · '$displayTitle' 수정 ($matchedCalName)"
        }

        val proposal = PendingCalendarMutation(
            proposalId = UUID.randomUUID().toString(),
            callId = callId,
            action = action,
            title = matched.title,
            newTitle = newTitle,
            startMillis = finalStart,
            endMillis = finalEnd,
            allDay = allDay || matched.allDay,
            location = location.ifBlank { matched.location },
            calendarId = matched.calendarId,
            calendarName = matchedCalName,
            targetEventId = matched.eventId,
            summaryKr = summary
        )
        return proposal to JSONObject()
            .put("status", "awaiting_user_approval")
            .put("action", action.name.lowercase())
            .put("summary", summary)
            .put("message", "사용자의 화면 승인 대기 중입니다. 변경 내용을 짧게 읽어주고 화면의 '허용' 버튼을 눌러 달라고 안내하세요.")
            .toString()
    }

    /**
     * Commits a previously user-approved [PendingCalendarMutation] to Android CalendarContract.
     */
    fun commitMutation(proposal: PendingCalendarMutation): Result<String> {
        return when (proposal.action) {
            CalendarMutationAction.ADD -> dataSource.insertEvent(
                calendarId = proposal.calendarId,
                title = proposal.title,
                startMillis = proposal.startMillis,
                endMillis = proposal.endMillis,
                allDay = proposal.allDay,
                location = proposal.location
            ).map { "캘린더에 '${proposal.title}' 일정을 등록했습니다." }

            CalendarMutationAction.UPDATE -> {
                val id = proposal.targetEventId ?: return Result.failure(IllegalArgumentException("missing eventId"))
                dataSource.updateEvent(
                    eventId = id,
                    title = proposal.newTitle ?: proposal.title,
                    startMillis = proposal.startMillis,
                    endMillis = proposal.endMillis,
                    location = proposal.location
                ).map { ok ->
                    if (ok) "캘린더의 '${proposal.newTitle ?: proposal.title}' 일정을 수정했습니다."
                    else error("일정 수정에 실패했습니다.")
                }
            }

            CalendarMutationAction.DELETE -> {
                val id = proposal.targetEventId ?: return Result.failure(IllegalArgumentException("missing eventId"))
                dataSource.deleteEvent(id).map { ok ->
                    if (ok) "캘린더에서 '${proposal.title}' 일정을 삭제했습니다."
                    else error("일정 삭제에 실패했습니다.")
                }
            }
        }
    }

    private fun parseHmTime(raw: String): LocalTime? {
        if (raw.isBlank()) return null
        val m = Regex("""(\d{1,2})\s*[:시]\s*(\d{1,2})?""").find(raw.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return null
        val min = m.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
        return LocalTime.of(h, min)
    }
}
