package com.izzuddin.knockplay

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow

enum class KnockAction(val label: String) {
    PLAY_PAUSE("Play / Pause"),
    NEXT("Next track"),
    PREVIOUS("Previous track"),
    VOLUME_UP("Volume up"),
    VOLUME_DOWN("Volume down"),
    NONE("Do nothing"),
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

    companion object {
        const val K_ENABLED = "enabled"
        const val K_SENS = "sensitivity"
        const val K_GAP = "gap_ms"
        const val K_HAPTIC = "haptic"
        const val K_ONLY_MEDIA = "only_media"
        const val K_ACTION = "action_"
    }
}

/** Live data shared between the background service and the screen (same process). */
object LiveBus {
    val running = MutableStateFlow(false)
    val level = MutableStateFlow(0f)       // filtered jolt, m/s^2 (peak over the last ~50 ms)
    val threshold = MutableStateFlow(0f)   // current effective threshold, m/s^2
    val lastEvent = MutableStateFlow("")   // human readable last gesture
}
