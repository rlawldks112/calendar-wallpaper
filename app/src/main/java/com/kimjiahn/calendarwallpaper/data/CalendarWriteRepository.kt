package com.kimjiahn.calendarwallpaper.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import android.util.Log

private const val TAG = "CalendarWallpaper"

class CalendarWriteRepository(private val context: Context) {

    fun insertEvent(
        title: String,
        allDay: Boolean,
        startMs: Long,
        endMs: Long,
        calendarId: Long,
        color: Int?,
        location: String = "",
        notes: String = "",
    ): Long {
        val values = buildEventValues(title, allDay, startMs, endMs, calendarId, color, location, notes)
        return try {
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            val id = if (uri != null) ContentUris.parseId(uri) else -1L
            Log.i(TAG, "insertEvent: id=$id title='$title' calId=$calendarId allDay=$allDay")
            id
        } catch (e: Exception) {
            Log.e(TAG, "insertEvent failed", e)
            -1L
        }
    }

    fun updateEvent(
        id: Long,
        title: String,
        allDay: Boolean,
        startMs: Long,
        endMs: Long,
        calendarId: Long,
        color: Int?,
        location: String = "",
        notes: String = "",
    ) {
        val values = buildEventValues(title, allDay, startMs, endMs, calendarId, color, location, notes)
        try {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)
            context.contentResolver.update(uri, values, null, null)
            Log.i(TAG, "updateEvent: id=$id title='$title'")
        } catch (e: Exception) {
            Log.e(TAG, "updateEvent failed", e)
        }
    }

    private fun buildEventValues(
        title: String, allDay: Boolean,
        startMs: Long, endMs: Long,
        calendarId: Long, color: Int?,
        location: String, notes: String,
    ): ContentValues = ContentValues().apply {
        put(CalendarContract.Events.TITLE, title)
        put(CalendarContract.Events.CALENDAR_ID, calendarId)
        put(CalendarContract.Events.ALL_DAY, if (allDay) 1 else 0)
        put(CalendarContract.Events.DTSTART, startMs)
        put(CalendarContract.Events.DTEND, endMs)
        if (allDay) {
            put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
        } else {
            put(CalendarContract.Events.EVENT_TIMEZONE, java.util.TimeZone.getDefault().id)
        }
        if (location.isNotBlank()) put(CalendarContract.Events.EVENT_LOCATION, location)
        if (notes.isNotBlank()) put(CalendarContract.Events.DESCRIPTION, notes)
        if (color != null) put(CalendarContract.Events.EVENT_COLOR, color)
    }

    fun deleteEvent(id: Long) {
        try {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)
            context.contentResolver.delete(uri, null, null)
        } catch (e: Exception) {
            Log.e(TAG, "deleteEvent failed", e)
        }
    }

    /** access_level >= 500(CONTRIBUTOR)인 캘린더만 반환. visible/sync 조건 없음. */
    fun getWritableCalendars(context: Context): List<CalendarInfo> =
        CalendarRepository(context).getCalendars().filter { it.isWritable }

    /**
     * 앱이 이전에 자동 생성한 로컬 "Todo" 캘린더가 있으면 이벤트까지 모두 삭제.
     * @return 삭제했으면 true, 없으면 false
     */
    fun deleteLocalTodoCalendarIfExists(context: Context): Boolean {
        val id = findLocalTodoCalendar(context)
        if (id == -1L) {
            Log.d(TAG, "deleteLocalTodoCalendar: not found")
            return false
        }
        try {
            // 해당 캘린더의 이벤트 모두 삭제
            context.contentResolver.delete(
                CalendarContract.Events.CONTENT_URI,
                "${CalendarContract.Events.CALENDAR_ID} = $id",
                null,
            )
            // 캘린더 삭제 (CALLER_IS_SYNCADAPTER 필수)
            val accountName = "todo_local"
            val uri = ContentUris.withAppendedId(CalendarContract.Calendars.CONTENT_URI, id)
                .buildUpon()
                .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, accountName)
                .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
                .build()
            val deleted = context.contentResolver.delete(uri, null, null)
            Log.i(TAG, "deleteLocalTodoCalendar: id=$id deleted=$deleted")
            return deleted > 0
        } catch (e: Exception) {
            Log.e(TAG, "deleteLocalTodoCalendar failed", e)
            return false
        }
    }

    private fun findLocalTodoCalendar(context: Context): Long {
        val projection = arrayOf(CalendarContract.Calendars._ID)
        return try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.ACCOUNT_TYPE} = ? AND ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} = ?",
                arrayOf(CalendarContract.ACCOUNT_TYPE_LOCAL, "Todo"),
                null,
            )?.use { c -> if (c.moveToFirst()) c.getLong(0) else -1L } ?: -1L
        } catch (e: Exception) {
            Log.e(TAG, "findLocalTodoCalendar failed", e)
            -1L
        }
    }

    fun getCalendarColors(calendarId: Long): List<Int> {
        val result = mutableListOf<Int>()
        val projection = arrayOf(CalendarContract.Colors.COLOR)
        try {
            context.contentResolver.query(
                CalendarContract.Colors.CONTENT_URI,
                projection,
                "${CalendarContract.Colors.ACCOUNT_NAME} = (SELECT ${CalendarContract.Calendars.ACCOUNT_NAME} FROM calendars WHERE ${CalendarContract.Calendars._ID} = $calendarId) AND ${CalendarContract.Colors.COLOR_TYPE} = ${CalendarContract.Colors.TYPE_EVENT}",
                null, null,
            )?.use { cursor ->
                while (cursor.moveToNext()) result += cursor.getInt(0)
            }
        } catch (_: Exception) {}
        return result.ifEmpty {
            listOf(0xFF4285F4, 0xFF33B679, 0xFF8E24AA, 0xFFE67C73,
                0xFFF6BF26, 0xFF039BE5, 0xFF616161, 0xFF3F51B5).map { it.toInt() }
        }
    }
}
