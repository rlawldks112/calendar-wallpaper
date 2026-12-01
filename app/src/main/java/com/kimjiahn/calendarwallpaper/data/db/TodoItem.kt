package com.kimjiahn.calendarwallpaper.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "todo_items")
data class TodoItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dateEpochDay: Long,         // LocalDate.toEpochDay()
    val isDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(dateEpochDay)
}
