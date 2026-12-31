package com.hybridtracker.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hybridtracker.app.ui.components.*
import com.hybridtracker.app.ui.theme.LocalHybridColors
import com.hybridtracker.app.ui.theme.parseHexColor
import com.hybridtracker.app.viewmodel.AppUiState
import com.hybridtracker.app.viewmodel.HybridTrackerViewModel
import com.hybridtracker.app.viewmodel.SyncStatus
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    ui: AppUiState,
    vm: HybridTrackerViewModel,
    onOpenAccountManager: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onOpenCustomRegimen: () -> Unit,
    onRequestHealthPermissions: () -> Unit,
    onQuickEdit: (String) -> Unit
) {
    val c = LocalHybridColors.current
    val t = ui.state.trans
    val accMs = (t.acc * t.mult).toInt().coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header Card
        HybridCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ui.state.titles.settingsTitle, color = c.txt, fontSize = 18.sp, fontWeight = FontWeight.Black)
                QuickEditPen(ui.state.qeMode) { onQuickEdit("settingsTitle") }
            }
            Text(
                "Manage athlete profiles, Google SSO, custom plans, Health Connect, Intervals.icu, Cloud Sync, motion speeds, and labels.",
                color = c.sub,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // 1. Multi-User Accounts & Google SSO Card
        HybridCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Athlete Profiles & Google SSO", color = c.txt, fontSize = 15.5.sp, fontWeight = FontWeight.Black)
                StatusPill("${ui.users.size} PROFILE${if (ui.users.size > 1) "S" else ""}", c.indL)
            }
            ui.activeUser?.let { u ->
                val avCol = parseHexColor(u.avatarColorHex)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.card2)
                        .border(1.dp, c.bdr, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(avCol),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(u.displayName.take(1).uppercase(Locale.US), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(u.displayName, color = c.txt, fontSize = 13.5.sp, fontWeight = FontWeight.Black)
                            if (u.isGoogleLinked) StatusPill("GOOGLE", Color(0xFF4285F4))
                        }
                        Text(
                            if (u.email.isNotBlank()) u.email else "Isolated Room persistent storage · ${ui.state.regimens.size} plan(s)",
                            color = c.sub,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            // Continue with Google SSO quick button
            Button(
                onClick = onGoogleSignIn,
                enabled = !ui.isGoogleSigningIn,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF0F172A)
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, c.bdr2),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(40.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF4285F4)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("G", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (ui.isGoogleSigningIn) "Signing in with Google…" else "Continue with Google",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Black
                )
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
                    Text(ui.googleAuthError, color = c.ceilTxt, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.ind)
                        .pressScale(0.97f, onClick = onOpenAccountManager),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Manage Profiles", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, c.bdr2, RoundedCornerShape(10.dp))
                        .pressScale(0.97f, onClick = onOpenCustomRegimen),
                    contentAlignment = Alignment.Center
                ) {
                    Text("+ Custom Plan", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // 2. Android Health Connect Card
        HybridCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Android Health Connect", color = c.txt, fontSize = 15.5.sp, fontWeight = FontWeight.Black)
                val (hcLabel, hcCol) = when {
                    !ui.healthConnectAvailable -> "UNAVAILABLE" to c.mut
                    ui.healthConnectGranted -> "CONNECTED" to c.grn
                    else -> "PERMISSIONS NEEDED" to c.amb
                }
                StatusPill(hcLabel, hcCol)
            }
            Text(
                "Two-way sync for morning weigh-ins and completed running workouts with Android Health Connect.",
                color = c.sub,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
            if (!ui.healthConnectAvailable) {
                Text(
                    "Install or enable Health Connect from Google Play to sync weigh-ins & workouts.",
                    color = c.amb,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            } else if (!ui.healthConnectGranted) {
                Button(
                    onClick = onRequestHealthPermissions,
                    colors = ButtonDefaults.buttonColors(containerColor = c.ind),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Text("Grant Health Connect Access", fontSize = 12.5.sp, fontWeight = FontWeight.Black)
                }
            } else {
                Button(
                    onClick = { vm.syncWithHealthConnect() },
                    enabled = !ui.isHealthSyncing,
                    colors = ButtonDefaults.buttonColors(containerColor = c.grn),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Text(
                        if (ui.isHealthSyncing) "Syncing Health Connect..." else "Sync Weigh-Ins & Runs Now",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        // 3. Intervals.icu Run Sync Card
        HybridCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Intervals.icu Run Sync", color = c.txt, fontSize = 15.5.sp, fontWeight = FontWeight.Black)
                val hasKey = ui.state.intervals.apiKey.isNotBlank()
                StatusPill(if (hasKey) "READY" else "ADD KEY", if (hasKey) c.grn else c.amb)
            }
            Text(
                "Pulls run activities (distance, pace, HR, elevation, surface) from intervals.icu/api/v1/athlete/0/activities." +
                    if (ui.state.intervals.lastSynced.isNotBlank()) " Last synced ${ui.state.intervals.lastSynced}." else "",
                color = c.sub,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            )
            CompactInput(
                value = ui.state.intervals.apiKey,
                onValueChange = { vm.setIntervalsApiKey(it) },
                placeholder = "Personal API Key",
                minHeight = 36.dp
            )
            Button(
                onClick = { vm.syncFromIntervalsIcu() },
                enabled = !ui.isIntervalsSyncing,
                colors = ButtonDefaults.buttonColors(containerColor = c.ind),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(38.dp)
            ) {
                Text(
                    if (ui.isIntervalsSyncing) "Syncing Runs..." else "Sync Runs from Intervals.icu",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        // 4. Optional Cloud Sync (Firebase) Card
        FirebaseCloudSyncCard(ui = ui, vm = vm, accMs = accMs)

        // 5. Transition Speeds Accordion
        val presetName = when {
            t.mult <= 0.05f -> "Off"
            t.mult <= 0.72f -> "Snappy"
            t.mult <= 0.92f -> "Balanced"
            t.mult <= 1.15f -> "Smooth"
            else -> "Cinematic"
        }
        HybridCard {
            SmoothAccordion(
                animDurationMs = accMs,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Transition Speeds", color = c.txt, fontSize = 14.5.sp, fontWeight = FontWeight.Black)
                        StatusPill("$presetName · ${String.format(Locale.US, "%.2g", t.mult)}×", c.indL)
                    }
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tap a preset or drag sliders", color = c.sub, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    SmallActionChip("Reset Speeds", c.card, c.txt, c.bdr2) { vm.resetTransitions() }
                }

                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Off" to 0f, "Snappy" to 0.65f, "Balanced" to 0.85f, "Smooth" to 1.0f, "Cinematic" to 1.45f).forEach { (name, mult) ->
                        val on = abs(t.mult - mult) < 0.05f
                        val pillBg by animateColorAsState(
                            targetValue = if (on) c.ind.copy(alpha = 0.24f) else c.card,
                            animationSpec = tween(180, easing = HybridEase),
                            label = "preset_bg"
                        )
                        val pillBdr by animateColorAsState(
                            targetValue = if (on) c.indL else c.bdr2,
                            animationSpec = tween(180, easing = HybridEase),
                            label = "preset_bdr"
                        )
                        val pillTxt by animateColorAsState(
                            targetValue = if (on) c.txt else c.sub,
                            animationSpec = tween(180, easing = HybridEase),
                            label = "preset_txt"
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(pillBg)
                                .border(1.dp, pillBdr, RoundedCornerShape(999.dp))
                                .pressScale(0.94f) { vm.updateTransitions { it.copy(mult = mult) } }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(name, color = pillTxt, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                TransSlider("Navigation Slide: ${t.nav}ms", t.nav.toFloat(), 0f..600f) { v -> vm.updateTransitions { it.copy(nav = v.roundToInt()) } }
                TransSlider("Segmented Pill: ${t.seg}ms", t.seg.toFloat(), 0f..600f) { v -> vm.updateTransitions { it.copy(seg = v.roundToInt()) } }
                TransSlider("Accordions: ${t.acc}ms", t.acc.toFloat(), 0f..600f) { v -> vm.updateTransitions { it.copy(acc = v.roundToInt()) } }
                TransSlider("3-Dot Menus: ${t.menu}ms", t.menu.toFloat(), 0f..500f) { v -> vm.updateTransitions { it.copy(menu = v.roundToInt()) } }
                TransSlider("Modals: ${t.modal}ms", t.modal.toFloat(), 0f..600f) { v -> vm.updateTransitions { it.copy(modal = v.roundToInt()) } }
                TransSlider("Global Multiplier: ${String.format(Locale.US, "%.2f", t.mult)}×", t.mult, 0f..2f) { v -> vm.updateTransitions { it.copy(mult = (v * 20f).roundToInt() / 20f) } }

                // Live Transition Preview
                var previewB by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.card)
                        .border(1.dp, c.bdr, RoundedCornerShape(10.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("LIVE TRANSITION PREVIEW", color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                    SlidingSegmentedToggle(
                        leftLabel = "Option A",
                        rightLabel = "Option B",
                        isRightSelected = previewB,
                        onSelect = { previewB = it },
                        animDurationMs = (t.seg * t.mult).toInt().coerceAtLeast(1),
                        modifier = Modifier.fillMaxWidth(),
                        height = 32.dp
                    )
                }
            }
        }

        // 6. Global Titles & Headers Card
        HybridCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Global Titles & Headers", color = c.txt, fontSize = 15.5.sp, fontWeight = FontWeight.Black)
                SmallActionChip("Reset Labels", c.card2, c.txt, c.bdr2) { vm.resetTitles() }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.pressScale(0.98f) { vm.setQuickEditMode(!ui.state.qeMode) }
            ) {
                AnimatedCheckBadge(
                    checked = ui.state.qeMode,
                    size = 22.dp,
                    cornerRadius = 6.dp,
                    uncheckedBg = c.card2
                )
                Spacer(Modifier.width(8.dp))
                Text("Quick-Edit Headers Mode (✎)", color = c.txt, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
            }

            SmoothAccordion(
                title = { Text("App & Navigation Labels (10)", color = c.txt, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold) },
                animDurationMs = accMs
            ) {
                val ti = ui.state.titles
                TitleField("App Title", ti.appTitle) { v -> vm.updateTitle { it.copy(appTitle = v) } }
                TitleField("Countdown Label", ti.countdownLbl) { v -> vm.updateTitle { it.copy(countdownLbl = v) } }
                TitleField("Weigh-In Label", ti.weighInLbl) { v -> vm.updateTitle { it.copy(weighInLbl = v) } }
                TitleField("Nav: Today", ti.navToday) { v -> vm.updateTitle { it.copy(navToday = v) } }
                TitleField("Nav: Plan", ti.navPlan) { v -> vm.updateTitle { it.copy(navPlan = v) } }
                TitleField("Nav: Coach", ti.navCoach) { v -> vm.updateTitle { it.copy(navCoach = v) } }
                TitleField("Nav: Settings", ti.navSettings) { v -> vm.updateTitle { it.copy(navSettings = v) } }
                TitleField("Plan Header", ti.planTitle) { v -> vm.updateTitle { it.copy(planTitle = v) } }
                TitleField("Coach Header", ti.coachTitle) { v -> vm.updateTitle { it.copy(coachTitle = v) } }
                TitleField("Settings Header", ti.settingsTitle) { v -> vm.updateTitle { it.copy(settingsTitle = v) } }
            }

            SmoothAccordion(
                title = { Text("Week Dropdown Labels (W1–W${ui.plan.size})", color = c.txt, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold) },
                animDurationMs = accMs
            ) {
                ui.plan.forEach { wk ->
                    val defPh = "W${wk.w} · ${String.format(Locale.US, "%.1f", wk.mi)}mi ${wk.phase}"
                    TitleField(
                        label = "Week ${wk.w} Label",
                        value = ui.state.wkTitles["w${wk.w}"].orEmpty(),
                        placeholder = defPh
                    ) { vm.updateWeekTitle(wk.w, it) }
                }
            }
        }
    }
}

@Composable
private fun FirebaseCloudSyncCard(
    ui: AppUiState,
    vm: HybridTrackerViewModel,
    accMs: Int
) {
    val c = LocalHybridColors.current
    val fb = ui.state.firebase
    var email by remember(fb.email) { mutableStateOf(fb.email) }
    var password by remember { mutableStateOf("") }

    val (pillTxt, pillCol) = when {
        !fb.enabled || fb.idToken.isBlank() -> "LOCAL ONLY" to c.sub
        ui.syncStatus == SyncStatus.SYNCING -> "SYNCING..." to c.indL
        ui.syncStatus == SyncStatus.CLOUD_SYNCED -> "SYNCED" to c.grn
        ui.syncStatus == SyncStatus.ERROR -> "ERROR" to c.red
        else -> "OFFLINE" to c.amb
    }

    HybridCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Cloud Sync (Firebase)", color = c.txt, fontSize = 15.5.sp, fontWeight = FontWeight.Black)
            StatusPill(pillTxt, pillCol)
        }
        Text(
            if (fb.enabled && fb.idToken.isNotBlank()) {
                "Signed in as ${fb.email}" + if (fb.lastSynced.isNotBlank()) " · Last synced ${fb.lastSynced}" else ""
            } else {
                "Optional cross-device Firestore sync at users/{uid}/hybridTracker/state with lastModified overwrite guard."
            },
            color = c.sub,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
        if (ui.syncMessage.isNotBlank()) {
            Text(ui.syncMessage, color = c.red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        if (fb.enabled && fb.idToken.isNotBlank()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { vm.pushToCloudNow(silent = false) },
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, c.bdr2),
                    modifier = Modifier.weight(1f).height(36.dp)
                ) {
                    Text("Sync Now", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { vm.signOutFirebase() },
                    colors = ButtonDefaults.buttonColors(containerColor = c.red.copy(alpha = 0.16f), contentColor = c.red),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(36.dp)
                ) {
                    Text("Sign Out", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        } else {
            SmoothAccordion(
                title = { Text("Configure & Sign In", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) },
                animDurationMs = accMs
            ) {
                TitleField("Firebase Project ID", fb.projectId, "power-cardio-trainer") {
                    vm.updateFirebaseConfig(fb.apiKey, it)
                }
                TitleField("Firebase Web API Key", fb.apiKey, "AIza...") {
                    vm.updateFirebaseConfig(it, fb.projectId)
                }
                TitleField("Email", email, "you@example.com") { email = it }
                TitleField("Password", password, "6+ characters") { password = it }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.signInFirebase(email, password, createAccount = false) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.ind),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Text("Sign In", fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                    OutlinedButton(
                        onClick = { vm.signInFirebase(email, password, createAccount = true) },
                        shape = RoundedCornerShape(9.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, c.bdr2),
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Text("Create Account", color = c.txt, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TransSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    val c = LocalHybridColors.current
    Column {
        Text(label, color = c.sub, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = c.indL, activeTrackColor = c.ind)
        )
    }
}

@Composable
private fun TitleField(
    label: String,
    value: String,
    placeholder: String = "",
    onChange: (String) -> Unit
) {
    val c = LocalHybridColors.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label.uppercase(Locale.US), color = c.sub, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
        CompactInput(value = value, onValueChange = onChange, placeholder = placeholder, minHeight = 32.dp)
    }
}
