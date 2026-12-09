package com.example.phonedock

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val clockColors = listOf(
    0xFFFFFFFF, 0xFF8AB4F8, 0xFFB2E5EA, 0xFFFFE97A,
    0xFFFFAA4D, 0xFFFF5252, 0xFF69F0AE, 0xFF111111
).map { Color(it) }

@Composable
fun HomePage(wallpaper: Wallpaper, onEditing: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dock", Context.MODE_PRIVATE) }
    var style by remember {
        mutableIntStateOf(prefs.getInt("homeStyle", SPLIT).coerceIn(0, clockNames.lastIndex))
    }
    var use24 by remember { mutableStateOf(prefs.getBoolean("use24", false)) }
    var colorIndex by remember {
        mutableIntStateOf(prefs.getInt("clockColor", 0).coerceIn(0, clockColors.lastIndex))
    }
    var depth by remember { mutableStateOf(prefs.getBoolean("depth", true)) }
    var clockScale by remember { mutableFloatStateOf(prefs.getFloat("clockScale", 1f)) }
    var clockX by remember { mutableFloatStateOf(prefs.getFloat("clockX", 0.5f)) }
    var clockY by remember { mutableFloatStateOf(prefs.getFloat("clockY", 0.46f)) }
    var zoom by remember { mutableFloatStateOf(prefs.getFloat("zoom", 1f)) }
    var panX by remember { mutableFloatStateOf(prefs.getFloat("panX", 0f)) }
    var panY by remember { mutableFloatStateOf(prefs.getFloat("panY", 0f)) }
    var dim by remember { mutableFloatStateOf(prefs.getFloat("dim", 0.15f)) }
    var tilt by remember { mutableFloatStateOf(prefs.getFloat("tilt", 0f)) }
    var editing by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(Date()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) wallpaper.choose(it)
    }
    val notifyEditing by rememberUpdatedState(onEditing)
    fun setEditing(value: Boolean) {
        editing = value
        notifyEditing(value)
    }
    DisposableEffect(Unit) { onDispose { notifyEditing(false) } }

    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            // Wake just after the next full second
            delay(1000 - System.currentTimeMillis() % 1000)
        }
    }

    // The picture and cutout use identical settings so they line up exactly
    @Composable
    fun Layer(bitmap: android.graphics.Bitmap) {
        val image = remember(bitmap) { bitmap.asImageBitmap() }
        Image(
            image, contentDescription = null,
            // The first layer tilts around the center and enlarges to hide empty corners
            modifier = Modifier.fillMaxSize().graphicsLayer {
                rotationZ = tilt
                val angle = Math.toRadians(abs(tilt).toDouble())
                val shape = max(size.width, size.height) / max(1f, min(size.width, size.height))
                val cover = (cos(angle) + sin(angle) * shape).toFloat()
                scaleX = cover
                scaleY = cover
            }.graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                transformOrigin = TransformOrigin((panX + 1) / 2, (panY + 1) / 2)
            },
            alignment = BiasAlignment(panX, panY),
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.tint(Color.Black.copy(alpha = dim), BlendMode.SrcAtop)
        )
    }

    Box(
        Modifier.fillMaxSize().clipToBounds()
            .pointerInput(Unit) { detectTapGestures(onLongPress = { setEditing(true) }) }
    ) {
        // Layer 1: full picture
        wallpaper.background?.let { Layer(it) }

        // Layer 2: clock
        Canvas(Modifier.fillMaxSize()) {
            drawClock(style, now, use24, Offset(size.width * clockX, size.height * clockY),
                clockScale, clockColors[colorIndex])
        }

        // Layer 3: the subject, in front of the clock
        if (depth && wallpaper.background != null) {
            wallpaper.cutout?.let { Layer(it) }
        }

        // Front: date stays readable above the subject
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * clockX, size.height * clockY)
            val half = clockHalfHeight(style, clockScale)
            val half12 = if (use24) "" else "  " + SimpleDateFormat("a", Locale.US).format(now)
            val date = SimpleDateFormat("EEE, dd-MM-yy", Locale.US).format(now) + half12
            val dateY = (center.y + half + 22.dp.toPx())
                .coerceAtMost(size.height - 48.dp.toPx())
            label(date, center.x, dateY, 18.dp.toPx(), Color.White)
            if (style == SPLIT) {
                val seconds = SimpleDateFormat("ss", Locale.US).format(now)
                val secondsY = (center.y - half - 16.dp.toPx()).coerceAtLeast(24.dp.toPx())
                label(seconds, center.x, secondsY, 28.dp.toPx(), Color.White)
            }
        }

        // Notification icons only
        Row(
            Modifier.align(Alignment.TopEnd).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sampleNotes.distinctBy { it.app }.forEach { AppIcon(it.icon, 32) }
        }

        if (!editing) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(12.dp).size(40.dp)
                    .background(Color(0x66000000), CircleShape)
                    .clickable(onClickLabel = "Customize Home") { setEditing(true) },
                contentAlignment = Alignment.Center
            ) { Text("⚙", color = Color.White, fontSize = 20.sp) }
        } else {
            BackHandler { setEditing(false) }
            // Side panel, so changes can be seen while editing
            Column(
                Modifier.align(Alignment.CenterEnd).width(300.dp).fillMaxHeight()
                    .background(Color(0xEE121212))
                    .pointerInput(Unit) { detectTapGestures() }
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(onClick = { setEditing(false) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Done")
                }
                Heading("Clock style")
                clockNames.indices.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { i ->
                            FilterChip(
                                selected = style == i,
                                onClick = {
                                    style = i
                                    prefs.edit().putInt("homeStyle", i).apply()
                                },
                                label = { Text(clockNames[i]) }
                            )
                        }
                    }
                }
                Toggle("24-hour time", use24) {
                    use24 = it
                    prefs.edit().putBoolean("use24", it).apply()
                }
                Heading("Clock color")
                clockColors.indices.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { i ->
                            Box(
                                Modifier.size(36.dp)
                                    .background(clockColors[i], CircleShape)
                                    .border(if (i == colorIndex) 3.dp else 1.dp,
                                        if (i == colorIndex) Color.White else Color.DarkGray,
                                        CircleShape)
                                    .clickable {
                                        colorIndex = i
                                        prefs.edit().putInt("clockColor", i).apply()
                                    }
                            )
                        }
                    }
                }
                Adjust("Clock size", clockScale, 0.5f..1.3f, { clockScale = it }) {
                    prefs.edit().putFloat("clockScale", clockScale).apply()
                }
                Adjust("Clock left / right", clockX, 0.2f..0.8f, { clockX = it }) {
                    prefs.edit().putFloat("clockX", clockX).apply()
                }
                Adjust("Clock up / down", clockY, 0.2f..0.75f, { clockY = it }) {
                    prefs.edit().putFloat("clockY", clockY).apply()
                }

                Heading("Background picture")
                Button(
                    enabled = !wallpaper.busy,
                    onClick = {
                        picker.launch(PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) { Text("Choose picture") }
                if (wallpaper.message.isNotEmpty()) {
                    Text(wallpaper.message, color = Color.LightGray, fontSize = 12.sp)
                }
                if (wallpaper.background != null) {
                    Toggle("Depth effect", depth) {
                        depth = it
                        prefs.edit().putBoolean("depth", it).apply()
                    }
                    OutlinedButton(enabled = !wallpaper.busy,
                        onClick = { wallpaper.retryCutout() }) { Text("Retry cutout") }
                    Toggle("Tint other pages with picture", wallpaper.glass) {
                        wallpaper.setGlass(it)
                    }
                    OutlinedButton(enabled = !wallpaper.busy,
                        onClick = { wallpaper.rotate() }) { Text("⟳ Rotate 90°") }
                    Adjust("Tilt: ${tilt.roundToInt()}°", tilt, -45f..45f, { tilt = it }) {
                        prefs.edit().putFloat("tilt", tilt).apply()
                    }
                    TextButton(onClick = {
                        tilt = 0f
                        prefs.edit().putFloat("tilt", 0f).apply()
                    }) { Text("Reset tilt") }
                    Adjust("Picture zoom", zoom, 1f..2f, { zoom = it }) {
                        prefs.edit().putFloat("zoom", zoom).apply()
                    }
                    Adjust("Picture left / right", panX, -1f..1f, { panX = it }) {
                        prefs.edit().putFloat("panX", panX).apply()
                    }
                    Adjust("Picture up / down", panY, -1f..1f, { panY = it }) {
                        prefs.edit().putFloat("panY", panY).apply()
                    }
                    Adjust("Darken picture", dim, 0f..0.7f, { dim = it }) {
                        prefs.edit().putFloat("dim", dim).apply()
                    }
                    TextButton(enabled = !wallpaper.busy, onClick = { wallpaper.remove() }) {
                        Text("Remove picture")
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, color = Color.White, fontSize = 14.sp)
}

@Composable
private fun Toggle(text: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@Composable
private fun Adjust(
    text: String, value: Float, range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit, onSave: () -> Unit
) {
    Text(text, color = Color.LightGray, fontSize = 12.sp)
    Slider(value = value, onValueChange = onChange, valueRange = range,
        onValueChangeFinished = onSave)
}
