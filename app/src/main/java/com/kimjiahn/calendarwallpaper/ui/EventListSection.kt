package com.kimjiahn.calendarwallpaper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import com.kimjiahn.calendarwallpaper.ui.theme.LocalAppColors
import com.kimjiahn.calendarwallpaper.ui.theme.toPastelColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun EventListSection(
    events: List<CalendarEvent>,
    selectedDate: LocalDate,
    onEventClick: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val nowMs = System.currentTimeMillis()
    val isToday = selectedDate == LocalDate.now()

    // 강조 대상: 오늘만, 시간 있는 일정만 (allDay/multiDay 제외)
    val highlightId = remember(events, nowMs) {
        if (!isToday) -1L
        else {
            val timedEvents = events.filter { !it.allDay && !it.isMultiDay }
            timedEvents.firstOrNull { it.startMillis <= nowMs && it.endMillis > nowMs }?.id
                ?: timedEvents.firstOrNull { it.startMillis > nowMs }?.id
                ?: -1L
        }
    }

    Column(modifier = modifier) {
        events.forEach { event ->
            val isHighlight = event.id == highlightId
            val isPast = !event.allDay && !event.isMultiDay && event.endMillis <= nowMs
            val alpha = if (isPast) 0.4f else 1f
            val titleColor = if (isHighlight) colors.primary else colors.secondary
            val pastel = remember(event.color) { toPastelColor(event.color) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(alpha)
                    .clickable { onEventClick(event) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 색 세로 바
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(32.dp)
                        .background(pastel, RoundedCornerShape(2.dp)),
                )
                Spacer(Modifier.width(10.dp))

                // 시간 레이블
                val timeLabel = when {
                    event.allDay || event.isMultiDay -> {
                        if (event.isMultiDay) {
                            val day = selectedDate.toEpochDay() - event.startDate.toEpochDay() + 1
                            val total = event.endDate.toEpochDay() - event.startDate.toEpochDay() + 1
                            "All day  ${day}/${total}일차"
                        } else "All day"
                    }
                    else -> {
                        java.time.Instant.ofEpochMilli(event.startMillis)
                            .atZone(java.time.ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("HH:mm"))
                    }
                }
                Text(
                    text = timeLabel,
                    color = colors.secondary,
                    fontSize = 12.sp,
                    modifier = Modifier.width(72.dp),
                )

                Text(
                    text = event.title,
                    color = titleColor,
                    fontSize = 14.sp,
                    maxLines = 1,
                )
            }
        }
        if (events.isEmpty()) {
            Text(
                "No events",
                color = colors.dim,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}
