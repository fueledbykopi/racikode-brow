package com.racikode.browser

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
            setImmersiveFullscreen(true)
        }

        app.tabManager.onHideFullscreenView = {
            exitFullscreenVideo()
        }

        requestNotificationPermissionIfNeeded()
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

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.P) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE))
            }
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
