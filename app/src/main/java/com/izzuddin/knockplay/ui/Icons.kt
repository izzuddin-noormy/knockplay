package com.izzuddin.knockplay.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/** Thin outline icons (24-unit grid), in the style of the reference app. */
enum class Ico {
    HOME, SLIDERS, POWER, BACK, PLUS, MINUS, SPARKLE, CHEVRON_DOWN,
    PLAY_PAUSE, NEXT, PREV, VOL_UP, VOL_DOWN, NONE,
    VIBRATE, SHIELD, MUSIC, BELL, BATTERY, TARGET, SHARE, KNOCK,
    DESK, HAND, POCKET, SOFA, WALK, RUN, PHONE,
}

@Composable
fun Icon(icon: Ico, color: Color, modifier: Modifier) {
    Canvas(modifier) { drawIco(icon, color) }
}

fun DrawScope.drawIco(icon: Ico, color: Color) {
    val u = size.minDimension / 24f
    val st = Stroke(width = 1.7f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun ln(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, p(x1, y1), p(x2, y2), st.width, StrokeCap.Round)
    fun path(block: Path.() -> Unit) = drawPath(Path().apply(block), color, style = st)
    fun Path.m(x: Float, y: Float) = moveTo(x * u, y * u)
    fun Path.l(x: Float, y: Float) = lineTo(x * u, y * u)
    fun Path.q(cx: Float, cy: Float, x: Float, y: Float) = quadraticTo(cx * u, cy * u, x * u, y * u)
    fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) =
        drawRoundRect(color, p(x, y), Size(w * u, h * u), CornerRadius(r * u), style = st)
    fun circle(x: Float, y: Float, r: Float) = drawCircle(color, r * u, p(x, y), style = st)
    fun dot(x: Float, y: Float, r: Float) = drawCircle(color, r * u, p(x, y))

    when (icon) {
        Ico.HOME -> path { m(3.5f, 11f); l(12f, 4f); l(20.5f, 11f); m(5.5f, 9.5f); l(5.5f, 20f); l(18.5f, 20f); l(18.5f, 9.5f); m(10f, 20f); l(10f, 14f); l(14f, 14f); l(14f, 20f) }
        Ico.SLIDERS -> { ln(4f, 8f, 20f, 8f); ln(4f, 16f, 20f, 16f); circle(9f, 8f, 2.2f); circle(15f, 16f, 2.2f) }
        Ico.POWER -> { drawArc(color, -55f, 290f, false, p(5f, 5.5f), Size(14f * u, 14f * u), style = st); ln(12f, 3.5f, 12f, 11f) }
        Ico.BACK -> path { m(14.5f, 5.5f); l(8f, 12f); l(14.5f, 18.5f) }
        Ico.PLUS -> { ln(12f, 5f, 12f, 19f); ln(5f, 12f, 19f, 12f) }
        Ico.MINUS -> ln(5f, 12f, 19f, 12f)
        Ico.SPARKLE -> {
            path { m(10f, 3f); q(10.8f, 9.2f, 17f, 10f); q(10.8f, 10.8f, 10f, 17f); q(9.2f, 10.8f, 3f, 10f); q(9.2f, 9.2f, 10f, 3f) }
            path { m(18f, 15f); q(18.3f, 17.7f, 21f, 18f); q(18.3f, 18.3f, 18f, 21f); q(17.7f, 18.3f, 15f, 18f); q(17.7f, 17.7f, 18f, 15f) }
        }
        Ico.CHEVRON_DOWN -> path { m(6f, 9f); l(12f, 15f); l(18f, 9f) }
        Ico.PLAY_PAUSE -> { path { m(4f, 6f); l(12f, 12f); l(4f, 18f); l(4f, 6f) }; ln(16f, 6.5f, 16f, 17.5f); ln(20f, 6.5f, 20f, 17.5f) }
        Ico.NEXT -> { path { m(5f, 6f); l(14f, 12f); l(5f, 18f); l(5f, 6f) }; ln(18.5f, 6f, 18.5f, 18f) }
        Ico.PREV -> { path { m(19f, 6f); l(10f, 12f); l(19f, 18f); l(19f, 6f) }; ln(5.5f, 6f, 5.5f, 18f) }
        Ico.VOL_UP, Ico.VOL_DOWN -> {
            path { m(3.5f, 9.5f); l(7f, 9.5f); l(11.5f, 5.5f); l(11.5f, 18.5f); l(7f, 14.5f); l(3.5f, 14.5f); l(3.5f, 9.5f) }
            ln(15f, 12f, 21f, 12f); if (icon == Ico.VOL_UP) ln(18f, 9f, 18f, 15f)
        }
        Ico.NONE -> { circle(12f, 12f, 8f); ln(6.5f, 17.5f, 17.5f, 6.5f) }
        Ico.VIBRATE -> { rr(8f, 4f, 8f, 16f, 2f); ln(4.5f, 8.5f, 4.5f, 15.5f); ln(19.5f, 8.5f, 19.5f, 15.5f); ln(2f, 10.5f, 2f, 13.5f); ln(22f, 10.5f, 22f, 13.5f) }
        Ico.SHIELD -> path { m(12f, 3f); l(19.5f, 6f); q(19.5f, 16f, 12f, 21f); q(4.5f, 16f, 4.5f, 6f); l(12f, 3f) }
        Ico.MUSIC -> { path { m(9f, 18f); l(9f, 5.5f); l(19f, 3.5f); l(19f, 16f) }; circle(6.5f, 18f, 2.5f); circle(16.5f, 16f, 2.5f) }
        Ico.BELL -> { path { m(6f, 16.5f); q(7f, 14.5f, 7f, 10.5f); q(7f, 5f, 12f, 5f); q(17f, 5f, 17f, 10.5f); q(17f, 14.5f, 18f, 16.5f); l(6f, 16.5f) }; ln(10.5f, 19.5f, 13.5f, 19.5f) }
        Ico.BATTERY -> { rr(3f, 7.5f, 16f, 9f, 2f); ln(21f, 10.5f, 21f, 13.5f); ln(7f, 10.5f, 7f, 13.5f); ln(10f, 10.5f, 10f, 13.5f) }
        Ico.TARGET -> { circle(12f, 12f, 8.5f); circle(12f, 12f, 4.5f); dot(12f, 12f, 1.3f) }
        Ico.SHARE -> { circle(6f, 12f, 2.3f); circle(18f, 6f, 2.3f); circle(18f, 18f, 2.3f); ln(8f, 11f, 16f, 7f); ln(8f, 13f, 16f, 17f) }
        Ico.KNOCK -> { rr(8f, 3f, 8f, 18f, 2.2f); path { m(3f, 8f); q(1.5f, 12f, 3f, 16f) }; path { m(21f, 8f); q(22.5f, 12f, 21f, 16f) } }
        Ico.PHONE -> { rr(7f, 2.5f, 10f, 19f, 2.4f); ln(10.5f, 18.5f, 13.5f, 18.5f) }
        Ico.DESK -> { ln(3f, 12f, 21f, 12f); ln(5f, 12f, 5f, 20f); ln(19f, 12f, 19f, 20f); rr(9f, 8f, 6f, 2.2f, 0.8f) }
        Ico.HAND -> {
            rr(9f, 2.5f, 7f, 11f, 1.6f)
            path { m(5f, 11f); q(5f, 21f, 12.5f, 21f); q(19.5f, 21f, 19.5f, 12.5f) }
        }
        Ico.POCKET -> { path { m(5f, 8f); l(19f, 8f); l(19f, 14f); q(12f, 21.5f, 5f, 14f); l(5f, 8f) }; rr(9f, 3f, 6f, 7f, 1f) }
        Ico.SOFA -> {
            path { m(5f, 11f); l(5f, 8f); q(5f, 6f, 7f, 6f); l(17f, 6f); q(19f, 6f, 19f, 8f); l(19f, 11f) }
            path { m(3.5f, 17f); l(3.5f, 12.5f); q(3.5f, 11f, 5f, 11f); q(6.5f, 11f, 6.5f, 12.5f); l(6.5f, 14f); l(17.5f, 14f); l(17.5f, 12.5f); q(17.5f, 11f, 19f, 11f); q(20.5f, 11f, 20.5f, 12.5f); l(20.5f, 17f); l(3.5f, 17f) }
            ln(5.5f, 17f, 5.5f, 19f); ln(18.5f, 17f, 18.5f, 19f)
        }
        Ico.WALK -> { circle(13f, 4f, 1.9f); path { m(13f, 7f); l(11.5f, 13f); l(8f, 20.5f) }; path { m(11.5f, 13f); l(15f, 16f); l(15.5f, 20.5f) }; path { m(12.7f, 8.5f); l(9f, 11.5f) }; path { m(12.7f, 8.5f); l(16f, 11f) } }
        Ico.RUN -> { circle(16f, 3.8f, 1.9f); path { m(14.5f, 6.8f); l(11f, 12.5f); l(6f, 14.5f); l(4f, 19f) }; path { m(11f, 12.5f); l(14.5f, 16f); l(18.5f, 15f) }; path { m(13.5f, 8.5f); l(8.5f, 9f) }; path { m(13.5f, 8.5f); l(16.5f, 11.5f); l(19.5f, 9.5f) } }
    }
}
