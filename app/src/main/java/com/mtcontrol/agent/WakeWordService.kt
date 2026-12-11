package com.mtcontrol.agent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class WakeWordService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var active = false
    private var listening = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notification = buildNotification("Listening for " + assistantName())
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        active = true
        isRunning = true
        listenAgain()
        return START_STICKY
    }

    private fun listenAgain() {
        if (!active || listening) return
        val language = getSharedPreferences("mt_control_settings", MODE_PRIVATE)
            .getString("speech_language", "hi") ?: "hi"
        listening = true
        OfflineSpeechEngine.listen(
            this,
            language,
            onStatus = { updateNotification(it) },
            onReady = { updateNotification("Listening for " + assistantName()) },
            onPartial = {},
            onFinal = { phrase ->
                listening = false
                if (active) {
                    val name = assistantName()
                    val position = phrase.indexOf(name, ignoreCase = true)
                    if (position >= 0) {
                        val command = phrase.substring(position + name.length)
                            .trim().trimStart(',', '.', ':', ';', '!', '?', '-')
                        showWakeNotification(command)
                    }
                    handler.postDelayed({ listenAgain() }, 350L)
                }
            },
            onError = { _ ->
                listening = false
                if (active) {
                    updateNotification("Voice listener restarting")
                    handler.postDelayed({ listenAgain() }, 1400L)
                }
            }
        )
    }

    private fun assistantName(): String =
        getSharedPreferences("mt_control_settings", MODE_PRIVATE)
            .getString("assistant_name", "MT CONTROL") ?: "MT CONTROL"

    private fun showWakeNotification(command: String) {
        val text = if (command.isBlank()) "Wake phrase detected. Tap to open MT CONTROL." else "Heard: " + command.take(110)
        val open = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_WAKE_COMMAND, command)
        }
        val pending = PendingIntent.getActivity(
            this, 502, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("MT CONTROL heard its name")
            .setContentText(text)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(WAKE_NOTIFICATION_ID, notification)
    }

    private fun updateNotification(text: String) {
        val notification = buildNotification(text)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(text: String): Notification {
        val stopIntent = Intent(this, WakeWordService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this, 503, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("MT CONTROL background listener")
            .setContentText(text)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop", stopPending).build())
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "MT CONTROL background voice", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onDestroy() {
        active = false
        listening = false
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        OfflineSpeechEngine.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.mtcontrol.agent.STOP_WAKE_LISTENER"
        const val EXTRA_WAKE_COMMAND = "com.mtcontrol.agent.WAKE_COMMAND"
        private const val CHANNEL_ID = "mt_control_voice_listener"
        private const val NOTIFICATION_ID = 5101
        private const val WAKE_NOTIFICATION_ID = 5102
        @Volatile var isRunning = false
            private set
    }
}
