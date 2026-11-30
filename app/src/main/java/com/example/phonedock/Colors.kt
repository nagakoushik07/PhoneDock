package com.example.phonedock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

val palette = listOf(
    0xFF7C4DFF, 0xFF2962FF, 0xFF00B8D4, 0xFF00C853,
    0xFFFFD600, 0xFFFF6D00, 0xFFD50000, 0xFF424242
).map { Color(it) }

// Black text on light buttons, white text on dark ones
fun textOn(color: Color) = if (color.luminance() > 0.3f) Color.Black else Color.White

@Composable
fun ColorPicker(selected: Int, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        palette.forEachIndexed { i, color ->
            Box(
                Modifier.size(30.dp)
                    .background(color, CircleShape)
                    .border(if (i == selected) 3.dp else 0.dp,
                        if (i == selected) Color.White else Color.Transparent, CircleShape)
                    .clickable { onPick(i) }
            )
        }
    }
}
