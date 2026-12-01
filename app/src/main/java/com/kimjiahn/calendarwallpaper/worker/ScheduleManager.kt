package com.kimjiahn.calendarwallpaper.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import com.kimjiahn.calendarwallpaper.receiver.AlarmReceiver
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object ScheduleManager {

    private const val CONTENT_WORK_NAME = "calendar_content_trigger"
    private const val PERIODIC_WORK_NAME = "calendar_periodic_3h"
    private const val RC_EVENT_END = 2001
    private const val RC_MIDNIGHT = 2002

    /** Re-registers content URI trigger (must be called after each run, since it's one-shot). */
    fun scheduleContentTrigger(context: Context) {
        val constraints = Constraints.Builder()
            .addContentUriTrigger(CalendarContract.Events.CONTENT_URI, true)
            .setTriggerContentUpdateDelay(3, TimeUnit.SECONDS)   // batch rapid changes
            .setTriggerContentMaxDelay(30, TimeUnit.SECONDS)
            .build()

        val request = OneTimeWorkRequestBuilder<WallpaperUpdateWorker>()
            .setInputData(workDataOf(WallpaperUpdateWorker.KEY_REASON to "calendar_change"))
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(CONTENT_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        Log.d(WallpaperUpdateWorker.TAG, "Content trigger registered")
    }

    /** Schedules an alarm to fire when the soonest timed event ends today. */
    fun scheduleEventEndAlarm(context: Context, todayEvents: List<CalendarEvent>) {
        val nowMs = System.currentTimeMillis()
        val nextEndMs = todayEvents
            .filter { !it.allDay && !it.isMultiDay && it.endMillis > nowMs }
            .minOfOrNull { it.endMillis }
            ?: return

        val pi = eventEndPendingIntent(context)
        context.getSystemService(AlarmManager::class.java)
            .setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextEndMs, pi)
        Log.d(WallpaperUpdateWorker.TAG, "Event-end alarm → $nextEndMs")
    }

    /** Schedules an exact alarm for next midnight (00:00). */
    fun scheduleMidnightAlarm(context: Context) {
        val midnightMs = LocalDate.now().plusDays(1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant().toEpochMilli()

        val intent = Intent(context, AlarmReceiver::class.java)
            .apply { action = AlarmReceiver.ACTION_MIDNIGHT }
        val pi = PendingIntent.getBroadcast(
            context, RC_MIDNIGHT, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java)
            .setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, midnightMs, pi)
        Log.d(WallpaperUpdateWorker.TAG, "Midnight alarm → $midnightMs")
    }

    /** Registers 3-hour periodic WorkManager backup (keeps existing if already scheduled). */
    fun schedulePeriodicBackup(context: Context) {
        val request = PeriodicWorkRequestBuilder<WallpaperUpdateWorker>(3, TimeUnit.HOURS)
            .setInputData(workDataOf(WallpaperUpdateWorker.KEY_REASON to "periodic"))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    /** Schedules all non-IO components (safe to call from main thread). */
    fun scheduleMainComponents(context: Context) {
        scheduleContentTrigger(context)
        scheduleMidnightAlarm(context)
        schedulePeriodicBackup(context)
    }

    private fun eventEndPendingIntent(context: Context) =
        PendingIntent.getBroadcast(
            context,
            RC_EVENT_END,
            Intent(context, AlarmReceiver::class.java).apply { action = AlarmReceiver.ACTION_EVENT_END },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
