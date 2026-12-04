package com.izzuddin.knockplay.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Glow { NONE, BLUE, AMBER, PURPLE }

@Composable
fun GlassSquare(icon: Ico, size: Dp = 44.dp, onClick: (() -> Unit)? = null) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(K.tile)
            .border(1.dp, K.cardBorder, RoundedCornerShape(14.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        contentAlignment = Alignment.Center
    ) { Icon(icon, K.text, Modifier.size(size * 0.5f)) }
}

@Composable
fun CircleButton(icon: Ico, size: Dp = 44.dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(K.tile)
            .border(1.dp, K.cardBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, K.text, Modifier.size(size * 0.46f)) }
}

/** The big glowing blue power button. */
@Composable
fun PowerButton(on: Boolean, size: Dp = 58.dp, icon: Ico = Ico.POWER, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) K.blue else Color(0xFF2A3045), label = "power")
    Box(
        Modifier
            .shadow(if (on) 22.dp else 0.dp, CircleShape, ambientColor = K.blue, spotColor = K.blue)
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(bg.copy(alpha = 1f), bg.copy(alpha = 0.85f))))
            .border(1.dp, if (on) K.blueLight.copy(alpha = 0.7f) else K.cardBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, Color.White, Modifier.size(size * 0.42f)) }
}

/** One of the five equal scene tiles (Bright / Cozy / ... in the reference). */
@Composable
fun ModeTile(icon: Ico, label: String, selected: Boolean, modifier: Modifier, badge: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .shadow(if (selected) 14.dp else 0.dp, shape, ambientColor = K.blue, spotColor = K.blue)
            .height(78.dp)
            .clip(shape)
            .background(
                if (selected) Brush.verticalGradient(listOf(Color(0xFF3B57B8), Color(0xFF223271)))
                else Brush.verticalGradient(listOf(Color(0x1AFFFFFF), Color(0x0DFFFFFF)))
            )
            .border(if (selected) 1.5.dp else 1.dp, if (selected) K.blueBorder else K.cardBorder, shape)
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, if (selected) Color.White else K.sub, Modifier.size(24.dp))
            Spacer(Modifier.height(8.dp))
            Text(label, color = if (selected) Color.White else K.sub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        if (badge) Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(K.green)
        )
    }
}

@Composable
fun FilterPill(label: String, selected: Boolean, badge: Int = 0, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color(0x26FFFFFF) else Color.Transparent)
            .border(1.dp, if (selected) Color(0x26FFFFFF) else Color.Transparent, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = if (selected) K.text else K.sub, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        if (badge > 0) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(K.badge),
                contentAlignment = Alignment.Center
            ) { Text("$badge", color = Color(0xFF2A1A08), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun OutlinePill(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x0DFFFFFF))
            .border(1.dp, K.cardBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(text, color = K.sub, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
}

@Composable
fun SectionLabel(text: String) = Text(
    text.uppercase(), color = K.faint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp,
    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
)

private fun cardBrush(glow: Glow) = when (glow) {
    Glow.NONE -> Brush.verticalGradient(listOf(Color(0xFF1A1F31), Color(0xFF13172A)))
    Glow.BLUE -> Brush.verticalGradient(listOf(K.blueCardTop, K.blueCardBottom))
    Glow.AMBER -> Brush.verticalGradient(listOf(K.amberCardTop, K.amberCardBottom))
    Glow.PURPLE -> Brush.verticalGradient(listOf(K.purpleCardTop, K.purpleCardBottom))
}

private fun glowColor(glow: Glow) = when (glow) {
    Glow.NONE -> Color.Transparent
    Glow.BLUE -> K.blue
    Glow.AMBER -> K.amber
    Glow.PURPLE -> K.purple
}

private fun borderColor(glow: Glow) = when (glow) {
    Glow.NONE -> K.cardBorder
    Glow.BLUE -> K.blueBorder
    Glow.AMBER -> K.amberBorder
    Glow.PURPLE -> K.purple
}

@Composable
private fun IconTile(icon: Ico, glow: Glow) {
    val (bg, fg) = when (glow) {
        Glow.NONE -> K.iconTile to K.sub
        Glow.BLUE -> K.blueLight to Color(0xFF14204A)
        Glow.AMBER -> K.amber to Color(0xFF3A2410)
        Glow.PURPLE -> K.purple to Color.White
    }
    Box(
        Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) { Icon(icon, fg, Modifier.size(22.dp)) }
}

/** Two-column "device" card: icon tile, title, subtitle; glows when on; optional level bar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DeviceCard(
    icon: Ico, title: String, subtitle: String, glow: Glow, modifier: Modifier,
    level: Float? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .shadow(if (glow != Glow.NONE) 16.dp else 0.dp, shape, ambientColor = glowColor(glow), spotColor = glowColor(glow))
            .clip(shape)
            .background(cardBrush(glow))
            .border(1.dp, borderColor(glow).copy(alpha = if (glow == Glow.NONE) 1f else 0.6f), shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, glow)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, color = K.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = K.sub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (level != null && glow != Glow.NONE) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth(level.coerceIn(0.02f, 1f))
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(glowColor(glow))
            )
        }
    }
}

/** Full-width card like "Living AC": icon, title, subtitle, − value +, power. */
@Composable
fun WideCard(
    icon: Ico, title: String, subtitle: String, active: Boolean, value: String,
    onMinus: () -> Unit, onPlus: () -> Unit, onPower: () -> Unit, onClick: () -> Unit,
) {
    val glow = if (active) Glow.BLUE else Glow.NONE
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .shadow(if (active) 18.dp else 0.dp, shape, ambientColor = K.blue, spotColor = K.blue)
            .fillMaxWidth()
            .clip(shape)
            .background(cardBrush(glow))
            .border(1.dp, borderColor(glow).copy(alpha = if (active) 0.7f else 1f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon, glow)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = K.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, color = K.sub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onMinus), contentAlignment = Alignment.Center) {
            Icon(Ico.MINUS, K.sub, Modifier.size(18.dp))
        }
        Text(value, color = if (active) K.text else K.sub, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp))
        Box(Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onPlus), contentAlignment = Alignment.Center) {
            Icon(Ico.PLUS, K.sub, Modifier.size(18.dp))
        }
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (active) K.blueLight else Color(0x1AFFFFFF))
                .clickable(onClick = onPower),
            contentAlignment = Alignment.Center
        ) { Icon(Ico.POWER, if (active) Color(0xFF14204A) else K.sub, Modifier.size(20.dp)) }
    }
}

/** Segmented gradient slider with a white handle (TV backlight / AC screens). */
@Composable
fun SegmentedSlider(value: Float, colors: List<Color>, modifier: Modifier, onChange: (Float) -> Unit) {
    Canvas(
        modifier
            .height(78.dp)
            .clip(RoundedCornerShape(28.dp))
            .pointerInput(Unit) {
                detectTapGestures { onChange((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ -> onChange((change.position.x / size.width).coerceIn(0f, 1f)) }
            }
    ) {
        val r = CornerRadius(size.height / 2.2f)
        drawRoundRect(Color(0xFF0E1222), cornerRadius = r)
        val n = 14
        val w = size.width / n
        val filled = value * size.width
        for (i in 0 until n) {
            val x = i * w
            if (x > filled) break
            val c = colors[(i * colors.size / n).coerceAtMost(colors.size - 1)]
            val ww = minOf(w, filled - x)
            drawRect(c.copy(alpha = 0.55f + 0.45f * (i.toFloat() / n)), Offset(x, 0f), Size(ww, size.height))
        }
        val hw = 70f
        val hx = (filled - hw / 2).coerceIn(0f, size.width - hw)
        drawRoundRect(Color(0xFFF7F4EE), Offset(hx, 4f), Size(hw, size.height - 8f), CornerRadius(size.height / 2.6f))
        drawLine(Color(0xFFBDB8AE), Offset(hx + hw / 2, size.height * 0.38f), Offset(hx + hw / 2, size.height * 0.62f), 4f)
    }
}

/** Bottom tile on detail screens (Mode / Fan speed / Sleep / Airflow in the reference). */
@Composable
fun BottomTile(icon: Ico, label: String, value: String, modifier: Modifier, chevron: Boolean = true, highlight: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .height(118.dp)
            .clip(shape)
            .background(if (highlight) Brush.verticalGradient(listOf(Color(0xFF3B57B8), Color(0xFF223271))) else Brush.verticalGradient(listOf(Color(0xFF1A1F31), Color(0xFF13172A))))
            .border(1.dp, if (highlight) K.blueBorder else K.cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Icon(icon, if (highlight) Color.White else K.blueLight, Modifier.size(26.dp).align(Alignment.TopStart))
        if (chevron) Icon(Ico.CHEVRON_DOWN, K.sub, Modifier.size(18.dp).align(Alignment.TopEnd))
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(label, color = K.sub, fontSize = 13.sp, maxLines = 1)
            Text(value, color = K.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun HintCard(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x0DFFFFFF))
            .border(1.dp, K.cardBorder, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Ico.SPARKLE, K.sub, Modifier.size(26.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, color = K.sub, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

/** Two cards per row. */
@Composable
fun <T> Grid2(items: List<T>, content: @Composable BoxScope.(T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { item -> Box(Modifier.weight(1f)) { content(item) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
