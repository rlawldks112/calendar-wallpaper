package com.kimjiahn.calendarwallpaper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import com.kimjiahn.calendarwallpaper.data.CalendarInfo
import com.kimjiahn.calendarwallpaper.ui.theme.LocalAppColors
import com.kimjiahn.calendarwallpaper.ui.theme.toPastelColor
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditEventScreen(
    initialDate: LocalDate,
    editEvent: CalendarEvent?,
    calendars: List<CalendarInfo>,
    defaultCalendarId: Long,
    onSave: (title: String, allDay: Boolean, startMs: Long, endMs: Long, calendarId: Long, color: Int?, location: String, notes: String) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalAppColors.current
    val zone = ZoneId.systemDefault()
    val fmtDate = DateTimeFormatter.ofPattern("yyyy.MM.dd")
    val fmtTime = DateTimeFormatter.ofPattern("HH:mm")

    var title by remember { mutableStateOf(editEvent?.title ?: "") }
    var allDay by remember { mutableStateOf(editEvent?.allDay ?: true) }
    var startDate by remember { mutableStateOf(editEvent?.startDate ?: initialDate) }
    var startTime by remember { mutableStateOf(if (editEvent != null && !editEvent.allDay) LocalDateTime.ofInstant(Instant.ofEpochMilli(editEvent.startMillis), zone).toLocalTime() else LocalTime.of(9, 0)) }
    var endDate by remember { mutableStateOf(editEvent?.endDate ?: initialDate) }
    var endTime by remember { mutableStateOf(if (editEvent != null && !editEvent.allDay) LocalDateTime.ofInstant(Instant.ofEpochMilli(editEvent.endMillis), zone).toLocalTime() else LocalTime.of(10, 0)) }
    // remember(calendars): 목록이 로드된 뒤에 기본값 재계산 (로딩 레이스 방지)
    var selectedCalendarId by remember(calendars) {
        mutableLongStateOf(
            if (editEvent != null) editEvent.calendarId
            else defaultCalendarId.takeIf { it != -1L && calendars.any { c -> c.id == it } }
                ?: calendars.firstOrNull { it.id == 1L }?.id
                ?: calendars.firstOrNull()?.id ?: -1L
        )
    }
    var selectedColor by remember { mutableStateOf<Int?>(null) }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showCalendarPicker by remember { mutableStateOf(false) }

    // 고정 팔레트: 파스텔 계열 + 회색 (색 미지정 → 회색으로 표시됨)
    val colorPalette = remember {
        listOf(
            0xFF4285F4.toInt(),  // blue
            0xFF33B679.toInt(),  // green
            0xFF8E24AA.toInt(),  // purple
            0xFFE67C73.toInt(),  // red/pink
            0xFFF6BF26.toInt(),  // yellow
            0xFF039BE5.toInt(),  // light blue
            0xFF3F51B5.toInt(),  // indigo
            0xFF808080.toInt(),  // gray
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCancel) { Text("취소", color = colors.secondary) }
            Text(if (editEvent != null) "일정 수정" else "일정 추가", color = colors.primary, fontSize = 16.sp)
            TextButton(
                onClick = {
                    if (title.isBlank()) return@TextButton
                    val startMs = if (allDay) startDate.atStartOfDay(zone).toInstant().toEpochMilli()
                    else startDate.atTime(startTime).atZone(zone).toInstant().toEpochMilli()
                    val endMs = if (allDay) endDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    else endDate.atTime(endTime).atZone(zone).toInstant().toEpochMilli()
                    onSave(title, allDay, startMs, endMs, selectedCalendarId, selectedColor, location, notes)
                },
            ) { Text("저장", color = colors.primary) }
        }
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = title, onValueChange = { title = it },
            label = { Text("제목") },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.primary,
                unfocusedTextColor = colors.primary,
                cursorColor = colors.primary,
                focusedBorderColor = colors.secondary,
                unfocusedBorderColor = colors.dim,
                focusedLabelColor = colors.secondary,
                unfocusedLabelColor = colors.secondary,
            ),
        )
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("종일", color = colors.primary, fontSize = 14.sp)
            Switch(checked = allDay, onCheckedChange = { allDay = it })
        }
        Spacer(Modifier.height(12.dp))

        // 시작
        Row(
            modifier = Modifier.fillMaxWidth().clickable { showStartDatePicker = true }.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("시작", color = colors.secondary, fontSize = 13.sp)
            Text(
                startDate.format(fmtDate) + if (!allDay) "  ${startTime.format(fmtTime)}" else "",
                color = colors.primary, fontSize = 13.sp,
            )
        }
        // 종료
        Row(
            modifier = Modifier.fillMaxWidth().clickable { showEndDatePicker = true }.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("종료", color = colors.secondary, fontSize = 13.sp)
            Text(
                endDate.format(fmtDate) + if (!allDay) "  ${endTime.format(fmtTime)}" else "",
                color = colors.primary, fontSize = 13.sp,
            )
        }
        Spacer(Modifier.height(12.dp))

        // 캘린더
        Row(
            modifier = Modifier.fillMaxWidth().clickable { showCalendarPicker = true }.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("캘린더", color = colors.secondary, fontSize = 13.sp)
            Text(calendars.find { it.id == selectedCalendarId }?.displayName ?: "", color = colors.primary, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))

        // 색 선택 (파스텔 + 회색, 선택 없으면 회색으로 표시됨)
        Text("색", color = colors.secondary, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        val half = colorPalette.size / 2
        listOf(colorPalette.take(half), colorPalette.drop(half)).forEach { rowColors ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowColors.forEach { argb ->
                    val pastel = remember(argb) { toPastelColor(argb) }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(pastel)
                            .then(
                                if (selectedColor == argb) Modifier.border(2.dp, Color.White, CircleShape)
                                else Modifier,
                            )
                            .clickable { selectedColor = if (selectedColor == argb) null else argb },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = location, onValueChange = { location = it },
            label = { Text("장소") },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.primary,
                unfocusedTextColor = colors.primary,
                cursorColor = colors.primary,
                focusedBorderColor = colors.secondary,
                unfocusedBorderColor = colors.dim,
                focusedLabelColor = colors.secondary,
                unfocusedLabelColor = colors.secondary,
            ),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = notes, onValueChange = { notes = it },
            label = { Text("메모") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.primary,
                unfocusedTextColor = colors.primary,
                cursorColor = colors.primary,
                focusedBorderColor = colors.secondary,
                unfocusedBorderColor = colors.dim,
                focusedLabelColor = colors.secondary,
                unfocusedLabelColor = colors.secondary,
            ),
        )
        Spacer(Modifier.height(32.dp))
    }

    // Date pickers
    if (showStartDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = startDate.atStartOfDay(zone).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let {
                        startDate = Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate()
                    }
                    showStartDatePicker = false
                    if (!allDay) showStartTimePicker = true
                }) { Text("확인") }
            },
            dismissButton = { TextButton(onClick = { showStartDatePicker = false }) { Text("취소") } },
        ) { DatePicker(state = dpState) }
    }
    if (showEndDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = endDate.atStartOfDay(zone).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let {
                        endDate = Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate()
                    }
                    showEndDatePicker = false
                    if (!allDay) showEndTimePicker = true
                }) { Text("확인") }
            },
            dismissButton = { TextButton(onClick = { showEndDatePicker = false }) { Text("취소") } },
        ) { DatePicker(state = dpState) }
    }
    if (showStartTimePicker) {
        val tpState = rememberTimePickerState(initialHour = startTime.hour, initialMinute = startTime.minute)
        TimePickerDialog(state = tpState, onDismiss = { showStartTimePicker = false }, onConfirm = {
            startTime = LocalTime.of(tpState.hour, tpState.minute)
            showStartTimePicker = false
        })
    }
    if (showEndTimePicker) {
        val tpState = rememberTimePickerState(initialHour = endTime.hour, initialMinute = endTime.minute)
        TimePickerDialog(state = tpState, onDismiss = { showEndTimePicker = false }, onConfirm = {
            endTime = LocalTime.of(tpState.hour, tpState.minute)
            showEndTimePicker = false
        })
    }
    if (showCalendarPicker) {
        Dialog(onDismissRequest = { showCalendarPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface, RoundedCornerShape(12.dp))
                    .padding(16.dp),
            ) {
                calendars.forEach { cal ->
                    Text(
                        cal.displayName,
                        color = if (cal.id == selectedCalendarId) colors.primary else colors.secondary,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedCalendarId = cal.id; showCalendarPicker = false }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    state: TimePickerState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        val colors = LocalAppColors.current
        Column(
            modifier = Modifier
                .background(colors.surface, RoundedCornerShape(12.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TimePicker(state = state)
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss) { Text("취소") }
                TextButton(onClick = onConfirm) { Text("확인") }
            }
        }
    }
}
