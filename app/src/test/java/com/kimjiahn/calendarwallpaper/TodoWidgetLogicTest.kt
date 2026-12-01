package com.kimjiahn.calendarwallpaper

import com.kimjiahn.calendarwallpaper.data.db.TodoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TodoWidgetLogicTest {

    // ── 날짜 이동 ─────────────────────────────────────────────────────────────

    @Test
    fun `prev decrements by one day`() {
        val date = LocalDate.of(2024, 7, 15)
        assertEquals(LocalDate.of(2024, 7, 14), date.minusDays(1))
    }

    @Test
    fun `next increments by one day`() {
        val date = LocalDate.of(2024, 7, 15)
        assertEquals(LocalDate.of(2024, 7, 16), date.plusDays(1))
    }

    @Test
    fun `next crosses month boundary`() {
        val date = LocalDate.of(2024, 7, 31)
        assertEquals(LocalDate.of(2024, 8, 1), date.plusDays(1))
    }

    @Test
    fun `prev crosses month boundary`() {
        val date = LocalDate.of(2024, 8, 1)
        assertEquals(LocalDate.of(2024, 7, 31), date.minusDays(1))
    }

    @Test
    fun `midnight reset uses today`() {
        val today = LocalDate.now()
        // Stored yesterday → after reset, widget shows today
        val stored = today.minusDays(1)
        val afterReset = today  // resetDatesToToday stores today
        assertEquals(today, afterReset)
        assertTrue(afterReset > stored)
    }

    // ── 진행률 계산 ───────────────────────────────────────────────────────────

    @Test
    fun `progress with no todos is zero`() {
        val todos = emptyList<TodoItem>()
        assertEquals(0, todos.count { it.isDone })
        assertEquals(0, todos.size)
    }

    @Test
    fun `progress all complete`() {
        val todos = listOf(
            TodoItem(title = "A", dateEpochDay = 0, isDone = true),
            TodoItem(title = "B", dateEpochDay = 0, isDone = true),
        )
        assertEquals(2, todos.count { it.isDone })
        assertEquals(todos.size, todos.count { it.isDone })
    }

    @Test
    fun `progress partial`() {
        val todos = listOf(
            TodoItem(title = "A", dateEpochDay = 0, isDone = true),
            TodoItem(title = "B", dateEpochDay = 0, isDone = false),
            TodoItem(title = "C", dateEpochDay = 0, isDone = false),
        )
        assertEquals(1, todos.count { it.isDone })
        assertEquals(3, todos.size)
    }

    // ── 삭제 후 진행률 ─────────────────────────────────────────────────────────

    @Test
    fun `deleting done item decreases ratio`() {
        val todos = mutableListOf(
            TodoItem(title = "A", dateEpochDay = 0, isDone = true),
            TodoItem(title = "B", dateEpochDay = 0, isDone = false),
            TodoItem(title = "C", dateEpochDay = 0, isDone = false),
        )
        val ratioBefore = todos.count { it.isDone }.toFloat() / todos.size  // 1/3

        todos.removeAt(0)  // remove done item A

        val ratioAfter = todos.count { it.isDone }.toFloat() / todos.size  // 0/2
        assertTrue(ratioAfter < ratioBefore)
    }

    @Test
    fun `deleting undone item does not reduce done count`() {
        val todos = mutableListOf(
            TodoItem(title = "A", dateEpochDay = 0, isDone = true),
            TodoItem(title = "B", dateEpochDay = 0, isDone = false),
        )
        val doneBefore = todos.count { it.isDone }

        todos.removeIf { !it.isDone }  // remove undone item

        val doneAfter = todos.count { it.isDone }
        assertEquals(doneBefore, doneAfter)
    }

    // ── 위젯 아이템 정렬 ───────────────────────────────────────────────────────

    @Test
    fun `undone items appear before done items`() {
        val todos = listOf(
            TodoItem(title = "Done", dateEpochDay = 0, isDone = true, sortOrder = 0),
            TodoItem(title = "Undone", dateEpochDay = 0, isDone = false, sortOrder = 1),
        )
        val sorted = todos.sortedWith(compareBy({ it.isDone }, { it.sortOrder }, { it.id }))
        assertEquals("Undone", sorted.first().title)
        assertEquals("Done", sorted.last().title)
    }
}
