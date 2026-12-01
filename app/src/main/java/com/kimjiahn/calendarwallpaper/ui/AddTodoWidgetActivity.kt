package com.kimjiahn.calendarwallpaper.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.kimjiahn.calendarwallpaper.CalendarWallpaperApp
import com.kimjiahn.calendarwallpaper.data.db.TodoItem
import com.kimjiahn.calendarwallpaper.ui.theme.LocalAppColors
import com.kimjiahn.calendarwallpaper.ui.theme.darkAppColors
import com.kimjiahn.calendarwallpaper.widget.TodoWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class AddTodoWidgetActivity : ComponentActivity() {

    companion object {
        const val EXTRA_DATE = "date_epoch_day"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val epochDay = intent.getLongExtra(EXTRA_DATE, LocalDate.now().toEpochDay())
        val initialDate = LocalDate.ofEpochDay(epochDay)

        setContent {
            CompositionLocalProvider(LocalAppColors provides darkAppColors()) {
                MaterialTheme {
                    AddTodoWidgetDialog(
                        initialDate = initialDate,
                        onSave = { title ->
                            lifecycleScope.launch(Dispatchers.IO) {
                                val db = (application as CalendarWallpaperApp).database
                                db.todoDao().insert(
                                    TodoItem(title = title, dateEpochDay = initialDate.toEpochDay()),
                                )
                                TodoWidgetProvider.notifyAll(this@AddTodoWidgetActivity)
                                finish()
                            }
                        },
                        onCancel = { finish() },
                    )
                }
            }
        }
    }
}

@Composable
private fun AddTodoWidgetDialog(
    initialDate: LocalDate,
    onSave: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalAppColors.current
    var title by remember { mutableStateOf("") }

    val dateLabel = remember(initialDate) {
        initialDate.format(DateTimeFormatter.ofPattern("yyyy년 M월 d일", Locale.KOREAN))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .clickable(onClick = onCancel),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .clickable(onClick = {})  // absorb clicks so they don't dismiss
                .padding(20.dp),
        ) {
            Text("할 일 추가", color = colors.primary, fontSize = 16.sp)
            Text(dateLabel, color = colors.secondary, fontSize = 12.sp)

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("할 일 제목", color = colors.dim, fontSize = 14.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.secondary,
                    unfocusedBorderColor = colors.dim,
                    focusedTextColor = colors.primary,
                    unfocusedTextColor = colors.primary,
                    cursorColor = colors.primary,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (title.isNotBlank()) onSave(title.trim()) }),
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onCancel) {
                    Text("취소", color = colors.secondary)
                }
                TextButton(
                    onClick = { if (title.isNotBlank()) onSave(title.trim()) },
                    enabled = title.isNotBlank(),
                ) {
                    Text("저장", color = if (title.isNotBlank()) colors.primary else colors.dim)
                }
            }
        }
    }
}
