package com.hybridtracker.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.hybridtracker.app.HybridTrackerApp
import com.hybridtracker.app.MainActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

data class RestTimerState(
    val running: Boolean = false,
    val remainingSec: Int = 0,
    val totalSec: Int = 0,
    val finishedEventId: Long = 0L
)

class RestTimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val sec = max(5, intent.getIntExtra(EXTRA_SECONDS, 90))
                startCountdown(sec)
            }
            ACTION_ADJUST -> {
                val delta = intent.getIntExtra(EXTRA_DELTA, 15)
                val cur = _state.value
                if (cur.running) {
                    val next = max(5, cur.remainingSec + delta)
                    _state.value = cur.copy(
                        remainingSec = next,
                        totalSec = max(cur.totalSec, next)
                    )
                    updateNotification(next)
                }
            }
            ACTION_SKIP -> {
                stopCountdown(completed = false)
            }
        }
        return START_NOT_STICKY
    }

    private fun startCountdown(seconds: Int) {
        timerJob?.cancel()
        _state.value = _state.value.copy(
            running = true,
            remainingSec = seconds,
            totalSec = seconds
        )
        startForeground(NOTIF_ID, buildNotification(seconds))

        timerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                val next = _state.value.remainingSec - 1
                if (next <= 0) {
                    withContext(Dispatchers.Main) {
                        playCompletionChimeAndVibrate()
                        stopCountdown(completed = true)
                    }
                    break
                } else {
                    _state.value = _state.value.copy(remainingSec = next)
                    updateNotification(next)
                }
            }
        }
    }

    private fun stopCountdown(completed: Boolean) {
        timerJob?.cancel()
        timerJob = null
        _state.value = RestTimerState(
            running = false,
            remainingSec = 0,
            totalSec = 0,
            finishedEventId = if (completed) System.currentTimeMillis() else _state.value.finishedEventId
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateNotification(sec: Int) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(sec))
    }

    private fun buildNotification(sec: Int): Notification {
        val m = sec / 60
        val s = sec % 60
        val timeText = "$m:${if (s < 10) "0" else ""}$s"

        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val minusIntent = PendingIntent.getService(
            this, 1,
            Intent(this, RestTimerService::class.java).apply {
                action = ACTION_ADJUST
                putExtra(EXTRA_DELTA, -15)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val plusIntent = PendingIntent.getService(
            this, 2,
            Intent(this, RestTimerService::class.java).apply {
                action = ACTION_ADJUST
                putExtra(EXTRA_DELTA, 15)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val skipIntent = PendingIntent.getService(
            this, 3,
            Intent(this, RestTimerService::class.java).apply {
                action = ACTION_SKIP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, HybridTrackerApp.CHANNEL_REST_TIMER)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("REST $timeText")
            .setContentText("Hybrid Tracker — next set up soon")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "-15s", minusIntent)
            .addAction(0, "+15s", plusIntent)
            .addAction(0, "Skip", skipIntent)
            .build()
    }

    /**
     * Exact 3-pulse 880 Hz chime + [120, 80, 120, 80, 180] ms haptic pulse matching web app beep3().
     */
    private fun playCompletionChimeAndVibrate() {
        // Vibration
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val pattern = longArrayOf(0, 120, 80, 120, 80, 180)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, -1)
            }
        }

        // 3-pulse 880 Hz sine wave audio chime on background thread
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val sampleRate = 44100
                val totalDurationSec = 0.65
                val numSamples = (sampleRate * totalDurationSec).toInt()
                val pcm = ShortArray(numSamples)
                val pulses = listOf(0.0 to 0.14, 0.22 to 0.36, 0.44 to 0.58)
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val active = pulses.any { (start, end) -> t >= start && t <= end }
                    pcm[i] = if (active) {
                        (sin(2.0 * PI * 880.0 * t) * Short.MAX_VALUE * 0.25).toInt().toShort()
                    } else 0
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                delay(750L)
                track.release()
            }
        }
    }

    override fun onDestroy() {
        timerJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIF_ID = 4101
        const val ACTION_START = "com.hybridtracker.app.REST_START"
        const val ACTION_ADJUST = "com.hybridtracker.app.REST_ADJUST"
        const val ACTION_SKIP = "com.hybridtracker.app.REST_SKIP"
        const val EXTRA_SECONDS = "extra_seconds"
        const val EXTRA_DELTA = "extra_delta"

        private val _state = MutableStateFlow(RestTimerState())
        val state: StateFlow<RestTimerState> = _state.asStateFlow()

        fun start(context: Context, seconds: Int) {
            val intent = Intent(context, RestTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SECONDS, seconds)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun adjust(context: Context, deltaSec: Int) {
            val intent = Intent(context, RestTimerService::class.java).apply {
                action = ACTION_ADJUST
                putExtra(EXTRA_DELTA, deltaSec)
            }
            context.startService(intent)
        }

        fun skip(context: Context) {
            val intent = Intent(context, RestTimerService::class.java).apply {
                action = ACTION_SKIP
            }
            context.startService(intent)
        }
    }
}
