package com.racikode.browser.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserHistoryPortabilityTest {

    @Test
    fun parsesChromeAndBraveTakeoutJson() {
        val chromeJson = """
            {
              "Browser History": [
                {
                  "title": "GitHub",
                  "url": "https://github.com/fueledbykopi/racikode-brow",
                  "time_usec": 1700000000000000
                },
                {
                  "title": "YouTube",
                  "url": "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
                  "time_usec": 1700001000000000
                }
              ]
            }
        """.trimIndent()

        val result = BrowserHistoryPortability.parseHistoryText(chromeJson)
        assertEquals(2, result.entries.size)
        assertEquals("GitHub", result.entries[0].title)
        assertEquals(1_700_000_000_000L, result.entries[0].visitedAt)
        assertEquals("https://m.youtube.com/watch?v=dQw4w9WgXcQ", result.entries[1].url)
    }

    @Test
    fun parsesFirefoxJsonPlacesTree() {
        val firefoxJson = """
            {
              "title": "",
              "children": [
                {
                  "title": "Mozilla Docs",
                  "uri": "https://developer.mozilla.org/",
                  "lastModified": 1710000000000000
                },
                {
                  "title": "Subfolder",
                  "children": [
                    {
                      "title": "Wikipedia",
                      "uri": "https://id.wikipedia.org/",
                      "dateAdded": 1710005000000000
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = BrowserHistoryPortability.parseHistoryText(firefoxJson)
        assertEquals(2, result.entries.size)
        assertEquals("Mozilla Docs", result.entries[0].title)
        assertEquals(1_710_000_000_000L, result.entries[0].visitedAt)
        assertEquals("https://id.wikipedia.org/", result.entries[1].url)
    }

    @Test
    fun parsesQuotedCsvAndHtmlExports() {
        val csv = listOf(
            "url,title,visit_time,visit_count",
            "\"https://example.com/a\",\"Hello, \"\"World\"\"\",2025-05-01T12:00:00Z,3",
            "https://example.com/b,Simple Page,1700000000,1"
        ).joinToString("\n")

        val csvRes = BrowserHistoryPortability.parseHistoryText(csv)
        assertEquals(2, csvRes.entries.size)
        assertEquals("Hello, \"World\"", csvRes.entries[0].title)
        assertEquals(3, csvRes.entries[0].visitCount)
        assertEquals(1_700_000_000_000L, csvRes.entries[1].visitedAt)

        val html = """
            <!DOCTYPE NETSCAPE-Bookmark-file-1>
            <DL><p>
              <DT><A HREF="https://brave.com/" ADD_DATE="1705000000">Brave &amp; Browser</A>
            </DL>
        """.trimIndent()

        val htmlRes = BrowserHistoryPortability.parseHistoryText(html)
        assertEquals(1, htmlRes.entries.size)
        assertEquals("Brave & Browser", htmlRes.entries[0].title)
        assertEquals(1_705_000_000_000L, htmlRes.entries[0].visitedAt)
    }

    @Test
    fun normalizesWebKit1601Timestamps() {
        // 2023-11-14T22:13:20Z = 1_700_000_000_000 ms -> WebKit microseconds = (1700000000000 + 11644473600000) * 1000
        val webkitMicros = (1_700_000_000_000L + 11_644_473_600_000L) * 1000L
        assertEquals(
            1_700_000_000_000L,
            BrowserHistoryPortability.normalizeTimestampMs(webkitMicros, isChromiumWebKit = true)
        )
    }

    @Test
    fun roundTripsExportJsonAndCsvLosslessly() {
        val items = listOf(
            HistoryItem(1L, "Google", "https://www.google.com/", 1_720_000_000_000L, 5),
            HistoryItem(2L, "News, Daily", "https://news.ycombinator.com/", 1_720_001_000_000L, 2)
        )

        val exportedJson = BrowserHistoryPortability.exportToJson(items)
        val fromJson = BrowserHistoryPortability.parseHistoryText(exportedJson)
        assertEquals(2, fromJson.entries.size)
        assertEquals("https://www.google.com/", fromJson.entries[0].url)
        assertEquals(5, fromJson.entries[0].visitCount)

        val exportedCsv = BrowserHistoryPortability.exportToCsv(items)
        assertTrue(exportedCsv.contains("\"News, Daily\""))
        val fromCsv = BrowserHistoryPortability.parseHistoryText(exportedCsv)
        assertEquals(2, fromCsv.entries.size)
        assertEquals("News, Daily", fromCsv.entries[1].title)
    }
}
