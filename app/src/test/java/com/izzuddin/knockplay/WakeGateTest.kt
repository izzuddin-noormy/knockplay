package com.izzuddin.knockplay

import com.izzuddin.knockplay.WakeGate.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class WakeGateTest {

    @Test fun singleKnockOnlyWakes() {
        val g = WakeGate(WakeMode.ALWAYS, 5_000)
        assertEquals(Result.WAKE, g.onGesture(1, 0, moving = true))
        assertEquals(Result.RUN, g.onGesture(1, 2_000, moving = true))   // now play/pause runs
    }

    @Test fun strayJoltAloneDoesNothing() {
        val g = WakeGate(WakeMode.ALWAYS, 5_000)
        assertEquals(Result.WAKE, g.onGesture(1, 0, moving = true))
        // no follow-up knock: falls asleep, the next stray jolt only wakes again
        assertEquals(Result.WAKE, g.onGesture(1, 9_000, moving = true))
    }

    @Test fun doubleWhileAsleepIgnored() {
        val g = WakeGate(WakeMode.ALWAYS, 5_000)
        assertEquals(Result.IGNORED, g.onGesture(2, 0, moving = false))
        assertEquals(Result.IGNORED, g.onGesture(3, 100, moving = false))
    }

    @Test fun staysAwakeAfterEachCommand() {
        val g = WakeGate(WakeMode.ALWAYS, 5_000)
        g.onGesture(1, 0, true)
        assertEquals(Result.RUN, g.onGesture(2, 4_000, true))  // next
        assertEquals(Result.RUN, g.onGesture(2, 8_500, true))  // next again: window was extended
        assertEquals(Result.WAKE, g.onGesture(1, 20_000, true)) // long after: asleep again
    }

    @Test fun movingModeOnlyGatesWhileMoving() {
        val g = WakeGate(WakeMode.MOVING, 5_000)
        assertEquals(Result.RUN, g.onGesture(1, 0, moving = false))
        assertEquals(Result.WAKE, g.onGesture(1, 10_000, moving = true))
    }

    @Test fun offRunsDirectly() {
        val g = WakeGate(WakeMode.OFF, 5_000)
        assertEquals(Result.RUN, g.onGesture(1, 0, moving = true))
        assertEquals(Result.RUN, g.onGesture(3, 100, moving = true))
    }
}
