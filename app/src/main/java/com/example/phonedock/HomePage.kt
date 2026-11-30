package com.example.phonedock

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomePage() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dock", Context.MODE_PRIVATE) }
    var style by remember { mutableIntStateOf(prefs.getInt("clockStyle", 0)) }
    var use24 by remember { mutableStateOf(prefs.getBoolean("use24", false)) }
    var now by remember { mutableStateOf(Date()) }
    var level by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            val info = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (info != null) {
                val raw = info.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = info.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                if (raw >= 0 && scale > 0) level = raw * 100 / scale
                charging = info.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0 &&
                    info.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ==
                    BatteryManager.BATTERY_STATUS_CHARGING
            }
            // Wake just after the next full second
            delay(1000 - System.currentTimeMillis() % 1000)
        }
    }

    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        // Left: batteries. "--" until the device is connected.
        Column(Modifier.width(110.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BatteryCard("Laptop", null, "Not connected")
            BatteryCard("Mobile", null, "Not connected")
            BatteryCard(
                "Dock", if (level >= 0) level else null,
                if (charging) "⚡ Charging" else "Not charging"
            )
        }

        // Center: tap changes the style, long press changes 12/24 hour
        Column(
            Modifier.weight(1f).padding(horizontal = 8.dp).pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        style = (style + 1) % 3
                        prefs.edit().putInt("clockStyle", style).apply()
                    },
                    onLongPress = {
                        use24 = !use24
                        prefs.edit().putBoolean("use24", use24).apply()
                    }
                )
            },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val time = SimpleDateFormat(if (use24) "HHmmss" else "hhmmss", Locale.US).format(now)
            Clock(time, style)
            Spacer(Modifier.height(14.dp))
            val date = SimpleDateFormat("EEE, dd-MM-yy", Locale.US).format(now)
            val half = if (use24) "" else "   " + SimpleDateFormat("a", Locale.US).format(now)
            Text(date + half, color = Color.LightGray, fontSize = 18.sp)
        }

        // Right: notification icons only. Same width as the left keeps the clock centered.
        Column(
            Modifier.width(110.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            sampleNotes.distinctBy { it.app }.forEach { AppIcon(it.icon) }
        }
    }
}

@Composable
fun BatteryCard(name: String, percent: Int?, status: String) {
    Column(
        Modifier.fillMaxWidth()
            .background(Color(0xFF161616), RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Text(name, color = Color.Gray, fontSize = 12.sp)
        Text(if (percent == null) "--%" else "$percent%", color = Color.White, fontSize = 22.sp)
        Text(status, color = Color.Gray, fontSize = 10.sp)
    }
}

// style: 0 = flip cards, 1 = neon, 2 = LED segments. time is "HHmmss".
@Composable
fun Clock(time: String, style: Int) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // 6 digits + 2 colons + gaps fit inside about 7.6 digit widths
        val w: Dp = minOf(maxWidth / 7.6f, 90.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(w * 0.08f)
        ) {
            time.forEachIndexed { i, c ->
                if (i == 2 || i == 4) Colon(w, style)
                when (style) {
                    0 -> FlipDigit(c, w)
                    1 -> NeonDigit(c.toString(), w, w)
                    else -> LedDigit(c, w)
                }
            }
        }
    }
}

@Composable
fun Colon(w: Dp, style: Int) {
    val color = when (style) {
        0 -> Color.White
        1 -> Color(0xFF00E5FF)
        else -> Color(0xFFFF3D3D)
    }
    Canvas(Modifier.size(w * 0.28f, w * 1.6f)) {
        val r = size.width * 0.28f
        drawCircle(color, r, Offset(size.width / 2, size.height * 0.35f))
        drawCircle(color, r, Offset(size.width / 2, size.height * 0.65f))
    }
}

@Composable
fun FlipDigit(c: Char, w: Dp) {
    val fontSize = with(LocalDensity.current) { (w * 1.15f).toSp() }
    Box(
        Modifier.size(w, w * 1.6f).background(
            Brush.verticalGradient(listOf(Color(0xFF363636), Color(0xFF141414))),
            RoundedCornerShape(w * 0.15f)
        ),
        contentAlignment = Alignment.Center
    ) {
        Text(c.toString(), color = Color.White, fontSize = fontSize, fontWeight = FontWeight.Bold)
        // The split line of a flip clock
        Box(Modifier.fillMaxWidth().height(2.dp).background(Color.Black))
    }
}

@Composable
fun NeonDigit(text: String, boxWidth: Dp, w: Dp) {
    val fontSize = with(LocalDensity.current) { (w * 1.35f).toSp() }
    val glow = with(LocalDensity.current) { (w * 0.3f).toPx() }
    Box(Modifier.size(boxWidth, w * 1.8f), contentAlignment = Alignment.Center) {
        Text(
            text, color = Color(0xFFD9FBFF), fontSize = fontSize,
            fontWeight = FontWeight.Light,
            style = TextStyle(shadow = Shadow(Color(0xFF00E5FF), Offset.Zero, glow))
        )
    }
}

@Composable
fun LedDigit(c: Char, w: Dp) {
    // Segment order: top, upper right, lower right, bottom, lower left, upper left, middle
    val on = listOf(
        "1111110", "0110000", "1101101", "1111001", "0110011",
        "1011011", "1011111", "1110000", "1111111", "1111011"
    )[c.digitToInt()]
    Canvas(Modifier.size(w, w * 1.6f)) {
        val t = size.width * 0.15f
        val fullW = size.width
        val half = size.height / 2
        fun segment(i: Int, x: Float, y: Float, sw: Float, sh: Float) {
            drawRoundRect(
                if (on[i] == '1') Color(0xFFFF3D3D) else Color(0xFF260909),
                Offset(x, y), Size(sw, sh), CornerRadius(t / 2, t / 2)
            )
        }
        segment(0, t, 0f, fullW - 2 * t, t)
        segment(1, fullW - t, t * 0.6f, t, half - t)
        segment(2, fullW - t, half + t * 0.4f, t, half - t)
        segment(3, t, size.height - t, fullW - 2 * t, t)
        segment(4, 0f, half + t * 0.4f, t, half - t)
        segment(5, 0f, t * 0.6f, t, half - t)
        segment(6, t, half - t / 2, fullW - 2 * t, t)
    }
}
