package com.izzuddin.knockplay.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Night-glass palette inspired by smart-home control panels. */
object K {
    val bgTop = Color(0xFF0E1530)
    val bgBottom = Color(0xFF070A16)
    val panel = Color(0xFF111729)
    val card = Color(0xFF171E33)
    val cardHi = Color(0xFF1E2742)
    val stroke = Color(0xFF2A3352)
    val text = Color(0xFFE9ECF5)
    val sub = Color(0xFF8B94AE)
    val faint = Color(0xFF5A6380)
    val accent = Color(0xFF8B7CFF)
    val accent2 = Color(0xFF6D9BFF)
    val good = Color(0xFF5BD6A0)
    val warn = Color(0xFFFFB86B)
    val bad = Color(0xFFFF6B81)

    // scene
    val floorTop = Color(0xFF1C2546)
    val floorLeft = Color(0xFF131A33)
    val floorRight = Color(0xFF0F1529)
    val grid = Color(0x332E3A66)
    val bodyNear = Color(0xFFC9CFE6)
    val bodyMid = Color(0xFFA9B0CC)
    val bodyFar = Color(0xFF7B83A3)
    val wood = Color(0xFF3A3150)
    val woodSide = Color(0xFF2A2340)
}

@Composable
fun KnockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = K.accent,
            onPrimary = Color.White,
            secondary = K.accent2,
            background = K.bgBottom,
            surface = K.card,
            onSurface = K.text,
            onBackground = K.text,
            surfaceVariant = K.cardHi,
            onSurfaceVariant = K.sub,
            outline = K.stroke,
        ),
        content = content
    )
}
