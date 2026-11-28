package com.racikode.browser.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ThemeMotif {
    FROST,
    AMOLED,
    VICE_SUNSET,
    BLUEPRINT_GRID,
    CYBER_HUD,
    RETRO_SCANLINES,
    GOLD_LUXURY
}

enum class BrowserThemeId(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val badgeTag: String
) {
    IOS_LIGHT("ios_light", "Safari Glass", "iOS Liquid Frost Light", "iOS"),
    DARK_AMOLED("dark_amoled", "Dark AMOLED", "True 0x000000 Battery Saver", "OLED"),
    GTA6("gta6", "GTA 6 Vice", "Leonida Neon Sunset & Palm", "VI"),
    TECH("tech", "Tech Blueprint", "Precision Cyan Matrix HUD", "DEV"),
    CYBERPUNK("cyberpunk", "Cyberpunk 2077", "High-Voltage Yellow & Magenta", "2077"),
    RETRO("retro", "Retro Arcade", "80s Synthwave & Amber CRT", "80S"),
    THE_MAN("the_man", "The Man", "Executive Obsidian & 24K Gold", "VIP");

    companion object {
        fun fromId(id: String?): BrowserThemeId {
            return entries.firstOrNull { it.id == id } ?: DARK_AMOLED
        }
    }
}

data class BrowserThemePalette(
    val id: BrowserThemeId,
    val isDark: Boolean,
    val motif: ThemeMotif,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassPill: Color,
    val glassBorder: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val tertiaryAccent: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val gradientTop: Color,
    val gradientMid: Color,
    val gradientBottom: Color,
    val privatePill: Color,
    val shieldGreen: Color,
    val dangerRed: Color,
    val pillCornerRadius: Dp = 26.dp,
    val cardCornerRadius: Dp = 20.dp
)

object BrowserThemes {

    val IosLight = BrowserThemePalette(
        id = BrowserThemeId.IOS_LIGHT,
        isDark = false,
        motif = ThemeMotif.FROST,
        background = Color(0xFFF2F4F8),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFF9FAFC),
        glassPill = Color(0xE8FFFFFF),
        glassBorder = Color(0x40A6B4C8),
        primaryAccent = Color(0xFF007AFF),
        secondaryAccent = Color(0xFF5AC8FA),
        tertiaryAccent = Color(0xFF5856D6),
        onBackground = Color(0xFF0B0E14),
        onSurface = Color(0xFF141820),
        onSurfaceMuted = Color(0xFF636E80),
        gradientTop = Color(0xFFEAF2FF),
        gradientMid = Color(0xFFF4F6FB),
        gradientBottom = Color(0xFFECEFF6),
        privatePill = Color(0xE81E2028),
        shieldGreen = Color(0xFF28CD41),
        dangerRed = Color(0xFFFF3B30)
    )

    val DarkAmoled = BrowserThemePalette(
        id = BrowserThemeId.DARK_AMOLED,
        isDark = true,
        motif = ThemeMotif.AMOLED,
        background = Color(0xFF000000),
        surface = Color(0xFF090A0D),
        surfaceElevated = Color(0xFF13151B),
        glassPill = Color(0xEB0E1015),
        glassBorder = Color(0x2EFFFFFF),
        primaryAccent = Color(0xFF0A84FF),
        secondaryAccent = Color(0xFF64D2FF),
        tertiaryAccent = Color(0xFF30D158),
        onBackground = Color(0xFFF5F7FA),
        onSurface = Color(0xFFEDEFF3),
        onSurfaceMuted = Color(0xFF8E95A3),
        gradientTop = Color(0xFF000000),
        gradientMid = Color(0xFF05070B),
        gradientBottom = Color(0xFF000000),
        privatePill = Color(0xEB1A1424),
        shieldGreen = Color(0xFF30D158),
        dangerRed = Color(0xFFFF453A)
    )

    val Gta6 = BrowserThemePalette(
        id = BrowserThemeId.GTA6,
        isDark = true,
        motif = ThemeMotif.VICE_SUNSET,
        background = Color(0xFF0E0817),
        surface = Color(0xFF180F26),
        surfaceElevated = Color(0xFF241738),
        glassPill = Color(0xE81E1230),
        glassBorder = Color(0x66FF55B8),
        primaryAccent = Color(0xFFFF4DA6),
        secondaryAccent = Color(0xFF35E0FF),
        tertiaryAccent = Color(0xFFFF9F43),
        onBackground = Color(0xFFFFF4FA),
        onSurface = Color(0xFFFBE9F4),
        onSurfaceMuted = Color(0xFFC39EC0),
        gradientTop = Color(0xFF2B103A),
        gradientMid = Color(0xFF190C29),
        gradientBottom = Color(0xFF0D0816),
        privatePill = Color(0xE82A102B),
        shieldGreen = Color(0xFF35E0FF),
        dangerRed = Color(0xFFFF4E6A)
    )

    val Tech = BrowserThemePalette(
        id = BrowserThemeId.TECH,
        isDark = true,
        motif = ThemeMotif.BLUEPRINT_GRID,
        background = Color(0xFF040B14),
        surface = Color(0xFF091626),
        surfaceElevated = Color(0xFF0F2136),
        glassPill = Color(0xEA081524),
        glassBorder = Color(0x5C00E5FF),
        primaryAccent = Color(0xFF00E5FF),
        secondaryAccent = Color(0xFF2979FF),
        tertiaryAccent = Color(0xFF00FFA3),
        onBackground = Color(0xFFE6F8FF),
        onSurface = Color(0xFFD8F3FF),
        onSurfaceMuted = Color(0xFF7CA7C2),
        gradientTop = Color(0xFF071A2F),
        gradientMid = Color(0xFF05101D),
        gradientBottom = Color(0xFF030810),
        privatePill = Color(0xEA0E182B),
        shieldGreen = Color(0xFF00FFA3),
        dangerRed = Color(0xFFFF5370),
        pillCornerRadius = 18.dp,
        cardCornerRadius = 14.dp
    )

    val Cyberpunk = BrowserThemePalette(
        id = BrowserThemeId.CYBERPUNK,
        isDark = true,
        motif = ThemeMotif.CYBER_HUD,
        background = Color(0xFF0B0A10),
        surface = Color(0xFF14121E),
        surfaceElevated = Color(0xFF1E1A2D),
        glassPill = Color(0xED151221),
        glassBorder = Color(0x80FCEE09),
        primaryAccent = Color(0xFFFCEE09),
        secondaryAccent = Color(0xFF00F0FF),
        tertiaryAccent = Color(0xFFFF0055),
        onBackground = Color(0xFFFAF9E8),
        onSurface = Color(0xFFF2F0DC),
        onSurfaceMuted = Color(0xFFA7A2C2),
        gradientTop = Color(0xFF1F122B),
        gradientMid = Color(0xFF110E1B),
        gradientBottom = Color(0xFF09080E),
        privatePill = Color(0xED240E1D),
        shieldGreen = Color(0xFF00F0FF),
        dangerRed = Color(0xFFFF0055),
        pillCornerRadius = 14.dp,
        cardCornerRadius = 12.dp
    )

    val Retro = BrowserThemePalette(
        id = BrowserThemeId.RETRO,
        isDark = true,
        motif = ThemeMotif.RETRO_SCANLINES,
        background = Color(0xFF140D1B),
        surface = Color(0xFF1F152B),
        surfaceElevated = Color(0xFF2B1E3B),
        glassPill = Color(0xEC211530),
        glassBorder = Color(0x66FF9E2C),
        primaryAccent = Color(0xFFFF9E2C),
        secondaryAccent = Color(0xFFFF3CAC),
        tertiaryAccent = Color(0xFF56F0C8),
        onBackground = Color(0xFFFFF3DF),
        onSurface = Color(0xFFFCE9CA),
        onSurfaceMuted = Color(0xFFC29DBB),
        gradientTop = Color(0xFF331838),
        gradientMid = Color(0xFF1F122A),
        gradientBottom = Color(0xFF120B18),
        privatePill = Color(0xEC2B132C),
        shieldGreen = Color(0xFF56F0C8),
        dangerRed = Color(0xFFFF4B6E),
        pillCornerRadius = 16.dp,
        cardCornerRadius = 14.dp
    )

    val TheMan = BrowserThemePalette(
        id = BrowserThemeId.THE_MAN,
        isDark = true,
        motif = ThemeMotif.GOLD_LUXURY,
        background = Color(0xFF090807),
        surface = Color(0xFF12100E),
        surfaceElevated = Color(0xFF1B1814),
        glassPill = Color(0xEE14110E),
        glassBorder = Color(0x66D4AF37),
        primaryAccent = Color(0xFFD4AF37),
        secondaryAccent = Color(0xFFF3E5AB),
        tertiaryAccent = Color(0xFFB8860B),
        onBackground = Color(0xFFFAF6EC),
        onSurface = Color(0xFFF2EBDC),
        onSurfaceMuted = Color(0xFFA89C85),
        gradientTop = Color(0xFF1D1810),
        gradientMid = Color(0xFF100E0B),
        gradientBottom = Color(0xFF070605),
        privatePill = Color(0xEE1C1610),
        shieldGreen = Color(0xFFD4AF37),
        dangerRed = Color(0xFFE05252),
        pillCornerRadius = 22.dp,
        cardCornerRadius = 18.dp
    )

    fun paletteFor(id: BrowserThemeId): BrowserThemePalette = when (id) {
        BrowserThemeId.IOS_LIGHT -> IosLight
        BrowserThemeId.DARK_AMOLED -> DarkAmoled
        BrowserThemeId.GTA6 -> Gta6
        BrowserThemeId.TECH -> Tech
        BrowserThemeId.CYBERPUNK -> Cyberpunk
        BrowserThemeId.RETRO -> Retro
        BrowserThemeId.THE_MAN -> TheMan
    }
}

val LocalBrowserTheme = staticCompositionLocalOf { BrowserThemes.DarkAmoled }

@Composable
fun RacikodeTheme(
    themeId: BrowserThemeId,
    content: @Composable () -> Unit
) {
    val palette = BrowserThemes.paletteFor(themeId)
    val materialColors = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primaryAccent,
            secondary = palette.secondaryAccent,
            tertiary = palette.tertiaryAccent,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.surfaceElevated,
            onPrimary = if (palette.id == BrowserThemeId.CYBERPUNK || palette.id == BrowserThemeId.THE_MAN || palette.id == BrowserThemeId.TECH) Color(0xFF090A0D) else Color.White,
            onBackground = palette.onBackground,
            onSurface = palette.onSurface,
            onSurfaceVariant = palette.onSurfaceMuted,
            error = palette.dangerRed
        )
    } else {
        lightColorScheme(
            primary = palette.primaryAccent,
            secondary = palette.secondaryAccent,
            tertiary = palette.tertiaryAccent,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.surfaceElevated,
            onPrimary = Color.White,
            onBackground = palette.onBackground,
            onSurface = palette.onSurface,
            onSurfaceVariant = palette.onSurfaceMuted,
            error = palette.dangerRed
        )
    }

    CompositionLocalProvider(LocalBrowserTheme provides palette) {
        MaterialTheme(
            colorScheme = materialColors,
            content = content
        )
    }
}
