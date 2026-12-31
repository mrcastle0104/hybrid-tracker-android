package com.hybridtracker.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hybridtracker.app.domain.DefaultPlanBuilder
import com.hybridtracker.app.domain.RaceDayEngine
import com.hybridtracker.app.domain.VdotEngine
import com.hybridtracker.app.model.*
import com.hybridtracker.app.ui.components.*
import com.hybridtracker.app.ui.theme.LocalHybridColors
import com.hybridtracker.app.ui.theme.parseHexColor
import com.hybridtracker.app.viewmodel.AppUiState
import com.hybridtracker.app.viewmodel.HybridTrackerViewModel
import java.util.Locale
import kotlin.math.max
import kotlinx.coroutines.delay

@Composable
fun TodayScreen(
    ui: AppUiState,
    vm: HybridTrackerViewModel,
    onOpenEditRun: () -> Unit,
    onOpenMove: (String) -> Unit,
    onOpenAddExercise: () -> Unit,
    onOpenEditExercise: (Int) -> Unit,
    onOpenPlateCalc: (Double) -> Unit,
    onStartLiveGps: (String, String) -> Unit,
    onQuickEdit: (String) -> Unit
) {
    val c = LocalHybridColors.current
    val curDay = ui.getCurDay()
    val visibleDays = ui.getVisibleDays(ui.state.wk)
    val navMs = (ui.state.trans.nav * ui.state.trans.mult).toInt().coerceAtLeast(1)
    val segMs = (ui.state.trans.seg * ui.state.trans.mult).toInt().coerceAtLeast(1)
    val accMs = (ui.state.trans.acc * ui.state.trans.mult).toInt().coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 2-Line Race Countdown Banner (matching web app video layout)
        val raceDateNice = DefaultPlanBuilder.fmtShortDate(ui.activeRegimen.raceDateIso).uppercase(Locale.US)
        val raceYear = ui.activeRegimen.raceDateIso.take(4)
        HybridCard(contentPadding = 12.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${ui.activeRegimen.raceName} · $raceDateNice, $raceYear",
                    color = c.sub,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = "${ui.daysToRace} Days Out",
                    color = c.txt,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }

        // Day Selector Pills with tactile pressScale & smooth highlight
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            visibleDays.forEachIndexed { idx, d ->
                val selected = idx == ui.state.di.coerceIn(0, (visibleDays.size - 1).coerceAtLeast(0))
                val dLog = ui.getDayLog(d.iso)
                val shape = RoundedCornerShape(11.dp)
                val bgCol by animateColorAsState(
                    targetValue = if (selected) c.ind else c.card,
                    animationSpec = tween(180, easing = HybridEase),
                    label = "day_bg"
                )
                val bdrCol by animateColorAsState(
                    targetValue = if (selected) c.indL else c.bdr,
                    animationSpec = tween(180, easing = HybridEase),
                    label = "day_bdr"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(bgCol)
                        .border(1.dp, bdrCol, shape)
                        .pressScale(0.96f) { vm.selectDayIndex(idx) }
                        .padding(vertical = 6.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = d.name,
                        color = if (selected) Color.White else c.txt,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = d.date,
                        color = if (selected) Color.White.copy(alpha = 0.85f) else c.sub,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.height(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (d.run != null) {
                            val dotCol = if (dLog.runDone) c.grn else parseHexColor(d.run.col, c.grn)
                            Box(Modifier.size(5.dp).clip(CircleShape).background(dotCol))
                        }
                        if (d.lift != null) {
                            Box(Modifier.size(5.dp).clip(CircleShape).background(if (selected) Color.White else c.indL))
                        }
                    }
                }
            }
        }

        // Morning Weigh-In Bar with Expandable Sat/Sun Weekend Weigh-Ins
        WeighInBarCard(
            ui = ui,
            curDay = curDay,
            vm = vm,
            onQuickEdit = { onQuickEdit("weighInLbl") }
        )

        // Directional Day / Week Slide Transition (slideInR / slideInL matching web app CSS)
        val dayKey = curDay.w * 10 + curDay.di
        AnimatedContent(
            targetState = dayKey,
            transitionSpec = {
                val forward = targetState >= initialState
                val offsetPx = { fullWidth: Int ->
                    val dist = (fullWidth * 0.08f).toInt().coerceAtLeast(24)
                    if (forward) dist else -dist
                }
                (slideInHorizontally(tween(navMs, easing = HybridEase), offsetPx) +
                    fadeIn(tween(navMs, easing = HybridEase))) togetherWith
                    (slideOutHorizontally(tween((navMs * 0.65f).toInt().coerceAtLeast(1), easing = HybridEase)) { fullWidth ->
                        val dist = (fullWidth * 0.05f).toInt().coerceAtLeast(16)
                        if (forward) -dist else dist
                    } + fadeOut(tween((navMs * 0.65f).toInt().coerceAtLeast(1), easing = HybridEase)))
            },
            label = "day_slide"
        ) { targetDayKey ->
            val targetW = targetDayKey / 10
            val targetDi = targetDayKey % 10
            val animDay = ui.getDay(targetW, targetDi)
            val animLog = ui.getDayLog(animDay.iso)
            val isDouble = animDay.run != null && animDay.lift != null
            val activeSeg = if (ui.state.seg == "lift") "lift" else "run"

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Gliding Double-Day Segmented Toggle
                if (isDouble) {
                    SlidingSegmentedToggle(
                        leftLabel = "Running",
                        rightLabel = "Strength",
                        isRightSelected = activeSeg == "lift",
                        onSelect = { right -> vm.setDoubleDaySeg(if (right) "lift" else "run") },
                        animDurationMs = segMs,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Smooth directional slide between Running and Strength on double days
                AnimatedContent(
                    targetState = if (isDouble) activeSeg else "single",
                    transitionSpec = {
                        val toLift = targetState == "lift"
                        (slideInHorizontally(tween(segMs, easing = HybridEase)) { w ->
                            val d = (w * 0.07f).toInt().coerceAtLeast(20)
                            if (toLift) d else -d
                        } + fadeIn(tween(segMs, easing = HybridEase))) togetherWith
                            (slideOutHorizontally(tween((segMs * 0.65f).toInt().coerceAtLeast(1), easing = HybridEase)) { w ->
                                val d = (w * 0.05f).toInt().coerceAtLeast(14)
                                if (toLift) -d else d
                            } + fadeOut(tween((segMs * 0.65f).toInt().coerceAtLeast(1), easing = HybridEase)))
                    },
                    label = "double_day_seg"
                ) { segMode ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // RUNNING CARD
                        if (animDay.run != null && (!isDouble || segMode == "run")) {
                            RunningSessionCard(
                                ui = ui,
                                day = animDay,
                                run = animDay.run,
                                log = animLog,
                                segMs = segMs,
                                accMs = accMs,
                                vm = vm,
                                onOpenEditRun = onOpenEditRun,
                                onOpenMove = { onOpenMove("run") },
                                onStartLiveGps = { onStartLiveGps(animDay.iso, animDay.run.title) }
                            )
                        }

                        // STRENGTH / MOBILITY CARD
                        if (animDay.lift != null && (!isDouble || segMode == "lift")) {
                            StrengthSessionCard(
                                ui = ui,
                                day = animDay,
                                lift = animDay.lift,
                                log = animLog,
                                accMs = accMs,
                                vm = vm,
                                onOpenMove = { onOpenMove("lift") },
                                onOpenAddExercise = onOpenAddExercise,
                                onOpenEditExercise = onOpenEditExercise,
                                onOpenPlateCalc = onOpenPlateCalc
                            )
                        }

                        // REST DAY CARD
                        if (animDay.run == null && animDay.lift == null) {
                            HybridCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            "W${animDay.w} · ${animDay.name} ${animDay.date}",
                                            color = c.sub,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Text("Rest & Recovery Day", color = c.txt, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                        Text(
                                            "Hydrate, hit protein target, and sleep 7.5+ hrs.",
                                            color = c.sub,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    KebabMenuButton(
                                        listOf(
                                            MenuAction("+ Add Run") { vm.addRunToDay() },
                                            MenuAction("+ Add Lift") { vm.addLiftToDay() },
                                            MenuAction("↺ Restore Default") { vm.restoreWholeDay() }
                                        )
                                    )
                                }
                            }
                        }

                        // EXTRA RUNS (synced from Intervals.icu or unscheduled runs)
                        if (animLog.extraRuns.isNotEmpty()) {
                            animLog.extraRuns.forEach { extra ->
                                HybridCard(
                                    topAccentColor = c.grn,
                                    watermarkOverlay = if (extra.routePoints.size >= 2) {
                                        {
                                            GpsRouteWatermark(
                                                points = extra.routePoints,
                                                strokeColor = c.grn,
                                                modifier = Modifier.matchParentSize()
                                            )
                                        }
                                    } else null
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("EXTRA RUN · ${extra.source.uppercase(Locale.US)}", color = c.grn, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                            Text(extra.title, color = c.txt, fontSize = 15.sp, fontWeight = FontWeight.Black)
                                            val pace = VdotEngine.calcActualPaceStr(extra.distMi.toString(), extra.timeStr, extra.surface)
                                            Text(
                                                "${String.format(Locale.US, "%.2f", extra.distMi)} mi · ${extra.timeStr} · $pace" +
                                                    if (extra.hr.isNotBlank()) " · HR ${extra.hr}" else "",
                                                color = c.sub,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        StatusPill("SYNCED", c.grn)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeighInBarCard(
    ui: AppUiState,
    curDay: ResolvedDay,
    vm: HybridTrackerViewModel,
    onQuickEdit: () -> Unit
) {
    val c = LocalHybridColors.current
    val accMs = LocalAccAnimMs.current.coerceAtLeast(1)
    var showWeekend by remember { mutableStateOf(false) }
    val wkndChevRot by animateFloatAsState(
        targetValue = if (showWeekend) 180f else 0f,
        animationSpec = tween(accMs, easing = HybridEase),
        label = "wknd_chev"
    )
    val wkObj = ui.plan.getOrNull(ui.state.wk - 1) ?: ui.plan.first()
    val satIso = DefaultPlanBuilder.addDaysIso(wkObj.start, 5)
    val sunIso = DefaultPlanBuilder.addDaysIso(wkObj.start, 6)
    val satVal = ui.state.weights[satIso].orEmpty()
    val sunVal = ui.state.weights[sunIso].orEmpty()
    val wkndCount = (if (satVal.isNotBlank()) 1 else 0) + (if (sunVal.isNotBlank()) 1 else 0)
    val avg = ui.getRolling7dWeightAvg(curDay.iso)
    val avgTxt = avg?.let { String.format(Locale.US, "%.1f lbs", it) } ?: "--"

    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card)
            .border(1.dp, c.bdr, shape)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(ui.state.titles.weighInLbl, color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                QuickEditPen(ui.state.qeMode, onQuickEdit)
                CompactInput(
                    value = ui.state.weights[curDay.iso].orEmpty(),
                    onValueChange = { vm.setWeighInForDate(curDay.iso, it) },
                    placeholder = "--",
                    keyboardType = KeyboardType.Decimal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(66.dp),
                    minHeight = 30.dp
                )
                Text("lbs", color = c.sub, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.card2)
                        .border(1.dp, c.bdr, RoundedCornerShape(999.dp))
                        .pressScale(0.94f) { showWeekend = !showWeekend }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        "Sat/Sun ($wkndCount/2)",
                        color = c.indL,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "▾",
                        color = c.indL,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.graphicsLayer { rotationZ = wkndChevRot }
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.card2)
                        .border(1.dp, c.bdr, RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "7D AVG: $avgTxt",
                        color = c.sub,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = showWeekend,
            enter = expandVertically(tween(accMs, easing = HybridEase)) + fadeIn(tween(accMs, easing = HybridEase)),
            exit = shrinkVertically(tween(accMs, easing = HybridEase)) + fadeOut(tween((accMs * 0.75f).toInt().coerceAtLeast(1)))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Sat ${DefaultPlanBuilder.fmtShortDate(satIso)}", color = c.sub, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    CompactInput(
                        value = satVal,
                        onValueChange = { vm.setWeighInForDate(satIso, it) },
                        placeholder = "lbs",
                        keyboardType = KeyboardType.Decimal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                        minHeight = 30.dp
                    )
                }
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Sun ${DefaultPlanBuilder.fmtShortDate(sunIso)}", color = c.sub, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    CompactInput(
                        value = sunVal,
                        onValueChange = { vm.setWeighInForDate(sunIso, it) },
                        placeholder = "lbs",
                        keyboardType = KeyboardType.Decimal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                        minHeight = 30.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun RunningSessionCard(
    ui: AppUiState,
    day: ResolvedDay,
    run: RunSession,
    log: DayLog,
    segMs: Int,
    accMs: Int,
    vm: HybridTrackerViewModel,
    onOpenEditRun: () -> Unit,
    onOpenMove: () -> Unit,
    onStartLiveGps: () -> Unit
) {
    val c = LocalHybridColors.current
    val runCol = parseHexColor(run.col, c.grn)
    val tm = ui.state.mode == "tm"
    val useRpe = ui.state.rpe || run.defRpe
    val mult = ui.state.trans.mult

    val routeDurMs = (1100f * mult).toInt().coerceAtLeast(10)

    HybridCard(
        topAccentColor = runCol,
        watermarkOverlay = if (log.routePoints.size >= 2) {
            {
                GpsRouteWatermark(
                    points = log.routePoints,
                    strokeColor = runCol,
                    animDurationMs = routeDurMs,
                    modifier = Modifier.matchParentSize()
                )
            }
        } else null
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(runCol))
                    Text(
                        "W${day.w} · ${run.type} · ${run.mi}MI",
                        color = c.sub,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                    if (run.vdotWeek) {
                        if (ui.state.tt.on) {
                            StatusPill("EARNED VDOT ${String.format(Locale.US, "%.1f", ui.state.tt.vdot)}", c.grn)
                        } else {
                            StatusPill("BASELINE · W8 TT", c.amb)
                        }
                    }
                }
                Text(run.title, color = c.txt, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text(
                    "${run.dur} · " + if (ui.state.tt.on && run.vdotWeek) {
                        "VDOT ${String.format(Locale.US, "%.1f", ui.state.tt.vdot)}"
                    } else "Baseline VDOT 32–33",
                    color = c.sub,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // Animated Interval Intensity Bars (staggered upward rise with HybridEase)
                Row(
                    modifier = Modifier.height(26.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    run.bars.forEachIndexed { bIdx, v ->
                        val targetFrac = (max(20, v) / 100f).coerceIn(0.2f, 1f)
                        val barAnim = remember(day.iso, run.title, bIdx) { Animatable(0.15f) }
                        LaunchedEffect(day.iso, run.title, bIdx, targetFrac) {
                            if (mult > 0.05f) {
                                delay((bIdx * 32L * mult).toLong())
                            }
                            barAnim.animateTo(
                                targetValue = targetFrac,
                                animationSpec = tween((340f * mult).toInt().coerceAtLeast(1), easing = HybridEase)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .fillMaxHeight(barAnim.value)
                                .clip(RoundedCornerShape(3.dp))
                                .background(runCol.copy(alpha = 0.88f))
                        )
                    }
                }
                KebabMenuButton(
                    buildList {
                        add(MenuAction("✎ Edit Run", onClick = onOpenEditRun))
                        add(MenuAction("⇄ Move Run", onClick = onOpenMove))
                        if (day.lift == null) add(MenuAction("+ Add Lift to Day") { vm.addLiftToDay() })
                        add(MenuAction("↺ Restore Default") { vm.restoreDefaultRun() })
                        add(MenuAction("✕ Delete Run", isDanger = true) { vm.deleteRunFromDay() })
                    }
                )
            }
        }

        // Gliding Outdoor/Treadmill + RPE + Live GPS Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SlidingSegmentedToggle(
                leftLabel = "OUTDOOR",
                rightLabel = "TREADMILL",
                isRightSelected = tm,
                onSelect = { isTm -> vm.setRunMode(if (isTm) "tm" else "out") },
                animDurationMs = segMs,
                pillStyle = true,
                height = 26.dp,
                modifier = Modifier.width(172.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val rpeBg by animateColorAsState(
                    targetValue = if (useRpe) c.amb.copy(alpha = 0.18f) else c.card2,
                    animationSpec = tween(200, easing = HybridEase),
                    label = "rpe_bg"
                )
                val rpeBdr by animateColorAsState(
                    targetValue = if (useRpe) c.amb else c.bdr,
                    animationSpec = tween(200, easing = HybridEase),
                    label = "rpe_bdr"
                )
                val rpeTxt by animateColorAsState(
                    targetValue = if (useRpe) c.amb else c.sub,
                    animationSpec = tween(200, easing = HybridEase),
                    label = "rpe_txt"
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(rpeBg)
                        .border(1.dp, rpeBdr, RoundedCornerShape(999.dp))
                        .pressScale(0.94f) { vm.toggleRpeMode() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        "RPE: ${if (useRpe) "ON" else "OFF"}",
                        color = rpeTxt,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.grn.copy(alpha = 0.16f))
                        .border(1.dp, c.grn.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                        .pressScale(0.94f, onClick = onStartLiveGps)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.MyLocation, null, tint = c.grn, modifier = Modifier.size(12.dp))
                        Text("GPS", color = c.grn, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        // DO NOT EXCEED Ceiling Banner
        if (run.ceil.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.red.copy(alpha = 0.12f))
                    .border(1.dp, c.red.copy(alpha = 0.32f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("DO NOT EXCEED", color = c.ceilTxt, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text(
                    VdotEngine.convPaceTxt(run.ceil, tm),
                    color = c.ceilTxt,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Coach Brief Accordion
        if (run.brief.isNotBlank()) {
            SmoothAccordion(
                title = { Text("Coach Brief", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) },
                animDurationMs = accMs
            ) {
                Text(run.brief, color = c.sub, fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 17.sp)
            }
        }

        // Session Splits
        val spShape = RoundedCornerShape(11.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(spShape)
                .border(1.dp, c.bdr, spShape)
                .animateContentSize(tween(segMs, easing = HybridEase))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.ind.copy(alpha = 0.18f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    "SESSION SPLITS (${run.splits.size})",
                    color = c.indL,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp
                )
            }
            run.splits.forEachIndexed { idx, sp ->
                HorizontalDivider(color = c.bdr, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.card2)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text(
                        "${idx + 1}",
                        color = c.sub,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.width(18.dp),
                        textAlign = TextAlign.Center
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        val mainTxt = if (useRpe) {
                            VdotEngine.toRpeText(sp.main, sp.tag)
                        } else {
                            VdotEngine.convPaceTxt(sp.main, tm)
                        }
                        Text(mainTxt, color = c.txt, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        if (sp.sub.isNotBlank()) {
                            Text(
                                VdotEngine.convPaceTxt(sp.sub, tm),
                                color = c.sub,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    StatusPill(sp.tag.ifBlank { "RUN" }, c.indL)
                }
            }
        }

        // W8 5K Time Trial VDOT Recalibrator
        if (run.hasTT) {
            VdotTimeTrialBox(ui = ui, vm = vm)
        }

        // W14 Race Day Pace Band, Fueling & Pre-Race Gear Checklist
        if (run.isRaceDay) {
            RaceDaySpecialSection(ui = ui, vm = vm, segMs = segMs, accMs = accMs)
        }

        // Mark Run Complete Primary Button with smooth color & label transition
        val doneBtnColor by animateColorAsState(
            targetValue = if (log.runDone) c.grn else c.ind,
            animationSpec = tween(240, easing = HybridEase),
            label = "run_done_bg"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(doneBtnColor)
                .pressScale(0.97f) { vm.toggleRunDone() },
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = log.runDone,
                transitionSpec = {
                    (scaleIn(initialScale = 0.88f, animationSpec = tween(200, easing = HybridEase)) +
                        fadeIn(tween(200, easing = HybridEase))) togetherWith
                        fadeOut(tween(120))
                },
                label = "run_done_lbl"
            ) { isDone ->
                Text(
                    if (isDone) "✓ Run Completed" else "Mark Run Complete",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        // Persistent Post-Run Log Panel
        PostRunLogPanel(ui = ui, run = run, log = log, vm = vm)
    }
}

@Composable
fun VdotTimeTrialBox(ui: AppUiState, vm: HybridTrackerViewModel) {
    val c = LocalHybridColors.current
    var ttText by remember(ui.state.tt.time) { mutableStateOf(ui.state.tt.time) }
    val shape = RoundedCornerShape(11.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card2)
            .border(1.dp, c.red.copy(alpha = 0.4f), shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("W8 5K Time Trial VDOT Recalibrator", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.Black)
            if (ui.state.tt.on) {
                StatusPill("EARNED VDOT ${String.format(Locale.US, "%.1f", ui.state.tt.vdot)}", c.grn)
            } else {
                StatusPill("UNLOCKS W9–W14", c.amb)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactInput(
                value = ttText,
                onValueChange = { ttText = it },
                placeholder = "5K Time (e.g. 30:30)",
                modifier = Modifier.weight(1f),
                minHeight = 34.dp
            )
            Button(
                onClick = { vm.recalcVdotFrom5k(ttText) },
                colors = ButtonDefaults.buttonColors(containerColor = c.ind),
                shape = RoundedCornerShape(9.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text("Recalc", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
            if (ui.state.tt.on) {
                SmallActionChip("Reset", c.card, c.txt, c.bdr2) { vm.resetVdotToBaseline() }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { vm.setEasyGuardrail(!ui.state.tt.cap) }
        ) {
            Checkbox(
                checked = ui.state.tt.cap,
                onCheckedChange = { vm.setEasyGuardrail(it) },
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Keep ≤12:05/mi Easy Guardrail", color = c.sub, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RaceDaySpecialSection(
    ui: AppUiState,
    vm: HybridTrackerViewModel,
    segMs: Int,
    accMs: Int
) {
    val c = LocalHybridColors.current
    val raceVdot = ui.state.raceDay.manualVdot ?: ui.effectiveVdot
    val racePlan = remember(raceVdot, ui.state.raceDay.negativeSplit) {
        RaceDayEngine.buildRaceDayPlan(raceVdot, ui.state.raceDay.negativeSplit)
    }
    var vdotInput by remember(raceVdot) { mutableStateOf(String.format(Locale.US, "%.1f", raceVdot)) }
    val gearChecked = ui.state.raceDay.gearChecked
    val gearDone = RaceDayEngine.GEAR_CHECKLIST_ITEMS.indices.count { gearChecked[it] == true }

    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card2)
            .border(1.dp, c.red.copy(alpha = 0.35f), shape)
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Race-Day Pace Band & Fueling", color = c.txt, fontSize = 13.sp, fontWeight = FontWeight.Black)
            if (ui.state.raceDay.manualVdot != null) {
                StatusPill("MANUAL VDOT", c.amb)
            } else {
                StatusPill(if (ui.state.tt.on) "W8 VDOT" else "BASELINE 32.5", c.indL)
            }
        }

        // Race VDOT selector + Use W8 button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Race VDOT", color = c.sub, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            CompactInput(
                value = vdotInput,
                onValueChange = { txt ->
                    vdotInput = txt
                    txt.toDoubleOrNull()?.takeIf { it in 20.0..85.0 }?.let { vm.setRaceDayManualVdot(it) }
                },
                keyboardType = KeyboardType.Decimal,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(72.dp),
                minHeight = 32.dp
            )
            if (ui.state.raceDay.manualVdot != null) {
                SmallActionChip("Use W8", c.card, c.indL, c.bdr2) { vm.setRaceDayManualVdot(null) }
            }
        }

        // Projected Finish & Fuel Plan Tiles
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.card)
                    .border(1.dp, c.bdr, RoundedCornerShape(10.dp))
                    .padding(9.dp)
            ) {
                Text("PROJECTED FINISH", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                Text(racePlan.projectedFinishStr, color = c.txt, fontSize = 17.sp, fontWeight = FontWeight.Black)
                Text("Avg ${racePlan.avgPaceStr}", color = c.indL, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.card)
                    .border(1.dp, c.bdr, RoundedCornerShape(10.dp))
                    .padding(9.dp)
            ) {
                Text("FUEL PLAN (35M)", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                Text("${racePlan.totalGels} Gels", color = c.amb, fontSize = 17.sp, fontWeight = FontWeight.Black)
                Text("1 pre-race + ${racePlan.onCourseGels} on course", color = c.sub, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Gliding NEGATIVE SPLIT / EVEN SPLITS toggle
        SlidingSegmentedToggle(
            leftLabel = "NEGATIVE SPLIT",
            rightLabel = "EVEN SPLITS",
            isRightSelected = !ui.state.raceDay.negativeSplit,
            onSelect = { even -> vm.setRaceDayNegativeSplit(!even) },
            animDurationMs = segMs,
            pillStyle = true,
            height = 30.dp,
            modifier = Modifier.fillMaxWidth()
        )

        // Mile-by-Mile Pace Band Accordion
        SmoothAccordion(
            title = { Text("Mile-by-Mile Pace Band (13.1 mi)", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) },
            animDurationMs = accMs
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Text("MILE", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                Text("PACE", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1.2f))
                Text("CLOCK", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1.2f))
                Text("PHASE", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
            }
            racePlan.paceBand.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(row.mileLabel, color = c.txt, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    Text(row.paceStr, color = c.sub, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))
                    Text(row.clockStr, color = c.indL, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1.2f))
                    Box(modifier = Modifier.weight(0.9f), contentAlignment = Alignment.CenterEnd) {
                        val pCol = when (row.phase) {
                            "CTRL" -> c.grn
                            "KICK", "FIN" -> c.red
                            else -> c.indL
                        }
                        StatusPill(row.phase, pCol)
                    }
                }
            }
        }

        // 35-MIN GEL & CARB SCHEDULE
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("35-MIN GEL & CARB SCHEDULE", color = c.amb, fontSize = 10.sp, fontWeight = FontWeight.Black)
            racePlan.fuelSchedule.forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.card)
                        .border(1.dp, c.bdr, RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(entry.clockLabel, color = c.amb, fontSize = 11.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(48.dp))
                    Text(entry.mileMarker, color = c.indL, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(48.dp))
                    Text(entry.instruction, color = c.txt, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                }
            }
        }

        // Pre-Race Gear Checklist Accordion (8 items)
        SmoothAccordion(
            title = { Text("Pre-Race Gear Checklist ($gearDone/8)", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) },
            animDurationMs = accMs
        ) {
            RaceDayEngine.GEAR_CHECKLIST_ITEMS.forEachIndexed { idx, item ->
                val done = gearChecked[idx] == true
                val txtCol by animateColorAsState(
                    targetValue = if (done) c.sub else c.txt,
                    animationSpec = tween(200, easing = HybridEase),
                    label = "gear_txt"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.card)
                        .pressScale(0.97f) { vm.toggleGearChecklistItem(idx) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item,
                        color = txtCol,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f)
                    )
                    AnimatedCheckBadge(
                        checked = done,
                        size = 24.dp,
                        cornerRadius = 6.dp,
                        uncheckedBg = c.card2
                    )
                }
            }
        }
    }
}

@Composable
private fun PostRunLogPanel(
    ui: AppUiState,
    run: RunSession,
    log: DayLog,
    vm: HybridTrackerViewModel
) {
    val c = LocalHybridColors.current
    val curSurf = log.actSurf.ifBlank { if (ui.state.mode == "tm") "Treadmill" else "Road" }
    val paceTxt = VdotEngine.calcActualPaceStr(log.actDist, log.actTime, curSurf)
    val hasLog = log.runDone || log.actDist.isNotBlank() || log.actTime.isNotBlank() ||
        log.actHr.isNotBlank() || log.actElev.isNotBlank() || log.actRpe.isNotBlank() ||
        log.runNote.isNotBlank() || log.actFeel.isNotEmpty()

    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card2)
            .border(1.dp, c.bdr2, shape)
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Post-Run Log", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.Black)
                AnimatedVisibility(
                    visible = hasLog,
                    enter = scaleIn(initialScale = 0.75f, animationSpec = tween(220, easing = HybridEase)) + fadeIn(tween(220)),
                    exit = scaleOut(targetScale = 0.75f, animationSpec = tween(150)) + fadeOut(tween(150))
                ) {
                    StatusPill("LOGGED", c.grn)
                }
            }
            SmallActionChip("Fill Planned", c.card, c.txt, c.bdr2) { vm.fillPlannedRun() }
        }

        // Row 1: Actual Dist | Time | Avg Pace (auto)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            LabeledInput(
                label = "ACTUAL DIST (MI)",
                value = log.actDist,
                placeholder = run.mi.toString(),
                keyboardType = KeyboardType.Decimal,
                onValueChange = { vm.updatePostRunField(actDist = it) },
                modifier = Modifier.weight(1f)
            )
            LabeledInput(
                label = "TIME (MM:SS)",
                value = log.actTime,
                placeholder = "58:42",
                onValueChange = { vm.updatePostRunField(actTime = it) },
                modifier = Modifier.weight(1f)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("AVG PACE", color = c.sub, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.ind.copy(alpha = 0.14f))
                        .border(1.dp, c.indL.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(paceTxt, color = c.indL, fontSize = 10.5.sp, fontWeight = FontWeight.Black, maxLines = 1)
                }
            }
        }

        // Row 2: Avg HR | Elev Gain | Effort RPE
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            LabeledInput(
                label = "AVG HR (BPM)",
                value = log.actHr,
                placeholder = "154",
                keyboardType = KeyboardType.Number,
                onValueChange = { vm.updatePostRunField(actHr = it) },
                modifier = Modifier.weight(1f)
            )
            LabeledInput(
                label = "ELEV GAIN (FT)",
                value = log.actElev,
                placeholder = "320",
                keyboardType = KeyboardType.Number,
                onValueChange = { vm.updatePostRunField(actElev = it) },
                modifier = Modifier.weight(1f)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("EFFORT (RPE)", color = c.sub, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                val rpeOpts = listOf("" to "--") + (1..10).map { it.toString() to "RPE $it" }
                CompactDropdown(
                    selectedLabel = if (log.actRpe.isBlank()) "--" else "RPE ${log.actRpe}",
                    options = rpeOpts,
                    onSelect = { vm.updatePostRunField(actRpe = it) }
                )
            }
        }

        // Row 3: Surface | Shoe
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("SURFACE", color = c.sub, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                val surfs = listOf("Road", "Treadmill", "Trail", "Track", "Hilly Road").map { it to it }
                CompactDropdown(
                    selectedLabel = curSurf,
                    options = surfs,
                    onSelect = { vm.updatePostRunField(actSurf = it) }
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("SHOE", color = c.sub, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                val selectedShoe = ui.state.shoes.firstOrNull { it.id == log.shoeId } ?: ui.state.shoes.first()
                val shoeOpts = ui.state.shoes.map { sh ->
                    sh.id to "${sh.name} (${String.format(Locale.US, "%.1f", sh.mi)}mi)"
                }
                CompactDropdown(
                    selectedLabel = "${selectedShoe.name} (${String.format(Locale.US, "%.1f", selectedShoe.mi)}mi)",
                    options = shoeOpts,
                    onSelect = { vm.updatePostRunField(shoeId = it) }
                )
            }
        }

        // How It Felt Chips with smooth animated selection & pressScale
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("HOW IT FELT", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf("Strong", "Steady", "Heavy Legs", "Tight Joints", "Heat/Wind").forEach { chip ->
                    val on = log.actFeel.contains(chip)
                    val chipBg by animateColorAsState(
                        targetValue = if (on) c.ind.copy(alpha = 0.24f) else c.card,
                        animationSpec = tween(180, easing = HybridEase),
                        label = "feel_bg"
                    )
                    val chipBdr by animateColorAsState(
                        targetValue = if (on) c.indL else c.bdr2,
                        animationSpec = tween(180, easing = HybridEase),
                        label = "feel_bdr"
                    )
                    val chipTxt by animateColorAsState(
                        targetValue = if (on) c.txt else c.sub,
                        animationSpec = tween(180, easing = HybridEase),
                        label = "feel_txt"
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(chipBg)
                            .border(1.dp, chipBdr, RoundedCornerShape(999.dp))
                            .pressScale(0.94f) { vm.toggleFeelChip(chip) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(chip, color = chipTxt, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // Run Notes
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("RUN NOTES", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
            CompactInput(
                value = log.runNote,
                onValueChange = { vm.updatePostRunField(runNote = it) },
                placeholder = "Splits, fueling, treadmill incline, leg/joint notes...",
                singleLine = false,
                minHeight = 52.dp
            )
        }
    }
}

@Composable
private fun LabeledInput(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val c = LocalHybridColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = c.sub, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        CompactInput(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            keyboardType = keyboardType,
            minHeight = 34.dp
        )
    }
}

@Composable
private fun StrengthSessionCard(
    ui: AppUiState,
    day: ResolvedDay,
    lift: LiftSession,
    log: DayLog,
    accMs: Int,
    vm: HybridTrackerViewModel,
    onOpenMove: () -> Unit,
    onOpenAddExercise: () -> Unit,
    onOpenEditExercise: (Int) -> Unit,
    onOpenPlateCalc: (Double) -> Unit
) {
    val c = LocalHybridColors.current
    HybridCard(topAccentColor = c.indL) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("W${day.w} · STRENGTH", color = c.sub, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                Text(lift.title, color = c.txt, fontSize = 18.sp, fontWeight = FontWeight.Black)
                if (lift.ban.isNotBlank()) {
                    Text(lift.ban, color = c.sub, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            KebabMenuButton(
                buildList {
                    if (!lift.mob) add(MenuAction("+ Add Exercise", onClick = onOpenAddExercise))
                    add(MenuAction("⇄ Move Lift", onClick = onOpenMove))
                    if (day.run == null) add(MenuAction("+ Add Run to Day") { vm.addRunToDay() })
                    add(MenuAction("↺ Restore Default") { vm.restoreDefaultLift() })
                    add(MenuAction("✕ Delete Lift", isDanger = true) { vm.deleteLiftFromDay() })
                }
            )
        }

        // W13 Optional Light Lower Flush readiness check
        if (lift.optFlush) {
            val a = ui.state.aud["w13"] ?: ReadinessAudit()
            val ok = a.s >= 4 && a.j >= 4
            val bCol = if (ok) c.grn else c.amb
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.card2)
                    .border(1.dp, bCol, RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Text(
                    if (ok) "✓ Sleep (${a.s}/5) & Joints (${a.j}/5) ≥ 4/5 — Green light for Optional Flush."
                    else "⚠ Sleep (${a.s}/5) or Joints (${a.j}/5) < 4/5 — Recommend skipping flush & resting.",
                    color = bCol,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (lift.mob) {
            // Mobility checklist with bouncy checkmarks & tactile pressScale
            lift.items.forEachIndexed { idx, item ->
                val done = log.mob[idx] == true
                val mobTxtCol by animateColorAsState(
                    targetValue = if (done) c.sub else c.txt,
                    animationSpec = tween(200, easing = HybridEase),
                    label = "mob_txt"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(c.card2)
                        .border(1.dp, c.bdr, RoundedCornerShape(11.dp))
                        .pressScale(0.97f) { vm.toggleMobilityItem(idx) }
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item,
                        color = mobTxtCol,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f)
                    )
                    AnimatedCheckBadge(
                        checked = done,
                        size = 28.dp,
                        cornerRadius = 8.dp,
                        uncheckedBg = c.card
                    )
                }
            }
        } else {
            // Collapsible Exercise Cards
            lift.ex.forEachIndexed { eIdx, ex ->
                val sw = log.swaps[ex.id] ?: SwapState()
                val dispName = when {
                    sw.isCustom && sw.custom.isNotBlank() -> sw.custom
                    sw.name.isNotBlank() -> sw.name
                    else -> ex.name
                }
                val isSwapped = dispName != ex.name
                val doneCnt = (0 until ex.sets).count { log.sets["${ex.id}_$it"]?.done == true }
                val topSetLbs = log.sets["${ex.id}_0"]?.lbs?.toDoubleOrNull() ?: 135.0

                SmoothAccordion(
                    initiallyExpanded = eIdx == 0,
                    animDurationMs = accMs,
                    title = {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(dispName, color = c.txt, fontSize = 13.5.sp, fontWeight = FontWeight.Black)
                                AnimatedVisibility(
                                    visible = isSwapped,
                                    enter = scaleIn(initialScale = 0.75f, animationSpec = tween(180, easing = HybridEase)) + fadeIn(tween(180)),
                                    exit = scaleOut(targetScale = 0.75f, animationSpec = tween(140)) + fadeOut(tween(140))
                                ) {
                                    StatusPill("SWAPPED", c.amb)
                                }
                            }
                            Text(
                                "${ex.role} · $doneCnt/${ex.sets} sets",
                                color = c.sub,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SmallActionChip("kg", c.card, c.indL, c.bdr2) { onOpenPlateCalc(topSetLbs) }
                            KebabMenuButton(
                                listOf(
                                    MenuAction("✎ Edit Exercise") { onOpenEditExercise(eIdx) },
                                    MenuAction("✕ Delete Exercise", isDanger = true) { vm.deleteExercise(eIdx) }
                                )
                            )
                        }
                    }
                ) {
                    // Exercise / Swap Variation selector
                    val pool = (DefaultPlanBuilder.SWAPS[ex.grp] ?: listOf(ex.name)).toMutableList()
                    if (!pool.contains(ex.name)) pool.add(0, ex.name)
                    val swapOpts = pool.map { it to it } + ("__custom__" to "— Custom (Type your own) —")

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("EXERCISE / SWAP VARIATION", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                        CompactDropdown(
                            selectedLabel = if (sw.isCustom) "— Custom (Type your own) —" else dispName,
                            options = swapOpts,
                            onSelect = { vm.selectExerciseSwap(ex.id, it) },
                            height = 32.dp
                        )
                        AnimatedVisibility(
                            visible = sw.isCustom,
                            enter = expandVertically(tween(accMs, easing = HybridEase)) + fadeIn(tween(accMs, easing = HybridEase)),
                            exit = shrinkVertically(tween(accMs, easing = HybridEase)) + fadeOut(tween((accMs * 0.75f).toInt().coerceAtLeast(1)))
                        ) {
                            CompactInput(
                                value = sw.custom,
                                onValueChange = { vm.setCustomExerciseName(ex.id, it) },
                                placeholder = "Type custom exercise...",
                                minHeight = 32.dp
                            )
                        }
                    }

                    // Set Table Header
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SET", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(36.dp))
                        Text("LBS", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text("REPS", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(0.85f), textAlign = TextAlign.Center)
                        Text("REST", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(64.dp), textAlign = TextAlign.Center)
                        Text("✓", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
                    }

                    // Set Rows + Quick Add/Remove Set Controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(tween(accMs, easing = HybridEase)),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (s in 0 until ex.sets) {
                            val st = log.sets["${ex.id}_$s"] ?: SetLog()
                            val ghost = ui.getPrevWeekGhost(day.w, day.di, ex.id, s)
                            val setLbl = when {
                                ex.bo && s == 0 -> "Top"
                                ex.bo -> "-15%"
                                else -> "S${s + 1}"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    setLbl,
                                    color = if (ex.bo && s == 0) c.amb else c.sub,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.width(32.dp)
                                )
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    CompactInput(
                                        value = st.lbs,
                                        onValueChange = { vm.updateSetField(ex, s, lbs = it) },
                                        placeholder = "lbs",
                                        keyboardType = KeyboardType.Decimal,
                                        textAlign = TextAlign.Center,
                                        minHeight = 32.dp
                                    )
                                    if (ghost.isNotBlank()) {
                                        Text(ghost, color = c.mut, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                CompactInput(
                                    value = st.reps,
                                    onValueChange = { vm.updateSetField(ex, s, reps = it) },
                                    placeholder = ex.reps,
                                    keyboardType = KeyboardType.Number,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(0.85f),
                                    minHeight = 32.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .width(60.dp)
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(c.card)
                                        .border(1.dp, c.bdr, RoundedCornerShape(7.dp))
                                        .pressScale(0.92f) { vm.startRestTimer(ex.rest) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("⏱ ${ex.rest}s", color = c.indL, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                }
                                AnimatedCheckBadge(
                                    checked = st.done,
                                    size = 30.dp,
                                    cornerRadius = 8.dp,
                                    uncheckedBg = c.card,
                                    onClick = { vm.toggleSetDone(ex, s) }
                                )
                            }
                        }

                        // Quick "+ Add Set" / "− Set" footer row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val canAdd = ex.sets < 12
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (canAdd) c.ind.copy(alpha = 0.14f) else c.card)
                                    .border(1.dp, if (canAdd) c.indL.copy(alpha = 0.45f) else c.bdr, RoundedCornerShape(8.dp))
                                    .pressScale(0.96f, enabled = canAdd) { vm.addSetToExercise(eIdx) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "+ Add Set",
                                    color = if (canAdd) c.indL else c.mut,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            AnimatedVisibility(
                                visible = ex.sets > 1,
                                enter = scaleIn(initialScale = 0.85f, animationSpec = tween(180, easing = HybridEase)) + fadeIn(tween(180)),
                                exit = scaleOut(targetScale = 0.85f, animationSpec = tween(140)) + fadeOut(tween(140))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(c.card)
                                        .border(1.dp, c.bdr, RoundedCornerShape(8.dp))
                                        .pressScale(0.94f) { vm.removeLastSetFromExercise(eIdx) }
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "− Set",
                                        color = c.sub,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // + Add Exercise Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, c.bdr2, RoundedCornerShape(10.dp))
                    .pressScale(0.97f, onClick = onOpenAddExercise),
                contentAlignment = Alignment.Center
            ) {
                Text("+ Add Exercise", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
