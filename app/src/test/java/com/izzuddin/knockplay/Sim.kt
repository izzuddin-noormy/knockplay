package com.izzuddin.knockplay

import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Synthetic 200 Hz accelerometer traces for testing the detector.
 * Modes model the phone on a table and in a trouser pocket (standing, sitting, walking, running),
 * including uneven footsteps and random knock-like pocket jolts (keys, fabric snapping).
 */
object Sim {
    enum class Mode { TABLE, STAND, SIT, WALK, RUN }

    data class S(val t: Long, val x: Float, val y: Float, val z: Float)

    private class Pulse(val t: Double, val ax: Double, val ay: Double, val az: Double, val sigma: Double)
    private class Ring(val t: Double, val ax: Double, val ay: Double, val az: Double, val freq: Double, val tau: Double)

    /**
     * @param knocks start time (s) and strength of each knock
     * @param pocketJolts random knock-like jolts per second (0 to disable)
     */
    fun gen(
        mode: Mode,
        dur: Double,
        knocks: List<Pair<Double, Double>> = emptyList(),
        seed: Long = 1,
        pocketJolts: Double = 0.0,
    ): List<S> {
        val r = Random(seed)
        val fs = 200
        val pulses = ArrayList<Pulse>()
        val rings = ArrayList<Ring>()

        // footsteps
        if (mode == Mode.WALK || mode == Mode.RUN) {
            val period = if (mode == Mode.WALK) 0.55 else 0.34
            val amp = if (mode == Mode.WALK) 4.0 else 8.5
            var t = 0.1
            while (t < dur) {
                val scale = exp(r.nextGaussian() * 0.3)                      // uneven steps
                val sigma = 0.008 + r.nextDouble() * 0.017                  // some steps are sharp
                pulses += Pulse(t, amp * scale * 0.35, amp * scale, amp * scale * 0.5, sigma)
                pulses += Pulse(t + 0.06, amp * scale * 0.1, amp * scale * 0.3, amp * scale * 0.2, 0.03)
                t += period * (1 + r.nextGaussian() * 0.06)
            }
        }
        // sitting: occasional shifting in the chair
        if (mode == Mode.SIT) {
            var t = r.nextDouble() * 5
            while (t < dur) { pulses += Pulse(t, 1.5, 2.5, 2.0, 0.12); t += 4 + r.nextDouble() * 8 }
        }
        // random knock-like jolts (keys, coins, fabric)
        if (pocketJolts > 0) {
            var t = -ln1(r) / pocketJolts
            while (t < dur) {
                val a = 1.0 + r.nextDouble() * 3.0
                rings += Ring(t, a * r.nextDouble(), a * r.nextDouble(), a * r.nextDouble(),
                    60 + r.nextDouble() * 80, 0.004 + r.nextDouble() * 0.006)
                t += -ln1(r) / pocketJolts
            }
        }
        // knocks on the back of the phone: mostly along the screen normal (z)
        for ((tk, a) in knocks) {
            rings += Ring(tk, a * (0.2 + 0.2 * r.nextDouble()), a * (0.1 + 0.2 * r.nextDouble()), a,
                90 + r.nextDouble() * 40, 0.007 + r.nextDouble() * 0.003)
        }

        val (g0x, g0y, g0z) = when (mode) {
            Mode.TABLE -> Triple(0.1, 0.2, 9.8)
            Mode.SIT -> Triple(0.8, 2.5, 9.4)   // thigh is horizontal when sitting
            else -> Triple(0.6, 9.5, 2.2)
        }
        val n = (dur * fs).toInt()
        val out = ArrayList<S>(n)
        for (i in 0 until n) {
            val t = i.toDouble() / fs
            var x = g0x + r.nextGaussian() * 0.04
            var y = g0y + r.nextGaussian() * 0.04
            var z = g0z + r.nextGaussian() * 0.04
            when (mode) {
                Mode.STAND -> { x += 0.4 * sin(2 * PI * 0.3 * t); z += 0.3 * sin(2 * PI * 0.2 * t + 1) }
                Mode.WALK -> { y += 2.5 * sin(2 * PI * t / 0.55); z += 1.5 * sin(PI * t / 0.55); x += 0.8 * sin(PI * t / 0.55 + 1) }
                Mode.RUN -> { y += 5.0 * sin(2 * PI * t / 0.34); z += 3.0 * sin(PI * t / 0.34); x += 1.5 * sin(PI * t / 0.34 + 1) }
                else -> {}
            }
            for (p in pulses) {
                val u = t - p.t
                if (u > -4 * p.sigma && u < 4 * p.sigma) {
                    val g = exp(-(u * u) / (2 * p.sigma * p.sigma))
                    x += p.ax * g; y += p.ay * g; z += p.az * g
                }
            }
            for (k in rings) {
                val u = t - k.t
                if (u >= 0 && u < 8 * k.tau) {
                    val s = exp(-u / k.tau) * sin(2 * PI * k.freq * u + 0.6)
                    x += k.ax * s; y += k.ay * s; z += k.az * s
                }
            }
            out += S((t * 1e9).toLong(), x.toFloat(), y.toFloat(), z.toFloat())
        }
        return out
    }

    private fun ln1(r: Random) = kotlin.math.ln(1 - r.nextDouble())

    /** Run samples through a detector, return the gestures fired. */
    fun run(d: KnockDetector, samples: List<S>, got: MutableList<Int>): List<Int> {
        samples.forEach { d.feed(it.t, it.x, it.y, it.z) }
        val last = samples.last()
        for (i in 1 until 300) d.feed(last.t + i * 5_000_000L, last.x, last.y, last.z)
        return got
    }

    fun detect(samples: List<S>, sens: Int = 7, profiles: List<Profile> = emptyList(), prox: Int = -1): List<Int> {
        val got = ArrayList<Int>()
        val d = KnockDetector(sens, 450) { got.add(it) }
        d.profiles = profiles
        d.proximity = prox
        return run(d, samples, got)
    }

    /**
     * Same protocol as the in-app trainer: [bgSec] seconds of the activity without knocking, then
     * 8 knock cues 2.5 s apart; the strongest spike 0.25..1.8 s after each cue is taken as the knock.
     */
    fun train(scenario: Scenario, mode: Mode, knockAmp: Double, seed: Long, pocketJolts: Double = 0.0, bgSec: Double = 15.0): Profile? {
        val r = Random(seed * 31)
        val cues = (0 until 8).map { bgSec + 1.0 + it * 2.5 }
        val knockTimes = cues.map { it + 0.5 + r.nextDouble() * 0.6 to knockAmp * (0.8 + 0.4 * r.nextDouble()) }
        val samples = gen(mode, bgSec + 1.0 + 8 * 2.5 + 0.5, knockTimes, seed, pocketJolts)
        val all = ArrayList<Candidate>()
        val acts = ArrayList<Double>()
        val d = KnockDetector(7, 450) {}
        d.capture = { all.add(it) }
        var nextAct = 0L
        samples.forEach {
            d.feed(it.t, it.x, it.y, it.z)
            if (it.t >= nextAct) { acts.add(d.activity); nextAct = it.t + 100_000_000L }
        }
        val bgEnd = (bgSec * 1e9).toLong()
        val bg = all.filter { it.t in 1_000_000_000L until bgEnd }
        val ks = cues.map { c ->
            val a = ((c + 0.25) * 1e9).toLong(); val b = ((c + 1.8) * 1e9).toLong()
            all.filter { it.t in a..b }.maxByOrNull { it.peak * it.sharp } // most knock-like spike
        }
        return Profile.learn(scenario, bg, ks, acts.drop(10), List(acts.size) { if (mode == Mode.TABLE) 0 else 1 })
    }

    fun rms(v: List<Double>) = sqrt(v.sumOf { it * it } / v.size)
}
