package com.kimjiahn.calendarwallpaper.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import com.kimjiahn.calendarwallpaper.data.CalendarInfo
import com.kimjiahn.calendarwallpaper.ui.theme.LocalAppColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailSheet(
    event: CalendarEvent,
    calendars: List<CalendarInfo>,
    onDismiss: () -> Unit,
    onEdit: (CalendarEvent) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val colors = LocalAppColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmDelete by remember { mutableStateOf(false) }
    val calendarName = calendars.find { it.id == event.calendarId }?.displayName ?: ""
    val zone = ZoneId.systemDefault()
    val fmt = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm")
    val fmtDate = DateTimeFormatter.ofPattern("yyyy.MM.dd")
    val timeText = when {
        event.allDay -> event.startDate.format(fmtDate) +
            if (event.isMultiDay) " ~ ${event.endDate.format(fmtDate)}" else ""
        else -> Instant.ofEpochMilli(event.startMillis).atZone(zone).format(fmt) +
            " ~ " + Instant.ofEpochMilli(event.endMillis).atZone(zone).format(fmt)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(event.title, color = colors.primary, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            Text(timeText, color = colors.secondary, fontSize = 13.sp)
            if (calendarName.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(calendarName, color = colors.secondary, fontSize = 13.sp)
            }
            Spacer(Modifier.height(24.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onEdit(event) },
                    modifier = Modifier.weight(1f),
                ) { Text("수정", color = colors.primary) }
                Spacer(Modifier.weight(0.1f))
                if (confirmDelete) {
                    Button(
                        onClick = { onDelete(event.id); onDismiss() },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.holiday),
                        modifier = Modifier.weight(1f),
                    ) { Text("정말 삭제") }
                } else {
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.weight(1f),
                    ) { Text("삭제", color = colors.holiday) }
                }
            }
        }
    }
}
