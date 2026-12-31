package com.hybridtracker.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.hybridtracker.app.HybridTrackerApp
import com.hybridtracker.app.MainActivity
import com.hybridtracker.app.domain.VdotEngine
import com.hybridtracker.app.model.GpsPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.*

data class LiveGpsRunState(
    val active: Boolean = false,
    val paused: Boolean = false,
    val targetIsoDate: String = "",
    val runTitle: String = "",
    val elapsedSec: Int = 0,
    val distanceMi: Double = 0.0,
    val elevGainFt: Double = 0.0,
    val points: List<GpsPoint> = emptyList()
) {
    val currentPaceStr: String
        get() = if (distanceMi >= 0.02 && elapsedSec > 5) {
            val minPerMi = (elapsedSec / 60.0) / distanceMi
            if (minPerMi in 3.0..30.0) VdotEngine.fmtPace(minPerMi) else "--"
        } else "--"
}

class GpsRunTrackerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var clockJob: Job? = null
    private lateinit var fusedClient: FusedLocationProviderClient

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val cur = _state.value
            if (!cur.active || cur.paused) return

            var distMi = cur.distanceMi
            var elevFt = cur.elevGainFt
            val pts = cur.points.toMutableList()

            for (loc in result.locations) {
                if (loc.accuracy > 45f) continue
                val pt = GpsPoint(
                    lat = loc.latitude,
                    lon = loc.longitude,
                    ele = if (loc.hasAltitude()) loc.altitude else 0.0,
                    ts = loc.time
                )
                val prev = pts.lastOrNull()
                if (prev != null) {
                    val segMeters = haversineMeters(prev.lat, prev.lon, pt.lat, pt.lon)
                    if (segMeters < 2.0 || segMeters > 200.0) continue
                    distMi += segMeters / 1609.344
                    if (loc.hasAltitude() && prev.ele != 0.0) {
                        val deltaM = pt.ele - prev.ele
                        if (deltaM > 1.2 && deltaM < 30.0) {
                            elevFt += deltaM * 3.28084
                        }
                    }
                }
                pts.add(pt)
            }

            _state.value = cur.copy(
                distanceMi = distMi,
                elevGainFt = elevFt,
                points = pts
            )
            updateNotification(_state.value)
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val iso = intent.getStringExtra(EXTRA_ISO).orEmpty()
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Live GPS Run"
                startTracking(iso, title)
            }
            ACTION_PAUSE_TOGGLE -> {
                val cur = _state.value
                if (cur.active) {
                    _state.value = cur.copy(paused = !cur.paused)
                    updateNotification(_state.value)
                }
            }
            ACTION_STOP -> {
                stopTracking()
            }
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startTracking(isoDate: String, title: String) {
        _state.value = LiveGpsRunState(
            active = true,
            paused = false,
            targetIsoDate = isoDate,
            runTitle = title,
            elapsedSec = 0,
            distanceMi = 0.0,
            elevGainFt = 0.0,
            points = emptyList()
        )
        startForeground(NOTIF_ID, buildNotification(_state.value))

        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateDistanceMeters(3f)
            .build()
        runCatching {
            fusedClient.requestLocationUpdates(req, locationCallback, Looper.getMainLooper())
        }

        clockJob?.cancel()
        clockJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val cur = _state.value
                if (cur.active && !cur.paused) {
                    val next = cur.copy(elapsedSec = cur.elapsedSec + 1)
                    _state.value = next
                    if (next.elapsedSec % 5 == 0) {
                        updateNotification(next)
                    }
                }
            }
        }
    }

    private fun stopTracking() {
        clockJob?.cancel()
        clockJob = null
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        _state.value = _state.value.copy(active = false, paused = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateNotification(st: LiveGpsRunState) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(st))
    }

    private fun buildNotification(st: LiveGpsRunState): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val status = if (st.paused) "PAUSED" else "TRACKING"
        val distStr = String.format(Locale.US, "%.2f mi", st.distanceMi)
        val clockStr = VdotEngine.fmtHMSSeconds(st.elapsedSec)

        return NotificationCompat.Builder(this, HybridTrackerApp.CHANNEL_GPS_TRACKER)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("$status · ${st.runTitle}")
            .setContentText("$distStr · $clockStr · ${st.currentPaceStr}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .build()
    }

    override fun onDestroy() {
        clockJob?.cancel()
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIF_ID = 4102
        const val ACTION_START = "com.hybridtracker.app.GPS_START"
        const val ACTION_PAUSE_TOGGLE = "com.hybridtracker.app.GPS_PAUSE_TOGGLE"
        const val ACTION_STOP = "com.hybridtracker.app.GPS_STOP"
        const val EXTRA_ISO = "extra_iso"
        const val EXTRA_TITLE = "extra_title"

        private val _state = MutableStateFlow(LiveGpsRunState())
        val state: StateFlow<LiveGpsRunState> = _state.asStateFlow()

        fun start(context: Context, isoDate: String, title: String) {
            val intent = Intent(context, GpsRunTrackerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ISO, isoDate)
                putExtra(EXTRA_TITLE, title)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun togglePause(context: Context) {
            context.startService(
                Intent(context, GpsRunTrackerService::class.java).apply {
                    action = ACTION_PAUSE_TOGGLE
                }
            )
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, GpsRunTrackerService::class.java).apply {
                    action = ACTION_STOP
                }
            )
        }

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            return 2 * r * asin(sqrt(a))
        }
    }
}
