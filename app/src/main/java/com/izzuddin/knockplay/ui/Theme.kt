package com.izzuddin.knockplay.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.izzuddin.knockplay.Position

/** Colours sampled from the reference smart-home app. */
object K {
    val bottom = Color(0xFF090C18)
    val text = Color(0xFFF2F4FA)
    val sub = Color(0xFF9AA1B8)
    val faint = Color(0xFF5D6480)
    val card = Color(0xFF151A2B)
    val cardBorder = Color(0x1FFFFFFF)
    val tile = Color(0x14FFFFFF)
    val iconTile = Color(0xFF232A40)

    val blue = Color(0xFF4F8BF5)
    val blueLight = Color(0xFF8DB3FF)
    val blueCardTop = Color(0xFF2D3F7C)
    val blueCardBottom = Color(0xFF1B244C)
    val blueBorder = Color(0xFF6F93F0)

    val amber = Color(0xFFF2B46A)
    val amberCream = Color(0xFFF3E6CF)
    val amberCardTop = Color(0xFF4A3A2C)
    val amberCardBottom = Color(0xFF231E22)
    val amberBorder = Color(0xFFB98A55)

    val purple = Color(0xFF6E5BF0)
    val purpleCardTop = Color(0xFF3A2F78)
    val purpleCardBottom = Color(0xFF1E1A44)

    val badge = Color(0xFFF0A44B)
    val green = Color(0xFF4CD787)
    val warn = Color(0xFFF0A44B)

    /** Panel tint at the top, changing with where the phone is (like the reference's scenes). */
    fun tint(p: Position, on: Boolean): Color = if (!on) Color(0xFF141A2E) else when (p) {
        Position.TABLE -> Color(0xFF3D3029)      // warm desk light
        Position.HAND -> Color(0xFF2D2E4E)
        Position.POCKET -> Color(0xFF2A2A48)
        Position.SITTING -> Color(0xFF38293F)    // cozy
        Position.WALKING -> Color(0xFF2A2858)
        Position.RUNNING -> Color(0xFF34245A)
        Position.UNKNOWN -> Color(0xFF1C2240)
    }
}

@Composable
fun KnockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = K.blue, onPrimary = Color.White, background = K.bottom, surface = K.card,
            onSurface = K.text, onBackground = K.text, surfaceVariant = K.iconTile, onSurfaceVariant = K.sub,
        ),
        content = content
    )
}
