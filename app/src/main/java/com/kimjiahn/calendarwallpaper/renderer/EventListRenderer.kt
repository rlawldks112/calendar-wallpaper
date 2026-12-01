package com.kimjiahn.calendarwallpaper.renderer

import android.graphics.Canvas
import android.graphics.Paint
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

class EventListRenderer {

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun draw(
        canvas: Canvas,
        todayEvents: List<CalendarEvent>,
        tomorrowEvents: List<CalendarEvent>,
        config: RenderConfig,
    ) {
        val dt = DesignTokens
        val today = LocalDate.now()
        val nowMs = System.currentTimeMillis()
        val screenW = config.screenWidth.toFloat()
        val sideMargin = config.dp(dt.sideMargin)

        // ── Layout computed bottom-up from calendarTop ──
        // Tomorrow text baseline is 50dp above calendarTop (≈ 48dp gap from text visual bottom)
        val tomorrowBaseline = config.calendarTop - config.dp(50f)
        // Event list bottom: 8dp gap + ~20dp text height above tomorrow
        val eventListBottom = config.calendarTop - config.dp(78f)  // 50 + 20 + 8 = 78

        // Min top: 48dp below status bar; label is 24dp tall; event list starts 8dp after label
        val minContentTop = config.minEventContentTop
        val labelH = config.dp(24f)
        val labelBaseline = minContentTop + labelH * 0.75f
        val eventListTop = minContentTop + labelH + config.dp(dt.space8)

        val rowH = config.dp(dt.space32)
        val availH = eventListBottom - eventListTop
        val maxRows = (availH / rowH).toInt().coerceAtLeast(0)

        // Sort: allDay + multiDay first, then timed events by startMillis
        val sorted: List<CalendarEvent> =
            todayEvents.filter { it.allDay || it.isMultiDay } +
            todayEvents.filter { !it.allDay && !it.isMultiDay }.sortedBy { it.startMillis }

        val displayList = buildDisplayList(sorted, maxRows, nowMs)

        // ── Highlight: only timed (non-allDay, non-multiDay) non-past events ──
        val displayedEvents = displayList.filterIsInstance<DisplayItem.Event>().map { it.event }
        val timedNonPast = displayedEvents.filter { e ->
            !e.allDay && !e.isMultiDay && e.endMillis >= nowMs
        }
        val highlightEvent: CalendarEvent? =
            timedNonPast.firstOrNull { e -> e.startMillis <= nowMs }   // current
                ?: timedNonPast.firstOrNull()                           // next upcoming

        // ── Paints ──
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = config.sp(dt.textSmall)
            textAlign = Paint.Align.LEFT
            color = dt.colorSecondary
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = config.sp(dt.textNormal)
            textAlign = Paint.Align.LEFT
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dt.colorPrimary
            style = Paint.Style.FILL
        }

        // ── Date label: "Mon 23" ──
        val dayName = today.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        canvas.drawText("$dayName ${today.dayOfMonth}", sideMargin, labelBaseline, labelPaint)

        val dotX = sideMargin - config.dp(14f)
        val dotR = config.dp(2.5f)
        val timeColW = config.dp(60f)
        val titleX = sideMargin + timeColW

        // ── Event rows ──
        if (sorted.isEmpty()) {
            textPaint.color = dt.colorSecondary
            canvas.drawText("No events today", sideMargin, eventListTop + rowH * 0.65f, textPaint)
        } else {
            var y = eventListTop
            for (item in displayList) {
                when (item) {
                    is DisplayItem.Event -> {
                        val event = item.event
                        val isPast = !event.allDay && !event.isMultiDay && event.endMillis < nowMs
                        val isHighlight = event === highlightEvent

                        val color = when {
                            isPast -> dt.colorDim
                            isHighlight -> dt.colorPrimary
                            else -> dt.colorSecondary
                        }

                        if (isHighlight) {
                            canvas.drawCircle(dotX, y + rowH / 2f, dotR, dotPaint)
                        }

                        val timeStr = when {
                            event.isMultiDay -> "~ ${event.endDate.dayOfMonth}"
                            event.allDay -> "All day"
                            else -> LocalDateTime.ofInstant(
                                java.time.Instant.ofEpochMilli(event.startMillis),
                                ZoneId.systemDefault(),
                            ).format(timeFormatter)
                        }

                        textPaint.color = color
                        canvas.drawText(timeStr, sideMargin, y + rowH * 0.65f, textPaint)
                        val maxW = screenW - titleX - sideMargin
                        canvas.drawText(ellipsize(event.title, textPaint, maxW), titleX, y + rowH * 0.65f, textPaint)
                        y += rowH
                    }
                    is DisplayItem.More -> {
                        textPaint.color = dt.colorSecondary
                        canvas.drawText("+${item.count} more", sideMargin, y + rowH * 0.65f, textPaint)
                        y += rowH
                    }
                }
            }
        }

        // ── Tomorrow footer ──
        val tomorrowStr = if (tomorrowEvents.isEmpty()) "Tomorrow · No events"
        else "Tomorrow · ${tomorrowEvents.size} events"
        canvas.drawText(tomorrowStr, sideMargin, tomorrowBaseline, labelPaint)
    }

    private sealed class DisplayItem {
        data class Event(val event: CalendarEvent) : DisplayItem()
        data class More(val count: Int) : DisplayItem()
    }

    private fun buildDisplayList(
        sorted: List<CalendarEvent>,
        maxRows: Int,
        nowMs: Long,
    ): List<DisplayItem> {
        if (maxRows <= 0) return emptyList()
        if (sorted.size <= maxRows) return sorted.map { DisplayItem.Event(it) }

        // Space-saving: remove past timed events first
        val withoutPast = sorted.filter { e -> e.allDay || e.isMultiDay || e.endMillis >= nowMs }
        val hiddenPast = sorted.size - withoutPast.size

        return if (withoutPast.size <= maxRows) {
            withoutPast.map { DisplayItem.Event(it) }
        } else {
            val shown = withoutPast.take(maxRows - 1)
            val hidden = withoutPast.size - shown.size + hiddenPast
            shown.map { DisplayItem.Event(it) } + DisplayItem.More(hidden)
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0 || paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return if (end <= 0) "" else text.substring(0, end) + "…"
    }
}
