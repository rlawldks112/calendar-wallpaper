package com.kimjiahn.calendarwallpaper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import com.kimjiahn.calendarwallpaper.ui.theme.LocalAppColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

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
        if (events.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                Text("No events", color = colors.dim, fontSize = 14.sp)
            }
            return@Column
        }

        events.forEach { event ->
            val isHighlight = event.id == highlightId
            val isPast = !event.allDay && !event.isMultiDay && event.endMillis <= nowMs

            val textColor = when {
                isPast -> colors.dim
                isHighlight -> colors.primary
                else -> colors.secondary
            }

            val timeLabel = when {
                event.allDay || event.isMultiDay -> {
                    if (event.isMultiDay) {
                        val day = selectedDate.toEpochDay() - event.startDate.toEpochDay() + 1
                        val total = event.endDate.toEpochDay() - event.startDate.toEpochDay() + 1
                        "All day ${day}/${total}"
                    } else "All day"
                }
                else -> java.time.Instant.ofEpochMilli(event.startMillis)
                    .atZone(java.time.ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("HH:mm"))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clickable { onEventClick(event) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 강조 점 (6dp, 항상 자리 차지)
                Box(modifier = Modifier.size(6.dp)) {
                    if (isHighlight) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(colors.primary),
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))

                // 시간 칸 (56dp 고정)
                Text(
                    text = timeLabel,
                    color = textColor,
                    fontSize = 16.sp,
                    maxLines = 1,
                    modifier = Modifier.width(56.dp),
                )
                Spacer(Modifier.width(16.dp))

                // 제목
                Text(
                    text = event.title,
                    color = textColor,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
