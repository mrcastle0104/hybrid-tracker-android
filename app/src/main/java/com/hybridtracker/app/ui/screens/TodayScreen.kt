package com.hybridtracker.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
    val log = ui.getDayLog(curDay.iso)
    val visibleDays = ui.getVisibleDays(ui.state.wk)
    val accMs = (ui.state.trans.acc * ui.state.trans.mult).toInt().coerceAtLeast(10)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Race Banner
        val raceDateNice = DefaultPlanBuilder.fmtShortDate(ui.activeRegimen.raceDateIso).uppercase(Locale.US)
        val raceYear = ui.activeRegimen.raceDateIso.take(4)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(c.ind.copy(alpha = 0.12f))
                .border(1.dp, c.ind.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${ui.activeRegimen.raceName} · $raceDateNice, $raceYear · ${ui.daysToRace} Days Out",
                color = c.indL,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.4.sp
            )
            Icon(
                imageVector = Icons.Rounded.Flag,
                contentDescription = null,
                tint = c.amb,
                modifier = Modifier.size(15.dp)
            )
        }

        // Day Selector Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            visibleDays.forEachIndexed { idx, d ->
                val selected = idx == ui.state.di.coerceIn(0, (visibleDays.size - 1).coerceAtLeast(0))
                val dLog = ui.getDayLog(d.iso)
                val shape = RoundedCornerShape(11.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(if (selected) c.ind else c.card)
                        .border(1.dp, if (selected) c.indL else c.bdr, shape)
                        .clickable { vm.selectDayIndex(idx) }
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

        // Double-Day Segmented Toggle
        val isDouble = curDay.run != null && curDay.lift != null
        val activeSeg = if (ui.state.seg == "lift") "lift" else "run"
        if (isDouble) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.card)
                    .border(1.dp, c.bdr, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("run" to "Running", "lift" to "Strength").forEach { (segKey, segLabel) ->
                    val act = activeSeg == segKey
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (act) c.ind else Color.Transparent)
                            .clickable { vm.setDoubleDaySeg(segKey) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = segLabel,
                            color = if (act) Color.White else c.sub,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // RUNNING CARD
        if (curDay.run != null && (!isDouble || activeSeg == "run")) {
            RunningSessionCard(
                ui = ui,
                day = curDay,
                run = curDay.run,
                log = log,
                accMs = accMs,
                vm = vm,
                onOpenEditRun = onOpenEditRun,
                onOpenMove = { onOpenMove("run") },
                onStartLiveGps = { onStartLiveGps(curDay.iso, curDay.run.title) }
            )
        }

        // STRENGTH / MOBILITY CARD
        if (curDay.lift != null && (!isDouble || activeSeg == "lift")) {
            StrengthSessionCard(
                ui = ui,
                day = curDay,
                lift = curDay.lift,
                log = log,
                accMs = accMs,
                vm = vm,
                onOpenMove = { onOpenMove("lift") },
                onOpenAddExercise = onOpenAddExercise,
                onOpenEditExercise = onOpenEditExercise,
                onOpenPlateCalc = onOpenPlateCalc
            )
        }

        // REST DAY CARD
        if (curDay.run == null && curDay.lift == null) {
            HybridCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "W${curDay.w} · ${curDay.name} ${curDay.date}",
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
        if (log.extraRuns.isNotEmpty()) {
            log.extraRuns.forEach { extra ->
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

@Composable
private fun WeighInBarCard(
    ui: AppUiState,
    curDay: ResolvedDay,
    vm: HybridTrackerViewModel,
    onQuickEdit: () -> Unit
) {
    val c = LocalHybridColors.current
    var showWeekend by remember { mutableStateOf(false) }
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
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.card2)
                        .border(1.dp, c.bdr, RoundedCornerShape(999.dp))
                        .clickable { showWeekend = !showWeekend }
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        "Sat/Sun ($wkndCount/2) ${if (showWeekend) "▴" else "▾"}",
                        color = c.indL,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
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
        AnimatedVisibility(visible = showWeekend) {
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

    val routeDurMs = (1100f * ui.state.trans.mult).toInt().coerceAtLeast(10)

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
                // Interval Intensity Bars
                Row(
                    modifier = Modifier.height(26.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    run.bars.forEach { v ->
                        val hFrac = (max(20, v) / 100f).coerceIn(0.2f, 1f)
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .fillMaxHeight(hFrac)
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

        // Outdoor/Treadmill + RPE + Live GPS Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.card2)
                    .border(1.dp, c.bdr, RoundedCornerShape(999.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf("out" to "OUTDOOR", "tm" to "TREADMILL").forEach { (mKey, mLabel) ->
                    val act = ui.state.mode == mKey
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (act) c.ind else Color.Transparent)
                            .clickable { vm.setRunMode(mKey) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(mLabel, color = if (act) Color.White else c.sub, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (useRpe) c.amb.copy(alpha = 0.18f) else c.card2)
                        .border(1.dp, if (useRpe) c.amb else c.bdr, RoundedCornerShape(999.dp))
                        .clickable { vm.toggleRpeMode() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        "RPE: ${if (useRpe) "ON" else "OFF"}",
                        color = if (useRpe) c.amb else c.sub,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.grn.copy(alpha = 0.16f))
                        .border(1.dp, c.grn.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                        .clickable(onClick = onStartLiveGps)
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
            RaceDaySpecialSection(ui = ui, vm = vm, accMs = accMs)
        }

        // Mark Run Complete Primary Button
        Button(
            onClick = { vm.toggleRunDone() },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (log.runDone) c.grn else c.ind,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(11.dp),
            modifier = Modifier.fillMaxWidth().height(42.dp)
        ) {
            Text(
                if (log.runDone) "✓ Run Completed" else "Mark Run Complete",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Black
            )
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

        // NEGATIVE SPLIT / EVEN SPLITS toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(c.card)
                .border(1.dp, c.bdr, RoundedCornerShape(999.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf(true to "NEGATIVE SPLIT", false to "EVEN SPLITS").forEach { (neg, label) ->
                val act = ui.state.raceDay.negativeSplit == neg
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (act) c.ind else Color.Transparent)
                        .clickable { vm.setRaceDayNegativeSplit(neg) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (act) Color.White else c.sub, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }
        }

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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.card)
                        .clickable { vm.toggleGearChecklistItem(idx) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item,
                        color = if (done) c.sub else c.txt,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (done) c.grn else c.card2)
                            .border(1.5.dp, if (done) c.grn else c.bdr2, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) Text("✓", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    }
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
                if (hasLog) StatusPill("LOGGED", c.grn)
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

        // How It Felt Chips
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("HOW IT FELT", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf("Strong", "Steady", "Heavy Legs", "Tight Joints", "Heat/Wind").forEach { chip ->
                    val on = log.actFeel.contains(chip)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (on) c.ind.copy(alpha = 0.24f) else c.card)
                            .border(1.dp, if (on) c.indL else c.bdr2, RoundedCornerShape(999.dp))
                            .clickable { vm.toggleFeelChip(chip) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(chip, color = if (on) c.txt else c.sub, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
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
            // Mobility checklist
            lift.items.forEachIndexed { idx, item ->
                val done = log.mob[idx] == true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(c.card2)
                        .border(1.dp, c.bdr, RoundedCornerShape(11.dp))
                        .clickable { vm.toggleMobilityItem(idx) }
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item,
                        color = if (done) c.sub else c.txt,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (done) c.grn else c.card)
                            .border(1.5.dp, if (done) c.grn else c.bdr2, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) Text("✓", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    }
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
                                if (isSwapped) StatusPill("SWAPPED", c.amb)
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
                        if (sw.isCustom) {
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

                    // Set Rows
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
                                    .clickable { vm.startRestTimer(ex.rest) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("⏱ ${ex.rest}s", color = c.indL, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (st.done) c.grn else c.card)
                                    .border(1.5.dp, if (st.done) c.grn else c.bdr2, RoundedCornerShape(8.dp))
                                    .clickable { vm.toggleSetDone(ex, s) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (st.done) Text("✓", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }

            // + Add Exercise Button
            OutlinedButton(
                onClick = onOpenAddExercise,
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, c.bdr2),
                modifier = Modifier.fillMaxWidth().height(36.dp)
            ) {
                Text("+ Add Exercise", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
