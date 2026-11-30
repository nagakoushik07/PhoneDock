package com.example.phonedock

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Screen stays on while the dock is open
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Full screen: hide status and navigation bars
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) { Dock() }
        }
    }
}

// Sample data. Real notifications come in a later step.
data class Note(val icon: String, val app: String, val text: String, val source: String)

val sampleNotes = listOf(
    Note("W", "WhatsApp", "Sample message", "Mobile"),
    Note("G", "Gmail", "Sample email", "Mobile"),
    Note("T", "Teams", "Sample meeting alert", "Laptop")
)

// Order: Home -> Notifications -> Shortcuts -> Music -> Home
const val PAGE_COUNT = 4

@Composable
fun Dock() {
    // A very large page count, started in the middle, makes the swipe loop
    val start = 10_000 * PAGE_COUNT
    val pager = rememberPagerState(initialPage = start) { start * 2 }

    HorizontalPager(
        state = pager,
        modifier = Modifier.fillMaxSize().background(Color.Black)
    ) { page ->
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            when (page % PAGE_COUNT) {
                0 -> HomePage()
                1 -> NotificationsPage()
                2 -> ShortcutsPage()
                else -> MusicPage()
            }
        }
    }
}

@Composable
fun AppIcon(letter: String) {
    Box(
        Modifier.size(44.dp).background(Color(0xFF2A2A2A), CircleShape),
        contentAlignment = Alignment.Center
    ) { Text(letter, color = Color.White, fontSize = 18.sp) }
}

@Composable
fun NotificationsPage() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Notifications (sample)", color = Color.White, fontSize = 24.sp)
        sampleNotes.forEach { note ->
            Row(
                Modifier.fillMaxWidth()
                    .background(Color(0xFF1C1C1C), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(note.icon)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("${note.app} • ${note.source}", color = Color.White)
                    Text(note.text, color = Color.Gray)
                }
            }
        }
    }
}
