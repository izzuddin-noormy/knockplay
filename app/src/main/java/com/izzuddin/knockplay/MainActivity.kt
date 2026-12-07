package com.izzuddin.knockplay

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.izzuddin.knockplay.ui.BottomTile
import com.izzuddin.knockplay.ui.CircleButton
import com.izzuddin.knockplay.ui.DeviceCard
import com.izzuddin.knockplay.ui.FilterPill
import com.izzuddin.knockplay.ui.GlassSquare
import com.izzuddin.knockplay.ui.Glow
import com.izzuddin.knockplay.ui.Grid2
import com.izzuddin.knockplay.ui.HintCard
import com.izzuddin.knockplay.ui.Ico
import com.izzuddin.knockplay.ui.Icon
import com.izzuddin.knockplay.ui.K
import com.izzuddin.knockplay.ui.KnockTheme
import com.izzuddin.knockplay.ui.ModeTile
import com.izzuddin.knockplay.ui.OutlinePill
import com.izzuddin.knockplay.ui.PowerButton
import com.izzuddin.knockplay.ui.RoomScene
import com.izzuddin.knockplay.ui.SectionLabel
import com.izzuddin.knockplay.ui.SegmentedSlider
import com.izzuddin.knockplay.ui.WideCard
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Settings(this).enabled && !LiveBus.running.value && notificationsAllowed(this)) KnockService.start(this)
        setContent { KnockTheme { App() } }
    }
}

private fun notificationsAllowed(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

// ---- mapping between the 5 position tiles, scenarios and icons ----

private data class Spot(val position: Position, val scenario: Scenario, val short: String, val icon: Ico)

private val spots = listOf(
    Spot(Position.TABLE, Scenario.STATIONARY, "Table", Ico.DESK),
    Spot(Position.HAND, Scenario.IN_HAND, "Hand", Ico.HAND),
    Spot(Position.POCKET, Scenario.POCKET_STANDING, "Pocket", Ico.POCKET),
    Spot(Position.SITTING, Scenario.POCKET_SITTING, "Sitting", Ico.SOFA),
    Spot(Position.WALKING, Scenario.POCKET_MOVING, "Moving", Ico.WALK),
)

private fun spotFor(p: Position) = spots.firstOrNull { it.position == p || (p == Position.RUNNING && it.position == Position.WALKING) }

private fun actionIcon(a: KnockAction) = when (a) {
    KnockAction.PLAY_PAUSE -> Ico.PLAY_PAUSE
    KnockAction.NEXT -> Ico.NEXT
    KnockAction.PREVIOUS -> Ico.PREV
    KnockAction.VOLUME_UP -> Ico.VOL_UP
    KnockAction.VOLUME_DOWN -> Ico.VOL_DOWN
    KnockAction.NONE -> Ico.NONE
}

private fun tiny(a: KnockAction) = when (a) {
    KnockAction.PLAY_PAUSE -> "Play"
    KnockAction.NEXT -> "Next"
    KnockAction.PREVIOUS -> "Prev"
    KnockAction.VOLUME_UP -> "Vol +"
    KnockAction.VOLUME_DOWN -> "Vol −"
    KnockAction.NONE -> "Off"
}

private fun knockName(n: Int) = when (n) { 1 -> "Single knock"; 2 -> "Double knock"; else -> "Triple knock" }

private sealed interface Screen {
    data object Home : Screen
    data class Detail(val spot: Spot) : Screen
    data object Tune : Screen
}

private enum class Filter(val label: String) { ALL("All"), GESTURES("Gestures"), POSITIONS("Positions"), OPTIONS("Options"), SETUP("Setup") }

@SuppressLint("BatteryLife")
@Composable
internal fun App() {
    val ctx = LocalContext.current
    val settings = remember { Settings(ctx) }
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    var enabled by remember { mutableStateOf(settings.enabled) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var yaw by remember { mutableFloatStateOf(0f) }
    val rotate: (Float) -> Unit = { dx -> yaw = (yaw + dx * 0.004f).coerceIn(-0.8f, 0.8f) }
    val running by LiveBus.running.collectAsState()
    val detected by LiveBus.position.collectAsState()
    val gestures by LiveBus.gestureCount.collectAsState()
    val lastKnocks by LiveBus.lastKnocks.collectAsState()
    val training by LiveBus.training.collectAsState()
    val awakeUntilState by LiveBus.awakeUntil.collectAsState()
    val position = if (running) detected else Position.UNKNOWN

    val notifOk = remember(refresh) { notificationsAllowed(ctx) }
    val batteryOk = remember(refresh) { ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName) }
    val mediaOk = remember(refresh) { MediaControl.hasMediaAccess(ctx) }

    fun turnOn() { settings.enabled = true; enabled = true; KnockService.start(ctx) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh++; if (granted) turnOn() else { settings.enabled = false; enabled = false }
    }
    fun toggle() {
        if (!enabled) {
            if (!notifOk && Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else turnOn()
        } else { settings.enabled = false; enabled = false; KnockService.stop(ctx) }
    }

    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

    val tint by animateColorAsState(K.tint(position, running), tween(900), label = "tint")
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to tint, 0.55f to K.bottom, 1f to K.bottom))
    ) {
        // the 3D room sits behind the content, like the reference
        val detailSpot = (screen as? Screen.Detail)?.spot
        val zoomed = screen != Screen.Home
        RoomScene(
            position = position, active = running, zoomed = zoomed,
            gestureCount = gestures, lastKnocks = lastKnocks,
            focus = detailSpot?.position, yaw = yaw, awake = awakeUntilState > android.os.SystemClock.elapsedRealtime(),
            showTag = !zoomed || detailSpot?.position == spotFor(position)?.position,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (zoomed) 470.dp else 400.dp)
                .clipToBounds()
                .padding(top = if (zoomed) 0.dp else 70.dp)
        )

        // soft fade from the room into the dark panel, like the reference
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (zoomed) 470.dp else 400.dp)
                .background(Brush.verticalGradient(0f to Color.Transparent, (if (zoomed) 0.55f else 0.72f) to Color.Transparent, 1f to K.bottom))
        )
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            Header(settings, running, enabled, position, onTune = { screen = Screen.Tune }) { toggle() }
            AnimatedContent(screen, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "screen") { s ->
                when (s) {
                    Screen.Home -> Home(settings, running, enabled, position, notifOk, batteryOk, mediaOk, refresh,
                        askNotif = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        onToggle = { toggle() }, open = { screen = it }, rotate = rotate)
                    is Screen.Detail -> Detail(s.spot, settings, running, training, rotate, onBack = { screen = Screen.Home }) {
                        if (!running && !notifOk && Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else KnockService.train(ctx, s.spot.scenario)
                    }
                    Screen.Tune -> Tune(settings, running, rotate, onBack = { screen = Screen.Home })
                }
            }
        }
    }
}

// =============================================================================================

@Composable
private fun Header(settings: Settings, running: Boolean, enabled: Boolean, position: Position, onTune: () -> Unit, onPower: () -> Unit) {
    val pv by LiveBus.profilesVersion.collectAsState()
    val onCount = remember(pv, running) { (1..3).count { settings.gestureOn(it) } }
    val awakeUntil by LiveBus.awakeUntil.collectAsState()
    var now by remember { mutableStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(awakeUntil) {
        while (android.os.SystemClock.elapsedRealtime() < awakeUntil) {
            now = android.os.SystemClock.elapsedRealtime(); kotlinx.coroutines.delay(250)
        }
        now = android.os.SystemClock.elapsedRealtime()
    }
    val awakeLeft = ((awakeUntil - now + 999) / 1000).toInt()
    val awake = running && awakeLeft > 0
    Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassSquare(Ico.HOME)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("KnockPlay", color = K.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (awake) K.amber else if (running) K.green else K.faint))
                Spacer(Modifier.width(6.dp))
                Text(
                    buildAnnotatedString {
                        if (awake) {
                            withStyle(SpanStyle(color = K.amber, fontWeight = FontWeight.SemiBold)) { append("Awake · ${awakeLeft} s") }
                            append(" · knock now")
                        } else if (running) {
                            withStyle(SpanStyle(color = K.text, fontWeight = FontWeight.SemiBold)) { append("$onCount of 3") }
                            append(" on · ${spotFor(position)?.short ?: position.label}")
                        } else {
                            withStyle(SpanStyle(color = K.text, fontWeight = FontWeight.SemiBold)) { append("Off") }
                            append(" · tap power")
                        }
                    },
                    color = K.sub, fontSize = 13.sp, maxLines = 1
                )
            }
        }
        CircleButton(Ico.SLIDERS, onClick = onTune)
        Spacer(Modifier.width(10.dp))
        PowerButton(on = enabled, onClick = onPower)
    }
}

// =============================================================================================
// Home

@Composable
private fun Home(
    settings: Settings, running: Boolean, enabled: Boolean, position: Position,
    notifOk: Boolean, batteryOk: Boolean, mediaOk: Boolean, refresh: Int,
    askNotif: () -> Unit, onToggle: () -> Unit, open: (Screen) -> Unit, rotate: (Float) -> Unit,
) {
    val ctx = LocalContext.current
    val pv by LiveBus.profilesVersion.collectAsState()
    var version by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf(Filter.ALL) }
    val trained = remember(pv, refresh, version) { settings.profiles().associateBy { it.scenario } }
    val setupIssues = listOf(notifOk, batteryOk, mediaOk).count { !it }
    val current = spotFor(position)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RoomDragArea(318.dp, rotate) // the room shows through here; drag to rotate

        // five equal position tiles
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            spots.forEach { sp ->
                ModeTile(sp.icon, sp.short, selected = running && current == sp, modifier = Modifier.weight(1f),
                    badge = sp.scenario in trained) { open(Screen.Detail(sp)) }
            }
        }

        // filter pills
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Filter.entries.forEach { f ->
                val badge = when (f) { Filter.POSITIONS -> trained.size; Filter.SETUP -> setupIssues; else -> 0 }
                FilterPill(f.label, filter == f, badge) { filter = f }
            }
        }

        val onCount = (1..3).count { settings.gestureOn(it) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = K.text, fontWeight = FontWeight.SemiBold)) { append("Knock gestures") }
                    append(" · $onCount of 3 on")
                },
                color = K.sub, fontSize = 15.sp, modifier = Modifier.weight(1f)
            )
            OutlinePill("All on") { (1..3).forEach { settings.setGestureOn(it, true) }; version++ }
            Spacer(Modifier.width(8.dp))
            OutlinePill("All off") { (1..3).forEach { settings.setGestureOn(it, false) }; version++ }
        }

        val show = { f: Filter -> filter == Filter.ALL || filter == f }

        if (show(Filter.GESTURES)) {
            SectionLabel("Knock detection")
            var sens by remember { mutableIntStateOf(settings.sensitivity) }
            WideCard(
                icon = Ico.KNOCK, title = "Knock detection",
                subtitle = if (running) "${sensLabel(sens)} · ${spotFor(position)?.short ?: "auto"}" else "Off",
                active = enabled, value = "$sens",
                onMinus = { sens = (sens - 1).coerceAtLeast(1); settings.sensitivity = sens },
                onPlus = { sens = (sens + 1).coerceAtMost(10); settings.sensitivity = sens },
                onPower = onToggle, onClick = { open(Screen.Tune) }
            )
            Grid2((1..3).toList()) { n ->
                GestureCard(n, settings, version) { version++ }
            }
        }

        if (show(Filter.POSITIONS)) {
            SectionLabel("Positions · tap to train")
            Grid2(spots) { sp ->
                val p = trained[sp.scenario]
                val here = running && current == sp
                DeviceCard(
                    icon = sp.icon,
                    title = sp.short,
                    subtitle = when {
                        p != null -> "Trained · ${score(p)}%"
                        here -> "Here · auto"
                        else -> "Auto"
                    },
                    glow = when { here -> Glow.BLUE; p != null -> Glow.PURPLE; else -> Glow.NONE },
                    level = p?.let { score(it) / 100f },
                    modifier = Modifier.fillMaxWidth()
                ) { open(Screen.Detail(sp)) }
            }
        }

        if (show(Filter.OPTIONS)) {
            SectionLabel("Options")
            var haptic by remember { mutableStateOf(settings.haptic) }
            var wake by remember { mutableStateOf(settings.wakeMode) }
            var media by remember { mutableStateOf(settings.onlyWithMedia) }
            Grid2(listOf(0, 1, 2)) { i ->
                when (i) {
                    0 -> DeviceCard(Ico.VIBRATE, "Vibrate", if (haptic) "On · confirm" else "Off · confirm",
                        if (haptic) Glow.AMBER else Glow.NONE, Modifier.fillMaxWidth(), level = if (haptic) 1f else null) {
                        haptic = !haptic; settings.haptic = haptic
                    }
                    1 -> DeviceCard(Ico.SHIELD, "Wake knock", if (wake == WakeMode.OFF) "Off · direct" else "${wake.short} · ${settings.wakeWindowSec} s",
                        if (wake != WakeMode.OFF) Glow.AMBER else Glow.NONE, Modifier.fillMaxWidth(), level = if (wake != WakeMode.OFF) 1f else null) {
                        wake = WakeMode.entries[(wake.ordinal + 1) % WakeMode.entries.size]; settings.wakeMode = wake
                    }
                    else -> DeviceCard(Ico.MUSIC, "Media only", if (media) "On · 10 min" else "Off · always",
                        if (media) Glow.AMBER else Glow.NONE, Modifier.fillMaxWidth(), level = if (media) 1f else null) {
                        media = !media; settings.onlyWithMedia = media
                    }
                }
            }
        }

        if (show(Filter.SETUP)) {
            SectionLabel("Setup")
            Grid2(listOf(0, 1, 2)) { i ->
                when (i) {
                    0 -> DeviceCard(Ico.BELL, "Notifications", if (notifOk) "Allowed" else "Tap to allow",
                        if (notifOk) Glow.NONE else Glow.AMBER, Modifier.fillMaxWidth()) { if (!notifOk) askNotif() }
                    1 -> DeviceCard(Ico.BATTERY, "Battery", if (batteryOk) "Unrestricted" else "Tap to fix",
                        if (batteryOk) Glow.NONE else Glow.AMBER, Modifier.fillMaxWidth()) {
                        if (!batteryOk) ctx.startActivity(
                            Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:${ctx.packageName}"))
                        )
                    }
                    else -> DeviceCard(Ico.MUSIC, "Media access", if (mediaOk) "Allowed" else "Tap to allow",
                        if (mediaOk) Glow.NONE else Glow.AMBER, Modifier.fillMaxWidth()) {
                        ctx.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                }
            }
        }

        HintCard(
            if (running && settings.wakeMode != WakeMode.OFF) "Knock once to wake KnockPlay (one long buzz), then knock again: once to play or pause, twice for next, three times for previous. Long-press a gesture to change it."
            else if (running) "${position.label} · knock firmly on the back of the phone. Long-press a gesture to change it, or drag the room to rotate."
            else "Tap the blue power button to start. Then train your knock for each position. Train Moving first, since that's where accidental triggers happen."
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun GestureCard(n: Int, settings: Settings, version: Int, changed: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val on = remember(version) { settings.gestureOn(n) }
    val action = remember(version) { settings.action(n) }
    Box {
        DeviceCard(
            icon = actionIcon(action), title = action.short,
            subtitle = "${if (on) "On" else "Off"} · $n knock${if (n > 1) "s" else ""}",
            glow = if (on) Glow.AMBER else Glow.NONE, level = if (on) n / 3f else null,
            modifier = Modifier.fillMaxWidth(),
            onLongClick = { menu = true }
        ) { settings.setGestureOn(n, !on); changed() }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            KnockAction.entries.forEach { a ->
                DropdownMenuItem(text = { Text(a.label) }, onClick = { settings.setAction(n, a); menu = false; changed() })
            }
        }
    }
}

/** Transparent area over the room that rotates it when dragged sideways. */
@Composable
private fun RoomDragArea(height: androidx.compose.ui.unit.Dp, rotate: (Float) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .pointerInput(Unit) { detectHorizontalDragGestures { _, dx -> rotate(dx) } }
    )
}

private fun score(p: Profile) = if (p.knocksFound == 0) 0 else (p.knocksCaught * 100 / p.knocksFound)

private fun sensLabel(s: Int) = when {
    s >= 9 -> "Very high"
    s >= 7 -> "High"
    s >= 4 -> "Medium"
    else -> "Low"
}

// =============================================================================================
// Detail: one position (zoomed room, big value, slider, bottom tiles, hint)

@Composable
private fun DetailHeader(title: String, sub: @Composable () -> Unit, onBack: () -> Unit, action: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircleButton(Ico.BACK, 48.dp, onBack)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = K.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            sub()
        }
        action()
    }
}

@Composable
private fun BigValue(value: String, unit: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, color = K.text, fontSize = 84.sp, fontWeight = FontWeight.Light, lineHeight = 84.sp)
        Spacer(Modifier.width(6.dp))
        Text(unit, color = K.blue, fontSize = 28.sp, fontWeight = FontWeight.Normal, modifier = Modifier.padding(bottom = 12.dp))
    }
}

@Composable
private fun Detail(spot: Spot, settings: Settings, running: Boolean, training: TrainingState?, rotate: (Float) -> Unit, onBack: () -> Unit, onTrain: () -> Unit) {
    val ctx = LocalContext.current
    val pv by LiveBus.profilesVersion.collectAsState()
    var version by remember { mutableIntStateOf(0) }
    val profile = remember(pv, version) { settings.profile(spot.scenario) }
    val myTraining = training?.takeIf { it.scenario == spot.scenario }
    var sens by remember { mutableIntStateOf(settings.sensitivity) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        RoomDragArea(330.dp, rotate)
        DetailHeader(
            title = spot.scenario.label,
            sub = {
                Text(
                    buildAnnotatedString {
                        append(if (spot.position == Position.WALKING) "Walking or running · " else "Position · ")
                        withStyle(SpanStyle(color = K.text, fontWeight = FontWeight.SemiBold)) {
                            append(if (profile != null) "Trained" else "Automatic")
                        }
                    },
                    color = K.sub, fontSize = 14.sp
                )
            },
            onBack = onBack
        ) {
            PowerButton(on = myTraining != null && myTraining.phase != TrainingState.Phase.DONE && myTraining.phase != TrainingState.Phase.FAILED,
                icon = Ico.TARGET) {
                if (myTraining == null || myTraining.phase == TrainingState.Phase.DONE || myTraining.phase == TrainingState.Phase.FAILED) {
                    LiveBus.training.value = null; onTrain()
                } else KnockService.cancelTraining(ctx)
            }
        }

        // big number: live training progress, or how well the trained knock is recognised
        when {
            myTraining != null -> when (myTraining.phase) {
                TrainingState.Phase.GET_READY -> BigValue("${myTraining.secondsLeft}", "s · get ready")
                TrainingState.Phase.BACKGROUND -> BigValue("${myTraining.secondsLeft}", "s · don't knock")
                TrainingState.Phase.KNOCKS -> BigValue("${myTraining.cue}", "/ ${Trainer.CUES} knocks")
                TrainingState.Phase.DONE -> BigValue("${myTraining.result?.let { score(it) } ?: 0}", "% learned")
                TrainingState.Phase.FAILED -> BigValue("0", "% try again")
            }
            profile != null -> BigValue("${score(profile)}", "%")
            else -> BigValue("$sens", "/ 10")
        }

        // sensitivity slider with − / + circles
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleButton(Ico.MINUS, 48.dp) { sens = (sens - 1).coerceAtLeast(1); settings.sensitivity = sens }
            Spacer(Modifier.width(10.dp))
            SegmentedSlider(
                value = (sens - 1) / 9f,
                colors = listOf(Color(0xFF4F6BD8), Color(0xFF5A7FE6), Color(0xFF6E95F2), Color(0xFF8DB3FF), Color(0xFFB6CCFF)),
                modifier = Modifier.weight(1f)
            ) { v -> sens = (1 + (v * 9).roundToInt()).coerceIn(1, 10); settings.sensitivity = sens }
            Spacer(Modifier.width(10.dp))
            CircleButton(Ico.PLUS, 48.dp) { sens = (sens + 1).coerceAtMost(10); settings.sensitivity = sens }
        }
        Row {
            Text("Firm knocks", color = K.sub, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(start = 60.dp))
            Text("Light taps", color = K.sub, fontSize = 12.sp, modifier = Modifier.padding(end = 60.dp))
        }

        // four bottom tiles: the three gestures + train
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in 1..3) {
                var menu by remember { mutableStateOf(false) }
                val action = remember(version) { settings.action(n) }
                Box(Modifier.weight(1f)) {
                    BottomTile(actionIcon(action), listOf("Single", "Double", "Triple")[n - 1], tiny(action),
                        Modifier.fillMaxWidth()) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        KnockAction.entries.forEach { a ->
                            DropdownMenuItem(text = { Text(a.label) }, onClick = { settings.setAction(n, a); menu = false; version++ })
                        }
                    }
                }
            }
            BottomTile(Ico.TARGET, "Train", if (profile != null) "Retrain" else "45 s", Modifier.weight(1f), chevron = false,
                highlight = profile == null) { LiveBus.training.value = null; onTrain() }
        }

        HintCard(
            when (myTraining?.phase) {
                TrainingState.Phase.GET_READY -> "${spot.scenario.instruction} A long buzz starts the recording."
                TrainingState.Phase.BACKGROUND -> "Keep doing it normally and don't knock. KnockPlay is learning what your movement feels like."
                TrainingState.Phase.KNOCKS -> "Knock once, firmly, right after each short buzz. Two long buzzes mean it's done."
                TrainingState.Phase.DONE -> myTraining.result?.let {
                    "${it.quality}. Caught ${it.knocksCaught} of ${it.knocksFound} knocks, with ${it.falseInBackground} false triggers from movement. KnockPlay now uses this automatically here."
                } ?: ""
                TrainingState.Phase.FAILED -> myTraining.message
                null -> if (!running) "Turn on knock control to train. Training takes about 45 seconds and you won't need to look at the screen."
                else "${spot.scenario.instruction} Tap the blue button: after a long buzz, keep going for 15 s, then knock once after each of 8 short buzzes."
            }
        )

        if (profile != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinePill("Forget this training") { settings.deleteProfile(spot.scenario); LiveBus.profilesVersion.value++; version++ }
                if (Trainer.csvFile(ctx).exists()) OutlinePill("Share recording") { shareCsv(ctx) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun shareCsv(ctx: Context) {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", Trainer.csvFile(ctx))
    ctx.startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share training recording"
        )
    )
}

// =============================================================================================
// Tune: live meter + timing + options

@Composable
private fun Tune(settings: Settings, running: Boolean, rotate: (Float) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val level by LiveBus.level.collectAsState()
    val thr by LiveBus.threshold.collectAsState()
    val rejected by LiveBus.lastRejected.collectAsState()
    val last by LiveBus.lastEvent.collectAsState()
    var gap by remember { mutableIntStateOf(settings.gapMs) }
    var haptic by remember { mutableStateOf(settings.haptic) }
    var wake by remember { mutableStateOf(settings.wakeMode) }
    var wakeWin by remember { mutableIntStateOf(settings.wakeWindowSec) }
    var media by remember { mutableStateOf(settings.onlyWithMedia) }
    var peak by remember { mutableStateOf(0f) }
    LaunchedEffect(level) { peak = maxOf(level, peak * 0.97f) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        RoomDragArea(330.dp, rotate)
        DetailHeader("Fine tune", {
            Text(
                buildAnnotatedString {
                    append("Knock threshold · ")
                    withStyle(SpanStyle(color = K.text, fontWeight = FontWeight.SemiBold)) { append(if (running) "%.1f m/s²".format(thr) else "off") }
                },
                color = K.sub, fontSize = 14.sp
            )
        }, onBack) {}

        BigValue(if (running) "%.1f".format(peak) else "–", "m/s² jolt")
        // live meter: the fill is the latest jolt, the handle sits on the threshold
        SegmentedSlider(
            value = if (running && thr > 0f) (peak / (thr * 2f)).coerceIn(0f, 1f) else 0f,
            colors = listOf(Color(0xFF4F6BD8), Color(0xFF7E8CF0), Color(0xFFB59BE8), Color(0xFFF0A44B), Color(0xFFF07A6B)),
            modifier = Modifier.fillMaxWidth()
        ) {}
        Text(
            if (last.isNotBlank()) last else "Knock on the phone and watch the bar. Past the middle counts as a knock spike.",
            color = K.sub, fontSize = 13.sp
        )
        if (rejected.isNotBlank()) Text(rejected, color = K.warn, fontSize = 13.sp)

        SectionLabel("Time between knocks · $gap ms")
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleButton(Ico.MINUS, 48.dp) { gap = (gap - 50).coerceAtLeast(250); settings.gapMs = gap }
            Spacer(Modifier.width(10.dp))
            SegmentedSlider(
                value = (gap - 250) / 450f,
                colors = listOf(Color(0xFF8A7A66), Color(0xFFB09A7A), Color(0xFFCFBA92), Color(0xFFE6D6AE)),
                modifier = Modifier.weight(1f)
            ) { v -> gap = (250 + (v * 450 / 50).roundToInt() * 50).coerceIn(250, 700); settings.gapMs = gap }
            Spacer(Modifier.width(10.dp))
            CircleButton(Ico.PLUS, 48.dp) { gap = (gap + 50).coerceAtMost(700); settings.gapMs = gap }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BottomTile(Ico.VIBRATE, "Vibrate", if (haptic) "On" else "Off", Modifier.weight(1f), chevron = false, highlight = haptic) {
                haptic = !haptic; settings.haptic = haptic
            }
            BottomTile(Ico.SHIELD, "Wake knock", wake.short, Modifier.weight(1f), chevron = false, highlight = wake != WakeMode.OFF) {
                wake = WakeMode.entries[(wake.ordinal + 1) % WakeMode.entries.size]; settings.wakeMode = wake
            }
            BottomTile(Ico.MUSIC, "Media only", if (media) "On" else "Off", Modifier.weight(1f), chevron = false, highlight = media) {
                media = !media; settings.onlyWithMedia = media
            }
            BottomTile(Ico.SHARE, "Recording", "Share", Modifier.weight(1f), chevron = false) {
                if (Trainer.csvFile(ctx).exists()) shareCsv(ctx)
            }
        }
        SectionLabel("Stay awake after the wake knock · $wakeWin s")
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleButton(Ico.MINUS, 48.dp) { wakeWin = (wakeWin - 1).coerceAtLeast(2); settings.wakeWindowSec = wakeWin }
            Spacer(Modifier.width(10.dp))
            SegmentedSlider(
                value = (wakeWin - 2) / 13f,
                colors = listOf(Color(0xFF4F6BD8), Color(0xFF6E95F2), Color(0xFF8DB3FF), Color(0xFFB6CCFF)),
                modifier = Modifier.weight(1f)
            ) { v -> wakeWin = (2 + (v * 13).roundToInt()).coerceIn(2, 15); settings.wakeWindowSec = wakeWin }
            Spacer(Modifier.width(10.dp))
            CircleButton(Ico.PLUS, 48.dp) { wakeWin = (wakeWin + 1).coerceAtMost(15); settings.wakeWindowSec = wakeWin }
        }
        HintCard("Wake knock: knock once and feel one long buzz. Within $wakeWin s, knock again: once to play or pause, twice for next, three times for previous. Each command keeps it awake a little longer, so you can skip twice. Set it to Moving to need the wake knock only while you walk or run.")
        Spacer(Modifier.height(24.dp))
    }
}
