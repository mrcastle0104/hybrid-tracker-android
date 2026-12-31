package com.hybridtracker.app.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hybridtracker.app.HybridTrackerApp
import com.hybridtracker.app.data.*
import com.hybridtracker.app.domain.*
import com.hybridtracker.app.model.*
import com.hybridtracker.app.service.GpsRunTrackerService
import com.hybridtracker.app.service.RestTimerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

enum class SyncStatus {
    LOCAL_SAVED,
    SYNCING,
    CLOUD_SYNCED,
    OFFLINE,
    ERROR
}

data class WeeklyRings(
    val miDone: Double = 0.0,
    val miTot: Double = 0.0,
    val stDone: Int = 0,
    val stTot: Int = 0
)

data class AppUiState(
    val isLoading: Boolean = true,
    val users: List<UserProfile> = emptyList(),
    val activeUser: UserProfile? = null,
    val state: UserAppState = UserAppState(regimens = listOf(DefaultPlanBuilder.getDefaultRegimen())),
    val plan: List<PlanWeek> = DefaultPlanBuilder.buildDefault14WeekPlan(32.5, true, false),
    val syncStatus: SyncStatus = SyncStatus.LOCAL_SAVED,
    val syncMessage: String = "",
    val toastMessage: String? = null,
    val healthConnectAvailable: Boolean = false,
    val healthConnectGranted: Boolean = false,
    val isIntervalsSyncing: Boolean = false,
    val isHealthSyncing: Boolean = false,
    val googleWebClientId: String = "",
    val appSigningSha1: String = "",
    val isGoogleSigningIn: Boolean = false,
    val googleAuthError: String = ""
) {
    val activeRegimen: TrainingRegimen
        get() = state.regimens.firstOrNull { it.id == state.activeRegimenId }
            ?: state.regimens.firstOrNull()
            ?: DefaultPlanBuilder.getDefaultRegimen()

    val daysToRace: Int
        get() {
            val race = runCatching { LocalDate.parse(activeRegimen.raceDateIso) }
                .getOrElse { LocalDate.of(2027, 3, 20) }
            val diff = ChronoUnit.DAYS.between(LocalDate.now(), race).toInt()
            return max(0, diff)
        }

    val effectiveVdot: Double
        get() = if (state.tt.on) state.tt.vdot else activeRegimen.baseVdot

    fun getDay(w: Int, rawDi: Int): ResolvedDay {
        val wkObj = plan.getOrNull(w - 1) ?: plan.first()
        val iso = DefaultPlanBuilder.addDaysIso(wkObj.start, rawDi)
        val base = wkObj.days[rawDi] ?: DayPlan()
        val ov = state.ovr[iso]
        val run = if (ov != null && ov.hasRunOverride) ov.run else base.run
        val lift = if (ov != null && ov.hasLiftOverride) ov.lift else base.lift
        return ResolvedDay(
            w = wkObj.w,
            di = rawDi,
            iso = iso,
            name = DefaultPlanBuilder.DAY_NAMES[rawDi],
            date = DefaultPlanBuilder.fmtShortDate(iso),
            run = run,
            lift = lift
        )
    }

    fun getVisibleDays(w: Int): List<ResolvedDay> {
        val list = mutableListOf<ResolvedDay>()
        for (i in 0 until 7) {
            val d = getDay(w, i)
            if (i < 5 || d.run != null || d.lift != null) {
                list.add(d)
            }
        }
        return list
    }

    fun getCurDay(): ResolvedDay {
        val days = getVisibleDays(state.wk)
        val idx = state.di.coerceIn(0, (days.size - 1).coerceAtLeast(0))
        return days[idx]
    }

    fun getDayLog(iso: String): DayLog = state.logs[iso] ?: DayLog()

    fun getRunActualMi(d: ResolvedDay, log: DayLog): Double {
        if (d.run == null) return 0.0
        val a = log.actDist.toDoubleOrNull()
        if (a != null && a > 0.0) return a
        return if (log.runDone) d.run.mi else 0.0
    }

    fun getWeeklyRings(): WeeklyRings {
        var miDone = 0.0
        var miTot = 0.0
        var stDone = 0
        var stTot = 0
        for (i in 0 until 7) {
            val d = getDay(state.wk, i)
            val l = getDayLog(d.iso)
            if (d.run != null) {
                miTot += d.run.mi
                miDone += getRunActualMi(d, l)
            }
            if (d.lift != null && !d.lift.mob) {
                d.lift.ex.forEach { ex ->
                    stTot += ex.sets
                    for (s in 0 until ex.sets) {
                        if (l.sets["${ex.id}_$s"]?.done == true) stDone++
                    }
                }
            }
        }
        return WeeklyRings(miDone, miTot, stDone, stTot)
    }

    fun getPrevWeekGhost(w: Int, rawDi: Int, exId: String, setIdx: Int): String {
        if (w <= 1) return ""
        val prev = getDay(w - 1, rawDi)
        val st = state.logs[prev.iso]?.sets?.get("${exId}_$setIdx") ?: return ""
        return if (st.lbs.isNotBlank() || st.reps.isNotBlank()) {
            "Last: ${st.lbs.ifBlank { "-" }}×${st.reps.ifBlank { "-" }}"
        } else ""
    }

    fun getRolling7dWeightAvg(upToIso: String): Double? {
        val target = runCatching { LocalDate.parse(upToIso) }.getOrNull() ?: return null
        val start = target.minusDays(6)
        val vals = state.weights.entries.mapNotNull { (iso, raw) ->
            val d = runCatching { LocalDate.parse(iso) }.getOrNull()
            val v = raw.trim().toDoubleOrNull()
            if (d != null && v != null && v > 0.0 && !d.isBefore(start) && !d.isAfter(target)) v else null
        }
        return if (vals.isNotEmpty()) vals.average() else null
    }
}

class HybridTrackerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as HybridTrackerApp
    private val dao = app.database.dao()
    private val intervalsClient = app.intervalsClient
    private val healthConnect = app.healthConnectManager
    private val firebaseClient = app.firebaseCloudSyncClient
    private val googleAuth = app.googleAuthManager

    private val _ui = MutableStateFlow(AppUiState())
    val ui: StateFlow<AppUiState> = _ui.asStateFlow()

    val restTimerState = RestTimerService.state
    val liveGpsState = GpsRunTrackerService.state

    private var toastJob: Job? = null
    private var cloudPushJob: Job? = null

    init {
        bootstrap()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val hcAvail = healthConnect.isAvailable()
            val hcGranted = if (hcAvail) healthConnect.hasAllPermissions() else false
            val webClientId = googleAuth.getWebClientId()
            val signingSha1 = googleAuth.getAppSigningSha1()

            var allUsers = dao.getAllUsers()
            if (allUsers.isEmpty()) {
                val defaultUser = UserEntity(
                    id = "user_default",
                    displayName = "Athlete 1",
                    email = "",
                    avatarColorHex = "#4f46e5",
                    passcode = "",
                    createdAt = System.currentTimeMillis(),
                    isActive = true
                )
                dao.upsertUser(defaultUser)
                val initialState = createInitialStateForRegimen(DefaultPlanBuilder.getDefaultRegimen())
                dao.upsertUserState(
                    UserStateEntity(
                        userId = defaultUser.id,
                        stateJson = JsonStateCodec.encodeState(initialState),
                        lastModified = initialState.lastModified
                    )
                )
                allUsers = listOf(defaultUser)
            }

            val activeEntity = dao.getActiveUser() ?: allUsers.first().also { dao.setActiveUser(it.id) }
            val loadedState = loadOrInitState(activeEntity.id)
            val profiles = allUsers.map { it.toProfile() }
            val activeProfile = activeEntity.toProfile()

            val plan = rebuildPlanFromState(loadedState)
            val fixedState = recalcShoesOnState(loadedState, plan)

            _ui.value = AppUiState(
                isLoading = false,
                users = profiles,
                activeUser = activeProfile,
                state = fixedState,
                plan = plan,
                syncStatus = if (fixedState.firebase.enabled && fixedState.firebase.idToken.isNotBlank()) {
                    SyncStatus.CLOUD_SYNCED
                } else SyncStatus.LOCAL_SAVED,
                healthConnectAvailable = hcAvail,
                healthConnectGranted = hcGranted,
                googleWebClientId = webClientId,
                appSigningSha1 = signingSha1
            )
        }
    }

    private suspend fun loadOrInitState(userId: String): UserAppState {
        val entity = dao.getUserState(userId)
        if (entity != null) {
            return runCatching { JsonStateCodec.decodeState(entity.stateJson) }
                .getOrElse { createInitialStateForRegimen(DefaultPlanBuilder.getDefaultRegimen()) }
        }
        val fresh = createInitialStateForRegimen(DefaultPlanBuilder.getDefaultRegimen())
        dao.upsertUserState(
            UserStateEntity(
                userId = userId,
                stateJson = JsonStateCodec.encodeState(fresh),
                lastModified = fresh.lastModified
            )
        )
        return fresh
    }

    private fun createInitialStateForRegimen(regimen: TrainingRegimen): UserAppState {
        val slot = computeTodaySlot(regimen)
        return UserAppState(
            wk = slot.first,
            di = slot.second,
            audWk = slot.first,
            tt = TimeTrialState(on = false, time = "", vdot = regimen.baseVdot, cap = true),
            activeRegimenId = regimen.id,
            regimens = listOf(regimen),
            lastModified = System.currentTimeMillis()
        )
    }

    private fun computeTodaySlot(regimen: TrainingRegimen): Pair<Int, Int> {
        val today = LocalDate.now()
        val start = runCatching { LocalDate.parse(regimen.startDateIso) }.getOrElse { LocalDate.of(2026, 12, 14) }
        val race = runCatching { LocalDate.parse(regimen.raceDateIso) }.getOrElse { start.plusWeeks(regimen.totalWeeks.toLong()) }
        if (today.isBefore(start)) return 1 to 0
        if (today.isAfter(race)) return regimen.totalWeeks to 0
        val diff = ChronoUnit.DAYS.between(start, today).toInt()
        val wk = ((diff / 7) + 1).coerceIn(1, regimen.totalWeeks)
        val rawDi = diff % 7
        return wk to (if (rawDi < 5) rawDi else 0)
    }

    private fun rebuildPlanFromState(state: UserAppState): List<PlanWeek> {
        val reg = state.regimens.firstOrNull { it.id == state.activeRegimenId }
            ?: state.regimens.firstOrNull()
            ?: DefaultPlanBuilder.getDefaultRegimen()
        val vdot = if (state.tt.on) state.tt.vdot else reg.baseVdot
        return DefaultPlanBuilder.buildPlanForRegimen(reg, vdot, state.tt.cap, state.tt.on)
    }

    private fun recalcShoesOnState(state: UserAppState, plan: List<PlanWeek>): UserAppState {
        val sums = state.shoes.associate { it.id to 0.0 }.toMutableMap()
        val defId = state.shoes.firstOrNull()?.id
        plan.forEach { wk ->
            for (i in 0 until 7) {
                val iso = DefaultPlanBuilder.addDaysIso(wk.start, i)
                val base = wk.days[i] ?: DayPlan()
                val ov = state.ovr[iso]
                val run = if (ov != null && ov.hasRunOverride) ov.run else base.run
                if (run == null) continue
                val log = state.logs[iso] ?: continue
                val dist = log.actDist.toDoubleOrNull()?.takeIf { it > 0.0 }
                    ?: if (log.runDone) run.mi else 0.0
                if (dist > 0.0) {
                    val sid = if (log.shoeId.isNotBlank() && sums.containsKey(log.shoeId)) log.shoeId else defId
                    if (sid != null) {
                        sums[sid] = (sums[sid] ?: 0.0) + dist
                    }
                }
            }
        }
        val updatedShoes = state.shoes.map { sh ->
            val total = ((sh.baseMi + (sums[sh.id] ?: 0.0)) * 100.0).roundToInt() / 100.0
            sh.copy(mi = total)
        }
        return state.copy(shoes = updatedShoes)
    }

    private fun mutateState(
        rebuildPlan: Boolean = false,
        recalcShoes: Boolean = false,
        toast: String? = null,
        transform: (UserAppState) -> UserAppState
    ) {
        val cur = _ui.value
        val activeUser = cur.activeUser ?: return
        var nextState = transform(cur.state).copy(lastModified = System.currentTimeMillis())
        val nextPlan = if (rebuildPlan) rebuildPlanFromState(nextState) else cur.plan
        if (recalcShoes) {
            nextState = recalcShoesOnState(nextState, nextPlan)
        }
        val clampedWk = nextState.wk.coerceIn(1, nextPlan.size.coerceAtLeast(1))
        if (clampedWk != nextState.wk) {
            nextState = nextState.copy(wk = clampedWk, di = 0)
        }
        _ui.value = cur.copy(state = nextState, plan = nextPlan)
        persistStateAsync(activeUser.id, nextState)
        if (toast != null) showToast(toast)
    }

    private fun persistStateAsync(userId: String, state: UserAppState) {
        viewModelScope.launch(Dispatchers.IO) {
            val encoded = JsonStateCodec.encodeState(state)
            dao.upsertUserState(UserStateEntity(userId, encoded, state.lastModified))
        }
        if (state.firebase.enabled && state.firebase.idToken.isNotBlank()) {
            scheduleCloudPush(state)
        }
    }

    private fun scheduleCloudPush(state: UserAppState) {
        cloudPushJob?.cancel()
        _ui.value = _ui.value.copy(syncStatus = SyncStatus.SYNCING)
        cloudPushJob = viewModelScope.launch {
            delay(1500L)
            pushToCloudNow(silent = true)
        }
    }

    fun showToast(msg: String) {
        toastJob?.cancel()
        _ui.value = _ui.value.copy(toastMessage = msg)
        toastJob = viewModelScope.launch {
            delay(2400L)
            _ui.value = _ui.value.copy(toastMessage = null)
        }
    }

    // ==================== MULTI-USER ACCOUNT MANAGEMENT ====================

    fun createUserProfile(
        displayName: String,
        email: String,
        passcode: String,
        avatarColorHex: String
    ) {
        val cleanName = displayName.trim().ifBlank { "Athlete ${_ui.value.users.size + 1}" }
        viewModelScope.launch {
            val id = "u_${System.currentTimeMillis().toString(36)}"
            val entity = UserEntity(
                id = id,
                displayName = cleanName,
                email = email.trim(),
                avatarColorHex = avatarColorHex,
                passcode = passcode.trim(),
                createdAt = System.currentTimeMillis(),
                isActive = true
            )
            dao.upsertUser(entity)
            dao.setActiveUser(id)
            val freshState = createInitialStateForRegimen(DefaultPlanBuilder.getDefaultRegimen())
            dao.upsertUserState(
                UserStateEntity(id, JsonStateCodec.encodeState(freshState), freshState.lastModified)
            )
            val allUsers = dao.getAllUsers().map { it.toProfile() }
            val plan = rebuildPlanFromState(freshState)
            _ui.value = _ui.value.copy(
                users = allUsers,
                activeUser = entity.toProfile(),
                state = freshState,
                plan = plan,
                syncStatus = SyncStatus.LOCAL_SAVED
            )
            showToast("Signed in as $cleanName ✓")
        }
    }

    fun switchUserProfile(userId: String, enteredPasscode: String = ""): Boolean {
        val target = _ui.value.users.firstOrNull { it.id == userId } ?: return false
        if (target.passcode.isNotBlank() && target.passcode != enteredPasscode.trim()) {
            showToast("Incorrect PIN for ${target.displayName}")
            return false
        }
        viewModelScope.launch {
            dao.setActiveUser(userId)
            val loaded = loadOrInitState(userId)
            val plan = rebuildPlanFromState(loaded)
            val fixed = recalcShoesOnState(loaded, plan)
            _ui.value = _ui.value.copy(
                activeUser = target,
                state = fixed,
                plan = plan,
                syncStatus = if (fixed.firebase.enabled && fixed.firebase.idToken.isNotBlank()) {
                    SyncStatus.CLOUD_SYNCED
                } else SyncStatus.LOCAL_SAVED
            )
            showToast("Switched to ${target.displayName} ✓")
        }
        return true
    }

    fun deleteUserProfile(userId: String) {
        val users = _ui.value.users
        if (users.size <= 1) {
            showToast("Cannot delete the only profile")
            return
        }
        viewModelScope.launch {
            dao.deleteUser(userId)
            dao.deleteUserState(userId)
            val remaining = dao.getAllUsers()
            val nextActive = remaining.first()
            dao.setActiveUser(nextActive.id)
            val loaded = loadOrInitState(nextActive.id)
            val plan = rebuildPlanFromState(loaded)
            val fixed = recalcShoesOnState(loaded, plan)
            _ui.value = _ui.value.copy(
                users = remaining.map { it.toProfile() },
                activeUser = nextActive.toProfile(),
                state = fixed,
                plan = plan
            )
            showToast("Profile removed")
        }
    }

    // ==================== CUSTOM REGIMENS / PLANS ====================

    fun createAndActivateCustomRegimen(
        name: String,
        raceName: String,
        templateType: String,
        startDateIso: String,
        totalWeeks: Int,
        baseVdot: Double,
        targetLossPerWeek: Double
    ) {
        val newRegimen = DefaultPlanBuilder.createCustomRegimen(
            name = name,
            raceName = raceName,
            templateType = templateType,
            startDateIso = startDateIso,
            totalWeeks = totalWeeks,
            baseVdot = baseVdot,
            targetLossPerWeek = targetLossPerWeek
        )
        mutateState(rebuildPlan = true, recalcShoes = true, toast = "Created \"${newRegimen.name}\" ✓") { st ->
            st.copy(
                regimens = st.regimens + newRegimen,
                activeRegimenId = newRegimen.id,
                wk = 1,
                di = 0,
                audWk = 1,
                tt = st.tt.copy(on = false, vdot = baseVdot)
            )
        }
    }

    fun switchRegimen(regimenId: String) {
        val reg = _ui.value.state.regimens.firstOrNull { it.id == regimenId } ?: return
        val slot = computeTodaySlot(reg)
        mutateState(rebuildPlan = true, recalcShoes = true, toast = "Switched to ${reg.name}") { st ->
            st.copy(
                activeRegimenId = reg.id,
                wk = slot.first,
                di = slot.second,
                audWk = slot.first
            )
        }
    }

    fun deleteRegimen(regimenId: String) {
        val regs = _ui.value.state.regimens
        val target = regs.firstOrNull { it.id == regimenId } ?: return
        if (target.isBuiltInDefault || regs.size <= 1) {
            showToast("Default flagship regimen cannot be deleted")
            return
        }
        mutateState(rebuildPlan = true, recalcShoes = true, toast = "Deleted ${target.name}") { st ->
            val nextRegs = st.regimens.filterNot { it.id == regimenId }
            st.copy(
                regimens = nextRegs,
                activeRegimenId = nextRegs.first().id,
                wk = 1,
                di = 0
            )
        }
    }

    // ==================== NAVIGATION, THEME, WEIGH-IN ====================

    fun toggleTheme() = mutateState { st ->
        st.copy(theme = if (st.theme == "dark") "light" else "dark")
    }

    fun selectTab(tab: String) = mutateState { it.copy(tab = tab) }

    fun selectWeek(week: Int) = mutateState { st ->
        st.copy(wk = week.coerceIn(1, _ui.value.plan.size), di = 0)
    }

    fun prevWeek() = selectWeek(_ui.value.state.wk - 1)
    fun nextWeek() = selectWeek(_ui.value.state.wk + 1)

    fun selectDayIndex(idx: Int) = mutateState { it.copy(di = idx) }

    fun jumpToDay(week: Int, dayIdx: Int) = mutateState { st ->
        st.copy(
            wk = week.coerceIn(1, _ui.value.plan.size),
            di = dayIdx,
            tab = "today"
        )
    }

    fun setDoubleDaySeg(seg: String) = mutateState { it.copy(seg = seg) }

    fun setRunMode(mode: String) = mutateState { it.copy(mode = mode) }

    fun toggleRpeMode() = mutateState { it.copy(rpe = !it.rpe) }

    fun setWeighInForDate(isoDate: String, value: String) {
        val clean = value.trim()
        mutateState { st ->
            val next = st.weights.toMutableMap()
            if (clean.isEmpty()) next.remove(isoDate) else next[isoDate] = clean
            st.copy(weights = next)
        }
        val lbs = clean.toDoubleOrNull()
        if (lbs != null && lbs > 50.0 && _ui.value.healthConnectGranted) {
            viewModelScope.launch { healthConnect.writeWeighIn(isoDate, lbs) }
        }
    }

    // ==================== RUNNING LOGS, W8 TT, W14 RACE DAY ====================

    fun toggleRunDone() {
        val cur = _ui.value
        val d = cur.getCurDay()
        val log = cur.getDayLog(d.iso)
        val nowDone = !log.runDone
        val nextDist = if (nowDone && log.actDist.isBlank() && d.run != null) {
            d.run.mi.toString()
        } else log.actDist
        mutateState(
            recalcShoes = true,
            toast = if (nowDone) "Run marked complete ✓" else "Run marked incomplete"
        ) { st ->
            val nextLogs = st.logs.toMutableMap()
            nextLogs[d.iso] = log.copy(runDone = nowDone, actDist = nextDist)
            st.copy(logs = nextLogs)
        }
        if (nowDone && _ui.value.healthConnectGranted && d.run != null) {
            val dist = nextDist.toDoubleOrNull() ?: d.run.mi
            val durMin = VdotEngine.parseRunTimeMin(log.actTime) ?: (dist * 11.5)
            viewModelScope.launch {
                healthConnect.writeRunWorkout(
                    isoDate = d.iso,
                    title = d.run.title,
                    distMi = dist,
                    durationMin = durMin,
                    isTreadmill = (log.actSurf == "Treadmill" || cur.state.mode == "tm")
                )
            }
        }
    }

    fun fillPlannedRun() {
        val cur = _ui.value
        val d = cur.getCurDay()
        val run = d.run ?: return
        val log = cur.getDayLog(d.iso)
        mutateState(recalcShoes = true, toast = "Filled planned distance") { st ->
            val nextLogs = st.logs.toMutableMap()
            nextLogs[d.iso] = log.copy(
                actDist = run.mi.toString(),
                actSurf = log.actSurf.ifBlank { if (st.mode == "tm") "Treadmill" else "Road" }
            )
            st.copy(logs = nextLogs)
        }
    }

    fun updatePostRunField(
        actDist: String? = null,
        actTime: String? = null,
        actHr: String? = null,
        actElev: String? = null,
        actRpe: String? = null,
        actSurf: String? = null,
        shoeId: String? = null,
        runNote: String? = null
    ) {
        val d = _ui.value.getCurDay()
        val log = _ui.value.getDayLog(d.iso)
        val shouldRecalc = actDist != null || shoeId != null
        mutateState(recalcShoes = shouldRecalc) { st ->
            val nextLogs = st.logs.toMutableMap()
            nextLogs[d.iso] = log.copy(
                actDist = actDist ?: log.actDist,
                actTime = actTime ?: log.actTime,
                actHr = actHr ?: log.actHr,
                actElev = actElev ?: log.actElev,
                actRpe = actRpe ?: log.actRpe,
                actSurf = actSurf ?: log.actSurf,
                shoeId = shoeId ?: log.shoeId,
                runNote = runNote ?: log.runNote
            )
            st.copy(logs = nextLogs)
        }
    }

    fun toggleFeelChip(chip: String) {
        val d = _ui.value.getCurDay()
        val log = _ui.value.getDayLog(d.iso)
        val list = log.actFeel.toMutableList()
        if (list.contains(chip)) list.remove(chip) else list.add(chip)
        mutateState { st ->
            val nextLogs = st.logs.toMutableMap()
            nextLogs[d.iso] = log.copy(actFeel = list)
            st.copy(logs = nextLogs)
        }
    }

    fun saveLiveGpsRun() {
        val gps = liveGpsState.value
        val d = _ui.value.getCurDay()
        val targetIso = gps.targetIsoDate.ifBlank { d.iso }
        val distStr = String.format(Locale.US, "%.2f", gps.distanceMi)
        val timeStr = VdotEngine.fmtHMSSeconds(gps.elapsedSec)
        val elevStr = if (gps.elevGainFt >= 1.0) gps.elevGainFt.roundToInt().toString() else ""
        val log = _ui.value.getDayLog(targetIso)
        GpsRunTrackerService.stop(app)

        mutateState(recalcShoes = true, toast = "GPS Run saved ($distStr mi in $timeStr) ✓") { st ->
            val nextLogs = st.logs.toMutableMap()
            nextLogs[targetIso] = log.copy(
                runDone = true,
                actDist = distStr,
                actTime = timeStr,
                actElev = elevStr.ifBlank { log.actElev },
                actSurf = log.actSurf.ifBlank { "Road" },
                routePoints = gps.points
            )
            st.copy(logs = nextLogs)
        }
    }

    fun recalcVdotFrom5k(timeStr: String) {
        val v = VdotEngine.calcVDOT(timeStr)
        if (v == null) {
            showToast("Enter valid 5K time (e.g. 30:30)")
            return
        }
        mutateState(rebuildPlan = true, toast = "Earned VDOT $v — W9–W14 updated!") { st ->
            st.copy(tt = st.tt.copy(on = true, time = timeStr.trim(), vdot = v))
        }
    }

    fun resetVdotToBaseline() {
        val baseV = _ui.value.activeRegimen.baseVdot
        mutateState(rebuildPlan = true, toast = "Reset to Baseline VDOT 32–33") { st ->
            st.copy(tt = st.tt.copy(on = false, time = "", vdot = baseV))
        }
    }

    fun setEasyGuardrail(enabled: Boolean) {
        mutateState(rebuildPlan = true) { st ->
            st.copy(tt = st.tt.copy(cap = enabled))
        }
    }

    fun setRaceDayManualVdot(vdot: Double?) = mutateState { st ->
        st.copy(raceDay = st.raceDay.copy(manualVdot = vdot))
    }

    fun setRaceDayNegativeSplit(negative: Boolean) = mutateState { st ->
        st.copy(raceDay = st.raceDay.copy(negativeSplit = negative))
    }

    fun toggleGearChecklistItem(idx: Int) = mutateState { st ->
        val next = st.raceDay.gearChecked.toMutableMap()
        next[idx] = !(next[idx] ?: false)
        st.copy(raceDay = st.raceDay.copy(gearChecked = next))
    }

    // ==================== EDIT / ADD / DELETE / MOVE SESSIONS ====================

    fun saveEditedRun(
        title: String,
        mi: Double,
        dur: String,
        ceil: String,
        brief: String,
        splitsText: String
    ) {
        val d = _ui.value.getCurDay()
        val base = d.run ?: RunSession("CUSTOM", "#22c55e", "Custom Run", 3.0, "35m", "<=12:05/mi")
        val parsedSplits = splitsText.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                val p = line.split("|").map { it.trim() }
                RunSplit(p.getOrElse(0) { "" }, p.getOrElse(1) { "" }, p.getOrElse(2) { "RUN" })
            }
        val updated = base.copy(
            title = title.trim().ifBlank { base.title },
            mi = if (mi > 0.0) mi else base.mi,
            dur = dur.trim().ifBlank { base.dur },
            ceil = ceil.trim(),
            brief = brief.trim(),
            splits = parsedSplits.ifEmpty { base.splits }
        )
        mutateState(recalcShoes = true, toast = "Run updated ✓") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: DayOverride()
            ovr[d.iso] = curOv.copy(hasRunOverride = true, run = updated)
            st.copy(ovr = ovr)
        }
    }

    fun restoreDefaultRun() {
        val d = _ui.value.getCurDay()
        mutateState(recalcShoes = true, toast = "Run restored to default") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: return@mutateState st
            val nextOv = curOv.copy(hasRunOverride = false, run = null)
            if (!nextOv.hasRunOverride && !nextOv.hasLiftOverride) ovr.remove(d.iso) else ovr[d.iso] = nextOv
            st.copy(ovr = ovr)
        }
    }

    fun deleteRunFromDay() {
        val d = _ui.value.getCurDay()
        mutateState(recalcShoes = true, toast = "Run removed from ${d.name}") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: DayOverride()
            ovr[d.iso] = curOv.copy(hasRunOverride = true, run = null)
            st.copy(ovr = ovr)
        }
    }

    fun addRunToDay() {
        val d = _ui.value.getCurDay()
        val added = RunSession(
            type = "EASY RUN",
            col = "#eab308",
            title = "3mi Easy Run",
            mi = 3.0,
            dur = "36m–40m",
            ceil = "<=12:05/mi",
            brief = "Added easy aerobic run.",
            splits = listOf(RunSplit("3.0mi Easy <=12:05/mi", "0:00–36:15 • Conversational", "EASY")),
            bars = listOf(35, 35, 35)
        )
        mutateState(recalcShoes = true, toast = "Run added to ${d.name}") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: DayOverride()
            ovr[d.iso] = curOv.copy(hasRunOverride = true, run = added)
            st.copy(ovr = ovr, seg = "run")
        }
    }

    fun addLiftToDay() {
        val d = _ui.value.getCurDay()
        val added = DefaultPlanBuilder.getUpperA(d.w)
        mutateState(toast = "Lift added to ${d.name}") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: DayOverride()
            ovr[d.iso] = curOv.copy(hasLiftOverride = true, lift = added)
            st.copy(ovr = ovr, seg = "lift")
        }
    }

    fun restoreDefaultLift() {
        val d = _ui.value.getCurDay()
        mutateState(toast = "Lift restored to default") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: return@mutateState st
            val nextOv = curOv.copy(hasLiftOverride = false, lift = null)
            if (!nextOv.hasRunOverride && !nextOv.hasLiftOverride) ovr.remove(d.iso) else ovr[d.iso] = nextOv
            st.copy(ovr = ovr)
        }
    }

    fun deleteLiftFromDay() {
        val d = _ui.value.getCurDay()
        mutateState(toast = "Lift removed from ${d.name}") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: DayOverride()
            ovr[d.iso] = curOv.copy(hasLiftOverride = true, lift = null)
            st.copy(ovr = ovr)
        }
    }

    fun restoreWholeDay() {
        val d = _ui.value.getCurDay()
        mutateState(recalcShoes = true, toast = "Day restored to default") { st ->
            val ovr = st.ovr.toMutableMap()
            ovr.remove(d.iso)
            st.copy(ovr = ovr)
        }
    }

    fun moveSession(kind: String, targetWeek: Int, targetRawDi: Int, swapOnConflict: Boolean) {
        val cur = _ui.value
        val src = cur.getCurDay()
        if (targetWeek == src.w && targetRawDi == src.di) return
        val dst = cur.getDay(targetWeek, targetRawDi)

        mutateState(recalcShoes = true, toast = "Moved to W$targetWeek ${DefaultPlanBuilder.DAY_NAMES[targetRawDi]} ✓") { st ->
            val ovr = st.ovr.toMutableMap()
            val srcOv = ovr[src.iso] ?: DayOverride()
            val dstOv = ovr[dst.iso] ?: DayOverride()
            if (kind == "run") {
                ovr[dst.iso] = dstOv.copy(hasRunOverride = true, run = src.run)
                ovr[src.iso] = srcOv.copy(
                    hasRunOverride = true,
                    run = if (dst.run != null && swapOnConflict) dst.run else null
                )
            } else {
                ovr[dst.iso] = dstOv.copy(hasLiftOverride = true, lift = src.lift)
                ovr[src.iso] = srcOv.copy(
                    hasLiftOverride = true,
                    lift = if (dst.lift != null && swapOnConflict) dst.lift else null
                )
            }
            val nextState = st.copy(ovr = ovr, wk = targetWeek, seg = kind)
            val visIdx = AppUiState(state = nextState, plan = cur.plan)
                .getVisibleDays(targetWeek)
                .indexOfFirst { it.di == targetRawDi }
                .coerceAtLeast(0)
            nextState.copy(di = visIdx)
        }
    }

    // ==================== STRENGTH, SWAPS, SETS & REST TIMER ====================

    fun saveExercise(
        editIdx: Int,
        name: String,
        role: String,
        grp: String,
        sets: Int,
        reps: String,
        rest: Int,
        autoBackOff: Boolean
    ) {
        val d = _ui.value.getCurDay()
        val lift = d.lift ?: return
        if (lift.mob) return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            showToast("Enter an exercise name")
            return
        }
        val list = lift.ex.toMutableList()
        val spec = ExerciseSpec(
            id = if (editIdx in list.indices) list[editIdx].id else "cx_${System.currentTimeMillis().toString(36)}",
            name = cleanName,
            role = role.trim().ifBlank { "Hypertrophy" },
            sets = sets.coerceIn(1, 12),
            reps = reps.trim().ifBlank { "10-12" },
            rpe = "8",
            rest = rest.coerceAtLeast(30),
            bo = autoBackOff,
            grp = grp.ifBlank { "hPush" }
        )
        if (editIdx in list.indices) list[editIdx] = spec else list.add(spec)
        mutateState(toast = if (editIdx >= 0) "Exercise updated ✓" else "Exercise added ✓") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: DayOverride()
            ovr[d.iso] = curOv.copy(hasLiftOverride = true, lift = lift.copy(ex = list))
            st.copy(ovr = ovr)
        }
    }

    fun addSetToExercise(exIdx: Int) {
        val d = _ui.value.getCurDay()
        val lift = d.lift ?: return
        if (lift.mob || exIdx !in lift.ex.indices) return
        val ex = lift.ex[exIdx]
        if (ex.sets >= 12) {
            showToast("Max 12 sets per exercise")
            return
        }
        val newSetIdx = ex.sets
        val updatedEx = ex.copy(sets = ex.sets + 1)
        val list = lift.ex.toMutableList().apply { this[exIdx] = updatedEx }
        val log = _ui.value.getDayLog(d.iso)

        mutateState(toast = "Set ${newSetIdx + 1} added") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: DayOverride()
            ovr[d.iso] = curOv.copy(hasLiftOverride = true, lift = lift.copy(ex = list))

            val nextLogs = st.logs.toMutableMap()
            val nextSets = log.sets.toMutableMap()
            val newKey = "${ex.id}_$newSetIdx"
            val existing = nextSets[newKey]
            if (existing == null || existing.lbs.isBlank()) {
                val prefillLbs = when {
                    ex.bo -> {
                        val top = nextSets["${ex.id}_0"]?.lbs?.toDoubleOrNull()
                        if (top != null && top > 0.0) (((top * 0.85) / 5.0).roundToInt() * 5).toString() else ""
                    }
                    else -> nextSets["${ex.id}_${newSetIdx - 1}"]?.lbs.orEmpty()
                }
                if (prefillLbs.isNotBlank()) {
                    nextSets[newKey] = (existing ?: SetLog()).copy(lbs = prefillLbs)
                }
            }
            nextLogs[d.iso] = log.copy(sets = nextSets)
            st.copy(ovr = ovr, logs = nextLogs)
        }
    }

    fun removeLastSetFromExercise(exIdx: Int) {
        val d = _ui.value.getCurDay()
        val lift = d.lift ?: return
        if (lift.mob || exIdx !in lift.ex.indices) return
        val ex = lift.ex[exIdx]
        if (ex.sets <= 1) return
        val removedIdx = ex.sets - 1
        val updatedEx = ex.copy(sets = ex.sets - 1)
        val list = lift.ex.toMutableList().apply { this[exIdx] = updatedEx }
        val log = _ui.value.getDayLog(d.iso)

        mutateState(toast = "Removed set ${removedIdx + 1}") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: DayOverride()
            ovr[d.iso] = curOv.copy(hasLiftOverride = true, lift = lift.copy(ex = list))

            val nextLogs = st.logs.toMutableMap()
            val nextSets = log.sets.toMutableMap()
            nextSets.remove("${ex.id}_$removedIdx")
            nextLogs[d.iso] = log.copy(sets = nextSets)
            st.copy(ovr = ovr, logs = nextLogs)
        }
    }

    fun deleteExercise(idx: Int) {
        val d = _ui.value.getCurDay()
        val lift = d.lift ?: return
        if (idx !in lift.ex.indices) return
        val list = lift.ex.toMutableList().apply { removeAt(idx) }
        mutateState(toast = "Exercise deleted") { st ->
            val ovr = st.ovr.toMutableMap()
            val curOv = ovr[d.iso] ?: DayOverride()
            ovr[d.iso] = curOv.copy(hasLiftOverride = true, lift = lift.copy(ex = list))
            st.copy(ovr = ovr)
        }
    }

    fun selectExerciseSwap(exId: String, selection: String) {
        val d = _ui.value.getCurDay()
        val log = _ui.value.getDayLog(d.iso)
        mutateState { st ->
            val nextLogs = st.logs.toMutableMap()
            val nextSwaps = log.swaps.toMutableMap()
            nextSwaps[exId] = if (selection == "__custom__") {
                SwapState(isCustom = true, custom = log.swaps[exId]?.custom.orEmpty())
            } else {
                SwapState(isCustom = false, name = selection, custom = "")
            }
            nextLogs[d.iso] = log.copy(swaps = nextSwaps)
            st.copy(logs = nextLogs)
        }
    }

    fun setCustomExerciseName(exId: String, customName: String) {
        val d = _ui.value.getCurDay()
        val log = _ui.value.getDayLog(d.iso)
        mutateState { st ->
            val nextLogs = st.logs.toMutableMap()
            val nextSwaps = log.swaps.toMutableMap()
            nextSwaps[exId] = SwapState(isCustom = true, custom = customName)
            nextLogs[d.iso] = log.copy(swaps = nextSwaps)
            st.copy(logs = nextLogs)
        }
    }

    fun updateSetField(ex: ExerciseSpec, setIdx: Int, lbs: String? = null, reps: String? = null) {
        val d = _ui.value.getCurDay()
        val log = _ui.value.getDayLog(d.iso)
        mutateState { st ->
            val nextLogs = st.logs.toMutableMap()
            val nextSets = log.sets.toMutableMap()
            val key = "${ex.id}_$setIdx"
            val curSet = nextSets[key] ?: SetLog()
            nextSets[key] = curSet.copy(
                lbs = lbs ?: curSet.lbs,
                reps = reps ?: curSet.reps
            )
            // Auto -15% back-offs rounded to nearest 5 lbs when Top Set lbs changes
            if (lbs != null && setIdx == 0 && ex.bo) {
                val top = lbs.toDoubleOrNull()
                if (top != null && top > 0.0) {
                    val boWt = (((top * 0.85) / 5.0).roundToInt() * 5).toString()
                    for (i in 1 until ex.sets) {
                        val bk = "${ex.id}_$i"
                        val prev = nextSets[bk] ?: SetLog()
                        nextSets[bk] = prev.copy(lbs = boWt)
                    }
                }
            }
            nextLogs[d.iso] = log.copy(sets = nextSets)
            st.copy(logs = nextLogs)
        }
    }

    fun toggleSetDone(ex: ExerciseSpec, setIdx: Int) {
        val d = _ui.value.getCurDay()
        val log = _ui.value.getDayLog(d.iso)
        val key = "${ex.id}_$setIdx"
        val curSet = log.sets[key] ?: SetLog()
        val nowDone = !curSet.done
        mutateState { st ->
            val nextLogs = st.logs.toMutableMap()
            val nextSets = log.sets.toMutableMap()
            nextSets[key] = curSet.copy(done = nowDone)
            nextLogs[d.iso] = log.copy(sets = nextSets)
            st.copy(logs = nextLogs)
        }
        if (nowDone) {
            RestTimerService.start(app, ex.rest.coerceAtLeast(30))
        }
    }

    fun toggleMobilityItem(idx: Int) {
        val d = _ui.value.getCurDay()
        val log = _ui.value.getDayLog(d.iso)
        mutateState { st ->
            val nextLogs = st.logs.toMutableMap()
            val nextMob = log.mob.toMutableMap()
            nextMob[idx] = !(nextMob[idx] ?: false)
            nextLogs[d.iso] = log.copy(mob = nextMob)
            st.copy(logs = nextLogs)
        }
    }

    fun startRestTimer(seconds: Int) = RestTimerService.start(app, seconds)
    fun adjustRestTimer(deltaSec: Int) = RestTimerService.adjust(app, deltaSec)
    fun skipRestTimer() = RestTimerService.skip(app)

    // ==================== SHOES, READINESS, COACH REPORT ====================

    fun saveShoe(editId: String?, name: String, currentMi: Double, maxMi: Double) {
        val cleanName = name.trim().ifBlank { "Running Shoe" }
        val maxVal = if (maxMi > 0.0) maxMi else 350.0
        mutateState(recalcShoes = true, toast = "Shoe saved ✓") { st ->
            val list = st.shoes.toMutableList()
            if (editId != null) {
                val idx = list.indexOfFirst { it.id == editId }
                if (idx >= 0) {
                    val existing = list[idx]
                    val loggedOnly = (existing.mi - existing.baseMi).coerceAtLeast(0.0)
                    val newBase = ((currentMi - loggedOnly) * 100.0).roundToInt() / 100.0
                    list[idx] = existing.copy(name = cleanName, baseMi = newBase, max = maxVal)
                }
            } else {
                list.add(
                    Shoe(
                        id = "sh_${System.currentTimeMillis().toString(36)}",
                        name = cleanName,
                        baseMi = currentMi,
                        mi = currentMi,
                        max = maxVal
                    )
                )
            }
            st.copy(shoes = list)
        }
    }

    fun deleteShoe(id: String) {
        if (_ui.value.state.shoes.size <= 1) return
        mutateState(recalcShoes = true, toast = "Shoe deleted") { st ->
            st.copy(shoes = st.shoes.filterNot { it.id == id })
        }
    }

    fun setAuditWeek(week: Int) = mutateState { it.copy(audWk = week) }

    fun setReadiness(sleep: Int? = null, joints: Int? = null) {
        mutateState { st ->
            val key = "w${st.audWk}"
            val cur = st.aud[key] ?: ReadinessAudit()
            val next = st.aud.toMutableMap()
            next[key] = cur.copy(
                s = sleep?.coerceIn(1, 5) ?: cur.s,
                j = joints?.coerceIn(1, 5) ?: cur.j
            )
            st.copy(aud = next)
        }
    }

    fun buildWeeklyCoachReport(): String {
        val cur = _ui.value
        val w = cur.state.audWk.coerceIn(1, cur.plan.size)
        val a = cur.state.aud["w$w"] ?: ReadinessAudit()
        val vdotTxt = if (cur.state.tt.on) {
            String.format(Locale.US, "%.1f", cur.state.tt.vdot)
        } else {
            "${cur.activeRegimen.baseVdot} (Baseline)"
        }
        val lines = mutableListOf(
            "HYBRID TRACKER — WEEK $w REPORT (${cur.activeRegimen.name})",
            "Athlete: ${cur.activeUser?.displayName ?: "Athlete"} | Sleep: ${a.s}/5 | Joints: ${a.j}/5 | VDOT: $vdotTxt"
        )
        for (i in 0 until 7) {
            val d = cur.getDay(w, i)
            val l = cur.getDayLog(d.iso)
            if (d.run != null) {
                val mi = cur.getRunActualMi(d, l)
                val pace = VdotEngine.calcActualPaceStr(l.actDist, l.actTime, l.actSurf.ifBlank { "Road" })
                val parts = buildString {
                    append("${d.name} ${d.date} [RUN] ${d.run.title} — ${if (l.runDone) "DONE" else "OPEN"}")
                    if (mi > 0.0) append(" | ${String.format(Locale.US, "%.2f", mi)}mi")
                    if (l.actTime.isNotBlank()) append(" in ${l.actTime} ($pace)")
                    if (l.actHr.isNotBlank()) append(" | HR ${l.actHr}")
                    if (l.runNote.isNotBlank()) append(" | ${l.runNote}")
                }
                lines.add(parts)
            }
            if (d.lift != null && !d.lift.mob) {
                var sc = 0
                var tot = 0
                d.lift.ex.forEach { ex ->
                    tot += ex.sets
                    for (s in 0 until ex.sets) {
                        if (l.sets["${ex.id}_$s"]?.done == true) sc++
                    }
                }
                lines.add("${d.name} ${d.date} [LIFT] ${d.lift.title} — $sc/$tot sets")
            }
        }
        return lines.joinToString("\n")
    }

    // ==================== SETTINGS: TRANSITIONS, TITLES, JSON BACKUP ====================

    fun updateTransitions(transform: (TransitionConfig) -> TransitionConfig) = mutateState { st ->
        st.copy(trans = transform(st.trans))
    }

    fun resetTransitions() = mutateState(toast = "Transition speeds reset") { st ->
        st.copy(trans = TransitionConfig())
    }

    fun setQuickEditMode(enabled: Boolean) = mutateState { it.copy(qeMode = enabled) }

    fun updateTitle(transform: (TitleConfig) -> TitleConfig) = mutateState { st ->
        st.copy(titles = transform(st.titles))
    }

    fun updateWeekTitle(weekNum: Int, label: String) = mutateState { st ->
        val next = st.wkTitles.toMutableMap()
        if (label.isBlank()) next.remove("w$weekNum") else next["w$weekNum"] = label
        st.copy(wkTitles = next)
    }

    fun resetTitles() = mutateState(toast = "All labels reset") { st ->
        st.copy(titles = TitleConfig(), wkTitles = emptyMap())
    }

    fun exportJsonString(): String = JsonStateCodec.encodeState(_ui.value.state)

    fun importJsonString(raw: String): Boolean {
        return try {
            val decoded = JsonStateCodec.decodeState(raw)
            mutateState(rebuildPlan = true, recalcShoes = true, toast = "Backup restored ✓") {
                decoded
            }
            true
        } catch (_: Exception) {
            showToast("Invalid JSON backup")
            false
        }
    }

    // ==================== INTERVALS.ICU SYNC ====================

    fun setIntervalsApiKey(key: String) = mutateState { st ->
        st.copy(intervals = st.intervals.copy(apiKey = key))
    }

    fun syncFromIntervalsIcu() {
        val cur = _ui.value
        val key = cur.state.intervals.apiKey.trim()
        val reg = cur.activeRegimen
        if (key.isEmpty()) {
            showToast("Enter your Intervals.icu Personal API Key")
            return
        }
        viewModelScope.launch {
            _ui.value = _ui.value.copy(isIntervalsSyncing = true)
            val oldest = reg.startDateIso
            val newest = DefaultPlanBuilder.addDaysIso(reg.raceDateIso, 7)
            when (val res = intervalsClient.fetchRunActivities(key, oldest, newest)) {
                is IntervalsSyncResult.Error -> {
                    _ui.value = _ui.value.copy(isIntervalsSyncing = false)
                    showToast(res.message)
                }
                is IntervalsSyncResult.Success -> {
                    val acts = res.activities
                    val nowStamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                    mutateState(
                        recalcShoes = true,
                        toast = "Synced ${acts.size} run(s) from Intervals.icu ✓"
                    ) { st ->
                        val nextLogs = st.logs.toMutableMap()
                        val planDates = _ui.value.plan.flatMap { wk ->
                            (0 until 7).map { i ->
                                val d = _ui.value.getDay(wk.w, i)
                                d.iso to (d.run != null)
                            }
                        }.toMap()

                        for (act in acts) {
                            val existing = nextLogs[act.isoDate] ?: DayLog()
                            if (planDates[act.isoDate] == true) {
                                nextLogs[act.isoDate] = existing.copy(
                                    runDone = true,
                                    actDist = String.format(Locale.US, "%.2f", act.distanceMi),
                                    actTime = act.durationStr.ifBlank { existing.actTime },
                                    actHr = act.avgHr.ifBlank { existing.actHr },
                                    actElev = act.elevGainFt.ifBlank { existing.actElev },
                                    actSurf = act.surface,
                                    runNote = existing.runNote.ifBlank { "Synced from Intervals.icu: ${act.name}" },
                                    routePoints = act.routePoints.ifEmpty { existing.routePoints }
                                )
                            } else {
                                val extra = ExtraRunLog(
                                    id = act.id,
                                    title = act.name,
                                    distMi = act.distanceMi,
                                    timeStr = act.durationStr,
                                    hr = act.avgHr,
                                    elevFt = act.elevGainFt,
                                    surface = act.surface,
                                    source = "Intervals.icu",
                                    routePoints = act.routePoints
                                )
                                val updatedExtras = existing.extraRuns.filterNot { it.id == act.id } + extra
                                nextLogs[act.isoDate] = existing.copy(extraRuns = updatedExtras)
                            }
                        }
                        st.copy(
                            logs = nextLogs,
                            intervals = st.intervals.copy(lastSynced = nowStamp)
                        )
                    }
                    _ui.value = _ui.value.copy(isIntervalsSyncing = false)
                }
            }
        }
    }

    // ==================== ANDROID HEALTH CONNECT ====================

    fun refreshHealthConnectStatus() {
        viewModelScope.launch {
            val avail = healthConnect.isAvailable()
            val granted = if (avail) healthConnect.hasAllPermissions() else false
            _ui.value = _ui.value.copy(
                healthConnectAvailable = avail,
                healthConnectGranted = granted
            )
        }
    }

    fun getHealthConnectPermissions(): Set<String> = healthConnect.requiredPermissions

    fun syncWithHealthConnect() {
        val reg = _ui.value.activeRegimen
        viewModelScope.launch {
            _ui.value = _ui.value.copy(isHealthSyncing = true)
            val res = healthConnect.pullData(
                startIso = reg.startDateIso,
                endIso = DefaultPlanBuilder.addDaysIso(reg.raceDateIso, 7)
            )
            res.onSuccess { payload ->
                mutateState(
                    recalcShoes = true,
                    toast = "Health Connect: ${payload.weightsByDate.size} weigh-ins, ${payload.runs.size} runs synced ✓"
                ) { st ->
                    val nextWeights = st.weights.toMutableMap()
                    payload.weightsByDate.forEach { (k, v) -> nextWeights[k] = v }
                    val nextLogs = st.logs.toMutableMap()
                    payload.runs.forEach { r ->
                        val existing = nextLogs[r.isoDate] ?: DayLog()
                        nextLogs[r.isoDate] = existing.copy(
                            runDone = true,
                            actDist = if (r.distMi > 0.0) String.format(Locale.US, "%.2f", r.distMi) else existing.actDist,
                            actTime = r.durationStr.ifBlank { existing.actTime },
                            actHr = r.avgHr.ifBlank { existing.actHr },
                            routePoints = r.routePoints.ifEmpty { existing.routePoints }
                        )
                    }
                    st.copy(weights = nextWeights, logs = nextLogs)
                }
            }.onFailure { err ->
                showToast(err.message ?: "Health Connect sync failed")
            }
            _ui.value = _ui.value.copy(isHealthSyncing = false)
        }
    }

    // ==================== OPTIONAL FIREBASE CLOUD SYNC ====================

    fun updateFirebaseConfig(apiKey: String, projectId: String) = mutateState { st ->
        st.copy(firebase = st.firebase.copy(apiKey = apiKey.trim(), projectId = projectId.trim()))
    }

    fun signInFirebase(email: String, password: String, createAccount: Boolean) {
        val cfg = _ui.value.state.firebase
        if (cfg.apiKey.isBlank() || cfg.projectId.isBlank()) {
            showToast("Enter your Firebase Web API Key & Project ID first")
            return
        }
        viewModelScope.launch {
            _ui.value = _ui.value.copy(syncStatus = SyncStatus.SYNCING, syncMessage = "")
            val res = firebaseClient.signInWithEmailPassword(cfg.apiKey, email, password, createAccount)
            res.onSuccess { auth ->
                val updatedCfg = cfg.copy(
                    email = auth.email,
                    uid = auth.uid,
                    idToken = auth.idToken,
                    refreshToken = auth.refreshToken,
                    enabled = true
                )
                mutateState { st -> st.copy(firebase = updatedCfg) }
                // Apply lastModified Timestamp Overwrite Guard immediately on sign-in
                pullAndReconcileCloud(updatedCfg)
            }.onFailure { err ->
                _ui.value = _ui.value.copy(
                    syncStatus = SyncStatus.ERROR,
                    syncMessage = err.message ?: "Sign-in failed"
                )
                showToast(err.message ?: "Firebase sign-in failed")
            }
        }
    }

    private suspend fun pullAndReconcileCloud(cfg: FirebaseSyncConfig) {
        val localState = _ui.value.state
        val snapRes = firebaseClient.pullState(cfg)
        snapRes.onSuccess { snap ->
            val nowStamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
            if (snap != null) {
                val cloudState = runCatching { JsonStateCodec.decodeState(snap.payload) }.getOrNull()
                if (cloudState != null) {
                    val cloudHasData = JsonStateCodec.hasUserData(cloudState)
                    val localHasData = JsonStateCodec.hasUserData(localState)
                    if (snap.lastModified > localState.lastModified || (!localHasData && cloudHasData)) {
                        val merged = cloudState.copy(
                            firebase = cfg.copy(lastSynced = nowStamp),
                            lastModified = snap.lastModified
                        )
                        mutateState(rebuildPlan = true, recalcShoes = true, toast = "Cloud history pulled ✓") {
                            merged
                        }
                        _ui.value = _ui.value.copy(syncStatus = SyncStatus.CLOUD_SYNCED, syncMessage = "")
                        return
                    }
                }
            }
            pushToCloudNow(silent = false)
        }.onFailure { err ->
            _ui.value = _ui.value.copy(
                syncStatus = SyncStatus.ERROR,
                syncMessage = err.message ?: "Cloud pull failed"
            )
        }
    }

    fun pushToCloudNow(silent: Boolean = false) {
        val cur = _ui.value.state
        val cfg = cur.firebase
        if (!cfg.enabled || cfg.idToken.isBlank() || cfg.uid.isBlank()) return
        viewModelScope.launch {
            _ui.value = _ui.value.copy(syncStatus = SyncStatus.SYNCING, syncMessage = "")
            val res = firebaseClient.pushState(cfg, cur)
            res.onSuccess {
                val nowStamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                val next = cur.copy(firebase = cfg.copy(lastSynced = nowStamp))
                _ui.value = _ui.value.copy(
                    state = next,
                    syncStatus = SyncStatus.CLOUD_SYNCED,
                    syncMessage = ""
                )
                _ui.value.activeUser?.id?.let { uid ->
                    withContext(Dispatchers.IO) {
                        dao.upsertUserState(UserStateEntity(uid, JsonStateCodec.encodeState(next), next.lastModified))
                    }
                }
                if (!silent) showToast("Cloud Synced ✓")
            }.onFailure { err ->
                _ui.value = _ui.value.copy(
                    syncStatus = SyncStatus.ERROR,
                    syncMessage = err.message ?: "Sync failed"
                )
                if (!silent) showToast(err.message ?: "Cloud sync failed")
            }
        }
    }

    fun signOutFirebase() {
        mutateState(toast = "Signed out of Cloud Sync (local data kept)") { st ->
            st.copy(
                firebase = st.firebase.copy(
                    email = "",
                    uid = "",
                    idToken = "",
                    refreshToken = "",
                    enabled = false
                )
            )
        }
        _ui.value = _ui.value.copy(syncStatus = SyncStatus.LOCAL_SAVED, syncMessage = "")
    }

    // ==================== GOOGLE SINGLE SIGN-ON (SSO) ====================

    fun saveGoogleWebClientId(clientId: String) {
        val clean = clientId.trim().replace("\n", "").replace(" ", "")
        googleAuth.saveWebClientId(clean)
        _ui.value = _ui.value.copy(googleWebClientId = clean, googleAuthError = "")
        if (clean.isNotBlank()) showToast("Google Web Client ID saved ✓")
    }

    fun signInWithGoogle(activityContext: Context, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(isGoogleSigningIn = true, googleAuthError = "")
            val currentFbCfg = _ui.value.state.firebase
            val res = googleAuth.signInWithGoogle(activityContext, _ui.value.googleWebClientId)
            res.onSuccess { info ->
                // Find existing Google-linked or matching-email profile, or create a new isolated profile
                val existing = dao.findByGoogleSubject(info.googleSubject)
                    ?: dao.findByEmail(info.email)

                val entity = if (existing != null) {
                    existing.copy(
                        displayName = info.displayName,
                        email = info.email,
                        authProvider = "GOOGLE",
                        googleSubject = info.googleSubject,
                        photoUrl = info.photoUrl,
                        isActive = true
                    )
                } else {
                    UserEntity(
                        id = "g_${info.googleSubject.take(18)}",
                        displayName = info.displayName,
                        email = info.email,
                        avatarColorHex = "#4285F4",
                        passcode = "",
                        createdAt = System.currentTimeMillis(),
                        isActive = true,
                        authProvider = "GOOGLE",
                        googleSubject = info.googleSubject,
                        photoUrl = info.photoUrl
                    )
                }

                dao.upsertUser(entity)
                dao.setActiveUser(entity.id)
                var loaded = loadOrInitState(entity.id)

                // Carry over Firebase project settings if the active profile already configured them
                if (loaded.firebase.apiKey.isBlank() && currentFbCfg.apiKey.isNotBlank()) {
                    loaded = loaded.copy(
                        firebase = loaded.firebase.copy(
                            apiKey = currentFbCfg.apiKey,
                            projectId = currentFbCfg.projectId
                        )
                    )
                }

                val allUsers = dao.getAllUsers().map { it.toProfile() }
                val plan = rebuildPlanFromState(loaded)
                val fixed = recalcShoesOnState(loaded, plan)

                _ui.value = _ui.value.copy(
                    isGoogleSigningIn = false,
                    googleAuthError = "",
                    users = allUsers,
                    activeUser = entity.toProfile(),
                    state = fixed,
                    plan = plan,
                    syncStatus = if (fixed.firebase.enabled && fixed.firebase.idToken.isNotBlank()) {
                        SyncStatus.CLOUD_SYNCED
                    } else SyncStatus.LOCAL_SAVED
                )
                showToast("Signed in with Google as ${info.displayName} ✓")
                onComplete()

                // Auto-exchange Google ID Token into Firebase Auth + Firestore Cloud Sync if configured
                val fbCfg = fixed.firebase
                if (fbCfg.apiKey.isNotBlank() && fbCfg.projectId.isNotBlank()) {
                    _ui.value = _ui.value.copy(syncStatus = SyncStatus.SYNCING, syncMessage = "")
                    val fbRes = firebaseClient.signInWithGoogleIdToken(fbCfg.apiKey, info.idToken)
                    fbRes.onSuccess { auth ->
                        val updatedCfg = fbCfg.copy(
                            email = auth.email.ifBlank { info.email },
                            uid = auth.uid,
                            idToken = auth.idToken,
                            refreshToken = auth.refreshToken,
                            enabled = true
                        )
                        mutateState { st -> st.copy(firebase = updatedCfg) }
                        pullAndReconcileCloud(updatedCfg)
                    }.onFailure { err ->
                        _ui.value = _ui.value.copy(
                            syncStatus = SyncStatus.ERROR,
                            syncMessage = err.message ?: "Firebase Google sync failed"
                        )
                    }
                }
            }.onFailure { err ->
                val msg = err.message ?: "Google Sign-In failed"
                _ui.value = _ui.value.copy(isGoogleSigningIn = false, googleAuthError = msg)
                showToast(msg.take(90))
            }
        }
    }

    fun signOutGoogle(context: Context) {
        viewModelScope.launch {
            googleAuth.clearCredentialState(context)
            if (_ui.value.state.firebase.enabled) {
                signOutFirebase()
            } else {
                showToast("Google credential cleared (local profile kept)")
            }
        }
    }

    private fun UserEntity.toProfile() = UserProfile(
        id = id,
        displayName = displayName,
        email = email,
        avatarColorHex = avatarColorHex,
        passcode = passcode,
        createdAt = createdAt,
        authProvider = authProvider,
        googleSubject = googleSubject,
        photoUrl = photoUrl
    )
}
