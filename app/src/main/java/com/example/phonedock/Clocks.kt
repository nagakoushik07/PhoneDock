package com.example.phonedock

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val clockNames = listOf("Split", "Tilted", "Tall", "LED", "Analog")
const val SPLIT = 0
const val TILTED = 1
const val TALL = 2
const val LED = 3
const val ANALOG = 4

private val heavy: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
private val narrow: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)

// Draws text centered on (x, y), both horizontally and vertically
fun DrawScope.label(
    text: String, x: Float, y: Float, textSize: Float, color: Color,
    face: Typeface = narrow, widthScale: Float = 1f, tilt: Float = 0f,
    align: Paint.Align = Paint.Align.CENTER
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        this.textSize = textSize
        typeface = face
        textScaleX = widthScale
        textAlign = align
        setShadowLayer(textSize * 0.04f, 0f, 0f, 0x80000000.toInt())
    }
    val baseline = y - (paint.ascent() + paint.descent()) / 2
    drawIntoCanvas {
        val canvas = it.nativeCanvas
        canvas.save()
        canvas.rotate(tilt, x, y)
        canvas.drawText(text, x, baseline, paint)
        canvas.restore()
    }
}

// Distance from the clock's center to its lower edge, used to place the date
fun DrawScope.clockHalfHeight(style: Int, scale: Float): Float {
    val w = min(size.width * 0.66f, size.height * 1.5f) * scale
    return when (style) {
        SPLIT -> size.height * 0.30f * scale
        TILTED -> w * 0.17f
        TALL -> w * 0.22f
        LED -> w * 0.17f
        else -> w * 0.26f
    }
}

fun DrawScope.drawClock(
    style: Int, now: Date, use24: Boolean, center: Offset, scale: Float, color: Color
) {
    val hours = SimpleDateFormat(if (use24) "HH" else "hh", Locale.US).format(now)
    val minutes = SimpleDateFormat("mm", Locale.US).format(now)
    val seconds = SimpleDateFormat("ss", Locale.US).format(now)
    val w = min(size.width * 0.66f, size.height * 1.5f) * scale
    val x = center.x
    val y = center.y

    when (style) {
        SPLIT -> {
            // Hours and minutes sit apart, leaving the middle for the subject
            val textSize = min(size.height * 0.72f, size.width * 0.36f) * scale
            val gap = size.width * 0.26f
            label(hours, x - gap, y, textSize, color, widthScale = 0.8f)
            label(minutes, x + gap, y, textSize, color.copy(alpha = 0.85f), widthScale = 0.8f)
        }
        TILTED -> {
            val textSize = w * 0.38f
            val step = textSize * 0.55f
            val digits = hours + minutes
            val places = floatArrayOf(-1.65f, -0.7f, 0.7f, 1.65f)
            val tilts = floatArrayOf(-6f, 3f, -4f, 5f)
            digits.forEachIndexed { i, c ->
                val shade = if (i % 2 == 0) color.copy(alpha = 0.6f) else color
                label(c.toString(), x + places[i] * step, y, textSize, shade,
                    face = heavy, tilt = tilts[i])
            }
            label(":", x, y, textSize * 0.7f, Color.White.copy(alpha = 0.6f), face = heavy)
            label(seconds, x + step * 2.6f, y + textSize * 0.2f, textSize * 0.22f, color,
                face = heavy)
        }
        TALL -> {
            val textSize = w * 0.46f
            // Stretching the font vertically gives the tall, slim look
            drawIntoCanvas { it.nativeCanvas.save(); it.nativeCanvas.scale(1f, 1.3f, x, y) }
            label("$hours:$minutes", x, y, textSize, color, widthScale = 0.72f)
            drawIntoCanvas { it.nativeCanvas.restore() }
            label(seconds, x + textSize * 0.76f, y + textSize * 0.3f, textSize * 0.17f, color,
                align = Paint.Align.LEFT)
        }
        LED -> {
            val dw = w * 0.17f
            val dh = dw * 1.8f
            val places = floatArrayOf(-2.5f, -1.3f, 0.3f, 1.5f)
            (hours + minutes).forEachIndexed { i, c ->
                led(c, x + places[i] * dw, y - dh / 2, dw, dh, color)
            }
            val dot = Size(dw * 0.16f, dw * 0.16f)
            drawRect(color, Offset(x - dot.width / 2, y - dh * 0.22f), dot)
            drawRect(color, Offset(x - dot.width / 2, y + dh * 0.12f), dot)
            seconds.forEachIndexed { i, c ->
                led(c, x + dw * (2.75f + i * 0.45f), y + dh * 0.15f,
                    dw * 0.35f, dh * 0.35f, color)
            }
        }
        else -> analog(now, x, y, w, color)
    }
}

private fun DrawScope.led(c: Char, left: Float, top: Float, w: Float, h: Float, color: Color) {
    // Segment order: top, upper right, lower right, bottom, lower left, upper left, middle
    val on = listOf(
        "1111110", "0110000", "1101101", "1111001", "0110011",
        "1011011", "1011111", "1110000", "1111111", "1111011"
    )[c.digitToInt()]
    val t = w * 0.15f
    val half = h / 2
    fun segment(i: Int, x: Float, y: Float, sw: Float, sh: Float) {
        drawRoundRect(
            if (on[i] == '1') color else color.copy(alpha = 0.12f),
            Offset(left + x, top + y), Size(sw, sh), CornerRadius(t / 2, t / 2)
        )
    }
    segment(0, t, 0f, w - 2 * t, t)
    segment(1, w - t, t * 0.6f, t, half - t)
    segment(2, w - t, half + t * 0.4f, t, half - t)
    segment(3, t, h - t, w - 2 * t, t)
    segment(4, 0f, half + t * 0.4f, t, half - t)
    segment(5, 0f, t * 0.6f, t, half - t)
    segment(6, t, half - t / 2, w - 2 * t, t)
}

// Analog face on the left, this month's calendar on the right
private fun DrawScope.analog(now: Date, x: Float, y: Float, w: Float, color: Color) {
    val time = Calendar.getInstance().apply { this.time = now }
    val face = Offset(x - w * 0.27f, y)
    val r = w * 0.22f
    fun point(turn: Float, length: Float): Offset {
        val angle = turn * 2 * Math.PI - Math.PI / 2
        return Offset(face.x + (cos(angle) * length).toFloat(),
            face.y + (sin(angle) * length).toFloat())
    }
    for (i in 0 until 12) {
        drawLine(Color.White, point(i / 12f, r * 0.84f), point(i / 12f, r),
            strokeWidth = r * 0.025f)
    }
    val second = time.get(Calendar.SECOND)
    val minute = time.get(Calendar.MINUTE) + second / 60f
    val hour = time.get(Calendar.HOUR) + minute / 60f
    drawLine(color, face, point(hour / 12f, r * 0.5f), r * 0.07f, StrokeCap.Round)
    drawLine(color, face, point(minute / 60f, r * 0.75f), r * 0.04f, StrokeCap.Round)
    drawLine(Color.Red, face, point(second / 60f, r * 0.82f), r * 0.015f)
    drawCircle(Color.Red, r * 0.04f, face)

    val cell = w * 0.068f
    val left = x + w * 0.03f
    val top = y - cell * 3.3f
    label(SimpleDateFormat("MMMM", Locale.US).format(now).uppercase(Locale.US),
        left, top, cell * 0.75f, Color(0xFFFF4D3D), align = Paint.Align.LEFT)
    "SMTWTFS".forEachIndexed { i, c ->
        label(c.toString(), left + (i + 0.5f) * cell, top + cell, cell * 0.5f, Color.Gray)
    }
    val first = (time.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val offset = first.get(Calendar.DAY_OF_WEEK) - 1
    val today = time.get(Calendar.DAY_OF_MONTH)
    for (day in 1..time.getActualMaximum(Calendar.DAY_OF_MONTH)) {
        val place = offset + day - 1
        val dx = left + (place % 7 + 0.5f) * cell
        val dy = top + (place / 7 + 2) * cell * 0.92f
        if (day == today) drawCircle(Color(0xFFE02B1D), cell * 0.45f, Offset(dx, dy))
        label(day.toString(), dx, dy, cell * 0.55f, if (day == today) Color.White else color)
    }
}
