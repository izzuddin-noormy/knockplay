package com.izzuddin.knockplay

import com.izzuddin.knockplay.Sim.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Behaviour of the knock detector on synthetic accelerometer traces (see [Sim]). */
class KnockDetectorTest {

    private fun doubles(start: Double, n: Int, every: Double, amp: Double) =
        (0 until n).flatMap { i -> val t = start + i * every; listOf(t to amp, t + 0.28 to amp) }

    // ---- basic gestures, phone still ----
    @Test fun singleKnock() = assertEquals(listOf(1), Sim.detect(Sim.gen(Mode.TABLE, 3.0, listOf(1.0 to 8.0))))
    @Test fun doubleKnock() = assertEquals(listOf(2), Sim.detect(Sim.gen(Mode.TABLE, 3.0, listOf(1.0 to 8.0, 1.28 to 8.0))))
    @Test fun tripleKnock() =
        assertEquals(listOf(3), Sim.detect(Sim.gen(Mode.TABLE, 3.0, listOf(1.0 to 8.0, 1.25 to 7.0, 1.5 to 8.0))))
    @Test fun slowTapsAreTwoSingles() =
        assertEquals(listOf(1, 1), Sim.detect(Sim.gen(Mode.TABLE, 4.0, listOf(1.0 to 6.0, 1.8 to 6.0))))
    @Test fun fourKnocksIgnored() = assertEquals(
        emptyList<Int>(),
        Sim.detect(Sim.gen(Mode.TABLE, 4.0, listOf(1.0 to 6.0, 1.25 to 6.0, 1.5 to 6.0, 1.75 to 6.0)))
    )
    @Test fun pocketStandingKnock() =
        assertEquals(listOf(2), Sim.detect(Sim.gen(Mode.STAND, 4.0, listOf(2.0 to 7.0, 2.3 to 7.0)), prox = 1))

    // ---- the reported bug: walking with the phone in a pocket toggled play/pause ----
    @Test fun walkingInPocketNoFalseTriggers() {
        var total = 0
        for (seed in 1L..5L) total += Sim.detect(Sim.gen(Mode.WALK, 120.0, seed = seed), prox = 1).size
        assertEquals("false gestures in 10 min of walking", 0, total)
    }

    @Test fun runningInPocketNoFalseTriggers() {
        var total = 0
        for (seed in 1L..3L) total += Sim.detect(Sim.gen(Mode.RUN, 120.0, seed = seed), prox = 1).size
        assertEquals("false gestures in 6 min of running", 0, total)
    }

    @Test fun hardKnockWhileWalkingStillWorks() {
        val g = Sim.detect(Sim.gen(Mode.WALK, 45.0, doubles(3.0, 10, 4.0, 14.0), seed = 2), prox = 1)
        assertTrue("caught ${g.count { it == 2 }} of 10 hard double knocks while walking", g.count { it == 2 } >= 7)
    }

    // ---- training ----
    @Test fun trainingLearnsWalkingProfile() {
        val p = Sim.train(Scenario.POCKET_MOVING, Mode.WALK, 9.0, seed = 14, pocketJolts = 0.3)
        assertNotNull(p); p!!
        assertEquals(0, p.falseInBackground)
        assertTrue("caught ${p.knocksCaught}/${p.knocksFound}", p.knocksCaught >= 5)
        var falses = 0
        for (seed in 21L..23L) falses += Sim.detect(Sim.gen(Mode.WALK, 120.0, seed = seed), profiles = listOf(p), prox = 1).size
        assertTrue("false gestures with trained profile: $falses", falses <= 1)
    }

    @Test fun trainingFailsWithoutKnocks() {
        val bg = List(20) { Candidate(it * 500_000_000L, 2.0, 30_000_000L, 0.0, 1.0, 0.0, 0.0, 1.5, sharp = 0.4) }
        assertEquals(null, Profile.learn(Scenario.POCKET_MOVING, bg, List(8) { null }, listOf(1.5), listOf(1)))
    }

    @Test fun profileEncodeDecode() {
        val p = Sim.train(Scenario.STATIONARY, Mode.TABLE, 5.0, seed = 11)!!
        assertEquals(p, Profile.decode(p.encode()))
    }

    // ---- position ----
    private fun positionOf(mode: Mode, prox: Int, seed: Long = 4): Position {
        val d = KnockDetector(7, 450) {}
        d.proximity = prox
        Sim.gen(mode, 12.0, seed = seed).forEach { d.feed(it.t, it.x, it.y, it.z) }
        return d.position
    }

    @Test fun detectsTable() = assertEquals(Position.TABLE, positionOf(Mode.TABLE, 0))
    @Test fun detectsPocket() = assertEquals(Position.POCKET, positionOf(Mode.STAND, 1))
    @Test fun detectsSitting() = assertEquals(Position.SITTING, positionOf(Mode.SIT, 1))
    @Test fun detectsWalking() = assertEquals(Position.WALKING, positionOf(Mode.WALK, 1))
    @Test fun detectsRunning() {
        val running = (1L..4L).count { positionOf(Mode.RUN, 1, it) == Position.RUNNING }
        assertTrue("running recognised in $running of 4 runs", running >= 3)
        for (seed in 1L..4L) assertEquals(Position.WALKING, positionOf(Mode.WALK, 1, seed))
    }
}
