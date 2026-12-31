package com.hybridtracker.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hybridtracker.app.domain.BodyweightTrendEngine
import com.hybridtracker.app.domain.VdotEngine
import com.hybridtracker.app.model.ReadinessAudit
import com.hybridtracker.app.model.Shoe
import com.hybridtracker.app.ui.components.*
import com.hybridtracker.app.ui.theme.LocalHybridColors
import com.hybridtracker.app.viewmodel.AppUiState
import com.hybridtracker.app.viewmodel.HybridTrackerViewModel
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private data class WeekMileageBar(
    val w: Int,
    val plannedMi: Double,
    val doneMi: Double,
    val tag: String?
)

@Composable
fun CoachDataScreen(
    ui: AppUiState,
    vm: HybridTrackerViewModel,
    onOpenAddShoe: () -> Unit,
    onOpenEditShoe: (Shoe) -> Unit,
    onCopyCoachReport: () -> Unit,
    onExportJsonFile: () -> Unit,
    onImportJsonFile: () -> Unit,
    onOpenJsonModal: () -> Unit,
    onQuickEdit: (String) -> Unit
) {
    val c = LocalHybridColors.current
    val mult = LocalTransMult.current
    val vdot = ui.effectiveVdot
    val pz = remember(vdot, ui.state.tt.cap) { VdotEngine.pacesFromVDOT(vdot, ui.state.tt.cap) }

    var totMi = 0.0
    var doneMi = 0.0
    var totRuns = 0
    var doneRuns = 0
    var doneLifts = 0

    val wkBars = ui.plan.map { wk ->
        var wt = 0.0
        var wd = 0.0
        for (i in 0 until 7) {
            val d = ui.getDay(wk.w, i)
            val l = ui.getDayLog(d.iso)
            if (d.run != null) {
                totRuns++
                wt += d.run.mi
                val am = ui.getRunActualMi(d, l)
                wd += am
                if (l.runDone || (l.actDist.toDoubleOrNull() ?: 0.0) > 0.0) doneRuns++
            }
            if (d.lift != null && !d.lift.mob) {
                val anySet = d.lift.ex.any { ex ->
                    (0 until ex.sets).any { s -> l.sets["${ex.id}_$s"]?.done == true }
                }
                if (anySet) doneLifts++
            }
        }
        totMi += wt
        doneMi += wd
        WeekMileageBar(wk.w, wt, wd, wk.tag)
    }

    val maxWkMi = max(wkBars.maxOfOrNull { max(it.plannedMi, it.doneMi) } ?: 21.0, 21.0)
    val pctMi = if (totMi > 0.0) min(100, ((doneMi / totMi) * 100.0).roundToInt()) else 0

    val miBarProgress = remember { Animatable(0f) }
    LaunchedEffect(pctMi) {
        miBarProgress.animateTo(
            targetValue = pctMi / 100f,
            animationSpec = tween((520f * mult).toInt().coerceAtLeast(1), easing = HybridEase)
        )
    }

    val bwSummary = remember(ui.state.weights, ui.activeRegimen.targetWeightLossPerWeek) {
        BodyweightTrendEngine.analyze(ui.state.weights, ui.activeRegimen.targetWeightLossPerWeek)
    }

    val aud = ui.state.aud["w${ui.state.audWk}"] ?: ReadinessAudit()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Runna-Style Insights Card
        HybridCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ui.state.titles.coachTitle, color = c.txt, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    QuickEditPen(ui.state.qeMode) { onQuickEdit("coachTitle") }
                }
                StatusPill(
                    (if (ui.state.tt.on) "EARNED VDOT " else "VDOT ") + String.format(Locale.US, "%.1f", vdot),
                    c.indL
                )
            }

            // Race Estimates
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                StatTile("Half Marathon", VdotEngine.fmtHMS(13.1094 * pz.hm), VdotEngine.fmtPace(pz.hm), Modifier.weight(1f))
                StatTile("10K Est", VdotEngine.fmtHMS(6.2137 * pz.t), VdotEngine.fmtPace(pz.t), Modifier.weight(1f))
                StatTile("5K Est", VdotEngine.fmtHMS(3.1069 * pz.i), VdotEngine.fmtPace(pz.i), Modifier.weight(1f))
            }

            // Animated Plan Mileage Progress Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${ui.plan.size}-Week Mileage: ${String.format(Locale.US, "%.1f", doneMi)} / ${String.format(Locale.US, "%.1f", totMi)} mi",
                    color = c.sub,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                StatusPill("$pctMi%", c.grn)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.card2)
                    .border(1.dp, c.bdr, RoundedCornerShape(999.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(miBarProgress.value)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.horizontalGradient(listOf(c.ind, c.grn)))
                )
            }

            // Summary Tiles
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                StatTile("Runs Done", "$doneRuns/$totRuns", "", Modifier.weight(1f))
                StatTile("Lifts Logged", "$doneLifts", "", Modifier.weight(1f))
                StatTile("Active Week", "W${ui.state.wk}/${ui.plan.size}", "", Modifier.weight(1f))
            }

            // Tappable Animated Mileage Load Bar Chart (wave rise with HybridEase)
            Text(
                "${ui.plan.size}-WEEK MILEAGE LOAD (TAP BAR TO JUMP)",
                color = c.sub,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                wkBars.forEachIndexed { idx, bar ->
                    val targetFrac = ((bar.plannedMi / maxWkMi).toFloat()).coerceIn(0.12f, 1f)
                    val animFrac = remember(bar.w) { Animatable(0.06f) }
                    LaunchedEffect(bar.w, targetFrac) {
                        if (mult > 0.05f) {
                            delay((idx * 22L * mult).toLong())
                        }
                        animFrac.animateTo(
                            targetValue = targetFrac,
                            animationSpec = tween((380f * mult).toInt().coerceAtLeast(1), easing = HybridEase)
                        )
                    }
                    val col = when {
                        bar.tag == "RACE" -> c.red
                        bar.tag == "PEAK" -> c.pur
                        bar.tag == "DELOAD" -> c.amb
                        bar.doneMi > 0.0 -> c.grn
                        else -> c.ind
                    }
                    val alpha = if (bar.w == ui.state.wk) 1f else 0.72f
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pressScale(0.90f) { vm.jumpToDay(bar.w, 0) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(animFrac.value)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                    .background(col.copy(alpha = alpha))
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text("${bar.w}", color = c.sub, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            // 4 Pace Zones (min/mi + treadmill mph)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                StatTile("Easy Zone", VdotEngine.fmtPace(pz.e), VdotEngine.toMph(pz.e), Modifier.weight(1f), valueSp = 14)
                StatTile("Half Marathon", VdotEngine.fmtPace(pz.hm), VdotEngine.toMph(pz.hm), Modifier.weight(1f), valueSp = 14)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                StatTile("Threshold", VdotEngine.fmtPace(pz.t), VdotEngine.toMph(pz.t), Modifier.weight(1f), valueSp = 14)
                StatTile("5K / Interval", VdotEngine.fmtPace(pz.i), VdotEngine.toMph(pz.i), Modifier.weight(1f), valueSp = 14)
            }
        }

        // 2. Running Shoe Mileage Card
        HybridCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Running Shoe Mileage", color = c.txt, fontSize = 16.sp, fontWeight = FontWeight.Black)
                SmallActionChip("+ Add Shoe", c.card2, c.txt, c.bdr2, onOpenAddShoe)
            }
            ui.state.shoes.forEach { sh ->
                val pct = min(100, ((sh.mi / sh.max.coerceAtLeast(1.0)) * 100.0).roundToInt())
                val warn = pct >= 85
                val animShoePct by animateFloatAsState(
                    targetValue = pct / 100f,
                    animationSpec = tween((480f * mult).toInt().coerceAtLeast(1), easing = HybridEase),
                    label = "shoe_pct"
                )
                val shoeBarCol by animateColorAsState(
                    targetValue = if (warn) c.red else c.indL,
                    animationSpec = tween(240, easing = HybridEase),
                    label = "shoe_col"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(c.card2)
                        .border(1.dp, c.bdr, RoundedCornerShape(11.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(sh.name, color = c.txt, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            if (warn) StatusPill("REPLACE SOON", c.red)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${String.format(Locale.US, "%.1f", sh.mi)} / ${sh.max.roundToInt()} mi",
                                color = c.sub,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            KebabMenuButton(
                                buildList {
                                    add(MenuAction("✎ Edit Shoe") { onOpenEditShoe(sh) })
                                    if (ui.state.shoes.size > 1) {
                                        add(MenuAction("✕ Delete Shoe", isDanger = true) { vm.deleteShoe(sh.id) })
                                    }
                                }
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.card)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animShoePct)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(shoeBarCol)
                        )
                    }
                }
            }
        }

        // 3. 14-Week Bodyweight Trend Card (TARGET -2.0/WK)
        HybridCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${ui.plan.size}-Week Bodyweight Trend", color = c.txt, fontSize = 16.sp, fontWeight = FontWeight.Black)
                StatusPill(
                    "TARGET ${String.format(Locale.US, "%.1f", ui.activeRegimen.targetWeightLossPerWeek)}/WK",
                    c.indL
                )
            }

            if (bwSummary.points.isEmpty()) {
                Text(
                    "Log morning weigh-ins on the Today tab (including Sat/Sun) to unlock your 7-day rolling trendline and weekly rate.",
                    color = c.sub,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    StatTile(
                        "7D Rolling Avg",
                        bwSummary.latest7dAvg?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                        "lbs (${bwSummary.points.size} logs)",
                        Modifier.weight(1f)
                    )
                    StatTile(
                        "Block Change",
                        bwSummary.blockChangeLbs?.let { String.format(Locale.US, "%+.1f", it) } ?: "--",
                        "${bwSummary.spanDays}d span",
                        Modifier.weight(1f)
                    )
                    StatTile(
                        "Weekly Rate",
                        bwSummary.weeklyRateLbs?.let { String.format(Locale.US, "%+.1f/wk", it) } ?: "--",
                        bwSummary.statusBadge,
                        Modifier.weight(1f)
                    )
                }

                // Animated Trend Canvas: Daily dots + left-to-right drawing 7-Day Rolling Avg polyline
                if (bwSummary.points.size >= 2) {
                    val pts = bwSummary.points
                    val minW = min(pts.minOf { it.weightLbs }, pts.minOf { it.rolling7dAvg }) - 0.8
                    val maxW = max(pts.maxOf { it.weightLbs }, pts.maxOf { it.rolling7dAvg }) + 0.8
                    val rangeW = (maxW - minW).coerceAtLeast(1.0)
                    val maxDay = pts.last().dayOffset.coerceAtLeast(1L).toFloat()

                    val drawProg = remember(pts) { Animatable(0f) }
                    LaunchedEffect(pts) {
                        drawProg.snapTo(0f)
                        drawProg.animateTo(
                            targetValue = 1f,
                            animationSpec = tween((760f * mult).toInt().coerceAtLeast(1), easing = HybridEase)
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(116.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.card2)
                            .border(1.dp, c.bdr, RoundedCornerShape(10.dp))
                    ) {
                        val padX = 14.dp.toPx()
                        val padY = 12.dp.toPx()
                        val w = (size.width - padX * 2).coerceAtLeast(1f)
                        val h = (size.height - padY * 2).coerceAtLeast(1f)

                        // Subtle horizontal gridlines
                        for (g in 0..2) {
                            val gy = padY + (g / 2f) * h
                            drawLine(c.bdr, Offset(padX, gy), Offset(size.width - padX, gy), strokeWidth = 1.dp.toPx())
                        }

                        // Daily dots revealed in sync with the polyline sweep
                        pts.forEach { pt ->
                            val frac = pt.dayOffset / maxDay
                            if (frac <= drawProg.value + 0.05f) {
                                val dotAlpha = ((drawProg.value + 0.05f - frac) / 0.15f).coerceIn(0f, 1f) * 0.65f
                                val x = padX + frac * w
                                val y = padY + (1f - ((pt.weightLbs - minW) / rangeW).toFloat()) * h
                                drawCircle(c.sub.copy(alpha = dotAlpha), radius = 3.2.dp.toPx(), center = Offset(x, y))
                            }
                        }

                        // 7-day rolling avg polyline animated with PathMeasure
                        val fullPath = Path()
                        pts.forEachIndexed { idx, pt ->
                            val x = padX + (pt.dayOffset / maxDay) * w
                            val y = padY + (1f - ((pt.rolling7dAvg - minW) / rangeW).toFloat()) * h
                            if (idx == 0) fullPath.moveTo(x, y) else fullPath.lineTo(x, y)
                        }
                        val measure = PathMeasure()
                        measure.setPath(fullPath, false)
                        val drawPath = Path()
                        val segLen = measure.length * drawProg.value
                        if (segLen > 0f) {
                            measure.getSegment(0f, segLen, drawPath, true)
                        }
                        drawPath(
                            path = drawPath,
                            color = c.indL,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("● Daily Weigh-In   ━━ 7-Day Rolling Avg", color = c.sub, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        StatusPill(bwSummary.statusBadge, if (bwSummary.isOnTarget) c.grn else c.amb)
                    }
                }
                Text(bwSummary.statusDetail, color = c.sub, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // 4. Weekly Readiness & VDOT Card
        HybridCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Weekly Readiness & VDOT", color = c.txt, fontSize = 16.sp, fontWeight = FontWeight.Black)
                CompactDropdown(
                    selectedLabel = "Week ${ui.state.audWk}",
                    options = ui.plan.map { it.w.toString() to "Week ${it.w}" },
                    onSelect = { it.toIntOrNull()?.let(vm::setAuditWeek) },
                    modifier = Modifier.width(104.dp),
                    height = 30.dp
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("SLEEP QUALITY: ${aud.s} / 5", color = c.sub, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                Slider(
                    value = aud.s.toFloat(),
                    onValueChange = { vm.setReadiness(sleep = it.roundToInt()) },
                    valueRange = 1f..5f,
                    steps = 3,
                    colors = SliderDefaults.colors(thumbColor = c.indL, activeTrackColor = c.ind)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("JOINT INTEGRITY: ${aud.j} / 5", color = c.sub, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                Slider(
                    value = aud.j.toFloat(),
                    onValueChange = { vm.setReadiness(joints = it.roundToInt()) },
                    valueRange = 1f..5f,
                    steps = 3,
                    colors = SliderDefaults.colors(thumbColor = c.indL, activeTrackColor = c.ind)
                )
            }

            VdotTimeTrialBox(ui = ui, vm = vm)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, c.bdr2, RoundedCornerShape(10.dp))
                    .pressScale(0.97f, onClick = onCopyCoachReport),
                contentAlignment = Alignment.Center
            ) {
                Text("Copy Weekly Coach Report", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }

        // 5. JSON Backup & Restore Card
        HybridCard {
            Text("JSON Backup & Restore", color = c.txt, fontSize = 16.sp, fontWeight = FontWeight.Black)
            Text(
                "100% compatible with power-cardio-trainer.web.app JSON backups.",
                color = c.sub,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                SmallActionChip("Export File", c.card2, c.txt, c.bdr2, onExportJsonFile)
                SmallActionChip("Import File", c.card2, c.txt, c.bdr2, onImportJsonFile)
                SmallActionChip("Copy / Paste", c.card2, c.indL, c.indL.copy(alpha = 0.5f), onOpenJsonModal)
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    valueSp: Int = 16
) {
    val c = LocalHybridColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(c.card2)
            .border(1.dp, c.bdr, RoundedCornerShape(11.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label.uppercase(Locale.US), color = c.sub, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(
            value,
            color = c.txt,
            fontSize = valueSp.sp,
            fontWeight = FontWeight.Black,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1
        )
        if (sub.isNotBlank()) {
            Text(sub, color = c.mut, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
