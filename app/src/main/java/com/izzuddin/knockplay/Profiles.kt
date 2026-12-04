package com.izzuddin.knockplay

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/** Where the phone is right now, as detected live (drives the animation and profile choice). */
enum class Position(val label: String) {
    UNKNOWN("Detecting…"),
    TABLE("On a table"),
    HAND("In your hand"),
    POCKET("In pocket"),
    SITTING("Sitting"),
    WALKING("Walking"),
    RUNNING("Running");

    val scenario: Scenario?
        get() = when (this) {
            TABLE -> Scenario.STATIONARY
            HAND -> Scenario.IN_HAND
            POCKET -> Scenario.POCKET_STANDING
            SITTING -> Scenario.POCKET_SITTING
            WALKING, RUNNING -> Scenario.POCKET_MOVING
            UNKNOWN -> null
        }
}

/** Where the phone is / what you're doing. Each can have its own trained knock profile. */
enum class Scenario(val label: String, val instruction: String) {
    STATIONARY("Phone on a table", "Put the phone on a table or desk and leave it there."),
    IN_HAND("In your hand", "Hold the phone in your hand, as you normally would."),
    POCKET_STANDING("In pocket, standing", "Put the phone in your pocket and stand naturally."),
    POCKET_SITTING("In pocket, sitting", "Put the phone in your pocket and sit down."),
    POCKET_MOVING("In pocket, walking or running", "Put the phone in your pocket and walk (or run) at your usual pace the whole time."),
}

/** A trained knock profile for one scenario. */
data class Profile(
    val scenario: Scenario,
    val threshold: Double,
    val maxWidthNs: Long,
    val dx: Double, val dy: Double, val dz: Double,
    val minCos: Double,
    val minSharp: Double,
    val activity: Double,
    val prox: Double,          // share of time covered, -1 unknown
    val knocksFound: Int,
    val knocksCaught: Int,
    val falseInBackground: Int,
) {
    val quality: String
        get() = when {
            knocksCaught >= knocksFound - 1 && falseInBackground == 0 && knocksFound >= 6 -> "Excellent"
            knocksCaught >= knocksFound * 0.7 && falseInBackground == 0 -> "Good"
            falseInBackground <= 1 -> "Fair: retrain and knock a bit harder"
            else -> "Poor: retrain and knock harder"
        }

    fun encode(): String = listOf(
        scenario.name, threshold, maxWidthNs, dx, dy, dz, minCos, minSharp, activity, prox,
        knocksFound, knocksCaught, falseInBackground
    ).joinToString(";")

    companion object {
        fun decode(s: String): Profile? = runCatching {
            val p = s.split(";")
            Profile(
                Scenario.valueOf(p[0]), p[1].toDouble(), p[2].toLong(), p[3].toDouble(),
                p[4].toDouble(), p[5].toDouble(), p[6].toDouble(), p[7].toDouble(), p[8].toDouble(),
                p[9].toDouble(), p[10].toInt(), p[11].toInt(), p[12].toInt()
            )
        }.getOrNull()

        /** Profile trained for the detected position, else the nearest one by movement and pocket state. */
        fun pick(profiles: List<Profile>, position: Position, activity: Double, proximity: Int): Profile? {
            position.scenario?.let { sc -> profiles.firstOrNull { it.scenario == sc }?.let { return it } }
            var best: Profile? = null
            var bestD = Double.MAX_VALUE
            for (p in profiles) {
                var d = abs(ln(activity + 0.05) - ln(p.activity + 0.05))
                if (proximity >= 0 && p.prox >= 0) d += 1.5 * abs(proximity - p.prox)
                if (d < bestD) { bestD = d; best = p }
            }
            return if (bestD <= 1.6) best else null
        }

        /**
         * Learns a profile from one training session.
         * [background] = every spike recorded while doing the activity without knocking.
         * [knocks] = the strongest spike after each knock cue (null if nothing was felt).
         * Picks the threshold, width and direction limits that catch the most knocks with no
         * false triggers in the background recording.
         */
        fun learn(
            scenario: Scenario,
            background: List<Candidate>,
            knocks: List<Candidate?>,
            activity: List<Double>,
            prox: List<Int>,
        ): Profile? {
            val bgPeaks = background.map { it.peak }.sorted()
            val bgP90 = if (bgPeaks.isEmpty()) 0.0
            else bgPeaks[(bgPeaks.size * 0.9).toInt().coerceAtMost(bgPeaks.size - 1)]
            val ks = knocks.filterNotNull().filter { it.peak > bgP90 && it.peak >= 0.5 }
            if (ks.size < 4) return null

            // the direction your knock hits the phone from
            var mx = 0.0; var my = 0.0; var mz = 0.0
            ks.forEach { mx += it.dx; my += it.dy; mz += it.dz }
            val mn = sqrt(mx * mx + my * my + mz * mz)
            mx /= mn; my /= mn; mz /= mn
            val cosList = ks.map { it.cos(mx, my, mz) }.sorted()
            val minCos = (cosList[if (cosList.size >= 6) 1 else 0] - 0.08).coerceIn(0.3, 0.95)

            val widths = ks.map { it.widthNs }.sorted()
            val maxW = (widths[widths.size - (if (widths.size >= 6) 2 else 1)] * 1.4).toLong()
                .coerceIn(15_000_000L, 60_000_000L)

            val sharps = ks.map { it.sharp }.sorted()
            val minSharp = (sharps[if (sharps.size >= 6) 1 else 0] * 0.8).coerceIn(0.4, 1.6)

            fun passes(c: Candidate, thr: Double) =
                c.peak >= thr && c.widthNs <= maxW && c.cos(mx, my, mz) >= minCos && c.sharp >= minSharp

            // threshold search: most knocks caught; each background false trigger costs 4 knocks
            val cuts = (bgPeaks + ks.map { it.peak }).sorted().distinct()
            val options = ArrayList<Double>()
            for (i in 0 until cuts.size - 1) options.add(sqrt(cuts[i] * cuts[i + 1]))
            options.add(cuts.first() * 0.9)
            options.add(cuts.last() * 1.1)
            val scored = options.map { thr ->
                thr to ks.count { passes(it, thr) } - 4 * background.count { passes(it, thr) }
            }
            val bestScore = scored.maxOf { it.second }
            // among the best options, take the middle of the safe range (largest margin both ways)
            val tied = scored.filter { it.second == bestScore }.map { it.first }.sorted()
            val thr = max(sqrt(tied.first() * tied.last()), 0.5)

            val act = activity.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }
            val known = prox.filter { it >= 0 }
            val pr = if (known.isEmpty()) -1.0 else known.average()
            return Profile(
                scenario, thr, maxW, mx, my, mz, minCos, minSharp, act, pr,
                knocksFound = knocks.count { it != null },
                knocksCaught = ks.count { passes(it, thr) },
                falseInBackground = background.count { passes(it, thr) },
            )
        }
    }
}
