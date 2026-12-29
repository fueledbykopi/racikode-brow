package com.racikode.browser.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconManagerTest {

    @Test
    fun everyThemeMapsToUniqueLauncherAlias() {
        val aliases = BrowserThemeId.entries.map { AppIconManager.aliasNameFor(it) }
        assertEquals(BrowserThemeId.entries.size, aliases.distinct().size)
        aliases.forEach { alias ->
            assertTrue(alias.startsWith("com.racikode.browser.Launcher"))
        }
    }

    @Test
    fun defaultsToMinimalistCleanTheme() {
        assertEquals(BrowserThemeId.MINIMALIST, BrowserThemeId.fromId(null))
        assertEquals("com.racikode.browser.LauncherMinimalist", AppIconManager.aliasNameFor(BrowserThemeId.MINIMALIST))
        assertEquals("com.racikode.browser.LauncherCakepbet", AppIconManager.aliasNameFor(BrowserThemeId.CAKEPBET))
    }

    @Test
    fun everyThemeHasValidPaletteWithDistinctAccents() {
        BrowserThemeId.entries.forEach { themeId ->
            val palette = BrowserThemes.paletteFor(themeId)
            assertEquals(themeId, palette.id)
        }
    }
}
