package com.hybridtracker.app.domain

import com.hybridtracker.app.model.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object DefaultPlanBuilder {

    val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    val SWAP_GROUP_LABELS = listOf(
        "hPush" to "Chest / Horizontal Push",
        "hPull" to "Mid-Back / Horizontal Pull",
        "vPush" to "Shoulders / Vertical Push",
        "vPull" to "Lats / Vertical Pull",
        "sideDelt" to "Side Delts",
        "rearDelt" to "Rear Delts / Upper Back",
        "biceps" to "Biceps",
        "triceps" to "Triceps",
        "quad" to "Quads (Belt / Press / Hack)",
        "quadIso" to "Quad Isolation",
        "ham" to "Hamstrings (Curl)",
        "gluteHam" to "Glutes / Low-Back-Safe Hinge"
    )

    val SWAPS: Map<String, List<String>> = mapOf(
        "hPush" to listOf("Barbell Bench Press", "Dumbbell Incline Press", "Cable Chest Press", "Machine Chest Press", "Cable Chest Fly", "Weighted Dips"),
        "hPull" to listOf("Seated Cable Row", "Chest-Supported Row", "Wide-Grip Seated Cable Row", "1-Arm Dumbbell Row", "Seal Row"),
        "vPush" to listOf("Seated Overhead Press", "Dumbbell Shoulder Press", "Arnold Press", "Incline DB Press"),
        "vPull" to listOf("Lat Pulldown", "Lat Pulldown (Close/Neutral)", "Weighted Pull-Ups", "Single-Arm Cable Pulldown", "Straight-Arm Cable Pulldown"),
        "sideDelt" to listOf("Cable Lateral Raise", "Dumbbell Lateral Raise", "Leaning Cable Lateral Raise", "Upright Cable Row"),
        "rearDelt" to listOf("Cable Face Pull", "Reverse Cable Fly", "Rear Delt DB Fly", "Chest-Supported Rear Delt Row"),
        "biceps" to listOf("Cable Curl", "Incline DB Curl", "Bayesian Cable Curl", "EZ-Bar Curl", "Cable Hammer Curl"),
        "triceps" to listOf("Cable Triceps Pushdown", "Overhead Cable Triceps Extension", "Rope Triceps Pushdown", "Single-Arm Cable Extension", "EZ-Bar Skullcrusher"),
        "quad" to listOf("Belt Squat", "Leg Press", "Hack Squat", "Bulgarian Split Squat"),
        "quadIso" to listOf("Leg Extension Machine", "Hack Squat", "High-Rep Leg Press", "Spanish Squat"),
        "ham" to listOf("Seated Leg Curl Machine", "Lying Leg Curl", "Cable Leg Curl", "Nordic Hamstring Curl"),
        "gluteHam" to listOf("Cable Pull-Through", "Long-Lever Hamstring Bridge", "Hip Thrust", "45° Back Extension (Glute/Ham)")
    )

    fun addDaysIso(iso: String, n: Int): String =
        runCatching { LocalDate.parse(iso).plusDays(n.toLong()).toString() }.getOrDefault(iso)

    fun fmtShortDate(iso: String): String =
        runCatching {
            LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
        }.getOrDefault(iso)

    fun getDefaultRegimen(): TrainingRegimen = TrainingRegimen(
        id = "default_hm_14w",
        name = "14-Week Half Marathon & Hypertrophy",
        raceName = "HALF MARATHON",
        startDateIso = "2026-12-14",
        raceDateIso = "2027-03-20",
        totalWeeks = 14,
        isBuiltInDefault = true,
        templateType = "HALF_MARATHON_HYBRID",
        baseVdot = 32.5,
        targetWeightLossPerWeek = -2.0
    )

    fun getUpperA(w: Int): LiftSession {
        val lb = w in 6..12
        if (w == 14) {
            return LiftSession(
                title = "Light Upper Flush",
                ban = "Race Week • 2 Crisp Sets @ RPE 6 • Zero Soreness",
                ex = listOf(
                    ExerciseSpec("ua1", "Machine Chest Press", "Chest Flush", 2, "10", "6", 90, false, "hPush"),
                    ExerciseSpec("ua2", "Seated Cable Row", "Back Flush", 2, "10", "6", 90, false, "hPull"),
                    ExerciseSpec("ua3", "Cable Lateral Raise", "Delts Flush", 2, "12", "6", 60, false, "sideDelt"),
                    ExerciseSpec("ua4", "Cable Curl", "Biceps Flush", 2, "12", "6", 60, false, "biceps"),
                    ExerciseSpec("ua5", "Cable Triceps Pushdown", "Triceps Flush", 2, "12", "6", 60, false, "triceps")
                )
            )
        }
        return LiftSession(
            title = "Upper A — Chest, Back, Delts & Arms",
            ban = if (lb) "Peak Block • Low-Back Safe Cables • Full Biceps + Triceps"
            else "Hypertrophy Upper A • Top Set + -15% Back-Offs • Full Arms",
            ex = listOf(
                ExerciseSpec("ua1", if (lb) "Dumbbell Incline Press" else "Barbell Bench Press", "Chest (1 Top + 2 -15%)", 3, "6-8", "8", 150, true, "hPush"),
                ExerciseSpec("ua2", "Seated Cable Row", "Mid-Back (Low-Back Safe)", 3, "8-10", "8", 120, false, "hPull"),
                ExerciseSpec("ua3", "Seated Overhead Press", "Front & Side Delts", 3, "8-10", "7-8", 120, false, "vPush"),
                ExerciseSpec("ua4", "Lat Pulldown", "Lats / Vertical Pull", 3, "10-12", "8", 90, false, "vPull"),
                ExerciseSpec("ua5", "Cable Curl", "Biceps Isolation", 3, "10-12", "8", 60, false, "biceps"),
                ExerciseSpec("ua6", "Cable Triceps Pushdown", "Triceps Isolation", 3, "10-12", "8", 60, false, "triceps")
            )
        )
    }

    fun getUpperB(w: Int): LiftSession {
        val lb = w in 6..12
        return LiftSession(
            title = "Upper B — Hypertrophy & Cable Arms",
            ban = if (lb) "Peak Block • Low-Back Safe Pulls • Rear Delts + Full Arms"
            else "Hypertrophy Upper B • Chest, Lats, Side/Rear Delts, Bi + Tri",
            ex = listOf(
                ExerciseSpec("ub1", "Dumbbell Incline Press", "Upper Chest (1 Top + 2 -15%)", 3, "8-10", "8", 120, true, "hPush"),
                ExerciseSpec("ub2", "Lat Pulldown (Close/Neutral)", "Lats / Vertical Pull", 3, "8-10", "8", 120, false, "vPull"),
                ExerciseSpec("ub3", "Chest-Supported Row", "Upper Back (Zero Low-Back)", 3, "10-12", "8", 90, false, "hPull"),
                ExerciseSpec("ub4", "Cable Lateral Raise", "Side Delts", 3, "12-15", "8", 60, false, "sideDelt"),
                ExerciseSpec("ub5", "Cable Face Pull", "Rear Delts / Shoulder Prehab", 3, "12-15", "7-8", 60, false, "rearDelt"),
                ExerciseSpec("ub6", "Incline DB Curl", "Biceps (Stretched)", 3, "10-12", "8", 60, false, "biceps"),
                ExerciseSpec("ub7", "Overhead Cable Triceps Extension", "Triceps (Long Head)", 3, "10-12", "8", 60, false, "triceps")
            )
        )
    }

    fun getLower(w: Int): LiftSession {
        if (w in listOf(6, 7, 8, 10, 12)) {
            return LiftSession(
                mob = true,
                title = "15-Min Hip & Ankle Mobility",
                ban = "High-Mileage / Race-Specific Week • Skip Heavy Lower",
                items = listOf(
                    "90/90 Hip Switches — 2×60s",
                    "Couch Stretch (Quad/Hip Flexor) — 2×45s/side",
                    "Knee-to-Wall Ankle Dorsiflexion — 2×15/side",
                    "Glute Bridge Isometric Hold — 2×45s",
                    "Pigeon Pose / Hip Opener — 2×45s/side"
                )
            )
        }
        if (w == 13) {
            return LiftSession(
                optFlush = true,
                title = "Optional Light Lower Flush",
                ban = "Taper Week 1 • Only if Sleep & Joints ≥ 4/5 • Zero Spinal Load",
                ex = listOf(
                    ExerciseSpec("bsq", "Belt Squat", "Light Flush Quad", 2, "8", "6", 90, false, "quad"),
                    ExerciseSpec("scurl", "Seated Leg Curl Machine", "Light Flush Hamstring", 2, "10", "6", 75, false, "ham")
                )
            )
        }
        if (w == 9) {
            return LiftSession(
                title = "Light Lower Maintenance",
                ban = "2 Sets @ RPE 6–7 • Zero Spinal Load • Zero Calves",
                ex = listOf(
                    ExerciseSpec("bsq", "Belt Squat", "Maintenance Quad", 2, "8", "6-7", 120, false, "quad"),
                    ExerciseSpec("lext", "Leg Extension Machine", "Maintenance Quad Iso", 2, "12", "6-7", 75, false, "quadIso"),
                    ExerciseSpec("scurl", "Seated Leg Curl Machine", "Maintenance Hamstring", 2, "10", "6-7", 90, false, "ham"),
                    ExerciseSpec("cpt", "Cable Pull-Through", "Glutes & Hams (Zero Low-Back)", 2, "12", "6-7", 75, false, "gluteHam")
                )
            )
        }
        if (w == 11) {
            return LiftSession(
                title = "Moderate Lower Returns",
                ban = "Absorption Deload • 3 Sets @ RPE 7 • Zero Spinal Load",
                ex = listOf(
                    ExerciseSpec("bsq", "Belt Squat", "Primary Quad (RPE 7)", 3, "8-10", "7", 120, false, "quad"),
                    ExerciseSpec("lext", "Leg Extension Machine", "Quad Isolation", 3, "12-15", "7", 75, false, "quadIso"),
                    ExerciseSpec("scurl", "Seated Leg Curl Machine", "Hamstrings (No RDL)", 3, "10-12", "7", 90, false, "ham"),
                    ExerciseSpec("cpt", "Cable Pull-Through", "Glutes & Hams (Low-Back Safe)", 2, "12-15", "7", 75, false, "gluteHam")
                )
            )
        }
        return LiftSession(
            title = "Lower Body Hypertrophy (1×/Wk)",
            ban = "Tue Placement = 48h Before Thu LR • Belt/Press/Hack Only • Zero Calves",
            ex = listOf(
                ExerciseSpec("bsq", "Belt Squat", "Primary Quad (1 Top + 2 -15%)", 3, "8-10", "7", 120, true, "quad"),
                ExerciseSpec("lext", "Leg Extension Machine", "Quad Isolation", 3, "12-15", "7", 75, false, "quadIso"),
                ExerciseSpec("scurl", "Seated Leg Curl Machine", "Hamstrings (No Barbell RDL)", 3, "10-12", "7", 90, false, "ham"),
                ExerciseSpec("cpt", "Cable Pull-Through", "Glutes & Hams (Zero Spinal Load)", 3, "12-15", "7", 75, false, "gluteHam")
            )
        )
    }

    /**
     * Builds the active regimen's week list (either flagship 14-week Hybrid Tracker plan
     * or any user-created custom regimen).
     */
    fun buildPlanForRegimen(
        regimen: TrainingRegimen,
        vdot: Double,
        capEasy: Boolean,
        isEarned: Boolean
    ): List<PlanWeek> {
        if (!regimen.isBuiltInDefault && regimen.customWeeks.isNotEmpty()) {
            return regimen.customWeeks
        }
        return buildDefault14WeekPlan(vdot, capEasy, isEarned)
    }

    /**
     * Flagship 14-Week Half Marathon & Hypertrophy plan (215.7 mi across 41 runs,
     * Dec 14, 2026 – Sat Mar 20, 2027) matching power-cardio-trainer.web.app.
     */
    fun buildDefault14WeekPlan(vdot: Double, capEasy: Boolean, isEarned: Boolean): List<PlanWeek> {
        val pz = VdotEngine.pacesFromVDOT(vdot, capEasy)
        val eP = VdotEngine.fmtPace(pz.e)
        val hmP = VdotEngine.fmtPace(pz.hm)
        val tP = VdotEngine.fmtPace(pz.t)
        val tRange = VdotEngine.fmtPaceRange(max(6.5, pz.t - 0.30), pz.t + 0.30)
        val flP = VdotEngine.fmtPace(pz.fl)
        val pr1 = VdotEngine.fmtPace(pz.pr1)
        val pr2 = VdotEngine.fmtPace(pz.pr2)
        val pr3 = VdotEngine.fmtPace(pz.pr3)
        val tagV = if (isEarned) "VDOT ${String.format(Locale.US, "%.1f", vdot)}" else "BASELINE · PENDING W8 5K TT"

        return listOf(
            // W1: 11.0 mi
            PlanWeek(
                w = 1, start = "2026-12-14", phase = "Base", mi = 11.0,
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "SPEED", "#22c55e", "Fartlek", 3.0, "35m–40m", "10:30/mi peak",
                            "Gentle speed play to wake up neuromuscular turnover.",
                            listOf(
                                RunSplit("1.0mi Warm-Up", "0:00–12:05 • Easy conv <=12:05/mi", "WU"),
                                RunSplit("6×1m Fast / 1m Easy", "12:05–24:05 • Crisp 10:30–10:45/mi", "REP"),
                                RunSplit("0.75mi Cool Down", "24:05–34:00 • Relaxed jog", "CD")
                            ),
                            listOf(35, 70, 40, 70, 40, 35)
                        ),
                        lift = getUpperA(1)
                    ),
                    1 to DayPlan(lift = getLower(1)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "4.5mi Conv. Long Run", 4.5, "54m–60m", "<=12:05/mi",
                            "Pure aerobic base building. Keep breathing conversational.",
                            listOf(RunSplit("4.5mi Conversational", "0:00–54:20 • Steady <=12:05/mi", "RUN")),
                            listOf(45, 45, 45, 45, 45)
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "3.5mi Easy Run", 3.5, "42m–46m", "<=12:05/mi",
                            "Recovery flush before the weekend.",
                            listOf(RunSplit("3.5mi Easy", "0:00–42:15 • Strict <=12:05/mi", "EASY")),
                            listOf(35, 35, 35, 35)
                        ),
                        lift = getUpperB(1)
                    )
                )
            ),
            // W2: 12.25 mi (12.3)
            PlanWeek(
                w = 2, start = "2026-12-21", phase = "Build", mi = 12.25,
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "HILLS", "#22c55e", "Hill Repeats", 3.5, "40m–45m", "Hard RPE 8 uphill",
                            "Build climbing power and running economy with short uphill surges.",
                            listOf(
                                RunSplit("Warm-Up 0.75mi + 0.25mi jog to hill", "0:00–12:15 • Easy <=12:05/mi to base of hill", "WU"),
                                RunSplit("Repeat ×8: 45s hard uphill @ 5.0% incline", "12:15–34:15 • + 30s walk + ~90s easy jog down", "REP"),
                                RunSplit("Cool Down 0.75mi", "34:15–43:45 • Easy flush <=12:05/mi", "CD")
                            ),
                            listOf(35, 85, 35, 85, 35, 85, 30)
                        ),
                        lift = getUpperA(2)
                    ),
                    1 to DayPlan(lift = getLower(2)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "5mi Progressive Long Run", 5.0, "55m–1h10m", "11:35/mi peak",
                            "Start relaxed and gently wind the pace down each mile without forcing effort, then finish with an easy cool-down mile.",
                            listOf(
                                RunSplit("1.0mi conv <=12:05/mi", "0:00–12:05 • Settle in relaxed; keep breathing smooth", "RUN"),
                                RunSplit("1.0mi at 12:00/mi", "12:05–24:05 • Lock into steady aerobic rhythm", "RUN"),
                                RunSplit("1.0mi at 11:45/mi", "24:05–35:50 • Slight cadence lift; stay tall and controlled", "RUN"),
                                RunSplit("1.0mi at 11:35/mi", "35:50–47:25 • Crisp peak mile; stay relaxed through shoulders", "PEAK"),
                                RunSplit("1.0mi conv <=12:05/mi", "47:25–59:30+ • Easy cool-down mile; bring HR back down", "CD")
                            ),
                            listOf(40, 52, 68, 85, 40)
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "3.75mi Easy Run", 3.75, "45m–50m", "<=12:05/mi",
                            "Strict aerobic recovery. Keep heart rate low and legs fresh for Upper B.",
                            listOf(RunSplit("3.75mi Easy <=12:05/mi", "0:00–45:19 to 48:45 • Strict <=12:05/mi ceiling", "EASY")),
                            listOf(35, 35, 35, 35)
                        ),
                        lift = getUpperB(2)
                    )
                )
            ),
            // W3: 14.75 mi (14.8)
            PlanWeek(
                w = 3, start = "2026-12-28", phase = "Build", mi = 14.75,
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "TEMPO", "#22c55e", "Progression Run", 4.0, "45m–50m", "10:35/mi peak",
                            "Runna W3 Progression: step down cleanly through each block without surging early, take 90s walking rest, then cool down easy.",
                            listOf(
                                RunSplit("0.75mi Warm-Up <=12:05/mi", "0:00–09:05 • Conversational warm-up", "WU"),
                                RunSplit("0.5mi at 11:40/mi", "09:05–14:55 • Controlled rhythm lift", "STEP 1"),
                                RunSplit("1.0mi at 11:10/mi", "14:55–26:05 • Settle into strong aerobic cruise", "STEP 2"),
                                RunSplit("0.5mi at 10:50/mi", "26:05–31:30 • Threshold touch; stay relaxed", "STEP 3"),
                                RunSplit("0.5mi at 10:35/mi + 90s walk rest", "31:30–38:15 • Crisp finish, then 90s walk", "PEAK"),
                                RunSplit("0.75mi Cool Down <=12:05/mi", "38:15–47:20 • Easy flush", "CD")
                            ),
                            listOf(35, 55, 70, 82, 92, 35)
                        ),
                        lift = getUpperA(3)
                    ),
                    1 to DayPlan(lift = getLower(3)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "7.5mi Hilly Progressive LR", 7.5, "1h24m–1h36m", "11:30/mi peak",
                            "Runna W3 7.5mi Hilly Progressive: 1.5mi blocks stepping down gently, finishing with a 1.5mi easy cool-down.",
                            listOf(
                                RunSplit("1.5mi Warm-Up <=12:05/mi", "0:00–18:05 • Relaxed conversational start", "WU"),
                                RunSplit("1.5mi at 11:55/mi", "18:05–35:55 • Smooth steady rhythm", "BLK 1"),
                                RunSplit("1.5mi at 11:40/mi", "35:55–53:25 • Controlled lift over rolling terrain", "BLK 2"),
                                RunSplit("1.5mi at 11:30/mi", "53:25–1:10:40 • Strongest block; stay tall on hills", "PEAK"),
                                RunSplit("1.5mi Cool Down <=12:05/mi", "1:10:40–1:28:45 • Easy conversational finish", "CD")
                            ),
                            listOf(40, 52, 68, 84, 38)
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "3.25mi Easy Run", 3.25, "39m–44m", "<=12:05/mi",
                            "Runna W3 Easy Run. Keep strictly conversational to absorb W3 progression.",
                            listOf(RunSplit("3.25mi Easy <=12:05/mi", "0:00–39:15 • Conversational aerobic flush", "EASY")),
                            listOf(35, 35, 35, 35)
                        ),
                        lift = getUpperB(3)
                    )
                )
            ),
            // W4: 10.0 mi Deload
            PlanWeek(
                w = 4, start = "2027-01-04", phase = "Deload", mi = 10.0, tag = "DELOAD",
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "TEMPO", "#22c55e", "Over & Unders 1km", 2.5, "28m–34m", "10:35/mi peak",
                            "Runna W4 Deload Quality: crisp 1km under/over threshold effort with walking recovery and low total volume.",
                            listOf(
                                RunSplit("0.65mi Warm-Up <=12:05/mi", "0:00–07:50 • Easy warm-up (<=12:05 guardrail)", "WU"),
                                RunSplit("0.62mi (1km) at 11:05/mi", "07:50–14:40 • Steady under-threshold control", "UNDER"),
                                RunSplit("0.62mi (1km) at 10:35/mi + 90s walk", "14:40–22:45 • Crisp over-threshold, then walk rest", "OVER"),
                                RunSplit("0.61mi Cool Down <=12:05/mi", "22:45–30:10 • Easy flush", "CD")
                            ),
                            listOf(35, 70, 88, 35)
                        ),
                        lift = getUpperA(4)
                    ),
                    1 to DayPlan(lift = getLower(4)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "5mi Conv. Long Run", 5.0, "58m–1h05m", "<=12:05/mi",
                            "Runna W4 Deload Long Run. Purely conversational recovery volume.",
                            listOf(RunSplit("5.0mi Conversational <=12:05/mi", "0:00–1:00:25 • Relaxed aerobic cruise", "RUN")),
                            listOf(40, 40, 40, 40)
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "2.5mi Easy Run", 2.5, "30m–34m", "<=12:05/mi",
                            "Runna W4 Easy Run. Keep legs fresh heading into W5.",
                            listOf(RunSplit("2.5mi Easy <=12:05/mi", "0:00–30:12 • Strict conversational pace", "EASY")),
                            listOf(35, 35, 35)
                        ),
                        lift = getUpperB(4)
                    )
                )
            ),
            // W5: 16.45 mi (16.5)
            PlanWeek(
                w = 5, start = "2027-01-11", phase = "Build", mi = 16.45,
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "INTERVALS", "#22c55e", "1km Repeats", 3.2, "38m–45m", "10:15/mi (9:55–10:35)",
                            "Runna W5 1km Repeats: 3×0.62mi with full 90s recoveries. Stay smooth on rep 1 so rep 3 stays strong.",
                            listOf(
                                RunSplit("0.75mi Warm-Up <=12:05/mi + 90s rest", "0:00–10:35 • Easy warm-up + 90s walk/stand", "WU"),
                                RunSplit("Repeat ×3: 0.62mi @ 10:15/mi (9:55–10:35/mi)", "10:35–34:10 • + 90s walking rest after each rep", "REP"),
                                RunSplit("0.6mi Cool Down <=12:05/mi", "34:10–41:25 • Easy jog home", "CD")
                            ),
                            listOf(35, 90, 30, 90, 30, 90, 35)
                        ),
                        lift = getUpperA(5)
                    ),
                    1 to DayPlan(lift = getLower(5)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "10mi Hilly Conv. LR", 10.0, "1h55m–2h06m", "<=12:05/mi",
                            "Runna W5 10mi Hilly Conversational Long Run. Keep effort easy on climbs and practice fueling every 35m.",
                            listOf(RunSplit("10.0mi Hilly Conversational <=12:05/mi", "0:00–2:00:50 • Purely aerobic over rolling hills", "RUN")),
                            listOf(45, 58, 48, 60, 45)
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "3.25mi Easy Run", 3.25, "39m–44m", "<=12:05/mi",
                            "Runna W5 3.25mi Easy Run (capped at <=12:05/mi hybrid guardrail).",
                            listOf(RunSplit("3.25mi Easy <=12:05/mi", "0:00–39:15 • Conversational aerobic miles", "EASY")),
                            listOf(35, 35, 35, 35)
                        ),
                        lift = getUpperB(5)
                    )
                )
            ),
            // W6: 19.2 mi (19.3 label)
            PlanWeek(
                w = 6, start = "2027-01-18", phase = "Build", mi = 19.2,
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "TEMPO", "#22c55e", "Over & Unders Miles", 3.2, "38m–44m", "10:30/mi peak",
                            "Runna W6 Over & Unders Miles: full 1-mile under-threshold into 1-mile over-threshold, then 90s walking rest.",
                            listOf(
                                RunSplit("0.6mi Warm-Up <=12:05/mi", "0:00–07:15 • Easy warm-up (<=12:05 guardrail)", "WU"),
                                RunSplit("1.0mi at 11:10/mi", "07:15–18:25 • Controlled steady tempo mile", "UNDER"),
                                RunSplit("1.0mi at 10:30/mi + 90s walk rest", "18:25–30:25 • Strong over-threshold mile + 90s walk", "OVER"),
                                RunSplit("0.6mi Cool Down <=12:05/mi", "30:25–37:40 • Easy flush", "CD")
                            ),
                            listOf(35, 72, 90, 35)
                        ),
                        lift = getUpperA(6)
                    ),
                    1 to DayPlan(lift = getLower(6)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "12mi Block Long Run", 12.0, "2h12m–2h26m", "11:20/mi block",
                            "Runna W6 12mi Block Long Run: cruise 4mi easy, lock into a steady 5mi race-rhythm block, then close 3mi easy.",
                            listOf(
                                RunSplit("4.0mi Conversational <=12:05/mi", "0:00–48:20 • Relaxed aerobic opening", "RUN"),
                                RunSplit("5.0mi Steady Block at 11:20/mi", "48:20–1:45:00 • Sustained half-marathon feel", "BLK"),
                                RunSplit("3.0mi Conversational <=12:05/mi", "1:45:00–2:21:15 • Easy flush finish", "CD")
                            ),
                            listOf(42, 78, 78, 78, 40)
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "4mi Easy Run", 4.0, "48m–52m", "<=12:05/mi",
                            "Runna W6 4mi Easy Run. Purely easy aerobic volume.",
                            listOf(RunSplit("4.0mi Easy <=12:05/mi", "0:00–48:20 • Conversational ceiling", "EASY")),
                            listOf(35, 35, 35, 35)
                        ),
                        lift = getUpperB(6)
                    )
                )
            ),
            // W7: 19.55 mi (19.6)
            PlanWeek(
                w = 7, start = "2027-01-25", phase = "Build", mi = 19.55,
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "INTERVALS", "#22c55e", "Rolling 800s", 3.2, "36m–44m", "10:15/mi fast (VDOT 32–33)",
                            "Runna W7 Rolling 800s (anchored to baseline VDOT 32–33 until W8 TT): 2×(0.5mi fast + 0.5mi float), 90s walk, cool down.",
                            listOf(
                                RunSplit("0.6mi Warm-Up <=12:05/mi", "0:00–07:15 • Conversational warm-up (<=12:05 guardrail)", "WU"),
                                RunSplit("Repeat ×2: 0.5mi @ 10:15/mi + 0.5mi float @ 11:20/mi", "07:15–28:50 • Smooth rolling transitions (baseline VDOT)", "REP"),
                                RunSplit("90s Walking Rest", "28:50–30:20 • Catch breath before cool-down", "REST"),
                                RunSplit("0.6mi Cool Down <=12:05/mi", "30:20–37:35 • Easy flush", "CD")
                            ),
                            listOf(35, 88, 62, 88, 62, 35)
                        ),
                        lift = getUpperA(7)
                    ),
                    1 to DayPlan(lift = getLower(7)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "13.1mi Hilly Progressive LR", 13.1, "2h26m–2h40m", "11:10/mi peak (VDOT 32–33)",
                            "Runna W7 13.1mi Hilly Progressive LR (baseline VDOT): distance confidence dress rehearsal. Fuel every 35m.",
                            listOf(
                                RunSplit("3.1mi Conversational <=12:05/mi", "0:00–37:25 • Easy hilly start", "WU"),
                                RunSplit("3.0mi at 11:45/mi", "37:25–1:12:40 • Controlled aerobic lift", "BLK 1"),
                                RunSplit("3.0mi at 11:30/mi", "1:12:40–1:47:10 • Strong steady rhythm", "BLK 2"),
                                RunSplit("3.0mi at 11:10/mi", "1:47:10–2:20:40 • Crisp closing block; stay tall", "PEAK"),
                                RunSplit("1.0mi Cool Down <=12:05/mi", "2:20:40–2:32:45 • Easy flush mile", "CD")
                            ),
                            listOf(42, 56, 72, 88, 38)
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "3.25mi Easy Run", 3.25, "39m–44m", "<=12:05/mi",
                            "Easy aerobic recovery before Week 8 Deload & 5K Time Trial.",
                            listOf(RunSplit("3.25mi Easy <=12:05/mi", "0:00–39:15 • Strict conversational", "EASY")),
                            listOf(35, 35, 35, 35)
                        ),
                        lift = getUpperB(7)
                    )
                )
            ),
            // W8: 12.7 mi Deload + 5K TT
            PlanWeek(
                w = 8, start = "2027-02-01", phase = "Deload + 5K TT", mi = 12.7, tag = "DELOAD",
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "TIME TRIAL", "#ef4444", "5km Time Trial (Earn VDOT)", 3.2, "34m–42m", "All-out 5K (earns W9–W14)",
                            "Runna W8 Benchmark 5K! Enter your finish time below to earn and unlock your custom W9–W14 VDOT paces automatically.",
                            listOf(
                                RunSplit("0.5mi Warm-Up <=12:05/mi + 180s walk rest", "0:00–09:00 • Easy WU + 3-min full walk recovery", "WU"),
                                RunSplit("3.11mi (5km) Time Trial — Best Even Effort", "09:00–40:00 • Pace evenly; empty tank final mile", "TT"),
                                RunSplit("Short Walk / Easy Jog Cool Down", "40:00–44:00 • Bring HR down & log TT below", "CD")
                            ),
                            listOf(35, 96, 96, 96, 30),
                            hasTT = true
                        ),
                        lift = getUpperA(8)
                    ),
                    1 to DayPlan(lift = getLower(8)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "6.5mi Conv. Long Run", 6.5, "1h16m–1h22m", "<=12:05/mi",
                            "Runna W8 Deload 6.5mi Long Run. Easy recovery after the 5K Time Trial.",
                            listOf(RunSplit("6.5mi Conversational <=12:05/mi", "0:00–1:18:30 • Purely aerobic recovery", "RUN")),
                            listOf(40, 40, 40, 40)
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "3mi Easy Run", 3.0, "36m–40m", "<=12:05/mi",
                            "Runna W8 3mi Easy Run.",
                            listOf(RunSplit("3.0mi Easy <=12:05/mi", "0:00–36:15 • Conversational pace", "EASY")),
                            listOf(35, 35, 35)
                        ),
                        lift = getUpperB(8)
                    )
                )
            ),
            // W9: 16.0 mi Post-TT Bridge (Added)
            PlanWeek(
                w = 9, start = "2027-02-08", phase = "Post-TT Bridge (Added)", mi = 16.0,
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "TEMPO", "#22c55e", "Cruise Intervals", 4.0, "46m–52m", "$tP ($tagV)",
                            "Added W9 Bridge: first quality workout using your W8-earned VDOT paces before W10 Peak Volume.",
                            listOf(
                                RunSplit("0.75mi Warm-Up @ $eP", "0:00–09:05 • Conversational easy", "WU"),
                                RunSplit("Repeat ×3: 0.75mi @ $tP + 90s easy jog", "09:05–38:00 • Smooth threshold reps", "REP"),
                                RunSplit("1.0mi Cool Down @ $eP", "38:00–50:00 • Easy flush", "CD")
                            ),
                            listOf(35, 80, 40, 80, 40, 80, 35),
                            vdotWeek = true
                        ),
                        lift = getUpperA(9)
                    ),
                    1 to DayPlan(lift = getLower(9)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "8.5mi Hilly Conv. LR", 8.5, "1h40m–1h50m", eP,
                            "Added W9 Bridge Long Run: purely conversational hills to bridge smoothly into W10 12mi peak.",
                            listOf(RunSplit("8.5mi Hilly Conversational @ $eP", "0:00–1:42:40 • Steady aerobic effort", "RUN")),
                            listOf(45, 56, 48, 58, 45),
                            vdotWeek = true
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "3.5mi Easy Run", 3.5, "42m–46m", eP,
                            "Easy aerobic recovery.",
                            listOf(RunSplit("3.5mi Easy @ $eP", "0:00–42:15 • Conversational", "EASY")),
                            listOf(35, 35, 35, 35),
                            vdotWeek = true
                        ),
                        lift = getUpperB(9)
                    )
                )
            ),
            // W10: 21.0 mi Peak Volume (Runna W9)
            PlanWeek(
                w = 10, start = "2027-02-15", phase = "Peak Volume (Runna W9)", mi = 21.0, tag = "PEAK",
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "TEMPO", "#22c55e", "Tempo 2.5mi", 4.5, "50m–58m", "$tRange ($tagV)",
                            "Runna W9 Tempo 2.5mi scaled to your earned VDOT: 1.0mi WU, sustained 2.5mi tempo + 150s walk rest, 1.0mi CD.",
                            listOf(
                                RunSplit("1.0mi Warm-Up @ $eP", "0:00–12:05 • Conversational warm-up", "WU"),
                                RunSplit("2.5mi Tempo @ $tP ($tRange)", "12:05–39:00 • Controlled sustained threshold", "TMP"),
                                RunSplit("150s Walking Rest", "39:00–41:30 • Full walk recovery before CD", "REST"),
                                RunSplit("1.0mi Cool Down @ $eP", "41:30–53:35 • Easy flush", "CD")
                            ),
                            listOf(35, 82, 82, 82, 35),
                            vdotWeek = true
                        ),
                        lift = getUpperA(10)
                    ),
                    1 to DayPlan(lift = getLower(10)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "12mi Hilly Long Run", 12.0, "2h15m–2h30m", eP,
                            "Runna W9 Peak Volume 12mi Hilly Long Run! Practice full race-day breakfast and gel fueling every 35 minutes.",
                            listOf(RunSplit("12.0mi Hilly Conversational @ $eP", "0:00–2:25:00 • Purely aerobic; stay steady on climbs", "PEAK")),
                            listOf(48, 60, 52, 62, 50),
                            vdotWeek = true
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "4.5mi Easy Run", 4.5, "52m–58m", eP,
                            "Runna W9 4.5mi Easy Run.",
                            listOf(RunSplit("4.5mi Easy @ $eP", "0:00–54:20 • Conversational recovery", "EASY")),
                            listOf(35, 35, 35, 35),
                            vdotWeek = true
                        ),
                        lift = getUpperB(10)
                    )
                )
            ),
            // W11: 13.5 mi Absorption Deload (Added)
            PlanWeek(
                w = 11, start = "2027-02-22", phase = "Absorption Deload (Added)", mi = 13.5, tag = "DELOAD",
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "TEMPO", "#22c55e", "Over & Unders 1km", 3.5, "38m–44m", "$tP ($tagV)",
                            "Added W11 Absorption Deload: crisp low-volume turnover while legs absorb W10 Peak Volume.",
                            listOf(
                                RunSplit("1.0mi Warm-Up @ $eP", "0:00–12:05 • Relaxed warm-up", "WU"),
                                RunSplit("0.62mi @ $hmP + 0.62mi @ $tP + 90s walk", "12:05–27:30 • Clean HM-to-Threshold shift", "REP"),
                                RunSplit("1.25mi Cool Down @ $eP", "27:30–42:30 • Easy flush", "CD")
                            ),
                            listOf(35, 70, 84, 35),
                            vdotWeek = true
                        ),
                        lift = getUpperA(11)
                    ),
                    1 to DayPlan(lift = getLower(11)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "6.5mi Conv. Long Run", 6.5, "1h16m–1h22m", eP,
                            "Added W11 Deload Long Run: absorb peak volume and keep joints springy for W12.",
                            listOf(RunSplit("6.5mi Conversational @ $eP", "0:00–1:18:30 • Easy aerobic miles", "RUN")),
                            listOf(40, 40, 40, 40),
                            vdotWeek = true
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "3.5mi Easy Run", 3.5, "42m–46m", eP,
                            "Easy flush.",
                            listOf(RunSplit("3.5mi Easy @ $eP", "0:00–42:15 • Conversational", "EASY")),
                            listOf(35, 35, 35, 35),
                            vdotWeek = true
                        ),
                        lift = getUpperB(11)
                    )
                )
            ),
            // W12: 18.3 mi Race-Specific Peak (Runna W10)
            PlanWeek(
                w = 12, start = "2027-03-01", phase = "Race-Specific Peak (Runna W10)", mi = 18.3, tag = "PEAK",
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "TEMPO", "#22c55e", "Tempo 1200s", 3.8, "42m–48m", "$tP / $flP ($tagV)",
                            "Runna W10 Tempo 1200s scaled to your earned VDOT: 0.55mi WU, 3×(0.75mi tempo + 0.25mi float), 0.25mi CD.",
                            listOf(
                                RunSplit("0.55mi Warm-Up @ $eP", "0:00–06:40 • Conversational warm-up", "WU"),
                                RunSplit("Repeat ×3: 0.75mi @ $tP + 0.25mi float @ $flP", "06:40–40:00 • Controlled race-rhythm floats", "REP"),
                                RunSplit("0.25mi Cool Down @ $eP", "40:00–43:05 • Easy flush", "CD")
                            ),
                            listOf(35, 84, 52, 84, 52, 84, 35),
                            vdotWeek = true
                        ),
                        lift = getUpperA(12)
                    ),
                    1 to DayPlan(lift = getLower(12)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "10mi Block Long Run", 10.0, "1h48m–2h02m", "$hmP race blocks",
                            "Runna W10 Race-Specific Dress Rehearsal: 2.5mi conv + 4.0mi HMP + 2.0mi conv + 1.5mi HMP.",
                            listOf(
                                RunSplit("2.5mi Conversational @ $eP", "0:00–30:12 • Relaxed start", "RUN"),
                                RunSplit("4.0mi Race Block @ $hmP", "30:12–1:15:52 • Lock into Half Marathon rhythm", "HMP"),
                                RunSplit("2.0mi Conversational @ $eP", "1:15:52–1:40:02 • Recover & fuel", "RUN"),
                                RunSplit("1.5mi Closing Block @ $hmP", "1:40:02–1:57:10 • Strong tired-legs race pace", "PEAK")
                            ),
                            listOf(42, 80, 80, 42, 84),
                            vdotWeek = true
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "4.5mi Easy Run", 4.5, "52m–58m", eP,
                            "Runna W10 4.5mi Easy Run.",
                            listOf(RunSplit("4.5mi Easy @ $eP", "0:00–54:20 • Conversational recovery", "EASY")),
                            listOf(35, 35, 35, 35),
                            vdotWeek = true
                        ),
                        lift = getUpperB(12)
                    )
                )
            ),
            // W13: 14.7 mi Taper Week 1 (Runna W11)
            PlanWeek(
                w = 13, start = "2027-03-08", phase = "Taper Week 1 (Runna W11)", mi = 14.7, tag = "TAPER",
                days = mapOf(
                    0 to DayPlan(
                        run = RunSession(
                            "HILLS", "#22c55e", "Hill Repeats", 3.2, "36m–42m", "Crisp RPE 7–8 uphill",
                            "Runna W11 3.2mi Hill Repeats: keep leg pop sharp while trimming overall fatigue.",
                            listOf(
                                RunSplit("0.75mi Warm-Up @ $eP", "0:00–09:05 • Easy to hill base", "WU"),
                                RunSplit("Repeat ×6: 60s Strong Uphill @ 5% incline", "09:05–29:00 • Easy jog down recovery", "REP"),
                                RunSplit("0.75mi Cool Down @ $eP", "29:00–38:05 • Easy flush", "CD")
                            ),
                            listOf(35, 80, 35, 80, 35, 80, 35),
                            vdotWeek = true
                        ),
                        lift = getUpperA(13)
                    ),
                    1 to DayPlan(lift = getLower(13)),
                    3 to DayPlan(
                        run = RunSession(
                            "LONG RUN", "#a855f7", "7.5mi Hilly Progressive LR", 7.5, "1h20m–1h32m", "$pr3 peak (RPE ON)",
                            "Runna W11 7.5mi Hilly Progressive LR: progressive blocks (RPE ON by default so you finish fresh for Race Week).",
                            listOf(
                                RunSplit("1.5mi Conversational @ $eP", "0:00–18:05 • Relaxed RPE 4", "WU"),
                                RunSplit("1.5mi at $pr1", "18:05–35:30 • Smooth aerobic lift (RPE 5)", "BLK 1"),
                                RunSplit("1.5mi at $pr2", "35:30–52:15 • Steady race rhythm (RPE 6)", "BLK 2"),
                                RunSplit("1.5mi at $pr3", "52:15–1:08:30 • Crisp final block (RPE 7)", "PEAK"),
                                RunSplit("1.5mi Cool Down @ $eP", "1:08:30–1:26:35 • Easy flush", "CD")
                            ),
                            listOf(40, 54, 68, 82, 35),
                            defRpe = true,
                            vdotWeek = true
                        )
                    ),
                    4 to DayPlan(
                        run = RunSession(
                            "EASY RUN", "#eab308", "4mi Easy Run", 4.0, "46m–52m", eP,
                            "Runna W11 4mi Easy Run.",
                            listOf(RunSplit("4.0mi Easy @ $eP", "0:00–48:20 • Relaxed taper miles", "EASY")),
                            listOf(35, 35, 35, 35),
                            vdotWeek = true
                        ),
                        lift = getUpperB(13)
                    )
                )
            ),
            // W14: 16.3 mi Race Week (Runna W12)
            PlanWeek(
                w = 14, start = "2027-03-15", phase = "Race Week (Runna W12)", mi = 16.3, tag = "RACE",
                days = mapOf(
                    0 to DayPlan(lift = getUpperA(14)),
                    1 to DayPlan(
                        run = RunSession(
                            "TAPER", "#22c55e", "Taper Fartlek", 3.2, "36m–42m", "$hmP surges ($tagV)",
                            "Runna W12 Taper Fartlek: 0.75mi WU, 2×(0.5mi fast + 0.5mi conv), 0.45mi CD. Stay snappy and relaxed.",
                            listOf(
                                RunSplit("0.75mi Warm-Up @ $eP", "0:00–09:05 • Easy warm-up", "WU"),
                                RunSplit("Repeat ×2: 0.5mi @ $hmP + 0.5mi conv @ $eP", "09:05–32:00 • Crisp race-pace touches, easy float", "REP"),
                                RunSplit("0.45mi Cool Down @ $eP", "32:00–37:25 • Easy shakeout", "CD")
                            ),
                            listOf(35, 74, 38, 74, 38, 30),
                            vdotWeek = true
                        )
                    ),
                    5 to DayPlan(
                        run = RunSession(
                            "RACE DAY", "#ef4444", "Half Marathon (13.1mi)", 13.1,
                            VdotEngine.fmtHMS(13.1094 * pz.hm),
                            "$hmP goal pace",
                            "Race Day — Sat Mar 20, 2027! Start controlled through Mile 3, lock into $hmP through Mile 10, and empty the tank the final 5K.",
                            listOf(
                                RunSplit("Miles 1–3: Controlled Start", "Hold back slightly @ ${VdotEngine.fmtPace(pz.hm + 0.20)}", "START"),
                                RunSplit("Miles 4–10: Cruise Rhythm", "Lock into $hmP • Fuel every 35m", "HMP"),
                                RunSplit("Miles 11–13.1: Strong Finish", "Lift cadence & empty the tank!", "FINISH")
                            ),
                            listOf(65, 80, 80, 85, 95),
                            vdotWeek = true,
                            isRaceDay = true
                        )
                    )
                )
            )
        )
    }

    /**
     * Generates a complete custom training regimen (4 to 24 weeks) for any user profile
     * so other users can sign in and build/track their own personalized hybrid plans!
     */
    fun createCustomRegimen(
        name: String,
        raceName: String,
        templateType: String, // "HALF_MARATHON_HYBRID", "TEN_K_HYBRID", "FIVE_K_SPEED", "STRENGTH_FOCUS"
        startDateIso: String,
        totalWeeks: Int,
        baseVdot: Double,
        targetLossPerWeek: Double
    ): TrainingRegimen {
        val weeksCount = totalWeeks.coerceIn(4, 24)
        val start = runCatching { LocalDate.parse(startDateIso) }.getOrElse { LocalDate.now() }
        val raceDate = start.plusWeeks(weeksCount.toLong() - 1).plusDays(5) // Saturday of final week
        val pz = VdotEngine.pacesFromVDOT(baseVdot, capEasy = false)
        val eP = VdotEngine.fmtPace(pz.e)
        val hmP = VdotEngine.fmtPace(pz.hm)
        val tP = VdotEngine.fmtPace(pz.t)
        val iP = VdotEngine.fmtPace(pz.i)

        val (peakLongMi, raceDistMi, baseWeeklyMi) = when (templateType) {
            "FIVE_K_SPEED" -> Triple(6.0, 3.11, 9.0)
            "TEN_K_HYBRID" -> Triple(8.5, 6.21, 11.0)
            "STRENGTH_FOCUS" -> Triple(5.0, 5.0, 8.0)
            else -> Triple(12.0, 13.1, 12.0)
        }

        val weeks = (1..weeksCount).map { w ->
            val wkStart = start.plusWeeks((w - 1).toLong()).toString()
            val progress = w.toDouble() / weeksCount.toDouble()
            val isRaceWeek = w == weeksCount
            val isTaper = w == weeksCount - 1
            val isDeload = !isRaceWeek && !isTaper && w % 4 == 0
            val isPeak = w == weeksCount - 2

            val phase = when {
                isRaceWeek -> "Race Week"
                isTaper -> "Taper"
                isPeak -> "Peak Week"
                isDeload -> "Deload"
                w <= 2 -> "Base"
                else -> "Build"
            }
            val tag = when {
                isRaceWeek -> "RACE"
                isTaper -> "TAPER"
                isPeak -> "PEAK"
                isDeload -> "DELOAD"
                else -> null
            }

            val mult = when {
                isDeload -> 0.72
                isTaper -> 0.75
                isPeak -> 1.1
                else -> 0.7 + progress * 0.45
            }

            val speedMi = ((baseWeeklyMi * 0.28 * mult) * 2).roundToInt() / 2.0
            val easyMi = ((baseWeeklyMi * 0.30 * mult) * 2).roundToInt() / 2.0
            val longMi = ((peakLongMi * mult).coerceAtLeast(3.0) * 2).roundToInt() / 2.0

            val days = if (isRaceWeek) {
                val shakeMi = 3.0
                mapOf(
                    0 to DayPlan(lift = getUpperA(14)),
                    1 to DayPlan(
                        run = RunSession(
                            "TAPER", "#22c55e", "Race-Week Shakeout", shakeMi, "34m–40m", hmP,
                            "Short crisp strides to keep legs snappy before race day.",
                            listOf(
                                RunSplit("1.0mi Easy @ $eP", "0:00–12:00 • Relaxed", "WU"),
                                RunSplit("4×30s Strides @ $hmP", "12:00–22:00 • Smooth turnover", "REP"),
                                RunSplit("1.0mi Cool Down @ $eP", "22:00–34:00 • Easy flush", "CD")
                            ),
                            listOf(35, 70, 35, 70, 35),
                            vdotWeek = true
                        )
                    ),
                    5 to DayPlan(
                        run = RunSession(
                            "RACE DAY", "#ef4444", "$raceName (${raceDistMi}mi)", raceDistMi,
                            VdotEngine.fmtHMS(raceDistMi * pz.hm),
                            "$hmP goal",
                            "Goal day! Start controlled and finish strong.",
                            listOf(
                                RunSplit("Opening Third", "Stay controlled @ ${VdotEngine.fmtPace(pz.hm + 0.15)}", "START"),
                                RunSplit("Middle Third", "Lock into goal rhythm @ $hmP", "HMP"),
                                RunSplit("Final Kick", "Empty the tank!", "FINISH")
                            ),
                            listOf(65, 80, 85, 95),
                            vdotWeek = true,
                            isRaceDay = true
                        )
                    )
                )
            } else {
                val monRun = RunSession(
                    if (w % 2 == 0) "TEMPO" else "INTERVALS",
                    "#22c55e",
                    if (w % 2 == 0) "Threshold Cruise" else "Speed Repeats",
                    speedMi.coerceAtLeast(2.5),
                    "${(speedMi * 11).roundToInt()}m",
                    if (w % 2 == 0) tP else iP,
                    "Quality session calibrated to your VDOT (${String.format(Locale.US, "%.1f", baseVdot)}).",
                    listOf(
                        RunSplit("0.75mi Warm-Up @ $eP", "Easy conversational start", "WU"),
                        RunSplit(
                            if (w % 2 == 0) "Tempo Block @ $tP" else "4×400m @ $iP + 90s jog",
                            "Stay smooth and controlled",
                            if (w % 2 == 0) "TMP" else "REP"
                        ),
                        RunSplit("0.75mi Cool Down @ $eP", "Easy aerobic flush", "CD")
                    ),
                    listOf(35, 80, 45, 85, 35),
                    vdotWeek = true
                )
                val thuRun = RunSession(
                    "LONG RUN", "#a855f7", "${longMi}mi Long Run", longMi,
                    VdotEngine.fmtHMS(longMi * pz.e), eP,
                    "Aerobic endurance anchor for Week $w.",
                    listOf(RunSplit("${longMi}mi Conversational @ $eP", "Steady aerobic effort", "RUN")),
                    listOf(45, 50, 55, 50, 45),
                    vdotWeek = true
                )
                val friRun = RunSession(
                    "EASY RUN", "#eab308", "${easyMi}mi Easy Run", easyMi.coerceAtLeast(2.0),
                    VdotEngine.fmtHMS(easyMi * pz.e), eP,
                    "Recovery miles keeping effort strictly conversational.",
                    listOf(RunSplit("${easyMi}mi Easy @ $eP", "Low HR recovery flush", "EASY")),
                    listOf(35, 35, 35, 35),
                    vdotWeek = true
                )
                mapOf(
                    0 to DayPlan(run = monRun, lift = getUpperA(w)),
                    1 to DayPlan(lift = if (isPeak) getLower(10) else getLower(1)),
                    3 to DayPlan(run = thuRun),
                    4 to DayPlan(run = friRun, lift = getUpperB(w))
                )
            }

            val weekTotalMi = days.values.sumOf { it.run?.mi ?: 0.0 }
            PlanWeek(
                w = w,
                start = wkStart,
                phase = phase,
                mi = (weekTotalMi * 10.0).roundToInt() / 10.0,
                tag = tag,
                days = days
            )
        }

        return TrainingRegimen(
            id = "reg_${System.currentTimeMillis().toString(36)}",
            name = name.ifBlank { "Custom $weeksCount-Week Hybrid Plan" },
            raceName = raceName.ifBlank { "GOAL RACE" }.uppercase(Locale.US),
            startDateIso = start.toString(),
            raceDateIso = raceDate.toString(),
            totalWeeks = weeksCount,
            isBuiltInDefault = false,
            templateType = templateType,
            baseVdot = baseVdot,
            targetWeightLossPerWeek = targetLossPerWeek,
            customWeeks = weeks
        )
    }
}
