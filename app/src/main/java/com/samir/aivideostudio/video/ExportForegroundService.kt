package com.samir.aivideostudio.video

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class ExportForegroundService : Service() {

    companion object {
        private const val CHANNEL_ID = "ai_video_studio_export"
        private const val NOTIF_ID = 7001
        const val EXTRA_PROGRESS = "progress"
        const val EXTRA_STATUS = "status"

        fun updateProgress(context: Context, progressPct: Int, statusText: String) {
            val intent = Intent(context, ExportForegroundService::class.java).apply {
                putExtra(EXTRA_PROGRESS, progressPct)
                putExtra(EXTRA_STATUS, statusText)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(intent) }
            } else {
                runCatching { context.startService(intent) }
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, ExportForegroundService::class.java)) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val progress = intent?.getIntExtra(EXTRA_PROGRESS, 0) ?: 0
        val status = intent?.getStringExtra(EXTRA_STATUS) ?: "جاري تصدير الفيديو..."
        val notification = buildNotification(progress, status)
        startForeground(NOTIF_ID, notification)
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "تصدير الفيديوهات - مونتاج AI",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
        }
    }

    private fun buildNotification(progress: Int, status: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("مونتاج AI — جاري التصدير")
            .setContentText(status)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress.coerceIn(0, 100), progress <= 0)
            .build()
    }
}
