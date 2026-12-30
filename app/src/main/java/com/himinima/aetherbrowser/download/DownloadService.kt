package com.himinima.aetherbrowser.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.himinima.aetherbrowser.MainActivity
import com.himinima.aetherbrowser.R
import com.himinima.aetherbrowser.data.Downloads

class DownloadWatchService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            val list = runCatching { Downloads.list(this@DownloadWatchService) }.getOrDefault(emptyList())
            val active = list.filter { it.isRunning }
            if (active.isEmpty()) {
                stopWatcher()
                return
            }
            val first = active.first()
            notifyProgress(active.size, first.fileName, first.progress)
            handler.postDelayed(this, 900L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopWatcher()
            return START_NOT_STICKY
        }
        startForegroundWithNotification()
        if (!running) {
            running = true
            handler.post(tick)
        }
        return START_STICKY
    }

    private fun startForegroundWithNotification() {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Загрузка продолжается")
            .setContentText("Aether Browser скачивает файл в фоне")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(open)
            .setProgress(0, 0, true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun notifyProgress(count: Int, name: String, progress: Float) {
        val nm = getSystemService(NotificationManager::class.java)
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(if (count > 1) "Загрузка $count файлов" else "Загрузка файла")
            .setContentText(name)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setProgress(100, (progress * 100).toInt().coerceIn(0, 100), false)
            .build()
        runCatching { nm.notify(NOTIFICATION_ID, n) }
    }

    private fun stopWatcher() {
        running = false
        handler.removeCallbacks(tick)
        runCatching {
            if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
            else @Suppress("DEPRECATION") stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Загрузки", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "Уведомления о фоновых загрузках"
                        setShowBadge(false)
                    }
                )
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "aether_downloads"
        private const val NOTIFICATION_ID = 4242
        const val ACTION_STOP = "com.himinima.aetherbrowser.STOP_WATCH"

        fun start(context: Context) {
            runCatching {
                val intent = Intent(context, DownloadWatchService::class.java)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
                else context.startService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, DownloadWatchService::class.java).apply { action = ACTION_STOP })
            }
        }
    }
}

class DownloadDoneReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != android.app.DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val dm = context.getSystemService(android.app.DownloadManager::class.java) ?: return
        val id = intent.getLongExtra(android.app.DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (id < 0) return
        val cursor = runCatching { dm.query(android.app.DownloadManager.Query().setFilterById(id)) }.getOrNull() ?: return
        cursor.use {
            if (!it.moveToFirst()) return
            val status = it.getInt(it.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS))
            if (status == android.app.DownloadManager.STATUS_SUCCESSFUL ||
                status == android.app.DownloadManager.STATUS_FAILED
            ) {
                val nm = context.getSystemService(NotificationManager::class.java)
                val titleIdx = it.getColumnIndex(android.app.DownloadManager.COLUMN_TITLE)
                val title = if (titleIdx >= 0) it.getString(titleIdx) ?: "Файл" else "Файл"
                val text = if (status == android.app.DownloadManager.STATUS_SUCCESSFUL) "Загрузка завершена: $title"
                else "Не удалось скачать $title"
                if (Build.VERSION.SDK_INT >= 26) {
                    val channel = NotificationChannel("aether_downloads", "Загрузки", NotificationManager.IMPORTANCE_LOW)
                    nm.createNotificationChannel(channel)
                }
                val n = NotificationCompat.Builder(context, "aether_downloads")
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("Aether Browser")
                    .setContentText(text)
                    .setAutoCancel(true)
                    .build()
                runCatching { nm.notify(id.toInt(), n) }
            }
        }
        if (Downloads.activeCount(context) == 0) {
            DownloadWatchService.stop(context)
        }
    }
}
