package com.racikode.browser.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.racikode.browser.adblock.SiteShieldSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

class BrowserDatabase(context: Context) : SQLiteOpenHelper(context, "racikode_browser.db", null, 1) {

    private val lock = Any()

    private val _bookmarks = MutableStateFlow<List<BookmarkItem>>(emptyList())
    val bookmarks: StateFlow<List<BookmarkItem>> = _bookmarks.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    init {
        refreshFlows()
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

        seedDefaultFavorites(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    private fun seedDefaultFavorites(db: SQLiteDatabase) {
        val defaults = listOf(
            "Google" to "https://www.google.com/",
            "YouTube" to "https://m.youtube.com/",
            "GitHub" to "https://github.com/",
            "Wikipedia" to "https://en.wikipedia.org/",
            "DuckDuckGo" to "https://duckduckgo.com/",
            "Reddit" to "https://www.reddit.com/",
            "X" to "https://x.com/",
            "MDN Docs" to "https://developer.mozilla.org/"
        )
        val now = System.currentTimeMillis()
        defaults.forEachIndexed { idx, (title, url) ->
            val values = ContentValues().apply {
                put("title", title)
                put("url", url)
                put("is_favorite", 1)
                put("folder", "Favorites")
                put("created_at", now + idx)
            }
            db.insert("bookmarks", null, values)
        }
    }

    fun refreshFlows() {
        synchronized(lock) {
            _bookmarks.value = queryBookmarks()
            _history.value = queryHistory(limit = 250)
        }
    }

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
                put("title", title.ifBlank { cleanUrl })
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

    fun getSiteShields(domain: String, defaultPrefs: BrowserPreferences): SiteShieldSettings {
        val norm = domain.trim().lowercase().removePrefix("www.")
        if (norm.isEmpty()) {
            return SiteShieldSettings(
                domain = "",
                shieldsEnabled = defaultPrefs.shieldsEnabled,
                blockTrackers = defaultPrefs.blockTrackers,
                cosmeticFiltering = defaultPrefs.cosmeticFiltering,
                antiFingerprinting = defaultPrefs.antiFingerprinting,
                httpsUpgrade = defaultPrefs.httpsUpgrade,
                blockScripts = false,
                blockThirdPartyCookies = defaultPrefs.blockThirdPartyCookies
            )
        }
        synchronized(lock) {
            readableDatabase.rawQuery(
                "SELECT shields_enabled, block_trackers, cosmetic_filtering, anti_fingerprinting, https_upgrade, block_scripts, block_3p_cookies FROM site_shields WHERE domain = ? LIMIT 1",
                arrayOf(norm)
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    return SiteShieldSettings(
                        domain = norm,
                        shieldsEnabled = cursor.getInt(0) == 1,
                        blockTrackers = cursor.getInt(1) == 1,
                        cosmeticFiltering = cursor.getInt(2) == 1,
                        antiFingerprinting = cursor.getInt(3) == 1,
                        httpsUpgrade = cursor.getInt(4) == 1,
                        blockScripts = cursor.getInt(5) == 1,
                        blockThirdPartyCookies = cursor.getInt(6) == 1
                    )
                }
            }
        }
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
