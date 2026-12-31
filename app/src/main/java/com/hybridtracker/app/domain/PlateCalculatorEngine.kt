package com.hybridtracker.app.domain

import kotlin.math.max
import kotlin.math.roundToInt

enum class PlateMode {
    PER_SIDE,
    SINGLE_PIN
}

data class PlateSpec(
    val weightKg: Double,
    val label: String,
    val bgHex: Long,
    val textHex: Long
)

data class PlateLoadResult(
    val targetKg: Double,
    val targetLbs: Double,
    val tareKg: Double,
    val loadablePerUnitKg: Double,
    val plates: List<PlateSpec>,
    val actualTotalKg: Double,
    val actualTotalLbs: Double,
    val diffLbs: Double
)

object PlateCalculatorEngine {

    const val LBS_PER_KG = 2.20462

    val AVAILABLE_PLATES = listOf(
        PlateSpec(25.0, "25", 0xFFEF4444, 0xFFFFFFFF),
        PlateSpec(20.0, "20", 0xFF3B82F6, 0xFFFFFFFF),
        PlateSpec(15.0, "15", 0xFFEAB308, 0xFF0F172A),
        PlateSpec(10.0, "10", 0xFF22C55E, 0xFF0F172A),
        PlateSpec(5.0, "5", 0xFFE2E8F0, 0xFF0F172A),
        PlateSpec(2.5, "2.5", 0xFF475569, 0xFFFFFFFF),
        PlateSpec(1.25, "1.25", 0xFF94A3B8, 0xFF0F172A)
    )

    val TARE_OPTIONS = listOf(
        20.0 to "20kg Bar",
        25.0 to "25kg Spec",
        15.0 to "15kg Bar",
        0.0 to "0kg Pin"
    )

    fun lbsToKg(lbs: Double): Double = ((lbs / LBS_PER_KG) * 10.0).roundToInt() / 10.0

    fun kgToLbs(kg: Double): Double = ((kg * LBS_PER_KG) * 10.0).roundToInt() / 10.0

    fun calculate(
        targetKg: Double,
        barKg: Double,
        mode: PlateMode,
        useCollars: Boolean
    ): PlateLoadResult {
        val collarKg = if (mode == PlateMode.PER_SIDE && useCollars) 5.0 else 0.0
        val tare = barKg + collarKg
        val rawUnit = when (mode) {
            PlateMode.PER_SIDE -> max(0.0, (targetKg - tare) / 2.0)
            PlateMode.SINGLE_PIN -> max(0.0, targetKg - tare)
        }
        // Round to nearest 1.25 kg increment
        val roundedUnit = (rawUnit / 1.25).roundToInt() * 1.25

        // Greedy plate decomposition
        val plates = mutableListOf<PlateSpec>()
        var rem = (roundedUnit * 100.0).roundToInt()
        for (plate in AVAILABLE_PLATES) {
            val pVal = (plate.weightKg * 100.0).roundToInt()
            while (rem >= pVal) {
                plates.add(plate)
                rem -= pVal
            }
        }

        val loadedUnit = plates.sumOf { it.weightKg }
        val actualKg = tare + if (mode == PlateMode.PER_SIDE) loadedUnit * 2.0 else loadedUnit
        val targetLbs = targetKg * LBS_PER_KG
        val actualLbs = actualKg * LBS_PER_KG
        val diffLbs = actualLbs - targetLbs

        return PlateLoadResult(
            targetKg = targetKg,
            targetLbs = targetLbs,
            tareKg = tare,
            loadablePerUnitKg = loadedUnit,
            plates = plates,
            actualTotalKg = actualKg,
            actualTotalLbs = actualLbs,
            diffLbs = diffLbs
        )
    }

    /**
     * Exact -15% back-off load rounded to nearest 5 lbs, then decomposed into kg plates.
     */
    fun calculateBackOff(
        targetLbs: Double,
        barKg: Double,
        mode: PlateMode,
        useCollars: Boolean
    ): PlateLoadResult {
        val boLbs = ((targetLbs * 0.85) / 5.0).roundToInt() * 5.0
        val boKg = boLbs / LBS_PER_KG
        return calculate(boKg, barKg, mode, useCollars)
    }
}
