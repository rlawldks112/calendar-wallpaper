package com.kimjiahn.calendarwallpaper

import android.app.Application
import androidx.room.Room
import com.kimjiahn.calendarwallpaper.data.db.AppDatabase

class CalendarWallpaperApp : Application() {
    val database: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "calendar_wallpaper_db").build()
    }
}
