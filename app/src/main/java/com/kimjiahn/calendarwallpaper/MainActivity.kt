package com.kimjiahn.calendarwallpaper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.kimjiahn.calendarwallpaper.ui.AppRoot
import com.kimjiahn.calendarwallpaper.ui.MainTab
import com.kimjiahn.calendarwallpaper.ui.MainViewModel
import com.kimjiahn.calendarwallpaper.ui.theme.LocalAppColors
import com.kimjiahn.calendarwallpaper.ui.theme.darkAppColors
import com.kimjiahn.calendarwallpaper.widget.TodoWidgetProvider
import com.kimjiahn.calendarwallpaper.worker.ScheduleManager
import com.kimjiahn.calendarwallpaper.worker.WallpaperUpdateWorker
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 내비게이션 바 색을 앱 배경색과 동일하게
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.navigationBarColor = android.graphics.Color.parseColor("#FF141414")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        handleWidgetIntent(intent)
        setContent {
            val scope = rememberCoroutineScope()

            fun hasPermission(p: String) =
                ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

            var hasCalPerm by remember { mutableStateOf(hasPermission(Manifest.permission.READ_CALENDAR)) }
            val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
                hasCalPerm = results[Manifest.permission.READ_CALENDAR] == true
                if (hasCalPerm) {
                    viewModel.loadCalendars()
                    viewModel.checkMisplacedTodos()
                }
            }

            LaunchedEffect(Unit) {
                val needed = buildList {
                    if (!hasPermission(Manifest.permission.READ_CALENDAR)) add(Manifest.permission.READ_CALENDAR)
                    if (!hasPermission(Manifest.permission.WRITE_CALENDAR)) add(Manifest.permission.WRITE_CALENDAR)
                }
                if (needed.isNotEmpty()) {
                    permLauncher.launch(needed.toTypedArray())
                } else {
                    viewModel.loadCalendars()
                    viewModel.checkMisplacedTodos()
                }
                ScheduleManager.scheduleMainComponents(this@MainActivity)
            }

            CompositionLocalProvider(LocalAppColors provides darkAppColors()) {
                MaterialTheme {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        if (!hasCalPerm) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("캘린더 읽기 권한이 필요합니다.", fontSize = 15.sp)
                            }
                        } else {
                            AppRoot(
                                viewModel = viewModel,
                                onApplyWallpaper = {
                                    scope.launch(Dispatchers.IO) {
                                        WallpaperUpdateWorker.enqueue(this@MainActivity, "manual")
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent) {
        val epochDay = intent.getLongExtra(TodoWidgetProvider.EXTRA_DATE, -1L)
        if (epochDay != -1L) {
            viewModel.goToDate(LocalDate.ofEpochDay(epochDay))
            viewModel.setTab(MainTab.TODO)
        }
    }
}
