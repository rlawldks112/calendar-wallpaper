package com.kimjiahn.calendarwallpaper.renderer

data class RenderConfig(
    val screenWidth: Int,
    val screenHeight: Int,
    val density: Float,
    val statusBarHeightPx: Int = 86,
    val monthOffset: Int = 0,
) {
    // Calendar header: month name section + 16dp gap + day header row
    val monthNameSectionH: Float get() = dp(32f)
    val monthToHeaderGap: Float get() = dp(16f)
    val dayHeaderH: Float get() = dp(24f)

    // Calendar data rows: always 6, 44dp each
    val rowH: Float get() = dp(44f)
    val calendarRows: Int = 6

    val calendarTotalH: Float get() =
        monthNameSectionH + monthToHeaderGap + dayHeaderH + rowH * calendarRows

    // Calendar bottom at 82% of screen; keeps last row clear of home-screen page dots
    val calendarBottom: Float get() = screenHeight * 0.82f
    val calendarTop: Float get() = calendarBottom - calendarTotalH

    // Min top for event content: 48dp below status bar
    val minEventContentTop: Float get() = statusBarHeightPx + dp(48f)

    fun dp(v: Float) = v * density
    fun sp(v: Float) = v * density
}
