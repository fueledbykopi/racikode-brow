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
        preferencesManager = PreferencesManager(this)
        browserDatabase = BrowserDatabase(this)
        dnsResolver = DnsOverHttpsResolver { preferencesManager.state.value }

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

        filterListUpdater = FilterListUpdater(this, adBlockEngine, dnsResolver)
        videoExtractorConfigUpdater = com.racikode.browser.video.VideoExtractorConfigUpdater(this, dnsResolver)
        downloadEngine = AdvancedDownloadEngine(this, preferencesManager, dnsResolver)
        videoSnifferEngine = VideoSnifferEngine(dnsResolver)
        tabManager = TabManager(
            context = this,
            preferences = preferencesManager,
            database = browserDatabase,
            adBlockEngine = adBlockEngine,
            downloadEngine = downloadEngine,
            dnsResolver = dnsResolver,
            videoSnifferEngine = videoSnifferEngine
        )

        // Load full cached filter lists off Main Thread, then auto-sync stale lists & extractor rules (every 24h)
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
