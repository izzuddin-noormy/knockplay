package com.izzuddin.knockplay

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Detects knocks on the phone body from raw accelerometer samples and groups them into
 * 1, 2 or 3-knock gestures.
 *
 * How it separates a knock from everyday movement (walking, sitting down, the phone shifting
 * in a pocket):
 *  1. High-pass filter: removes gravity and slow body motion, leaving only sharp jolts.
 *  2. Adaptive threshold: max(sensitivity threshold, 5 x running noise floor), so the bar rises
 *     automatically when the phone is being jostled.
 *  3. Shape: a knock is a short spike (<= 45 ms above threshold). Longer excursions are movement.
 *  4. Quiet before: the first knock of a gesture must come after >= 600 ms of no spikes. Footsteps
 *     arrive every ~0.5 s, so they never satisfy this.
 *  5. Quiet after: a gesture is only fired when nothing else spiked before it closed. Any rejected
 *     spike inside the group throws the whole group away.
 *  6. More than 3 knocks is treated as noise and ignored.
 *
 * Not thread-safe: call everything from the sensor thread.
 */
class KnockDetector(
    sensitivity: Int = DEFAULT_SENSITIVITY,
    maxGapMs: Int = DEFAULT_GAP_MS,
    private val onGesture: (Int) -> Unit,
) {
    companion object {
        const val DEFAULT_SENSITIVITY = 7
        const val DEFAULT_GAP_MS = 450

        private const val HP_TAU = 0.025          // s, high-pass time constant (~6 Hz cutoff)
        private const val NOISE_TAU = 1.5         // s
        private const val NOISE_K = 5.0
        private const val MAX_PEAK_W = 45_000_000L
        private const val PRE_QUIET = 600_000_000L
        private const val REFRACTORY = 90_000_000L
        private const val MIN_GAP = 90_000_000L
        private const val WARMUP = 500_000_000L

        /** Sensitivity 1..10 -> threshold 6.0 .. 0.8 m/s^2 on a log scale. */
        fun thresholdFor(sensitivity: Int): Double {
            val s = sensitivity.coerceIn(1, 10)
            return 6.0 * (0.8 / 6.0).pow((s - 1) / 9.0)
        }
    }

    private var baseThr = thresholdFor(sensitivity)
    private var maxGap = maxGapMs * 1_000_000L

    private var gx = 0.0
    private var gy = 0.0
    private var gz = 0.0
    private var started = false
    private var lastT = 0L

    var noise = 0.15
        private set

    private var inPeak = false
    private var peakStart = 0L
    private var peakPreOk = false
    private var lastCross = Long.MIN_VALUE / 2
    private var refractoryUntil = 0L
    private var suppressUntil = 0L
    private val knocks = ArrayList<Long>(4)
    private var groupDirty = false

    fun setParams(sensitivity: Int, maxGapMs: Int) {
        baseThr = thresholdFor(sensitivity)
        maxGap = maxGapMs * 1_000_000L
    }

    /** Ignore everything until [t] + [durNs] (e.g. while our own vibration is playing). */
    fun suppress(t: Long, durNs: Long) {
        suppressUntil = max(suppressUntil, t + durNs)
        knocks.clear()
        groupDirty = false
        inPeak = false
    }

    /** Same as [suppress], starting from the latest sample time. */
    fun suppressFor(durNs: Long) = suppress(lastT, durNs)

    fun threshold(): Double = max(baseThr, NOISE_K * noise)

    /** Feed one accelerometer sample. [t] in nanoseconds. Returns the filtered jolt level (m/s^2). */
    fun feed(t: Long, x: Float, y: Float, z: Float): Double {
        if (!started) {
            started = true
            gx = x.toDouble(); gy = y.toDouble(); gz = z.toDouble()
            lastT = t
            lastCross = t
            suppressUntil = t + WARMUP
            return 0.0
        }
        val dt = ((t - lastT) / 1e9).coerceIn(1e-4, 0.05)
        lastT = t
        val a = dt / (HP_TAU + dt)
        gx += a * (x - gx); gy += a * (y - gy); gz += a * (z - gz)
        val hx = x - gx
        val hy = y - gy
        val hz = z - gz
        val f = sqrt(hx * hx + hy * hy + hz * hz)

        val thr = threshold()
        if (f < thr && !inPeak) {
            val an = dt / (NOISE_TAU + dt)
            noise += an * (min(f, thr) - noise)
        }

        finalizeIfDue(t)

        if (t < suppressUntil) return f

        if (!inPeak) {
            if (f >= thr && t >= refractoryUntil) {
                inPeak = true
                peakStart = t
                peakPreOk = (t - lastCross) >= PRE_QUIET || knocks.isNotEmpty()
                lastCross = t
            }
        } else {
            if (f < thr * 0.5) {
                inPeak = false
                onPeak(peakStart, t - peakStart)
            } else if (t - peakStart > MAX_PEAK_W * 3) {
                inPeak = false
                onPeak(peakStart, t - peakStart)
            }
        }
        return f
    }

    private fun onPeak(t0: Long, width: Long) {
        var ok = width <= MAX_PEAK_W && peakPreOk
        if (knocks.isNotEmpty() && t0 - knocks.last() < MIN_GAP) ok = false
        if (ok) {
            knocks.add(t0)
            refractoryUntil = t0 + REFRACTORY
        } else if (knocks.isNotEmpty()) {
            groupDirty = true
        }
    }

    private fun finalizeIfDue(t: Long) {
        if (knocks.isNotEmpty() && !inPeak && t - knocks.last() > maxGap) {
            val n = knocks.size
            val dirty = groupDirty
            knocks.clear()
            groupDirty = false
            if (!dirty && n in 1..3) onGesture(n)
        }
    }
}
