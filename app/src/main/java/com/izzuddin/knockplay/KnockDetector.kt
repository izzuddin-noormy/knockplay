package com.izzuddin.knockplay

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** One sharp jolt seen by the detector, with the features used to judge it. */
data class Candidate(
    val t: Long,               // ns, start of the spike
    val peak: Double,          // m/s^2, high-passed jolt magnitude at its maximum
    val widthNs: Long,         // full width at half maximum
    val dx: Double, val dy: Double, val dz: Double, // |axis| share of the jolt at its peak (unit vector)
    val envBefore: Double,     // strongest recent non-knock jolt (motion "loudness") before this spike
    val activity: Double,      // body-movement level, m/s^2
    val sharp: Double = 0.0,   // biggest sample-to-sample change / peak: high for ringing knocks, low for footsteps
    val accepted: Boolean = false,
    val reason: String = "",
) {
    fun cos(px: Double, py: Double, pz: Double) = dx * px + dy * py + dz * pz
}

/**
 * Detects knocks on the phone body from accelerometer samples and groups them into
 * 1, 2 or 3-knock gestures.
 *
 * Every sharp spike becomes a [Candidate]. A candidate counts as a knock only if:
 *  - it is above the active threshold. With no trained profile this is the sensitivity
 *    threshold, raised 1.8x while you're moving. With a trained profile it is the threshold
 *    learned for the current scenario, picked automatically from how much you're moving and
 *    whether the phone is covered (pocket);
 *  - it is clearly stronger than the strongest recent walking/running jolt
 *    (1.4x while moving, on top of the 1.8x higher threshold: the "harder knock when moving" rule);
 *  - it is short and sharp: a knock rings at high frequency for a few ms, while a footstep is a
 *    broader, smooth bump (measured by the biggest sample-to-sample change vs. the peak);
 *  - it came after a pause (first knock only), and nothing non-knock happened inside the gesture;
 *  - with a trained profile, it hits the phone from the same direction as your trained knocks.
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

        private const val HP_TAU = 0.012         // s, high-pass time constant (~13 Hz cutoff)
        private const val NOISE_TAU = 1.5         // s
        private const val NOISE_K = 5.0
        private const val ENV_TAU = 2.0           // s, decay of the "recent jolts" envelope
        private const val GRAV_TAU = 2.0          // s
        private const val ACT_LP_TAU = 0.08       // s, keeps body motion, drops knock ringing
        private const val ACT_TAU = 1.0           // s
        const val MOVE_ACT = 0.6                  // m/s^2 activity above which you're "moving"
        const val RUN_ACT = 4.5                   // m/s^2 activity that counts as running whatever the cadence
        private const val MOVE_BOOST = 1.8
        private const val ENV_RATIO_MOVING = 1.4
        const val MIN_SHARP_MOVING = 1.0          // knocks ring (~1.5-2), footsteps are smooth (~0.3-0.5)
        private const val ENV_RATIO_STILL = 1.3
        private const val DEFAULT_MAX_W = 40_000_000L
        private const val PEAK_CAP = 150_000_000L
        private const val PRE_QUIET = 600_000_000L
        private const val REFRACTORY = 90_000_000L
        private const val MIN_GAP = 90_000_000L
        private const val WARMUP = 500_000_000L
        private const val CAPTURE_FLOOR = 0.4

        /** Sensitivity 1..10 -> threshold 6.0 .. 0.8 m/s^2 on a log scale. */
        fun thresholdFor(sensitivity: Int): Double {
            val s = sensitivity.coerceIn(1, 10)
            return 6.0 * (0.8 / 6.0).pow((s - 1) / 9.0)
        }
    }

    // ---- configuration ----
    private var sensitivity = sensitivity
    private var maxGap = maxGapMs * 1_000_000L
    var profiles: List<Profile> = emptyList()
    var blockSingleWhileMoving = false
    /** -1 unknown, 0 uncovered, 1 covered (in pocket/bag). */
    var proximity = -1

    /** Training: report every spike (no gestures fire). */
    var capture: ((Candidate) -> Unit)? = null
    /** Normal mode: report every judged spike, accepted or not (for the in-app tester). */
    var onCandidate: ((Candidate) -> Unit)? = null

    fun setParams(sensitivity: Int, maxGapMs: Int) {
        this.sensitivity = sensitivity
        maxGap = maxGapMs * 1_000_000L
    }

    // ---- state ----
    private var started = false
    var lastT = 0L
        private set
    private var gx = 0.0
    private var gy = 0.0
    private var gz = 0.0
    private var gMag = 9.81
    private var actLp = 0.0
    var activity = 0.0
        private set
    var noise = 0.15
        private set
    private var env = 0.0
    // slow gravity direction, for telling table / hand / pocket / sitting apart
    private var sgx = 0.0
    private var sgy = 0.0
    private var sgz = 9.81
    // step cadence (steps per second): running ~2.5-3, walking ~1.6-2.1
    private val stepTimes = ArrayDeque<Long>()
    private var stepArmed = false
    val cadence: Double
        get() = stepTimes.size / 3.0
    private var posCandidate = Position.UNKNOWN
    private var posSince = 0L
    private var lastPosCheck = 0L
    /** Where the phone is right now (debounced). */
    var position = Position.UNKNOWN
        private set

    private var inPeak = false
    private var peakStart = 0L
    private var peakThr = 0.0
    private var peakMax = 0.0
    private var px = 0.0
    private var py = 0.0
    private var pz = 0.0
    private var peakJerk = 0.0
    private var lx = 0.0
    private var ly = 0.0
    private var lz = 0.0
    private var peakPreOk = false
    private var envSnap = 0.0
    private var actSnap = 0.0
    private var lastCross = Long.MIN_VALUE / 2
    private var lastSharp = Long.MIN_VALUE / 2
    private var refractoryUntil = 0L
    private var suppressUntil = 0L

    // samples of the spike, and the ~100 ms before it, for the width measurement
    private val bufT = LongArray(64)
    private val bufF = DoubleArray(64)
    private var bufN = 0
    private val preT = LongArray(24)
    private val preF = DoubleArray(24)
    private var preI = 0

    private val knocks = ArrayList<Long>(4)
    private var groupDirty = false
    private var groupEnv = 0.0
    private var groupMoving = false
    private var groupProfile: Profile? = null

    /** Profile in use right now (null = automatic rules). */
    fun currentProfile(): Profile? = Profile.pick(profiles, position, activity, proximity)

    fun isMoving() = activity > MOVE_ACT

    /** Ignore everything until [t] + [durNs] (e.g. while our own vibration is playing). */
    fun suppress(t: Long, durNs: Long) {
        suppressUntil = max(suppressUntil, t + durNs)
        knocks.clear()
        groupDirty = false
        inPeak = false
    }

    fun suppressFor(durNs: Long) = suppress(lastT, durNs)

    /** Threshold a spike must cross right now, in m/s^2. */
    fun threshold(): Double = thresholdFor(currentProfile(), activity)

    private fun thresholdFor(p: Profile?, act: Double): Double {
        val base = if (p != null) {
            val fine = thresholdFor(sensitivity) / thresholdFor(DEFAULT_SENSITIVITY) // slider fine-tunes
            // moving harder than when you trained (e.g. running vs walking)? raise the bar
            p.threshold * fine * max(1.0, (act + 0.05) / (p.activity + 0.05)).pow(0.5)
        } else {
            thresholdFor(sensitivity) * (if (act > MOVE_ACT) MOVE_BOOST else 1.0)
        }
        return max(base, NOISE_K * noise)
    }

    /** Feed one accelerometer sample. [t] in nanoseconds. Returns the filtered jolt level (m/s^2). */
    fun feed(t: Long, x: Float, y: Float, z: Float): Double {
        if (!started) {
            started = true
            gx = x.toDouble(); gy = y.toDouble(); gz = z.toDouble()
            gMag = sqrt(gx * gx + gy * gy + gz * gz)
            lx = gx; ly = gy; lz = gz
            sgx = gx; sgy = gy; sgz = gz
            lastT = t
            lastCross = t
            suppressUntil = t + WARMUP
            return 0.0
        }
        val dt = ((t - lastT) / 1e9).coerceIn(1e-4, 0.05)
        lastT = t

        // jolt signal: high-passed acceleration
        val a = dt / (HP_TAU + dt)
        gx += a * (x - gx); gy += a * (y - gy); gz += a * (z - gz)
        val hx = x - gx
        val hy = y - gy
        val hz = z - gz
        val f = sqrt(hx * hx + hy * hy + hz * hz)
        val jx = x - lx
        val jy = y - ly
        val jz = z - lz
        val jerk = sqrt(jx * jx + jy * jy + jz * jz)
        lx = x.toDouble(); ly = y.toDouble(); lz = z.toDouble()

        // body-movement level: low-passed deviation of |a| from gravity
        val mag = sqrt(x.toDouble() * x + y.toDouble() * y + z.toDouble() * z)
        gMag += (dt / (GRAV_TAU + dt)) * (mag - gMag)
        actLp += (dt / (ACT_LP_TAU + dt)) * ((mag - gMag) - actLp)
        activity += (dt / (ACT_TAU + dt)) * (abs(actLp) * 1.6 - activity)
        // count steps: body-motion signal swinging down then up (hysteresis scales with movement)
        val hyst = max(0.3, 0.3 * activity)
        if (actLp < -hyst) stepArmed = true
        if (stepArmed && actLp > hyst) { stepArmed = false; stepTimes.addLast(t) }
        while (stepTimes.isNotEmpty() && t - stepTimes.first() > 3_000_000_000L) stepTimes.removeFirst()
        val sa = dt / (1.0 + dt)
        sgx += sa * (x - sgx); sgy += sa * (y - sgy); sgz += sa * (z - sgz)
        if (t - lastPosCheck > 250_000_000L) { lastPosCheck = t; updatePosition(t) }

        val capturing = capture != null
        val thr = if (capturing) max(CAPTURE_FLOOR, 3.0 * noise) else threshold()

        if (f < thr && !inPeak) {
            noise += (dt / (NOISE_TAU + dt)) * (min(f, thr) - noise)
        }
        // envelope of non-knock jolts (accepted knocks never raise it)
        env *= exp(-dt / ENV_TAU)
        if (!inPeak && f < thr) env = max(env, f)

        if (!capturing) finalizeIfDue(t)

        if (t < suppressUntil) {
            remember(t, f)
            return f
        }

        if (!inPeak) {
            if (f >= thr && t >= refractoryUntil) {
                inPeak = true
                peakStart = t
                peakThr = thr
                peakMax = f
                peakJerk = jerk
                px = abs(hx); py = abs(hy); pz = abs(hz)
                // while moving, only other knock-like (sharp) spikes break the pause; footsteps don't
                val quietSince = if (activity > MOVE_ACT) lastSharp else lastCross
                peakPreOk = (t - quietSince) >= PRE_QUIET || knocks.isNotEmpty()
                envSnap = if (knocks.isEmpty()) env else groupEnv
                actSnap = activity
                lastCross = t
                bufN = 0
                push(t, f)
            } else remember(t, f)
        } else {
            push(t, f)
            if (jerk > peakJerk) peakJerk = jerk
            if (f > peakMax) { peakMax = f; px = abs(hx); py = abs(hy); pz = abs(hz) }
            if (f < peakThr * 0.5 || t - peakStart > PEAK_CAP) {
                inPeak = false
                onPeak()
            }
        }
        return f
    }

    private fun remember(t: Long, f: Double) {
        preT[preI] = t; preF[preI] = f; preI = (preI + 1) % preT.size
    }

    private fun push(t: Long, f: Double) {
        if (bufN < bufT.size) { bufT[bufN] = t; bufF[bufN] = f; bufN++ }
    }

    /** Full width at half maximum, including the rise just before the threshold crossing. */
    private fun width(): Long {
        val half = peakMax * 0.5
        var first = Long.MAX_VALUE
        var last = peakStart
        for (k in 0 until bufN) if (bufF[k] >= half) { if (first == Long.MAX_VALUE) first = bufT[k]; last = bufT[k] }
        if (first == Long.MAX_VALUE) first = peakStart
        // extend backwards over the rise (pre-buffer holds samples before the crossing)
        var i = (preI - 1 + preT.size) % preT.size
        for (k in 0 until preT.size) {
            // stop at the first sample that is below half, stale, or not contiguous
            if (preT[i] == 0L || preF[i] < half || preT[i] >= first || first - preT[i] > 20_000_000L) break
            first = min(first, preT[i])
            i = (i - 1 + preT.size) % preT.size
        }
        return last - first
    }

    private fun onPeak() {
        val n = sqrt(px * px + py * py + pz * pz).coerceAtLeast(1e-9)
        val c = Candidate(
            t = peakStart, peak = peakMax, widthNs = width(),
            dx = px / n, dy = py / n, dz = pz / n,
            envBefore = envSnap, activity = actSnap, sharp = peakJerk / peakMax,
        )
        if (c.sharp >= MIN_SHARP_MOVING * 0.8) lastSharp = c.t
        val cap = capture
        if (cap != null) {
            refractoryUntil = peakStart + REFRACTORY
            cap(c)
            return
        }

        val profile = if (knocks.isEmpty()) Profile.pick(profiles, position, actSnap, proximity) else groupProfile
        val moving = actSnap > MOVE_ACT
        val maxW = profile?.maxWidthNs ?: DEFAULT_MAX_W
        val envRatio = when {
            profile != null -> if (moving) 1.15 else 1.0
            moving -> ENV_RATIO_MOVING
            else -> ENV_RATIO_STILL
        }
        val reason = when {
            c.widthNs > maxW -> "too broad (movement, not a knock)"
            !peakPreOk -> "no pause before it"
            knocks.isNotEmpty() && c.t - knocks.last() < MIN_GAP -> "too close to previous knock"
            c.peak < envRatio * envSnap -> "not hard enough compared with your movement"
            profile == null && moving && c.sharp < MIN_SHARP_MOVING -> "too smooth (footstep, not a knock)"
            profile != null && c.sharp < profile.minSharp -> "too smooth (footstep, not a knock)"
            profile != null && c.cos(profile.dx, profile.dy, profile.dz) < profile.minCos ->
                "different direction from your trained knock"
            else -> ""
        }
        val ok = reason.isEmpty()
        onCandidate?.invoke(c.copy(accepted = ok, reason = reason))
        if (ok) {
            if (knocks.isEmpty()) {
                groupEnv = envSnap; groupMoving = moving; groupProfile = profile
            }
            knocks.add(c.t)
            refractoryUntil = c.t + REFRACTORY
        } else {
            env = max(env, peakMax)
            if (knocks.isNotEmpty()) groupDirty = true
        }
    }

    /** Raw classification from movement level, pocket sensor and how the phone is tilted. */
    fun classify(): Position {
        val g = sqrt(sgx * sgx + sgy * sgy + sgz * sgz).coerceAtLeast(1e-6)
        val flat = abs(sgz) / g > 0.9           // lying flat (screen up or down)
        val upright = abs(sgy) / g > 0.7        // long side vertical, like in a trouser pocket when standing
        return when {
            activity > MOVE_ACT && (cadence >= 2.4 || activity > RUN_ACT) -> Position.RUNNING
            activity > MOVE_ACT -> Position.WALKING
            proximity == 1 -> if (upright) Position.POCKET else Position.SITTING
            flat && activity < 0.04 && proximity != 1 -> Position.TABLE
            proximity == -1 && upright && activity < 0.15 -> Position.POCKET
            else -> Position.HAND
        }
    }

    private fun updatePosition(t: Long) {
        val p = classify()
        if (p != posCandidate) { posCandidate = p; posSince = t }
        val hold = if (position == Position.UNKNOWN) 0L else 1_500_000_000L
        if (p != position && t - posSince >= hold) position = p
    }

    private fun finalizeIfDue(t: Long) {
        if (knocks.isNotEmpty() && !inPeak && t - knocks.last() > maxGap) {
            val n = knocks.size
            val dirty = groupDirty
            knocks.clear()
            groupDirty = false
            if (dirty || n !in 1..3) return
            if (n == 1 && groupMoving && blockSingleWhileMoving) return
            onGesture(n)
        }
    }
}
