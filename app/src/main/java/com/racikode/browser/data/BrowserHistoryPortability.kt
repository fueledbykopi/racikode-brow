package com.racikode.browser.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ImportedHistoryEntry(
    val url: String,
    val title: String,
    val visitedAt: Long,
    val visitCount: Int = 1
)

data class HistoryImportResult(
    val entries: List<ImportedHistoryEntry>,
    val detectedSource: String
)

/**
 * Universal Browser History Export & Import engine.
 * Supports importing history exported from:
 * - Google Chrome / Brave / Edge / Opera / Vivaldi (Takeout JSON, JSON array, CSV, Netscape HTML, or raw SQLite `History`)
 * - Mozilla Firefox (JSON / Places export, CSV, Netscape HTML, or raw SQLite `places.sqlite`)
 * - Safari / generic HTML & plain URL text lists
 *
 * Exports to Chrome/Takeout-compatible JSON or RFC-4180 CSV so history can be freely
 * transferred across browsers or backed up cleanly.
 */
object BrowserHistoryPortability {

    // WebKit/Chrome SQLite epoch offset: microseconds between 1601-01-01 and 1970-01-01
    private const val WEBKIT_EPOCH_OFFSET_MS = 11_644_473_600_000L
    private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    private val HTML_ANCHOR_REGEX = Regex(
        """<a\b[^>]*\bhref\s*=\s*["']([^"']+)["']([^>]*)>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val ADD_DATE_REGEX = Regex("""\b(?:add_date|last_visit|last_modified)\s*=\s*["']?(\d+)["']?""", RegexOption.IGNORE_CASE)
    private val URL_LINE_REGEX = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)

    /**
     * Exports history into Google Chrome / Brave / BrowserGuweh universal JSON format.
     */
    fun exportToJson(items: List<HistoryItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("title", item.title)
            obj.put("url", item.url)
            obj.put("time_usec", item.visitedAt * 1000L)
            obj.put("visited_at", item.visitedAt)
            obj.put("visit_count", item.visitCount)
            array.put(obj)
        }
        val root = JSONObject()
        root.put("Browser History", array)
        root.put("exported_by", "BrowserGuweh")
        root.put("exported_at", System.currentTimeMillis())
        return root.toString(2)
    }

    /**
     * Exports history into RFC-4180 CSV format (compatible with Chrome/Brave/Firefox tools & Excel/Sheets).
     */
    fun exportToCsv(items: List<HistoryItem>): String {
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val sb = StringBuilder()
        sb.appendLine("url,title,visit_time,visited_at_ms,visit_count")
        items.forEach { item ->
            sb.append(csvEscape(item.url))
            sb.append(',')
            sb.append(csvEscape(item.title))
            sb.append(',')
            sb.append(csvEscape(iso.format(Date(item.visitedAt))))
            sb.append(',')
            sb.append(item.visitedAt)
            sb.append(',')
            sb.appendLine(item.visitCount.coerceAtLeast(1))
        }
        return sb.toString()
    }

    /**
     * Reads any user-selected Uri (JSON, CSV, HTML, TXT, or Chrome/Brave/Firefox SQLite DB)
     * via Android ContentResolver (SAF — requires ZERO storage permission).
     */
    fun importFromUri(context: Context, uri: Uri): HistoryImportResult {
        val header = ByteArray(16)
        val headerLen = context.contentResolver.openInputStream(uri)?.use { it.read(header) } ?: 0
        if (headerLen >= SQLITE_MAGIC.size && header.copyOf(SQLITE_MAGIC.size).contentEquals(SQLITE_MAGIC)) {
            return importFromSqliteUri(context, uri)
        }

        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        }.orEmpty()
        return parseHistoryText(text)
    }

    private fun importFromSqliteUri(context: Context, uri: Uri): HistoryImportResult {
        val tempDb = File(context.cacheDir, "import_history_${System.currentTimeMillis()}.sqlite")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempDb).use { out ->
                    input.copyTo(out, 64 * 1024)
                }
            }
            val db = SQLiteDatabase.openDatabase(tempDb.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            db.use { sqlite ->
                val tables = HashSet<String>()
                sqlite.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                    while (c.moveToNext()) tables.add(c.getString(0).lowercase(Locale.US))
                }

                // Chrome / Brave / Edge / Opera / Vivaldi SQLite (`urls` table)
                if (tables.contains("urls")) {
                    val out = ArrayList<ImportedHistoryEntry>()
                    sqlite.rawQuery(
                        "SELECT url, title, last_visit_time, visit_count FROM urls WHERE url LIKE 'http%' ORDER BY last_visit_time DESC LIMIT 10000",
                        null
                    ).use { c ->
                        while (c.moveToNext()) {
                            val url = c.getString(0)?.trim().orEmpty()
                            if (!isValidHttpUrl(url)) continue
                            val title = c.getString(1)?.trim().orEmpty().ifBlank { url }
                            val rawTime = c.getLong(2)
                            val count = c.getInt(3).coerceAtLeast(1)
                            out.add(
                                ImportedHistoryEntry(
                                    url = url,
                                    title = title,
                                    visitedAt = normalizeTimestampMs(rawTime, isChromiumWebKit = true),
                                    visitCount = count
                                )
                            )
                        }
                    }
                    return HistoryImportResult(dedupeEntries(out), "Chrome / Brave SQLite")
                }

                // Mozilla Firefox SQLite (`moz_places` table)
                if (tables.contains("moz_places")) {
                    val out = ArrayList<ImportedHistoryEntry>()
                    sqlite.rawQuery(
                        "SELECT url, title, last_visit_date, visit_count FROM moz_places WHERE url LIKE 'http%' ORDER BY last_visit_date DESC LIMIT 10000",
                        null
                    ).use { c ->
                        while (c.moveToNext()) {
                            val url = c.getString(0)?.trim().orEmpty()
                            if (!isValidHttpUrl(url)) continue
                            val title = c.getString(1)?.trim().orEmpty().ifBlank { url }
                            val rawTime = if (c.isNull(2)) System.currentTimeMillis() else c.getLong(2)
                            val count = c.getInt(3).coerceAtLeast(1)
                            out.add(
                                ImportedHistoryEntry(
                                    url = url,
                                    title = title,
                                    visitedAt = normalizeTimestampMs(rawTime, isChromiumWebKit = false),
                                    visitCount = count
                                )
                            )
                        }
                    }
                    return HistoryImportResult(dedupeEntries(out), "Firefox SQLite")
                }
            }
            return HistoryImportResult(emptyList(), "SQLite")
        } finally {
            tempDb.delete()
        }
    }

    /**
     * Pure text parser supporting Chrome/Brave/Firefox JSON, CSV, Netscape HTML, and plain URL lists.
     */
    fun parseHistoryText(rawText: String): HistoryImportResult {
        val trimmed = rawText.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) return HistoryImportResult(emptyList(), "Kosong")

        // 1. JSON (Chrome Takeout, Brave, Firefox Places JSON, Edge, BrowserGuweh)
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val jsonRes = parseJsonHistory(trimmed)
            if (jsonRes.entries.isNotEmpty()) return jsonRes
        }

        // 2. Netscape Bookmark/History HTML (Chrome, Brave, Firefox, Edge, Safari)
        if (trimmed.contains("<a ", ignoreCase = true) ||
            trimmed.contains("<!DOCTYPE NETSCAPE", ignoreCase = true) ||
            trimmed.contains("<html", ignoreCase = true)
        ) {
            val htmlEntries = parseHtmlHistory(trimmed)
            if (htmlEntries.isNotEmpty()) {
                return HistoryImportResult(dedupeEntries(htmlEntries), "HTML (Chrome/Firefox/Safari)")
            }
        }

        // 3. CSV (Chrome/Brave/Firefox history exporter tools)
        val csvEntries = parseCsvHistory(trimmed)
        if (csvEntries.isNotEmpty()) {
            return HistoryImportResult(dedupeEntries(csvEntries), "CSV")
        }

        // 4. Plain text URL list fallback
        val plainEntries = parsePlainUrls(trimmed)
        return HistoryImportResult(dedupeEntries(plainEntries), "Daftar URL")
    }

    private fun parseJsonHistory(text: String): HistoryImportResult {
        val entries = ArrayList<ImportedHistoryEntry>()
        var source = "JSON"
        runCatching {
            if (text.startsWith("[")) {
                val arr = JSONArray(text)
                collectJsonArray(arr, entries)
                source = "JSON (Chrome/Firefox)"
            } else {
                val root = JSONObject(text)
                when {
                    root.has("Browser History") -> {
                        source = "Chrome / Brave JSON"
                        collectJsonArray(root.optJSONArray("Browser History"), entries)
                    }
                    root.has("history") -> {
                        source = "Browser JSON"
                        collectJsonArray(root.optJSONArray("history"), entries)
                    }
                    root.has("items") -> {
                        source = "Browser JSON"
                        collectJsonArray(root.optJSONArray("items"), entries)
                    }
                    root.has("children") -> {
                        // Firefox places / bookmark backup JSON tree
                        source = "Firefox JSON"
                        collectFirefoxTree(root, entries)
                    }
                    else -> {
                        // Scan top-level JSON arrays for objects with url/uri
                        val keys = root.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val arr = root.optJSONArray(key)
                            if (arr != null) collectJsonArray(arr, entries)
                        }
                    }
                }
            }
        }
        return HistoryImportResult(dedupeEntries(entries), source)
    }

    private fun collectJsonArray(arr: JSONArray?, out: MutableList<ImportedHistoryEntry>) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val url = (obj.optString("url").takeIf { it.isNotBlank() }
                ?: obj.optString("uri").takeIf { it.isNotBlank() }
                ?: obj.optString("href")).trim()
            if (!isValidHttpUrl(url)) continue
            val title = obj.optString("title").trim().ifBlank { url }
            val ts = extractJsonTimestamp(obj)
            val visits = obj.optInt("visit_count", obj.optInt("visitCount", 1)).coerceAtLeast(1)
            out.add(ImportedHistoryEntry(url = url, title = title, visitedAt = ts, visitCount = visits))
        }
    }

    private fun collectFirefoxTree(node: JSONObject, out: MutableList<ImportedHistoryEntry>) {
        val uri = node.optString("uri").trim()
        if (isValidHttpUrl(uri)) {
            val title = node.optString("title").trim().ifBlank { uri }
            val rawTs = node.optLong("lastModified", node.optLong("dateAdded", 0L))
            out.add(
                ImportedHistoryEntry(
                    url = uri,
                    title = title,
                    visitedAt = normalizeTimestampMs(rawTs, isChromiumWebKit = false),
                    visitCount = 1
                )
            )
        }
        val children = node.optJSONArray("children") ?: return
        for (i in 0 until children.length()) {
            val child = children.optJSONObject(i) ?: continue
            collectFirefoxTree(child, out)
        }
    }

    private fun extractJsonTimestamp(obj: JSONObject): Long {
        val numericKeys = listOf(
            "visited_at", "visitedAt", "lastVisitTime", "visitTime",
            "time_usec", "last_visit_time", "last_visit_date", "timestamp", "dateAdded", "lastModified"
        )
        for (k in numericKeys) {
            if (!obj.has(k) || obj.isNull(k)) continue
            val raw = obj.opt(k)
            when (raw) {
                is Number -> {
                    val v = raw.toLong()
                    if (v > 0L) {
                        val isWebKit = k == "last_visit_time" && v > 11_000_000_000_000_000L
                        return normalizeTimestampMs(v, isChromiumWebKit = isWebKit)
                    }
                }
                is String -> {
                    val parsed = parseDateOrEpochMs(raw)
                    if (parsed != null) return parsed
                }
            }
        }
        return System.currentTimeMillis()
    }

    private fun parseHtmlHistory(html: String): List<ImportedHistoryEntry> {
        val out = ArrayList<ImportedHistoryEntry>()
        HTML_ANCHOR_REGEX.findAll(html).forEach { match ->
            val url = decodeHtmlEntities(match.groupValues[1].trim())
            if (!isValidHttpUrl(url)) return@forEach
            val attrs = match.groupValues[2]
            val title = decodeHtmlEntities(
                match.groupValues[3].replace(Regex("<[^>]+>"), "").trim()
            ).ifBlank { url }
            val rawDate = ADD_DATE_REGEX.find(attrs)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            val ts = if (rawDate > 0L) normalizeTimestampMs(rawDate, isChromiumWebKit = false) else System.currentTimeMillis()
            out.add(ImportedHistoryEntry(url = url, title = title, visitedAt = ts, visitCount = 1))
        }
        return out
    }

    private fun parseCsvHistory(csv: String): List<ImportedHistoryEntry> {
        val lines = csv.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return emptyList()

        val firstCols = splitCsvLine(lines.first()).map { it.trim().lowercase(Locale.US) }
        val hasHeader = firstCols.any {
            it == "url" || it == "uri" || it == "link" || it == "address" || it == "title"
        }

        var urlCol = firstCols.indexOfFirst { it == "url" || it == "uri" || it == "link" || it == "address" }
        var titleCol = firstCols.indexOfFirst { it == "title" || it == "name" || it == "page_title" }
        var timeCol = firstCols.indexOfFirst {
            it.contains("time") || it.contains("date") || it.contains("visited") || it == "timestamp"
        }
        val countCol = firstCols.indexOfFirst { it.contains("count") }

        val startRow = if (hasHeader) 1 else 0
        val out = ArrayList<ImportedHistoryEntry>()
        for (rowIdx in startRow until lines.size) {
            val cols = splitCsvLine(lines[rowIdx])
            if (cols.isEmpty()) continue

            val url = if (urlCol in cols.indices) {
                cols[urlCol].trim()
            } else {
                cols.firstOrNull { isValidHttpUrl(it.trim()) }?.trim().orEmpty()
            }
            if (!isValidHttpUrl(url)) continue

            val title = if (titleCol in cols.indices && cols[titleCol].isNotBlank()) {
                cols[titleCol].trim()
            } else {
                cols.firstOrNull { it.isNotBlank() && it.trim() != url && parseDateOrEpochMs(it) == null }?.trim()
                    ?: url
            }

            val ts = if (timeCol in cols.indices) {
                parseDateOrEpochMs(cols[timeCol]) ?: System.currentTimeMillis()
            } else {
                System.currentTimeMillis()
            }
            val count = if (countCol in cols.indices) {
                cols[countCol].trim().toIntOrNull()?.coerceAtLeast(1) ?: 1
            } else 1

            out.add(ImportedHistoryEntry(url = url, title = title, visitedAt = ts, visitCount = count))
        }
        return out
    }

    private fun parsePlainUrls(text: String): List<ImportedHistoryEntry> {
        val now = System.currentTimeMillis()
        val out = ArrayList<ImportedHistoryEntry>()
        URL_LINE_REGEX.findAll(text).forEach { match ->
            val url = match.value.trimEnd('.', ',', ';', ')', ']')
            if (isValidHttpUrl(url)) {
                out.add(ImportedHistoryEntry(url = url, title = url, visitedAt = now, visitCount = 1))
            }
        }
        return out
    }

    internal fun normalizeTimestampMs(raw: Long, isChromiumWebKit: Boolean): Long {
        if (raw <= 0L) return System.currentTimeMillis()
        // Chromium SQLite stores microseconds since 1601-01-01 (~13_300_000_000_000_000)
        if (isChromiumWebKit || raw > 10_000_000_000_000_000L) {
            val converted = (raw / 1000L) - WEBKIT_EPOCH_OFFSET_MS
            if (converted in 946_684_800_000L..4_102_444_800_000L) return converted
        }
        return when {
            // Unix microseconds (Chrome Takeout `time_usec` & Firefox `places.sqlite`: ~1_700_000_000_000_000)
            raw > 100_000_000_000_000L -> raw / 1000L
            // Unix milliseconds (~1_700_000_000_000)
            raw > 100_000_000_000L -> raw
            // Unix seconds (~1_700_000_000)
            raw > 100_000_000L -> raw * 1000L
            else -> System.currentTimeMillis()
        }
    }

    internal fun parseDateOrEpochMs(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        trimmed.toDoubleOrNull()?.toLong()?.let { num ->
            if (num > 100_000_000L) return normalizeTimestampMs(num, isChromiumWebKit = false)
        }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy/MM/dd HH:mm:ss",
            "MM/dd/yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm:ss",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    if (pattern.endsWith("'Z'")) timeZone = TimeZone.getTimeZone("UTC")
                }.parse(trimmed)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    internal fun splitCsvLine(line: String): List<String> {
        val result = ArrayList<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.setLength(0)
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    private fun csvEscape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
    }

    private fun isValidHttpUrl(url: String): Boolean {
        return url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
    }

    private fun dedupeEntries(entries: List<ImportedHistoryEntry>): List<ImportedHistoryEntry> {
        val byUrl = LinkedHashMap<String, ImportedHistoryEntry>(entries.size)
        for (entry in entries) {
            val prev = byUrl[entry.url]
            if (prev == null) {
                byUrl[entry.url] = entry
            } else {
                byUrl[entry.url] = ImportedHistoryEntry(
                    url = entry.url,
                    title = if (prev.title != prev.url) prev.title else entry.title,
                    visitedAt = maxOf(prev.visitedAt, entry.visitedAt),
                    visitCount = prev.visitCount + entry.visitCount
                )
            }
        }
        return byUrl.values.toList()
    }
}
