package com.kimjiahn.calendarwallpaper.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap

class WallpaperRepository(private val context: Context) {

    fun applyToHomeScreen(bitmap: Bitmap) {
        WallpaperManager.getInstance(context)
            .setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
    }
}
