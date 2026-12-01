package com.kimjiahn.calendarwallpaper.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kimjiahn.calendarwallpaper.data.CalendarEvent
import com.kimjiahn.calendarwallpaper.data.MonthData
import com.kimjiahn.calendarwallpaper.data.TodoProgressStyle
import com.kimjiahn.calendarwallpaper.ui.theme.AppColors
import com.kimjiahn.calendarwallpaper.ui.theme.LocalAppColors
import com.kimjiahn.calendarwallpaper.ui.theme.asChipBackground
import com.kimjiahn.calendarwallpaper.ui.theme.toPastelColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JTextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

private val DAY_HEADERS = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
private const val SWIPE_THRESHOLD = 60f
private const val BAR_H_DP = 14
private const val BAR_GAP_DP = 2
// Bars start just below the date circle (4dp top padding + 22dp circle = 26dp)
private const val BAR_AREA_TOP_DP = 26

/**
 * 월 전체의 멀티데이 이벤트에 슬롯을 안정적으로 배정.
 * 같은 이벤트는 주가 바뀌어도 동일한 슬롯 번호를 유지.
 * 반환: eventId → slotIndex (0-based; > 1 이면 오버플로)
 */
private fun computeGlobalSlots(events: List<CalendarEvent>): Map<Long, Int> {
    val result = mutableMapOf<Long, Int>()
    // 각 슬롯이 담고 있는 이벤트 목록 (날짜 범위 추적용)
    val slots = mutableListOf<MutableList<CalendarEvent>>()
    for (e in events) {
        var assigned = false
        for (slotIdx in slots.indices) {
            val overlaps = slots[slotIdx].any { ex ->
                ex.startDate <= e.endDate && ex.endDate >= e.startDate
            }
            if (!overlaps) {
                slots[slotIdx] += e
                result[e.id] = slotIdx
                assigned = true
                break
            }
        }
        if (!assigned) {
            slots += mutableListOf(e)
            result[e.id] = slots.size - 1
        }
    }
    return result
}

@Composable
fun CalendarGridView(
    monthData: MonthData,
    selectedDate: LocalDate,
    activeTab: MainTab,
    todoCompletionByDate: Map<LocalDate, Pair<Int, Int>>,
    todoProgressStyle: TodoProgressStyle,
    onDayClick: (LocalDate) -> Unit,
    onDayLongClick: (LocalDate) -> Unit,
    onAdjacentDayClick: (LocalDate) -> Unit,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val month = YearMonth.of(monthData.year, monthData.month)
    val firstDay = month.atDay(1)
    val startOffset = (firstDay.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
    val daysInMonth = month.lengthOfMonth()
    val rows = (startOffset + daysInMonth + 6) / 7

    // 전역 안정 슬롯 배정 (월 단위로 한 번만 계산)
    val globalSlots = remember(monthData) {
        val allMultiDay = monthData.events
            .filter { it.isMultiDay }
            .sortedWith(compareBy({ it.startDate }, { it.id }))
        computeGlobalSlots(allMultiDay)
    }

    val textMeasurer = rememberTextMeasurer()
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragEnd = {
                        if (abs(dragAccum) > SWIPE_THRESHOLD) {
                            if (dragAccum < 0) onSwipeLeft() else onSwipeRight()
                        }
                        dragAccum = 0f
                    },
                    onDragCancel = { dragAccum = 0f },
                    onHorizontalDrag = { _, delta -> dragAccum += delta },
                )
            },
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            DAY_HEADERS.forEach { label ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(label, color = colors.secondary, fontSize = 11.sp)
                }
            }
        }

        repeat(rows) { row ->
            CalendarRow(
                row = row,
                startOffset = startOffset,
                month = month,
                monthData = monthData,
                selectedDate = selectedDate,
                activeTab = activeTab,
                todoCompletionByDate = todoCompletionByDate,
                todoProgressStyle = todoProgressStyle,
                globalSlots = globalSlots,
                textMeasurer = textMeasurer,
                colors = colors,
                onDayClick = onDayClick,
                onDayLongClick = onDayLongClick,
                onAdjacentDayClick = onAdjacentDayClick,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CalendarRow(
    row: Int,
    startOffset: Int,
    month: YearMonth,
    monthData: MonthData,
    selectedDate: LocalDate,
    activeTab: MainTab,
    todoCompletionByDate: Map<LocalDate, Pair<Int, Int>>,
    todoProgressStyle: TodoProgressStyle,
    globalSlots: Map<Long, Int>,
    textMeasurer: TextMeasurer,
    colors: AppColors,
    onDayClick: (LocalDate) -> Unit,
    onDayLongClick: (LocalDate) -> Unit,
    onAdjacentDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 이 줄의 실제 첫째/마지막 날 (이전/다음 달 날짜 포함)
    val rowFirstDay = month.atDay(1).plusDays((row * 7 - startOffset).toLong())
    val rowLastDay = rowFirstDay.plusDays(6)

    // 이 줄에 걸치는 멀티데이 이벤트
    val multiDayInRow = if (activeTab == MainTab.EVENTS) {
        monthData.events.filter { it.isMultiDay && it.startDate <= rowLastDay && it.endDate >= rowFirstDay }
    } else emptyList()

    val cellH = 56.dp

    Box(modifier = modifier.fillMaxWidth()) {
        // ── 날짜 칸 (하위 레이어) ───────────────────────────────────────────
        Row(modifier = Modifier.matchParentSize()) {
            for (col in 0..6) {
                val date = rowFirstDay.plusDays(col.toLong())
                val isInMonth = date.month == month.month && date.year == month.year

                // 이 칸에서 슬롯 0·1을 차지하는 막대 수
                val barSlotsUsed = if (activeTab == MainTab.EVENTS) {
                    val s0 = multiDayInRow.any { e ->
                        globalSlots[e.id] == 0 && e.startDate <= date && e.endDate >= date
                    }
                    val s1 = multiDayInRow.any { e ->
                        globalSlots[e.id] == 1 && e.startDate <= date && e.endDate >= date
                    }
                    (if (s0) 1 else 0) + (if (s1) 1 else 0)
                } else 0

                // 슬롯 2 이상(오버플로)이 이 날짜를 지나가는 개수
                val barOverflow = if (activeTab == MainTab.EVENTS) {
                    multiDayInRow.count { e ->
                        (globalSlots[e.id] ?: -1) > 1 && e.startDate <= date && e.endDate >= date
                    }
                } else 0

                val singleEvents = if (activeTab == MainTab.EVENTS) {
                    monthData.events.filter { !it.isMultiDay && !it.isHoliday && it.startDate == date }
                } else emptyList()

                DayCell(
                    date = date,
                    isToday = date == monthData.today,
                    isSelected = date == selectedDate,
                    isPast = date < monthData.today,
                    isHoliday = date in monthData.holidayDates,
                    isAdjacentMonth = !isInMonth,
                    activeTab = activeTab,
                    singleEvents = singleEvents,
                    barSlotsUsed = barSlotsUsed,
                    barOverflow = barOverflow,
                    todoCompletion = todoCompletionByDate[date],
                    todoProgressStyle = todoProgressStyle,
                    colors = colors,
                    modifier = Modifier.weight(1f),
                    onClick = { if (isInMonth) onDayClick(date) else onAdjacentDayClick(date) },
                    onLongClick = { if (isInMonth) onDayLongClick(date) else onAdjacentDayClick(date) },
                )
            }
        }

        // ── 멀티데이 막대 (상위 레이어 — 날짜 칸 위에 그림) ───────────────
        if (activeTab == MainTab.EVENTS && multiDayInRow.isNotEmpty()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val colW = size.width / 7f
                val barH = BAR_H_DP.dp.toPx()
                val barGap = BAR_GAP_DP.dp.toPx()
                val radius = 4.dp.toPx()
                val barAreaTop = BAR_AREA_TOP_DP.dp.toPx()
                val barY0 = barAreaTop
                val barY1 = barAreaTop + barH + barGap

                val today = monthData.today

                for (e in multiDayInRow) {
                    val slotRow = globalSlots[e.id] ?: continue
                    if (slotRow > 1) continue

                    // 완전히 지난 이벤트는 흐리게
                    val barAlpha = if (e.endDate < today) 0.4f else 1f

                    // 실제 시작/종료를 이 줄 범위로 클램프
                    val barStart = if (e.startDate >= rowFirstDay) e.startDate else rowFirstDay
                    val barEnd = if (e.endDate <= rowLastDay) e.endDate else rowLastDay

                    val colStartIdx = ChronoUnit.DAYS.between(rowFirstDay, barStart).toInt()
                    val colEndIdx = ChronoUnit.DAYS.between(rowFirstDay, barEnd).toInt()

                    val continueLeft = e.startDate < rowFirstDay
                    val continueRight = e.endDate > rowLastDay

                    val x0 = if (continueLeft) 0f else colStartIdx * colW + 2.dp.toPx()
                    val x1 = if (continueRight) size.width else (colEndIdx + 1) * colW - 2.dp.toPx()
                    if (x1 <= x0) continue

                    val barY = if (slotRow == 0) barY0 else barY1
                    val pastel = toPastelColor(e.color)
                    val bg = pastel.asChipBackground()

                    drawBarShape(
                        color = bg,
                        left = x0, top = barY, right = x1, bottom = barY + barH,
                        radius = radius,
                        roundLeft = !continueLeft,
                        roundRight = !continueRight,
                        alpha = barAlpha,
                    )

                    // 제목
                    val titleX = x0 + 4.dp.toPx()
                    val titleMaxW = (x1 - titleX - 2.dp.toPx()).coerceAtLeast(0f).toInt()
                    if (titleMaxW > 24) {
                        val layout = textMeasurer.measure(
                            text = AnnotatedString(e.title),
                            style = TextStyle(fontSize = 9.sp, color = Color.White),
                            constraints = Constraints(maxWidth = titleMaxW),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        drawText(
                            textLayoutResult = layout,
                            topLeft = Offset(titleX, barY + (barH - layout.size.height) / 2f),
                            alpha = barAlpha,
                        )
                    }
                }
            }
        }
    }
}

/** 선택적 모서리 둥글기를 가진 막대를 그린다. */
private fun DrawScope.drawBarShape(
    color: Color,
    left: Float, top: Float, right: Float, bottom: Float,
    radius: Float,
    roundLeft: Boolean,
    roundRight: Boolean,
    alpha: Float = 1f,
) {
    val tl = if (roundLeft) radius else 0f
    val bl = if (roundLeft) radius else 0f
    val tr = if (roundRight) radius else 0f
    val br = if (roundRight) radius else 0f
    drawPath(
        path = Path().apply {
            addRoundRect(
                RoundRect(
                    left = left, top = top, right = right, bottom = bottom,
                    topLeftCornerRadius = CornerRadius(tl),
                    topRightCornerRadius = CornerRadius(tr),
                    bottomRightCornerRadius = CornerRadius(br),
                    bottomLeftCornerRadius = CornerRadius(bl),
                )
            )
        },
        color = color,
        alpha = alpha,
    )
}

@Composable
private fun DayCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    isPast: Boolean,
    isHoliday: Boolean,
    isAdjacentMonth: Boolean,
    activeTab: MainTab,
    singleEvents: List<CalendarEvent>,
    barSlotsUsed: Int,          // 이 칸에서 막대가 차지한 슬롯 수 (0–2)
    barOverflow: Int,           // 슬롯 초과 멀티데이 이벤트 수
    todoCompletion: Pair<Int, Int>?,
    todoProgressStyle: TodoProgressStyle,
    colors: AppColors,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    // 이전/다음 달 → 아주 흐리게; 지난 날짜 → 흐리게
    val alpha = when {
        isAdjacentMonth -> 0.25f
        isPast -> 0.4f
        else -> 1f
    }

    val dateNumColor = when {
        isHoliday -> colors.holiday
        isToday -> colors.background
        else -> colors.primary
    }

    // 막대 슬롯이 차지하고 남은 공간에 칩 표시
    val chipsToShow = (2 - barSlotsUsed).coerceAtLeast(0)
    val visibleEvents = singleEvents.take(chipsToShow)
    val overflow = singleEvents.size - chipsToShow + barOverflow

    Column(
        modifier = modifier
            .alpha(alpha)
            .pointerInput(date) {
                detectTapGestures(
                    onLongPress = { onLongClick() },
                    onTap = { onClick() },
                )
            }
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 날짜 숫자 (오늘/선택 원)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 4.dp)
                .let { m ->
                    when {
                        isToday -> m.drawBehind {
                            drawCircle(color = colors.primary, radius = 11.dp.toPx())
                        }
                        isSelected -> m.drawBehind {
                            drawCircle(
                                color = colors.secondary,
                                radius = 11.dp.toPx(),
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                        }
                        else -> m
                    }
                }
                .let { m ->
                    if (activeTab == MainTab.TODO && todoProgressStyle == TodoProgressStyle.RING && todoCompletion != null) {
                        m.drawBehind {
                            val (done, total) = todoCompletion
                            val sweep = if (total > 0) 360f * done / total else 0f
                            val r = 13.dp.toPx()
                            drawArc(
                                color = colors.secondary,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(center.x - r, center.y - r),
                                size = Size(r * 2, r * 2),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                                alpha = 0.3f,
                            )
                            if (sweep > 0f) {
                                drawArc(
                                    color = colors.primary,
                                    startAngle = -90f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = Offset(center.x - r, center.y - r),
                                    size = Size(r * 2, r * 2),
                                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                        }
                    } else m
                },
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                color = dateNumColor,
                fontSize = 12.sp,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            )
        }

        // Todo 진행 막대 (Todo 모드)
        if (activeTab == MainTab.TODO && todoProgressStyle == TodoProgressStyle.BAR && todoCompletion != null) {
            val (done, total) = todoCompletion
            val frac = if (total > 0) done.toFloat() / total else 0f
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(colors.dim),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(colors.primary),
                )
            }
        }

        // 이벤트 칩 (Events 모드, 하루짜리)
        if (activeTab == MainTab.EVENTS) {
            // 막대 슬롯이 차지한 높이만큼 아래로 밀어 막대와 겹치지 않게
            if (barSlotsUsed > 0) {
                Spacer(Modifier.height((barSlotsUsed * (BAR_H_DP + BAR_GAP_DP)).dp))
            }
            visibleEvents.forEach { event ->
                EventChip(event = event, colors = colors)
            }
            if (overflow > 0) {
                Text("+$overflow", color = colors.secondary, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun EventChip(
    event: CalendarEvent,
    colors: AppColors,
) {
    val pastel = remember(event.color) { toPastelColor(event.color) }
    val bg = pastel.asChipBackground()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .padding(horizontal = 3.dp, vertical = 1.dp),
    ) {
        Text(
            text = event.title,
            color = Color.White,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
