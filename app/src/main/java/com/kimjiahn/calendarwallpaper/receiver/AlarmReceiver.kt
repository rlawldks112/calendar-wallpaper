package com.kimjiahn.calendarwallpaper.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.kimjiahn.calendarwallpaper.widget.TodoWidgetProvider
import com.kimjiahn.calendarwallpaper.worker.WallpaperUpdateWorker

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_EVENT_END -> {
                Log.i(WallpaperUpdateWorker.TAG, "AlarmReceiver: event_end")
                WallpaperUpdateWorker.enqueue(context, "event_end")
            }
            ACTION_MIDNIGHT -> {
                Log.i(WallpaperUpdateWorker.TAG, "AlarmReceiver: midnight")
                WallpaperUpdateWorker.enqueue(context, "midnight")
                TodoWidgetProvider.resetDatesToToday(context)
                TodoWidgetProvider.notifyAll(context)
            }
            else -> return
        }
    }

    companion object {
        const val ACTION_EVENT_END = "com.kimjiahn.calendarwallpaper.ACTION_EVENT_END"
        const val ACTION_MIDNIGHT = "com.kimjiahn.calendarwallpaper.ACTION_MIDNIGHT"
    }
}
