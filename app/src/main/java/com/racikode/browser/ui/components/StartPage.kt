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
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.adblock.AdBlockStats
import com.racikode.browser.browser.TabGroup
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.data.BookmarkItem
import com.racikode.browser.data.HistoryItem
import com.racikode.browser.download.DownloadChunkPlanner
import com.racikode.browser.download.DownloadItem
import com.racikode.browser.ui.theme.BrowserThemeId
import com.racikode.browser.ui.theme.BrowserThemePalette
import com.racikode.browser.ui.theme.LocalBrowserTheme
import com.racikode.browser.ui.theme.ThemeMotif

/**
 * Authentic iOS 26 Safari Start Page:
 * Clean, airy Apple spacing with crisp squircle Favorites, minimal Safari Privacy Report card,
 * active Tab Group pill switcher, Frequently Visited inset card, and bottom centered Liquid Glass "Edit" button.
 */
@Composable
fun StartPage(
    isPrivate: Boolean,
    activeGroup: TabGroup,
    tabGroups: List<TabGroup>,
    favorites: List<BookmarkItem>,
    history: List<HistoryItem>,
    adBlockStats: AdBlockStats,
    activeDownloads: List<DownloadItem>,
    onOpenUrl: (String) -> Unit,
    onAddFavoriteTap: () -> Unit,
    onSelectGroup: (String) -> Unit,
    onOpenTabGroups: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenShields: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    val scrollState = rememberScrollState()
    val customGroups = tabGroups.filter { !it.isDefault && !it.isPrivate }

    Box(modifier = modifier.fillMaxSize()) {
        SafariStartBackdrop(theme = theme, isPrivate = isPrivate)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .padding(top = 24.dp, bottom = 126.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            // Private Mode Authentic iOS Safari Hero Card
            if (isPrivate) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC1C1C22),
                    border = BorderStroke(0.75.dp, Color(0x33FFFFFF))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Private Browsing",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "BrowserGuweh won't remember the pages you visited, your search history, or your AutoFill information after you close a tab in Private Browsing.",
                            color = Color(0xFFB4B4BE),
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            } else if (!activeGroup.isDefault) {
                // Custom Tab Group Header (exact Safari iOS Tab Group Start Page banner)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTabGroups() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(activeGroup.colorHex))
                    )
                    Text(
                        text = activeGroup.name,
                        color = theme.onBackground,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                }
            }

            // Favorites Section (Authentic iOS Safari 4-column squircle icons)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Favorites",
                    color = theme.onBackground,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )

                val favoriteTiles = favorites.take(7)
                val totalCells = favoriteTiles.size + 1
                val rows = (totalCells + 3) / 4

                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            for (c in 0 until 4) {
                                val index = r * 4 + c
                                if (index < favoriteTiles.size) {
                                    val fav = favoriteTiles[index]
                                    SafariFavoriteSquircle(
                                        title = fav.title,
                                        url = fav.url,
                                        theme = theme,
                                        isPrivate = isPrivate,
                                        onClick = { onOpenUrl(fav.url) },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else if (index == favoriteTiles.size) {
                                    SafariAddFavoriteTile(
                                        theme = theme,
                                        isPrivate = isPrivate,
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

            // Tab Groups Shelf (only visible when custom Tab Groups exist, clean iOS pills)
            if (customGroups.isNotEmpty() && !isPrivate) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tab Groups",
                            color = theme.onBackground,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        )
                        Text(
                            text = "Manage",
                            color = theme.primaryAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { onOpenTabGroups() }
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(customGroups, key = { it.id }) { grp ->
                            val isSelected = grp.id == activeGroup.id
                            LiquidGlassContainer(
                                modifier = Modifier.clickable { onSelectGroup(grp.id) },
                                shape = RoundedCornerShape(16.dp),
                                elevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(Color(grp.colorHex))
                                    )
                                    Text(
                                        text = grp.name,
                                        color = if (isSelected) theme.primaryAccent else theme.onSurface,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Authentic Safari Privacy Report Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Privacy Report",
                    color = theme.onBackground,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenShields() },
                    shape = RoundedCornerShape(18.dp),
                    color = if (isPrivate) Color(0xCC1C1C22) else theme.surface.copy(alpha = if (theme.isDark) 0.78f else 0.86f),
                    border = BorderStroke(0.6.dp, theme.glassBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = theme.shieldGreen,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = adBlockStats.totalBlockedCount.toString(),
                                color = if (isPrivate) Color.White else theme.onSurface,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "Trackers and ads prevented from profiling you (${DownloadChunkPlanner.formatBytes(adBlockStats.estimatedBytesSaved)} saved).",
                            color = if (isPrivate) Color(0xFFB4B4BE) else theme.onSurfaceMuted,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Active Download Banner (only shown when actively downloading)
            if (activeDownloads.isNotEmpty()) {
                val top = activeDownloads.first()
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenDownloads() },
                    shape = RoundedCornerShape(16.dp),
                    color = theme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(0.75.dp, theme.primaryAccent.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = top.fileName,
                                color = theme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${top.progressPercent}% • ${DownloadChunkPlanner.formatSpeed(top.speedBytesPerSec)}",
                                color = theme.onSurfaceMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Frequently Visited (Clean iOS inset grouped card)
            if (history.isNotEmpty() && !isPrivate) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Frequently Visited",
                        color = theme.onBackground,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = theme.surface.copy(alpha = if (theme.isDark) 0.78f else 0.86f),
                        border = BorderStroke(0.6.dp, theme.glassBorder)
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
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(theme.primaryAccent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = theme.primaryAccent,
                                            modifier = Modifier.size(16.dp)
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
                                }
                                if (idx < minOf(3, history.lastIndex)) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 56.dp),
                                        color = theme.glassBorder.copy(alpha = 0.5f),
                                        thickness = 0.5.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Authentic Safari Bottom Centered "Edit" Floating Glass Button (Customize Start Page & Themes)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassContainer(
                    modifier = Modifier.clickable { onOpenThemePicker() },
                    shape = RoundedCornerShape(50),
                    isPrivate = isPrivate,
                    elevation = 6.dp
                ) {
                    Text(
                        text = "Edit",
                        color = if (isPrivate) Color.White else theme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 10.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                LiquidGlassContainer(
                    modifier = Modifier.clickable { onOpenTabGroups() },
                    shape = RoundedCornerShape(50),
                    isPrivate = isPrivate,
                    elevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = if (isPrivate) Color.White else theme.primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Tab Groups",
                            color = if (isPrivate) Color.White else theme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SafariStartBackdrop(
    theme: BrowserThemePalette,
    isPrivate: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (isPrivate) {
                        listOf(Color(0xFF171522), Color(0xFF0E0D15), Color(0xFF08080D))
                    } else {
                        listOf(theme.gradientTop, theme.gradientMid, theme.gradientBottom)
                    }
                )
            )
    ) {
        if (!isPrivate) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (theme.motif) {
                    ThemeMotif.AMOLED -> {
                        // Ultra-subtle deep OLED sapphire horizon glow at top edge, pure black below
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    theme.primaryAccent.copy(alpha = 0.13f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.02f),
                                radius = size.width * 0.72f
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.02f),
                            radius = size.width * 0.72f
                        )
                    }
                    ThemeMotif.FROST -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.primaryAccent.copy(alpha = 0.14f), Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.10f),
                                radius = size.width * 0.72f
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.10f),
                            radius = size.width * 0.72f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.secondaryAccent.copy(alpha = 0.12f), Color.Transparent),
                                center = Offset(size.width * 0.15f, size.height * 0.65f),
                                radius = size.width * 0.65f
                            ),
                            center = Offset(size.width * 0.15f, size.height * 0.65f),
                            radius = size.width * 0.65f
                        )
                    }
                    ThemeMotif.VICE_SUNSET -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.primaryAccent.copy(alpha = 0.28f), Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.10f),
                                radius = size.width * 0.78f
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.10f),
                            radius = size.width * 0.78f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.tertiaryAccent.copy(alpha = 0.22f), Color.Transparent),
                                center = Offset(size.width * 0.12f, size.height * 0.42f),
                                radius = size.width * 0.65f
                            ),
                            center = Offset(size.width * 0.12f, size.height * 0.42f),
                            radius = size.width * 0.65f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.secondaryAccent.copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(size.width * 0.80f, size.height * 0.78f),
                                radius = size.width * 0.62f
                            ),
                            center = Offset(size.width * 0.80f, size.height * 0.78f),
                            radius = size.width * 0.62f
                        )
                    }
                    ThemeMotif.BLUEPRINT_GRID -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.primaryAccent.copy(alpha = 0.20f), Color.Transparent),
                                center = Offset(size.width * 0.82f, size.height * 0.12f),
                                radius = size.width * 0.70f
                            ),
                            center = Offset(size.width * 0.82f, size.height * 0.12f),
                            radius = size.width * 0.70f
                        )
                        val step = 56f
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
                    ThemeMotif.CYBER_HUD -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.primaryAccent.copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(size.width * 0.88f, size.height * 0.08f),
                                radius = size.width * 0.68f
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.08f),
                            radius = size.width * 0.68f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.tertiaryAccent.copy(alpha = 0.22f), Color.Transparent),
                                center = Offset(size.width * 0.14f, size.height * 0.76f),
                                radius = size.width * 0.72f
                            ),
                            center = Offset(size.width * 0.14f, size.height * 0.76f),
                            radius = size.width * 0.72f
                        )
                    }
                    ThemeMotif.RETRO_SCANLINES -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.primaryAccent.copy(alpha = 0.24f), Color.Transparent),
                                center = Offset(size.width * 0.50f, size.height * 0.15f),
                                radius = size.width * 0.75f
                            ),
                            center = Offset(size.width * 0.50f, size.height * 0.15f),
                            radius = size.width * 0.75f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.secondaryAccent.copy(alpha = 0.20f), Color.Transparent),
                                center = Offset(size.width * 0.82f, size.height * 0.68f),
                                radius = size.width * 0.62f
                            ),
                            center = Offset(size.width * 0.82f, size.height * 0.68f),
                            radius = size.width * 0.62f
                        )
                        val scanColor = theme.primaryAccent.copy(alpha = 0.045f)
                        var y = 0f
                        while (y < size.height) {
                            drawLine(scanColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.4f)
                            y += 12f
                        }
                    }
                    ThemeMotif.GOLD_LUXURY -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.primaryAccent.copy(alpha = 0.20f), Color.Transparent),
                                center = Offset(size.width * 0.50f, size.height * 0.08f),
                                radius = size.width * 0.78f
                            ),
                            center = Offset(size.width * 0.50f, size.height * 0.08f),
                            radius = size.width * 0.78f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(theme.tertiaryAccent.copy(alpha = 0.12f), Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.75f),
                                radius = size.width * 0.60f
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.75f),
                            radius = size.width * 0.60f
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SafariFavoriteSquircle(
    title: String,
    url: String,
    theme: BrowserThemePalette,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconSurface = when {
        isPrivate -> Color(0xFF282830)
        theme.isDark -> theme.surfaceElevated
        else -> Color.White
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(62.dp)
                .shadow(
                    elevation = if (theme.isDark || isPrivate) 6.dp else 4.dp,
                    shape = RoundedCornerShape(15.dp),
                    ambientColor = Color.Black.copy(alpha = 0.15f),
                    spotColor = Color.Black.copy(alpha = 0.18f)
                ),
            shape = RoundedCornerShape(15.dp),
            color = iconSurface,
            border = BorderStroke(0.5.dp, theme.glassBorder.copy(alpha = 0.5f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = UrlUtils.monogramForTitle(title, url),
                    color = if (isPrivate) Color.White else theme.primaryAccent,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Text(
            text = title,
            color = if (isPrivate) Color(0xFFE5E5EA) else theme.onBackground,
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SafariAddFavoriteTile(
    theme: BrowserThemePalette,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(
                    if (isPrivate) Color(0x662C2C34)
                    else theme.surface.copy(alpha = 0.55f)
                )
                .border(0.75.dp, theme.glassBorder, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add Favorite",
                tint = if (isPrivate) Color(0xFFB4B4BE) else theme.onSurfaceMuted,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = "Add",
            color = if (isPrivate) Color(0xFFB4B4BE) else theme.onSurfaceMuted,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}
