package com.izzuddin.knockplay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

/**
 * Foreground service that keeps the accelerometer running (also with the screen off and the phone
 * locked), turns knocks into gestures and sends the matching media command.
 */
class KnockService : Service(), SensorEventListener, SharedPreferences.OnSharedPreferenceChangeListener {

    companion object {
        private const val CHANNEL = "knock"
        private const val NOTIF_ID = 1
        private const val ACTION_STOP = "com.izzuddin.knockplay.STOP"
        private const val SAMPLE_US = 5_000 // 200 Hz
        private const val MEDIA_GRACE_MS = 10 * 60 * 1000L

        fun start(ctx: Context) =
            ContextCompat.startForegroundService(ctx, Intent(ctx, KnockService::class.java))

        fun stop(ctx: Context) = ctx.stopService(Intent(ctx, KnockService::class.java))
    }

    private lateinit var settings: Settings
    private lateinit var sensorManager: SensorManager
    private lateinit var audio: AudioManager
    private var accel: Sensor? = null
    private lateinit var thread: HandlerThread
    private lateinit var handler: Handler
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var detector: KnockDetector

    private var levelWindowMax = 0.0
    private var lastPublish = 0L
    private var lastMediaActive = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        sensorManager = getSystemService(SensorManager::class.java)
        audio = getSystemService(AudioManager::class.java)

        startInForeground()

        thread = HandlerThread("knock-sensor").also { it.start() }
        handler = Handler(thread.looper)
        detector = KnockDetector(settings.sensitivity, settings.gapMs) { n -> onGesture(n) }

        // Prefer the wake-up accelerometer: it is designed to keep reporting while the screen is off.
        accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "KnockPlay::sensor")
            .apply { setReferenceCounted(false); acquire() }

        accel?.let { sensorManager.registerListener(this, it, SAMPLE_US, 0, handler) }
        settings.prefs.registerOnSharedPreferenceChangeListener(this)
        handler.post(mediaPoll)
        LiveBus.running.value = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            settings.enabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        settings.prefs.unregisterOnSharedPreferenceChangeListener(this)
        sensorManager.unregisterListener(this)
        handler.removeCallbacksAndMessages(null)
        thread.quitSafely()
        wakeLock?.let { if (it.isHeld) it.release() }
        LiveBus.running.value = false
        LiveBus.level.value = 0f
        super.onDestroy()
    }

    // ---- sensor ----

    override fun onSensorChanged(e: SensorEvent) {
        val f = detector.feed(e.timestamp, e.values[0], e.values[1], e.values[2])
        levelWindowMax = max(levelWindowMax, f)
        if (e.timestamp - lastPublish > 50_000_000L) {
            LiveBus.level.value = levelWindowMax.toFloat()
            LiveBus.threshold.value = detector.threshold().toFloat()
            levelWindowMax = 0.0
            lastPublish = e.timestamp
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSharedPreferenceChanged(p: SharedPreferences?, key: String?) {
        handler.post { detector.setParams(settings.sensitivity, settings.gapMs) }
        if (key?.startsWith(Settings.K_ACTION) == true) startInForeground() // refresh notification text
    }

    // ---- gestures ----

    private val mediaPoll = object : Runnable {
        override fun run() {
            if (audio.isMusicActive) lastMediaActive = SystemClock.elapsedRealtime()
            handler.postDelayed(this, 5_000)
        }
    }

    private fun onGesture(n: Int) {
        val action = settings.action(n)
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val label = "${"●".repeat(n)}  $n knock${if (n > 1) "s" else ""} → ${action.label}"

        if (settings.onlyWithMedia) {
            if (audio.isMusicActive) lastMediaActive = SystemClock.elapsedRealtime()
            if (SystemClock.elapsedRealtime() - lastMediaActive > MEDIA_GRACE_MS) {
                LiveBus.lastEvent.value = "$time  $label (skipped: no recent media)"
                return
            }
        }
        LiveBus.lastEvent.value = "$time  $label"
        if (action == KnockAction.NONE) return

        if (settings.haptic) buzz(n)
        try {
            MediaControl.perform(this, action, handler)
        } catch (e: Exception) {
            LiveBus.lastEvent.value = "$time  $label (failed: ${e.javaClass.simpleName})"
        }
    }

    /** n short pulses. The detector ignores the phone's own vibration while it plays. */
    private fun buzz(n: Int) {
        val on = 35L
        val off = 90L
        val timings = LongArray(n * 2) { i -> if (i % 2 == 0) (if (i == 0) 0L else off) else on }
        val total = timings.sum()
        detector.suppressFor((total + 250) * 1_000_000L)
        val vib = getSystemService(VibratorManager::class.java).defaultVibrator
        val effect = VibrationEffect.createWaveform(timings, -1)
        if (Build.VERSION.SDK_INT >= 33) {
            vib.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            )
        }
    }

    // ---- notification ----

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Knock control", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while KnockPlay is listening for knocks"
                setShowBadge(false)
            }
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, KnockService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val s = settings
        val text = "1× ${s.action(1).label} · 2× ${s.action(2).label} · 3× ${s.action(3).label}"
        val notif = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_knock)
            .setContentTitle("Knock control is on")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(null, "Turn off", stop).build())
            .build()
        ServiceCompat.startForeground(
            this, NOTIF_ID, notif,
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
    }
}
