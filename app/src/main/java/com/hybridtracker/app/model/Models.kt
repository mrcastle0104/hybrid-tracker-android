package com.hybridtracker.app.model

import kotlinx.serialization.Serializable

@Serializable
data class RunSplit(
    val main: String,
    val sub: String,
    val tag: String = "RUN"
)

@Serializable
data class RunSession(
    val type: String,
    val col: String,
    val title: String,
    val mi: Double,
    val dur: String,
    val ceil: String = "",
    val brief: String = "",
    val splits: List<RunSplit> = emptyList(),
    val bars: List<Int> = listOf(40, 60, 80, 40),
    val hasTT: Boolean = false,
    val vdotWeek: Boolean = false,
    val defRpe: Boolean = false,
    val isRaceDay: Boolean = false
)

@Serializable
data class ExerciseSpec(
    val id: String,
    val name: String,
    val role: String,
    val sets: Int,
    val reps: String,
    val rpe: String = "8",
    val rest: Int = 90,
    val bo: Boolean = false,
    val grp: String = "hPush"
)

@Serializable
data class LiftSession(
    val title: String,
    val ban: String = "",
    val mob: Boolean = false,
    val optFlush: Boolean = false,
    val items: List<String> = emptyList(),
    val ex: List<ExerciseSpec> = emptyList()
)

@Serializable
data class DayPlan(
    val run: RunSession? = null,
    val lift: LiftSession? = null
)

@Serializable
data class PlanWeek(
    val w: Int,
    val start: String,
    val phase: String,
    val mi: Double,
    val tag: String? = null,
    val days: Map<Int, DayPlan> = emptyMap()
)

@Serializable
data class DayOverride(
    val hasRunOverride: Boolean = false,
    val run: RunSession? = null,
    val hasLiftOverride: Boolean = false,
    val lift: LiftSession? = null
)

@Serializable
data class SetLog(
    val lbs: String = "",
    val reps: String = "",
    val done: Boolean = false
)

@Serializable
data class SwapState(
    val isCustom: Boolean = false,
    val name: String = "",
    val custom: String = ""
)

@Serializable
data class GpsPoint(
    val lat: Double,
    val lon: Double,
    val ele: Double = 0.0,
    val ts: Long = 0L
)

@Serializable
data class ExtraRunLog(
    val id: String,
    val title: String,
    val distMi: Double,
    val timeStr: String,
    val hr: String = "",
    val elevFt: String = "",
    val surface: String = "Road",
    val notes: String = "",
    val source: String = "Manual",
    val routePoints: List<GpsPoint> = emptyList()
)

@Serializable
data class DayLog(
    val runDone: Boolean = false,
    val shoeId: String = "",
    val runNote: String = "",
    val actDist: String = "",
    val actTime: String = "",
    val actHr: String = "",
    val actElev: String = "",
    val actRpe: String = "",
    val actSurf: String = "",
    val actFeel: List<String> = emptyList(),
    val sets: Map<String, SetLog> = emptyMap(),
    val swaps: Map<String, SwapState> = emptyMap(),
    val mob: Map<Int, Boolean> = emptyMap(),
    val routePoints: List<GpsPoint> = emptyList(),
    val extraRuns: List<ExtraRunLog> = emptyList()
)

@Serializable
data class Shoe(
    val id: String,
    val name: String,
    val baseMi: Double = 0.0,
    val mi: Double = 0.0,
    val max: Double = 350.0
)

@Serializable
data class TimeTrialState(
    val on: Boolean = false,
    val time: String = "",
    val vdot: Double = 32.5,
    val cap: Boolean = true
)

@Serializable
data class ReadinessAudit(
    val s: Int = 4,
    val j: Int = 4
)

@Serializable
data class TransitionConfig(
    val nav: Int = 280,
    val seg: Int = 260,
    val acc: Int = 280,
    val menu: Int = 210,
    val modal: Int = 260,
    val mult: Float = 1.0f
)

@Serializable
data class TitleConfig(
    val appTitle: String = "Hybrid Tracker",
    val countdownLbl: String = "TO MAR 20",
    val weighInLbl: String = "Weigh-In",
    val navToday: String = "Today",
    val navPlan: String = "Plan",
    val navCoach: String = "Coach & Data",
    val navSettings: String = "Settings",
    val planTitle: String = "14-Week Hybrid Roadmap",
    val coachTitle: String = "Runna-Style Insights",
    val settingsTitle: String = "Settings & Customization"
)

@Serializable
data class RaceDayConfig(
    val manualVdot: Double? = null,
    val negativeSplit: Boolean = true,
    val gearChecked: Map<Int, Boolean> = emptyMap()
)

@Serializable
data class IntervalsConfig(
    val apiKey: String = "",
    val lastSynced: String = ""
)

@Serializable
data class FirebaseSyncConfig(
    val apiKey: String = "",
    val projectId: String = "power-cardio-trainer",
    val email: String = "",
    val uid: String = "",
    val idToken: String = "",
    val refreshToken: String = "",
    val lastSynced: String = "",
    val enabled: Boolean = false
)

@Serializable
data class TrainingRegimen(
    val id: String,
    val name: String,
    val raceName: String = "HALF MARATHON",
    val startDateIso: String = "2026-12-14",
    val raceDateIso: String = "2027-03-20",
    val totalWeeks: Int = 14,
    val isBuiltInDefault: Boolean = false,
    val templateType: String = "HALF_MARATHON_HYBRID",
    val baseVdot: Double = 32.5,
    val targetWeightLossPerWeek: Double = -2.0,
    val customWeeks: List<PlanWeek> = emptyList()
)

@Serializable
data class UserProfile(
    val id: String,
    val displayName: String,
    val email: String = "",
    val avatarColorHex: String = "#4f46e5",
    val passcode: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val authProvider: String = "LOCAL",
    val googleSubject: String = "",
    val photoUrl: String = ""
) {
    val isGoogleLinked: Boolean get() = authProvider == "GOOGLE"
}

@Serializable
data class UserAppState(
    val theme: String = "dark",
    val tab: String = "today",
    val wk: Int = 1,
    val di: Int = 0,
    val seg: String = "run",
    val mode: String = "out",
    val rpe: Boolean = false,
    val qeMode: Boolean = false,
    val titles: TitleConfig = TitleConfig(),
    val wkTitles: Map<String, String> = emptyMap(),
    val trans: TransitionConfig = TransitionConfig(),
    val tt: TimeTrialState = TimeTrialState(),
    val weights: Map<String, String> = emptyMap(),
    val audWk: Int = 1,
    val aud: Map<String, ReadinessAudit> = emptyMap(),
    val shoes: List<Shoe> = listOf(Shoe("sh_1", "Daily Trainer", 0.0, 0.0, 350.0)),
    val ovr: Map<String, DayOverride> = emptyMap(),
    val logs: Map<String, DayLog> = emptyMap(),
    val raceDay: RaceDayConfig = RaceDayConfig(),
    val intervals: IntervalsConfig = IntervalsConfig(),
    val firebase: FirebaseSyncConfig = FirebaseSyncConfig(),
    val activeRegimenId: String = "default_hm_14w",
    val regimens: List<TrainingRegimen> = emptyList(),
    val lastModified: Long = System.currentTimeMillis()
)

data class ResolvedDay(
    val w: Int,
    val di: Int,
    val iso: String,
    val name: String,
    val date: String,
    val run: RunSession?,
    val lift: LiftSession?
)
