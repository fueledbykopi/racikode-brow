package com.racikode.browser

import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.OrientationEventListener
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.racikode.browser.download.DownloadForegroundService
import com.racikode.browser.ui.BrowserScreen
import com.racikode.browser.ui.theme.BrowserThemes
import com.racikode.browser.ui.theme.RacikodeTheme

class MainActivity : ComponentActivity() {

    private lateinit var app: RacikodeApp

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var fullscreenView by mutableStateOf<View?>(null)
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var openDownloadsTrigger by mutableIntStateOf(0)
    private var pendingPermissionGrantCallback: (() -> Unit)? = null
    private var orientationListener: OrientationEventListener? = null
    private var lastTiltZone: Int = 0 // 0=portrait, 1=landscape_left(270), 2=landscape_right(90)
    private var lastTiltZoneSinceMs: Long = 0L
    private var tiltLockedLandscape: Boolean = false

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = filePathCallback
            filePathCallback = null
            if (callback == null) return@registerForActivityResult
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            callback.onReceiveValue(uris)
        }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            if (results.values.all { it }) {
                pendingPermissionGrantCallback?.invoke()
            }
            pendingPermissionGrantCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as RacikodeApp

        app.tabManager.fileChooserLauncher = { cb, params ->
            filePathCallback?.onReceiveValue(null)
            filePathCallback = cb
            runCatching {
                fileChooserLauncher.launch(params.createIntent())
                true
            }.getOrElse {
                filePathCallback = null
                false
            }
        }

        app.tabManager.onShowFullscreenView = { view, callback ->
            fullscreenCallback?.onCustomViewHidden()
            fullscreenView = view
            fullscreenCallback = callback
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            setImmersiveFullscreen(true)
        }

        app.tabManager.onHideFullscreenView = {
            exitFullscreenVideo()
        }

        setupTiltLandscapeListener()
        requestInitialPermissionsIfNeeded()
        handleIncomingIntent(intent)

        setContent {
            val prefs by app.preferencesManager.state.collectAsState()
            val palette = BrowserThemes.paletteFor(prefs.selectedTheme)

            LaunchedEffect(palette.isDark) {
                val barStyle = if (palette.isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            RacikodeTheme(themeId = prefs.selectedTheme) {
                BrowserScreen(
                    app = app,
                    fullscreenVideoView = fullscreenView,
                    openDownloadsTrigger = openDownloadsTrigger,
                    onExitFullscreenVideo = { exitFullscreenVideo() },
                    onRequestAndroidPermissions = { perms, onGranted ->
                        requestRuntimePermissions(perms, onGranted)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        orientationListener?.takeIf { it.canDetectOrientation() }?.enable()
    }

    override fun onPause() {
        orientationListener?.disable()
        super.onPause()
    }

    override fun onDestroy() {
        orientationListener?.disable()
        orientationListener = null
        // Clear Activity callbacks from singleton TabManager to prevent Activity memory leaks
        app.tabManager.fileChooserLauncher = null
        app.tabManager.onShowFullscreenView = null
        app.tabManager.onHideFullscreenView = null
        fullscreenCallback = null
        fullscreenView = null
        super.onDestroy()
    }

    private fun setupTiltLandscapeListener() {
        orientationListener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return

                val zone = when {
                    orientation in 235..305 -> 1 // Tilted left (standard landscape)
                    orientation in 55..125 -> 2  // Tilted right (reverse landscape)
                    orientation <= 35 || orientation >= 325 -> 0 // Portrait upright
                    else -> return
                }

                val now = System.currentTimeMillis()
                if (zone != lastTiltZone) {
                    lastTiltZone = zone
                    lastTiltZoneSinceMs = now
                    return
                }
                if (now - lastTiltZoneSinceMs < 380L) return

                val watchingVideo = fullscreenView != null || app.tabManager.isActiveTabWatchingVideo()
                if (zone == 1 || zone == 2) {
                    if (watchingVideo) {
                        val targetOrient = if (zone == 1) {
                            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                        }
                        if (requestedOrientation != targetOrient) {
                            requestedOrientation = targetOrient
                            tiltLockedLandscape = true
                            if (fullscreenView == null) {
                                app.tabManager.setActiveVideoFullscreen(true)
                            }
                        }
                    }
                } else if (zone == 0 && (tiltLockedLandscape || fullscreenView != null)) {
                    tiltLockedLandscape = false
                    if (fullscreenView != null) {
                        app.tabManager.setActiveVideoFullscreen(false)
                        exitFullscreenVideo()
                    } else if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        app.tabManager.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        app.tabManager.onAppBackgrounded()
        // Safely apply deferred launcher icon change only after user leaves the app,
        // so choosing "Tetap di Browser" NEVER causes Android OS to kill the session!
        val prefs = app.preferencesManager.state.value
        val pendingId = prefs.pendingIconThemeId
        if (prefs.syncAppIconWithTheme && !pendingId.isNullOrBlank()) {
            val targetTheme = com.racikode.browser.ui.theme.BrowserThemeId.fromId(pendingId)
            app.preferencesManager.setPendingIconTheme(null)
            com.racikode.browser.ui.theme.AppIconManager.applyThemeIcon(applicationContext, targetTheme)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(DownloadForegroundService.EXTRA_OPEN_DOWNLOADS, false)) {
            openDownloadsTrigger++
        }
        val dataUrl = intent.dataString
        if (!dataUrl.isNullOrBlank() && (dataUrl.startsWith("http://", true) || dataUrl.startsWith("https://", true))) {
            val current = app.tabManager.activeTab
            if (current != null && current.isStartPage && !current.isPrivate) {
                app.tabManager.loadInTab(current.id, dataUrl)
            } else {
                app.tabManager.createTab(isPrivate = false, initialUrl = dataUrl, select = true)
            }
        }
    }

    private fun exitFullscreenVideo() {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
        tiltLockedLandscape = false
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        setImmersiveFullscreen(false)
    }

    private fun setImmersiveFullscreen(enabled: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun requestInitialPermissionsIfNeeded() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed += Manifest.permission.POST_NOTIFICATIONS
            needed += Manifest.permission.READ_MEDIA_VIDEO
            needed += Manifest.permission.READ_MEDIA_IMAGES
        } else {
            needed += Manifest.permission.READ_EXTERNAL_STORAGE
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                needed += Manifest.permission.WRITE_EXTERNAL_STORAGE
            }
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun requestRuntimePermissions(perms: List<String>, onGranted: () -> Unit) {
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            onGranted()
        } else {
            pendingPermissionGrantCallback = onGranted
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}
