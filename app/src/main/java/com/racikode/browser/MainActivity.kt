package com.racikode.browser

import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.Toast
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
import com.racikode.browser.data.BrowserHistoryPortability
import com.racikode.browser.download.DownloadForegroundService
import com.racikode.browser.ui.BrowserScreen
import com.racikode.browser.ui.theme.BrowserThemes
import com.racikode.browser.ui.theme.RacikodeTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var app: RacikodeApp
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var fullscreenView by mutableStateOf<View?>(null)
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var openDownloadsTrigger by mutableIntStateOf(0)
    private var pendingPermissionGrantCallback: (() -> Unit)? = null
    private var pendingOptionalPermissionCallback: (() -> Unit)? = null
    private var hasAskedDownloadPermissionsThisSession: Boolean = false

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
            val strictCallback = pendingPermissionGrantCallback
            val optionalCallback = pendingOptionalPermissionCallback
            pendingPermissionGrantCallback = null
            pendingOptionalPermissionCallback = null
            if (results.values.all { it }) {
                strictCallback?.invoke()
            }
            optionalCallback?.invoke()
        }

    private val importHistoryLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            activityScope.launch {
                val msg = withContext(Dispatchers.IO) {
                    runCatching {
                        val parsed = BrowserHistoryPortability.importFromUri(applicationContext, uri)
                        if (parsed.entries.isEmpty()) {
                            "Tidak ditemukan riwayat yang valid pada file ini"
                        } else {
                            val imported = app.browserDatabase.importHistoryEntries(parsed.entries)
                            "Berhasil impor $imported riwayat (${parsed.detectedSource})"
                        }
                    }.getOrElse { err ->
                        "Gagal impor riwayat: ${err.message ?: "format tidak didukung"}"
                    }
                }
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
            }
        }

    private val exportHistoryJsonLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@registerForActivityResult
            exportHistoryToUri(uri, asCsv = false)
        }

    private val exportHistoryCsvLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri == null) return@registerForActivityResult
            exportHistoryToUri(uri, asCsv = true)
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

        handleIncomingIntent(intent)

        // Pre-warm Chromium WebView engine silently once the first frame finishes rendering (0ms first-URL init stall)
        android.os.Looper.myQueue().addIdleHandler {
            app.tabManager.prewarmChromiumIfIdle()
            false
        }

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
                    },
                    onRequestDownloadPermissions = { onReady ->
                        requestDownloadPermissionsOnDemand(onReady)
                    },
                    onImportHistory = {
                        importHistoryLauncher.launch(arrayOf("*/*"))
                    },
                    onExportHistoryJson = {
                        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                        exportHistoryJsonLauncher.launch("BrowserGuweh_History_$stamp.json")
                    },
                    onExportHistoryCsv = {
                        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                        exportHistoryCsvLauncher.launch("BrowserGuweh_History_$stamp.csv")
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        activityScope.cancel()
        // Clear Activity callbacks from singleton TabManager to prevent Activity memory leaks
        app.tabManager.fileChooserLauncher = null
        app.tabManager.onShowFullscreenView = null
        app.tabManager.onHideFullscreenView = null
        fullscreenCallback = null
        fullscreenView = null
        super.onDestroy()
    }

    private fun exportHistoryToUri(uri: Uri, asCsv: Boolean) {
        activityScope.launch {
            val msg = withContext(Dispatchers.IO) {
                runCatching {
                    val items = app.browserDatabase.getAllHistoryForExport()
                    val payload = if (asCsv) {
                        BrowserHistoryPortability.exportToCsv(items)
                    } else {
                        BrowserHistoryPortability.exportToJson(items)
                    }
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("Tidak dapat menulis ke file tujuan")
                    val fmt = if (asCsv) "CSV" else "JSON"
                    "Berhasil ekspor ${items.size} riwayat ke $fmt"
                }.getOrElse { err ->
                    "Gagal ekspor riwayat: ${err.message ?: "error"}"
                }
            }
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
        }
    }

    override fun onStart() {
        super.onStart()
        app.tabManager.onAppForegrounded()
        val prefs = app.preferencesManager.state.value
        com.racikode.browser.browser.BrowserKeepAliveService.sync(applicationContext, prefs.keepAliveInRam)
    }

    override fun onPause() {
        super.onPause()
        // Covers screen-lock (where onUserLeaveHint is NOT called) while Activity is still foreground
        app.tabManager.prepareBackgroundMediaBeforeLeave()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Synchronously ensure MediaPlaybackService is warm while Activity is still 100% foreground
        // (prevents Android 12+ ForegroundServiceStartNotAllowedException when handing off in onStop!)
        app.tabManager.prepareBackgroundMediaBeforeLeave()
        // Auto-enter Picture-in-Picture when pressing Home during fullscreen video playback!
        if (fullscreenView != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterVideoPipMode()
        }
    }

    fun enterVideoPipMode(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val params = android.app.PictureInPictureParams.Builder()
                .setAspectRatio(android.util.Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }.getOrDefault(false)
    }

    fun requestIgnoreBatteryOptimizations() {
        runCatching {
            val pm = getSystemService(android.os.PowerManager::class.java)
            if (pm != null && !pm.isIgnoringBatteryOptimizations(packageName)) {
                val intent = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "BrowserGuweh sudah bebas dari pembatasan baterai!", Toast.LENGTH_SHORT).show()
            }
        }.onFailure {
            runCatching {
                startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }

    override fun onStop() {
        super.onStop()
        app.tabManager.onAppBackgrounded()
        // NEVER switch launcher activity-alias while downloads or media are active (Android evicts Recents on alias toggle!)
        val prefs = app.preferencesManager.state.value
        val hasActiveDownloads = app.downloadEngine.downloads.value.any { it.isActive }
        val pendingId = prefs.pendingIconThemeId
        if (prefs.syncAppIconWithTheme && !pendingId.isNullOrBlank() && !hasActiveDownloads) {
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

    /**
     * Requests storage / download notification permissions strictly ON DEMAND when the user
     * actually starts a download (never on app launch).
     */
    private fun requestDownloadPermissionsOnDemand(onReady: () -> Unit) {
        if (hasAskedDownloadPermissionsThisSession) {
            onReady()
            return
        }
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            needed += Manifest.permission.WRITE_EXTERNAL_STORAGE
            needed += Manifest.permission.READ_EXTERNAL_STORAGE
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            onReady()
        } else {
            hasAskedDownloadPermissionsThisSession = true
            pendingOptionalPermissionCallback = onReady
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
