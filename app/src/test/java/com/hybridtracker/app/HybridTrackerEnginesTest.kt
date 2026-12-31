package com.hybridtracker.app

import com.hybridtracker.app.data.JsonStateCodec
import com.hybridtracker.app.domain.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class HybridTrackerEnginesTest {

    @Test
    fun vdotAndPacesMatchWebAppFormulas() {
        val vdot3030 = VdotEngine.calcVDOT("30:30")
        assertNotNull(vdot3030)
        assertTrue("Expected VDOT around 30.2, got $vdot3030", vdot3030!! in 29.5..31.5)

        val pacesBase = VdotEngine.pacesFromVDOT(32.5, capEasy = true)
        assertEquals("12:05/mi", VdotEngine.fmtPace(pacesBase.e))
        assertEquals("11:25/mi", VdotEngine.fmtPace(pacesBase.hm))
        assertEquals("10:45/mi", VdotEngine.fmtPace(pacesBase.t))

        // Treadmill mph conversion
        val tmStr = VdotEngine.convPaceTxt("1.0mi at 11:30/mi", treadmill = true)
        assertTrue(tmStr.contains("5.2 mph"))

        // Guardrail keeps easy pace >= 12:05/mi even at higher VDOT
        val capped = VdotEngine.pacesFromVDOT(40.0, capEasy = true)
        assertEquals("12:05/mi", VdotEngine.fmtPace(capped.e))
        val uncapped = VdotEngine.pacesFromVDOT(40.0, capEasy = false)
        assertTrue(uncapped.e < 11.0)
    }

    @Test
    fun kgPlateCalculatorPerSideCollarsSinglePinAndBackOff() {
        // 100 kg on 20 kg bar per side -> 40 kg/side -> 25 + 15 kg
        val res = PlateCalculatorEngine.calculate(100.0, 20.0, PlateMode.PER_SIDE, useCollars = false)
        assertEquals(listOf(25.0, 15.0), res.plates.map { it.weightKg })
        assertEquals(100.0, res.actualTotalKg, 0.01)

        // With 2.5kg collars (+5kg total tare -> 37.5kg/side -> 25 + 10 + 2.5)
        val withCollars = PlateCalculatorEngine.calculate(100.0, 20.0, PlateMode.PER_SIDE, useCollars = true)
        assertEquals(listOf(25.0, 10.0, 2.5), withCollars.plates.map { it.weightKg })
        assertEquals(100.0, withCollars.actualTotalKg, 0.01)

        // Single pin 0kg tare: 32.5 kg -> 25 + 5 + 2.5
        val pin = PlateCalculatorEngine.calculate(32.5, 0.0, PlateMode.SINGLE_PIN, useCollars = true)
        assertEquals(listOf(25.0, 5.0, 2.5), pin.plates.map { it.weightKg })

        // -15% back-off from 200 lbs -> 170 lbs
        val bo = PlateCalculatorEngine.calculateBackOff(200.0, 20.0, PlateMode.PER_SIDE, useCollars = false)
        assertEquals(170.0, bo.targetLbs, 0.1)
    }

    @Test
    fun raceDayPaceBandIsTimeNeutralAndFuelScheduleMatches() {
        val neg = RaceDayEngine.buildRaceDayPlan(32.5, negativeSplit = true)
        val even = RaceDayEngine.buildRaceDayPlan(32.5, negativeSplit = false)

        assertEquals("2:29:43", neg.projectedFinishStr)
        assertEquals("11:25/mi", neg.avgPaceStr)
        assertEquals(even.paceBand.last().clockStr, neg.paceBand.last().clockStr)
        assertEquals(14, neg.paceBand.size)
        assertEquals("CTRL", neg.paceBand[0].phase)
        assertEquals("HMP", neg.paceBand[3].phase)
        assertEquals("KICK", neg.paceBand[10].phase)
        assertEquals("FIN", neg.paceBand[13].phase)

        // 35m fuel plan at 2:29:43 -> 1 pre-race + 4 on course (35m, 1:10, 1:45, 2:20)
        assertEquals(5, neg.totalGels)
        assertEquals("-0:15", neg.fuelSchedule.first().clockLabel)
        assertTrue(neg.fuelSchedule.last().instruction.contains("caffeine"))
        assertEquals(8, RaceDayEngine.GEAR_CHECKLIST_ITEMS.size)
    }

    @Test
    fun bodyweightTrendCalculates7DayRollingAverageAndWeeklyRate() {
        val weights = mapOf(
            "2026-12-14" to "200.0",
            "2026-12-15" to "199.6",
            "2026-12-16" to "199.4",
            "2026-12-17" to "199.0",
            "2026-12-18" to "198.6",
            "2026-12-19" to "198.2",
            "2026-12-20" to "198.0",
            "2026-12-21" to "197.8",
            "2026-12-22" to "197.5",
            "2026-12-23" to "197.2",
            "2026-12-24" to "197.0",
            "2026-12-25" to "196.6",
            "2026-12-26" to "196.2",
            "2026-12-27" to "196.0"
        )
        val summary = BodyweightTrendEngine.analyze(weights, -2.0)
        assertEquals(14, summary.points.size)
        assertEquals(199.0, summary.points[6].rolling7dAvg, 0.05)
        assertEquals(196.9, summary.latest7dAvg!!, 0.05)
        assertEquals(-3.1, summary.blockChangeLbs!!, 0.1)
        assertNotNull(summary.weeklyRateLbs)
        assertTrue(abs(summary.weeklyRateLbs!! - (-2.1)) < 0.25)
        assertTrue(summary.isOnTarget)
    }

    @Test
    fun defaultPlanHas14Weeks41RunsAndWebJsonCompatibility() {
        val plan = DefaultPlanBuilder.buildDefault14WeekPlan(32.5, true, false)
        assertEquals(14, plan.size)
        val totalRuns = plan.sumOf { wk -> wk.days.values.count { it.run != null } }
        assertEquals(41, totalRuns)
        assertTrue(plan[7].days[0]?.run?.hasTT == true)
        assertTrue(plan[13].days[5]?.run?.isRaceDay == true)
        assertTrue(plan[5].days[1]?.lift?.mob == true) // W6 mobility

        // Custom regimen builder
        val custom = DefaultPlanBuilder.createCustomRegimen(
            name = "Summer 10K",
            raceName = "10K",
            templateType = "TEN_K_HYBRID",
            startDateIso = "2027-04-05",
            totalWeeks = 8,
            baseVdot = 38.0,
            targetLossPerWeek = -1.0
        )
        assertEquals(8, custom.customWeeks.size)

        // Web JSON import compatibility
        val webBackup = """
            {
              "theme": "light",
              "wk": 3,
              "di": 1,
              "weights": { "2026-12-14": "195.4" },
              "tt": { "on": true, "time": "28:15", "vdot": 33.4, "cap": true },
              "shoes": [{ "id": "sh_1", "name": "Superblast 2", "baseMi": 12.5, "mi": 12.5, "max": 400 }],
              "logs": {
                "2026-12-14": {
                  "runDone": true,
                  "actDist": "3.1",
                  "actTime": "35:00",
                  "actFeel": ["Strong"],
                  "sets": { "ua1_0": { "lbs": "185", "reps": "8", "done": true } }
                }
              }
            }
        """.trimIndent()
        val decoded = JsonStateCodec.decodeState(webBackup)
        assertEquals("light", decoded.theme)
        assertEquals(3, decoded.wk)
        assertEquals("195.4", decoded.weights["2026-12-14"])
        assertEquals("Superblast 2", decoded.shoes.first().name)
        assertEquals(true, decoded.logs["2026-12-14"]?.runDone)
        assertEquals("185", decoded.logs["2026-12-14"]?.sets?.get("ua1_0")?.lbs)
    }
}
