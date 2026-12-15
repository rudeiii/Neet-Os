package com.example.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Play-Policy-compliant Foreground Service keeping the Focus Timer notification updated
 * while the student minimizes the app.
 */
class FocusTimerService : Service() {

    companion object {
        const val CHANNEL_ID = "neet_os_focus_timer"
        const val NOTIFICATION_ID = 4102
        const val ACTION_START = "com.example.timer.ACTION_START"
        const val ACTION_STOP = "com.example.timer.ACTION_STOP"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_END_EPOCH_MS = "extra_end_epoch_ms"
        const val EXTRA_START_EPOCH_MS = "extra_start_epoch_ms"
        const val EXTRA_IS_STOPWATCH = "extra_is_stopwatch"

        fun startService(
            context: Context,
            subject: String,
            mode: String,
            isStopwatch: Boolean,
            startEpochMs: Long,
            endEpochMs: Long
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SUBJECT, subject)
                putExtra(EXTRA_MODE, mode)
                putExtra(EXTRA_IS_STOPWATCH, isStopwatch)
                putExtra(EXTRA_START_EPOCH_MS, startEpochMs)
                putExtra(EXTRA_END_EPOCH_MS, endEpochMs)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
                // Safe fallback if background launch restrictions apply
            }
        }

        fun stopService(context: Context) {
            try {
                context.stopService(Intent(context, FocusTimerService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        createNotificationChannel()

        val subject = intent?.getStringExtra(EXTRA_SUBJECT) ?: "NEET Study"
        val mode = intent?.getStringExtra(EXTRA_MODE) ?: "POMODORO"
        val isStopwatch = intent?.getBooleanExtra(EXTRA_IS_STOPWATCH, false) ?: false
        val startEpochMs = intent?.getLongExtra(EXTRA_START_EPOCH_MS, System.currentTimeMillis()) ?: System.currentTimeMillis()
        val endEpochMs = intent?.getLongExtra(EXTRA_END_EPOCH_MS, System.currentTimeMillis() + 25 * 60_000L) ?: (System.currentTimeMillis() + 25 * 60_000L)

        val initialNotif = buildNotification(subject, mode, "Session in progress")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, initialNotif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, initialNotif)
        }

        tickJob?.cancel()
        tickJob = serviceScope.launch {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            while (isActive) {
                val now = System.currentTimeMillis()
                if (isStopwatch) {
                    val elapsedSec = ((now - startEpochMs) / 1000L).coerceAtLeast(0L)
                    manager.notify(NOTIFICATION_ID, buildNotification(subject, "Stopwatch", "Elapsed: ${formatTime(elapsedSec)}"))
                } else {
                    val remainingSec = ((endEpochMs - now) / 1000L).coerceAtLeast(0L)
                    if (remainingSec == 0L) {
                        manager.notify(NOTIFICATION_ID, buildNotification(subject, mode, "Focus session completed!"))
                        break
                    }
                    manager.notify(NOTIFICATION_ID, buildNotification(subject, mode, "Remaining: ${formatTime(remainingSec)}"))
                }
                delay(1000L)
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        tickJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun formatTime(totalSeconds: Long): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NEET OS Focus Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active NEET study timer session notification"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(subject: String, mode: String, statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("NEET OS Focus • $subject ($mode)")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .build()
    }
}
