package com.kingjinsight.frostfocus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock

/**
 * Keeps the timer alive with the screen locked. It only runs while a session is
 * RUNNING: it shows a live countdown notification and fires the chosen alert at the end.
 */
class TimerService : Service() {

    private lateinit var store: TimerStore
    private val handler = Handler(Looper.getMainLooper())
    private val finishRunnable = Runnable { finishSession() }

    override fun onCreate() {
        super.onCreate()
        store = TimerStore(this)
        createChannels()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startSession()
            ACTION_PAUSE -> pauseSession()
            ACTION_RESET -> resetSession()
            else -> if (store.state != RunState.RUNNING) stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(finishRunnable)
        super.onDestroy()
    }

    private fun startSession() {
        val left = when (store.state) {
            RunState.RUNNING -> store.leftMs()
            RunState.PAUSED -> store.pausedLeftMs
            RunState.IDLE -> Modes.durationMs(store.mode)
        }
        store.endAt = SystemClock.elapsedRealtime() + left
        store.state = RunState.RUNNING

        getSystemService(NotificationManager::class.java).cancel(ALERT_ID)
        val notification = ongoingNotification(left)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ONGOING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ONGOING_ID, notification)
        }
        handler.removeCallbacks(finishRunnable)
        handler.postDelayed(finishRunnable, left)
    }

    private fun pauseSession() {
        if (store.state == RunState.RUNNING) {
            store.pausedLeftMs = store.leftMs()
            store.state = RunState.PAUSED
        }
        endForeground()
    }

    private fun resetSession() {
        store.state = RunState.IDLE
        endForeground()
    }

    private fun finishSession() {
        if (store.state != RunState.RUNNING) return
        if (store.mode == 0) store.addSession()
        store.state = RunState.IDLE
        endForeground()
        postAlert()
    }

    private fun endForeground() {
        handler.removeCallbacks(finishRunnable)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // ---- notifications ----

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun ongoingNotification(leftMs: Long): Notification {
        val pause = PendingIntent.getService(
            this, 1,
            Intent(this, TimerService::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CH_ONGOING)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(Modes.names[store.mode])
            .setContentText("Session in progress")
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setWhen(System.currentTimeMillis() + leftMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_stat), "Pause", pause
                ).build()
            )
            .build()
    }

    private fun postAlert() {
        val channel = when (store.alertStyle) {
            AlertStyle.NOTIFY -> CH_ALERT_QUIET
            AlertStyle.NOTIFY_VIBRATE -> CH_ALERT_VIBRATE
            else -> CH_ALERT_SOUND
        }
        val text = if (store.mode == 0) "Focus session complete. Time for a break." else "Break is over. Ready to focus?"
        val n = Notification.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("FrostFocus")
            .setContentText(text)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(ALERT_ID, n)
    }

    /**
     * Android fixes sound and vibration per channel, so each alert style gets its own
     * channel and we post to the one the user picked.
     */
    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        val pattern = longArrayOf(0, 400, 200, 400)

        nm.createNotificationChannel(
            NotificationChannel(CH_ONGOING, "Timer running", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERT_QUIET, "End alert: notification only", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERT_VIBRATE, "End alert: notification + vibration", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(true)
                vibrationPattern = pattern
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERT_SOUND, "End alert: notification + vibration + sound", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = pattern
            }
        )
    }

    companion object {
        const val ACTION_START = "com.kingjinsight.frostfocus.START"
        const val ACTION_PAUSE = "com.kingjinsight.frostfocus.PAUSE"
        const val ACTION_RESET = "com.kingjinsight.frostfocus.RESET"

        private const val CH_ONGOING = "ongoing"
        private const val CH_ALERT_QUIET = "alert_quiet"
        private const val CH_ALERT_VIBRATE = "alert_vibrate"
        private const val CH_ALERT_SOUND = "alert_sound"
        private const val ONGOING_ID = 1
        private const val ALERT_ID = 2
    }
}
