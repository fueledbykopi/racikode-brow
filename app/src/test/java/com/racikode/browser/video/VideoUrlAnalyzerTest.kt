package com.racikode.browser.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoUrlAnalyzerTest {

    @Test
    fun detectsDirectVideoAndStreamingUrls() {
        assertTrue(VideoUrlAnalyzer.isCandidateVideoRequest("https://cdn.example.com/videos/movie_1080p.mp4"))
        assertTrue(VideoUrlAnalyzer.isCandidateVideoRequest("https://cdn.example.com/clip.webm?token=abc"))
        assertTrue(VideoUrlAnalyzer.isCandidateVideoRequest("https://stream.example.com/live/master.m3u8"))
        assertTrue(VideoUrlAnalyzer.isCandidateVideoRequest("https://stream.example.com/vod/manifest.mpd"))
        assertTrue(VideoUrlAnalyzer.isCandidateVideoRequest("https://rr1.googlevideo.com/videoplayback?itag=22&mime=video%2Fmp4"))
        assertTrue(VideoUrlAnalyzer.isCandidateVideoRequest("https://video.twimg.com/ext_tw_video/12345/pu/vid/720x1280/abc.mp4"))
        assertTrue(VideoUrlAnalyzer.isCandidateVideoRequest("https://cdn.example.com/stream/12345", acceptHeader = "video/mp4"))
    }

    @Test
    fun rejectsNonVideoAssetsAndTinySegments() {
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://example.com/app.js"))
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://example.com/styles.css"))
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://example.com/poster.jpg"))
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://cdn.example.com/hls/seg_0001.ts"))
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://cdn.example.com/hls/chunk-42.ts"))
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://cdn.example.com/dash/video_12.m4s"))
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://cdn.example.com/dash/init.mp4"))
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://rr1.googlevideo.com/videoplayback?mime=audio%2Fmp4"))
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("blob:https://example.com/abc-123"))
    }

    @Test
    fun deduplicatesEphemeralRangeParams() {
        val a = VideoUrlAnalyzer.normalizeDedupeKey("https://cdn.example.com/videoplayback?id=99&itag=22&range=0-65535&rn=1")
        val b = VideoUrlAnalyzer.normalizeDedupeKey("https://cdn.example.com/videoplayback?itag=22&id=99&range=65536-131071&rn=2")
        val c = VideoUrlAnalyzer.normalizeDedupeKey("https://cdn.example.com/videoplayback?id=99&itag=18&range=0-65535")
        assertEquals(a, b)
        assertTrue(a != c)
    }

    @Test
    fun infersQualityFromDimensionsAndUrl() {
        assertEquals("1080p", VideoUrlAnalyzer.inferQualityLabel("https://cdn.example.com/v.mp4", width = 1920, height = 1080))
        assertEquals("2160p (4K)", VideoUrlAnalyzer.inferQualityLabel("https://cdn.example.com/v.mp4", width = 3840, height = 2160))
        assertEquals("720p", VideoUrlAnalyzer.inferQualityLabel("https://cdn.example.com/clip_720p.mp4"))
        assertEquals("720p", VideoUrlAnalyzer.inferQualityLabel("https://video.twimg.com/vid/720x1280/abc.mp4"))
        assertEquals("HD", VideoUrlAnalyzer.inferQualityLabel("https://cdn.example.com/media/hd/clip.mp4"))
    }

    @Test
    fun parsesHlsMasterPlaylistVariantsSortedByResolution() {
        val master = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360,CODECS="avc1.4d401f"
            low/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=4500000,RESOLUTION=1920x1080,CODECS="avc1.640028"
            high/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2200000,RESOLUTION=1280x720
            https://alt.cdn.example.com/720p.m3u8
        """.trimIndent()

        val variants = VideoUrlAnalyzer.parseHlsMasterPlaylist("https://cdn.example.com/vod/master.m3u8", master)
        assertEquals(3, variants.size)
        assertEquals("1080p", variants[0].qualityLabel)
        assertEquals("https://cdn.example.com/vod/high/index.m3u8", variants[0].url)
        assertEquals("720p", variants[1].qualityLabel)
        assertEquals("https://alt.cdn.example.com/720p.m3u8", variants[1].url)
        assertEquals("360p", variants[2].qualityLabel)
    }

    @Test
    fun parsesHlsMediaPlaylistSegmentsKeyAndDuration() {
        val media = """
            #EXTM3U
            #EXT-X-TARGETDURATION:6
            #EXT-X-MEDIA-SEQUENCE:10
            #EXT-X-KEY:METHOD=AES-128,URI="keys/enc.key",IV=0x00000000000000000000000000000001
            #EXTINF:6.0,
            seg_10.ts
            #EXTINF:5.5,
            seg_11.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        val parsed = VideoUrlAnalyzer.parseHlsMediaPlaylist("https://cdn.example.com/hls/playlist.m3u8", media)
        assertEquals(2, parsed.segments.size)
        assertEquals("https://cdn.example.com/hls/seg_10.ts", parsed.segments[0])
        assertEquals(10L, parsed.mediaSequence)
        assertEquals(11.5, parsed.totalDurationSec, 0.01)
        assertNotNull(parsed.keyInfo)
        assertTrue(parsed.keyInfo!!.isAes128)
        assertFalse(parsed.keyInfo!!.isUnsupportedDrm)
        assertEquals("https://cdn.example.com/hls/keys/enc.key", parsed.keyInfo!!.uri)
    }

    @Test
    fun flagsSampleAesDrmAsUnsupported() {
        val drmPlaylist = """
            #EXTM3U
            #EXT-X-KEY:METHOD=SAMPLE-AES,URI="skd://license.example.com"
            #EXTINF:4.0,
            seg1.ts
        """.trimIndent()
        val parsed = VideoUrlAnalyzer.parseHlsMediaPlaylist("https://cdn.example.com/drm.m3u8", drmPlaylist)
        assertNotNull(parsed.keyInfo)
        assertTrue(parsed.keyInfo!!.isUnsupportedDrm)
    }

    @Test
    fun ranksAndRecommendsBestDownloadableVideo() {
        val lowHls = DetectedVideo(
            id = "1",
            dedupeKey = "k1",
            tabId = "t1",
            pageUrl = "https://example.com",
            url = "https://cdn.example.com/480p.m3u8",
            title = "Sample",
            fileName = "Sample_480p.ts",
            mimeType = "video/mp2t",
            format = VideoFormat.HLS,
            qualityLabel = "480p",
            height = 480
        )
        val hdMp4 = DetectedVideo(
            id = "2",
            dedupeKey = "k2",
            tabId = "t1",
            pageUrl = "https://example.com",
            url = "https://cdn.example.com/1080p.mp4",
            title = "Sample",
            fileName = "Sample_1080p.mp4",
            mimeType = "video/mp4",
            format = VideoFormat.MP4,
            qualityLabel = "1080p",
            height = 1080,
            sizeBytes = 42_000_000L
        )
        val dashOnly = DetectedVideo(
            id = "3",
            dedupeKey = "k3",
            tabId = "t1",
            pageUrl = "https://example.com",
            url = "https://cdn.example.com/manifest.mpd",
            title = "Sample",
            fileName = "Sample.mpd",
            mimeType = "application/dash+xml",
            format = VideoFormat.DASH
        )

        val ranked = VideoUrlAnalyzer.rankAndRecommend(listOf(dashOnly, lowHls, hdMp4))
        assertEquals("2", ranked[0].id)
        assertTrue(ranked[0].isRecommended)
        assertFalse(ranked[1].isRecommended)
        assertFalse(ranked[2].isRecommended)
    }

    @Test
    fun buildsCleanSuggestedFileName() {
        val name = VideoUrlAnalyzer.buildSuggestedFileName(
            pageTitle = "Awesome Nature Clip: 4K! - YouTube",
            videoTitle = "",
            qualityLabel = "1080p",
            format = VideoFormat.MP4,
            url = "https://cdn.example.com/video.mp4"
        )
        assertEquals("Awesome Nature Clip 4K!_1080p.mp4", name)
    }

    @Test
    fun cleansRangeParamsAndExtractsOriginForVideoDownloads() {
        val cleaned = VideoUrlAnalyzer.cleanDownloadUrl(
            "https://rr1.googlevideo.com/videoplayback?itag=18&range=0-65535&rn=3&rbuf=1000&expire=99999"
        )
        assertEquals("https://rr1.googlevideo.com/videoplayback?itag=18&expire=99999", cleaned)
        assertEquals("https://www.example.com", VideoUrlAnalyzer.extractOrigin("https://www.example.com/watch?v=123"))
        assertEquals(VideoFormat.HLS, VideoUrlAnalyzer.inferFormat("https://cdn.example.com/stream/123", VideoFormat.HLS.defaultMimeType))
    }

    @Test
    fun rejectsEmbedPagesHtmlErrorBodiesAndSubtitlePlaylists() {
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://www.youtube.com/embed/dQw4w9WgXcQ"))
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://player.vimeo.com/video/123456"))
        assertFalse(VideoUrlAnalyzer.isCandidateVideoRequest("https://example.com/api/track?type=video&event=start"))
        assertTrue(VideoUrlAnalyzer.looksLikeHtmlOrErrorText("<!DOCTYPE html><html><body>403</body></html>".toByteArray()))
        assertTrue(VideoUrlAnalyzer.looksLikeHtmlOrErrorText("""{"error":"forbidden"}""".toByteArray()))

        // Valid MP4 ftyp header
        val mp4Header = byteArrayOf(0x00, 0x00, 0x00, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'm'.code.toByte(), 'p'.code.toByte(), '4'.code.toByte(), '2'.code.toByte())
        assertTrue(VideoUrlAnalyzer.isKnownVideoMagicBytes(mp4Header))
        assertFalse(VideoUrlAnalyzer.looksLikeHtmlOrErrorText(mp4Header))

        // Subtitle playlist detected as non-video track
        val vttPlaylist = """
            #EXTM3U
            #EXTINF:5.0,
            sub_01.vtt
        """.trimIndent()
        assertTrue(VideoUrlAnalyzer.parseHlsMediaPlaylist("https://cdn.example.com/subs.m3u8", vttPlaylist).isNonVideoTrack)

        // Byte-range HLS parsing
        val byteRangePlaylist = """
            #EXTM3U
            #EXT-X-MAP:URI="video.mp4",BYTERANGE="720@0"
            #EXTINF:6.0,
            #EXT-X-BYTERANGE:120000@720
            video.mp4
            #EXTINF:6.0,
            #EXT-X-BYTERANGE:130000
            video.mp4
        """.trimIndent()
        val br = VideoUrlAnalyzer.parseHlsMediaPlaylist("https://cdn.example.com/hls/v.m3u8", byteRangePlaylist)
        assertEquals(720L, br.initMapByteRangeLength)
        assertEquals(2, br.segmentEntries.size)
        assertEquals(120000L, br.segmentEntries[0].byteRangeLength)
        assertEquals(720L, br.segmentEntries[0].byteRangeOffset)
        assertEquals(130000L, br.segmentEntries[1].byteRangeLength)
        assertEquals(120720L, br.segmentEntries[1].byteRangeOffset)
    }

    @Test
    fun extractsYouTubeVideoIdFromAllUrlFormats() {
        assertEquals("dQw4w9WgXcQ", YouTubeVideoExtractor.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeVideoExtractor.extractVideoId("https://m.youtube.com/watch?v=dQw4w9WgXcQ&t=42s"))
        assertEquals("jNQXAC9IVRw", YouTubeVideoExtractor.extractVideoId("https://youtube.com/shorts/jNQXAC9IVRw?feature=share"))
        assertEquals("aqz-KE-bpKQ", YouTubeVideoExtractor.extractVideoId("https://youtu.be/aqz-KE-bpKQ"))
        assertEquals(null, YouTubeVideoExtractor.extractVideoId("https://example.com/watch?v=dQw4w9WgXcQ"))
    }
}
