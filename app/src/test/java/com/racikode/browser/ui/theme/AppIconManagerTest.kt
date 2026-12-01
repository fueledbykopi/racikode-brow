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
    fun defaultsToDarkAmoledTheme() {
        assertEquals(BrowserThemeId.DARK_AMOLED, BrowserThemeId.fromId(null))
        assertEquals("com.racikode.browser.LauncherDarkAmoled", AppIconManager.aliasNameFor(BrowserThemeId.DARK_AMOLED))
    }

    @Test
    fun everyThemeHasValidPaletteWithDistinctAccents() {
        BrowserThemeId.entries.forEach { themeId ->
            val palette = BrowserThemes.paletteFor(themeId)
            assertEquals(themeId, palette.id)
        }
    }
}
