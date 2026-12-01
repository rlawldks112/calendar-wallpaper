package com.kimjiahn.calendarwallpaper.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class AppColors(
    val primary: Color,
    val secondary: Color,
    val dim: Color,
    val background: Color,
    val surface: Color,
    val holiday: Color,
)

fun darkAppColors() = AppColors(
    primary = Color(0xFFE6E6E6),
    secondary = Color(0xFF808080),
    dim = Color(0xFF474747),
    background = Color(0xFF141414),
    surface = Color(0xFF1F1F1F),
    holiday = Color(0xFFFF6B6B),
)

// stub — 나중에 채움
fun lightAppColors() = darkAppColors()

val LocalAppColors = staticCompositionLocalOf { darkAppColors() }
