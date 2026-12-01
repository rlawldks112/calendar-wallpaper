package com.kimjiahn.calendarwallpaper.renderer

import android.graphics.Bitmap
import android.graphics.Canvas
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import com.kimjiahn.calendarwallpaper.data.MonthData

class WallpaperRenderer {

    private val calendarGridRenderer = CalendarGridRenderer()
    private val eventListRenderer = EventListRenderer()

    fun render(
        monthData: MonthData,
        todayEvents: List<CalendarEvent>,
        tomorrowEvents: List<CalendarEvent>,
        config: RenderConfig,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(config.screenWidth, config.screenHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.drawColor(DesignTokens.colorBg)
        calendarGridRenderer.draw(canvas, monthData, config)
        eventListRenderer.draw(canvas, todayEvents, tomorrowEvents, config)

        return bitmap
    }
}
