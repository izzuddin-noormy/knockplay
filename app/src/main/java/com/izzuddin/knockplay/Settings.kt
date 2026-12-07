package com.izzuddin.knockplay

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow

enum class KnockAction(val label: String, val short: String) {
    PLAY_PAUSE("Play / Pause", "Play/Pause"),
    NEXT("Next track", "Next"),
    PREVIOUS("Previous track", "Previous"),
    VOLUME_UP("Volume up", "Vol +"),
    VOLUME_DOWN("Volume down", "Vol −"),
    NONE("Do nothing", "Nothing"),
}

class Settings(context: Context) {
    val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("knockplay", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(K_ENABLED, false)
        set(v) = prefs.edit().putBoolean(K_ENABLED, v).apply()

    var sensitivity: Int
        get() = prefs.getInt(K_SENS, KnockDetector.DEFAULT_SENSITIVITY)
        set(v) = prefs.edit().putInt(K_SENS, v).apply()

    var gapMs: Int
        get() = prefs.getInt(K_GAP, KnockDetector.DEFAULT_GAP_MS)
        set(v) = prefs.edit().putInt(K_GAP, v).apply()

    var haptic: Boolean
        get() = prefs.getBoolean(K_HAPTIC, true)
        set(v) = prefs.edit().putBoolean(K_HAPTIC, v).apply()

    var onlyWithMedia: Boolean
        get() = prefs.getBoolean(K_ONLY_MEDIA, false)
        set(v) = prefs.edit().putBoolean(K_ONLY_MEDIA, v).apply()

    fun action(knocks: Int): KnockAction {
        val def = when (knocks) {
            1 -> KnockAction.PLAY_PAUSE
            2 -> KnockAction.NEXT
            else -> KnockAction.PREVIOUS
        }
        val name = prefs.getString("$K_ACTION$knocks", def.name) ?: def.name
        return runCatching { KnockAction.valueOf(name) }.getOrDefault(def)
    }

    fun setAction(knocks: Int, action: KnockAction) =
        prefs.edit().putString("$K_ACTION$knocks", action.name).apply()

    /** Each gesture can be switched off without losing its action. */
    fun gestureOn(knocks: Int): Boolean = prefs.getBoolean("gesture_on_$knocks", true)

    fun setGestureOn(knocks: Int, on: Boolean) = prefs.edit().putBoolean("gesture_on_$knocks", on).apply()

    /** Wake knock: a single knock wakes KnockPlay, the next gesture runs. */
    var wakeMode: WakeMode
        get() = runCatching { WakeMode.valueOf(prefs.getString(K_WAKE, WakeMode.ALWAYS.name)!!) }.getOrDefault(WakeMode.ALWAYS)
        set(v) = prefs.edit().putString(K_WAKE, v.name).apply()

    /** How long KnockPlay stays awake after the wake knock or a command, in seconds. */
    var wakeWindowSec: Int
        get() = prefs.getInt(K_WAKE_WIN, 5)
        set(v) = prefs.edit().putInt(K_WAKE_WIN, v.coerceIn(2, 15)).apply()

    /** Ignore single knocks while walking/running (double and triple still work). */
    var blockSingleWhileMoving: Boolean
        get() = prefs.getBoolean(K_BLOCK_SINGLE, false)
        set(v) = prefs.edit().putBoolean(K_BLOCK_SINGLE, v).apply()

    fun profiles(): List<Profile> =
        Scenario.entries.mapNotNull { sc -> prefs.getString(K_PROFILE + sc.name, null)?.let(Profile::decode) }

    fun profile(sc: Scenario): Profile? = prefs.getString(K_PROFILE + sc.name, null)?.let(Profile::decode)

    fun saveProfile(p: Profile) = prefs.edit().putString(K_PROFILE + p.scenario.name, p.encode()).apply()

    fun deleteProfile(sc: Scenario) = prefs.edit().remove(K_PROFILE + sc.name).apply()

    companion object {
        const val K_ENABLED = "enabled"
        const val K_SENS = "sensitivity"
        const val K_GAP = "gap_ms"
        const val K_HAPTIC = "haptic"
        const val K_ONLY_MEDIA = "only_media"
        const val K_ACTION = "action_"
        const val K_BLOCK_SINGLE = "block_single_moving"
        const val K_WAKE = "wake_mode"
        const val K_WAKE_WIN = "wake_window_s"
        const val K_PROFILE = "profile_"
    }
}

/** Live data shared between the background service and the screen (same process). */
object LiveBus {
    val running = MutableStateFlow(false)
    val level = MutableStateFlow(0f)       // filtered jolt, m/s^2 (peak over the last ~50 ms)
    val threshold = MutableStateFlow(0f)   // current effective threshold, m/s^2
    val lastEvent = MutableStateFlow("")   // human readable last gesture
    val position = MutableStateFlow(Position.UNKNOWN)
    /** SystemClock.elapsedRealtime() until which KnockPlay is awake for a command; 0 = asleep. */
    val awakeUntil = MutableStateFlow(0L)
    val usingProfile = MutableStateFlow<Scenario?>(null)
    /** Increments on every recognised gesture; the screen plays a ripple with [lastKnocks] rings. */
    val gestureCount = MutableStateFlow(0)
    val lastKnocks = MutableStateFlow(0)
    /** Last spike that was judged and NOT counted, with the reason (helps tuning). */
    val lastRejected = MutableStateFlow("")
    val training = MutableStateFlow<TrainingState?>(null)
    val profilesVersion = MutableStateFlow(0)
}

/** Progress of a knock-training session, shown on screen. */
data class TrainingState(
    val scenario: Scenario,
    val phase: Phase,
    val secondsLeft: Int = 0,
    val cue: Int = 0,            // knock cue number 1..8 during KNOCKS
    val knocksFelt: Int = 0,
    val result: Profile? = null,
    val message: String = "",
) {
    enum class Phase { GET_READY, BACKGROUND, KNOCKS, DONE, FAILED }
}
