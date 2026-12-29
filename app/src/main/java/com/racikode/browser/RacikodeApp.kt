package com.racikode.browser

import android.app.Application
import com.racikode.browser.adblock.AdBlockEngine
import com.racikode.browser.adblock.FilterListUpdater
import com.racikode.browser.browser.TabManager
import com.racikode.browser.data.BrowserDatabase
import com.racikode.browser.data.PreferencesManager
import com.racikode.browser.download.AdvancedDownloadEngine
import com.racikode.browser.network.DnsOverHttpsResolver
import com.racikode.browser.video.VideoSnifferEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class RacikodeApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var browserDatabase: BrowserDatabase
        private set

    lateinit var adBlockEngine: AdBlockEngine
        private set

    lateinit var dnsResolver: DnsOverHttpsResolver
        private set

    lateinit var sharedHttpClient: OkHttpClient
        private set

    lateinit var filterListUpdater: FilterListUpdater
        private set

    lateinit var downloadEngine: AdvancedDownloadEngine
        private set

    lateinit var videoSnifferEngine: VideoSnifferEngine
        private set

    lateinit var videoExtractorConfigUpdater: com.racikode.browser.video.VideoExtractorConfigUpdater
        private set

    lateinit var tabManager: TabManager
        private set

    override fun onCreate() {
        super.onCreate()
        installCrashLogger()
        preferencesManager = PreferencesManager(this)
        browserDatabase = BrowserDatabase(this)
        dnsResolver = DnsOverHttpsResolver { preferencesManager.state.value }
        sharedHttpClient = OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(12, 3, TimeUnit.MINUTES))
            .dns(dnsResolver)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        val initialPrefs = preferencesManager.state.value
        adBlockEngine = AdBlockEngine(
            initialTotalBlocked = initialPrefs.totalBlockedCount,
            initialBytesSaved = initialPrefs.totalBytesSaved,
            initialHttpsUpgrades = initialPrefs.httpsUpgradesCount,
            onStatsPersisted = { total, bytes, upgrades ->
                preferencesManager.persistAdBlockStats(total, bytes, upgrades)
            }
        )
        // Load lightweight built-in core shields synchronously (<5ms) so cold startup is instantaneous
        adBlockEngine.initializeCoreAssetsOnly(this)

        filterListUpdater = FilterListUpdater(this, adBlockEngine, dnsResolver, sharedHttpClient)
        videoExtractorConfigUpdater = com.racikode.browser.video.VideoExtractorConfigUpdater(this, dnsResolver, sharedHttpClient)
        downloadEngine = AdvancedDownloadEngine(this, preferencesManager, dnsResolver, sharedHttpClient)
        videoSnifferEngine = VideoSnifferEngine(dnsResolver, sharedHttpClient)
        tabManager = TabManager(
            context = this,
            preferences = preferencesManager,
            database = browserDatabase,
            adBlockEngine = adBlockEngine,
            downloadEngine = downloadEngine,
            dnsResolver = dnsResolver,
            videoSnifferEngine = videoSnifferEngine,
            sharedHttpClient = sharedHttpClient
        )

        // Load full cached filter lists off Main Thread (using fast binary snapshot cache when valid),
        // then auto-sync stale lists & extractor rules (every 24h)
        appScope.launch {
            runCatching {
                filterListUpdater.pruneDisabledCacheFiles()
                adBlockEngine.initializeFromContext(this@RacikodeApp)
            }
            runCatching { filterListUpdater.autoUpdateIfStale() }
        }
        appScope.launch {
            runCatching { videoExtractorConfigUpdater.autoUpdateIfStale() }
        }
    }

    private fun installCrashLogger() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val report = buildString {
                    appendLine("BrowserGuweh v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    appendLine("Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}) • ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                    appendLine("Time: $stamp • Thread: ${thread.name}")
                    appendLine()
                    append(sw.toString().take(6000))
                }
                File(filesDir, "last_crash.txt").writeText(report)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun consumeLastCrashLog(): String? {
        return runCatching {
            val f = File(filesDir, "last_crash.txt")
            if (!f.exists()) return null
            val text = f.readText().trim()
            f.delete()
            text.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::tabManager.isInitialized) {
            tabManager.onTrimMemory(level)
        }
        if (level >= TRIM_MEMORY_RUNNING_MODERATE) {
            if (::adBlockEngine.isInitialized) adBlockEngine.trimMemory()
            if (::downloadEngine.isInitialized) downloadEngine.trimMemory()
            if (::videoSnifferEngine.isInitialized) videoSnifferEngine.trimMemory()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        onTrimMemory(TRIM_MEMORY_RUNNING_CRITICAL)
    }
}
