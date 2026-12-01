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
import android.os.SystemClock
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.racikode.browser.MainActivity
import com.racikode.browser.R
import com.racikode.browser.RacikodeApp

/**
 * Native Android MediaStyle Foreground Service (`mediaPlayback`) so YouTube & web video/audio
 * always show rich SystemUI Media Controls (Quick Settings, Notification Shade & Lock Screen)
 * with Rewind -10s, Play/Pause, Forward +10s, and Stop controls.
 */
class MediaPlaybackService : Service() {

    private lateinit var notificationManager: NotificationManager
    private var mediaSession: MediaSessionCompat? = null

    private var currentTitle: String = "BrowserGuweh Media"
    private var currentArtist: String = "Playing video"
    private var isPlaying: Boolean = true
    private var currentPositionMs: Long = 0L
    private var currentDurationMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel()
        initMediaSession()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as RacikodeApp
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> {
                app.tabManager.toggleBackgroundMediaPlayPause()
                isPlaying = !isPlaying
                updateSessionAndNotification()
                return START_NOT_STICKY
            }
            ACTION_REWIND -> {
                app.tabManager.seekBackgroundMedia(-10)
                currentPositionMs = (currentPositionMs - 10_000L).coerceAtLeast(0L)
                updateSessionAndNotification()
                return START_NOT_STICKY
            }
            ACTION_FORWARD -> {
                app.tabManager.seekBackgroundMedia(10)
                currentPositionMs = if (currentDurationMs > 0L) {
                    (currentPositionMs + 10_000L).coerceAtMost(currentDurationMs)
                } else currentPositionMs + 10_000L
                updateSessionAndNotification()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                app.tabManager.stopBackgroundMedia()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                currentTitle = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: currentTitle
                currentArtist = intent.getStringExtra(EXTRA_ARTIST)?.takeIf { it.isNotBlank() } ?: "BrowserGuweh"
                isPlaying = intent.getBooleanExtra(EXTRA_IS_PLAYING, true)
                val pos = intent.getLongExtra(EXTRA_POSITION_MS, -1L)
                val dur = intent.getLongExtra(EXTRA_DURATION_MS, -1L)
                if (pos >= 0L) currentPositionMs = pos
                if (dur > 0L) currentDurationMs = dur
            }
        }

        updateMediaSessionState()
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private fun initMediaSession() {
        val session = MediaSessionCompat(this, "BrowserGuwehMedia")
        session.setCallback(object : MediaSessionCompat.Callback() {
            override fun onPlay() {
                (application as RacikodeApp).tabManager.toggleBackgroundMediaPlayPause()
                isPlaying = true
                updateSessionAndNotification()
            }

            override fun onPause() {
                (application as RacikodeApp).tabManager.toggleBackgroundMediaPlayPause()
                isPlaying = false
                updateSessionAndNotification()
            }

            override fun onRewind() {
                (application as RacikodeApp).tabManager.seekBackgroundMedia(-10)
                currentPositionMs = (currentPositionMs - 10_000L).coerceAtLeast(0L)
                updateSessionAndNotification()
            }

            override fun onFastForward() {
                (application as RacikodeApp).tabManager.seekBackgroundMedia(10)
                currentPositionMs = if (currentDurationMs > 0L) {
                    (currentPositionMs + 10_000L).coerceAtMost(currentDurationMs)
                } else currentPositionMs + 10_000L
                updateSessionAndNotification()
            }

            override fun onSeekTo(pos: Long) {
                val safePos = pos.coerceAtLeast(0L)
                currentPositionMs = safePos
                (application as RacikodeApp).tabManager.seekToBackgroundMedia(safePos)
                updateSessionAndNotification()
            }

            override fun onStop() {
                (application as RacikodeApp).tabManager.stopBackgroundMedia()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        })
        session.isActive = true
        mediaSession = session
    }

    private fun updateSessionAndNotification() {
        updateMediaSessionState()
        notificationManager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun updateMediaSessionState() {
        val session = mediaSession ?: return
        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, currentTitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, currentArtist)
        if (currentDurationMs > 0L) {
            metaBuilder.putLong(MediaMetadataCompat.METADATA_KEY_DURATION, currentDurationMs)
        }
        session.setMetadata(metaBuilder.build())

        val stateCode = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_REWIND or
            PlaybackStateCompat.ACTION_FAST_FORWARD or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP
        val state = PlaybackStateCompat.Builder()
            .setActions(actions)
            .setState(
                stateCode,
                currentPositionMs.coerceAtLeast(0L),
                if (isPlaying) 1.0f else 0.0f,
                SystemClock.elapsedRealtime()
            )
            .build()
        session.setPlaybackState(state)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            200,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val rewindIntent = PendingIntent.getService(
            this,
            203,
            Intent(this, MediaPlaybackService::class.java).apply { action = ACTION_REWIND },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            201,
            Intent(this, MediaPlaybackService::class.java).apply { action = ACTION_TOGGLE_PLAY_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val forwardIntent = PendingIntent.getService(
            this,
            204,
            Intent(this, MediaPlaybackService::class.java).apply { action = ACTION_FORWARD },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            202,
            Intent(this, MediaPlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val toggleLabel = if (isPlaying) "Pause" else "Play"

        val style = MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { token ->
            style.setMediaSession(token)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(currentTitle)
            .setContentText(currentArtist)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setOngoing(isPlaying)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openIntent)
            .setDeleteIntent(stopIntent)
            .setStyle(style)
            .addAction(android.R.drawable.ic_media_rew, "-10s", rewindIntent)
            .addAction(toggleIcon, toggleLabel, toggleIntent)
            .addAction(android.R.drawable.ic_media_ff, "+10s", forwardIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .build()
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.media_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.media_channel_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "racikode_media_controls_v2"
        const val NOTIFICATION_ID = 7010
        const val ACTION_UPDATE = "com.racikode.browser.action.MEDIA_UPDATE"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.racikode.browser.action.MEDIA_TOGGLE"
        const val ACTION_REWIND = "com.racikode.browser.action.MEDIA_REWIND"
        const val ACTION_FORWARD = "com.racikode.browser.action.MEDIA_FORWARD"
        const val ACTION_STOP = "com.racikode.browser.action.MEDIA_STOP"
        const val EXTRA_TITLE = "extra_media_title"
        const val EXTRA_ARTIST = "extra_media_artist"
        const val EXTRA_IS_PLAYING = "extra_media_is_playing"
        const val EXTRA_POSITION_MS = "extra_media_position_ms"
        const val EXTRA_DURATION_MS = "extra_media_duration_ms"

        fun updatePlayback(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            positionMs: Long = -1L,
            durationMs: Long = -1L
        ) {
            runCatching {
                val intent = Intent(context, MediaPlaybackService::class.java).apply {
                    action = ACTION_UPDATE
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_ARTIST, artist)
                    putExtra(EXTRA_IS_PLAYING, isPlaying)
                    putExtra(EXTRA_POSITION_MS, positionMs)
                    putExtra(EXTRA_DURATION_MS, durationMs)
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
                context.stopService(Intent(context, MediaPlaybackService::class.java))
            }
        }
    }
}
