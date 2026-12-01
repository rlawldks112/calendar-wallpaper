package com.kimjiahn.calendarwallpaper.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils

/** ARGB Int → 파스텔 Color: 채도 30%, 명도 72%로 조정 */
fun toPastelColor(argb: Int): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    hsl[1] = hsl[1].coerceAtMost(0.4f) * 0.75f   // 채도 낮춤
    hsl[2] = 0.65f + hsl[2] * 0.1f                 // 명도 65~75%로
    val result = ColorUtils.HSLToColor(hsl)
    return Color(result)
}

/** 파스텔 Color를 약 30% 불투명도로 — Events 달력 칩 배경 */
fun Color.asChipBackground(): Color = this.copy(alpha = 0.30f)

/** 무채색 모드 칩 배경 */
fun monoChipBackground(): Color = Color(0x4D808080)   // #808080 at 30%
