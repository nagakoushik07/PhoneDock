package com.example.phonedock

import android.os.BatteryManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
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
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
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
fun HomePage() {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    var dockBattery by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val battery = context.getSystemService(BatteryManager::class.java)
        while (true) {
            now = Date()
            dockBattery = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            delay(1000)
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(SimpleDateFormat("hh:mm", Locale.getDefault()).format(now),
            color = Color.White, fontSize = 96.sp)
        Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now),
            color = Color.LightGray, fontSize = 22.sp)
        Spacer(Modifier.height(24.dp))
        // Icons only, one per app
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            sampleNotes.distinctBy { it.app }.forEach { AppIcon(it.icon) }
        }
        Spacer(Modifier.height(32.dp))
        // "--" until the laptop and main phone are connected
        Text("Laptop --%    Mobile --%    Dock $dockBattery%",
            color = Color.Gray, fontSize = 16.sp)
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

@Composable
fun ShortcutsPage() {
    var status by remember { mutableStateOf("Laptop not connected yet") }
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Laptop shortcuts", color = Color.White, fontSize = 24.sp)
        listOf("VS Code", "Chrome", "Spotify", "Android Studio").chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { name ->
                    Button(
                        onClick = { status = "$name: laptop not connected yet" },
                        modifier = Modifier.width(170.dp).height(64.dp)
                    ) { Text(name) }
                }
            }
        }
        Text(status, color = Color.Gray)
    }
}

@Composable
fun MusicPage() {
    var target by remember { mutableStateOf("Laptop") }
    var status by remember { mutableStateOf("Controls not connected yet") }
    fun press(action: String) { status = "$action on $target: not connected yet" }

    Column(horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Nothing playing", color = Color.White, fontSize = 24.sp)
        Button(onClick = { target = if (target == "Laptop") "Mobile" else "Laptop" }) {
            Text("Controlling: $target")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { press("Previous") }) { Text("Prev") }
            Button(onClick = { press("Play/Pause") }) { Text("Play/Pause") }
            Button(onClick = { press("Next") }) { Text("Next") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { press("Volume down") }) { Text("Vol -") }
            Button(onClick = { press("Volume up") }) { Text("Vol +") }
        }
        Text(status, color = Color.Gray)
    }
}
