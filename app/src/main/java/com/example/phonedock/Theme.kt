package com.example.phonedock

import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

private val light = Color(0xFFC9C9C9)
private val mid = Color(0xFF4A4A4A)
private val ink = Color(0xFF161616)
private val panel = Color(0xFF242424)

// Gray everywhere: buttons, switches, sliders, chips, dialogs and text fields
val grayScheme = darkColorScheme(
    primary = light, onPrimary = ink,
    primaryContainer = mid, onPrimaryContainer = Color.White,
    secondary = light, onSecondary = ink,
    secondaryContainer = mid, onSecondaryContainer = Color.White,
    tertiary = light, onTertiary = ink,
    tertiaryContainer = mid, onTertiaryContainer = Color.White,
    background = Color.Black, onBackground = Color.White,
    surface = panel, onSurface = Color.White,
    surfaceVariant = Color(0xFF333333), onSurfaceVariant = Color(0xFFCFCFCF),
    surfaceTint = Color(0xFF808080),
    surfaceContainerLowest = Color(0xFF101010),
    surfaceContainerLow = Color(0xFF1C1C1C),
    surfaceContainer = panel,
    surfaceContainerHigh = Color(0xFF2C2C2C),
    surfaceContainerHighest = Color(0xFF363636),
    outline = Color(0xFF8A8A8A), outlineVariant = Color(0xFF4D4D4D),
    inversePrimary = mid
)

// Panel colors. They follow the Home picture when the theme tint is on.
val LocalCard = compositionLocalOf { Color(0xFF1C1C1C) }
val LocalCardStrong = compositionLocalOf { Color(0xFF4A4A4A) }
