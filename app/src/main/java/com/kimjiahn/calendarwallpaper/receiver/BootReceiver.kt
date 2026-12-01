package com.kimjiahn.calendarwallpaper.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.kimjiahn.calendarwallpaper.widget.TodoWidgetProvider
import com.kimjiahn.calendarwallpaper.worker.ScheduleManager
import com.kimjiahn.calendarwallpaper.worker.WallpaperUpdateWorker

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reason = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> "boot"
            "android.intent.action.TIME_SET",
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> "time_change"
            else -> return
        }
        Log.i(WallpaperUpdateWorker.TAG, "BootReceiver: $reason")

        // Re-register non-IO schedules immediately (safe on main thread)
        ScheduleManager.scheduleMainComponents(context)

        // Reset widget dates to today on date/time change
        if (reason == "time_change") {
            TodoWidgetProvider.resetDatesToToday(context)
            TodoWidgetProvider.notifyAll(context)
        }

        // Worker will render, apply, and re-register the event-end alarm
        WallpaperUpdateWorker.enqueue(context, reason)
    }
}
