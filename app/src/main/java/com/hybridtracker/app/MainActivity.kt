package com.hybridtracker.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hybridtracker.app.model.Shoe
import com.hybridtracker.app.service.GpsRunTrackerService
import com.hybridtracker.app.ui.components.*
import com.hybridtracker.app.ui.modals.*
import com.hybridtracker.app.ui.screens.CoachDataScreen
import com.hybridtracker.app.ui.screens.PlanScreen
import com.hybridtracker.app.ui.screens.SettingsScreen
import com.hybridtracker.app.ui.screens.TodayScreen
import com.hybridtracker.app.ui.theme.HybridTrackerTheme
import com.hybridtracker.app.ui.theme.LocalHybridColors
import com.hybridtracker.app.viewmodel.HybridTrackerViewModel
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val vm: HybridTrackerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        // Request Android 13+ notification permission for background Rest Timer / GPS notifications
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2001)
            }
        }

        setContent {
            val ui by vm.ui.collectAsStateWithLifecycle()
            val restTimer by vm.restTimerState.collectAsStateWithLifecycle()
            val liveGps by vm.liveGpsState.collectAsStateWithLifecycle()
            val isDark = ui.state.theme == "dark"

            LaunchedEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            HybridTrackerTheme(darkTheme = isDark) {
                HybridTrackerRoot(
                    vm = vm,
                    ui = ui,
                    restTimer = restTimer,
                    liveGps = liveGps
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshHealthConnectStatus()
    }
}

@Composable
private fun HybridTrackerRoot(
    vm: HybridTrackerViewModel,
    ui: com.hybridtracker.app.viewmodel.AppUiState,
    restTimer: com.hybridtracker.app.service.RestTimerState,
    liveGps: com.hybridtracker.app.service.LiveGpsRunState
) {
    val context = LocalContext.current
    val c = LocalHybridColors.current

    // Modal state holders
    var showAccountModal by remember { mutableStateOf(false) }
    var showCustomRegimenModal by remember { mutableStateOf(false) }
    var showEditRunModal by remember { mutableStateOf(false) }
    var moveKind by remember { mutableStateOf<String?>(null) }
    var editExerciseIdx by remember { mutableStateOf<Int?>(null) } // -1 = add new
    var plateCalcLbs by remember { mutableStateOf<Double?>(null) }
    var showLiveGpsModal by remember { mutableStateOf(false) }
    var editShoe by remember { mutableStateOf<Pair<Boolean, Shoe?>>(false to null) }
    var showJsonModal by remember { mutableStateOf(false) }
    var quickEditKey by remember { mutableStateOf<String?>(null) }
    var pendingGpsStart by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Rest timer completion toast
    LaunchedEffect(restTimer.finishedEventId) {
        if (restTimer.finishedEventId > 0L) {
            vm.showToast("Rest complete!")
        }
    }

    // Location permission launcher for Live GPS Run Tracker
    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val pending = pendingGpsStart
        pendingGpsStart = null
        if (granted && pending != null) {
            GpsRunTrackerService.start(context, pending.first, pending.second)
            showLiveGpsModal = true
        } else {
            vm.showToast("Location permission required for GPS tracking")
        }
    }

    // Health Connect permissions launcher
    val hcPermLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        vm.refreshHealthConnectStatus()
    }

    // Android Storage Access Framework (SAF) Export JSON launcher
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(vm.exportJsonString().toByteArray(Charsets.UTF_8))
                }
                vm.showToast("Backup exported ✓")
            }.onFailure {
                vm.showToast("Export failed: ${it.message}")
            }
        }
    }

    // Android Storage Access Framework (SAF) Import JSON launcher
    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()
                vm.importJsonString(raw)
            }.onFailure {
                vm.showToast("Could not read JSON file")
            }
        }
    }

    fun copyToClipboard(label: String, text: String, toastMsg: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        vm.showToast(toastMsg)
    }

    fun launchLiveGps(iso: String, title: String) {
        if (liveGps.active) {
            showLiveGpsModal = true
            return
        }
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine) {
            GpsRunTrackerService.start(context, iso, title)
            showLiveGpsModal = true
        } else {
            pendingGpsStart = iso to title
            locationPermLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    if (ui.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize().background(c.bg),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = c.indL)
        }
        return
    }

    val rings = remember(ui.state, ui.plan) { ui.getWeeklyRings() }
    val mult = ui.state.trans.mult
    val navAnimMs = (ui.state.trans.nav * mult).toInt().coerceAtLeast(1)
    val segAnimMs = (ui.state.trans.seg * mult).toInt().coerceAtLeast(1)
    val accAnimMs = (ui.state.trans.acc * mult).toInt().coerceAtLeast(1)
    val modalAnimMs = (ui.state.trans.modal * mult).toInt().coerceAtLeast(1)
    val scrollState = rememberScrollState()

    // Reset vertical scroll cleanly when switching top-level tabs
    LaunchedEffect(ui.state.tab) {
        scrollState.scrollTo(0)
    }

    CompositionLocalProvider(
        LocalNavAnimMs provides navAnimMs,
        LocalSegAnimMs provides segAnimMs,
        LocalAccAnimMs provides accAnimMs,
        LocalModalAnimMs provides modalAnimMs,
        LocalTransMult provides mult
    ) {
        Scaffold(
            containerColor = c.bg,
            bottomBar = {
                HybridBottomNavBar(
                    activeTab = ui.state.tab,
                    titles = ui.state.titles,
                    onSelectTab = { vm.selectTab(it) }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TopAppBarHeader(
                        ui = ui,
                        onOpenAccounts = { showAccountModal = true },
                        onOpenJson = { showJsonModal = true },
                        onToggleTheme = { vm.toggleTheme() },
                        onQuickEdit = { quickEditKey = it }
                    )

                    WeekStripHeaderCard(
                        ui = ui,
                        rings = rings,
                        onPrevWeek = { vm.prevWeek() },
                        onNextWeek = { vm.nextWeek() },
                        onSelectWeek = { vm.selectWeek(it) },
                        onQuickEditCountdown = { quickEditKey = "countdownLbl" }
                    )

                    // fadeUp tab transition matching power-cardio-trainer.web.app
                    AnimatedContent(
                        targetState = ui.state.tab,
                        transitionSpec = {
                            (slideInVertically(tween(navAnimMs, easing = HybridEase)) { 28 } +
                                fadeIn(tween(navAnimMs, easing = HybridEase))) togetherWith
                                fadeOut(tween((navAnimMs * 0.55f).toInt().coerceAtLeast(1), easing = HybridEase))
                        },
                        label = "tab_content"
                    ) { tab ->
                        when (tab) {
                            "plan" -> PlanScreen(
                                ui = ui,
                                vm = vm,
                                onOpenNewRegimen = { showCustomRegimenModal = true },
                                onQuickEdit = { quickEditKey = it }
                            )
                            "coach" -> CoachDataScreen(
                                ui = ui,
                                vm = vm,
                                onOpenAddShoe = { editShoe = true to null },
                                onOpenEditShoe = { sh -> editShoe = true to sh },
                                onCopyCoachReport = {
                                    copyToClipboard("Coach Report", vm.buildWeeklyCoachReport(), "Weekly Coach Report copied ✓")
                                },
                                onExportJsonFile = {
                                    exportJsonLauncher.launch("hybrid-tracker-backup-${LocalDate.now()}.json")
                                },
                                onImportJsonFile = {
                                    importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                onOpenJsonModal = { showJsonModal = true },
                                onQuickEdit = { quickEditKey = it }
                            )
                            "settings" -> SettingsScreen(
                                ui = ui,
                                vm = vm,
                                onOpenAccountManager = { showAccountModal = true },
                                onGoogleSignIn = { vm.signInWithGoogle(context) },
                                onOpenCustomRegimen = { showCustomRegimenModal = true },
                                onRequestHealthPermissions = {
                                    hcPermLauncher.launch(vm.getHealthConnectPermissions())
                                },
                                onQuickEdit = { quickEditKey = it }
                            )
                            else -> TodayScreen(
                                ui = ui,
                                vm = vm,
                                onOpenEditRun = { showEditRunModal = true },
                                onOpenMove = { kind -> moveKind = kind },
                                onOpenAddExercise = { editExerciseIdx = -1 },
                                onOpenEditExercise = { idx -> editExerciseIdx = idx },
                                onOpenPlateCalc = { lbs -> plateCalcLbs = lbs },
                                onStartLiveGps = { iso, title -> launchLiveGps(iso, title) },
                                onQuickEdit = { quickEditKey = it }
                            )
                        }
                    }

                    // Bottom breathing space above floating rest timer
                    Spacer(Modifier.height(if (restTimer.running) 72.dp else 18.dp))
                }

                // Floating Rest Timer Bar
                FloatingRestTimerBar(
                    timer = restTimer,
                    onAdjust = { vm.adjustRestTimer(it) },
                    onSkip = { vm.skipRestTimer() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                )

                // Top Toast Pill
                ToastOverlay(
                    message = ui.toastMessage,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                )
            }
        }

    // ==================== MODALS ====================

    if (showAccountModal) {
        AccountManagerDialog(
            ui = ui,
            onGoogleSignIn = {
                vm.signInWithGoogle(context) { showAccountModal = false }
            },
            onGoogleSignOut = { vm.signOutGoogle(context) },
            onSwitchUser = { id, pin -> vm.switchUserProfile(id, pin) },
            onCreateUser = { name, email, pin, col -> vm.createUserProfile(name, email, pin, col) },
            onDeleteUser = { vm.deleteUserProfile(it) },
            onDismiss = { showAccountModal = false }
        )
    }

    if (showCustomRegimenModal) {
        CustomRegimenDialog(
            onCreate = { name, race, tpl, start, wks, vdot, loss ->
                vm.createAndActivateCustomRegimen(name, race, tpl, start, wks, vdot, loss)
            },
            onDismiss = { showCustomRegimenModal = false }
        )
    }

    if (showEditRunModal) {
        ui.getCurDay().run?.let { curRun ->
            EditRunDialog(
                run = curRun,
                onRestoreDefault = { vm.restoreDefaultRun() },
                onSave = { title, mi, dur, ceil, brief, splits ->
                    vm.saveEditedRun(title, mi, dur, ceil, brief, splits)
                },
                onDismiss = { showEditRunModal = false }
            )
        }
    }

    editExerciseIdx?.let { idx ->
        val curLift = ui.getCurDay().lift
        val existing = if (idx >= 0) curLift?.ex?.getOrNull(idx) else null
        EditExerciseDialog(
            initial = existing,
            onSave = { name, role, grp, sets, reps, rest, bo ->
                vm.saveExercise(idx, name, role, grp, sets, reps, rest, bo)
            },
            onDismiss = { editExerciseIdx = null }
        )
    }

    moveKind?.let { kind ->
        MoveSessionDialog(
            ui = ui,
            kind = kind,
            onConfirmMove = { wk, di, swap -> vm.moveSession(kind, wk, di, swap) },
            onDismiss = { moveKind = null }
        )
    }

    plateCalcLbs?.let { lbs ->
        PlateCalculatorDialog(
            initialLbs = lbs,
            onDismiss = { plateCalcLbs = null }
        )
    }

    if (showLiveGpsModal) {
        LiveGpsRunDialog(
            gps = liveGps,
            onTogglePause = { GpsRunTrackerService.togglePause(context) },
            onDiscard = {
                GpsRunTrackerService.stop(context)
                showLiveGpsModal = false
                vm.showToast("GPS run discarded")
            },
            onFinishAndSave = {
                vm.saveLiveGpsRun()
                showLiveGpsModal = false
            },
            onDismiss = { showLiveGpsModal = false }
        )
    }

    if (editShoe.first) {
        ShoeDialog(
            initial = editShoe.second,
            onSave = { name, mi, max -> vm.saveShoe(editShoe.second?.id, name, mi, max) },
            onDismiss = { editShoe = false to null }
        )
    }

    if (showJsonModal) {
        JsonBackupDialog(
            initialJson = vm.exportJsonString(),
            onCopy = { copyToClipboard("Hybrid Tracker Backup", it, "Backup JSON copied ✓") },
            onRestore = { vm.importJsonString(it) },
            onDismiss = { showJsonModal = false }
        )
    }

    quickEditKey?.let { key ->
        val ti = ui.state.titles
        val curVal = when (key) {
            "appTitle" -> ti.appTitle
            "countdownLbl" -> ti.countdownLbl
            "weighInLbl" -> ti.weighInLbl
            "planTitle" -> ti.planTitle
            "coachTitle" -> ti.coachTitle
            "settingsTitle" -> ti.settingsTitle
            else -> ""
        }
        EditTitleDialog(
            fieldKey = key,
            initialValue = curVal,
            onSave = { newVal ->
                vm.updateTitle { t ->
                    when (key) {
                        "appTitle" -> t.copy(appTitle = newVal)
                        "countdownLbl" -> t.copy(countdownLbl = newVal)
                        "weighInLbl" -> t.copy(weighInLbl = newVal)
                        "planTitle" -> t.copy(planTitle = newVal)
                        "coachTitle" -> t.copy(coachTitle = newVal)
                        "settingsTitle" -> t.copy(settingsTitle = newVal)
                        else -> t
                    }
                }
                vm.showToast("Label saved ✓")
            },
            onDismiss = { quickEditKey = null }
        )
    }
    }
}
