package com.heimdall.nfcc.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Keeps media compression & S3 upload alive when user exits chat or backgrounds app.
 */
class MediaUploadService : Service() {

    companion object {
        const val CHANNEL_ID = "channel_media_uploads"
        private const val NOTIFICATION_ID = 4107
        private const val ACTION_UPDATE = "com.heimdall.nfcc.UPLOAD_UPDATE"
        private const val ACTION_STOP = "com.heimdall.nfcc.UPLOAD_STOP"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_PROGRESS = "extra_progress"

        fun updateProgress(context: Context, title: String, progressPct: Int) {
            val intent = Intent(context, MediaUploadService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_PROGRESS, progressPct.coerceIn(0, 100))
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
                .onFailure { AppLogger.warn("UploadSvc", "startForegroundService failed: ${it.message}") }
        }

        fun stop(context: Context) {
            val intent = Intent(context, MediaUploadService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Memproses media..." }
        val progress = intent?.getIntExtra(EXTRA_PROGRESS, 0) ?: 0
        val notif = buildNotification(title, progress)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(title: String, progressPct: Int): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(title)
            .setContentText("$progressPct%")
            .setProgress(100, progressPct.coerceIn(0, 100), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Unggahan Media",
            NotificationManager.IMPORTANCE_LOW
        )
        mgr.createNotificationChannel(ch)
    }
}
