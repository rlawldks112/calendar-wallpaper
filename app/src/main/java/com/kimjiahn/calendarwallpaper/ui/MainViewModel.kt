package com.kimjiahn.calendarwallpaper.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kimjiahn.calendarwallpaper.CalendarWallpaperApp
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import com.kimjiahn.calendarwallpaper.widget.TodoWidgetProvider
import com.kimjiahn.calendarwallpaper.data.CalendarInfo
import com.kimjiahn.calendarwallpaper.data.CalendarRepository
import com.kimjiahn.calendarwallpaper.data.CalendarWriteRepository
import com.kimjiahn.calendarwallpaper.data.MisplacedTodoInfo
import com.kimjiahn.calendarwallpaper.data.MonthData
import com.kimjiahn.calendarwallpaper.data.PreferencesRepository
import com.kimjiahn.calendarwallpaper.data.TodoRepository
import com.kimjiahn.calendarwallpaper.data.db.TodoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class MainTab { EVENTS, TODO }

data class MainUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val visibleMonth: YearMonth = YearMonth.now(),
    val activeTab: MainTab = MainTab.EVENTS,
    val monthData: MonthData? = null,
    val selectedDayEvents: List<CalendarEvent> = emptyList(),
    val selectedDayTodos: List<TodoItem> = emptyList(),
    val todoCompletionByDate: Map<LocalDate, Pair<Int, Int>> = emptyMap(),
    val allCalendars: List<CalendarInfo> = emptyList(),
    val writableCalendars: List<CalendarInfo> = emptyList(),
    val isLoading: Boolean = false,
    val misplacedTodos: List<MisplacedTodoInfo> = emptyList(),
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val calRepo = CalendarRepository(app)
    private val writeRepo = CalendarWriteRepository(app)
    val prefs = PreferencesRepository(app)

    private val db = (app as CalendarWallpaperApp).database
    private val todoRepo = TodoRepository(db.todoDao())

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private var _cachedTodos: List<TodoItem> = emptyList()
    private var todoObserverJob: Job? = null

    init {
        loadMonth(YearMonth.now())
        loadCalendars()
        cleanupTodoCalendarOnce()
    }

    fun loadMonth(month: YearMonth = _state.value.visibleMonth) {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isLoading = true, visibleMonth = month) }

            val selectedIds = prefs.selectedCalendarIds
            val whitelist: Set<Long>? = selectedIds.takeIf { it.isNotEmpty() }

            val monthData = calRepo.getMonthData(month.year, month.monthValue, whitelist)
            val selDate = _state.value.selectedDate

            _state.update { s ->
                s.copy(
                    monthData = monthData,
                    isLoading = false,
                ).withSelectedDate(selDate, monthData)
            }
        }

        // Room Flow: 월이 바뀌면 todo 구독 재시작
        todoObserverJob?.cancel()
        todoObserverJob = viewModelScope.launch {
            todoRepo.getTodosForMonth(month.year, month.monthValue).collectLatest { todos ->
                _cachedTodos = todos
                val byDate = buildTodoCompletionMap(todos)
                val selDate = _state.value.selectedDate
                _state.update { it.copy(
                    todoCompletionByDate = byDate,
                    selectedDayTodos = todos.filter { t -> t.date == selDate },
                )}
            }
        }
    }

    fun selectDate(date: LocalDate) {
        val monthData = _state.value.monthData ?: run {
            _state.update { it.copy(
                selectedDate = date,
                selectedDayTodos = _cachedTodos.filter { t -> t.date == date },
            )}
            return
        }
        _state.update { it.copy(selectedDate = date).withSelectedDate(date, monthData) }
    }

    fun prevMonth() = loadMonth(_state.value.visibleMonth.minusMonths(1))
    fun nextMonth() = loadMonth(_state.value.visibleMonth.plusMonths(1))

    fun goToToday() {
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        if (month != _state.value.visibleMonth) {
            loadMonth(month)
        }
        _state.update { it.copy(selectedDate = today) }
    }

    /** 이전/다음 달 날짜 탭 시: 해당 달로 이동하면서 그 날짜 선택 */
    fun goToDate(date: LocalDate) {
        _state.update { it.copy(selectedDate = date) }
        loadMonth(YearMonth.from(date))
    }

    fun setTab(tab: MainTab) = _state.update { it.copy(activeTab = tab) }

    // ── Todo (Room) ──────────────────────────────────────────────────────────

    fun addTodo(title: String, date: LocalDate) {
        viewModelScope.launch {
            todoRepo.addTodo(title, date)
            notifyWidgets()
        }
    }

    fun toggleTodo(item: TodoItem) {
        viewModelScope.launch {
            todoRepo.toggleTodo(item)
            notifyWidgets()
        }
    }

    fun deleteTodo(item: TodoItem) {
        viewModelScope.launch {
            todoRepo.deleteTodo(item)
            notifyWidgets()
        }
    }

    fun undoDelete(item: TodoItem) {
        viewModelScope.launch {
            todoRepo.addTodoItem(item)
            notifyWidgets()
        }
    }

    private fun notifyWidgets() {
        TodoWidgetProvider.notifyAll(getApplication())
    }

    // ── Calendar Events ──────────────────────────────────────────────────────

    fun deleteEvent(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            writeRepo.deleteEvent(id)
            loadMonth()
        }
    }

    fun saveEvent(
        editId: Long?,
        title: String, allDay: Boolean,
        startMs: Long, endMs: Long,
        calendarId: Long, color: Int?,
        location: String, notes: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            if (editId != null) {
                writeRepo.updateEvent(editId, title, allDay, startMs, endMs, calendarId, color, location, notes)
            } else {
                writeRepo.insertEvent(title, allDay, startMs, endMs, calendarId, color, location, notes)
            }
            prefs.lastUsedCalendarId = calendarId
            kotlinx.coroutines.delay(1000)  // Instances view lag after Events insert
            loadMonth()
            kotlinx.coroutines.withContext(Dispatchers.Main) { onDone() }
        }
    }

    fun refreshAfterWrite() = loadMonth()

    // ── Calendars ────────────────────────────────────────────────────────────

    fun loadCalendars() {
        viewModelScope.launch(Dispatchers.IO) {
            val display = calRepo.getDisplayCalendars()
            _state.update { it.copy(
                allCalendars = display,
                writableCalendars = display,
            )}
        }
    }

    // ── Misplaced todos check ────────────────────────────────────────────────

    fun checkMisplacedTodos() {
        viewModelScope.launch(Dispatchers.IO) {
            if (prefs.misplacedTodosChecked) return@launch
            prefs.misplacedTodosChecked = true
            val found = calRepo.findPotentiallyMisplacedTodos()
            if (found.isNotEmpty()) {
                _state.update { it.copy(misplacedTodos = found) }
            }
        }
    }

    fun dismissMisplacedTodos() = _state.update { it.copy(misplacedTodos = emptyList()) }

    // ── Internal ─────────────────────────────────────────────────────────────

    private fun cleanupTodoCalendarOnce() {
        if (prefs.todoCalendarCleaned) return
        viewModelScope.launch(Dispatchers.IO) {
            writeRepo.deleteLocalTodoCalendarIfExists(getApplication())
            prefs.todoCalendarCleaned = true
        }
    }

    private fun buildTodoCompletionMap(todos: List<TodoItem>): Map<LocalDate, Pair<Int, Int>> =
        todos.groupBy { it.date }.mapValues { (_, items) ->
            Pair(items.count { it.isDone }, items.size)
        }

    private fun MainUiState.withSelectedDate(date: LocalDate, monthData: MonthData): MainUiState {
        val dayEvents = monthData.events.filter { it.startDate <= date && it.endDate >= date }
            .sortedWith(compareBy({ !it.allDay && !it.isMultiDay }, { it.startMillis }))
        val dayTodos = _cachedTodos.filter { it.date == date }
        return copy(selectedDate = date, selectedDayEvents = dayEvents, selectedDayTodos = dayTodos)
    }
}
