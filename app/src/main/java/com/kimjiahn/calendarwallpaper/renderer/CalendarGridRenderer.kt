package com.kimjiahn.calendarwallpaper.renderer

import android.graphics.Canvas
import android.graphics.Paint
import com.kimjiahn.calendarwallpaper.data.MonthData
import com.kimjiahn.calendarwallpaper.data.WeekEventSlot
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

class CalendarGridRenderer {

    private val dayHeaders = arrayOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")

    fun draw(canvas: Canvas, data: MonthData, config: RenderConfig) {
        val dt = DesignTokens
        val screenW = config.screenWidth.toFloat()

        // Calendar has same 28dp side margin as event list
        val calMargin = config.dp(dt.sideMargin)
        val calInnerW = screenW - 2f * calMargin
        val cellW = calInnerW / 7f

        val calTop = config.calendarTop
        val firstDay = LocalDate.of(data.year, data.month, 1)

        // ── Month name (English full, left-aligned at calMargin) ──
        val monthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dt.colorPrimary
            textSize = config.sp(dt.textLarge)
            textAlign = Paint.Align.LEFT
        }
        val monthName = firstDay.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        canvas.drawText(monthName, calMargin, calTop + config.monthNameSectionH * 0.75f, monthPaint)

        // ── Day headers (Mo..Su), 16dp gap below month name ──
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = config.sp(dt.textSmall)
            textAlign = Paint.Align.CENTER
            color = dt.colorSecondary
        }
        val headerBaseY =
            calTop + config.monthNameSectionH + config.monthToHeaderGap + config.dayHeaderH * 0.72f
        for (col in 0..6) {
            canvas.drawText(
                dayHeaders[col],
                calMargin + cellW * col + cellW / 2f,
                headerBaseY,
                headerPaint,
            )
        }

        // ── Paints ──
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dt.colorPrimary
            style = Paint.Style.FILL
        }
        val datePrimary = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = config.sp(dt.textNormal)
            textAlign = Paint.Align.CENTER
            color = dt.colorPrimary
        }
        val dateDim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = config.sp(dt.textNormal)
            textAlign = Paint.Align.CENTER
            color = dt.colorDim
        }
        val dateBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = config.sp(dt.textNormal)
            textAlign = Paint.Align.CENTER
            color = dt.colorBg
        }
        val dotSecondary = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dt.colorSecondary
            style = Paint.Style.FILL
        }
        val dotDim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dt.colorDim
            style = Paint.Style.FILL
        }

        val offset = getDayOffset(firstDay.dayOfWeek)
        val firstWeekStart = firstDay.minusDays(offset.toLong())
        val weekSlots = computeWeekSlots(data, config, firstDay)
        val today = data.today

        // Row area starts after month name section + gap + day header
        val rowsStart = calTop + config.monthNameSectionH + config.monthToHeaderGap + config.dayHeaderH

        for (week in 0 until config.calendarRows) {
            val weekTopY = rowsStart + config.rowH * week
            val slots = weekSlots[week] ?: emptyList()

            drawMultiDayLines(canvas, slots, weekTopY, cellW, calMargin, config)

            for (col in 0..6) {
                val date = firstWeekStart.plusDays((week * 7 + col).toLong())
                if (date.monthValue != data.month || date.year != data.year) continue

                val cx = calMargin + cellW * col + cellW / 2f
                val isPast = date < today
                val isToday = date == today

                if (isToday) {
                    val r = config.dp(10f).coerceAtMost(cellW * 0.33f)
                    canvas.drawCircle(cx, weekTopY + config.dp(12f), r, circlePaint)
                }

                val numPaint = when {
                    isToday -> dateBg
                    isPast -> dateDim
                    else -> datePrimary
                }
                canvas.drawText(date.dayOfMonth.toString(), cx, weekTopY + config.dp(16f), numPaint)

                val hasSingleDay = data.events.any { !it.isMultiDay && it.startDate == date }
                if (hasSingleDay) {
                    val dotPaint = if (isPast) dotDim else dotSecondary
                    canvas.drawCircle(cx, weekTopY + config.dp(26f), config.dp(2f), dotPaint)
                }
            }
        }
    }

    private fun drawMultiDayLines(
        canvas: Canvas,
        slots: List<WeekEventSlot>,
        weekTopY: Float,
        cellW: Float,
        calMargin: Float,
        config: RenderConfig,
    ) {
        val lineH = config.dp(2f)
        val lineGap = config.dp(2f)
        val lineBaseY = weekTopY + config.dp(30f)
        val today = LocalDate.now()

        for (slot in slots.filter { it.row >= 0 }) {
            val sc = getWeekCol(slot.displayStart)
            val ec = getWeekCol(slot.displayEnd)

            // start: center→right; continue/middle: full cell; end: left→center
            val left = calMargin + if (slot.continueLeft) cellW * sc else cellW * sc + cellW / 2f
            val right = calMargin + if (slot.continueRight) cellW * (ec + 1) else cellW * ec + cellW / 2f

            val top = lineBaseY + slot.row * (lineH + lineGap)
            val bottom = top + lineH

            val isPast = slot.event.endDate < today
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isPast) DesignTokens.colorDim else DesignTokens.colorSecondary
                style = Paint.Style.FILL
            }
            canvas.drawRect(left, top, right, bottom, paint)
        }
    }

    private fun getDayOffset(dow: DayOfWeek): Int = (dow.value - 1) % 7

    private fun getWeekCol(date: LocalDate): Int = (date.dayOfWeek.value - 1) % 7

    private fun computeWeekSlots(
        data: MonthData,
        config: RenderConfig,
        firstDay: LocalDate,
    ): Map<Int, List<WeekEventSlot>> {
        val offset = getDayOffset(firstDay.dayOfWeek)
        val multiDay = data.events
            .filter { it.isMultiDay && !it.isHoliday }
            .sortedByDescending { ChronoUnit.DAYS.between(it.startDate, it.endDate) }

        return buildMap {
            for (week in 0 until config.calendarRows) {
                val wStart = firstDay.minusDays(offset.toLong()).plusDays((week * 7).toLong())
                val wEnd = wStart.plusDays(6)
                val overlapping = multiDay.filter { it.startDate <= wEnd && it.endDate >= wStart }

                val rowOccupied = Array(2) { BooleanArray(7) }
                val slots = overlapping.map { event ->
                    val dStart = maxOf(event.startDate, wStart)
                    val dEnd = minOf(event.endDate, wEnd)
                    val sc = getWeekCol(dStart)
                    val ec = getWeekCol(dEnd)
                    var row = -1
                    for (r in 0..1) {
                        if ((sc..ec).all { !rowOccupied[r][it] }) {
                            row = r
                            (sc..ec).forEach { rowOccupied[r][it] = true }
                            break
                        }
                    }
                    val continueRight = event.endDate > wEnd
                    WeekEventSlot(event, dStart, dEnd, row, event.startDate < wStart, continueRight)
                }
                put(week, slots)
            }
        }
    }
}
