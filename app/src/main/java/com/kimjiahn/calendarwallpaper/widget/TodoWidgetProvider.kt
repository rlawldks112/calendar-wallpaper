package com.kimjiahn.calendarwallpaper.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StrikethroughSpan
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.room.Room
import com.kimjiahn.calendarwallpaper.CalendarWallpaperApp
import com.kimjiahn.calendarwallpaper.MainActivity
import com.kimjiahn.calendarwallpaper.R
import com.kimjiahn.calendarwallpaper.data.db.AppDatabase
import com.kimjiahn.calendarwallpaper.data.db.TodoItem
import com.kimjiahn.calendarwallpaper.ui.AddTodoWidgetActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// A: wide(≥250dp) + short(<100dp)  — single row, 1 todo
// B: narrow(<250dp) + short(<100dp) — single row, no todo
// C: narrow(<250dp) + tall(≥100dp)  — 2-row header + divider + todo list
// D: wide(≥250dp) + tall(≥100dp)   — 1-row header + divider + todo list + Today button
enum class WidgetZone { A, B, C, D }

class TodoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> launchUpdate(context, appWidgetManager, id) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        launchUpdate(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = TodoWidgetPreferences(context)
        appWidgetIds.forEach { prefs.clearDate(it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)

        when (intent.action) {
            ACTION_PREV -> if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val prefs = TodoWidgetPreferences(context)
                prefs.setDate(widgetId, prefs.getDate(widgetId).minusDays(1))
                launchUpdate(context, AppWidgetManager.getInstance(context), widgetId)
            }
            ACTION_NEXT -> if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val prefs = TodoWidgetPreferences(context)
                prefs.setDate(widgetId, prefs.getDate(widgetId).plusDays(1))
                launchUpdate(context, AppWidgetManager.getInstance(context), widgetId)
            }
            ACTION_TODAY -> if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val prefs = TodoWidgetPreferences(context)
                prefs.setDate(widgetId, LocalDate.now())
                launchUpdate(context, AppWidgetManager.getInstance(context), widgetId)
            }
            ACTION_TOGGLE -> {
                val todoId = intent.getLongExtra(EXTRA_TODO_ID, -1L)
                if (todoId != -1L) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                        try {
                            val db = getDb(context)
                            val todo = db.todoDao().getById(todoId)
                            if (todo != null) db.todoDao().update(todo.copy(isDone = !todo.isDone))
                            val mgr = AppWidgetManager.getInstance(context)
                            val ids = mgr.getAppWidgetIds(ComponentName(context, TodoWidgetProvider::class.java))
                            ids.forEach { doUpdate(context, mgr, it) }
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_PREV = "com.kimjiahn.calendarwallpaper.WIDGET_PREV"
        const val ACTION_NEXT = "com.kimjiahn.calendarwallpaper.WIDGET_NEXT"
        const val ACTION_TODAY = "com.kimjiahn.calendarwallpaper.WIDGET_TODAY"
        const val ACTION_TOGGLE = "com.kimjiahn.calendarwallpaper.WIDGET_TOGGLE"
        const val EXTRA_WIDGET_ID = "widget_id"
        const val EXTRA_TODO_ID = "todo_id"
        const val EXTRA_DATE = "date_epoch_day"

        private val PRIMARY_COLOR = Color.parseColor("#E6E6E6")
        private val SECONDARY_COLOR = Color.parseColor("#808080")
        private val DIM_COLOR = Color.parseColor("#474747")

        // Font sizes per zone
        private fun dateSp(zone: WidgetZone) = when (zone) { WidgetZone.A, WidgetZone.B -> 15f; WidgetZone.C -> 17f; WidgetZone.D -> 20f }
        private fun todoSp(zone: WidgetZone) = when (zone) { WidgetZone.A, WidgetZone.B -> 14f; WidgetZone.C -> 15f; WidgetZone.D -> 16f }
        private fun metaSp(zone: WidgetZone) = when (zone) { WidgetZone.A, WidgetZone.B -> 12f; WidgetZone.C -> 13f; WidgetZone.D -> 14f }

        fun notifyAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TodoWidgetProvider::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                ids.forEach { doUpdate(context, mgr, it) }
            }
        }

        fun resetDatesToToday(context: Context) {
            val prefs = TodoWidgetPreferences(context)
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TodoWidgetProvider::class.java))
            val today = LocalDate.now()
            ids.forEach { prefs.setDate(it, today) }
        }

        private fun launchUpdate(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                doUpdate(context, mgr, widgetId)
            }
        }

        private fun getDb(context: Context): AppDatabase =
            (context.applicationContext as? CalendarWallpaperApp)?.database
                ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "calendar_wallpaper_db",
                ).build()

        // On Samsung portrait: MIN_WIDTH = portrait width, MAX_HEIGHT = portrait height
        private fun detectZone(mgr: AppWidgetManager, widgetId: Int): WidgetZone {
            val opts = mgr.getAppWidgetOptions(widgetId)
            val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 200)
            val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 100)
            return when {
                minW >= 250 && maxH >= 100 -> WidgetZone.D
                minW < 250 && maxH >= 100  -> WidgetZone.C
                minW >= 250                -> WidgetZone.A
                else                       -> WidgetZone.B
            }
        }

        // For API 29-30 fallback: use MAX_HEIGHT (portrait height) for accurate item count
        private fun estimateMaxItems(mgr: AppWidgetManager, widgetId: Int, zone: WidgetZone): Int {
            val opts = mgr.getAppWidgetOptions(widgetId)
            val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150)
            return when (zone) {
                WidgetZone.A -> 1
                WidgetZone.B -> 0
                // C: 48(row1) + 24(count row) + 5(divider+margin) + 6(padding) = ~83dp non-list
                WidgetZone.C -> ((maxH - 83) / 44).coerceIn(1, 8)
                // D: 48(header) + 5(divider+margin) + 6(padding) = ~59dp non-list
                WidgetZone.D -> ((maxH - 59) / 44).coerceIn(1, 8)
            }
        }

        private suspend fun doUpdate(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val prefs = TodoWidgetPreferences(context)
            val date = prefs.getDate(widgetId)
            val today = LocalDate.now()
            val todos = getDb(context).todoDao().getTodosForDateSync(date.toEpochDay())

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // API 31+: provide all 6 zone/height variants; system picks the best fit
                val viewsA  = buildZoneViews(context, widgetId, WidgetZone.A, todos, date, today, maxItems = 1)
                val viewsB  = buildZoneViews(context, widgetId, WidgetZone.B, todos, date, today, maxItems = 0)
                val viewsCN = buildZoneViews(context, widgetId, WidgetZone.C, todos, date, today, maxItems = 2)
                val viewsCT = buildZoneViews(context, widgetId, WidgetZone.C, todos, date, today, maxItems = 5)
                val viewsDN = buildZoneViews(context, widgetId, WidgetZone.D, todos, date, today, maxItems = 3)
                val viewsDT = buildZoneViews(context, widgetId, WidgetZone.D, todos, date, today, maxItems = 7)
                // SizeF(minWidth, minHeight): system picks the entry whose size ≤ actual widget size with the largest area
                val sizeMap: Map<SizeF, RemoteViews> = mapOf(
                    SizeF(250f, 180f) to viewsDT,
                    SizeF(100f, 180f) to viewsCT,
                    SizeF(250f, 100f) to viewsDN,
                    SizeF(100f, 100f) to viewsCN,
                    SizeF(250f, 40f)  to viewsA,
                    SizeF(100f, 40f)  to viewsB,
                )
                mgr.updateAppWidget(widgetId, RemoteViews(sizeMap))
            } else {
                // API 29-30: manual zone detection with MAX_HEIGHT for portrait
                val zone = detectZone(mgr, widgetId)
                val maxItems = estimateMaxItems(mgr, widgetId, zone)
                val views = buildZoneViews(context, widgetId, zone, todos, date, today, maxItems)
                mgr.updateAppWidget(widgetId, views)
            }
        }

        private fun buildZoneViews(
            context: Context,
            widgetId: Int,
            zone: WidgetZone,
            todos: List<TodoItem>,
            date: LocalDate,
            today: LocalDate,
            maxItems: Int,
        ): RemoteViews {
            val dateSp = dateSp(zone)
            val todoSp = todoSp(zone)
            val metaSp = metaSp(zone)

            val layoutId = when (zone) {
                WidgetZone.A -> R.layout.widget_todo_4x1
                WidgetZone.B -> R.layout.widget_todo_narrow_short
                WidgetZone.C -> R.layout.widget_todo_2x2
                WidgetZone.D -> R.layout.widget_todo_4x2
            }
            val views = RemoteViews(context.packageName, layoutId)

            // Date nav (all zones)
            val dateText = date.format(DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH))
            views.setTextViewText(R.id.tv_date, dateText)
            views.setTextViewTextSize(R.id.tv_date, TypedValue.COMPLEX_UNIT_SP, dateSp)
            views.setTextViewTextSize(R.id.btn_prev, TypedValue.COMPLEX_UNIT_SP, dateSp)
            views.setTextViewTextSize(R.id.btn_next, TypedValue.COMPLEX_UNIT_SP, dateSp)
            views.setOnClickPendingIntent(R.id.btn_prev, makeBroadcastIntent(context, widgetId, ACTION_PREV, 0))
            views.setOnClickPendingIntent(R.id.btn_next, makeBroadcastIntent(context, widgetId, ACTION_NEXT, 1))
            views.setOnClickPendingIntent(R.id.tv_date, makeOpenAppIntent(context, date))

            // Count (all zones)
            val doneCount = todos.count { it.isDone }
            views.setTextViewText(R.id.tv_count, "$doneCount/${todos.size}")
            views.setTextViewTextSize(R.id.tv_count, TypedValue.COMPLEX_UNIT_SP, metaSp)

            // Today button (D only, visible when date ≠ today)
            if (zone == WidgetZone.D) {
                val showToday = date != today
                views.setViewVisibility(R.id.btn_today, if (showToday) View.VISIBLE else View.GONE)
                views.setTextViewTextSize(R.id.btn_today, TypedValue.COMPLEX_UNIT_SP, metaSp)
                if (showToday) {
                    views.setOnClickPendingIntent(R.id.btn_today, makeBroadcastIntent(context, widgetId, ACTION_TODAY, 2))
                }
            }

            // Add button (C, D only)
            if (zone == WidgetZone.C || zone == WidgetZone.D) {
                val addIntent = Intent(context, AddTodoWidgetActivity::class.java).apply {
                    putExtra(EXTRA_DATE, date.toEpochDay())
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val addPi = PendingIntent.getActivity(
                    context, widgetId * 100 + 3, addIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.btn_add, addPi)
            }

            // Todo list (A, C, D only)
            if (zone != WidgetZone.B) {
                views.removeAllViews(R.id.todo_container)
                val sorted = todos.sortedWith(compareBy({ it.isDone }, { it.sortOrder }, { it.id }))
                val shown = sorted.take(maxItems)
                val overflow = sorted.size - shown.size

                if (shown.isEmpty()) {
                    val itemView = RemoteViews(context.packageName, R.layout.widget_todo_item)
                    val msg = when {
                        zone == WidgetZone.A && todos.isNotEmpty() && todos.all { it.isDone } -> "오늘 하루도 수고하셨습니다."
                        zone == WidgetZone.A -> ""
                        else -> "No todos"
                    }
                    itemView.setTextViewText(R.id.tv_title, msg)
                    itemView.setTextViewTextSize(R.id.tv_title, TypedValue.COMPLEX_UNIT_SP, todoSp)
                    itemView.setTextColor(R.id.tv_title, SECONDARY_COLOR)
                    itemView.setViewVisibility(R.id.iv_checkbox, View.GONE)
                    views.addView(R.id.todo_container, itemView)
                } else {
                    shown.forEach { todo ->
                        views.addView(R.id.todo_container, buildItemView(context, widgetId, todo, todoSp))
                    }
                }

                // Overflow indicator (C, D only — A has no overflow view)
                if (zone == WidgetZone.C || zone == WidgetZone.D) {
                    views.setTextViewTextSize(R.id.tv_overflow, TypedValue.COMPLEX_UNIT_SP, metaSp)
                    if (overflow > 0) {
                        views.setViewVisibility(R.id.tv_overflow, View.VISIBLE)
                        views.setTextViewText(R.id.tv_overflow, "+$overflow more")
                    } else {
                        views.setViewVisibility(R.id.tv_overflow, View.GONE)
                    }
                }
            }

            return views
        }

        private fun buildItemView(context: Context, widgetId: Int, todo: TodoItem, todoSp: Float): RemoteViews {
            val item = RemoteViews(context.packageName, R.layout.widget_todo_item)

            item.setImageViewResource(
                R.id.iv_checkbox,
                if (todo.isDone) R.drawable.ic_todo_checked else R.drawable.ic_todo_unchecked,
            )

            val spannable = SpannableString(todo.title)
            if (todo.isDone) {
                spannable.setSpan(StrikethroughSpan(), 0, todo.title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            item.setTextViewText(R.id.tv_title, spannable)
            item.setTextViewTextSize(R.id.tv_title, TypedValue.COMPLEX_UNIT_SP, todoSp)
            item.setTextColor(R.id.tv_title, if (todo.isDone) DIM_COLOR else PRIMARY_COLOR)
            item.setOnClickPendingIntent(R.id.item_root, makeToggleIntent(context, widgetId, todo.id))

            return item
        }

        private fun makeBroadcastIntent(context: Context, widgetId: Int, action: String, slot: Int): PendingIntent {
            val intent = Intent(context, TodoWidgetProvider::class.java).apply {
                this.action = action
                putExtra(EXTRA_WIDGET_ID, widgetId)
                data = Uri.parse("widget://$action/$widgetId")
            }
            return PendingIntent.getBroadcast(
                context, widgetId * 10 + slot, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun makeToggleIntent(context: Context, widgetId: Int, todoId: Long): PendingIntent {
            val intent = Intent(context, TodoWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE
                putExtra(EXTRA_WIDGET_ID, widgetId)
                putExtra(EXTRA_TODO_ID, todoId)
                data = Uri.parse("widget://toggle/$todoId")
            }
            return PendingIntent.getBroadcast(
                context, todoId.toInt(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun makeOpenAppIntent(context: Context, date: LocalDate): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_DATE, date.toEpochDay())
                putExtra("tab", "todo")
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return PendingIntent.getActivity(
                context, date.toEpochDay().toInt(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
