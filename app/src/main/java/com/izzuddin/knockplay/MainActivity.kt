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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Keep the service in step with the saved switch (e.g. after the app was force-stopped).
        val s = Settings(this)
        if (s.enabled && !LiveBus.running.value && notificationsAllowed()) KnockService.start(this)
        setContent {
            val ctx = LocalContext.current
            val dark = isSystemInDarkTheme()
            val scheme = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Screen()
                }
            }
        }
    }

    private fun notificationsAllowed() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
}

@SuppressLint("BatteryLife")
@Composable
private fun Screen() {
    val ctx = LocalContext.current
    val settings = remember { Settings(ctx) }

    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    var enabled by remember { mutableStateOf(settings.enabled) }
    var sensitivity by remember { mutableStateOf(settings.sensitivity.toFloat()) }
    var gap by remember { mutableStateOf(settings.gapMs.toFloat()) }
    var haptic by remember { mutableStateOf(settings.haptic) }
    var onlyMedia by remember { mutableStateOf(settings.onlyWithMedia) }
    val running by LiveBus.running.collectAsState()

    val notifOk = remember(refresh) {
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            ctx, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }
    val batteryOk = remember(refresh) {
        ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
    }
    val mediaOk = remember(refresh) { MediaControl.hasMediaAccess(ctx) }

    fun turnOn() {
        settings.enabled = true; enabled = true
        KnockService.start(ctx)
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> refresh++; if (granted) turnOn() else { settings.enabled = false; enabled = false } }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("KnockPlay", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(
            "Knock on your phone to control YouTube and Spotify, even when it's locked or in your pocket.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // ---- master switch ----
        Section {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Knock control", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (running) "Listening, including when the phone is locked" else "Off",
                        color = if (running) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Switch(checked = enabled, onCheckedChange = { on ->
                    if (on) {
                        if (!notifOk && Build.VERSION.SDK_INT >= 33)
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else turnOn()
                    } else {
                        settings.enabled = false; enabled = false
                        KnockService.stop(ctx)
                    }
                })
            }
        }

        // ---- setup checklist ----
        if (!notifOk || !batteryOk || !mediaOk) {
            Section(title = "Setup") {
                if (!notifOk) SetupRow(
                    "Allow notifications",
                    "Android needs a notification to keep knock control running."
                ) { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                if (!batteryOk) SetupRow(
                    "Battery: set to Unrestricted",
                    "Stops Samsung from putting KnockPlay to sleep when the screen is off."
                ) {
                    ctx.startActivity(
                        Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                            .setData(Uri.parse("package:${ctx.packageName}"))
                    )
                }
                if (!mediaOk) SetupRow(
                    "Media access (recommended)",
                    "Lets KnockPlay see whether Spotify or YouTube is playing, so it controls the right app and \"previous\" goes to the previous track instead of restarting the current one."
                ) {
                    ctx.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            }
        }

        // ---- live meter ----
        Section(title = "Knock tester") {
            KnockMeter(running)
        }

        // ---- tuning ----
        Section(title = "Sensitivity") {
            LabeledSlider(
                label = when {
                    sensitivity >= 9 -> "Very high (light taps)"
                    sensitivity >= 7 -> "High (good for pocket)"
                    sensitivity >= 4 -> "Medium"
                    else -> "Low (firm knocks only)"
                } + "  ·  ${sensitivity.roundToInt()}",
                value = sensitivity, range = 1f..10f, steps = 8
            ) { sensitivity = it; settings.sensitivity = it.roundToInt() }
            Text(
                "Higher catches softer knocks through clothing but may react to bumps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            LabeledSlider(
                label = "Max time between knocks  ·  ${gap.roundToInt()} ms",
                value = gap, range = 250f..700f, steps = 8
            ) { gap = it; settings.gapMs = (it / 50).roundToInt() * 50 }
            Text(
                "Shorter = snappier response; longer = easier to land a double or triple knock.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ---- gestures ----
        Section(title = "Gestures") {
            for (n in 1..3) GestureRow(n, settings)
        }

        // ---- options ----
        Section(title = "Options") {
            ToggleRow("Vibrate to confirm", "1, 2 or 3 short buzzes when a knock is recognised.", haptic) {
                haptic = it; settings.haptic = it
            }
            ToggleRow(
                "Only when media was playing recently",
                "Ignore knocks unless something played in the last 10 minutes. Saves accidental triggers.",
                onlyMedia
            ) { onlyMedia = it; settings.onlyWithMedia = it }
        }

        Section(title = "Tips for Samsung S22 Ultra") {
            Tip("Settings → Battery → Background usage limits → Never sleeping apps → add KnockPlay.")
            Tip("Add the \"KnockPlay\" Quick Settings tile to switch it on and off without opening the app.")
            Tip("Knock firmly with a fingertip or knuckle on the back of the phone. Pause briefly before the first knock.")
            Tip("Footsteps are filtered out, but knocks work best when you've paused for a moment.")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun KnockMeter(running: Boolean) {
    val ctx = LocalContext.current
    val level by LiveBus.level.collectAsState()
    val thr by LiveBus.threshold.collectAsState()
    val last by LiveBus.lastEvent.collectAsState()
    var now by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        while (true) { now = MediaControl.nowPlaying(ctx); delay(2000) }
    }

    if (!running) {
        Text(
            "Turn on knock control to test your knocks here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val marker = MaterialTheme.colorScheme.error
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        val full = (thr * 2.5f).coerceAtLeast(1f)
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        val w = (level / full).coerceIn(0f, 1f) * size.width
        drawRoundRect(if (level >= thr) marker else primary, size = Size(w, size.height), cornerRadius = r)
        val x = (thr / full) * size.width
        drawLine(Color.Black.copy(alpha = 0.6f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 4f)
    }
    Text(
        "Bar crosses the line = counted as a knock spike. Threshold now %.1f m/s²".format(thr),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(8.dp))
    Text(
        if (last.isBlank()) "Last gesture: none yet. Try knocking on the back of the phone."
        else "Last gesture: $last",
        style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium
    )
    now?.let {
        Text("Now playing: $it", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun GestureRow(n: Int, settings: Settings) {
    var action by remember { mutableStateOf(settings.action(n)) }
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("●".repeat(n), color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(44.dp))
        Text(
            when (n) { 1 -> "Single knock"; 2 -> "Double knock"; else -> "Triple knock" },
            modifier = Modifier.weight(1f)
        )
        Box {
            OutlinedButton(onClick = { open = true }) { Text(action.label) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                KnockAction.entries.forEach { a ->
                    DropdownMenuItem(text = { Text(a.label) }, onClick = {
                        action = a; settings.setAction(n, a); open = false
                    })
                }
            }
        }
    }
}

@Composable
private fun Section(title: String? = null, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
}

@Composable
private fun SetupRow(title: String, body: String, onFix: () -> Unit) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        FilledTonalButton(onClick = onFix) { Text("Fix") }
    }
}

@Composable
private fun ToggleRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit
) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
}

@Composable
private fun Tip(text: String) {
    Text("•  $text", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
}
