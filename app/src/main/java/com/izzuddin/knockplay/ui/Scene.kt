package com.izzuddin.knockplay.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.izzuddin.knockplay.Position
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Animated isometric scene showing where the phone is: on a table, in your hand, in your pocket
 * (standing or sitting), walking or running. Recognised knocks send ripples out from the phone.
 */
@Composable
fun PositionScene(
    position: Position,
    active: Boolean,
    gestureCount: Int,
    lastKnocks: Int,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "scene")
    val clock by inf.animateFloat(
        initialValue = 0f, targetValue = 600f,
        animationSpec = infiniteRepeatable(tween(600_000, easing = LinearEasing), RepeatMode.Restart),
        label = "clock"
    )
    val ripple = remember { Animatable(1f) }
    LaunchedEffect(gestureCount) {
        if (gestureCount > 0) {
            ripple.snapTo(0f)
            ripple.animateTo(1f, tween(1600, easing = LinearEasing))
        }
    }
    Box(modifier) {
        Crossfade(targetState = position, animationSpec = tween(600), label = "pose") { pos ->
            Canvas(Modifier.fillMaxSize()) {
                drawScene(pos, active, clock, ripple.value, lastKnocks)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// isometric helpers

private class Iso(val cx: Float, val cy: Float, val s: Float) {
    fun p(x: Float, y: Float, z: Float) = Offset(cx + (x - y) * 0.866f * s, cy + (x + y) * 0.5f * s - z * s)
}

private fun DrawScope.poly(c: Color, p0: Offset, p1: Offset, p2: Offset, p3: Offset) {
    val path = Path().apply {
        moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y)
        close()
    }
    drawPath(path, c)
}

private fun DrawScope.box(
    iso: Iso, x0: Float, x1: Float, y0: Float, y1: Float, z0: Float, z1: Float,
    top: Color, left: Color, right: Color,
) {
    // visible faces: top, front-left (y = y1), front-right (x = x1)
    poly(left, iso.p(x0, y1, z1), iso.p(x1, y1, z1), iso.p(x1, y1, z0), iso.p(x0, y1, z0))
    poly(right, iso.p(x1, y0, z1), iso.p(x1, y1, z1), iso.p(x1, y1, z0), iso.p(x1, y0, z0))
    poly(top, iso.p(x0, y0, z1), iso.p(x1, y0, z1), iso.p(x1, y1, z1), iso.p(x0, y1, z1))
}

/** A circle lying flat at height z, seen in isometric. */
private fun DrawScope.isoRing(iso: Iso, x: Float, y: Float, z: Float, r: Float, c: Color, w: Float) {
    val path = Path()
    val n = 48
    for (i in 0..n) {
        val a = (i.toFloat() / n) * 2f * PI.toFloat()
        val o = iso.p(x + r * cos(a), y + r * sin(a), z)
        if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
    }
    drawPath(path, c, style = Stroke(width = w))
}

private fun DrawScope.limb(a: Offset, b: Offset, c: Color, w: Float) =
    drawLine(c, a, b, strokeWidth = w, cap = StrokeCap.Round)

// ---------------------------------------------------------------------------------------------
// scene

private data class P3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: P3) = P3(x + o.x, y + o.y, z + o.z)
}

private fun dir(len: Float, angle: Float) = P3(len * sin(angle), 0f, -len * cos(angle))

private class Pose(
    val hipZ: Float, val lean: Float,
    val thighN: Float, val kneeN: Float, val thighF: Float, val kneeF: Float,
    val armN: Float, val elbowN: Float, val armF: Float, val elbowF: Float,
)

private fun DrawScope.drawScene(pos: Position, active: Boolean, clock: Float, ripple: Float, knocks: Int) {
    val s = min(size.width / 15f, size.height / 12f)
    val iso = Iso(size.width / 2f, size.height * 0.66f, s)
    val figScale = 0.72f                       // person and chair are drawn smaller than the floor
    val isoF = Iso(iso.cx, iso.cy, s * figScale)
    val moving = pos == Position.WALKING || pos == Position.RUNNING
    val speed = when (pos) { Position.RUNNING -> 1.5f; Position.WALKING -> 0.9f; else -> 0f }
    val phase = clock * 2f * PI.toFloat() * speed

    // soft glow behind the slab
    drawCircle(
        Brush.radialGradient(
            listOf(K.accent.copy(alpha = if (active) 0.22f else 0.08f), Color.Transparent),
            center = iso.p(0f, 0f, 0f), radius = 8f * s
        ),
        radius = 8f * s, center = iso.p(0f, 0f, 0f)
    )

    // floor slab with a grid that scrolls when you're walking/running
    box(iso, -5f, 5f, -5f, 5f, -0.6f, 0f, K.floorTop, K.floorLeft, K.floorRight)
    val off = if (moving) (clock * speed * 1.6f) % 1f else 0f
    for (k in 0..9) {
        val x = 5f - ((k + off) % 10f)
        drawLine(K.grid, iso.p(x, -5f, 0f), iso.p(x, 5f, 0f), strokeWidth = 1.2f)
        val y = -5f + k
        drawLine(K.grid, iso.p(-5f, y, 0f), iso.p(5f, y, 0f), strokeWidth = 1.2f)
    }
    // rim light
    val rim = K.accent.copy(alpha = if (active) 0.45f else 0.15f)
    drawLine(rim, iso.p(-5f, 5f, 0f), iso.p(5f, 5f, 0f), strokeWidth = 2f)
    drawLine(rim, iso.p(5f, -5f, 0f), iso.p(5f, 5f, 0f), strokeWidth = 2f)

    // phone position in 3D, filled in by each pose
    var phone = P3(0f, 0f, 2f)
    var phoneFlat = false

    when (pos) {
        Position.TABLE -> {
            // table
            val legC = K.woodSide
            for ((lx, ly) in listOf(-2.2f to -1.5f, 2.0f to -1.5f, -2.2f to 1.3f, 2.0f to 1.3f)) {
                box(iso, lx, lx + 0.25f, ly, ly + 0.25f, 0f, 3f, legC, legC, K.floorRight)
            }
            box(iso, -2.6f, 2.6f, -1.9f, 1.9f, 3f, 3.3f, K.wood, K.woodSide, K.floorLeft)
            phone = P3(0f, 0f, 3.31f)
            phoneFlat = true
        }
        Position.UNKNOWN -> {
            val bob = 0.25f * sin(clock * 1.6f)
            phone = P3(0f, 0f, 3.2f + bob)
            drawOval(
                Color.Black.copy(alpha = 0.3f),
                topLeft = iso.p(0f, 0f, 0f) - Offset(1.2f * s, 0.4f * s), size = Size(2.4f * s, 0.8f * s)
            )
        }
        else -> {
            val pose = poseFor(pos, phase, clock)
            if (pos == Position.SITTING) drawChair(isoF)
            val p = drawFigure(isoF, s * figScale, pose, pos)
            phone = P3(p.x * figScale, p.y * figScale, p.z * figScale)
        }
    }

    // phone glow + ripples
    val center = iso.p(phone.x, phone.y, phone.z)
    val pulse = 0.5f + 0.5f * sin(clock * 3f)
    val glowA = if (active) 0.35f + 0.25f * pulse else 0.12f
    drawCircle(
        Brush.radialGradient(listOf(K.accent.copy(alpha = glowA), Color.Transparent), center, 2.2f * s),
        radius = 2.2f * s, center = center
    )
    if (phoneFlat) {
        poly(
            Color(0xFF0B0F1E), iso.p(-0.5f, -0.95f, phone.z), iso.p(0.5f, -0.95f, phone.z),
            iso.p(0.5f, 0.95f, phone.z), iso.p(-0.5f, 0.95f, phone.z)
        )
        poly(
            K.accent.copy(alpha = if (active) 0.55f else 0.2f), iso.p(-0.4f, -0.85f, phone.z + 0.01f),
            iso.p(0.4f, -0.85f, phone.z + 0.01f), iso.p(0.4f, 0.85f, phone.z + 0.01f), iso.p(-0.4f, 0.85f, phone.z + 0.01f)
        )
    } else {
        val w = 0.55f * s
        val h = 1.0f * s
        drawRoundRect(
            Color(0xFF0B0F1E), topLeft = center - Offset(w / 2, h / 2), size = Size(w, h),
            cornerRadius = CornerRadius(0.15f * s)
        )
        drawRoundRect(
            K.accent.copy(alpha = if (active) 0.75f else 0.25f),
            topLeft = center - Offset(w / 2 - 2f, h / 2 - 2f), size = Size(w - 4f, h - 4f),
            cornerRadius = CornerRadius(0.12f * s), style = Stroke(width = 2.5f)
        )
    }

    // knock ripples: one ring per knock, staggered
    if (ripple < 1f && knocks > 0) {
        for (i in 0 until knocks) {
            val p = ((ripple - i * 0.14f) / 0.7f).coerceIn(0f, 1f)
            if (p <= 0f || p >= 1f) continue
            val a = (1f - p) * 0.9f
            isoRing(iso, phone.x, phone.y, phone.z, 0.4f + p * 3.6f, K.accent.copy(alpha = a), 3f + 3f * (1 - p))
            drawCircle(K.accent2.copy(alpha = a * 0.5f), radius = (0.3f + p * 1.6f) * s, center = center, style = Stroke(2f))
        }
    }
}

private fun poseFor(pos: Position, ph: Float, clock: Float): Pose = when (pos) {
    Position.WALKING -> Pose(
        hipZ = 4.1f + 0.15f * abs(cos(ph)), lean = 0.06f,
        thighN = 0.45f * sin(ph), kneeN = 0.1f + 0.7f * max(0f, -sin(ph - 0.5f)),
        thighF = -0.45f * sin(ph), kneeF = 0.1f + 0.7f * max(0f, sin(ph - 0.5f)),
        armN = -0.4f * sin(ph), elbowN = 0.3f, armF = 0.4f * sin(ph), elbowF = 0.3f,
    )
    Position.RUNNING -> Pose(
        hipZ = 3.9f + 0.35f * abs(cos(ph)), lean = 0.22f,
        thighN = 0.8f * sin(ph), kneeN = 0.3f + 1.3f * max(0f, -sin(ph - 0.4f)),
        thighF = -0.8f * sin(ph), kneeF = 0.3f + 1.3f * max(0f, sin(ph - 0.4f)),
        armN = -0.75f * sin(ph), elbowN = 1.5f, armF = 0.75f * sin(ph), elbowF = 1.5f,
    )
    Position.SITTING -> Pose(
        hipZ = 2.55f, lean = -0.08f + 0.02f * sin(clock * 0.8f),
        thighN = PI.toFloat() / 2, kneeN = PI.toFloat() / 2, thighF = PI.toFloat() / 2, kneeF = PI.toFloat() / 2 - 0.1f,
        armN = 0.35f, elbowN = 0.9f, armF = 0.3f, elbowF = 0.9f,
    )
    Position.HAND -> Pose(
        hipZ = 4.2f, lean = 0.06f + 0.015f * sin(clock * 0.9f),
        thighN = 0.02f, kneeN = 0.03f, thighF = -0.02f, kneeF = 0.03f,
        armN = 0.35f + 0.04f * sin(clock * 1.3f), elbowN = 1.55f, armF = 0.05f, elbowF = 0.2f,
    )
    else -> Pose( // standing, phone in pocket
        hipZ = 4.2f, lean = 0.02f * sin(clock * 0.6f),
        thighN = 0.03f * sin(clock * 0.6f), kneeN = 0.04f, thighF = -0.02f, kneeF = 0.04f,
        armN = 0.06f * sin(clock * 0.7f), elbowN = 0.15f, armF = -0.05f * sin(clock * 0.7f), elbowF = 0.15f,
    )
}

private fun DrawScope.drawChair(iso: Iso) {
    val c = K.woodSide
    for ((lx, ly) in listOf(-1.1f to -1.1f, 1.0f to -1.1f, -1.1f to 0.9f, 1.0f to 0.9f)) {
        box(iso, lx, lx + 0.2f, ly, ly + 0.2f, 0f, 2.2f, c, c, K.floorRight)
    }
    box(iso, -1.2f, -0.95f, -1.2f, 1.2f, 2.4f, 5.4f, K.wood, K.woodSide, K.floorLeft) // backrest
    box(iso, -1.2f, 1.25f, -1.2f, 1.2f, 2.2f, 2.45f, K.wood, K.woodSide, K.floorLeft) // seat
}

/** Draws the mannequin and returns where the phone is (pocket or hand). */
private fun DrawScope.drawFigure(iso: Iso, s: Float, pose: Pose, pos: Position): P3 {
    val hipC = P3(0f, 0f, pose.hipZ)
    val L1 = 2.1f
    val L2 = 2.0f
    fun leg(side: Float, thigh: Float, knee: Float): Triple<P3, P3, P3> {
        val hip = hipC + P3(0f, side * 0.45f, 0f)
        val k = hip + dir(L1, thigh)
        val a = k + dir(L2, thigh - knee)
        return Triple(hip, k, a)
    }
    val shoulderC = hipC + P3(3.0f * sin(pose.lean), 0f, 3.0f * cos(pose.lean))
    fun arm(side: Float, ang: Float, elbow: Float): Triple<P3, P3, P3> {
        val sh = shoulderC + P3(0f, side * 0.75f, -0.15f)
        val e = sh + dir(1.5f, ang)
        val h = e + dir(1.35f, ang + elbow)
        return Triple(sh, e, h)
    }
    val legN = leg(1f, pose.thighN, pose.kneeN)
    val legF = leg(-1f, pose.thighF, pose.kneeF)
    val armN = arm(1f, pose.armN, pose.elbowN)
    val armF = arm(-1f, pose.armF, pose.elbowF)
    fun o(p: P3) = iso.p(p.x, p.y, p.z)

    // shadow
    drawOval(
        Color.Black.copy(alpha = 0.35f),
        topLeft = iso.p(0.4f, 0f, 0f) - Offset(1.6f * s, 0.55f * s), size = Size(3.2f * s, 1.1f * s)
    )

    // far side
    limb(o(armF.first), o(armF.second), K.bodyFar, 0.42f * s)
    limb(o(armF.second), o(armF.third), K.bodyFar, 0.36f * s)
    limb(o(legF.first), o(legF.second), K.bodyFar, 0.62f * s)
    limb(o(legF.second), o(legF.third), K.bodyFar, 0.5f * s)
    limb(o(legF.third), o(legF.third + P3(0.55f, 0f, 0f)), K.bodyFar, 0.36f * s)

    // torso + head
    limb(o(hipC + P3(0f, -0.45f, 0f)), o(hipC + P3(0f, 0.45f, 0f)), K.bodyMid, 0.8f * s)
    limb(o(hipC), o(shoulderC), K.bodyMid, 1.35f * s)
    limb(o(shoulderC + P3(0f, -0.75f, -0.15f)), o(shoulderC + P3(0f, 0.75f, -0.15f)), K.bodyMid, 0.6f * s)
    val headDown = if (pos == Position.HAND) 0.25f else 0f
    val head = shoulderC + P3(0.9f * sin(pose.lean) + headDown, 0f, 0.95f * cos(pose.lean))
    limb(o(shoulderC), o(head), K.bodyMid, 0.4f * s)
    drawCircle(K.bodyNear, radius = 0.62f * s, center = o(head + P3(0f, 0f, 0.15f)))

    // near side
    limb(o(legN.first), o(legN.second), K.bodyNear, 0.62f * s)
    limb(o(legN.second), o(legN.third), K.bodyNear, 0.5f * s)
    limb(o(legN.third), o(legN.third + P3(0.55f, 0f, 0f)), K.bodyNear, 0.36f * s)

    // the phone: in the near front pocket, or held in the near hand
    val phone = if (pos == Position.HAND) {
        armN.third + P3(0.25f, 0f, 0.35f)
    } else {
        val hip = legN.first
        val knee = legN.second
        P3(hip.x + (knee.x - hip.x) * 0.3f + 0.15f, hip.y + 0.35f, hip.z + (knee.z - hip.z) * 0.3f)
    }

    limb(o(armN.first), o(armN.second), K.bodyNear, 0.42f * s)
    limb(o(armN.second), o(armN.third), K.bodyNear, 0.36f * s)
    return phone
}

// ---------------------------------------------------------------------------------------------
// small line icons for the position chips

@Composable
fun PositionIcon(position: Position, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val w = 1.8f * u
        fun pt(x: Float, y: Float) = Offset(x * u, y * u)
        fun ln(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, pt(x1, y1), pt(x2, y2), strokeWidth = w, cap = StrokeCap.Round)
        fun head(x: Float, y: Float) = drawCircle(color, radius = 2.1f * u, center = pt(x, y), style = Stroke(w))
        when (position) {
            Position.TABLE -> {
                ln(3f, 12f, 21f, 12f); ln(5f, 12f, 5f, 20f); ln(19f, 12f, 19f, 20f)
                drawRoundRect(color, topLeft = pt(8.5f, 8f), size = Size(7f * u, 2.2f * u), cornerRadius = CornerRadius(u))
            }
            Position.HAND -> {
                drawRoundRect(color, topLeft = pt(8f, 2.5f), size = Size(8f * u, 12.5f * u), cornerRadius = CornerRadius(1.6f * u), style = Stroke(w))
                val p = Path().apply { moveTo(4.5f * u, 12f * u); quadraticTo(5f * u, 21.5f * u, 12f * u, 21.5f * u); quadraticTo(19f * u, 21.5f * u, 19.5f * u, 12f * u) }
                drawPath(p, color, style = Stroke(w, cap = StrokeCap.Round))
            }
            Position.POCKET -> {
                val p = Path().apply {
                    moveTo(5f * u, 7f * u); lineTo(19f * u, 7f * u); lineTo(19f * u, 14f * u)
                    quadraticTo(12f * u, 22f * u, 5f * u, 14f * u); close()
                }
                drawPath(p, color, style = Stroke(w))
                drawRoundRect(color, topLeft = pt(9f, 2f), size = Size(6f * u, 7f * u), cornerRadius = CornerRadius(u))
            }
            Position.SITTING -> {
                head(10f, 4f); ln(10f, 6.5f, 10f, 13f); ln(10f, 13f, 17f, 13f); ln(17f, 13f, 17f, 20f)
                ln(10f, 9f, 14f, 11.5f); ln(6f, 8f, 6f, 21f); ln(6f, 15f, 14f, 15f)
            }
            Position.WALKING -> {
                head(12.5f, 4f); ln(12.5f, 6.5f, 11.5f, 13f); ln(11.5f, 13f, 8f, 20.5f); ln(11.5f, 13f, 15.5f, 20.5f)
                ln(12.3f, 8.5f, 9f, 12f); ln(12.3f, 8.5f, 15.5f, 11.5f)
            }
            Position.RUNNING -> {
                head(15f, 3.8f); ln(14f, 6.3f, 10.5f, 12.5f); ln(10.5f, 12.5f, 6f, 15f); ln(6f, 15f, 4f, 20f)
                ln(10.5f, 12.5f, 14.5f, 16f); ln(14.5f, 16f, 18.5f, 15f); ln(13f, 8.5f, 8.5f, 9.5f); ln(13f, 8.5f, 16f, 11.5f); ln(16f, 11.5f, 19f, 9.5f)
            }
            Position.UNKNOWN -> {
                drawRoundRect(color, topLeft = pt(8f, 3f), size = Size(8f * u, 16f * u), cornerRadius = CornerRadius(1.6f * u), style = Stroke(w))
            }
        }
    }
}
