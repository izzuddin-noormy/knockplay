package com.izzuddin.knockplay

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.izzuddin.knockplay.ui.K
import com.izzuddin.knockplay.ui.KnockTheme
import com.izzuddin.knockplay.ui.PositionIcon
import com.izzuddin.knockplay.ui.PositionScene
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val s = Settings(this)
        if (s.enabled && !LiveBus.running.value && notificationsAllowed()) KnockService.start(this)
        setContent { KnockTheme { Screen() } }
    }

    private fun notificationsAllowed() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
}

private enum class Tab(val label: String) { CONTROLS("Controls"), TRAIN("Train"), TUNE("Tune"), SETUP("Setup") }

private val chipPositions = listOf(
    Position.TABLE to "Table", Position.HAND to "Hand", Position.POCKET to "Pocket",
    Position.SITTING to "Sitting", Position.WALKING to "Walking", Position.RUNNING to "Running",
)

@SuppressLint("BatteryLife")
@Composable
private fun Screen() {
    val ctx = LocalContext.current
    val settings = remember { Settings(ctx) }

    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    var enabled by remember { mutableStateOf(settings.enabled) }
    var tab by remember { mutableStateOf(Tab.CONTROLS) }
    val running by LiveBus.running.collectAsState()
    val position by LiveBus.position.collectAsState()
    val usingProfile by LiveBus.usingProfile.collectAsState()
    val gestures by LiveBus.gestureCount.collectAsState()
    val lastKnocks by LiveBus.lastKnocks.collectAsState()
    val training by LiveBus.training.collectAsState()

    val notifOk = remember(refresh) {
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            ctx, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }
    val batteryOk = remember(refresh) {
        ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
    }
    val mediaOk = remember(refresh) { MediaControl.hasMediaAccess(ctx) }
    val setupIssues = listOf(notifOk, batteryOk, mediaOk).count { !it }

    fun turnOn() {
        settings.enabled = true; enabled = true
        KnockService.start(ctx)
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> refresh++; if (granted) turnOn() else { settings.enabled = false; enabled = false } }

    fun toggle() {
        if (!enabled) {
            if (!notifOk && Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else turnOn()
        } else {
            settings.enabled = false; enabled = false
            KnockService.stop(ctx)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(K.bgTop, K.bgBottom)))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ---------------- header ----------------
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(K.card)
                        .border(1.dp, K.stroke, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) { PositionIcon(Position.UNKNOWN, K.text, Modifier.size(24.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("KnockPlay", color = K.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (running) K.good else K.faint)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (running) "Listening · ${position.label}" else "Knock control off",
                            color = K.sub, fontSize = 13.sp
                        )
                    }
                }
                PowerButton(on = enabled) { toggle() }
            }

            // ---------------- hero scene ----------------
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF151D3A), Color(0xFF0B1022))))
                    .border(1.dp, K.stroke, RoundedCornerShape(28.dp))
            ) {
                PositionScene(
                    position = if (running) position else Position.UNKNOWN,
                    active = running, gestureCount = gestures, lastKnocks = lastKnocks,
                    modifier = Modifier.fillMaxSize()
                )
                GestureToast(gestures, lastKnocks, settings, Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (running) position.label else "Tap the power button to start",
                        color = K.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        when {
                            !running -> "Knock control is off"
                            usingProfile != null -> "Using your trained knock · ${usingProfile!!.label}"
                            else -> "Automatic mode · train this position for better accuracy"
                        },
                        color = K.sub, fontSize = 12.sp
                    )
                }
            }

            // ---------------- position chips ----------------
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val pv by LiveBus.profilesVersion.collectAsState()
                val trained = remember(pv, refresh) { settings.profiles().map { it.scenario }.toSet() }
                chipPositions.forEach { (p, label) ->
                    PositionChip(
                        p, label, selected = running && position == p,
                        trained = p.scenario in trained
                    ) { tab = Tab.TRAIN }
                }
            }

            // ---------------- tabs ----------------
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Tab.entries.forEach { t ->
                    val badge = if (t == Tab.SETUP && setupIssues > 0) " · $setupIssues" else ""
                    Pill(t.label + badge, selected = tab == t) { tab = t }
                }
            }

            when (tab) {
                Tab.CONTROLS -> ControlsTab(settings, running)
                Tab.TRAIN -> TrainTab(settings, running, enabled, training) {
                    if (!running && !notifOk && Build.VERSION.SDK_INT >= 33)
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else KnockService.train(ctx, it)
                }
                Tab.TUNE -> TuneTab(settings, running)
                Tab.SETUP -> SetupTab(notifOk, batteryOk, mediaOk) { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
            Spacer(Modifier.height(20.dp))
        }

        // training overlay
        training?.let { TrainingOverlay(it, Modifier.align(Alignment.BottomCenter)) }
    }
}

// =============================================================================================
// header pieces

@Composable
private fun PowerButton(on: Boolean, onClick: () -> Unit) {
    val ring by animateColorAsState(if (on) K.accent else K.stroke, label = "ring")
    Box(
        Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(
                if (on) Brush.radialGradient(listOf(K.accent.copy(alpha = 0.45f), K.card))
                else Brush.radialGradient(listOf(K.cardHi, K.card))
            )
            .border(1.5.dp, ring, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(22.dp)) {
            val c = if (on) Color.White else K.sub
            val w = size.minDimension * 0.11f
            drawArc(
                c, startAngle = -60f, sweepAngle = 300f, useCenter = false,
                topLeft = Offset(w, w), size = Size(size.width - 2 * w, size.height - 2 * w),
                style = Stroke(w, cap = StrokeCap.Round)
            )
            drawLine(c, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height * 0.45f), w, StrokeCap.Round)
        }
    }
}

@Composable
private fun GestureToast(count: Int, knocks: Int, settings: Settings, modifier: Modifier) {
    var shownFor by remember { mutableIntStateOf(0) }
    var visible by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(count) {
        if (count > 0 && count != shownFor) {
            shownFor = count; visible = true
            kotlinx.coroutines.delay(1800); visible = false
        }
    }
    AnimatedVisibility(visible, modifier, enter = fadeIn(), exit = fadeOut()) {
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(K.accent.copy(alpha = 0.22f))
                .border(1.dp, K.accent.copy(alpha = 0.6f), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("●".repeat(knocks.coerceIn(1, 3)), color = K.accent, fontSize = 12.sp)
            Spacer(Modifier.width(8.dp))
            Text(settings.action(knocks.coerceIn(1, 3)).label, color = K.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun PositionChip(p: Position, label: String, selected: Boolean, trained: Boolean, onClick: () -> Unit) {
    val border by animateColorAsState(if (selected) K.accent else K.stroke, label = "chip")
    Box(
        Modifier
            .width(78.dp)
            .height(80.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (selected) Brush.verticalGradient(listOf(K.accent.copy(alpha = 0.32f), K.card))
                else Brush.verticalGradient(listOf(K.card, K.card))
            )
            .border(if (selected) 1.5.dp else 1.dp, border, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            PositionIcon(p, if (selected) Color.White else K.sub, Modifier.size(26.dp))
            Spacer(Modifier.height(8.dp))
            Text(label, color = if (selected) Color.White else K.sub, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        if (trained) Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(K.good)
        )
    }
}

@Composable
private fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) K.cardHi else Color.Transparent)
            .border(1.dp, if (selected) K.stroke else Color.Transparent, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(text, color = if (selected) K.text else K.sub, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

// =============================================================================================
// shared card pieces

@Composable
private fun SectionLabel(text: String) =
    Text(text.uppercase(), color = K.faint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(K.card)
            .border(1.dp, K.stroke, RoundedCornerShape(22.dp))
            .padding(14.dp)
    ) { content() }
}

@Composable
private fun IconTile(content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(K.cardHi),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun SmallPill(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, K.stroke, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(text, color = K.text, fontSize = 13.sp) }
}

@Composable
private fun ToggleCard(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = K.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(body, color = K.sub, fontSize = 12.sp)
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = checked, onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = K.accent, uncheckedTrackColor = K.cardHi)
            )
        }
    }
}

// =============================================================================================
// Controls

@Composable
private fun ControlsTab(settings: Settings, running: Boolean) {
    val last by LiveBus.lastEvent.collectAsState()
    var haptic by remember { mutableStateOf(settings.haptic) }
    var onlyMedia by remember { mutableStateOf(settings.onlyWithMedia) }
    var blockSingle by remember { mutableStateOf(settings.blockSingleWhileMoving) }
    val ctx = LocalContext.current
    var now by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(running) {
        while (true) { now = MediaControl.nowPlaying(ctx); kotlinx.coroutines.delay(2000) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Knock gestures", color = K.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(" · tap to change", color = K.sub, fontSize = 13.sp)
        }
        now?.let {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile { Text("♪", color = K.accent, fontSize = 20.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Now playing", color = K.sub, fontSize = 12.sp)
                        Text(it, color = K.text, fontSize = 14.sp, maxLines = 1)
                    }
                }
            }
        }
        for (n in 1..3) GestureCard(n, settings)
        if (last.isNotBlank()) {
            SectionLabel("Last gesture")
            GlassCard { Text(last, color = K.text, fontSize = 14.sp) }
        }
        SectionLabel("Options")
        ToggleCard("Vibrate to confirm", "1, 2 or 3 short buzzes when a knock is recognised", haptic) {
            haptic = it; settings.haptic = it
        }
        ToggleCard(
            "No single knock while moving",
            "While walking or running only double and triple knocks count, which removes most accidental pauses",
            blockSingle
        ) { blockSingle = it; settings.blockSingleWhileMoving = it }
        ToggleCard("Only when media played recently", "Ignore knocks unless something played in the last 10 minutes", onlyMedia) {
            onlyMedia = it; settings.onlyWithMedia = it
        }
    }
}

@Composable
private fun GestureCard(n: Int, settings: Settings) {
    var action by remember { mutableStateOf(settings.action(n)) }
    var open by remember { mutableStateOf(false) }
    Box {
        GlassCard(Modifier.clickable { open = true }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile { Text("●".repeat(n), color = K.accent, fontSize = 10.sp, letterSpacing = 1.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(action.label, color = K.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(
                        when (n) { 1 -> "Single knock"; 2 -> "Double knock"; else -> "Triple knock" },
                        color = K.sub, fontSize = 12.sp
                    )
                }
                Text("›", color = K.sub, fontSize = 22.sp)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            KnockAction.entries.forEach { a ->
                DropdownMenuItem(text = { Text(a.label) }, onClick = {
                    action = a; settings.setAction(n, a); open = false
                })
            }
        }
    }
}

// =============================================================================================
// Train

@Composable
private fun TrainTab(
    settings: Settings, running: Boolean, enabled: Boolean, training: TrainingState?,
    onTrain: (Scenario) -> Unit,
) {
    val pv by LiveBus.profilesVersion.collectAsState()
    var version by remember { mutableIntStateOf(0) }
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard {
            Column {
                Text("Teach KnockPlay your knock", color = K.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Each session takes about 45 seconds and you don't need to look at the screen:\n" +
                        "1. Tap Train, put the phone in place within 5 s.\n" +
                        "2. Long buzz → do the activity for 15 s WITHOUT knocking.\n" +
                        "3. Then 8 short buzzes → knock once after each buzz.\n" +
                        "4. Two long buzzes = done. KnockPlay learns how hard, how sharp and from which side you knock, and switches to it automatically when it detects that position.",
                    color = K.sub, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }
        SectionLabel("Positions")
        Scenario.entries.forEach { sc ->
            val p = remember(pv, version) { settings.profile(sc) }
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile { PositionIcon(iconFor(sc), K.text, Modifier.size(24.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(sc.label, color = K.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            if (p == null) "Not trained · automatic mode"
                            else "Trained · ${p.quality.substringBefore(':')} · ${p.knocksCaught}/${p.knocksFound} knocks, ${p.falseInBackground} false",
                            color = if (p == null) K.sub else K.good, fontSize = 12.sp
                        )
                    }
                    if (p != null) {
                        Text("✕", color = K.faint, fontSize = 16.sp, modifier = Modifier
                            .clickable { settings.deleteProfile(sc); version++; LiveBus.profilesVersion.value++ }
                            .padding(8.dp))
                    }
                    SmallPill(if (p == null) "Train" else "Retrain") { if (training == null) onTrain(sc) }
                }
            }
        }
        if (Trainer.csvFile(ctx).exists()) {
            SmallPill("Share last training recording (CSV)") {
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", Trainer.csvFile(ctx))
                ctx.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share training data"
                    )
                )
            }
        }
    }
}

private fun iconFor(sc: Scenario) = when (sc) {
    Scenario.STATIONARY -> Position.TABLE
    Scenario.IN_HAND -> Position.HAND
    Scenario.POCKET_STANDING -> Position.POCKET
    Scenario.POCKET_SITTING -> Position.SITTING
    Scenario.POCKET_MOVING -> Position.WALKING
}

@Composable
private fun TrainingOverlay(st: TrainingState, modifier: Modifier) {
    val ctx = LocalContext.current
    Column(
        modifier
            .padding(12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(K.panel)
            .border(1.5.dp, K.accent.copy(alpha = 0.6f), RoundedCornerShape(26.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Training · ${st.scenario.label}", color = K.sub, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        val (big, small) = when (st.phase) {
            TrainingState.Phase.GET_READY -> "${st.secondsLeft}" to st.scenario.instruction
            TrainingState.Phase.BACKGROUND -> "${st.secondsLeft}s" to "Keep going, and DON'T knock. Recording your normal movement."
            TrainingState.Phase.KNOCKS -> "${st.cue} / ${Trainer.CUES}" to "Knock once right after each short buzz."
            TrainingState.Phase.DONE -> "Done" to (st.result?.let {
                "${it.quality}. Caught ${it.knocksCaught} of ${it.knocksFound} knocks, ${it.falseInBackground} false triggers from movement."
            } ?: "")
            TrainingState.Phase.FAILED -> "Try again" to st.message
        }
        Text(big, color = K.text, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Text(small, color = K.sub, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        val done = st.phase == TrainingState.Phase.DONE || st.phase == TrainingState.Phase.FAILED
        SmallPill(if (done) "Close" else "Cancel") {
            if (done) LiveBus.training.value = null else KnockService.cancelTraining(ctx)
        }
    }
}

// =============================================================================================
// Tune

@Composable
private fun TuneTab(settings: Settings, running: Boolean) {
    var sensitivity by remember { mutableStateOf(settings.sensitivity.toFloat()) }
    var gap by remember { mutableStateOf(settings.gapMs.toFloat()) }
    val level by LiveBus.level.collectAsState()
    val thr by LiveBus.threshold.collectAsState()
    val rejected by LiveBus.lastRejected.collectAsState()
    val sliderColors = SliderDefaults.colors(
        thumbColor = Color.White, activeTrackColor = K.accent, inactiveTrackColor = K.cardHi,
        activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel("Knock meter")
        GlassCard {
            Column {
                if (!running) Text("Turn knock control on to see the live meter.", color = K.sub, fontSize = 13.sp)
                else {
                    Canvas(
                        Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    ) {
                        val full = (thr * 2.5f).coerceAtLeast(1f)
                        val r = CornerRadius(size.height / 2)
                        drawRoundRect(K.cardHi, cornerRadius = r)
                        val w = (level / full).coerceIn(0f, 1f) * size.width
                        drawRoundRect(
                            Brush.horizontalGradient(listOf(K.accent2, if (level >= thr) K.bad else K.accent)),
                            size = Size(w, size.height), cornerRadius = r
                        )
                        val x = (thr / full) * size.width
                        drawLine(Color.White.copy(alpha = 0.8f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 3f)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("White line = knock threshold right now (%.1f m/s²). It rises automatically while you move.".format(thr), color = K.sub, fontSize = 12.sp)
                    if (rejected.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(rejected, color = K.warn, fontSize = 12.sp)
                    }
                }
            }
        }
        SectionLabel("Sensitivity")
        GlassCard {
            Column {
                Text(
                    when {
                        sensitivity >= 9 -> "Very high (light taps)"
                        sensitivity >= 7 -> "High (default)"
                        sensitivity >= 4 -> "Medium"
                        else -> "Low (firm knocks only)"
                    } + " · ${sensitivity.roundToInt()}",
                    color = K.text, fontSize = 14.sp
                )
                Slider(value = sensitivity, onValueChange = { sensitivity = it; settings.sensitivity = it.roundToInt() },
                    valueRange = 1f..10f, steps = 8, colors = sliderColors)
                Text("Also fine-tunes trained positions. Lower it if you still get accidental triggers.", color = K.sub, fontSize = 12.sp)
            }
        }
        GlassCard {
            Column {
                Text("Max time between knocks · ${gap.roundToInt()} ms", color = K.text, fontSize = 14.sp)
                Slider(value = gap, onValueChange = { gap = it; settings.gapMs = (it / 50).roundToInt() * 50 },
                    valueRange = 250f..700f, steps = 8, colors = sliderColors)
                Text("Shorter = snappier; longer = easier to land double and triple knocks.", color = K.sub, fontSize = 12.sp)
            }
        }
    }
}

// =============================================================================================
// Setup

@SuppressLint("BatteryLife")
@Composable
private fun SetupTab(notifOk: Boolean, batteryOk: Boolean, mediaOk: Boolean, askNotif: () -> Unit) {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SetupCard("Notifications", "Android needs a notification to keep knock control running.", notifOk) { askNotif() }
        SetupCard("Battery: Unrestricted", "Stops Samsung from putting KnockPlay to sleep when the screen is off.", batteryOk) {
            ctx.startActivity(
                Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:${ctx.packageName}"))
            )
        }
        SetupCard(
            "Media access", "Controls the app that's actually playing, and makes \"previous\" go to the previous track.",
            mediaOk
        ) { ctx.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        SectionLabel("Samsung tips")
        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Tip("Settings → Battery → Background usage limits → Never sleeping apps → add KnockPlay.")
                Tip("Add the KnockPlay Quick Settings tile to switch it on and off from the notification shade.")
                Tip("Knock firmly with a fingertip or knuckle on the back of the phone.")
                Tip("Train \"In pocket, walking or running\" first. That's where accidental triggers happen most.")
            }
        }
    }
}

@Composable
private fun SetupCard(title: String, body: String, ok: Boolean, onFix: () -> Unit) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile { Text(if (ok) "✓" else "!", color = if (ok) K.good else K.warn, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = K.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(body, color = K.sub, fontSize = 12.sp)
            }
            if (!ok) SmallPill("Fix", onFix)
        }
    }
}

@Composable
private fun Tip(text: String) = Text("•  $text", color = K.sub, fontSize = 12.sp, lineHeight = 17.sp)
