package com.racikode.browser.adblock

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackingParamStripperTest {

    @Test
    fun stripsTrackingParamsWhilePreservingFunctionalParamsAndFragment() {
        val dirty = "https://example.com/watch?v=abc123&utm_source=x&utm_medium=social&fbclid=IwAR999#t=42"
        val clean = TrackingParamStripper.strip(dirty)
        assertEquals("https://example.com/watch?v=abc123#t=42", clean)
    }

    @Test
    fun stripsAllParamsCleanlyWithoutTrailingQuestionMark() {
        val dirty = "https://blog.example.org/post?gclid=12345&igshid=xyz"
        val clean = TrackingParamStripper.strip(dirty)
        assertEquals("https://blog.example.org/post", clean)
    }

    @Test
    fun preservesNormalUrlsUntouched() {
        val normal = "https://github.com/fueledbykopi/racikode-brow?tab=readme-ov-file"
        assertEquals(normal, TrackingParamStripper.strip(normal))
    }
}
