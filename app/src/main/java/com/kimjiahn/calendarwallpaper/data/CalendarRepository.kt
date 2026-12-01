package com.kimjiahn.calendarwallpaper.data

import android.content.Context
import android.provider.CalendarContract
import android.util.Log
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private const val TAG = "CalendarWallpaper"

class CalendarRepository(private val context: Context) {

    /** 폰의 모든 캘린더 (visible/sync 무관) */
    fun getCalendars(): List<CalendarInfo> {
        val result = mutableListOf<CalendarInfo>()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
        )
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection, null, null, null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1) ?: ""
                    val account = cursor.getString(2) ?: ""
                    val accountType = cursor.getString(3) ?: ""
                    val color = cursor.getInt(4)
                    val accessLevel = cursor.getInt(5)
                    result += CalendarInfo(
                        id = id,
                        displayName = name,
                        accountName = account,
                        accountType = accountType,
                        color = color,
                        isHoliday = isHolidayCalendar(name, account),
                        accessLevel = accessLevel,
                    )
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "READ_CALENDAR permission not granted")
        } catch (e: Exception) {
            Log.e(TAG, "getCalendars failed", e)
        }
        Log.d(TAG, "getCalendars: ${result.map { "${it.id}:${it.displayName}(${it.accountType})" }}")
        return result
    }

    /**
     * 설정 "표시할 캘린더" 목록용 — 쓰기 가능하고 의미 있는 캘린더만 반환.
     * - account_type: LOCAL, com.osp.app.signin, com.google 만 허용
     * - 공휴일/생일/기념일 제외
     */
    fun getDisplayCalendars(): List<CalendarInfo> {
        val allowed = setOf("LOCAL", "com.osp.app.signin", "com.google")
        return getCalendars().filter { cal ->
            cal.accountType in allowed &&
                cal.isWritable &&
                !cal.isHoliday &&
                !isBirthdayCalendar(cal)
        }
    }

    private fun isBirthdayCalendar(cal: CalendarInfo): Boolean {
        val name = cal.displayName.lowercase()
        return name.contains("birthday") || name.contains("생일") ||
            name.contains("연락처") || cal.accountName.lowercase().contains("birthday")
    }

    private fun isHolidayCalendar(displayName: String, accountName: String): Boolean {
        val name = displayName.lowercase()
        val account = accountName.lowercase()
        return name.contains("휴일") || name.contains("holiday") ||
            name.contains("대한민국") || name.contains("korea") ||
            account.contains("holiday") || account.contains("ko.korean")
    }

    /**
     * @param selectedCalendarIds 화이트리스트. null이면 전체. 빈 Set이면 전체(전체 허용으로 처리).
     */
    fun getMonthData(
        year: Int,
        month: Int,
        selectedCalendarIds: Set<Long>? = null,
    ): MonthData {
        val today = LocalDate.now()
        val monthStart = LocalDate.of(year, month, 1)
        val monthEnd = monthStart.withDayOfMonth(monthStart.lengthOfMonth())
        val queryStart = monthStart.minusDays(7)
        val queryEnd = monthEnd.plusDays(7)

        val events = queryEvents(queryStart, queryEnd, selectedCalendarIds)
        val holidayDates = events.filter { it.isHoliday }.map { it.startDate }.toSet()

        return MonthData(
            year = year,
            month = month,
            today = today,
            events = events.filter { e -> e.startDate <= monthEnd && e.endDate >= monthStart },
            holidayDates = holidayDates,
        )
    }

    fun getTodayAndTomorrowEvents(
        selectedCalendarIds: Set<Long>? = null,
    ): Pair<List<CalendarEvent>, List<CalendarEvent>> {
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val events = queryEvents(today, tomorrow, selectedCalendarIds)

        val todayEvents = events.filter { it.startDate <= today && it.endDate >= today }
            .sortedWith(compareBy({ !it.allDay }, { it.startMillis }))
        val tomorrowEvents = events.filter { it.startDate <= tomorrow && it.endDate >= tomorrow }
            .sortedWith(compareBy({ !it.allDay }, { it.startMillis }))

        return Pair(todayEvents, tomorrowEvents)
    }

    /**
     * My calendar(_id=1)에 잘못 저장됐을 가능성이 있는 종일 이벤트 목록.
     * 이전 버전에서 할 일을 CalendarContract에 저장하다 My calendar에 쌓인 항목을 보여 줄 때 사용.
     */
    fun findPotentiallyMisplacedTodos(): List<MisplacedTodoInfo> {
        val result = mutableListOf<MisplacedTodoInfo>()
        val projection = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
        )
        try {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                "${CalendarContract.Events.CALENDAR_ID} = 1 AND ${CalendarContract.Events.ALL_DAY} = 1 AND ${CalendarContract.Events.DELETED} = 0",
                null,
                "${CalendarContract.Events.DTSTART} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val title = cursor.getString(1) ?: ""
                    val dtStart = cursor.getLong(2)
                    val date = java.time.Instant.ofEpochMilli(dtStart)
                        .atZone(ZoneOffset.UTC).toLocalDate().toString()
                    result += MisplacedTodoInfo(id, title, date)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "findPotentiallyMisplacedTodos failed", e)
        }
        return result
    }

    private fun queryEvents(
        from: LocalDate,
        to: LocalDate,
        selectedCalendarIds: Set<Long>?,      // null 또는 빈 Set = 전체
    ): List<CalendarEvent> {
        val calendars = getCalendars()
        val holidayCalendarIds = calendars.filter { it.isHoliday }.map { it.id }.toSet()

        // 빈 Set은 "전체"로 처리
        val whitelist = selectedCalendarIds?.takeIf { it.isNotEmpty() }

        val events = mutableListOf<CalendarEvent>()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,     // 0
            CalendarContract.Instances.TITLE,        // 1
            CalendarContract.Instances.CALENDAR_ID,  // 2
            CalendarContract.Instances.CALENDAR_COLOR, // 3
            CalendarContract.Instances.BEGIN,        // 4
            CalendarContract.Instances.END,          // 5
            CalendarContract.Instances.ALL_DAY,      // 6
            CalendarContract.Events.EVENT_COLOR,     // 7 null=색 미지정 → gray
        )

        val zone = ZoneId.systemDefault()
        val startMs = from.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        try {
            CalendarContract.Instances.query(
                context.contentResolver, projection, startMs, endMs,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(0)
                    val title = cursor.getString(1) ?: ""
                    val calendarId = cursor.getLong(2)
                    // EVENT_COLOR(7): 명시적으로 지정된 경우만 사용, 없으면 gray
                    val color = if (!cursor.isNull(7) && cursor.getInt(7) != 0)
                        cursor.getInt(7)
                    else
                        0xFF808080.toInt()
                    val beginMs = cursor.getLong(4)
                    val endMs2 = cursor.getLong(5)
                    val allDay = cursor.getInt(6) == 1

                    // 화이트리스트 (null/빈=전체)
                    if (whitelist != null && calendarId !in whitelist) continue

                    val (startDate, endDate) = if (allDay) {
                        val s = java.time.Instant.ofEpochMilli(beginMs).atZone(ZoneOffset.UTC).toLocalDate()
                        val e = java.time.Instant.ofEpochMilli(endMs2 - 1).atZone(ZoneOffset.UTC).toLocalDate()
                        Pair(s, e)
                    } else {
                        val s = java.time.Instant.ofEpochMilli(beginMs).atZone(zone).toLocalDate()
                        val e = java.time.Instant.ofEpochMilli(endMs2 - 1).atZone(zone).toLocalDate()
                        Pair(s, e)
                    }

                    events += CalendarEvent(
                        id = eventId,
                        title = title,
                        calendarId = calendarId,
                        color = color,
                        startDate = startDate,
                        endDate = endDate,
                        startMillis = beginMs,
                        endMillis = endMs2,
                        allDay = allDay,
                        isHoliday = calendarId in holidayCalendarIds,
                    )
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "READ_CALENDAR permission not granted")
        } catch (e: Exception) {
            Log.e(TAG, "queryEvents failed", e)
        }

        return events.distinctBy { it.id }
    }
}
