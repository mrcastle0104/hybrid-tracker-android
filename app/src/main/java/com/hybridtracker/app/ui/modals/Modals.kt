package com.hybridtracker.app.ui.modals

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hybridtracker.app.domain.*
import com.hybridtracker.app.model.*
import com.hybridtracker.app.service.LiveGpsRunState
import com.hybridtracker.app.ui.components.*
import com.hybridtracker.app.ui.theme.LocalHybridColors
import com.hybridtracker.app.ui.theme.parseHexColor
import com.hybridtracker.app.viewmodel.AppUiState
import java.time.LocalDate
import java.util.Locale

@Composable
fun HybridModalContainer(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalHybridColors.current
    val modalMs = LocalModalAnimMs.current.coerceAtLeast(1)
    val enterProg = remember { Animatable(0f) }
    val slidePx = with(LocalDensity.current) { 26.dp.toPx() }

    LaunchedEffect(Unit) {
        enterProg.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = modalMs, easing = HybridEase)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f * enterProg.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            val shape = RoundedCornerShape(16.dp)
            val p = enterProg.value
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .graphicsLayer {
                        alpha = p
                        translationY = slidePx * (1f - p)
                        val s = 0.96f + 0.04f * p
                        scaleX = s
                        scaleY = s
                    }
                    .clip(shape)
                    .background(c.card)
                    .border(1.dp, c.bdr2, shape)
                    .clickable(enabled = false) {}
                    .padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, color = c.txt, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(c.card2)
                            .border(1.dp, c.bdr, RoundedCornerShape(9.dp))
                            .pressScale(0.90f, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", color = c.sub, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                    content = content
                )
            }
        }
    }
}

// ==================== 1. KG PLATE CALCULATOR MODAL ====================

@Composable
fun PlateCalculatorDialog(
    initialLbs: Double,
    onDismiss: () -> Unit
) {
    val c = LocalHybridColors.current
    val segMs = LocalSegAnimMs.current.coerceAtLeast(1)
    val accMs = LocalAccAnimMs.current.coerceAtLeast(1)
    var lbsStr by remember { mutableStateOf(String.format(Locale.US, "%.0f", initialLbs)) }
    var kgStr by remember { mutableStateOf(String.format(Locale.US, "%.1f", PlateCalculatorEngine.lbsToKg(initialLbs))) }
    var barKg by remember { mutableStateOf(20.0) }
    var mode by remember { mutableStateOf(PlateMode.PER_SIDE) }
    var useCollars by remember { mutableStateOf(false) }

    val targetKg = kgStr.toDoubleOrNull() ?: 0.0
    val targetLbs = lbsStr.toDoubleOrNull() ?: 0.0

    val mainRes = remember(targetKg, barKg, mode, useCollars) {
        PlateCalculatorEngine.calculate(targetKg, barKg, mode, useCollars)
    }
    val boRes = remember(targetLbs, barKg, mode, useCollars) {
        PlateCalculatorEngine.calculateBackOff(targetLbs, barKg, mode, useCollars)
    }

    HybridModalContainer(title = "kg Plate Calculator", onDismiss = onDismiss) {
        // Synced Target Load (lbs) & Total Load (kg)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("TARGET LOAD (LBS)", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                CompactInput(
                    value = lbsStr,
                    onValueChange = { txt ->
                        lbsStr = txt
                        txt.toDoubleOrNull()?.let { v ->
                            kgStr = String.format(Locale.US, "%.1f", PlateCalculatorEngine.lbsToKg(v))
                        }
                    },
                    keyboardType = KeyboardType.Decimal,
                    textAlign = TextAlign.Center
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("TOTAL LOAD (KG)", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                CompactInput(
                    value = kgStr,
                    onValueChange = { txt ->
                        kgStr = txt
                        txt.toDoubleOrNull()?.let { v ->
                            lbsStr = String.format(Locale.US, "%.1f", PlateCalculatorEngine.kgToLbs(v))
                        }
                    },
                    keyboardType = KeyboardType.Decimal,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Bar / Pin Tare Chips with smooth animated selection & pressScale
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("BAR / PIN TARE", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PlateCalculatorEngine.TARE_OPTIONS.forEach { (tareVal, label) ->
                    val on = barKg == tareVal
                    val chipBg by animateColorAsState(
                        targetValue = if (on) c.ind else c.card2,
                        animationSpec = tween(180, easing = HybridEase),
                        label = "tare_bg"
                    )
                    val chipBdr by animateColorAsState(
                        targetValue = if (on) c.indL else c.bdr2,
                        animationSpec = tween(180, easing = HybridEase),
                        label = "tare_bdr"
                    )
                    val chipTxt by animateColorAsState(
                        targetValue = if (on) Color.White else c.sub,
                        animationSpec = tween(180, easing = HybridEase),
                        label = "tare_txt"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(chipBg)
                            .border(1.dp, chipBdr, RoundedCornerShape(9.dp))
                            .pressScale(0.94f) {
                                barKg = tareVal
                                if (tareVal == 0.0) mode = PlateMode.SINGLE_PIN
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = chipTxt, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }
            }
        }

        // Gliding Mode Toggle: PER SIDE (×2) vs SINGLE PIN (×1)
        SlidingSegmentedToggle(
            leftLabel = "PER SIDE (×2)",
            rightLabel = "SINGLE PIN (×1)",
            isRightSelected = mode == PlateMode.SINGLE_PIN,
            onSelect = { single -> mode = if (single) PlateMode.SINGLE_PIN else PlateMode.PER_SIDE },
            animDurationMs = segMs,
            pillStyle = true,
            height = 30.dp,
            modifier = Modifier.fillMaxWidth()
        )

        AnimatedVisibility(
            visible = mode == PlateMode.PER_SIDE,
            enter = expandVertically(tween(accMs, easing = HybridEase)) + fadeIn(tween(accMs, easing = HybridEase)),
            exit = shrinkVertically(tween(accMs, easing = HybridEase)) + fadeOut(tween((accMs * 0.7f).toInt().coerceAtLeast(1)))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.pressScale(0.98f) { useCollars = !useCollars }
            ) {
                AnimatedCheckBadge(
                    checked = useCollars,
                    size = 22.dp,
                    cornerRadius = 6.dp,
                    uncheckedBg = c.card2
                )
                Spacer(Modifier.width(8.dp))
                Text("2.5kg Collars (+5.0 kg total tare)", color = c.sub, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Main Plate Breakdown Box
        PlateResultCard(
            header = if (mode == PlateMode.PER_SIDE) "PLATES PER SIDE" else "PLATES ON PIN",
            result = mainRes
        )

        // -15% Back-Off Breakdown Box
        PlateResultCard(
            header = "-15% BACK-OFF (${String.format(Locale.US, "%.0f", boRes.targetLbs)} lbs)",
            result = boRes,
            accentColor = c.amb
        )
    }
}

@Composable
private fun PlateResultCard(
    header: String,
    result: PlateLoadResult,
    accentColor: Color? = null
) {
    val c = LocalHybridColors.current
    val segMs = LocalSegAnimMs.current.coerceAtLeast(1)
    val diffSign = if (result.diffLbs >= 0.0) "+" else ""
    val actualPill = String.format(
        Locale.US,
        "%.1fkg · %.1flbs (%s%.1f)",
        result.actualTotalKg,
        result.actualTotalLbs,
        diffSign,
        result.diffLbs
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(c.card2)
            .border(1.dp, accentColor?.copy(alpha = 0.4f) ?: c.bdr, RoundedCornerShape(11.dp))
            .animateContentSize(tween(segMs, easing = HybridEase))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(header, color = accentColor ?: c.indL, fontSize = 10.sp, fontWeight = FontWeight.Black)
            StatusPill(actualPill, accentColor ?: c.grn)
        }
        if (result.plates.isEmpty()) {
            Text("Bar / empty pin only — no plates needed.", color = c.sub, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        } else {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                result.plates.forEach { plate ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(plate.bgHex))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "${plate.label}kg",
                            color = Color(plate.textHex),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

// ==================== 2. LIVE GPS RUN TRACKER MODAL ====================

@Composable
fun LiveGpsRunDialog(
    gps: LiveGpsRunState,
    onTogglePause: () -> Unit,
    onDiscard: () -> Unit,
    onFinishAndSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalHybridColors.current
    HybridModalContainer(title = "Live GPS Run · ${gps.runTitle}", onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LivePulsingDot(
                    color = if (gps.paused) c.amb else c.grn,
                    active = !gps.paused,
                    size = 8.dp
                )
                StatusPill(
                    if (gps.paused) "PAUSED" else "GPS TRACKING LIVE",
                    if (gps.paused) c.amb else c.grn
                )
            }
            Text("${gps.points.size} GPS pts", color = c.sub, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        // Live Metric Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GpsMetricTile("DISTANCE", String.format(Locale.US, "%.2f mi", gps.distanceMi), c.grn, Modifier.weight(1f))
            GpsMetricTile("TIME", VdotEngine.fmtHMSSeconds(gps.elapsedSec), c.txt, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GpsMetricTile("AVG PACE", gps.currentPaceStr, c.indL, Modifier.weight(1f))
            GpsMetricTile("ELEV GAIN", "${gps.elevGainFt.toInt()} ft", c.amb, Modifier.weight(1f))
        }

        if (gps.points.size >= 2) {
            GpsRouteCanvas(
                points = gps.points,
                strokeColor = c.grn,
                modifier = Modifier.fillMaxWidth().height(130.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.card2)
                    .border(1.dp, c.bdr, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Acquiring GPS satellites… move outdoors to draw live route.",
                    color = c.sub,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onTogglePause,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, c.bdr2),
                modifier = Modifier.weight(1f).height(40.dp)
            ) {
                Text(if (gps.paused) "Resume" else "Pause", color = c.txt, fontSize = 12.5.sp, fontWeight = FontWeight.Black)
            }
            Button(
                onClick = onFinishAndSave,
                colors = ButtonDefaults.buttonColors(containerColor = c.grn),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.4f).height(40.dp)
            ) {
                Text("Finish & Save Run", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Black)
            }
        }
        TextButton(onClick = onDiscard, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Discard Session", color = c.red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun GpsMetricTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val c = LocalHybridColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(c.card2)
            .border(1.dp, c.bdr, RoundedCornerShape(11.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
        Text(
            value,
            color = color,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

// ==================== 3. ACCOUNT / PROFILE SWITCHER MODAL ====================

@Composable
fun AccountManagerDialog(
    ui: AppUiState,
    onGoogleSignIn: () -> Unit,
    onGoogleSignOut: () -> Unit,
    onSwitchUser: (String, String) -> Boolean,
    onCreateUser: (String, String, String, String) -> Unit,
    onDeleteUser: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalHybridColors.current
    val accMs = LocalAccAnimMs.current.coerceAtLeast(1)
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    val avatarColors = listOf("#4f46e5", "#22c55e", "#a855f7", "#f59e0b", "#ef4444", "#0ea5e9")
    var chosenColor by remember { mutableStateOf(avatarColors.first()) }
    var pinPromptUser by remember { mutableStateOf<UserProfile?>(null) }
    var pinAttempt by remember { mutableStateOf("") }

    HybridModalContainer(title = "Athlete Accounts & Profiles", onDismiss = onDismiss) {
        Text(
            "Sign in with Google or switch athlete profiles. Every profile keeps its own persistent training regimens, run logs, strength sets, weigh-ins, and shoes.",
            color = c.sub,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )

        // Google Single Sign-On Primary Action Button
        Button(
            onClick = onGoogleSignIn,
            enabled = !ui.isGoogleSigningIn,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF0F172A)
            ),
            border = BorderStroke(1.dp, c.bdr2),
            shape = RoundedCornerShape(11.dp),
            modifier = Modifier.fillMaxWidth().height(44.dp)
        ) {
            if (ui.isGoogleSigningIn) {
                CircularProgressIndicator(
                    color = Color(0xFF4285F4),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Signing in with Google…", fontSize = 13.sp, fontWeight = FontWeight.Black)
            } else {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF4285F4)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("G", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.width(9.dp))
                Text("Continue with Google", fontSize = 13.5.sp, fontWeight = FontWeight.Black)
            }
        }

        AnimatedVisibility(
            visible = ui.googleAuthError.isNotBlank(),
            enter = expandVertically(tween(accMs, easing = HybridEase)) + fadeIn(tween(accMs, easing = HybridEase)),
            exit = shrinkVertically(tween(accMs, easing = HybridEase)) + fadeOut(tween((accMs * 0.7f).toInt().coerceAtLeast(1)))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(c.red.copy(alpha = 0.12f))
                    .border(1.dp, c.red.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                    .padding(9.dp)
            ) {
                Text(
                    ui.googleAuthError,
                    color = c.ceilTxt,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 15.sp
                )
            }
        }

        AnimatedVisibility(
            visible = pinPromptUser != null,
            enter = expandVertically(tween(accMs, easing = HybridEase)) + fadeIn(tween(accMs, easing = HybridEase)),
            exit = shrinkVertically(tween(accMs, easing = HybridEase)) + fadeOut(tween((accMs * 0.7f).toInt().coerceAtLeast(1)))
        ) {
            pinPromptUser?.let { target ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(c.card2)
                        .border(1.dp, c.indL, RoundedCornerShape(11.dp))
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Enter PIN for ${target.displayName}", color = c.txt, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    CompactInput(
                        value = pinAttempt,
                        onValueChange = { pinAttempt = it },
                        placeholder = "4-digit PIN",
                        keyboardType = KeyboardType.NumberPassword
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallActionChip("Cancel", c.card, c.sub, c.bdr2) {
                            pinPromptUser = null
                            pinAttempt = ""
                        }
                        SmallActionChip("Unlock & Switch", c.ind, Color.White, c.indL) {
                            if (onSwitchUser(target.id, pinAttempt)) {
                                pinPromptUser = null
                                pinAttempt = ""
                                onDismiss()
                            }
                        }
                    }
                }
            }
        }

        // Existing Profiles List
        ui.users.forEach { user ->
            val isActive = user.id == ui.activeUser?.id
            val avCol = parseHexColor(user.avatarColorHex)
            val rowBg by animateColorAsState(
                targetValue = if (isActive) c.ind.copy(alpha = 0.16f) else c.card2,
                animationSpec = tween(200, easing = HybridEase),
                label = "prof_bg"
            )
            val rowBdr by animateColorAsState(
                targetValue = if (isActive) c.indL else c.bdr,
                animationSpec = tween(200, easing = HybridEase),
                label = "prof_bdr"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(rowBg)
                    .border(1.dp, rowBdr, RoundedCornerShape(11.dp))
                    .pressScale(0.98f) {
                        if (!isActive) {
                            if (user.passcode.isNotBlank()) {
                                pinPromptUser = user
                                pinAttempt = ""
                            } else {
                                onSwitchUser(user.id, "")
                                onDismiss()
                            }
                        }
                    }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(avCol),
                    contentAlignment = Alignment.Center
                ) {
                    Text(user.displayName.take(1).uppercase(Locale.US), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(user.displayName, color = c.txt, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        if (isActive) StatusPill("ACTIVE", c.grn)
                        if (user.isGoogleLinked) StatusPill("GOOGLE", Color(0xFF4285F4))
                        if (user.passcode.isNotBlank()) StatusPill("PIN", c.amb)
                    }
                    if (user.email.isNotBlank()) {
                        Text(user.email, color = c.sub, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
                if (isActive && user.isGoogleLinked) {
                    SmallActionChip("Sign Out", c.card, c.sub, c.bdr2, onGoogleSignOut)
                }
                if (ui.users.size > 1) {
                    SmallActionChip("✕", c.red.copy(alpha = 0.14f), c.red, c.red.copy(alpha = 0.35f)) {
                        onDeleteUser(user.id)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !showCreate,
            enter = expandVertically(tween(accMs, easing = HybridEase)) + fadeIn(tween(accMs, easing = HybridEase)),
            exit = shrinkVertically(tween(accMs, easing = HybridEase)) + fadeOut(tween((accMs * 0.7f).toInt().coerceAtLeast(1)))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, c.bdr2, RoundedCornerShape(10.dp))
                    .pressScale(0.97f) { showCreate = true },
                contentAlignment = Alignment.Center
            ) {
                Text("+ Create Local Offline Profile", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        AnimatedVisibility(
            visible = showCreate,
            enter = expandVertically(tween(accMs, easing = HybridEase)) + fadeIn(tween(accMs, easing = HybridEase)),
            exit = shrinkVertically(tween(accMs, easing = HybridEase)) + fadeOut(tween((accMs * 0.7f).toInt().coerceAtLeast(1)))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.card2)
                    .border(1.dp, c.bdr2, RoundedCornerShape(12.dp))
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("New Athlete Profile", color = c.txt, fontSize = 13.5.sp, fontWeight = FontWeight.Black)
                CompactInput(newName, { newName = it }, "Display Name (e.g. Alex)")
                CompactInput(newEmail, { newEmail = it }, "Email (optional)")
                CompactInput(newPin, { newPin = it }, "Optional 4-digit PIN", keyboardType = KeyboardType.NumberPassword)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Avatar:", color = c.sub, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    avatarColors.forEach { hex ->
                        val col = parseHexColor(hex)
                        val sel = chosenColor == hex
                        val swatchScale by animateFloatAsState(
                            targetValue = if (sel) 1.18f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "swatch_scale"
                        )
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    scaleX = swatchScale
                                    scaleY = swatchScale
                                }
                                .clip(CircleShape)
                                .background(col)
                                .border(if (sel) 2.5.dp else 0.dp, Color.White, CircleShape)
                                .pressScale(0.90f) { chosenColor = hex }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showCreate = false },
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Text("Cancel", color = c.sub, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            onCreateUser(newName, newEmail, newPin, chosenColor)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.grn),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.weight(1.2f).height(36.dp)
                    ) {
                        Text("Create & Sign In", fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

// ==================== 4. CUSTOM REGIMEN / PLAN BUILDER MODAL ====================

@Composable
fun CustomRegimenDialog(
    onCreate: (String, String, String, String, Int, Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalHybridColors.current
    var name by remember { mutableStateOf("My Custom Hybrid Block") }
    var raceName by remember { mutableStateOf("HALF MARATHON") }
    var template by remember { mutableStateOf("HALF_MARATHON_HYBRID") }
    var startDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var weeks by remember { mutableStateOf(12f) }
    var baseVdot by remember { mutableStateOf("35.0") }
    var targetLoss by remember { mutableStateOf("-1.5") }

    val templateOptions = listOf(
        "HALF_MARATHON_HYBRID" to "Half Marathon + Hypertrophy",
        "TEN_K_HYBRID" to "10K Speed + Hypertrophy",
        "FIVE_K_SPEED" to "5K PR + Upper/Lower",
        "STRENGTH_FOCUS" to "Strength-First Hybrid"
    )

    HybridModalContainer(title = "Create Custom Regimen", onDismiss = onDismiss) {
        Text(
            "Generate your own personalized multi-week running + hypertrophy regimen. Every day can be edited, moved, or swapped.",
            color = c.sub,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
        ModalField("Regimen Name") { CompactInput(name, { name = it }, "e.g. Fall 10K Cut") }
        ModalField("Target Race / Goal") { CompactInput(raceName, { raceName = it }, "e.g. 10K RACE") }
        ModalField("Training Template") {
            CompactDropdown(
                selectedLabel = templateOptions.first { it.first == template }.second,
                options = templateOptions,
                onSelect = { template = it }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalField("Start Date (YYYY-MM-DD)", Modifier.weight(1.2f)) {
                CompactInput(startDate, { startDate = it }, "2027-01-04")
            }
            ModalField("Base VDOT", Modifier.weight(0.8f)) {
                CompactInput(baseVdot, { baseVdot = it }, "35.0", keyboardType = KeyboardType.Decimal)
            }
        }
        Column {
            Text("DURATION: ${weeks.toInt()} WEEKS", color = c.sub, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            Slider(
                value = weeks,
                onValueChange = { weeks = it },
                valueRange = 4f..24f,
                steps = 19,
                colors = SliderDefaults.colors(thumbColor = c.indL, activeTrackColor = c.ind)
            )
        }
        ModalField("Weekly Bodyweight Target (lbs/wk)") {
            CompactInput(targetLoss, { targetLoss = it }, "-2.0", keyboardType = KeyboardType.Decimal)
        }
        Button(
            onClick = {
                onCreate(
                    name,
                    raceName,
                    template,
                    startDate,
                    weeks.toInt(),
                    baseVdot.toDoubleOrNull()?.coerceIn(20.0, 80.0) ?: 35.0,
                    targetLoss.toDoubleOrNull() ?: -2.0
                )
                onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = c.ind),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(42.dp)
        ) {
            Text("Build & Activate Regimen", fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
    }
}

// ==================== 5. EDIT RUN MODAL ====================

@Composable
fun EditRunDialog(
    run: RunSession,
    onRestoreDefault: () -> Unit,
    onSave: (String, Double, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalHybridColors.current
    var title by remember { mutableStateOf(run.title) }
    var mi by remember { mutableStateOf(run.mi.toString()) }
    var dur by remember { mutableStateOf(run.dur) }
    var ceil by remember { mutableStateOf(run.ceil) }
    var brief by remember { mutableStateOf(run.brief) }
    var splits by remember {
        mutableStateOf(run.splits.joinToString("\n") { "${it.main} | ${it.sub} | ${it.tag}" })
    }

    HybridModalContainer(title = "Edit Run", onDismiss = onDismiss) {
        ModalField("Title") { CompactInput(title, { title = it }) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalField("Distance (mi)", Modifier.weight(1f)) { CompactInput(mi, { mi = it }, keyboardType = KeyboardType.Decimal) }
            ModalField("Duration", Modifier.weight(1f)) { CompactInput(dur, { dur = it }) }
        }
        ModalField("Do Not Exceed Ceiling") { CompactInput(ceil, { ceil = it }) }
        ModalField("Coach Brief") { CompactInput(brief, { brief = it }, singleLine = false, minHeight = 56.dp) }
        ModalField("Splits (1 per line: Main | Elapsed & Cue | Tag)") {
            CompactInput(splits, { splits = it }, singleLine = false, minHeight = 96.dp)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(
                onClick = { onRestoreDefault(); onDismiss() },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, c.bdr2)
            ) {
                Text("Restore Default", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
            Button(
                onClick = {
                    onSave(title, mi.toDoubleOrNull() ?: run.mi, dur, ceil, brief, splits)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.ind),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Save Run", fontSize = 12.5.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

// ==================== 6. ADD / EDIT EXERCISE MODAL ====================

@Composable
fun EditExerciseDialog(
    initial: ExerciseSpec?,
    onSave: (String, String, String, Int, String, Int, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalHybridColors.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var role by remember { mutableStateOf(initial?.role ?: "Hypertrophy") }
    var grp by remember { mutableStateOf(initial?.grp ?: "hPush") }
    var sets by remember { mutableStateOf((initial?.sets ?: 3).toString()) }
    var reps by remember { mutableStateOf(initial?.reps ?: "10-12") }
    var rest by remember { mutableStateOf((initial?.rest ?: 90).toString()) }
    var autoBo by remember { mutableStateOf(initial?.bo ?: false) }

    HybridModalContainer(title = if (initial != null) "Edit Exercise" else "Add Exercise", onDismiss = onDismiss) {
        ModalField("Exercise Name") { CompactInput(name, { name = it }, "e.g. Cable Chest Press") }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalField("Muscle / Role", Modifier.weight(1f)) { CompactInput(role, { role = it }) }
            ModalField("Swap Group", Modifier.weight(1f)) {
                CompactDropdown(
                    selectedLabel = DefaultPlanBuilder.SWAP_GROUP_LABELS.firstOrNull { it.first == grp }?.second ?: grp,
                    options = DefaultPlanBuilder.SWAP_GROUP_LABELS,
                    onSelect = { grp = it }
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ModalField("Sets", Modifier.weight(1f)) { CompactInput(sets, { sets = it }, keyboardType = KeyboardType.Number) }
            ModalField("Reps", Modifier.weight(1f)) { CompactInput(reps, { reps = it }) }
            ModalField("Rest (s)", Modifier.weight(1f)) { CompactInput(rest, { rest = it }, keyboardType = KeyboardType.Number) }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.pressScale(0.98f) { autoBo = !autoBo }
        ) {
            AnimatedCheckBadge(
                checked = autoBo,
                size = 22.dp,
                cornerRadius = 6.dp,
                uncheckedBg = c.card2
            )
            Spacer(Modifier.width(8.dp))
            Text("Auto -15% Back-Offs from Top Set", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = {
                onSave(
                    name,
                    role,
                    grp,
                    sets.toIntOrNull() ?: 3,
                    reps,
                    rest.toIntOrNull() ?: 90,
                    autoBo
                )
                onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = c.ind),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(40.dp)
        ) {
            Text("Save Exercise", fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
    }
}

// ==================== 7. MOVE SESSION MODAL ====================

@Composable
fun MoveSessionDialog(
    ui: AppUiState,
    kind: String,
    onConfirmMove: (Int, Int, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalHybridColors.current
    val accMs = LocalAccAnimMs.current.coerceAtLeast(1)
    val cur = ui.getCurDay()
    var targetWk by remember { mutableStateOf(cur.w) }
    var targetDi by remember { mutableStateOf(cur.di) }
    var swapOnConflict by remember { mutableStateOf(true) }

    val dst = ui.getDay(targetWk, targetDi)
    val existingTitle = if (kind == "run") dst.run?.title else dst.lift?.title
    val conflictBdr by animateColorAsState(
        targetValue = if (existingTitle != null) c.amb else c.bdr,
        animationSpec = tween(220, easing = HybridEase),
        label = "move_bdr"
    )
    val conflictTxt by animateColorAsState(
        targetValue = if (existingTitle != null) c.amb else c.txt,
        animationSpec = tween(220, easing = HybridEase),
        label = "move_txt"
    )

    HybridModalContainer(title = "Move ${if (kind == "run") "Run" else "Lift"}", onDismiss = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalField("Target Week", Modifier.weight(1.3f)) {
                CompactDropdown(
                    selectedLabel = "Week $targetWk (${ui.plan.getOrNull(targetWk - 1)?.phase.orEmpty()})",
                    options = ui.plan.map { it.w.toString() to "Week ${it.w} (${it.phase})" },
                    onSelect = { it.toIntOrNull()?.let { w -> targetWk = w } }
                )
            }
            ModalField("Target Day", Modifier.weight(0.9f)) {
                CompactDropdown(
                    selectedLabel = DefaultPlanBuilder.DAY_NAMES[targetDi],
                    options = DefaultPlanBuilder.DAY_NAMES.mapIndexed { i, n -> i.toString() to n },
                    onSelect = { it.toIntOrNull()?.let { d -> targetDi = d } }
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(c.card2)
                .border(1.dp, conflictBdr, RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            Text(
                if (existingTitle != null) "Conflict on W$targetWk ${dst.name} (${dst.date}): Already has $existingTitle."
                else "Destination W$targetWk ${dst.name} (${dst.date}): Slot is open.",
                color = conflictTxt,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        AnimatedVisibility(
            visible = existingTitle != null,
            enter = expandVertically(tween(accMs, easing = HybridEase)) + fadeIn(tween(accMs, easing = HybridEase)),
            exit = shrinkVertically(tween(accMs, easing = HybridEase)) + fadeOut(tween((accMs * 0.7f).toInt().coerceAtLeast(1)))
        ) {
            ModalField("Conflict Handling") {
                CompactDropdown(
                    selectedLabel = if (swapOnConflict) "Swap both sessions" else "Replace target session",
                    options = listOf("swap" to "Swap both sessions", "replace" to "Replace target session"),
                    onSelect = { swapOnConflict = it == "swap" }
                )
            }
        }
        Button(
            onClick = { onConfirmMove(targetWk, targetDi, swapOnConflict); onDismiss() },
            colors = ButtonDefaults.buttonColors(containerColor = c.ind),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(40.dp)
        ) {
            Text("Confirm Move", fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
    }
}

// ==================== 8. RUNNING SHOE MODAL ====================

@Composable
fun ShoeDialog(
    initial: Shoe?,
    onSave: (String, Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalHybridColors.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var mi by remember { mutableStateOf(initial?.let { String.format(Locale.US, "%.1f", it.mi) } ?: "0") }
    var maxMi by remember { mutableStateOf(initial?.max?.toInt()?.toString() ?: "350") }

    HybridModalContainer(title = if (initial != null) "Edit Running Shoe" else "Add Running Shoe", onDismiss = onDismiss) {
        ModalField("Shoe Name") { CompactInput(name, { name = it }, "Daily Trainer") }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModalField("Current Miles", Modifier.weight(1f)) { CompactInput(mi, { mi = it }, keyboardType = KeyboardType.Decimal) }
            ModalField("Max Life (mi)", Modifier.weight(1f)) { CompactInput(maxMi, { maxMi = it }, keyboardType = KeyboardType.Number) }
        }
        Button(
            onClick = {
                onSave(name, mi.toDoubleOrNull() ?: 0.0, maxMi.toDoubleOrNull() ?: 350.0)
                onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = c.ind),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(40.dp)
        ) {
            Text("Save Shoe", fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
    }
}

// ==================== 9. JSON BACKUP & RESTORE MODAL ====================

@Composable
fun JsonBackupDialog(
    initialJson: String,
    onCopy: (String) -> Unit,
    onRestore: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val c = LocalHybridColors.current
    var text by remember { mutableStateOf(initialJson) }

    HybridModalContainer(title = "JSON Backup & Restore", onDismiss = onDismiss) {
        CompactInput(
            value = text,
            onValueChange = { text = it },
            placeholder = "Paste JSON backup here...",
            singleLine = false,
            minHeight = 160.dp
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onCopy(text) },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, c.bdr2),
                modifier = Modifier.weight(1f).height(38.dp)
            ) {
                Text("Copy JSON", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
            Button(
                onClick = { if (onRestore(text)) onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = c.ind),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(38.dp)
            ) {
                Text("Restore JSON", fontSize = 12.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

// ==================== 10. QUICK-EDIT TITLE MODAL ====================

@Composable
fun EditTitleDialog(
    fieldKey: String,
    initialValue: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalHybridColors.current
    var value by remember { mutableStateOf(initialValue) }

    HybridModalContainer(title = "Edit Label / Header", onDismiss = onDismiss) {
        ModalField(fieldKey) { CompactInput(value, { value = it }) }
        Button(
            onClick = { if (value.isNotBlank()) { onSave(value.trim()); onDismiss() } },
            colors = ButtonDefaults.buttonColors(containerColor = c.ind),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(40.dp)
        ) {
            Text("Save Label", fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun ModalField(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val c = LocalHybridColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label.uppercase(Locale.US), color = c.sub, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        content()
    }
}
