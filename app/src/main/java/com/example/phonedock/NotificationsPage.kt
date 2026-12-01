package com.example.phonedock

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// Sample data. Real notifications come when the devices are connected.
data class Note(val icon: String, val app: String, val text: String, val source: String)

val sampleNotes = listOf(
    Note("W", "WhatsApp", "Sample message", "Mobile"),
    Note("G", "Gmail", "Sample email", "Mobile"),
    Note("T", "Teams", "Sample meeting alert", "Laptop")
)

data class DockBattery(val percent: Int?, val status: String)

private fun readBattery(context: Context): DockBattery {
    val info = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?: return DockBattery(null, "Unknown")
    val level = info.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = info.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    val state = info.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val status = when (state) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "⚡ Charging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        else -> "Not charging"
    }
    val percent = if (level >= 0 && scale > 0) level * 100 / scale else null
    return DockBattery(percent, status)
}

@Composable
fun NotificationsPage() {
    val context = LocalContext.current
    var dock by remember { mutableStateOf(readBattery(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            dock = readBattery(context)
            delay(5000)
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // "--" until the laptop and main phone are connected
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BatteryCard("Laptop", null, "Not connected", Modifier.weight(1f))
            BatteryCard("Mobile", null, "Not connected", Modifier.weight(1f))
            BatteryCard("Dock", dock.percent, dock.status, Modifier.weight(1f))
        }
        Text("Notifications (sample)", color = Color.White, fontSize = 20.sp)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sampleNotes.forEach { note ->
                Row(
                    Modifier.fillMaxWidth()
                        .background(Color(0xFF1C1C1C), RoundedCornerShape(16.dp))
                        .padding(10.dp),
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
}

@Composable
fun BatteryCard(name: String, percent: Int?, status: String, modifier: Modifier) {
    Column(
        modifier.background(Color(0xFF161616), RoundedCornerShape(14.dp)).padding(10.dp)
    ) {
        Text(name, color = Color.Gray, fontSize = 12.sp)
        Text(if (percent == null) "--%" else "$percent%", color = Color.White, fontSize = 22.sp)
        Text(status, color = Color.Gray, fontSize = 11.sp)
    }
}

@Composable
fun AppIcon(letter: String, size: Int = 40) {
    Box(
        Modifier.size(size.dp).background(Color(0xCC2A2A2A), CircleShape),
        contentAlignment = Alignment.Center
    ) { Text(letter, color = Color.White, fontSize = (size * 0.4f).sp) }
}
