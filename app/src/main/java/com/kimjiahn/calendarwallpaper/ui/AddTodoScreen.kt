package com.kimjiahn.calendarwallpaper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kimjiahn.calendarwallpaper.ui.theme.LocalAppColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AddTodoScreen(
    initialDate: LocalDate,
    onSave: (title: String, date: LocalDate) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalAppColors.current
    var title by remember { mutableStateOf("") }
    val date = initialDate
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val dateLabel = remember(date) {
        date.format(DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(16.dp))

        // 헤더
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCancel) {
                Text("취소", color = colors.secondary, fontSize = 15.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("할 일 추가", color = colors.primary, fontSize = 16.sp)
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = {
                    if (title.isNotBlank()) onSave(title.trim(), date)
                },
                enabled = title.isNotBlank(),
            ) {
                Text(
                    "저장",
                    color = if (title.isNotBlank()) colors.primary else colors.dim,
                    fontSize = 15.sp,
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        // 날짜 표시 (변경 불가 — 달력에서 날짜 선택 후 진입)
        Text(dateLabel, color = colors.secondary, fontSize = 13.sp)

        Spacer(Modifier.height(12.dp))

        // 제목 입력
        TextField(
            value = title,
            onValueChange = { title = it },
            placeholder = { Text("할 일 제목", color = colors.dim, fontSize = 16.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (title.isNotBlank()) onSave(title.trim(), date)
            }),
            colors = TextFieldDefaults.colors(
                focusedTextColor = colors.primary,
                unfocusedTextColor = colors.primary,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = colors.secondary,
                unfocusedIndicatorColor = colors.dim,
                cursorColor = colors.primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp),
        )
    }
}
