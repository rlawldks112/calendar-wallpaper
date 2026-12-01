package com.kimjiahn.calendarwallpaper.widget

import android.content.Context
import java.time.LocalDate

class TodoWidgetPreferences(context: Context) {

    private val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getDate(widgetId: Int): LocalDate {
        val offset = sp.getLong("offset_$widgetId", 0L)
        return LocalDate.now().plusDays(offset)
    }

    fun setDate(widgetId: Int, date: LocalDate) {
        val offset = date.toEpochDay() - LocalDate.now().toEpochDay()
        sp.edit().putLong("offset_$widgetId", offset).apply()
    }

    fun resetOffset(widgetId: Int) {
        sp.edit().putLong("offset_$widgetId", 0L).apply()
    }

    fun clearDate(widgetId: Int) {
        sp.edit().remove("offset_$widgetId").apply()
    }

    companion object {
        private const val PREFS_NAME = "todo_widget_prefs"
    }
}
