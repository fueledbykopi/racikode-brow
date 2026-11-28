package com.racikode.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.adblock.AdBlockStats
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.data.BookmarkItem
import com.racikode.browser.data.HistoryItem
import com.racikode.browser.download.DownloadChunkPlanner
import com.racikode.browser.download.DownloadItem
import com.racikode.browser.ui.theme.BrowserThemeId
import com.racikode.browser.ui.theme.BrowserThemePalette
import com.racikode.browser.ui.theme.BrowserThemes
import com.racikode.browser.ui.theme.LocalBrowserTheme
import com.racikode.browser.ui.theme.ThemeMotif

@Composable
fun StartPage(
    isPrivate: Boolean,
    favorites: List<BookmarkItem>,
    history: List<HistoryItem>,
    adBlockStats: AdBlockStats,
    activeDownloads: List<DownloadItem>,
    selectedThemeId: BrowserThemeId,
    onOpenUrl: (String) -> Unit,
    onAddFavoriteTap: () -> Unit,
    onThemeSelect: (BrowserThemeId) -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenShields: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val scrollState = rememberScrollState()

    Box(modifier = modifier.fillMaxSize()) {
        ThemeAtmosphericBackdrop(theme = theme, isPrivate = isPrivate)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp)
                .padding(top = 14.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Safari-style Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isPrivate) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = theme.secondaryAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = if (isPrivate) "Private Browsing" else "Racikode",
                            color = theme.onBackground,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )
                    }
                    Text(
                        text = if (isPrivate) {
                            "Tabs, history & cookies are never saved"
                        } else {
                            "${selectedThemeId.displayName} • Shields Active"
                        },
                        color = theme.onSurfaceMuted,
                        fontSize = 13.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = theme.glassPill,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        IconButton(onClick = onOpenThemePicker, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Themes",
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = theme.glassPill,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        IconButton(onClick = onOpenSettings, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = theme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Safari Favorites 4-Column Glass Grid
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Favorites",
                    color = theme.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )

                val favoriteTiles = favorites.take(7)
                val rows = (favoriteTiles.size + 1 + 3) / 4
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (c in 0 until 4) {
                                val index = r * 4 + c
                                if (index < favoriteTiles.size) {
                                    val fav = favoriteTiles[index]
                                    FavoriteGlassTile(
                                        title = fav.title,
                                        url = fav.url,
                                        theme = theme,
                                        onClick = { onOpenUrl(fav.url) },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else if (index == favoriteTiles.size) {
                                    AddFavoriteTile(
                                        theme = theme,
                                        onClick = onAddFavoriteTap,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Safari + Brave Privacy & Shields Report Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenShields() },
                shape = RoundedCornerShape(theme.cardCornerRadius),
                color = theme.glassPill,
                border = BorderStroke(1.dp, theme.glassBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = theme.shieldGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Privacy Report",
                                color = theme.onSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "${adBlockStats.activeRulesCount} rules",
                            color = theme.primaryAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PrivacyStatColumn(
                            value = adBlockStats.totalBlockedCount.toString(),
                            label = "Ads & Trackers",
                            accent = theme.shieldGreen,
                            muted = theme.onSurfaceMuted
                        )
                        PrivacyStatColumn(
                            value = DownloadChunkPlanner.formatBytes(adBlockStats.estimatedBytesSaved),
                            label = "Data Saved",
                            accent = theme.primaryAccent,
                            muted = theme.onSurfaceMuted
                        )
                        PrivacyStatColumn(
                            value = adBlockStats.httpsUpgradesCount.toString(),
                            label = "HTTPS Upgrades",
                            accent = theme.secondaryAccent,
                            muted = theme.onSurfaceMuted
                        )
                    }
                }
            }

            // Active Downloads Quick Card (shown when downloads are active)
            if (activeDownloads.isNotEmpty()) {
                val top = activeDownloads.first()
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDownloads() },
                    shape = RoundedCornerShape(theme.cardCornerRadius),
                    color = theme.surfaceElevated,
                    border = BorderStroke(1.dp, theme.primaryAccent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = theme.primaryAccent
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${activeDownloads.size} Active Download${if (activeDownloads.size > 1) "s" else ""}",
                                color = theme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${top.fileName} • ${top.progressPercent}% • ${DownloadChunkPlanner.formatSpeed(top.speedBytesPerSec)}",
                                color = theme.onSurfaceMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Quick 1-Tap Theme Switcher Strip (All 7 Themes)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Browser Themes",
                        color = theme.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Customize",
                        color = theme.primaryAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { onOpenThemePicker() }
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 6.dp)
                ) {
                    items(BrowserThemeId.entries) { itemThemeId ->
                        val palette = BrowserThemes.paletteFor(itemThemeId)
                        val isSelected = itemThemeId == selectedThemeId
                        Surface(
                            modifier = Modifier
                                .width(118.dp)
                                .clickable { onThemeSelect(itemThemeId) },
                            shape = RoundedCornerShape(16.dp),
                            color = palette.surface,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) palette.primaryAccent else palette.glassBorder
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(palette.primaryAccent, palette.secondaryAccent)
                                                )
                                            )
                                    )
                                    Text(
                                        text = itemThemeId.badgeTag,
                                        color = palette.primaryAccent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = itemThemeId.displayName,
                                    color = palette.onSurface,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Frequently Visited from History
            if (history.isNotEmpty() && !isPrivate) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Frequently Visited",
                        color = theme.onBackground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(theme.cardCornerRadius),
                        color = theme.glassPill,
                        border = BorderStroke(0.75.dp, theme.glassBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            history.take(4).forEachIndexed { idx, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenUrl(item.url) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(theme.primaryAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = theme.primaryAccent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            color = theme.onSurface,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = UrlUtils.formatDisplayHost(item.url),
                                            color = theme.onSurfaceMuted,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = theme.onSurfaceMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                if (idx < minOf(3, history.lastIndex)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 58.dp)
                                            .height(0.5.dp)
                                            .background(theme.glassBorder)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeAtmosphericBackdrop(
    theme: BrowserThemePalette,
    isPrivate: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (isPrivate) {
                        listOf(Color(0xFF151220), Color(0xFF0A0910), Color(0xFF050508))
                    } else {
                        listOf(theme.gradientTop, theme.gradientMid, theme.gradientBottom)
                    }
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle ambient accent glow orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        theme.primaryAccent.copy(alpha = if (theme.id == BrowserThemeId.DARK_AMOLED) 0.08f else 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.14f),
                    radius = size.width * 0.65f
                ),
                center = Offset(size.width * 0.82f, size.height * 0.14f),
                radius = size.width * 0.65f
            )

            // Theme-specific subtle vector motif
            when (theme.motif) {
                ThemeMotif.BLUEPRINT_GRID -> {
                    val step = 64f
                    val gridColor = theme.primaryAccent.copy(alpha = 0.06f)
                    var x = 0f
                    while (x < size.width) {
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += step
                    }
                }
                ThemeMotif.RETRO_SCANLINES -> {
                    val scanColor = theme.primaryAccent.copy(alpha = 0.04f)
                    var y = 0f
                    while (y < size.height) {
                        drawLine(scanColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                        y += 14f
                    }
                }
                ThemeMotif.VICE_SUNSET, ThemeMotif.CYBER_HUD, ThemeMotif.GOLD_LUXURY -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.secondaryAccent.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.62f),
                            radius = size.width * 0.55f
                        ),
                        center = Offset(size.width * 0.15f, size.height * 0.62f),
                        radius = size.width * 0.55f
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun FavoriteGlassTile(
    title: String,
    url: String,
    theme: BrowserThemePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier.size(60.dp),
            shape = RoundedCornerShape(16.dp),
            color = theme.glassPill,
            border = BorderStroke(1.dp, theme.glassBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                theme.primaryAccent.copy(alpha = 0.22f),
                                theme.secondaryAccent.copy(alpha = 0.10f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = UrlUtils.monogramForTitle(title, url),
                    color = theme.onSurface,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            text = title,
            color = theme.onBackground,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AddFavoriteTile(
    theme: BrowserThemePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, theme.glassBorder, RoundedCornerShape(16.dp))
                .background(theme.surfaceElevated.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add Favorite",
                tint = theme.onSurfaceMuted,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = "Add",
            color = theme.onSurfaceMuted,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun PrivacyStatColumn(
    value: String,
    label: String,
    accent: Color,
    muted: Color
) {
    Column {
        Text(
            text = value,
            color = accent,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = muted,
            fontSize = 11.sp
        )
    }
}
