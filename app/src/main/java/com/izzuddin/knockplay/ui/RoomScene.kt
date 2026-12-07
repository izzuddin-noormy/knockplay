package com.izzuddin.knockplay.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.izzuddin.knockplay.Position
import kotlin.math.PI
import kotlin.math.sin

/**
 * The 3D apartment. A glowing marker sits where the phone is (desk, kitchen island, jacket pocket,
 * sofa, or the garden path when walking/running). Drag sideways to rotate. Lights come on when
 * knock control is on. [zoomed] flies the camera in to the phone's spot (detail view).
 */
@Composable
fun RoomScene(
    position: Position,
    active: Boolean,
    zoomed: Boolean,
    gestureCount: Int,
    lastKnocks: Int,
    modifier: Modifier = Modifier,
    showTag: Boolean = true,
    focus: Position? = null,     // spot to zoom into (defaults to where the phone is)
    yaw: Float = 0f,             // rotation from dragging (radians)
    awake: Boolean = false,      // wake knock received: marker turns amber, waiting for a command
) {
    val inf = rememberInfiniteTransition(label = "room")
    val clock by inf.animateFloat(
        0f, 3600f, infiniteRepeatable(tween(3_600_000, easing = LinearEasing), RepeatMode.Restart), label = "clock"
    )
    val light by animateFloatAsState(if (active) 1f else 0f, tween(900), label = "light")
    val zoom by animateFloatAsState(if (zoomed) 2.15f else 1f, tween(750, easing = FastOutSlowInEasing), label = "zoom")

    // marker flight between spots
    val last = remember { floatArrayOf(Room.W / 2, Room.D / 2, 1.2f) }
    val from = remember { floatArrayOf(Room.W / 2, Room.D / 2, 1.2f) }
    val travel = remember { Animatable(1f) }
    LaunchedEffect(position) {
        from[0] = last[0]; from[1] = last[1]; from[2] = last[2]
        travel.snapTo(0f)
        travel.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
    }
    val ripple = remember { Animatable(1f) }
    LaunchedEffect(gestureCount) {
        if (gestureCount > 0) { ripple.snapTo(0f); ripple.animateTo(1f, tween(1600, easing = LinearEasing)) }
    }
    val measurer = rememberTextMeasurer()
    val path = remember { Path() }

    Canvas(modifier) {
        val moving = position == Position.WALKING || position == Position.RUNNING
        val speed = if (position == Position.RUNNING) 3.0f else 1.2f
        val wx = Room.walkX(clock, speed)
        val target = Room.spot(position, wx)
        val t = travel.value
        val arc = sin(PI.toFloat() * t) * 1.6f
        val mp = floatArrayOf(
            from[0] + (target[0] - from[0]) * t,
            from[1] + (target[1] - from[1]) * t,
            from[2] + (target[2] - from[2]) * t + arc,
        )
        last[0] = mp[0]; last[1] = mp[1]; last[2] = mp[2]

        val sway = 0.07f * sin(clock * 0.22f)
        val focusPt = if (focus != null && focus != position) Room.spot(focus, wx) else mp
        val f = Room.render(yaw + sway, size.width, size.height, light, zoom, focusPt[0], focusPt[1])

        fun poly(p: Room.Poly) {
            path.reset()
            path.moveTo(p.xs[0], p.ys[0])
            for (i in 1 until p.xs.size) path.lineTo(p.xs[i], p.ys[i])
            path.close()
            drawPath(path, Color(p.color))
            if ((p.color ushr 24) == 0xFF) drawPath(path, Color(p.color), style = Stroke(0.8f)) // hide seams
        }
        f.polys.forEach { poly(it) }
        f.overlay.forEach { poly(it) }
        for (pl in f.pools) {
            if ((pl.color ushr 24) == 0) continue
            val c = Offset(pl.x, pl.y)
            withTransform({ scale(1f, pl.ry / pl.rx, c) }) {
                drawCircle(Brush.radialGradient(listOf(Color(pl.color), Color.Transparent), c, pl.rx), pl.rx, c)
            }
        }
        for (g in f.glows) {
            if ((g.color ushr 24) == 0) continue
            val c = Offset(g.x, g.y)
            drawCircle(Brush.radialGradient(listOf(Color(g.color), Color.Transparent), c, g.r), g.r, c)
        }

        val cam = f.cam
        val blue = if (awake) K.amber else K.blue
        if (moving && t >= 1f) {
            for (fp in Room.footprints(wx, if (position == Position.RUNNING) 0.95f else 0.55f, 9)) {
                val c = Offset(cam.sx(fp[0], fp[1], fp[2]), cam.sy(fp[0], fp[1], fp[2]))
                drawOval(blue.copy(alpha = 0.8f * (1 - fp[3])), c - Offset(0.16f * cam.s, 0.07f * cam.s), Size(0.32f * cam.s, 0.14f * cam.s))
            }
        }
        if (position == Position.UNKNOWN) return@Canvas

        // marker: beam to the floor, floor ring, halo, white core
        val m = Offset(cam.sx(mp[0], mp[1], mp[2]), cam.sy(mp[0], mp[1], mp[2]))
        val floorY = cam.sy(mp[0], mp[1], 0f).coerceAtLeast(m.y)
        val pulse = 0.5f + 0.5f * sin(clock * (if (awake) 7f else 3.2f))
        val a = 0.35f + 0.65f * light
        drawLine(Brush.verticalGradient(listOf(blue.copy(alpha = 0.7f * a), Color.Transparent), m.y, floorY), m, Offset(m.x, floorY), 2.5f)
        val rr = (0.55f + 0.15f * pulse) * cam.s
        drawOval(blue.copy(alpha = 0.55f * a), Offset(m.x - rr * 1.22f, floorY - rr * 0.7f), Size(rr * 2.44f, rr * 1.4f), style = Stroke(2.2f))
        drawCircle(Brush.radialGradient(listOf(blue.copy(alpha = 0.75f * a), Color.Transparent), m, 1.1f * cam.s), 1.1f * cam.s, m)
        drawCircle(Color.White.copy(alpha = 0.6f + 0.4f * a), 0.16f * cam.s + 2f, m)

        // knock ripples, one ring per knock
        if (ripple.value < 1f && lastKnocks > 0) {
            for (i in 0 until lastKnocks) {
                val p = ((ripple.value - i * 0.14f) / 0.7f).coerceIn(0f, 1f)
                if (p <= 0f || p >= 1f) continue
                val r = (0.3f + p * 2.6f) * cam.s
                drawOval(blue.copy(alpha = 1f - p), Offset(m.x - r * 1.22f, m.y - r * 0.7f), Size(r * 2.44f, r * 1.4f), style = Stroke(3f * (1 - p) + 1f))
            }
        }

        // floating tag
        if (showTag && t >= 0.95f) {
            val layout = measurer.measure(position.label, TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
            val pad = 10f
            val w = layout.size.width + pad * 2
            val h = layout.size.height + 8f
            val tl = Offset(m.x - w / 2, m.y - h - 0.75f * cam.s - 8f)
            drawRoundRect(Color(0xE6121834), tl, Size(w, h), CornerRadius(h / 2))
            drawRoundRect(blue.copy(alpha = 0.7f), tl, Size(w, h), CornerRadius(h / 2), style = Stroke(1.5f))
            drawText(layout, topLeft = tl + Offset(pad, 4f))
        }
    }
}
