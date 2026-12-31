package com.hybridtracker.app.domain

import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class VdotPaces(
    val e: Double,
    val hm: Double,
    val t: Double,
    val i: Double,
    val fl: Double,
    val pr1: Double,
    val pr2: Double,
    val pr3: Double
)

object VdotEngine {

    private val paceRangeRegex = Regex("""(\d{1,2}):(\d{2})[–-](\d{1,2}):(\d{2})/mi""")
    private val singlePaceRegex = Regex("""(^|[^–\-\d])(\d{1,2}):(\d{2})/mi""")
    private val rpeReplaceRegex = Regex("""\d{1,2}:\d{2}(?:[–-]\d{1,2}:\d{2})?/mi""")

    fun fmtPace(minPerMi: Double): String {
        val s = (minPerMi * 60.0).roundToInt()
        val m = s / 60
        val r = s % 60
        return "$m:${if (r < 10) "0" else ""}$r/mi"
    }

    fun fmtPaceSec(secPerMi: Double): String {
        val s = secPerMi.roundToInt()
        val m = s / 60
        val r = s % 60
        return "$m:${if (r < 10) "0" else ""}$r/mi"
    }

    fun fmtPaceRange(loMin: Double, hiMin: Double): String {
        val s1 = (loMin * 60.0).roundToInt()
        val m1 = s1 / 60
        val r1 = s1 % 60
        val s2 = (hiMin * 60.0).roundToInt()
        val m2 = s2 / 60
        val r2 = s2 % 60
        return "$m1:${if (r1 < 10) "0" else ""}$r1–$m2:${if (r2 < 10) "0" else ""}$r2/mi"
    }

    fun toMph(minPerMi: Double): String {
        val mph = 60.0 / minPerMi
        return String.format("%.1f mph", mph)
    }

    fun fmtHMS(min: Double): String {
        val tot = (min * 60.0).roundToInt()
        return fmtHMSSeconds(tot)
    }

    fun fmtHMSSeconds(totalSec: Int): String {
        val tot = max(0, totalSec)
        val h = tot / 3600
        val m = (tot % 3600) / 60
        val s = tot % 60
        val mStr = if (h > 0 && m < 10) "0$m" else "$m"
        val sStr = if (s < 10) "0$s" else "$s"
        return if (h > 0) "$h:$mStr:$sStr" else "$mStr:$sStr"
    }

    fun parseRunTimeMin(str: String?): Double? {
        val trimmed = str?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split(":").map { it.toDoubleOrNull() }
        if (parts.size < 2 || parts.size > 3 || parts.any { it == null }) return null
        val nums = parts.map { it!! }
        val min = if (nums.size == 3) {
            nums[0] * 60.0 + nums[1] + nums[2] / 60.0
        } else {
            nums[0] + nums[1] / 60.0
        }
        return if (min > 0.0) min else null
    }

    fun calcActualPaceStr(dist: String?, timeStr: String?, surf: String?): String {
        val d = dist?.toDoubleOrNull()
        val m = parseRunTimeMin(timeStr)
        if (d == null || d <= 0.0 || m == null) return "--"
        val pm = m / d
        if (pm < 3.0 || pm > 30.0) return "--"
        return if (surf == "Treadmill") {
            "${fmtPace(pm)} · ${toMph(pm)}"
        } else {
            fmtPace(pm)
        }
    }

    /**
     * Exact Daniels & Gilbert 5K VDOT formula matching power-cardio-trainer.web.app
     */
    fun calcVDOT(timeStr: String?): Double? {
        val t = parseRunTimeMin(timeStr) ?: return null
        if (t < 12.0 || t > 60.0) return null
        val v = 5000.0 / t
        val vo2 = -4.60 + 0.182258 * v + 0.000104 * v * v
        val pct = 0.8 + 0.1894393 * exp(-0.012778 * t) + 0.2989558 * exp(-0.1932605 * t)
        val raw = vo2 / pct
        return (raw * 10.0).roundToInt() / 10.0
    }

    /**
     * Exact training paces derived from VDOT and easy guardrail flag.
     */
    fun pacesFromVDOT(vdot: Double, capEasy: Boolean): VdotPaces {
        val diff = (vdot - 32.5) * 0.22
        val eRaw = max(8.5, 12.08 - diff)
        val e = if (capEasy) max(12.08, eRaw) else eRaw
        val hm = max(7.2, 11.42 - diff * 0.92)
        val t = max(6.8, 10.75 - diff * 0.88)
        val i = max(6.2, 9.85 - diff * 0.85)
        val fl = min(e, hm + 0.35)
        val pr1 = max(hm + 0.25, e - 0.17)
        val pr2 = max(hm, (pr1 + t) / 2.0)
        val pr3 = max(t, hm - 0.25)
        return VdotPaces(e = e, hm = hm, t = t, i = i, fl = fl, pr1 = pr1, pr2 = pr2, pr3 = pr3)
    }

    /**
     * Appends treadmill mph conversions next to min/mi targets when treadmill mode is active.
     */
    fun convPaceTxt(str: String, treadmill: Boolean): String {
        if (!treadmill) return str
        val r1 = paceRangeRegex.replace(str) { m ->
            val m1 = m.groupValues[1].toInt()
            val s1 = m.groupValues[2].toInt()
            val m2 = m.groupValues[3].toInt()
            val s2 = m.groupValues[4].toInt()
            val p1 = m1 + s1 / 60.0
            val p2 = m2 + s2 / 60.0
            val mphLo = String.format("%.1f", 60.0 / p2)
            val mphHi = String.format("%.1f", 60.0 / p1)
            "${m.groupValues[1]}:${m.groupValues[2]}–${m.groupValues[3]}:${m.groupValues[4]}/mi ($mphLo–$mphHi mph)"
        }
        return singlePaceRegex.replace(r1) { m ->
            val pre = m.groupValues[1]
            val mins = m.groupValues[2].toInt()
            val secs = m.groupValues[3].toInt()
            val pm = mins + secs / 60.0
            "$pre${m.groupValues[2]}:${m.groupValues[3]}/mi (${toMph(pm)})"
        }
    }

    /**
     * Replaces pace targets with RPE effort guidance when RPE mode is toggled ON.
     */
    fun toRpeText(str: String, tag: String = ""): String {
        val label = when (tag.uppercase()) {
            "WU", "CD", "EASY" -> "RPE 3–4 (Easy)"
            "BLK", "BLK 1", "STEP 1", "RUN", "START" -> "RPE 5 (Steady)"
            "BLK 2", "STEP 2", "HMP", "UNDER" -> "RPE 6 (Cruise)"
            "STEP 3", "TMP", "OVER", "PEAK", "KICK" -> "RPE 7–8 (Threshold)"
            "REP", "TT", "FINISH" -> "RPE 8–9 (Hard)"
            else -> "RPE feel"
        }
        return rpeReplaceRegex.replace(str, label)
    }
}
