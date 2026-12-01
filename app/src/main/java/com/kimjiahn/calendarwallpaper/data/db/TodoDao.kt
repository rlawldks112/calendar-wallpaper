package com.kimjiahn.calendarwallpaper.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TodoDao {

    @Query("SELECT * FROM todo_items WHERE dateEpochDay >= :startEpoch AND dateEpochDay <= :endEpoch ORDER BY dateEpochDay, sortOrder, id")
    fun getTodosForMonth(startEpoch: Long, endEpoch: Long): Flow<List<TodoItem>>

    @Query("SELECT * FROM todo_items WHERE dateEpochDay = :epochDay ORDER BY sortOrder, id")
    fun getTodosForDate(epochDay: Long): Flow<List<TodoItem>>

    @Insert
    suspend fun insert(item: TodoItem): Long

    @Update
    suspend fun update(item: TodoItem)

    @Delete
    suspend fun delete(item: TodoItem)

    @Query("SELECT * FROM todo_items WHERE dateEpochDay = :epochDay ORDER BY isDone, sortOrder, id")
    suspend fun getTodosForDateSync(epochDay: Long): List<TodoItem>

    @Query("SELECT * FROM todo_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TodoItem?
}
