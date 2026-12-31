package com.hybridtracker.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.hybridtracker.app.data.AppDatabase
import com.hybridtracker.app.data.FirebaseCloudSyncClient
import com.hybridtracker.app.data.GoogleAuthManager
import com.hybridtracker.app.data.HealthConnectManager
import com.hybridtracker.app.data.IntervalsIcuClient

class HybridTrackerApp : Application() {

    lateinit var database: AppDatabase
        private set
    lateinit var intervalsClient: IntervalsIcuClient
        private set
    lateinit var healthConnectManager: HealthConnectManager
        private set
    lateinit var firebaseCloudSyncClient: FirebaseCloudSyncClient
        private set
    lateinit var googleAuthManager: GoogleAuthManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        intervalsClient = IntervalsIcuClient()
        healthConnectManager = HealthConnectManager(this)
        firebaseCloudSyncClient = FirebaseCloudSyncClient()
        googleAuthManager = GoogleAuthManager(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val timerChannel = NotificationChannel(
                CHANNEL_REST_TIMER,
                "Workout Rest Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live countdown notification for strength set rest intervals"
                setShowBadge(false)
            }
            val gpsChannel = NotificationChannel(
                CHANNEL_GPS_TRACKER,
                "GPS Run Tracker",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active run GPS tracking and live pace metrics"
                setShowBadge(false)
            }
            nm.createNotificationChannel(timerChannel)
            nm.createNotificationChannel(gpsChannel)
        }
    }

    companion object {
        const val CHANNEL_REST_TIMER = "hybrid_rest_timer"
        const val CHANNEL_GPS_TRACKER = "hybrid_gps_tracker"
    }
}
