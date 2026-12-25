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
        adBlockEngine.initializeFromContext(this)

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

        // Auto-sync filter lists & Video Grabber extractor rules in background (every 24h)
        appScope.launch {
            runCatching { filterListUpdater.autoUpdateIfStale() }
        }
        appScope.launch {
            runCatching { videoExtractorConfigUpdater.autoUpdateIfStale() }
        }
    }
}
