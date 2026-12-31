package com.hybridtracker.app.domain

import kotlin.math.roundToInt

data class PaceBandRow(
    val mileLabel: String,
    val cumulativeMi: Double,
    val paceStr: String,
    val clockStr: String,
    val phase: String
)

data class FuelEntry(
    val clockLabel: String,
    val mileMarker: String,
    val instruction: String,
    val isPreRace: Boolean = false
)

data class RaceDayPlan(
    val vdot: Double,
    val projectedFinishStr: String,
    val avgPaceStr: String,
    val avgPaceSec: Double,
    val totalGels: Int,
    val onCourseGels: Int,
    val paceBand: List<PaceBandRow>,
    val fuelSchedule: List<FuelEntry>
)

object RaceDayEngine {

    const val HM_MILES = 13.1094

    val GEAR_CHECKLIST_ITEMS = listOf(
        "Race bib + safety pins / race belt",
        "Broken-in race shoes + running socks",
        "GPS watch & earbuds charged (100%)",
        "Race gels / chews packed + electrolytes",
        "Anti-chafe balm + bandages",
        "Weather-checked kit + throwaway warm layer",
        "Pre-race breakfast planned (2–3 hrs prior)",
        "ID, parking/transit pass & post-race bag"
    )

    fun buildRaceDayPlan(vdot: Double, negativeSplit: Boolean): RaceDayPlan {
        val paces = VdotEngine.pacesFromVDOT(vdot, capEasy = false)
        val avgPaceSec = paces.hm * 60.0
        val totalFinishSec = HM_MILES * avgPaceSec

        // Build 14 segments: Mi 1..13 (1.0 mi each) + final 0.1094 mi ("13.1")
        val kickOffset = 36.0 / 3.1094 // ~11.5778 s/mi so negative split is time-neutral
        val segments = mutableListOf<Triple<String, Double, Pair<Double, String>>>()
        for (mile in 1..13) {
            val (segPace, phase) = if (!negativeSplit) {
                avgPaceSec to "EVEN"
            } else {
                when (mile) {
                    in 1..3 -> (avgPaceSec + 12.0) to "CTRL"
                    in 4..10 -> avgPaceSec to "HMP"
                    else -> (avgPaceSec - kickOffset) to "KICK"
                }
            }
            segments.add(Triple("Mi $mile", 1.0, segPace to phase))
        }
        val finalPace = if (negativeSplit) avgPaceSec - kickOffset else avgPaceSec
        segments.add(Triple("13.1", 0.1094, finalPace to "FIN"))

        val rows = mutableListOf<PaceBandRow>()
        val checkpoints = mutableListOf<Pair<Double, Double>>() // (elapsedSec, cumulativeMi)
        checkpoints.add(0.0 to 0.0)

        var elapsed = 0.0
        var cumMi = 0.0
        for ((label, dist, paceAndPhase) in segments) {
            val (segPace, phase) = paceAndPhase
            elapsed += dist * segPace
            cumMi += dist
            checkpoints.add(elapsed to cumMi)
            rows.add(
                PaceBandRow(
                    mileLabel = label,
                    cumulativeMi = cumMi,
                    paceStr = VdotEngine.fmtPaceSec(segPace),
                    clockStr = VdotEngine.fmtHMSSeconds(elapsed.roundToInt()),
                    phase = phase
                )
            )
        }

        // 35-min gel & carb schedule
        val onCourseTimes = mutableListOf<Int>()
        var t = 35 * 60
        while (t < totalFinishSec.roundToInt()) {
            onCourseTimes.add(t)
            t += 35 * 60
        }

        val fuelEntries = mutableListOf<FuelEntry>()
        fuelEntries.add(
            FuelEntry(
                clockLabel = "-0:15",
                mileMarker = "Start",
                instruction = "Pre-race gel/chews (25g carbs) + electrolytes",
                isPreRace = true
            )
        )
        onCourseTimes.forEachIndexed { idx, sec ->
            val approxMi = interpolateMileAtTime(checkpoints, sec.toDouble())
            val isLast = idx == onCourseTimes.lastIndex
            val extra = if (isLast) " · optional caffeine" else ""
            fuelEntries.add(
                FuelEntry(
                    clockLabel = VdotEngine.fmtHMSSeconds(sec),
                    mileMarker = String.format("~Mi %.1f", approxMi),
                    instruction = "Gel #${idx + 1} (25–30g carbs) + water$extra",
                    isPreRace = false
                )
            )
        }

        return RaceDayPlan(
            vdot = vdot,
            projectedFinishStr = VdotEngine.fmtHMSSeconds(totalFinishSec.roundToInt()),
            avgPaceStr = VdotEngine.fmtPaceSec(avgPaceSec),
            avgPaceSec = avgPaceSec,
            totalGels = 1 + onCourseTimes.size,
            onCourseGels = onCourseTimes.size,
            paceBand = rows,
            fuelSchedule = fuelEntries
        )
    }

    private fun interpolateMileAtTime(
        checkpoints: List<Pair<Double, Double>>,
        targetSec: Double
    ): Double {
        for (i in 1 until checkpoints.size) {
            val (t0, m0) = checkpoints[i - 1]
            val (t1, m1) = checkpoints[i]
            if (targetSec <= t1) {
                val frac = if (t1 > t0) (targetSec - t0) / (t1 - t0) else 0.0
                return m0 + frac * (m1 - m0)
            }
        }
        return HM_MILES
    }
}
