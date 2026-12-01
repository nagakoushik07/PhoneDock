package com.example.phonedock

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MusicPage() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dock", Context.MODE_PRIVATE) }
    var colorIndex by remember {
        mutableIntStateOf(prefs.getInt("musicColor", palette.lastIndex).coerceIn(0, palette.lastIndex))
    }
    var picking by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf("Laptop") }
    var status by remember { mutableStateOf("Controls not connected yet") }
    // Preview levels, kept separately for each device
    val volume = remember { mutableStateMapOf("Laptop" to 0.5f, "Mobile" to 0.5f) }
    val brightness = remember { mutableStateMapOf("Laptop" to 0.5f, "Mobile" to 0.5f) }
    val color = palette[colorIndex]
    fun press(action: String) { status = "$action on $target: not connected yet" }

    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        SwipeBar("Volume", volume.getValue(target), color) {
            volume[target] = (volume.getValue(target) + it).coerceIn(0f, 1f)
        }

        Column(
            Modifier.weight(1f).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            // 1. Device being controlled
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Laptop", "Mobile").forEach { device ->
                    val back = if (device == target) color else Color(0xFF242424)
                    Button(
                        onClick = { target = device },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = back, contentColor = textOn(back))
                    ) { Text(device) }
                }
            }
            // 2. Song
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("♪", color = color, fontSize = 40.sp)
                Text("Nothing playing", color = Color.White, fontSize = 24.sp)
                Text(status, color = Color.Gray, fontSize = 12.sp)
            }
            // 3. Previous, play or pause, next
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaButton(0, "Previous", 64.dp, color) { press("Previous") }
                MediaButton(1, "Play or pause", 76.dp, color) { press("Play/Pause") }
                MediaButton(2, "Next", 64.dp, color) { press("Next") }
            }
            TextButton(onClick = { picking = true }) { Text("Button color", color = Color.Gray) }
        }

        SwipeBar("Brightness", brightness.getValue(target), color) {
            brightness[target] = (brightness.getValue(target) + it).coerceIn(0f, 1f)
        }
    }

    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Button color") },
            text = {
                ColorPicker(colorIndex) {
                    colorIndex = it
                    prefs.edit().putInt("musicColor", it).apply()
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("Done") } }
        )
    }
}

// Swipe up to raise, down to lower. A full-height swipe covers 0 to 100%.
@Composable
fun SwipeBar(label: String, value: Float, color: Color, onChange: (Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    Column(
        Modifier.width(100.dp).fillMaxHeight()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF111111))
            .pointerInput(Unit) {
                detectVerticalDragGestures { pointer, amount ->
                    pointer.consume()
                    change(-amount / size.height)
                }
            }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("${(value * 100).toInt()}%", color = Color.White, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.weight(1f).width(14.dp)) {
            drawRect(Color(0xFF333333))
            val filled = size.height * value
            drawRect(color, Offset(0f, size.height - filled), Size(size.width, filled))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, color = Color.Gray, fontSize = 12.sp)
    }
}

// kind: 0 = previous, 1 = play/pause, 2 = next
@Composable
fun MediaButton(kind: Int, label: String, size: Dp, color: Color, onClick: () -> Unit) {
    val ink = textOn(color)
    Box(
        Modifier.size(size).clip(CircleShape).background(color)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(size * 0.45f)) {
            val w = this.size.width
            val h = this.size.height
            fun triangle(from: Float, tip: Float) {
                val path = Path().apply {
                    moveTo(from, h * 0.15f)
                    lineTo(tip, h * 0.5f)
                    lineTo(from, h * 0.85f)
                    close()
                }
                drawPath(path, ink)
            }
            fun bar(x: Float) = drawRect(ink, Offset(x, h * 0.15f), Size(w * 0.13f, h * 0.7f))
            when (kind) {
                0 -> { bar(w * 0.12f); triangle(w * 0.88f, w * 0.28f) }
                1 -> { triangle(0f, w * 0.55f); bar(w * 0.62f); bar(w * 0.85f) }
                else -> { triangle(w * 0.12f, w * 0.72f); bar(w * 0.75f) }
            }
        }
    }
}
