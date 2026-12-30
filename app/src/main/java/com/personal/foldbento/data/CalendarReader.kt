package com.personal.foldbento.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.personal.foldbento.model.CalendarEventItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarReader(private val context: Context) {

    fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadEventsForDate(date: LocalDate): List<CalendarEventItem> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext emptyList()
        val zone = ZoneId.systemDefault()
        val startMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        queryInstances(startMillis, endMillis)
    }

    suspend fun loadEventsForMonth(
        yearMonth: YearMonth
    ): Map<LocalDate, List<CalendarEventItem>> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext emptyMap()
        val zone = ZoneId.systemDefault()
        val firstDay = yearMonth.atDay(1)
        val lastDay = yearMonth.atEndOfMonth()
        val queryStart = firstDay.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val queryEnd = lastDay.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        val all = queryInstances(queryStart, queryEnd)
        val grouped = linkedMapOf<LocalDate, MutableList<CalendarEventItem>>()
        all.forEach { ev ->
            val evDate = if (ev.allDay) {
                Instant.ofEpochMilli(ev.startMillis).atZone(ZoneOffset.UTC).toLocalDate()
            } else {
                Instant.ofEpochMilli(ev.startMillis).atZone(zone).toLocalDate()
            }
            if (!evDate.isBefore(firstDay) && !evDate.isAfter(lastDay)) {
                grouped.getOrPut(evDate) { mutableListOf() }.add(ev)
            }
        }
        grouped
    }

    suspend fun loadUpcomingEvents(
        fromDate: LocalDate,
        days: Long = 14
    ): Map<LocalDate, List<CalendarEventItem>> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext emptyMap()
        val zone = ZoneId.systemDefault()
        val startMillis = fromDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = fromDate.plusDays(days).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        val all = queryInstances(startMillis, endMillis)
        val grouped = linkedMapOf<LocalDate, MutableList<CalendarEventItem>>()
        all.forEach { ev ->
            val evDate = if (ev.allDay) {
                Instant.ofEpochMilli(ev.startMillis).atZone(ZoneOffset.UTC).toLocalDate()
            } else {
                Instant.ofEpochMilli(ev.startMillis).atZone(zone).toLocalDate()
            }
            if (!evDate.isBefore(fromDate) && evDate.isBefore(fromDate.plusDays(days))) {
                grouped.getOrPut(evDate) { mutableListOf() }.add(ev)
            }
        }
        grouped
    }

    private fun queryInstances(startMillis: Long, endMillis: Long): List<CalendarEventItem> {
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMillis)
        ContentUris.appendId(builder, endMillis)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.DISPLAY_COLOR
        )

        val events = mutableListOf<CalendarEventItem>()
        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.ALL_DAY} DESC, ${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
                val colorIdx = cursor.getColumnIndex(CalendarContract.Instances.DISPLAY_COLOR)

                while (cursor.moveToNext()) {
                    val title = cursor.getString(titleIdx)?.takeIf { it.isNotBlank() } ?: "(제목 없음)"
                    val colorInt = if (colorIdx >= 0) cursor.getInt(colorIdx) else 0
                    events.add(
                        CalendarEventItem(
                            id = cursor.getLong(idIdx),
                            title = title,
                            startMillis = cursor.getLong(beginIdx),
                            endMillis = cursor.getLong(endIdx),
                            allDay = cursor.getInt(allDayIdx) == 1,
                            location = cursor.getString(locIdx).orEmpty(),
                            displayColor = colorInt
                        )
                    )
                }
            }
        }
        return events
    }
}

/**
 * Builds a Sunday-first 7-column calendar matrix for [yearMonth].
 * Leading/trailing padding slots outside [yearMonth] are represented as null.
 */
fun buildMonthCalendarCells(yearMonth: YearMonth): List<LocalDate?> {
    val firstDay = yearMonth.atDay(1)
    // DayOfWeek.SUNDAY has value 7 -> column 0; MONDAY (1) -> 1 .. SATURDAY (6) -> 6
    val leadingBlanks = firstDay.dayOfWeek.value % 7
    val daysInMonth = yearMonth.lengthOfMonth()
    val totalSlots = ((leadingBlanks + daysInMonth + 6) / 7) * 7
    return List(totalSlots) { index ->
        val dayNum = index - leadingBlanks + 1
        if (dayNum in 1..daysInMonth) yearMonth.atDay(dayNum) else null
    }
}

