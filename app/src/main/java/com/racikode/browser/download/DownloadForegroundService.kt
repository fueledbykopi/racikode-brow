package com.racikode.browser.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.racikode.browser.MainActivity
import com.racikode.browser.R
import com.racikode.browser.RacikodeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DownloadForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private lateinit var notificationManager: NotificationManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannel()
        initLocks()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val engine = (application as RacikodeApp).downloadEngine
        when (intent?.action) {
            ACTION_PAUSE -> {
                intent.getStringExtra(EXTRA_DOWNLOAD_ID)?.let { engine.pauseDownload(it) }
            }
            ACTION_RESUME -> {
                intent.getStringExtra(EXTRA_DOWNLOAD_ID)?.let { engine.resumeDownload(it) }
            }
            ACTION_CANCEL -> {
                intent.getStringExtra(EXTRA_DOWNLOAD_ID)?.let { engine.cancelDownload(it) }
            }
            else -> {
                engine.resumeInterruptedDownloads()
            }
        }

        val started = runCatching {
            val initialNotif = buildSummaryNotification(engine.downloads.value)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    SUMMARY_NOTIFICATION_ID,
                    initialNotif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(SUMMARY_NOTIFICATION_ID, initialNotif)
            }
            true
        }.getOrDefault(false)

        if (!started) {
            releaseDownloadLocks()
            stopSelf()
            return START_NOT_STICKY
        }

        if (engine.downloads.value.any { it.isActive }) {
            acquireDownloadLocks()
        }

        if (observerJob == null) {
            observerJob = serviceScope.launch {
                engine.downloads.collectLatest { list ->
                    val active = list.filter { it.isActive }
                    if (active.isEmpty()) {
                        releaseDownloadLocks()
                        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                        stopSelf()
                    } else {
                        acquireDownloadLocks()
                        runCatching {
                            notificationManager.notify(
                                SUMMARY_NOTIFICATION_ID,
                                buildSummaryNotification(list)
                            )
                        }
                    }
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTimeout(startId: Int, fgsType: Int) {
        releaseDownloadLocks()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf(startId)
    }

    override fun onDestroy() {
        releaseDownloadLocks()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun initLocks() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BrowserGuweh:DownloadEngine").apply {
                setReferenceCounted(false)
            }
        }
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, "BrowserGuweh:DownloadWifi").apply {
                setReferenceCounted(false)
            }
        }
    }

    private fun acquireDownloadLocks() {
        runCatching {
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(4L * 60L * 60L * 1000L) // up to 4 hours per download batch
            }
        }
        runCatching {
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
    }

    private fun releaseDownloadLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    private fun buildSummaryNotification(items: List<DownloadItem>): Notification {
        val active = items.filter { it.isActive }
        val primary = active.firstOrNull { it.status == DownloadStatus.RUNNING } ?: active.firstOrNull()

        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_OPEN_DOWNLOADS, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (primary == null) {
            builder.setContentTitle("BrowserGuweh Download Manager")
                .setContentText("Preparing download...")
                .setProgress(0, 0, true)
        } else {
            val title = if (active.size > 1) {
                "${primary.fileName} (+${active.size - 1} more)"
            } else {
                primary.fileName
            }
            val speedStr = DownloadChunkPlanner.formatSpeed(primary.speedBytesPerSec)
            val etaStr = if (primary.etaSeconds >= 0) " • ${DownloadChunkPlanner.formatEta(primary.etaSeconds)}" else ""
            val progressText = if (primary.totalBytes > 0) {
                "${DownloadChunkPlanner.formatBytes(primary.downloadedBytes)} / ${DownloadChunkPlanner.formatBytes(primary.totalBytes)} • $speedStr$etaStr"
            } else {
                "${DownloadChunkPlanner.formatBytes(primary.downloadedBytes)} • $speedStr"
            }

            builder.setContentTitle(title)
                .setContentText(progressText)
                .setSubText("${primary.threadCount}x Threads")

            if (primary.totalBytes > 0) {
                builder.setProgress(100, primary.progressPercent, false)
            } else {
                builder.setProgress(0, 0, true)
            }

            val pauseIntent = PendingIntent.getService(
                this,
                primary.id.hashCode(),
                Intent(this, DownloadForegroundService::class.java).apply {
                    action = ACTION_PAUSE
                    putExtra(EXTRA_DOWNLOAD_ID, primary.id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val cancelIntent = PendingIntent.getService(
                this,
                primary.id.hashCode() + 1,
                Intent(this, DownloadForegroundService::class.java).apply {
                    action = ACTION_CANCEL
                    putExtra(EXTRA_DOWNLOAD_ID, primary.id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(android.R.drawable.ic_media_pause, "Pause", pauseIntent)
            builder.addAction(android.R.drawable.ic_delete, "Cancel", cancelIntent)
        }

        return builder.build()
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.download_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.download_channel_desc)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)

        val doneChannel = NotificationChannel(
            COMPLETED_CHANNEL_ID,
            "Completed Downloads",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        notificationManager.createNotificationChannel(doneChannel)
    }

    companion object {
        const val CHANNEL_ID = "racikode_downloads"
        const val COMPLETED_CHANNEL_ID = "racikode_downloads_done"
        const val SUMMARY_NOTIFICATION_ID = 7001
        const val ACTION_START = "com.racikode.browser.action.DOWNLOAD_START"
        const val ACTION_PAUSE = "com.racikode.browser.action.DOWNLOAD_PAUSE"
        const val ACTION_RESUME = "com.racikode.browser.action.DOWNLOAD_RESUME"
        const val ACTION_CANCEL = "com.racikode.browser.action.DOWNLOAD_CANCEL"
        const val EXTRA_DOWNLOAD_ID = "extra_download_id"
        const val EXTRA_OPEN_DOWNLOADS = "extra_open_downloads"

        fun startService(context: Context) {
            runCatching {
                val intent = Intent(context, DownloadForegroundService::class.java).apply {
                    action = ACTION_START
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun notifyCompleted(context: Context, item: DownloadItem) {
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val openAppIntent = PendingIntent.getActivity(
                    context,
                    item.id.hashCode() + 10,
                    Intent(context, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(EXTRA_OPEN_DOWNLOADS, true)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val notif = NotificationCompat.Builder(context, COMPLETED_CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("Download complete")
                    .setContentText("${item.fileName} (${DownloadChunkPlanner.formatBytes(item.downloadedBytes)})")
                    .setAutoCancel(true)
                    .setContentIntent(openAppIntent)
                    .build()
                nm.notify(item.id.hashCode(), notif)
            }
        }
    }
}
