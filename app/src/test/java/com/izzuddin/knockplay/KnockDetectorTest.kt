package com.izzuddin.knockplay

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Synthetic accelerometer traces at 200 Hz: knocks, pocket sway, walking. */
class KnockDetectorTest {

    private val fs = 200
    private data class S(val t: Long, val x: Float, val y: Float, val z: Float)

    private fun gen(
        dur: Double,
        knocks: List<Pair<Double, Double>>,
        walking: Boolean = false,
        sway: Double = 0.0,
        seed: Long = 1,
    ): List<S> {
        val rnd = Random(seed)
        val n = (dur * fs).toInt()
        return (0 until n).map { i ->
            val t = i.toDouble() / fs
            var x = 0.3 + rnd.nextGaussian() * 0.04
            var y = 9.6 + rnd.nextGaussian() * 0.04
            var z = 1.2 + rnd.nextGaussian() * 0.04
            if (sway > 0) {
                x += sway * sin(2 * PI * 0.4 * t)
                z += sway * 0.7 * sin(2 * PI * 0.25 * t + 1)
            }
            if (walking) {
                val step = 0.55
                val ph = t % step
                y += 2.5 * sin(2 * PI * t / step)
                x += 1.2 * sin(PI * t / step)
                y += 5.0 * exp(-((ph - 0.05) * (ph - 0.05)) / (2 * 0.018 * 0.018))
                z += 2.0 * exp(-((ph - 0.06) * (ph - 0.06)) / (2 * 0.025 * 0.025))
            }
            for ((tk, amp) in knocks) {
                val u = t - tk
                if (u in 0.0..0.06) {
                    val s = amp * exp(-u / 0.008) * sin(2 * PI * 90 * u + 0.6)
                    z += s; x += 0.4 * s
                }
            }
            S((t * 1e9).toLong(), x.toFloat(), y.toFloat(), z.toFloat())
        }
    }

    private fun run(samples: List<S>, sens: Int = 7): List<Int> {
        val got = ArrayList<Int>()
        val d = KnockDetector(sens, 450) { got.add(it) }
        samples.forEach { d.feed(it.t, it.x, it.y, it.z) }
        val last = samples.last()
        for (i in 1 until 300) d.feed(last.t + i * 5_000_000L, last.x, last.y, last.z)
        return got
    }

    @Test fun singleKnock() = assertEquals(listOf(1), run(gen(3.0, listOf(1.0 to 8.0))))
    @Test fun doubleKnock() = assertEquals(listOf(2), run(gen(3.0, listOf(1.0 to 8.0, 1.28 to 8.0))))
    @Test fun tripleKnock() = assertEquals(listOf(3), run(gen(3.0, listOf(1.0 to 8.0, 1.25 to 7.0, 1.5 to 8.0))))
    @Test fun fastDouble() = assertEquals(listOf(2), run(gen(3.0, listOf(1.0 to 6.0, 1.18 to 6.0))))
    @Test fun singleThenDouble() =
        assertEquals(listOf(1, 2), run(gen(5.0, listOf(1.0 to 6.0, 3.0 to 6.0, 3.3 to 6.0))))
    @Test fun slowTapsAreTwoSingles() =
        assertEquals(listOf(1, 1), run(gen(4.0, listOf(1.0 to 6.0, 1.8 to 6.0))))
    @Test fun pocketWeakKnock() = assertEquals(listOf(1), run(gen(3.0, listOf(1.0 to 3.5), sway = 0.8)))
    @Test fun pocketWeakDouble() =
        assertEquals(listOf(2), run(gen(3.0, listOf(1.0 to 3.5, 1.3 to 3.5), sway = 0.8)))
    @Test fun fourKnocksIgnored() =
        assertEquals(emptyList<Int>(), run(gen(4.0, listOf(1.0 to 6.0, 1.25 to 6.0, 1.5 to 6.0, 1.75 to 6.0))))
    @Test fun walkingNoFalseTrigger() {
        assertEquals(emptyList<Int>(), run(gen(20.0, emptyList(), walking = true, seed = 3)))
        assertEquals(emptyList<Int>(), run(gen(20.0, emptyList(), walking = true, seed = 7)))
    }
    @Test fun idleNoise() = assertEquals(emptyList<Int>(), run(gen(30.0, emptyList(), sway = 0.3)))
}
