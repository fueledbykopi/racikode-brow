package com.racikode.browser.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolbarActionTest {

    @Test
    fun serializesAndParsesCustomToolbarOrder() {
        val custom = listOf(
            ToolbarAction.BACK,
            ToolbarAction.PRIVATE_SWITCH,
            ToolbarAction.EYE_CARE,
            ToolbarAction.TABS,
            ToolbarAction.MORE
        )
        val raw = ToolbarAction.serializeList(custom)
        val parsed = ToolbarAction.parseList(raw)
        assertEquals(custom, parsed)
    }

    @Test
    fun fallsBackToDefaultWhenInvalidOrTooShort() {
        assertEquals(ToolbarAction.DefaultActions, ToolbarAction.parseList(null))
        assertEquals(ToolbarAction.DefaultActions, ToolbarAction.parseList(""))
        assertEquals(ToolbarAction.DefaultActions, ToolbarAction.parseList("back"))
        assertEquals(ToolbarAction.DefaultActions, ToolbarAction.parseList("unknown_action"))
    }

    @Test
    fun defaultsToClassicSafariToolbarWithHomeAndMoreMenu() {
        assertEquals(
            listOf(
                ToolbarAction.BACK,
                ToolbarAction.FORWARD,
                ToolbarAction.HOME,
                ToolbarAction.TABS,
                ToolbarAction.BOOKMARKS,
                ToolbarAction.MORE
            ),
            ToolbarAction.DefaultActions
        )
        assertEquals(SafariBarLayout.TOP, SafariBarLayout.fromId(null))
        // Legacy saved "share" action is stripped cleanly
        assertEquals(
            listOf(ToolbarAction.BACK, ToolbarAction.TABS),
            ToolbarAction.parseList("back,share,tabs")
        )
    }

    @Test
    fun deduplicatesRepeatedActions() {
        val parsed = ToolbarAction.parseList("back,tabs,back,more,tabs")
        assertEquals(
            listOf(ToolbarAction.BACK, ToolbarAction.TABS, ToolbarAction.MORE),
            parsed
        )
    }
}
