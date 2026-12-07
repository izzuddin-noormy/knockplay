package com.izzuddin.knockplay

/** When the wake knock is required. */
enum class WakeMode(val label: String, val short: String) {
    ALWAYS("Always", "Always"),
    MOVING("Only while moving", "Moving"),
    OFF("Off", "Off"),
}

/**
 * Two-step control to stop accidental play/pause:
 *  1. A single knock (or firm tap) only WAKES KnockPlay (one long buzz).
 *  2. While awake, the next gesture runs: 1 = play/pause, 2 = next, 3 = previous (or whatever is set).
 *     Each command keeps it awake for another window, so you can skip twice in a row.
 * A stray jolt while walking can now at most wake it; nothing changes unless a second, deliberate
 * knock follows within the window.
 *
 * Pure logic with an explicit clock, so it can be unit-tested.
 */
class WakeGate(var mode: WakeMode = WakeMode.ALWAYS, var windowMs: Long = 5_000) {

    enum class Result { RUN, WAKE, IGNORED }

    /** elapsed-time (ms) until which we're awake; 0 = asleep. */
    var awakeUntil = 0L
        private set

    fun isAwake(now: Long) = now < awakeUntil

    fun needsWake(moving: Boolean) = when (mode) {
        WakeMode.ALWAYS -> true
        WakeMode.MOVING -> moving
        WakeMode.OFF -> false
    }

    fun onGesture(knocks: Int, now: Long, moving: Boolean): Result {
        if (isAwake(now)) {
            awakeUntil = now + windowMs           // stay awake for the next command
            return Result.RUN
        }
        if (!needsWake(moving)) return Result.RUN
        return if (knocks == 1) {
            awakeUntil = now + windowMs
            Result.WAKE
        } else Result.IGNORED                     // asleep: only a single knock wakes it
    }

    fun sleep() { awakeUntil = 0L }
}
