package com.racikode.browser.browser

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
import com.racikode.browser.MainActivity
import com.racikode.browser.RacikodeApp

/**
 * Ultra-lightweight silent foreground service that elevates BrowserGuweh's process
 * priority in Android's Low Memory Killer (LMK), preventing aggressive OEM RAM cleaners
 * from evicting open tabs, dropping the task from Recent Apps, or killing active downloads.
 */
class BrowserKeepAliveService : Service() {

    private var isStartedForeground = false

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            isStartedForeground = false
            stopSelf()
            return START_NOT_STICKY
        }

        val app = application as? RacikodeApp
        val keepAlive = app?.preferencesManager?.state?.value?.keepAliveInRam ?: true
        val hasActiveDownloads = app?.downloadEngine?.downloads?.value?.any { it.isActive } == true
        if (!keepAlive && !hasActiveDownloads) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            isStartedForeground = false
            stopSelf()
            return START_NOT_STICKY
        }

        if (!isStartedForeground) {
            val started = runCatching {
                val notif = buildSilentNotification(app?.tabManager?.tabs?.value?.size ?: 1)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notif,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notif)
                }
                true
            }.getOrDefault(false)

            if (started) {
                isStartedForeground = true
            } else {
                isStartedForeground = false
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTimeout(startId: Int, fgsType: Int) {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        isStartedForeground = false
        stopSelf(startId)
    }

    override fun onDestroy() {
        isStartedForeground = false
        super.onDestroy()
    }

    private fun buildSilentNotification(tabCount: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            901,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            902,
            Intent(this, BrowserKeepAliveService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("BrowserGuweh aktif di memori")
            .setContentText("$tabCount tab tersimpan • Unduhan & sesi dilindungi")
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Matikan", stopIntent)
            .build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Keep Browser Alive (RAM)",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Menjaga BrowserGuweh tetap aktif di RAM & Recent Apps saat download atau pindah aplikasi"
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "racikode_keep_alive"
        const val NOTIFICATION_ID = 7009
        const val ACTION_START = "com.racikode.browser.action.KEEP_ALIVE_START"
        const val ACTION_STOP = "com.racikode.browser.action.KEEP_ALIVE_STOP"

        fun sync(context: Context, enabled: Boolean) {
            if (enabled) start(context) else stop(context)
        }

        fun start(context: Context) {
            runCatching {
                val intent = Intent(context, BrowserKeepAliveService::class.java).apply {
                    action = ACTION_START
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                val intent = Intent(context, BrowserKeepAliveService::class.java).apply {
                    action = ACTION_STOP
                }
                context.stopService(intent)
            }
        }
    }
}
