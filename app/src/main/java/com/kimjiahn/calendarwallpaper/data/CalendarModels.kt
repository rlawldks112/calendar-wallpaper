package com.kimjiahn.calendarwallpaper.data

import java.time.LocalDate

data class CalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val accountType: String,
    val color: Int,
    val isHoliday: Boolean,
    val accessLevel: Int,
) {
    val isWritable: Boolean get() = accessLevel >= 500  // CAL_ACCESS_CONTRIBUTOR
}

data class CalendarEvent(
    val id: Long,
    val title: String,
    val calendarId: Long,
    val color: Int,
    val startDate: LocalDate,
    val endDate: LocalDate,   // inclusive
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val isHoliday: Boolean,
) {
    val isMultiDay: Boolean get() = endDate > startDate
}

// 한 주 안에서 멀티데이 이벤트가 차지하는 슬롯
data class WeekEventSlot(
    val event: CalendarEvent,
    val displayStart: LocalDate,  // 주 내에서 실제 그릴 시작일
    val displayEnd: LocalDate,    // 주 내에서 실제 그릴 종료일
    val row: Int,                 // 0 or 1; -1 = overflow (+표시)
    val continueLeft: Boolean,    // 이전 주에서 이어짐
    val continueRight: Boolean,   // 다음 주로 이어짐
)

data class MonthData(
    val year: Int,
    val month: Int,         // 1-12
    val today: LocalDate,
    val events: List<CalendarEvent>,
    val holidayDates: Set<LocalDate>,
)

data class MisplacedTodoInfo(
    val id: Long,
    val title: String,
    val dateStr: String,   // "YYYY-MM-DD"
)
