package com.kimjiahn.calendarwallpaper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kimjiahn.calendarwallpaper.data.CalendarInfo
import com.kimjiahn.calendarwallpaper.data.PreferencesRepository
import com.kimjiahn.calendarwallpaper.data.TodoProgressStyle
import com.kimjiahn.calendarwallpaper.ui.theme.LocalAppColors

@Composable
fun SettingsScreen(
    prefs: PreferencesRepository,
    allCalendars: List<CalendarInfo>,
    onApplyWallpaper: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalAppColors.current
    var selectedIds by remember { mutableStateOf(prefs.selectedCalendarIds) }
    var progressStyle by remember { mutableStateOf(prefs.todoProgressStyle) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("← 뒤로", color = colors.secondary) }
            Text("설정", color = colors.primary, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
        }
        Spacer(Modifier.height(24.dp))

        // ── 표시할 캘린더 (전체 목록, 체크박스) ──────────────────────────
        SectionHeader("표시할 캘린더", colors.secondary)
        Text(
            "체크 없음 = 전체 표시",
            color = colors.dim, fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        allCalendars.forEach { cal ->
            val checked = selectedIds.isEmpty() || cal.id in selectedIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val newIds = toggleCalendarSelection(selectedIds, cal.id, allCalendars.map { it.id }.toSet())
                        selectedIds = newIds
                        prefs.selectedCalendarIds = newIds
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = {
                        val newIds = toggleCalendarSelection(selectedIds, cal.id, allCalendars.map { it.id }.toSet())
                        selectedIds = newIds
                        prefs.selectedCalendarIds = newIds
                    },
                )
                Column(modifier = Modifier.padding(start = 4.dp)) {
                    Text(cal.displayName, color = colors.primary, fontSize = 14.sp)
                    Text(accountLabel(cal), color = colors.secondary, fontSize = 11.sp)
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = colors.dim)

        // ── 할 일 진행 표시 ───────────────────────────────────────────────
        SectionHeader("할 일 진행 표시", colors.secondary)
        Row(
            modifier = Modifier.fillMaxWidth().clickable {
                progressStyle = TodoProgressStyle.RING; prefs.todoProgressStyle = TodoProgressStyle.RING
            }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = progressStyle == TodoProgressStyle.RING, onClick = {
                progressStyle = TodoProgressStyle.RING; prefs.todoProgressStyle = TodoProgressStyle.RING
            })
            Text("링 (날짜 주변 원호)", color = colors.primary, fontSize = 14.sp)
        }
        Row(
            modifier = Modifier.fillMaxWidth().clickable {
                progressStyle = TodoProgressStyle.BAR; prefs.todoProgressStyle = TodoProgressStyle.BAR
            }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = progressStyle == TodoProgressStyle.BAR, onClick = {
                progressStyle = TodoProgressStyle.BAR; prefs.todoProgressStyle = TodoProgressStyle.BAR
            })
            Text("막대 (날짜 아래 진행 바)", color = colors.primary, fontSize = 14.sp)
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = colors.dim)

        Button(onClick = onApplyWallpaper, modifier = Modifier.fillMaxWidth()) {
            Text("배경화면 지금 적용")
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun toggleCalendarSelection(current: Set<Long>, id: Long, allIds: Set<Long>): Set<Long> {
    return if (current.isEmpty()) {
        allIds - id
    } else {
        val updated = if (id in current) current - id else current + id
        if (updated == allIds) emptySet() else updated
    }
}

private fun accountLabel(cal: CalendarInfo): String = when (cal.accountType) {
    "LOCAL" -> "기기 내부"
    "com.google" -> "Google"
    "com.osp.app.signin" -> "Samsung"
    else -> cal.accountName.ifBlank { cal.accountType }
}

@Composable
private fun SectionHeader(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text, color = color, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
}
