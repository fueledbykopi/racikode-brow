package com.racikode.browser.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.racikode.browser.adblock.SiteShieldSettings
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.TabGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

data class BookmarkItem(
    val id: Long,
    val title: String,
    val url: String,
    val isFavorite: Boolean,
    val folder: String = "Bookmarks",
    val createdAt: Long = System.currentTimeMillis()
)

data class HistoryItem(
    val id: Long,
    val title: String,
    val url: String,
    val visitedAt: Long,
    val visitCount: Int
)

class BrowserDatabase(context: Context) : SQLiteOpenHelper(context, "racikode_browser.db", null, 3) {

    private val lock = Any()
    private val dbExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "BrowserGuweh-DB").apply { isDaemon = true }
    }
    private val siteShieldsCache = ConcurrentHashMap<String, SiteShieldSettings>()
    private val missingSiteShields = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var cachedDefaultShieldKey: Int = Int.MIN_VALUE

    @Volatile
    private var cachedDefaultShieldSettings: SiteShieldSettings? = null

    private val _bookmarks = MutableStateFlow<List<BookmarkItem>>(emptyList())
    val bookmarks: StateFlow<List<BookmarkItem>> = _bookmarks.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    private val _tabGroups = MutableStateFlow<List<TabGroup>>(listOf(TabGroup.PrivateGroup, TabGroup.DefaultGroup))
    val tabGroups: StateFlow<List<TabGroup>> = _tabGroups.asStateFlow()

    init {
        refreshFlows()
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE bookmarks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL UNIQUE,
                is_favorite INTEGER NOT NULL DEFAULT 0,
                folder TEXT NOT NULL DEFAULT 'Bookmarks',
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                url TEXT NOT NULL UNIQUE,
                visited_at INTEGER NOT NULL,
                visit_count INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE site_shields (
                domain TEXT PRIMARY KEY,
                shields_enabled INTEGER NOT NULL DEFAULT 1,
                block_trackers INTEGER NOT NULL DEFAULT 1,
                cosmetic_filtering INTEGER NOT NULL DEFAULT 1,
                anti_fingerprinting INTEGER NOT NULL DEFAULT 1,
                https_upgrade INTEGER NOT NULL DEFAULT 1,
                block_scripts INTEGER NOT NULL DEFAULT 0,
                block_3p_cookies INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        createTabGroupTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createTabGroupTables(db)
        }
        if (oldVersion < 3) {
            // Remove legacy pre-populated default bookmarks so users get a clean bookmarks list
            val legacyDefaultUrls = arrayOf(
                "https://www.apple.com/",
                "https://www.google.com/",
                "https://m.youtube.com/",
                "https://github.com/",
                "https://en.wikipedia.org/",
                "https://www.reddit.com/",
                "https://x.com/",
                "https://duckduckgo.com/"
            )
            val placeholders = legacyDefaultUrls.joinToString(",") { "?" }
            runCatching {
                db.delete(
                    "bookmarks",
                    "folder = 'Favorites' AND is_favorite = 1 AND url IN ($placeholders)",
                    legacyDefaultUrls
                )
            }
        }
    }

    private fun createTabGroupTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tab_groups (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                color_hex INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS saved_tabs (
                id TEXT PRIMARY KEY,
                group_id TEXT NOT NULL,
                title TEXT NOT NULL,
                url TEXT NOT NULL,
                is_pinned INTEGER NOT NULL DEFAULT 0,
                is_start_page INTEGER NOT NULL DEFAULT 1,
                position INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    fun refreshFlows() {
        synchronized(lock) {
            _bookmarks.value = queryBookmarks()
            _history.value = queryHistory(limit = 250)
            _tabGroups.value = queryTabGroups()
        }
    }

    // --- Tab Groups CRUD ---

    fun createTabGroup(name: String, colorHex: Long): TabGroup {
        val cleanName = name.trim().ifBlank { "Untitled Group" }
        val group = TabGroup(
            id = "grp_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            isPrivate = false,
            isDefault = false,
            colorHex = colorHex,
            createdAt = System.currentTimeMillis()
        )
        synchronized(lock) {
            val values = ContentValues().apply {
                put("id", group.id)
                put("name", group.name)
                put("color_hex", group.colorHex)
                put("created_at", group.createdAt)
            }
            writableDatabase.insertWithOnConflict("tab_groups", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            _tabGroups.value = queryTabGroups()
        }
        return group
    }

    fun renameTabGroup(groupId: String, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty() || groupId == TabGroup.DEFAULT_GROUP_ID || groupId == TabGroup.PRIVATE_GROUP_ID) return
        synchronized(lock) {
            val values = ContentValues().apply { put("name", cleanName) }
            writableDatabase.update("tab_groups", values, "id = ?", arrayOf(groupId))
            _tabGroups.value = queryTabGroups()
        }
    }

    fun updateTabGroupColor(groupId: String, colorHex: Long) {
        if (groupId == TabGroup.DEFAULT_GROUP_ID || groupId == TabGroup.PRIVATE_GROUP_ID) return
        synchronized(lock) {
            val values = ContentValues().apply { put("color_hex", colorHex) }
            writableDatabase.update("tab_groups", values, "id = ?", arrayOf(groupId))
            _tabGroups.value = queryTabGroups()
        }
    }

    fun deleteTabGroup(groupId: String) {
        if (groupId == TabGroup.DEFAULT_GROUP_ID || groupId == TabGroup.PRIVATE_GROUP_ID) return
        synchronized(lock) {
            writableDatabase.delete("saved_tabs", "group_id = ?", arrayOf(groupId))
            writableDatabase.delete("tab_groups", "id = ?", arrayOf(groupId))
            _tabGroups.value = queryTabGroups()
        }
    }

    fun saveOpenTabsSnapshot(tabs: List<BrowserTab>) {
        val snapshot = tabs.filterNot { it.isPrivate }
        dbExecutor.execute {
            runCatching {
                synchronized(lock) {
                    val db = writableDatabase
                    db.beginTransaction()
                    try {
                        db.delete("saved_tabs", null, null)
                        snapshot.forEachIndexed { idx, tab ->
                            val values = ContentValues().apply {
                                put("id", tab.id)
                                put("group_id", tab.groupId)
                                put("title", tab.title)
                                put("url", tab.url)
                                put("is_pinned", if (tab.isPinned) 1 else 0)
                                put("is_start_page", if (tab.isStartPage) 1 else 0)
                                put("position", idx)
                            }
                            db.insertWithOnConflict("saved_tabs", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                        }
                        db.setTransactionSuccessful()
                    } finally {
                        db.endTransaction()
                    }
                }
            }
        }
    }

    fun loadSavedTabs(): List<BrowserTab> {
        synchronized(lock) {
            val out = ArrayList<BrowserTab>()
            readableDatabase.rawQuery(
                "SELECT id, group_id, title, url, is_pinned, is_start_page FROM saved_tabs ORDER BY position ASC",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val url = cursor.getString(3)
                    val isStart = cursor.getInt(5) == 1 || url.isBlank()
                    out.add(
                        BrowserTab(
                            id = cursor.getString(0),
                            groupId = cursor.getString(1),
                            title = cursor.getString(2),
                            url = url,
                            isPrivate = false,
                            isPinned = cursor.getInt(4) == 1,
                            isStartPage = isStart
                        )
                    )
                }
            }
            return out
        }
    }

    private fun queryTabGroups(): List<TabGroup> {
        val custom = ArrayList<TabGroup>()
        readableDatabase.rawQuery(
            "SELECT id, name, color_hex, created_at FROM tab_groups ORDER BY created_at ASC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                custom.add(
                    TabGroup(
                        id = cursor.getString(0),
                        name = cursor.getString(1),
                        isPrivate = false,
                        isDefault = false,
                        colorHex = cursor.getLong(2),
                        createdAt = cursor.getLong(3)
                    )
                )
            }
        }
        return listOf(TabGroup.PrivateGroup, TabGroup.DefaultGroup) + custom
    }

    // --- Bookmarks & History ---

    fun addOrUpdateBookmark(title: String, url: String, isFavorite: Boolean) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        synchronized(lock) {
            val values = ContentValues().apply {
                put("title", title.ifBlank { cleanUrl })
                put("url", cleanUrl)
                put("is_favorite", if (isFavorite) 1 else 0)
                put("folder", if (isFavorite) "Favorites" else "Bookmarks")
                put("created_at", System.currentTimeMillis())
            }
            writableDatabase.insertWithOnConflict("bookmarks", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            _bookmarks.value = queryBookmarks()
        }
    }

    fun deleteBookmark(id: Long) {
        synchronized(lock) {
            writableDatabase.delete("bookmarks", "id = ?", arrayOf(id.toString()))
            _bookmarks.value = queryBookmarks()
        }
    }

    fun isBookmarked(url: String): Boolean {
        return _bookmarks.value.any { it.url == url }
    }

    fun recordHistory(title: String, url: String) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) return
        val safeTitle = title.ifBlank { cleanUrl }
        dbExecutor.execute {
            runCatching {
                synchronized(lock) {
                    val db = writableDatabase
                    val cursor = db.rawQuery(
                        "SELECT id, visit_count FROM history WHERE url = ? LIMIT 1",
                        arrayOf(cleanUrl)
                    )
                    var existingId: Long? = null
                    var count = 0
                    cursor.use {
                        if (it.moveToFirst()) {
                            existingId = it.getLong(0)
                            count = it.getInt(1)
                        }
                    }
                    val now = System.currentTimeMillis()
                    val values = ContentValues().apply {
                        put("title", safeTitle)
                        put("url", cleanUrl)
                        put("visited_at", now)
                        put("visit_count", count + 1)
                    }
                    if (existingId != null) {
                        db.update("history", values, "id = ?", arrayOf(existingId.toString()))
                    } else {
                        db.insert("history", null, values)
                    }
                    _history.value = queryHistory(limit = 250)
                }
            }
        }
    }

    fun deleteHistoryItem(id: Long) {
        synchronized(lock) {
            writableDatabase.delete("history", "id = ?", arrayOf(id.toString()))
            _history.value = queryHistory(limit = 250)
        }
    }

    fun clearHistory() {
        synchronized(lock) {
            writableDatabase.delete("history", null, null)
            _history.value = emptyList()
        }
    }

    fun getAllHistoryForExport(): List<HistoryItem> {
        synchronized(lock) {
            return queryHistory(limit = 50_000)
        }
    }

    fun importHistoryEntries(entries: List<ImportedHistoryEntry>): Int {
        if (entries.isEmpty()) return 0
        var importedCount = 0
        synchronized(lock) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                for (entry in entries) {
                    val cleanUrl = entry.url.trim()
                    if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
                        !cleanUrl.startsWith("https://", ignoreCase = true)
                    ) {
                        continue
                    }
                    var existingId: Long? = null
                    var existingCount = 0
                    var existingVisitedAt = 0L
                    db.rawQuery(
                        "SELECT id, visit_count, visited_at FROM history WHERE url = ? LIMIT 1",
                        arrayOf(cleanUrl)
                    ).use { c ->
                        if (c.moveToFirst()) {
                            existingId = c.getLong(0)
                            existingCount = c.getInt(1)
                            existingVisitedAt = c.getLong(2)
                        }
                    }
                    val safeTitle = entry.title.trim().ifBlank { cleanUrl }
                    val safeVisitedAt = if (entry.visitedAt > 0L) entry.visitedAt else System.currentTimeMillis()
                    val safeCount = entry.visitCount.coerceAtLeast(1)
                    val values = ContentValues().apply {
                        put("title", safeTitle)
                        put("url", cleanUrl)
                        put("visited_at", maxOf(existingVisitedAt, safeVisitedAt))
                        put("visit_count", if (existingId != null) existingCount + safeCount else safeCount)
                    }
                    if (existingId != null) {
                        db.update("history", values, "id = ?", arrayOf(existingId.toString()))
                    } else {
                        db.insert("history", null, values)
                    }
                    importedCount++
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            _history.value = queryHistory(limit = 250)
        }
        return importedCount
    }

    private fun defaultSiteShieldsFor(defaultPrefs: BrowserPreferences): SiteShieldSettings {
        val key = (if (defaultPrefs.shieldsEnabled) 1 else 0) or
            (if (defaultPrefs.blockTrackers) 2 else 0) or
            (if (defaultPrefs.cosmeticFiltering) 4 else 0) or
            (if (defaultPrefs.antiFingerprinting) 8 else 0) or
            (if (defaultPrefs.httpsUpgrade) 16 else 0) or
            (if (defaultPrefs.blockThirdPartyCookies) 32 else 0)
        val cached = cachedDefaultShieldSettings
        if (cached != null && cachedDefaultShieldKey == key) {
            return cached
        }
        val created = SiteShieldSettings(
            domain = "",
            shieldsEnabled = defaultPrefs.shieldsEnabled,
            blockTrackers = defaultPrefs.blockTrackers,
            cosmeticFiltering = defaultPrefs.cosmeticFiltering,
            antiFingerprinting = defaultPrefs.antiFingerprinting,
            httpsUpgrade = defaultPrefs.httpsUpgrade,
            blockScripts = false,
            blockThirdPartyCookies = defaultPrefs.blockThirdPartyCookies
        )
        cachedDefaultShieldKey = key
        cachedDefaultShieldSettings = created
        return created
    }

    fun getSiteShields(domain: String, defaultPrefs: BrowserPreferences): SiteShieldSettings {
        val norm = domain.trim().lowercase().removePrefix("www.")
        if (norm.isEmpty()) {
            return defaultSiteShieldsFor(defaultPrefs)
        }
        siteShieldsCache[norm]?.let { return it }
        if (missingSiteShields.contains(norm)) {
            return defaultSiteShieldsFor(defaultPrefs)
        }
        synchronized(lock) {
            readableDatabase.rawQuery(
                "SELECT shields_enabled, block_trackers, cosmetic_filtering, anti_fingerprinting, https_upgrade, block_scripts, block_3p_cookies FROM site_shields WHERE domain = ? LIMIT 1",
                arrayOf(norm)
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    val found = SiteShieldSettings(
                        domain = norm,
                        shieldsEnabled = cursor.getInt(0) == 1,
                        blockTrackers = cursor.getInt(1) == 1,
                        cosmeticFiltering = cursor.getInt(2) == 1,
                        antiFingerprinting = cursor.getInt(3) == 1,
                        httpsUpgrade = cursor.getInt(4) == 1,
                        blockScripts = cursor.getInt(5) == 1,
                        blockThirdPartyCookies = cursor.getInt(6) == 1
                    )
                    siteShieldsCache[norm] = found
                    return found
                }
            }
        }
        missingSiteShields.add(norm)
        return SiteShieldSettings(
            domain = norm,
            shieldsEnabled = defaultPrefs.shieldsEnabled,
            blockTrackers = defaultPrefs.blockTrackers,
            cosmeticFiltering = defaultPrefs.cosmeticFiltering,
            antiFingerprinting = defaultPrefs.antiFingerprinting,
            httpsUpgrade = defaultPrefs.httpsUpgrade,
            blockScripts = false,
            blockThirdPartyCookies = defaultPrefs.blockThirdPartyCookies
        )
    }

    fun saveSiteShields(settings: SiteShieldSettings) {
        val norm = settings.domain.trim().lowercase().removePrefix("www.")
        if (norm.isEmpty()) return
        synchronized(lock) {
            val values = ContentValues().apply {
                put("domain", norm)
                put("shields_enabled", if (settings.shieldsEnabled) 1 else 0)
                put("block_trackers", if (settings.blockTrackers) 1 else 0)
                put("cosmetic_filtering", if (settings.cosmeticFiltering) 1 else 0)
                put("anti_fingerprinting", if (settings.antiFingerprinting) 1 else 0)
                put("https_upgrade", if (settings.httpsUpgrade) 1 else 0)
                put("block_scripts", if (settings.blockScripts) 1 else 0)
                put("block_3p_cookies", if (settings.blockThirdPartyCookies) 1 else 0)
            }
            writableDatabase.insertWithOnConflict("site_shields", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            missingSiteShields.remove(norm)
            siteShieldsCache[norm] = settings.copy(domain = norm)
        }
    }

    private fun queryBookmarks(): List<BookmarkItem> {
        val out = ArrayList<BookmarkItem>()
        readableDatabase.rawQuery(
            "SELECT id, title, url, is_favorite, folder, created_at FROM bookmarks ORDER BY is_favorite DESC, created_at ASC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(
                    BookmarkItem(
                        id = cursor.getLong(0),
                        title = cursor.getString(1),
                        url = cursor.getString(2),
                        isFavorite = cursor.getInt(3) == 1,
                        folder = cursor.getString(4),
                        createdAt = cursor.getLong(5)
                    )
                )
            }
        }
        return out
    }

    private fun queryHistory(limit: Int): List<HistoryItem> {
        val out = ArrayList<HistoryItem>()
        readableDatabase.rawQuery(
            "SELECT id, title, url, visited_at, visit_count FROM history ORDER BY visited_at DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(
                    HistoryItem(
                        id = cursor.getLong(0),
                        title = cursor.getString(1),
                        url = cursor.getString(2),
                        visitedAt = cursor.getLong(3),
                        visitCount = cursor.getInt(4)
                    )
                )
            }
        }
        return out
    }
}
