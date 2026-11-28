package com.racikode.browser.download

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadChunkPlannerTest {

    @Test
    fun splitsLargeFileAcrossRequestedThreads() {
        val chunks = DownloadChunkPlanner.planChunks(
            downloadId = "dl1",
            totalBytes = 10L * 1024L * 1024L,
            requestedThreads = 8,
            supportsRanges = true
        )
        assertEquals(8, chunks.size)
        assertEquals(0L, chunks.first().startByte)
        assertEquals(10L * 1024L * 1024L - 1L, chunks.last().endByte)
    }

    @Test
    fun fallsBackToSingleChunkWhenRangeUnsupported() {
        val chunks = DownloadChunkPlanner.planChunks(
            downloadId = "dl2",
            totalBytes = 10L * 1024L * 1024L,
            requestedThreads = 8,
            supportsRanges = false
        )
        assertEquals(1, chunks.size)
        assertEquals(0L, chunks[0].startByte)
        assertEquals(10L * 1024L * 1024L - 1L, chunks[0].endByte)
    }

    @Test
    fun parsesContentDispositionAndFormatsMetrics() {
        assertEquals(
            "racikode-release.apk",
            DownloadChunkPlanner.parseContentDisposition("attachment; filename=\"racikode-release.apk\"")
        )
        assertEquals(
            "laporan tahunan.pdf",
            DownloadChunkPlanner.parseContentDisposition("attachment; filename*=UTF-8''laporan%20tahunan.pdf")
        )
        assertEquals("1.50 MB/s", DownloadChunkPlanner.formatSpeed(1572864L))
        assertEquals("2m 5s", DownloadChunkPlanner.formatEta(125L))
    }
}
