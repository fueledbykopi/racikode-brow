package com.racikode.browser.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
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
 * High-stability Android MediaStyle Foreground Service (`mediaPlayback`) for smooth,
 * stutter-free background YouTube & HTML5 audio/video playback:
 * - Holds PARTIAL_WAKE_LOCK & low-latency WifiLock ONLY while actively playing (prevents Doze/CPU audio stuttering)
 * - Properly manages AudioFocus so Android/OEM killers don't kill background playback
 * - Lets SystemUI advance the MediaSession seekbar natively at 1.0x without 2-second IPC/notification spam
 */
class MediaPlaybackService : Service() {

    private lateinit var notificationManager: NotificationManager
    private lateinit var audioManager: AudioManager
    private var mediaSession: MediaSessionCompat? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var pausedByTransientFocusLoss: Boolean = false
    private var isForegroundStarted: Boolean = false

    private var currentTitle: String = "BrowserGuweh Media"
    private var currentArtist: String = "Playing video"
    private var isPlaying: Boolean = true
    private var currentPositionMs: Long = 0L
    private var currentDurationMs: Long = 0L

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        val app = application as? RacikodeApp ?: return@OnAudioFocusChangeListener
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                pausedByTransientFocusLoss = false
                if (isPlaying) {
                    isPlaying = false
                    app.tabManager.pauseBackgroundMedia()
                    releasePlaybackLocks()
                    updateSessionAndNotification()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (isPlaying) {
                    pausedByTransientFocusLoss = true
                    isPlaying = false
                    app.tabManager.pauseBackgroundMedia()
                    releasePlaybackLocks()
                    updateSessionAndNotification()
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (pausedByTransientFocusLoss) {
                    pausedByTransientFocusLoss = false
                    isPlaying = true
                    acquirePlaybackLocks()
                    app.tabManager.playBackgroundMedia()
                    updateSessionAndNotification()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        ensureChannel()
        initMediaSession()
        initLocks()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as RacikodeApp
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> {
                if (isPlaying) {
                    isPlaying = false
                    app.tabManager.pauseBackgroundMedia()
                    releasePlaybackLocks()
                } else {
                    isPlaying = true
                    requestAudioFocus()
                    acquirePlaybackLocks()
                    app.tabManager.playBackgroundMedia()
                }
                ensureForegroundOrNotify()
                return START_NOT_STICKY
            }
            ACTION_REWIND -> {
                app.tabManager.seekBackgroundMedia(-10)
                currentPositionMs = (currentPositionMs - 10_000L).coerceAtLeast(0L)
                ensureForegroundOrNotify()
                return START_NOT_STICKY
            }
            ACTION_FORWARD -> {
                app.tabManager.seekBackgroundMedia(10)
                currentPositionMs = if (currentDurationMs > 0L) {
                    (currentPositionMs + 10_000L).coerceAtMost(currentDurationMs)
                } else currentPositionMs + 10_000L
                ensureForegroundOrNotify()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                app.tabManager.stopBackgroundMedia()
                releaseAllAudioResources()
                isForegroundStarted = false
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

                if (isPlaying) {
                    requestAudioFocus()
                    acquirePlaybackLocks()
                } else {
                    releasePlaybackLocks()
                }
            }
        }

        ensureForegroundOrNotify()
        return START_NOT_STICKY
    }

    private fun ensureForegroundOrNotify() {
        updateMediaSessionState()
        val notif = buildNotification()
        if (!isForegroundStarted) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notif,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notif)
                }
                isForegroundStarted = true
            }
        } else {
            runCatching { notificationManager.notify(NOTIFICATION_ID, notif) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        releaseAllAudioResources()
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        isForegroundStarted = false
        super.onDestroy()
    }

    private fun initLocks() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BrowserGuweh:MediaPlayback").apply {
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
            wifiLock = wm.createWifiLock(mode, "BrowserGuweh:MediaWifi").apply {
                setReferenceCounted(false)
            }
        }
    }

    private fun acquirePlaybackLocks() {
        runCatching {
            val wl = wakeLock
            if (wl != null && !wl.isHeld) {
                // 4-hour safety cap so it can never leak indefinitely
                wl.acquire(4L * 60L * 60L * 1000L)
            }
        }
        runCatching {
            val wfl = wifiLock
            if (wfl != null && !wfl.isHeld) {
                wfl.acquire()
            }
        }
    }

    private fun releasePlaybackLocks() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
    }

    private fun requestAudioFocus() {
        runCatching {
            if (audioFocusRequest == null) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(audioFocusListener)
                    .build()
            }
            audioFocusRequest?.let { audioManager.requestAudioFocus(it) }
        }
    }

    private fun releaseAllAudioResources() {
        releasePlaybackLocks()
        runCatching {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        }
    }

    private fun initMediaSession() {
        val session = MediaSessionCompat(this, "BrowserGuwehMedia")
        session.setCallback(object : MediaSessionCompat.Callback() {
            override fun onPlay() {
                isPlaying = true
                requestAudioFocus()
                acquirePlaybackLocks()
                (application as RacikodeApp).tabManager.playBackgroundMedia()
                updateSessionAndNotification()
            }

            override fun onPause() {
                isPlaying = false
                releasePlaybackLocks()
                (application as RacikodeApp).tabManager.pauseBackgroundMedia()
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
                releaseAllAudioResources()
                isForegroundStarted = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        })
        session.isActive = true
        mediaSession = session
    }

    private fun updateSessionAndNotification() {
        updateMediaSessionState()
        runCatching { notificationManager.notify(NOTIFICATION_ID, buildNotification()) }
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
            .setPriority(NotificationCompat.PRIORITY_LOW)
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
            NotificationManager.IMPORTANCE_LOW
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
        const val CHANNEL_ID = "racikode_media_controls_v3"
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
