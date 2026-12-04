package com.izzuddin.knockplay

import android.content.Context
import android.os.Handler
import java.io.File

/**
 * Guided knock training for one scenario. Runs on the sensor thread inside [KnockService].
 *
 *  1. Get ready (5 s): put the phone where it will be. One long buzz = start.
 *  2. Background (15 s): do the activity (walk, sit...) WITHOUT knocking. Every jolt is recorded.
 *  3. Knocks (8 cues, 2.5 s apart): after each short buzz, knock once. The most knock-like spike
 *     after each buzz is taken as your knock.
 *  4. Two long buzzes = done. A profile is learned (threshold, sharpness, width, direction) that
 *     catches your knocks and ignores the background, and is saved for that scenario.
 *
 * Raw samples are written to a CSV in the app's cache so the session can be shared for tuning.
 */
class Trainer(
    private val ctx: Context,
    private val scenario: Scenario,
    private val detector: KnockDetector,
    private val handler: Handler,
    private val buzz: (LongArray) -> Long,   // plays a waveform, returns its duration in ms
    private val onFinished: (Profile?) -> Unit,
) {
    companion object {
        const val READY_S = 5
        const val BACKGROUND_S = 15
        const val CUES = 8
        const val CUE_EVERY_MS = 2500L
        private const val WIN_START = 250_000_000L
        private const val WIN_END = 1_800_000_000L

        fun csvFile(ctx: Context) = File(ctx.cacheDir, "knock_training.csv")
    }

    private val background = ArrayList<Candidate>()
    private val cueSpikes = ArrayList<Candidate>()
    private val cueTimes = ArrayList<Long>()
    private val activity = ArrayList<Double>()
    private val prox = ArrayList<Int>()
    private val raw = StringBuilder(400_000)
    private var phase = TrainingState.Phase.GET_READY
    private var bgStart = 0L
    private var cancelled = false

    fun start() {
        raw.append("t_ms,x,y,z,phase\n")
        countdown(READY_S) { beginBackground() }
    }

    fun cancel() {
        cancelled = true
        detector.capture = null
        LiveBus.training.value = null
    }

    /** Called for every accelerometer sample while training. */
    fun onSample(t: Long, x: Float, y: Float, z: Float) {
        if (phase == TrainingState.Phase.BACKGROUND || phase == TrainingState.Phase.KNOCKS) {
            raw.append(t / 1_000_000).append(',').append(x).append(',').append(y).append(',')
                .append(z).append(',').append(phase.name[0]).append('\n')
        }
    }

    private fun publish(secondsLeft: Int = 0, cue: Int = 0) {
        if (cancelled) return
        LiveBus.training.value = TrainingState(
            scenario, phase, secondsLeft, cue, knocksFelt = knockList().count { it != null }
        )
    }

    private fun countdown(seconds: Int, then: () -> Unit) {
        var left = seconds
        val tick = object : Runnable {
            override fun run() {
                if (cancelled) return
                publish(secondsLeft = left)
                if (left <= 0) then() else { left--; handler.postDelayed(this, 1000) }
            }
        }
        handler.post(tick)
    }

    private fun beginBackground() {
        val ms = buzz(longArrayOf(0, 600))
        handler.postDelayed({
            if (cancelled) return@postDelayed
            phase = TrainingState.Phase.BACKGROUND
            bgStart = detector.lastT
            detector.capture = { c -> collect(c) }
            sampleContext()
            countdown(BACKGROUND_S) { beginKnocks() }
        }, ms + 300)
    }

    private fun sampleContext() {
        handler.postDelayed(object : Runnable {
            override fun run() {
                if (cancelled || phase == TrainingState.Phase.DONE) return
                activity.add(detector.activity)
                prox.add(detector.proximity)
                handler.postDelayed(this, 100)
            }
        }, 100)
    }

    private fun collect(c: Candidate) {
        when (phase) {
            TrainingState.Phase.BACKGROUND -> if (c.t - bgStart > 1_000_000_000L) background.add(c)
            TrainingState.Phase.KNOCKS -> cueSpikes.add(c)
            else -> Unit
        }
    }

    private fun beginKnocks() {
        buzz(longArrayOf(0, 300, 150, 300))
        phase = TrainingState.Phase.KNOCKS
        var n = 0
        handler.postDelayed(object : Runnable {
            override fun run() {
                if (cancelled) return
                if (n >= CUES) { handler.postDelayed({ finish() }, 1900); return }
                n++
                val ms = buzz(longArrayOf(0, 60))
                detector.suppressFor((ms + 120) * 1_000_000L)
                cueTimes.add(detector.lastT)
                publish(cue = n)
                handler.postDelayed(this, CUE_EVERY_MS)
            }
        }, 1500)
    }

    /** Most knock-like spike after each cue (null if nothing was felt). */
    private fun knockList(): List<Candidate?> = cueTimes.map { c ->
        cueSpikes.filter { it.t - c in WIN_START..WIN_END }.maxByOrNull { it.peak * it.sharp }
    }

    private fun finish() {
        if (cancelled) return
        detector.capture = null
        phase = TrainingState.Phase.DONE
        val knocks = knockList()
        val profile = Profile.learn(scenario, background, knocks, activity, prox)
        runCatching { csvFile(ctx).writeText(raw.toString()) }
        buzz(longArrayOf(0, 500, 200, 500))
        LiveBus.training.value = if (profile != null) {
            TrainingState(scenario, TrainingState.Phase.DONE, knocksFelt = knocks.count { it != null }, result = profile)
        } else {
            TrainingState(
                scenario, TrainingState.Phase.FAILED, knocksFelt = knocks.count { it != null },
                message = "Couldn't tell your knocks apart from the movement. Try again and knock firmly right after each buzz."
            )
        }
        onFinished(profile)
    }
}
