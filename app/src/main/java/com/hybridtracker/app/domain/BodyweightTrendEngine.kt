package com.hybridtracker.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

data class WeightTrendPoint(
    val isoDate: String,
    val dayOffset: Long,
    val weightLbs: Double,
    val rolling7dAvg: Double
)

data class BodyweightTrendSummary(
    val points: List<WeightTrendPoint>,
    val latestWeight: Double?,
    val latest7dAvg: Double?,
    val blockChangeLbs: Double?,
    val spanDays: Long,
    val weeklyRateLbs: Double?,
    val statusBadge: String,
    val statusDetail: String,
    val isOnTarget: Boolean
)

object BodyweightTrendEngine {

    fun analyze(
        weightsMap: Map<String, String>,
        targetRatePerWeek: Double = -2.0
    ): BodyweightTrendSummary {
        val parsed = weightsMap.entries
            .mapNotNull { (iso, raw) ->
                val date = runCatching { LocalDate.parse(iso) }.getOrNull()
                val value = raw.trim().toDoubleOrNull()
                if (date != null && value != null && value > 0.0) date to value else null
            }
            .sortedBy { it.first }

        if (parsed.isEmpty()) {
            return BodyweightTrendSummary(
                points = emptyList(),
                latestWeight = null,
                latest7dAvg = null,
                blockChangeLbs = null,
                spanDays = 0,
                weeklyRateLbs = null,
                statusBadge = "LOG WEIGH-INS",
                statusDetail = "Log morning weigh-ins to track 7-day rolling trend",
                isOnTarget = false
            )
        }

        val firstDate = parsed.first().first
        val points = parsed.map { (date, weight) ->
            val windowStart = date.minusDays(6)
            val inWindow = parsed.filter { (d, _) -> !d.isBefore(windowStart) && !d.isAfter(date) }
            val avg = inWindow.map { it.second }.average()
            WeightTrendPoint(
                isoDate = date.toString(),
                dayOffset = ChronoUnit.DAYS.between(firstDate, date),
                weightLbs = weight,
                rolling7dAvg = avg
            )
        }

        val firstAvg = points.first().rolling7dAvg
        val lastAvg = points.last().rolling7dAvg
        val spanDays = points.last().dayOffset
        val blockChange = lastAvg - firstAvg

        if (spanDays <= 7L) {
            return BodyweightTrendSummary(
                points = points,
                latestWeight = parsed.last().second,
                latest7dAvg = lastAvg,
                blockChangeLbs = if (points.size >= 2) blockChange else null,
                spanDays = spanDays,
                weeklyRateLbs = null,
                statusBadge = "LOG 7D FOR RATE",
                statusDetail = "Need 7+ days (${parsed.size} logs · ${spanDays}d)",
                isOnTarget = false
            )
        }

        // Weekly rate: compare latest 7D rolling average vs 7 days prior (or scaled block change)
        val lastDate = parsed.last().first
        val priorCutoff = lastDate.minusDays(7)
        val priorPoint = points.lastOrNull {
            !LocalDate.parse(it.isoDate).isAfter(priorCutoff)
        }
        val weeklyRate = if (priorPoint != null) {
            val daysBetween = ChronoUnit.DAYS.between(
                LocalDate.parse(priorPoint.isoDate),
                lastDate
            ).coerceAtLeast(1L)
            (lastAvg - priorPoint.rolling7dAvg) * (7.0 / daysBetween.toDouble())
        } else {
            blockChange * (7.0 / spanDays.toDouble())
        }

        val diffFromTarget = abs(weeklyRate - targetRatePerWeek)
        val (badge, detail, onTarget) = when {
            diffFromTarget <= 0.4 -> Triple(
                "ON TARGET",
                "Right on ${String.format("%.1f", abs(targetRatePerWeek))} lb/wk goal",
                true
            )
            weeklyRate < targetRatePerWeek - 0.4 -> Triple(
                "FASTER THAN GOAL",
                "Watch recovery & fueling — losing faster than target",
                false
            )
            weeklyRate < 0.0 -> Triple(
                "STEADY LOSS",
                "Losing steadily (${String.format("%.1f", weeklyRate)} lbs/wk)",
                true
            )
            else -> Triple(
                "HOLDING / UP",
                "Trend flat or slightly up over last 7+ days",
                false
            )
        }

        return BodyweightTrendSummary(
            points = points,
            latestWeight = parsed.last().second,
            latest7dAvg = lastAvg,
            blockChangeLbs = blockChange,
            spanDays = spanDays,
            weeklyRateLbs = weeklyRate,
            statusBadge = badge,
            statusDetail = detail,
            isOnTarget = onTarget
        )
    }
}
