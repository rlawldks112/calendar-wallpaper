package com.kimjiahn.calendarwallpaper.data

import android.content.Context
import com.kimjiahn.calendarwallpaper.worker.PREFS_NAME

private const val KEY_LAST_USED_CALENDAR_ID = "last_used_calendar_id"
private const val KEY_TODO_PROGRESS_STYLE = "todo_progress_style"
private const val KEY_SELECTED_CALENDAR_IDS = "selected_calendar_ids"
private const val KEY_MISPLACED_TODOS_CHECKED = "misplaced_todos_checked"
private const val KEY_TODO_CALENDAR_CLEANED = "todo_calendar_cleaned"

enum class TodoProgressStyle { RING, BAR }

class PreferencesRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var lastUsedCalendarId: Long
        get() = prefs.getLong(KEY_LAST_USED_CALENDAR_ID, 6L)
        set(v) = prefs.edit().putLong(KEY_LAST_USED_CALENDAR_ID, v).apply()

    var todoProgressStyle: TodoProgressStyle
        get() = if (prefs.getString(KEY_TODO_PROGRESS_STYLE, "ring") == "bar") TodoProgressStyle.BAR else TodoProgressStyle.RING
        set(v) = prefs.edit().putString(KEY_TODO_PROGRESS_STYLE, if (v == TodoProgressStyle.BAR) "bar" else "ring").apply()

    /**
     * 앱에서 표시할 캘린더 ID 집합. 빈 Set = 전체 표시.
     * 기본값: setOf(6L) — Google Calendar
     */
    var selectedCalendarIds: Set<Long>
        get() {
            val raw = prefs.getString(KEY_SELECTED_CALENDAR_IDS, "6") ?: "6"
            return if (raw.isBlank()) emptySet()
            else raw.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
        }
        set(v) = prefs.edit()
            .putString(KEY_SELECTED_CALENDAR_IDS, v.joinToString(","))
            .apply()

    /** My calendar에 잘못 저장된 할 일 목록 확인 완료 여부 */
    var misplacedTodosChecked: Boolean
        get() = prefs.getBoolean(KEY_MISPLACED_TODOS_CHECKED, false)
        set(v) = prefs.edit().putBoolean(KEY_MISPLACED_TODOS_CHECKED, v).apply()

    /** 로컬 "Todo" CalendarContract 캘린더 삭제 완료 여부 */
    var todoCalendarCleaned: Boolean
        get() = prefs.getBoolean(KEY_TODO_CALENDAR_CLEANED, false)
        set(v) = prefs.edit().putBoolean(KEY_TODO_CALENDAR_CLEANED, v).apply()
}
