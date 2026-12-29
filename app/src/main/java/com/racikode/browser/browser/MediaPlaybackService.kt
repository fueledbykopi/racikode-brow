package com.racikode.browser.browser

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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.racikode.browser.MainActivity
import com.racikode.browser.R
import com.racikode.browser.RacikodeApp
import com.racikode.browser.video.YouTubeVideoExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dual-Mode Android MediaStyle Foreground Service (`mediaPlayback`):
 * 1. **Native Media3 ExoPlayer Mode (YouTube Background Audio Handoff)**:
 *    Plays 128kbps audio-only YouTube stream directly inside the main app process (`com.racikode.browser`),
 *    100% immune to Android System WebView sandbox CPU/network throttling & 0% video decoding overhead!
 *    Supports auto-next queue, lockscreen/Bluetooth Skip Next, and exact timestamp sync back to WebView on return.
 * 2. **WebView Bridge Mode** (non-YouTube sites or when Native Audio Engine toggle is OFF):
 *    Holds PARTIAL_WAKE_LOCK & low-latency WifiLock with native MediaSession controls.
 */
@OptIn(UnstableApi::class)
class MediaPlaybackService : Service() {

    data class NativeAudioSyncState(
        val tabId: String,
        val videoId: String,
        val positionMs: Long,
        val wasPlaying: Boolean,
        val changedVideo: Boolean
    )

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var notificationManager: NotificationManager
    private var mediaSession: MediaSessionCompat? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var isForegroundStarted: Boolean = false
    private val lockHandler = Handler(Looper.getMainLooper())
    private val delayedReleaseLocksRunnable = Runnable {
        releasePlaybackLocksImmediately()
    }

    // Native ExoPlayer state (used for stutter-free YouTube background audio)
    private var exoPlayer: ExoPlayer? = null
    private var nativeLoadJob: Job? = null
    private var isNativeMode: Boolean = false
    private var nativeTabId: String = ""
    private var nativeOriginalVideoId: String = ""
    private var nativeCurrentVideoId: String = ""
    private var nativeReadyNotified: Boolean = false

    private var currentTitle: String = "BrowserGuweh Media"
    private var currentArtist: String = "Playing video"
    private var isPlaying: Boolean = true
    private var currentPositionMs: Long = 0L
    private var currentDurationMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        activeServiceInstance = this
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel()
        initMediaSession()
        initLocks()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as? RacikodeApp ?: return START_NOT_STICKY
        when (intent?.action) {
            ACTION_START_NATIVE_YT -> {
                val tabId = intent.getStringExtra(EXTRA_TAB_ID).orEmpty()
                val videoId = intent.getStringExtra(EXTRA_VIDEO_ID).orEmpty()
                val startPosMs = intent.getLongExtra(EXTRA_POSITION_MS, 0L).coerceAtLeast(0L)
                val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: "YouTube Audio"
                val artist = intent.getStringExtra(EXTRA_ARTIST)?.takeIf { it.isNotBlank() } ?: "YouTube"
                val durMs = intent.getLongExtra(EXTRA_DURATION_MS, 0L).coerceAtLeast(0L)

                if (videoId.length == 11) {
                    handleStartNativeYouTube(app, tabId, videoId, startPosMs, durMs, title, artist)
                    return START_NOT_STICKY
                }
            }
            ACTION_TOGGLE_PLAY_PAUSE -> {
                if (isNativeMode && exoPlayer != null) {
                    val p = exoPlayer!!
                    if (p.isPlaying) {
                        p.pause()
                        isPlaying = false
                        currentPositionMs = p.currentPosition.coerceAtLeast(0L)
                        scheduleReleasePlaybackLocks()
                    } else {
                        acquirePlaybackLocks()
                        p.play()
                        isPlaying = true
                    }
                } else {
                    if (isPlaying) {
                        isPlaying = false
                        app.tabManager.pauseBackgroundMedia()
                        scheduleReleasePlaybackLocks()
                    } else {
                        isPlaying = true
                        acquirePlaybackLocks()
                        app.tabManager.playBackgroundMedia()
                    }
                }
                ensureForegroundOrNotify()
                return START_NOT_STICKY
            }
            ACTION_REWIND -> {
                if (isNativeMode && exoPlayer != null) {
                    val p = exoPlayer!!
                    val next = (p.currentPosition - 10_000L).coerceAtLeast(0L)
                    p.seekTo(next)
                    currentPositionMs = next
                } else {
                    app.tabManager.seekBackgroundMedia(-10)
                    currentPositionMs = (currentPositionMs - 10_000L).coerceAtLeast(0L)
                }
                ensureForegroundOrNotify()
                return START_NOT_STICKY
            }
            ACTION_FORWARD -> {
                if (isNativeMode && exoPlayer != null) {
                    val p = exoPlayer!!
                    val dur = p.duration.takeIf { it > 0L } ?: currentDurationMs
                    val next = if (dur > 0L) (p.currentPosition + 10_000L).coerceAtMost(dur) else p.currentPosition + 10_000L
                    p.seekTo(next)
                    currentPositionMs = next
                } else {
                    app.tabManager.seekBackgroundMedia(10)
                    currentPositionMs = if (currentDurationMs > 0L) {
                        (currentPositionMs + 10_000L).coerceAtMost(currentDurationMs)
                    } else currentPositionMs + 10_000L
                }
                ensureForegroundOrNotify()
                return START_NOT_STICKY
            }
            ACTION_NEXT -> {
                if (isNativeMode && nativeCurrentVideoId.length == 11) {
                    advanceToNextYouTubeTrack(app)
                }
                ensureForegroundOrNotify()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopNativeExoPlayer()
                app.tabManager.stopBackgroundMedia()
                releasePlaybackLocksImmediately()
                isForegroundStarted = false
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                // Ignore stale WebView media bridge updates while Native ExoPlayer owns YouTube playback
                if (isNativeMode) {
                    ensureForegroundOrNotify()
                    return START_NOT_STICKY
                }
                currentTitle = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: currentTitle
                currentArtist = intent.getStringExtra(EXTRA_ARTIST)?.takeIf { it.isNotBlank() } ?: "BrowserGuweh"
                isPlaying = intent.getBooleanExtra(EXTRA_IS_PLAYING, true)
                val pos = intent.getLongExtra(EXTRA_POSITION_MS, -1L)
                val dur = intent.getLongExtra(EXTRA_DURATION_MS, -1L)
                if (pos >= 0L) currentPositionMs = pos
                if (dur > 0L) currentDurationMs = dur

                if (isPlaying) {
                    acquirePlaybackLocks()
                } else {
                    scheduleReleasePlaybackLocks()
                }
            }
        }

        ensureForegroundOrNotify()
        return START_NOT_STICKY
    }

    internal fun handleStartNativeYouTube(
        app: RacikodeApp,
        tabId: String,
        videoId: String,
        startPosMs: Long,
        durMs: Long,
        title: String,
        artist: String
    ) {
        currentTitle = title.ifBlank { "YouTube Audio" }
        currentArtist = artist.ifBlank { "YouTube" }
        currentPositionMs = startPosMs
        if (durMs > 0L) currentDurationMs = durMs
        isPlaying = true
        isNativeMode = true
        nativeTabId = tabId
        nativeOriginalVideoId = videoId
        nativeCurrentVideoId = videoId
        nativeReadyNotified = false
        acquirePlaybackLocks()
        ensureForegroundOrNotify()
        startNativeYouTubeTrack(
            app = app,
            tabId = tabId,
            videoId = videoId,
            startPosMs = startPosMs,
            notifyTabOnReady = true,
            forceRefresh = false,
            snapshotElapsedBaseMs = SystemClock.elapsedRealtime()
        )
    }

    private fun startNativeYouTubeTrack(
        app: RacikodeApp,
        tabId: String,
        videoId: String,
        startPosMs: Long,
        notifyTabOnReady: Boolean,
        forceRefresh: Boolean = false,
        snapshotElapsedBaseMs: Long = SystemClock.elapsedRealtime()
    ) {
        nativeLoadJob?.cancel()
        nativeLoadJob = serviceScope.launch {
            val track = withContext(Dispatchers.IO) {
                YouTubeVideoExtractor.extractBackgroundAudioTrack(
                    videoId = videoId,
                    httpClient = app.sharedHttpClient,
                    forceRefresh = forceRefresh
                )
            }
            if (track == null || !isNativeMode) {
                // Seamless fallback: let WebView keep playing if video is private/DRM/unavailable via InnerTube
                if (notifyTabOnReady) {
                    isNativeMode = false
                    updateSessionAndNotification()
                    app.tabManager.onNativeAudioHandoffResult(tabId, started = false)
                }
                return@launch
            }

            currentTitle = track.title.ifBlank { currentTitle }
            currentArtist = track.author.ifBlank { currentArtist }
            if (track.durationMs > 0L) currentDurationMs = track.durationMs
            nativeCurrentVideoId = videoId

            val ok = runCatching {
                releaseExoPlayerInstance()
                val headers = mutableMapOf<String, String>()
                if (track.referer.isNotBlank()) headers["Referer"] = track.referer
                val dataSourceFactory = OkHttpDataSource.Factory(app.sharedHttpClient)
                    .setUserAgent(track.userAgent)
                    .setDefaultRequestProperties(headers)

                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build()

                val player = ExoPlayer.Builder(this@MediaPlaybackService)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                    .setAudioAttributes(audioAttrs, true)
                    .setHandleAudioBecomingNoisy(true)
                    .setWakeMode(C.WAKE_MODE_NETWORK)
                    .build()

                // Strictly disable video decoding even if fallback stream is HLS/progressive MP4 (0% video CPU/GPU!)
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .build()

                player.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_READY -> {
                                val dur = player.duration
                                if (dur > 0L) currentDurationMs = dur
                                if (notifyTabOnReady && !nativeReadyNotified) {
                                    nativeReadyNotified = true
                                    // Compensate for the ~0.4-1.5s elapsed while WebView kept playing during pre-buffering
                                    val elapsedMs = (SystemClock.elapsedRealtime() - snapshotElapsedBaseMs)
                                        .coerceIn(0L, 15_000L)
                                    val syncedPos = if (startPosMs > 0L) startPosMs + elapsedMs else 0L
                                    if (syncedPos > 0L && (currentDurationMs <= 0L || syncedPos < currentDurationMs - 1_500L)) {
                                        player.seekTo(syncedPos)
                                        currentPositionMs = syncedPos
                                    } else {
                                        currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                                    }
                                    // Pause WebView NOW (stream is 100% verified & pre-buffered!) and immediately start native audio
                                    app.tabManager.onNativeAudioHandoffResult(tabId, started = true)
                                    player.play()
                                } else {
                                    currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                                }
                                updateSessionAndNotification()
                            }
                            Player.STATE_ENDED -> {
                                // Continuous background listening: auto-advance to next YouTube track!
                                advanceToNextYouTubeTrack(app)
                            }
                        }
                    }

                    override fun onIsPlayingChanged(playingNow: Boolean) {
                        if (notifyTabOnReady && !nativeReadyNotified) return
                        isPlaying = playingNow
                        currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                        if (playingNow) acquirePlaybackLocks() else scheduleReleasePlaybackLocks()
                        updateSessionAndNotification()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        YouTubeVideoExtractor.invalidateAudioCache(videoId)
                        // One-time retry with fresh InnerTube extraction (in case a cached stream URL expired)
                        if (!forceRefresh && isNativeMode) {
                            val retryPos = player.currentPosition.coerceAtLeast(startPosMs)
                            releaseExoPlayerInstance()
                            startNativeYouTubeTrack(
                                app = app,
                                tabId = tabId,
                                videoId = videoId,
                                startPosMs = retryPos,
                                notifyTabOnReady = notifyTabOnReady && !nativeReadyNotified,
                                forceRefresh = true,
                                snapshotElapsedBaseMs = snapshotElapsedBaseMs
                            )
                            return
                        }
                        isNativeMode = false
                        releaseExoPlayerInstance()
                        updateSessionAndNotification()
                        if (notifyTabOnReady && !nativeReadyNotified) {
                            nativeReadyNotified = true
                            app.tabManager.onNativeAudioHandoffResult(tabId, started = false)
                        } else if (tabId.isNotBlank()) {
                            // Mid-playback unrecoverable error: seamlessly resume WebView fallback
                            app.tabManager.onNativeAudioHandoffResult(tabId, started = false)
                        }
                    }
                })

                exoPlayer = player
                val mediaItemBuilder = MediaItem.Builder().setUri(track.audioUrl)
                if (track.isHls) {
                    mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                }
                player.setMediaItem(mediaItemBuilder.build())
                if (startPosMs > 0L) {
                    player.seekTo(startPosMs)
                }
                // CRITICAL: During WebView handoff (notifyTabOnReady=true), keep playWhenReady=false while preparing!
                // ExoPlayer connects, validates HTTP 200/206, and buffers WITHOUT stealing AudioFocus from WebView.
                // AudioFocus is only claimed inside STATE_READY right as we pause WebView!
                player.playWhenReady = !notifyTabOnReady
                player.prepare()
                true
            }.getOrDefault(false)

            if (!ok && notifyTabOnReady && !nativeReadyNotified) {
                nativeReadyNotified = true
                isNativeMode = false
                updateSessionAndNotification()
                app.tabManager.onNativeAudioHandoffResult(tabId, started = false)
            } else {
                updateSessionAndNotification()
            }
        }
    }

    private fun advanceToNextYouTubeTrack(app: RacikodeApp) {
        val prevId = nativeCurrentVideoId
        if (prevId.length != 11) return
        nativeLoadJob?.cancel()
        nativeLoadJob = serviceScope.launch {
            val nextId = withContext(Dispatchers.IO) {
                YouTubeVideoExtractor.fetchNextAutoplayVideoId(prevId, app.sharedHttpClient)
            }
            if (nextId != null && isNativeMode) {
                currentPositionMs = 0L
                currentTitle = "Memuat video berikutnya..."
                updateSessionAndNotification()
                startNativeYouTubeTrack(
                    app = app,
                    tabId = nativeTabId,
                    videoId = nextId,
                    startPosMs = 0L,
                    notifyTabOnReady = false,
                    forceRefresh = false
                )
            } else {
                isPlaying = false
                scheduleReleasePlaybackLocks()
                updateSessionAndNotification()
            }
        }
    }

    fun consumeSyncAndStopNative(): NativeAudioSyncState? {
        if (!isNativeMode) return null
        val tookOver = nativeReadyNotified
        val p = exoPlayer
        val posMs = if (tookOver && p != null) {
            p.currentPosition.coerceAtLeast(0L)
        } else {
            currentPositionMs
        }
        val playing = if (tookOver && p != null) p.isPlaying else isPlaying
        val sync = if (tookOver) {
            NativeAudioSyncState(
                tabId = nativeTabId,
                videoId = nativeCurrentVideoId,
                positionMs = posMs,
                wasPlaying = playing,
                changedVideo = nativeCurrentVideoId.isNotBlank() && nativeCurrentVideoId != nativeOriginalVideoId
            )
        } else null
        stopNativeExoPlayer()
        if (playing) {
            // Keep Foreground Service alive seamlessly in WebView Bridge mode while returning to app
            // so the next background transition NEVER hits Android 12+ ForegroundServiceStartNotAllowedException!
            isPlaying = true
            currentPositionMs = posMs
            updateSessionAndNotification()
        } else {
            releasePlaybackLocksImmediately()
            isForegroundStarted = false
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
        }
        return sync
    }

    private fun stopNativeExoPlayer() {
        nativeLoadJob?.cancel()
        nativeLoadJob = null
        isNativeMode = false
        nativeReadyNotified = false
        releaseExoPlayerInstance()
    }

    private fun releaseExoPlayerInstance() {
        runCatching {
            exoPlayer?.stop()
            exoPlayer?.release()
        }
        exoPlayer = null
    }

    private fun ensureForegroundOrNotify() {
        runCatching { updateMediaSessionState() }
        val notif = runCatching { buildNotification() }.getOrNull() ?: run {
            releasePlaybackLocksImmediately()
            isForegroundStarted = false
            stopSelf()
            return
        }
        if (!isForegroundStarted) {
            val started = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notif,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notif)
                }
                true
            }.getOrDefault(false)
            if (started) {
                isForegroundStarted = true
            } else {
                releasePlaybackLocksImmediately()
                isForegroundStarted = false
                stopSelf()
            }
        } else {
            runCatching { notificationManager.notify(NOTIFICATION_ID, notif) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        if (activeServiceInstance === this) {
            activeServiceInstance = null
        }
        stopNativeExoPlayer()
        serviceScope.cancel()
        releasePlaybackLocksImmediately()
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
        lockHandler.removeCallbacks(delayedReleaseLocksRunnable)
        runCatching {
            val wl = wakeLock
            if (wl != null && !wl.isHeld) {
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

    private fun scheduleReleasePlaybackLocks() {
        lockHandler.removeCallbacks(delayedReleaseLocksRunnable)
        lockHandler.postDelayed(delayedReleaseLocksRunnable, 12_000L)
    }

    private fun releasePlaybackLocksImmediately() {
        lockHandler.removeCallbacks(delayedReleaseLocksRunnable)
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    private fun initMediaSession() {
        val session = MediaSessionCompat(this, "BrowserGuwehMedia")
        session.setCallback(object : MediaSessionCompat.Callback() {
            override fun onPlay() {
                isPlaying = true
                acquirePlaybackLocks()
                if (isNativeMode && exoPlayer != null) {
                    exoPlayer?.play()
                } else {
                    (application as? RacikodeApp)?.tabManager?.playBackgroundMedia()
                }
                updateSessionAndNotification()
            }

            override fun onPause() {
                isPlaying = false
                scheduleReleasePlaybackLocks()
                if (isNativeMode && exoPlayer != null) {
                    exoPlayer?.pause()
                    currentPositionMs = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: currentPositionMs
                } else {
                    (application as? RacikodeApp)?.tabManager?.pauseBackgroundMedia()
                }
                updateSessionAndNotification()
            }

            override fun onRewind() {
                if (isNativeMode && exoPlayer != null) {
                    val next = ((exoPlayer?.currentPosition ?: 0L) - 10_000L).coerceAtLeast(0L)
                    exoPlayer?.seekTo(next)
                    currentPositionMs = next
                } else {
                    (application as? RacikodeApp)?.tabManager?.seekBackgroundMedia(-10)
                    currentPositionMs = (currentPositionMs - 10_000L).coerceAtLeast(0L)
                }
                updateSessionAndNotification()
            }

            override fun onFastForward() {
                if (isNativeMode && exoPlayer != null) {
                    val dur = exoPlayer?.duration?.takeIf { it > 0L } ?: currentDurationMs
                    val raw = (exoPlayer?.currentPosition ?: 0L) + 10_000L
                    val next = if (dur > 0L) raw.coerceAtMost(dur) else raw
                    exoPlayer?.seekTo(next)
                    currentPositionMs = next
                } else {
                    (application as? RacikodeApp)?.tabManager?.seekBackgroundMedia(10)
                    currentPositionMs = if (currentDurationMs > 0L) {
                        (currentPositionMs + 10_000L).coerceAtMost(currentDurationMs)
                    } else currentPositionMs + 10_000L
                }
                updateSessionAndNotification()
            }

            override fun onSkipToNext() {
                if (isNativeMode) {
                    (application as? RacikodeApp)?.let { advanceToNextYouTubeTrack(it) }
                }
            }

            override fun onSeekTo(pos: Long) {
                val safePos = pos.coerceAtLeast(0L)
                currentPositionMs = safePos
                if (isNativeMode && exoPlayer != null) {
                    exoPlayer?.seekTo(safePos)
                } else {
                    (application as? RacikodeApp)?.tabManager?.seekToBackgroundMedia(safePos)
                }
                updateSessionAndNotification()
            }

            override fun onStop() {
                stopNativeExoPlayer()
                (application as? RacikodeApp)?.tabManager?.stopBackgroundMedia()
                releasePlaybackLocksImmediately()
                isForegroundStarted = false
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                stopSelf()
            }
        })
        session.isActive = true
        mediaSession = session
    }

    private fun updateSessionAndNotification() {
        runCatching { updateMediaSessionState() }
        runCatching { notificationManager.notify(NOTIFICATION_ID, buildNotification()) }
    }

    private fun updateMediaSessionState() {
        val session = mediaSession ?: return
        val subtitle = if (isNativeMode) "$currentArtist • Native Audio" else currentArtist
        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, currentTitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, subtitle)
        if (currentDurationMs > 0L) {
            metaBuilder.putLong(MediaMetadataCompat.METADATA_KEY_DURATION, currentDurationMs)
        }
        session.setMetadata(metaBuilder.build())

        val stateCode = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        var actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_REWIND or
            PlaybackStateCompat.ACTION_FAST_FORWARD or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP
        if (isNativeMode) {
            actions = actions or PlaybackStateCompat.ACTION_SKIP_TO_NEXT
        }
        val livePos = if (isNativeMode && exoPlayer != null) {
            exoPlayer!!.currentPosition.coerceAtLeast(0L)
        } else currentPositionMs.coerceAtLeast(0L)

        val state = PlaybackStateCompat.Builder()
            .setActions(actions)
            .setState(
                stateCode,
                livePos,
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

        val forwardOrNextIntent = PendingIntent.getService(
            this,
            if (isNativeMode) 205 else 204,
            Intent(this, MediaPlaybackService::class.java).apply {
                action = if (isNativeMode) ACTION_NEXT else ACTION_FORWARD
            },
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
        val subtitle = if (isNativeMode) "$currentArtist • Native Audio" else currentArtist

        val style = MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { token ->
            style.setMediaSession(token)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(currentTitle)
            .setContentText(subtitle)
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
            .addAction(
                if (isNativeMode) android.R.drawable.ic_media_next else android.R.drawable.ic_media_ff,
                if (isNativeMode) "Next" else "+10s",
                forwardOrNextIntent
            )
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
        const val ACTION_START_NATIVE_YT = "com.racikode.browser.action.MEDIA_START_NATIVE_YT"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.racikode.browser.action.MEDIA_TOGGLE"
        const val ACTION_REWIND = "com.racikode.browser.action.MEDIA_REWIND"
        const val ACTION_FORWARD = "com.racikode.browser.action.MEDIA_FORWARD"
        const val ACTION_NEXT = "com.racikode.browser.action.MEDIA_NEXT"
        const val ACTION_STOP = "com.racikode.browser.action.MEDIA_STOP"
        const val EXTRA_TAB_ID = "extra_media_tab_id"
        const val EXTRA_VIDEO_ID = "extra_media_video_id"
        const val EXTRA_TITLE = "extra_media_title"
        const val EXTRA_ARTIST = "extra_media_artist"
        const val EXTRA_IS_PLAYING = "extra_media_is_playing"
        const val EXTRA_POSITION_MS = "extra_media_position_ms"
        const val EXTRA_DURATION_MS = "extra_media_duration_ms"

        @Volatile
        private var activeServiceInstance: MediaPlaybackService? = null

        fun isNativeAudioActive(): Boolean = activeServiceInstance?.isNativeMode == true

        fun isRunningInForeground(): Boolean = activeServiceInstance?.isForegroundStarted == true

        fun consumeNativeAudioSyncAndStop(): NativeAudioSyncState? {
            return activeServiceInstance?.consumeSyncAndStopNative()
        }

        fun startNativeYouTubeAudio(
            context: Context,
            tabId: String,
            videoId: String,
            positionMs: Long,
            durationMs: Long,
            title: String,
            artist: String
        ) {
            val app = context.applicationContext as? RacikodeApp
            val live = activeServiceInstance
            if (live != null && app != null && live.isForegroundStarted) {
                live.lockHandler.post {
                    live.handleStartNativeYouTube(app, tabId, videoId, positionMs, durationMs, title, artist)
                }
                return
            }
            val started = runCatching {
                val intent = Intent(context, MediaPlaybackService::class.java).apply {
                    action = ACTION_START_NATIVE_YT
                    putExtra(EXTRA_TAB_ID, tabId)
                    putExtra(EXTRA_VIDEO_ID, videoId)
                    putExtra(EXTRA_POSITION_MS, positionMs)
                    putExtra(EXTRA_DURATION_MS, durationMs)
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_ARTIST, artist)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            }.getOrDefault(false)
            if (!started) {
                app?.tabManager?.onNativeAudioHandoffResult(tabId, started = false)
            }
        }

        fun updatePlayback(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            positionMs: Long = -1L,
            durationMs: Long = -1L
        ) {
            val live = activeServiceInstance
            if (live != null && live.isForegroundStarted) {
                live.lockHandler.post {
                    if (live.isNativeMode) {
                        live.ensureForegroundOrNotify()
                        return@post
                    }
                    if (title.isNotBlank()) live.currentTitle = title
                    live.currentArtist = artist.ifBlank { "BrowserGuweh" }
                    live.isPlaying = isPlaying
                    if (positionMs >= 0L) live.currentPositionMs = positionMs
                    if (durationMs > 0L) live.currentDurationMs = durationMs
                    if (isPlaying) live.acquirePlaybackLocks() else live.scheduleReleasePlaybackLocks()
                    live.ensureForegroundOrNotify()
                }
                return
            }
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
