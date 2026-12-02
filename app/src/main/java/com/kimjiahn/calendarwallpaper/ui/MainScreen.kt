package com.kimjiahn.calendarwallpaper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import com.kimjiahn.calendarwallpaper.ui.theme.LocalAppColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class AppScreen { MAIN, ADD_EDIT, ADD_TODO, SETTINGS }

@Composable
fun AppRoot(
    viewModel: MainViewModel,
    onApplyWallpaper: () -> Unit,
) {
    var screen by remember { mutableStateOf(AppScreen.MAIN) }
    var editingEvent by remember { mutableStateOf<CalendarEvent?>(null) }
    var addDate by remember { mutableStateOf(LocalDate.now()) }

    val colors = LocalAppColors.current
    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        when (screen) {
            AppScreen.MAIN -> MainScreen(
                viewModel = viewModel,
                onNavigateToAdd = { date, isTodo ->
                    addDate = date
                    editingEvent = null
                    screen = if (isTodo) AppScreen.ADD_TODO else AppScreen.ADD_EDIT
                },
                onNavigateToEdit = { event ->
                    editingEvent = event
                    screen = AppScreen.ADD_EDIT
                },
                onNavigateToSettings = { screen = AppScreen.SETTINGS },
            )
            AppScreen.ADD_EDIT -> {
                val state by viewModel.state.collectAsState()
                val lastUsed = viewModel.prefs.lastUsedCalendarId
                val selectedIds = viewModel.prefs.selectedCalendarIds
                val defaultCalendarId = remember(state.writableCalendars) {
                    val pool = state.writableCalendars
                    val lastUsedValid = pool.any { it.id == lastUsed } &&
                        (selectedIds.isEmpty() || lastUsed in selectedIds)
                    when {
                        editingEvent != null -> editingEvent!!.calendarId
                        lastUsedValid -> lastUsed
                        else -> pool.firstOrNull { it.accountType == "com.google" }?.id
                            ?: pool.firstOrNull()?.id ?: -1L
                    }
                }
                AddEditEventScreen(
                    initialDate = addDate,
                    editEvent = editingEvent,
                    calendars = state.writableCalendars,
                    defaultCalendarId = defaultCalendarId,
                    onSave = { title, allDay, startMs, endMs, calId, color, location, notes ->
                        viewModel.saveEvent(
                            editId = editingEvent?.id,
                            title = title, allDay = allDay,
                            startMs = startMs, endMs = endMs,
                            calendarId = calId, color = color,
                            location = location, notes = notes,
                            onDone = { screen = AppScreen.MAIN },
                        )
                    },
                    onCancel = { screen = AppScreen.MAIN },
                )
            }
            AppScreen.ADD_TODO -> {
                AddTodoScreen(
                    initialDate = addDate,
                    onSave = { title, date ->
                        viewModel.addTodo(title, date)
                        screen = AppScreen.MAIN
                    },
                    onCancel = { screen = AppScreen.MAIN },
                )
            }
            AppScreen.SETTINGS -> {
                val state by viewModel.state.collectAsState()
                SettingsScreen(
                    prefs = viewModel.prefs,
                    allCalendars = state.allCalendars,
                    onApplyWallpaper = onApplyWallpaper,
                    onBack = {
                        viewModel.loadMonth()
                        screen = AppScreen.MAIN
                    },
                )
            }
        }
    }
}

@Composable
private fun MainScreen(
    viewModel: MainViewModel,
    onNavigateToAdd: (LocalDate, Boolean) -> Unit,
    onNavigateToEdit: (CalendarEvent) -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val colors = LocalAppColors.current
    var detailEvent by remember { mutableStateOf<CalendarEvent?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val monthData = state.monthData
    val selectedDate = state.selectedDate
    val activeTab = state.activeTab

    val monthName = remember(state.visibleMonth) {
        state.visibleMonth.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)
    }
    val dateLabel = remember(selectedDate) {
        selectedDate.format(DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH))
    }
    val todayTodoCompletion = state.todoCompletionByDate[selectedDate]
    val todoProgressText = todayTodoCompletion?.let { (done, total) ->
        val pct = if (total > 0) (done * 100 / total) else 0
        "$done/$total · $pct%"
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            IconButton(
                onClick = onNavigateToSettings,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Icon(Icons.Default.Settings, contentDescription = "설정", tint = colors.secondary)
            }
        }

        // 헤더: 날짜 | Events | Todo | [진행률] | +
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(dateLabel, color = colors.primary, fontSize = 15.sp)
            Spacer(Modifier.width(16.dp))
            TabLabel(
                text = "Events",
                selected = activeTab == MainTab.EVENTS,
                colors = colors,
                onClick = { viewModel.setTab(MainTab.EVENTS) },
            )
            Spacer(Modifier.width(12.dp))
            TabLabel(
                text = "Todo",
                selected = activeTab == MainTab.TODO,
                colors = colors,
                onClick = { viewModel.setTab(MainTab.TODO) },
            )
            if (activeTab == MainTab.TODO && todoProgressText != null) {
                Spacer(Modifier.width(8.dp))
                Text(todoProgressText, color = colors.secondary, fontSize = 11.sp)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                onNavigateToAdd(selectedDate, activeTab == MainTab.TODO)
            }) {
                Icon(Icons.Default.Add, contentDescription = "추가", tint = colors.primary)
            }
        }

        // 목록 영역 고정 160dp (4줄 × 40dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .padding(horizontal = 16.dp)
                .clip(RectangleShape),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                if (activeTab == MainTab.EVENTS) {
                    EventListSection(
                        events = state.selectedDayEvents,
                        selectedDate = selectedDate,
                        onEventClick = { detailEvent = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    TodoListSection(
                        todos = state.selectedDayTodos,
                        onToggle = { viewModel.toggleTodo(it) },
                        onDelete = { item ->
                            viewModel.deleteTodo(item)
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = "삭제됨",
                                    actionLabel = "실행 취소",
                                    duration = SnackbarDuration.Short,
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.undoDelete(item)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            // 넘칠 때 하단 페이드
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.background.copy(alpha = 0f),
                                colors.background,
                            ),
                        ),
                    ),
            )
        }

        // 달력 섹션: 셀 절반(32dp) 위로 올림
        Column(modifier = Modifier.offset(y = (-32).dp)) {
            Text(
                text = monthName,
                color = colors.primary,
                fontSize = 22.sp,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable { viewModel.goToToday() },
            )

            if (monthData != null) {
                CalendarGridView(
                    monthData = monthData,
                    selectedDate = selectedDate,
                    activeTab = activeTab,
                    todoCompletionByDate = state.todoCompletionByDate,
                    todoProgressStyle = viewModel.prefs.todoProgressStyle,
                    onDayClick = { viewModel.selectDate(it) },
                    onDayLongClick = { onNavigateToAdd(it, activeTab == MainTab.TODO) },
                    onAdjacentDayClick = { viewModel.goToDate(it) },
                    onSwipeLeft = { viewModel.nextMonth() },
                    onSwipeRight = { viewModel.prevMonth() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                )
            }
        }
    }  // end Column

    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter),
        snackbar = { data ->
            Snackbar(
                snackbarData = data,
                containerColor = LocalAppColors.current.surface,
                contentColor = LocalAppColors.current.primary,
                actionColor = LocalAppColors.current.primary,
            )
        },
    )
    }  // end Box

    // 일정 상세 하단 시트
    detailEvent?.let { event ->
        EventDetailSheet(
            event = event,
            calendars = state.writableCalendars,
            onDismiss = { detailEvent = null },
            onEdit = { e -> detailEvent = null; onNavigateToEdit(e) },
            onDelete = { id -> viewModel.deleteEvent(id); detailEvent = null },
        )
    }

    // My calendar에 잘못 저장된 할 일 목록 다이얼로그 (일회성)
    if (state.misplacedTodos.isNotEmpty()) {
        val colors2 = LocalAppColors.current
        AlertDialog(
            onDismissRequest = { viewModel.dismissMisplacedTodos() },
            title = {
                Text("My calendar에서 발견된 종일 이벤트", color = colors2.primary, fontSize = 15.sp)
            },
            text = {
                Column {
                    Text(
                        "이전 버전에서 할 일로 추가됐을 가능성이 있습니다.\n직접 확인 후 삼성 캘린더에서 삭제하세요.",
                        color = colors2.secondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(state.misplacedTodos) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(item.title, color = colors2.primary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Text(item.dateStr, color = colors2.dim, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissMisplacedTodos() }) {
                    Text("확인", color = colors2.primary)
                }
            },
            containerColor = colors2.surface,
        )
    }
}

@Composable
private fun TabLabel(
    text: String,
    selected: Boolean,
    colors: com.kimjiahn.calendarwallpaper.ui.theme.AppColors,
    onClick: () -> Unit,
) {
    val lineColor = colors.primary
    Box(
        modifier = Modifier
            .clickable(onClick = onClick)
            .let { m ->
                if (selected) m.drawBehind {
                    val strokeW = 1.5.dp.toPx()
                    drawLine(
                        color = lineColor,
                        start = androidx.compose.ui.geometry.Offset(0f, size.height + strokeW),
                        end = androidx.compose.ui.geometry.Offset(size.width, size.height + strokeW),
                        strokeWidth = strokeW,
                    )
                } else m
            },
    ) {
        Text(
            text = text,
            color = if (selected) colors.primary else colors.secondary,
            fontSize = 14.sp,
        )
    }
}
