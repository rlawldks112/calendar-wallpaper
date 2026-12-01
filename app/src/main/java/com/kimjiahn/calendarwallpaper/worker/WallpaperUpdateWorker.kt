package com.kimjiahn.calendarwallpaper.worker

import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import com.kimjiahn.calendarwallpaper.data.CalendarRepository
import com.kimjiahn.calendarwallpaper.data.MonthData
import com.kimjiahn.calendarwallpaper.data.PreferencesRepository
import com.kimjiahn.calendarwallpaper.data.WallpaperRepository
import com.kimjiahn.calendarwallpaper.renderer.RenderConfig
import com.kimjiahn.calendarwallpaper.renderer.WallpaperRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

const val PREFS_NAME = "wallpaper_prefs"
const val PREF_LAST_UPDATE_TIME = "last_update_time"
const val PREF_LAST_UPDATE_REASON = "last_update_reason"
private const val PREF_SIGNATURE = "state_signature"

class WallpaperUpdateWorker(
    private val appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val reason = inputData.getString(KEY_REASON) ?: "unknown"
        Log.i(TAG, "Update started: reason=$reason")
        // CalendarContract.Instances is rebuilt asynchronously after Events table changes.
        // Add extra wait so the view is fresh before we read and compute the signature.
        if (reason == "calendar_change") kotlinx.coroutines.delay(2000)
        var todayEvents: List<CalendarEvent> = emptyList()
        var result = Result.failure()
        try {
            val calRepo = CalendarRepository(appContext)
            val prefs = PreferencesRepository(appContext)
            val selectedIds = prefs.selectedCalendarIds
            val whitelist: Set<Long>? = selectedIds.takeIf { it.isNotEmpty() }

            val today = LocalDate.now()
            val monthData = calRepo.getMonthData(
                today.year, today.monthValue,
                selectedCalendarIds = whitelist,
            )
            Log.d(TAG, "monthData events=${monthData.events.size} ids=${monthData.events.map { it.id }}")
            val pair = calRepo.getTodayAndTomorrowEvents(
                selectedCalendarIds = whitelist,
            )
            todayEvents = pair.first

            val changed = renderAndApply(appContext, reason, monthData, todayEvents, pair.second)
            Log.i(TAG, "Update done: changed=$changed")
            result = Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Update failed", e)
        } finally {
            // Always re-register triggers, even on failure — the content trigger is one-shot
            ScheduleManager.scheduleContentTrigger(appContext)
            ScheduleManager.scheduleMidnightAlarm(appContext)
            ScheduleManager.schedulePeriodicBackup(appContext)
            ScheduleManager.scheduleEventEndAlarm(appContext, todayEvents)
        }
        result
    }

    companion object {
        const val KEY_REASON = "reason"
        const val TAG = "CalendarWallpaper"
        private const val IMMEDIATE_WORK_NAME = "wallpaper_immediate"

        fun enqueue(context: Context, reason: String) {
            val request = OneTimeWorkRequestBuilder<WallpaperUpdateWorker>()
                .setInputData(workDataOf(KEY_REASON to reason))
                .build()
            // Replace any pending immediate update (debounce)
            WorkManager.getInstance(context)
                .enqueueUniqueWork(IMMEDIATE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}

/** Renders current month and applies wallpaper. Returns true if bitmap was actually set. */
suspend fun renderAndApply(
    context: Context,
    reason: String,
    monthData: MonthData,
    todayEvents: List<CalendarEvent>,
    tomorrowEvents: List<CalendarEvent>,
): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val nowMs = System.currentTimeMillis()
    val signature = computeSignature(monthData, todayEvents, tomorrowEvents, nowMs)
    val prevSignature = prefs.getLong(PREF_SIGNATURE, 0L)

    if (signature == prevSignature) {
        Log.d(WallpaperUpdateWorker.TAG, "State unchanged, skipping setBitmap")
        return false
    }

    val density = context.resources.displayMetrics.density
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    val (screenW, screenH) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val b = wm.currentWindowMetrics.bounds
        Pair(b.width(), b.height())
    } else {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)
        Pair(dm.widthPixels, dm.heightPixels)
    }
    val statusBarH = context.resources
        .getIdentifier("status_bar_height", "dimen", "android")
        .let { if (it > 0) context.resources.getDimensionPixelSize(it) else 86 }

    val config = RenderConfig(screenW, screenH, density, statusBarH)
    val bitmap = WallpaperRenderer().render(monthData, todayEvents, tomorrowEvents, config)
    WallpaperRepository(context).applyToHomeScreen(bitmap)
    bitmap.recycle()

    prefs.edit()
        .putLong(PREF_SIGNATURE, signature)
        .putLong(PREF_LAST_UPDATE_TIME, System.currentTimeMillis())
        .putString(PREF_LAST_UPDATE_REASON, reason)
        .apply()

    Log.i(WallpaperUpdateWorker.TAG, "Wallpaper applied: reason=$reason")
    return true
}

private fun computeSignature(
    monthData: MonthData,
    todayEvents: List<CalendarEvent>,
    tomorrowEvents: List<CalendarEvent>,
    nowMs: Long,
): Long {
    var h = 17L
    h = h * 31 + monthData.year
    h = h * 31 + monthData.month
    h = h * 31 + monthData.today.toEpochDay()
    for (e in monthData.events) {
        h = h * 31 + e.id
        h = h * 31 + e.startDate.toEpochDay()
        h = h * 31 + e.endDate.toEpochDay()
        h = h * 31 + e.title.hashCode()
    }
    for (e in todayEvents) {
        h = h * 31 + e.id
        h = h * 31 + e.startMillis
        h = h * 31 + e.endMillis
        h = h * 31 + (if (e.endMillis < nowMs) 1L else 0L)  // past/future state
    }
    for (e in tomorrowEvents) h = h * 31 + e.id
    return h
}
