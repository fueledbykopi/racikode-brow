package com.racikode.browser.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoExtractorConfigUpdaterTest {

    @Test
    fun parsesRemoteExtractorManifestJson() {
        val sampleJson = """
            {
              "version": "2026.12.25",
              "youtubeClients": [
                {
                  "clientName": "ANDROID_VR",
                  "clientVersion": "1.62.27",
                  "clientIdHeader": "28",
                  "userAgent": "com.google.android.apps.youtube.vr.oculus/1.62.27",
                  "extraClientJson": "\"deviceMake\":\"Oculus\",",
                  "preferHls": false,
                  "sendReferer": false
                },
                {
                  "clientName": "IOS",
                  "clientVersion": "20.14.2",
                  "clientIdHeader": "5",
                  "userAgent": "com.google.ios.youtube/20.14.2",
                  "preferHls": true,
                  "sendReferer": false
                }
              ],
              "extraVideoPathPatterns": ["tiktokcdn.com/video", "cdninstagram.com/v/"]
            }
        """.trimIndent()

        val parsed = VideoExtractorConfigUpdater.parseConfigJson(sampleJson)
        assertNotNull(parsed)
        assertEquals("2026.12.25", parsed!!.version)
        assertEquals(2, parsed.youtubeClients.size)
        assertEquals("ANDROID_VR", parsed.youtubeClients[0].clientName)
        assertTrue(parsed.youtubeClients[1].preferHls)
        assertTrue(parsed.extraVideoPathPatterns.contains("tiktokcdn.com/video"))
    }

    @Test
    fun defaultConfigHasMultipleYouTubeClients() {
        val def = VideoExtractorConfigUpdater.DefaultConfig
        assertTrue(def.youtubeClients.size >= 4)
        assertEquals("ANDROID_VR", def.youtubeClients.first().clientName)
    }
}
