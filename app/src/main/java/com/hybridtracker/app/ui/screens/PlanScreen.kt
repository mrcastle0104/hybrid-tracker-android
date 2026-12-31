package com.hybridtracker.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hybridtracker.app.domain.DefaultPlanBuilder
import com.hybridtracker.app.ui.components.*
import com.hybridtracker.app.ui.theme.LocalHybridColors
import com.hybridtracker.app.viewmodel.AppUiState
import com.hybridtracker.app.viewmodel.HybridTrackerViewModel
import java.util.Locale

@Composable
fun PlanScreen(
    ui: AppUiState,
    vm: HybridTrackerViewModel,
    onOpenNewRegimen: () -> Unit,
    onQuickEdit: (String) -> Unit
) {
    val c = LocalHybridColors.current
    val reg = ui.activeRegimen

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header + Multi-Regimen Switcher Card
        HybridCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text(ui.state.titles.planTitle, color = c.txt, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    QuickEditPen(ui.state.qeMode) { onQuickEdit("planTitle") }
                }
                SmallActionChip("+ New Plan", c.ind, Color.White, c.indL, onOpenNewRegimen)
            }
            Text(
                "${DefaultPlanBuilder.fmtShortDate(reg.startDateIso)} – ${DefaultPlanBuilder.fmtShortDate(reg.raceDateIso)}, ${reg.raceDateIso.take(4)} · Tap any day chip to jump",
                color = c.sub,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )

            // User's Training Regimens Strip
            if (ui.state.regimens.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "MY REGIMENS (${ui.state.regimens.size})",
                        color = c.sub,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                    ui.state.regimens.forEach { item ->
                        val active = item.id == reg.id
                        val shape = RoundedCornerShape(10.dp)
                        val rowBg by animateColorAsState(
                            targetValue = if (active) c.ind.copy(alpha = 0.16f) else c.card2,
                            animationSpec = tween(220, easing = HybridEase),
                            label = "reg_bg"
                        )
                        val rowBdr by animateColorAsState(
                            targetValue = if (active) c.indL else c.bdr,
                            animationSpec = tween(220, easing = HybridEase),
                            label = "reg_bdr"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(rowBg)
                                .border(1.dp, rowBdr, shape)
                                .pressScale(0.98f) { vm.switchRegimen(item.id) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(item.name, color = c.txt, fontSize = 12.5.sp, fontWeight = FontWeight.Black)
                                    AnimatedVisibility(
                                        visible = active,
                                        enter = scaleIn(initialScale = 0.75f, animationSpec = tween(200, easing = HybridEase)) + fadeIn(tween(200)),
                                        exit = scaleOut(targetScale = 0.75f, animationSpec = tween(140)) + fadeOut(tween(140))
                                    ) {
                                        StatusPill("ACTIVE", c.grn)
                                    }
                                }
                                Text(
                                    "${item.totalWeeks} weeks · ${item.raceName} · VDOT ${String.format(Locale.US, "%.1f", item.baseVdot)}",
                                    color = c.sub,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (!item.isBuiltInDefault) {
                                SmallActionChip("Delete", c.red.copy(alpha = 0.14f), c.red, c.red.copy(alpha = 0.35f)) {
                                    vm.deleteRegimen(item.id)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Week Cards
        ui.plan.forEach { wk ->
            val days = ui.getVisibleDays(wk.w)
            HybridCard(contentPadding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "W${wk.w} · ${wk.phase}",
                            color = c.txt,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "(${String.format(Locale.US, "%.1f", wk.mi)}mi)",
                            color = c.sub,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    wk.tag?.let { tag ->
                        val col = when (tag) {
                            "RACE" -> c.red
                            "PEAK" -> c.pur
                            else -> c.amb
                        }
                        StatusPill(tag, col)
                    }
                }

                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    days.forEachIndexed { idx, d ->
                        if (d.run == null && d.lift == null) return@forEachIndexed
                        val dLog = ui.getDayLog(d.iso)
                        val isDone = (d.run != null && dLog.runDone) ||
                            (d.run == null && d.lift != null && !d.lift.mob && d.lift.ex.isNotEmpty() &&
                                d.lift.ex.all { ex -> (0 until ex.sets).all { s -> dLog.sets["${ex.id}_$s"]?.done == true } })
                        val txt = if (d.run != null) {
                            "${d.name}: ${d.run.mi}mi"
                        } else {
                            "${d.name}: ${if (d.lift?.mob == true) "Mobility" else "Lift"}"
                        }
                        val chipShape = RoundedCornerShape(9.dp)
                        val chipBg by animateColorAsState(
                            targetValue = if (isDone) c.grn.copy(alpha = 0.16f) else c.card2,
                            animationSpec = tween(200, easing = HybridEase),
                            label = "plan_chip_bg"
                        )
                        val chipBdr by animateColorAsState(
                            targetValue = if (isDone) c.grn.copy(alpha = 0.5f) else c.bdr2,
                            animationSpec = tween(200, easing = HybridEase),
                            label = "plan_chip_bdr"
                        )
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(chipBg)
                                .border(1.dp, chipBdr, chipShape)
                                .pressScale(0.94f) { vm.jumpToDay(wk.w, idx) }
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isDone) "✓ $txt" else txt,
                                color = if (isDone) c.grn else c.txt,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}
