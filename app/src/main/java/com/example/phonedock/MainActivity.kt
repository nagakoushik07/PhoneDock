package com.example.phonedock

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Screen stays on while the dock is open
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        Alarms.restore(this)
        setContent {
            MaterialTheme(colorScheme = grayScheme) { Dock() }
        }
    }

    // Go full screen again after the photo picker or a system popup
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

// Order of the loop
val pageNames = listOf("Home", "Calendar", "Notifications", "Timer & Alarm", "Todos", "Music")

@Composable
fun Dock() {
    val count = pageNames.size
    // A very large page count, started in the middle, makes the swipe loop
    val start = 10_000 * count
    val pager = rememberPagerState(initialPage = start) { start * 2 }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Kept here so picture processing continues if you swipe away from Home
    val wallpaper = remember { Wallpaper(context.applicationContext, scope) }
    var overview by remember { mutableStateOf(false) }
    var editingHome by remember { mutableStateOf(false) }

    val accent = wallpaper.accent
    val tinted = wallpaper.glass && accent != null
    val card = if (tinted) lerp(accent!!, Color.Black, 0.35f).copy(alpha = 0.5f)
        else Color(0xFF1C1C1C)
    val strong = if (tinted) lerp(accent!!, Color.White, 0.15f).copy(alpha = 0.75f)
        else Color(0xFF4A4A4A)
    val backdrop = if (tinted) Brush.verticalGradient(listOf(lerp(Color.Black, accent!!, 0.5f), Color.Black))
        else Brush.verticalGradient(listOf(Color.Black, Color.Black))

    CompositionLocalProvider(LocalCard provides card, LocalCardStrong provides strong) {
    Box(Modifier.fillMaxSize().background(backdrop)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !editingHome && !overview
        ) { page ->
            val inner = Modifier.fillMaxSize()
                .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 40.dp)
            when (page % count) {
                // Home fills the whole screen so the picture has no border
                0 -> HomePage(wallpaper) { editingHome = it }
                1 -> Box(inner) { CalendarPage() }
                2 -> Box(inner) { NotificationsPage() }
                3 -> Box(inner) { TimerPage() }
                4 -> Box(inner) { TodosPage() }
                else -> Box(inner) { MusicPage() }
            }
        }

        RingingBanner(Modifier.align(Alignment.TopCenter))

        if (!overview && !editingHome) {
            OverviewHandle(Modifier.align(Alignment.BottomCenter)) { overview = true }
        }
        if (overview) {
            BackHandler { overview = false }
            Overview(pager.currentPage % count, onClose = { overview = false }) { chosen ->
                val target = pager.currentPage - pager.currentPage % count + chosen
                scope.launch {
                    pager.scrollToPage(target)
                    overview = false
                }
            }
        }
    }
    }
}

// Sits a little above the edge so it doesn't clash with Android's Home gesture
@Composable
fun OverviewHandle(modifier: Modifier, onOpen: () -> Unit) {
    val open by rememberUpdatedState(onOpen)
    Box(
        modifier.padding(bottom = 8.dp).size(220.dp, 30.dp)
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(onDragStart = { total = 0f }) { change, amount ->
                    change.consume()
                    total += amount
                    if (total < -24.dp.toPx()) open()
                }
            }
            .clickable { open() },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(90.dp, 5.dp)
            .background(Color.White.copy(alpha = 0.5f), RoundedCornerShape(3.dp)))
    }
}

@Composable
fun Overview(current: Int, onClose: () -> Unit, onSelect: (Int) -> Unit) {
    val symbols = listOf("🕒", "📅", "🔔", "⏳", "✅", "🎵")
    Column(
        Modifier.fillMaxSize().background(Color(0xF5000000))
            // Blocks touches from reaching the page underneath
            .pointerInput(Unit) { detectVerticalDragGestures { c, _ -> c.consume() } }
            .clickable { onClose() }
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        pageNames.indices.chunked(3).forEach { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { i ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .background(LocalCard.current, RoundedCornerShape(20.dp))
                            .border(2.dp, if (i == current) Color.White else Color.Transparent,
                                RoundedCornerShape(20.dp))
                            .clickable { onSelect(i) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(symbols[i], fontSize = 34.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(pageNames[i], color = Color.White, fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun RingingBanner(modifier: Modifier) {
    val context = LocalContext.current
    var ringing by remember { mutableStateOf(emptyList<Int>()) }
    LaunchedEffect(Unit) {
        while (true) {
            ringing = Alarms.ringingIds(context)
            delay(1000)
        }
    }
    if (ringing.isNotEmpty()) {
        Button(
            onClick = {
                ringing.forEach { Alarms.stopRinging(context, it) }
                ringing = emptyList()
            },
            modifier = modifier.padding(top = 12.dp)
        ) { Text("⏰ Ringing. Tap to stop") }
    }
}
