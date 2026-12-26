package com.racikode.browser.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Returns guaranteed high-contrast foreground color (crisp dark ink on bright surfaces,
 * pure white on dark surfaces) so button labels & badges are NEVER invisible.
 */
fun contrastColorOn(background: Color): Color {
    return if (background.luminance() > 0.50f) Color(0xFF0A0B0E) else Color.White
}

enum class ThemeMotif {
    CAKEPBET_GLASS,
    SPEED_MODE,
    FROST,
    AMOLED,
    MINIMALIST,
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
    CAKEPBET("cakepbet", "Cakepbet", "iOS Safari Terbaru • Live Frosted Blur Glass", "DEFAULT"),
    SPEED_MODE("speed_mode", "Speed Mode", "Ultra Minimal • RAM Terendah • Tanpa Efek Blur", "FAST"),
    MINIMALIST("minimalist", "Minimalist Clean", "Ultra-Clean Matte Graphite & Pure Frosted Glass", "CLEAN"),
    IOS_LIGHT("ios_light", "Safari Glass", "Crisp Liquid Frost Light & Sapphire", "iOS"),
    DARK_AMOLED("dark_amoled", "Dark AMOLED", "Pure Pitch Black & Electric Blue", "OLED"),
    GTA6("gta6", "GTA 6 Vice", "Leonida Neon Sunset, Magenta & Aqua", "VI"),
    TECH("tech", "Tech Blueprint", "Precision Cyan Matrix & Emerald HUD", "DEV"),
    CYBERPUNK("cyberpunk", "Cyberpunk 2077", "Night City High-Voltage Yellow & Neon", "2077"),
    RETRO("retro", "Retro Arcade", "80s Synthwave Horizon & Warm Amber", "80S"),
    THE_MAN("the_man", "The Man", "Executive Obsidian & 24K Champagne Gold", "VIP");

    companion object {
        fun fromId(id: String?): BrowserThemeId {
            return entries.firstOrNull { it.id == id } ?: CAKEPBET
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
    val iconBackdropTop: Color,
    val iconBackdropBottom: Color,
    val pillCornerRadius: Dp = 26.dp,
    val cardCornerRadius: Dp = 20.dp
) {
    val onPrimaryAccent: Color
        get() = contrastColorOn(primaryAccent)

    val onShieldGreen: Color
        get() = contrastColorOn(shieldGreen)

    val isSpeedMode: Boolean
        get() = id == BrowserThemeId.SPEED_MODE

    val isCakepbet: Boolean
        get() = id == BrowserThemeId.CAKEPBET
}

object BrowserThemes {

    /**
     * Cakepbet (Default): Latest iOS Safari Liquid Glass aesthetic — translucent dark smoky bar
     * with live frosted Gaussian web-content bleed, specular top hairline, and crisp iOS sapphire blue.
     */
    val Cakepbet = BrowserThemePalette(
        id = BrowserThemeId.CAKEPBET,
        isDark = true,
        motif = ThemeMotif.CAKEPBET_GLASS,
        background = Color(0xFF0B0C10),
        surface = Color(0xFF16171D),
        surfaceElevated = Color(0xFF21232C),
        glassPill = Color(0xB8191B23),
        glassBorder = Color(0x36FFFFFF),
        primaryAccent = Color(0xFF0A84FF),
        secondaryAccent = Color(0xFF64D2FF),
        tertiaryAccent = Color(0xFF5E5CE6),
        onBackground = Color(0xFFF5F5F7),
        onSurface = Color(0xFFF5F5F7),
        onSurfaceMuted = Color(0xFFAEAEB2),
        gradientTop = Color(0xFF141824),
        gradientMid = Color(0xFF0D0F15),
        gradientBottom = Color(0xFF090A0E),
        privatePill = Color(0xCC1E1B2E),
        shieldGreen = Color(0xFF30D158),
        dangerRed = Color(0xFFFF453A),
        iconBackdropTop = Color(0xFF0B1E45),
        iconBackdropBottom = Color(0xFF0A84FF),
        pillCornerRadius = 28.dp,
        cardCornerRadius = 22.dp
    )

    /**
     * Speed Mode: Pure flat matte surfaces, zero blur bitmaps, zero transparency/glow layers —
     * engineered for lowest RAM footprint and snappiest frame pacing on every Android device.
     */
    val SpeedMode = BrowserThemePalette(
        id = BrowserThemeId.SPEED_MODE,
        isDark = true,
        motif = ThemeMotif.SPEED_MODE,
        background = Color(0xFF0D0E11),
        surface = Color(0xFF14161A),
        surfaceElevated = Color(0xFF1C1F26),
        glassPill = Color(0xFF181B21),
        glassBorder = Color(0xFF2A2E38),
        primaryAccent = Color(0xFF38BDF8),
        secondaryAccent = Color(0xFF7DD3FC),
        tertiaryAccent = Color(0xFF94A3B8),
        onBackground = Color(0xFFF3F4F6),
        onSurface = Color(0xFFF3F4F6),
        onSurfaceMuted = Color(0xFF9CA3AF),
        gradientTop = Color(0xFF0D0E11),
        gradientMid = Color(0xFF0D0E11),
        gradientBottom = Color(0xFF0D0E11),
        privatePill = Color(0xFF1D1A28),
        shieldGreen = Color(0xFF22C55E),
        dangerRed = Color(0xFFEF4444),
        iconBackdropTop = Color(0xFF0F172A),
        iconBackdropBottom = Color(0xFF0284C7),
        pillCornerRadius = 18.dp,
        cardCornerRadius = 14.dp
    )

    val IosLight = BrowserThemePalette(
        id = BrowserThemeId.IOS_LIGHT,
        isDark = false,
        motif = ThemeMotif.FROST,
        background = Color(0xFFEEF3F9),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFF6F9FD),
        glassPill = Color(0xECFFFFFF),
        glassBorder = Color(0x4A94A8C4),
        primaryAccent = Color(0xFF0066FF),
        secondaryAccent = Color(0xFF2CC5FF),
        tertiaryAccent = Color(0xFF6366F1),
        onBackground = Color(0xFF0A0F1A),
        onSurface = Color(0xFF111827),
        onSurfaceMuted = Color(0xFF5B677D),
        gradientTop = Color(0xFFDCEBFF),
        gradientMid = Color(0xFFF1F5FB),
        gradientBottom = Color(0xFFE7EEF8),
        privatePill = Color(0xF01B1B24),
        shieldGreen = Color(0xFF16A34A),
        dangerRed = Color(0xFFEF4444),
        iconBackdropTop = Color(0xFF0D2B6B),
        iconBackdropBottom = Color(0xFF28C8FF)
    )

    val DarkAmoled = BrowserThemePalette(
        id = BrowserThemeId.DARK_AMOLED,
        isDark = true,
        motif = ThemeMotif.AMOLED,
        background = Color(0xFF000000),
        surface = Color(0xFF0B0D12),
        surfaceElevated = Color(0xFF151922),
        glassPill = Color(0xEE0D1017),
        glassBorder = Color(0x3B94B8FF),
        primaryAccent = Color(0xFF2B8EFF),
        secondaryAccent = Color(0xFF64D2FF),
        tertiaryAccent = Color(0xFF34D399),
        onBackground = Color(0xFFF8FAFC),
        onSurface = Color(0xFFF1F5F9),
        onSurfaceMuted = Color(0xFF94A3B8),
        gradientTop = Color(0xFF020611),
        gradientMid = Color(0xFF000000),
        gradientBottom = Color(0xFF000000),
        privatePill = Color(0xF01C1629),
        shieldGreen = Color(0xFF34D399),
        dangerRed = Color(0xFFFF4D4F),
        iconBackdropTop = Color(0xFF020409),
        iconBackdropBottom = Color(0xFF0A84FF)
    )

    val Gta6 = BrowserThemePalette(
        id = BrowserThemeId.GTA6,
        isDark = true,
        motif = ThemeMotif.VICE_SUNSET,
        background = Color(0xFF10071C),
        surface = Color(0xFF1A0D2B),
        surfaceElevated = Color(0xFF26153D),
        glassPill = Color(0xEE211036),
        glassBorder = Color(0x78FF52B4),
        primaryAccent = Color(0xFFFF3FA4),
        secondaryAccent = Color(0xFF2EE6FF),
        tertiaryAccent = Color(0xFFFF9B3D),
        onBackground = Color(0xFFFFF5FB),
        onSurface = Color(0xFFFCECF6),
        onSurfaceMuted = Color(0xFFCFA6CE),
        gradientTop = Color(0xFF3A104B),
        gradientMid = Color(0xFF1E0B32),
        gradientBottom = Color(0xFF0F071A),
        privatePill = Color(0xEE2E1033),
        shieldGreen = Color(0xFF2EE6FF),
        dangerRed = Color(0xFFFF4B6E),
        iconBackdropTop = Color(0xFF3A0D4A),
        iconBackdropBottom = Color(0xFFFF7B3A)
    )

    val Tech = BrowserThemePalette(
        id = BrowserThemeId.TECH,
        isDark = true,
        motif = ThemeMotif.BLUEPRINT_GRID,
        background = Color(0xFF030A14),
        surface = Color(0xFF081526),
        surfaceElevated = Color(0xFF10243C),
        glassPill = Color(0xEE081729),
        glassBorder = Color(0x6E00E5FF),
        primaryAccent = Color(0xFF00E5FF),
        secondaryAccent = Color(0xFF3B82F6),
        tertiaryAccent = Color(0xFF00FFA3),
        onBackground = Color(0xFFEBFAFF),
        onSurface = Color(0xFFDCF6FF),
        onSurfaceMuted = Color(0xFF7FAEC9),
        gradientTop = Color(0xFF07213B),
        gradientMid = Color(0xFF041222),
        gradientBottom = Color(0xFF020810),
        privatePill = Color(0xEE0C1A30),
        shieldGreen = Color(0xFF00FFA3),
        dangerRed = Color(0xFFFF5370),
        iconBackdropTop = Color(0xFF041326),
        iconBackdropBottom = Color(0xFF00C2DB),
        pillCornerRadius = 18.dp,
        cardCornerRadius = 16.dp
    )

    val Cyberpunk = BrowserThemePalette(
        id = BrowserThemeId.CYBERPUNK,
        isDark = true,
        motif = ThemeMotif.CYBER_HUD,
        background = Color(0xFF0A0812),
        surface = Color(0xFF141122),
        surfaceElevated = Color(0xFF201A34),
        glassPill = Color(0xF0171226),
        glassBorder = Color(0x94FCEE09),
        primaryAccent = Color(0xFFFCEE09),
        secondaryAccent = Color(0xFF00F0FF),
        tertiaryAccent = Color(0xFFFF005C),
        onBackground = Color(0xFFFCFBE8),
        onSurface = Color(0xFFF5F3DC),
        onSurfaceMuted = Color(0xFFB0A9CC),
        gradientTop = Color(0xFF291136),
        gradientMid = Color(0xFF130E20),
        gradientBottom = Color(0xFF090710),
        privatePill = Color(0xF0280D20),
        shieldGreen = Color(0xFF00F0FF),
        dangerRed = Color(0xFFFF005C),
        iconBackdropTop = Color(0xFF170B26),
        iconBackdropBottom = Color(0xFFFF0055),
        pillCornerRadius = 14.dp,
        cardCornerRadius = 14.dp
    )

    val Retro = BrowserThemePalette(
        id = BrowserThemeId.RETRO,
        isDark = true,
        motif = ThemeMotif.RETRO_SCANLINES,
        background = Color(0xFF150B20),
        surface = Color(0xFF211332),
        surfaceElevated = Color(0xFF301C47),
        glassPill = Color(0xEE241438),
        glassBorder = Color(0x78FFA534),
        primaryAccent = Color(0xFFFFA534),
        secondaryAccent = Color(0xFFFF3CAC),
        tertiaryAccent = Color(0xFF4CF0C8),
        onBackground = Color(0xFFFFF6E5),
        onSurface = Color(0xFFFDECD2),
        onSurfaceMuted = Color(0xFFCDA3C6),
        gradientTop = Color(0xFF3E1846),
        gradientMid = Color(0xFF221130),
        gradientBottom = Color(0xFF12091B),
        privatePill = Color(0xEE2F1233),
        shieldGreen = Color(0xFF4CF0C8),
        dangerRed = Color(0xFFFF4D73),
        iconBackdropTop = Color(0xFF31103F),
        iconBackdropBottom = Color(0xFFFF9E2C),
        pillCornerRadius = 18.dp,
        cardCornerRadius = 16.dp
    )

    val TheMan = BrowserThemePalette(
        id = BrowserThemeId.THE_MAN,
        isDark = true,
        motif = ThemeMotif.GOLD_LUXURY,
        background = Color(0xFF080705),
        surface = Color(0xFF13110D),
        surfaceElevated = Color(0xFF1E1A13),
        glassPill = Color(0xF017130E),
        glassBorder = Color(0x7AE5C158),
        primaryAccent = Color(0xFFE5C158),
        secondaryAccent = Color(0xFFF7E9B8),
        tertiaryAccent = Color(0xFFC49223),
        onBackground = Color(0xFFFCF8EE),
        onSurface = Color(0xFFF5EFE0),
        onSurfaceMuted = Color(0xFFB5A78C),
        gradientTop = Color(0xFF241D11),
        gradientMid = Color(0xFF110E09),
        gradientBottom = Color(0xFF070604),
        privatePill = Color(0xF01F180F),
        shieldGreen = Color(0xFFE5C158),
        dangerRed = Color(0xFFE65656),
        iconBackdropTop = Color(0xFF120F09),
        iconBackdropBottom = Color(0xFF8C6921),
        pillCornerRadius = 22.dp,
        cardCornerRadius = 18.dp
    )

    val Minimalist = BrowserThemePalette(
        id = BrowserThemeId.MINIMALIST,
        isDark = true,
        motif = ThemeMotif.MINIMALIST,
        background = Color(0xFF0E0E10),
        surface = Color(0xFF161619),
        surfaceElevated = Color(0xFF1F1F23),
        glassPill = Color(0xCC1E1D1B),
        glassBorder = Color(0x28FFFFFF),
        primaryAccent = Color(0xFFF4F4F6),
        secondaryAccent = Color(0xFFB4B4BC),
        tertiaryAccent = Color(0xFF71717A),
        onBackground = Color(0xFFF5F5F7),
        onSurface = Color(0xFFF2F2F5),
        onSurfaceMuted = Color(0xFF9898A2),
        gradientTop = Color(0xFF141417),
        gradientMid = Color(0xFF0E0E10),
        gradientBottom = Color(0xFF0A0A0C),
        privatePill = Color(0xD81B1826),
        shieldGreen = Color(0xFF34D399),
        dangerRed = Color(0xFFF87171),
        iconBackdropTop = Color(0xFF121215),
        iconBackdropBottom = Color(0xFF2C2C32),
        pillCornerRadius = 24.dp,
        cardCornerRadius = 20.dp
    )

    fun paletteFor(id: BrowserThemeId): BrowserThemePalette = when (id) {
        BrowserThemeId.CAKEPBET -> Cakepbet
        BrowserThemeId.SPEED_MODE -> SpeedMode
        BrowserThemeId.MINIMALIST -> Minimalist
        BrowserThemeId.IOS_LIGHT -> IosLight
        BrowserThemeId.DARK_AMOLED -> DarkAmoled
        BrowserThemeId.GTA6 -> Gta6
        BrowserThemeId.TECH -> Tech
        BrowserThemeId.CYBERPUNK -> Cyberpunk
        BrowserThemeId.RETRO -> Retro
        BrowserThemeId.THE_MAN -> TheMan
    }
}

val LocalBrowserTheme = staticCompositionLocalOf { BrowserThemes.Cakepbet }

@Composable
fun RacikodeTheme(
    themeId: BrowserThemeId,
    content: @Composable () -> Unit
) {
    val palette = BrowserThemes.paletteFor(themeId)
    val onPrimaryColor = palette.onPrimaryAccent

    val materialColors = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primaryAccent,
            secondary = palette.secondaryAccent,
            tertiary = palette.tertiaryAccent,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.surfaceElevated,
            onPrimary = onPrimaryColor,
            onSecondary = contrastColorOn(palette.secondaryAccent),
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
            onPrimary = onPrimaryColor,
            onSecondary = contrastColorOn(palette.secondaryAccent),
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
