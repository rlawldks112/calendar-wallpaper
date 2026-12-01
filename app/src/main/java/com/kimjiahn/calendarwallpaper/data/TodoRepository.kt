package com.kimjiahn.calendarwallpaper.data

import com.kimjiahn.calendarwallpaper.data.db.TodoDao
import com.kimjiahn.calendarwallpaper.data.db.TodoItem
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

class TodoRepository(private val dao: TodoDao) {

    fun getTodosForMonth(year: Int, month: Int): Flow<List<TodoItem>> {
        val ym = YearMonth.of(year, month)
        val start = ym.atDay(1).toEpochDay()
        val end = ym.atEndOfMonth().toEpochDay()
        return dao.getTodosForMonth(start, end)
    }

    fun getTodosForDate(date: LocalDate): Flow<List<TodoItem>> =
        dao.getTodosForDate(date.toEpochDay())

    suspend fun addTodo(title: String, date: LocalDate): Long =
        dao.insert(TodoItem(title = title, dateEpochDay = date.toEpochDay()))

    suspend fun toggleTodo(item: TodoItem) =
        dao.update(item.copy(isDone = !item.isDone))

    suspend fun deleteTodo(item: TodoItem) =
        dao.delete(item)

    suspend fun addTodoItem(item: TodoItem): Long =
        dao.insert(item.copy(id = 0))
}
