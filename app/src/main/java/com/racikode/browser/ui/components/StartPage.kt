package com.racikode.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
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
import com.racikode.browser.download.DownloadChunkPlanner
import com.racikode.browser.download.DownloadItem
import com.racikode.browser.ui.theme.BrowserThemePalette
import com.racikode.browser.ui.theme.LocalBrowserTheme
import com.racikode.browser.ui.theme.ThemeMotif

/**
 * Minimalist, clutter-free Start Page:
 * Clean centered header, crisp 4-column Favorites grid, and a single subtle Shields pill.
 */
@Composable
fun StartPage(
    isPrivate: Boolean,
    activeGroup: TabGroup,
    favorites: List<BookmarkItem>,
    adBlockStats: AdBlockStats,
    activeDownloads: List<DownloadItem>,
    hasTopAddressBar: Boolean,
    onOpenUrl: (String) -> Unit,
    onAddFavoriteTap: () -> Unit,
    onOpenTabGroups: () -> Unit,
    onOpenShields: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    if (theme.isSpeedMode) {
        SpeedModeBarebonesStartPage(
            isPrivate = isPrivate,
            favorites = favorites,
            adBlockStats = adBlockStats,
            hasTopAddressBar = hasTopAddressBar,
            onOpenUrl = onOpenUrl,
            onAddFavoriteTap = onAddFavoriteTap,
            onOpenShields = onOpenShields,
            modifier = modifier
        )
        return
    }
    val scrollState = rememberScrollState()

    Box(modifier = modifier.fillMaxSize()) {
        SafariStartBackdrop(theme = theme, isPrivate = isPrivate)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!hasTopAddressBar) Modifier.statusBarsPadding() else Modifier)
                .verticalScroll(scrollState)
                .padding(horizontal = 22.dp)
                .padding(top = if (hasTopAddressBar) 18.dp else 32.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal Header (Private badge / Custom Group title / Clean Brand mark)
            if (isPrivate) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC1C1C22),
                    border = BorderStroke(0.75.dp, Color(0x33FFFFFF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Private Browsing",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Riwayat & cookie tidak disimpan saat tab ditutup.",
                                color = Color(0xFFB4B4BE),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            } else if (!activeGroup.isDefault) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTabGroups() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(Color(activeGroup.colorHex))
                    )
                    Text(
                        text = activeGroup.name,
                        color = theme.onBackground,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Text(
                        text = "BrowserGuweh",
                        color = theme.onBackground,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )

                    // Single clean, subtle Shields badge
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onOpenShields() },
                        shape = RoundedCornerShape(50),
                        color = theme.surface.copy(alpha = if (theme.isDark) 0.72f else 0.85f),
                        border = BorderStroke(0.6.dp, theme.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = theme.shieldGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${adBlockStats.totalBlockedCount} iklan diblokir",
                                color = theme.onSurfaceMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Clean 4-Column Favorites Grid
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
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

            // Slim Active Download Pill (only shown while an active download is running)
            if (activeDownloads.isNotEmpty()) {
                val top = activeDownloads.first()
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenDownloads() },
                    shape = RoundedCornerShape(16.dp),
                    color = theme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(0.75.dp, theme.primaryAccent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = top.fileName,
                                color = theme.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${top.progressPercent}% • ${DownloadChunkPlanner.formatSpeed(top.speedBytesPerSec)}",
                                color = theme.onSurfaceMuted,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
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
            .then(
                if (theme.isSpeedMode && !isPrivate) {
                    Modifier.background(theme.background)
                } else {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = if (isPrivate) {
                                listOf(Color(0xFF171522), Color(0xFF0E0D15), Color(0xFF08080D))
                            } else {
                                listOf(theme.gradientTop, theme.gradientMid, theme.gradientBottom)
                            }
                        )
                    )
                }
            )
    ) {
        if (!isPrivate && theme.motif != ThemeMotif.MINIMALIST && !theme.isSpeedMode) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val glowAlpha = when (theme.motif) {
                    ThemeMotif.CAKEPBET_GLASS -> 0.16f
                    ThemeMotif.AMOLED -> 0.12f
                    ThemeMotif.FROST -> 0.14f
                    else -> 0.20f
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            theme.primaryAccent.copy(alpha = glowAlpha),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.04f),
                        radius = size.width * 0.72f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.04f),
                    radius = size.width * 0.72f
                )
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
                .size(60.dp)
                .shadow(
                    elevation = if (theme.isDark || isPrivate) 5.dp else 3.dp,
                    shape = RoundedCornerShape(15.dp),
                    ambientColor = Color.Black.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.16f)
                ),
            shape = RoundedCornerShape(15.dp),
            color = iconSurface,
            border = BorderStroke(0.5.dp, theme.glassBorder.copy(alpha = 0.5f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = UrlUtils.monogramForTitle(title, url),
                    color = if (isPrivate) Color.White else theme.primaryAccent,
                    fontSize = 23.sp,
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
                .size(60.dp)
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
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = "Tambah",
            color = if (isPrivate) Color(0xFFB4B4BE) else theme.onSurfaceMuted,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

/**
 * Barebones ultra-fast Start Page for Speed Mode:
 * Zero gradients, zero blur, zero shadows, zero fancy animations — plain flat links only.
 */
@Composable
private fun SpeedModeBarebonesStartPage(
    isPrivate: Boolean,
    favorites: List<BookmarkItem>,
    adBlockStats: AdBlockStats,
    hasTopAddressBar: Boolean,
    onOpenUrl: (String) -> Unit,
    onAddFavoriteTap: () -> Unit,
    onOpenShields: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isPrivate) Color(0xFF14101C) else Color(0xFF0D0E11)
    val rowBg = if (isPrivate) Color(0xFF1D1728) else Color(0xFF15171D)
    val borderColor = Color(0xFF262A34)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .then(if (!hasTopAddressBar) Modifier.statusBarsPadding() else Modifier)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isPrivate) "SPEED MODE • PRIVATE" else "SPEED MODE",
                color = Color(0xFF9CA3AF),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${adBlockStats.totalBlockedCount} iklan diblokir",
                color = Color(0xFF38BDF8),
                fontSize = 11.5.sp,
                modifier = Modifier.clickable { onOpenShields() }
            )
        }

        if (favorites.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(rowBg, RoundedCornerShape(4.dp))
                    .border(1.dp, borderColor, RoundedCornerShape(4.dp))
            ) {
                favorites.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUrl(item.url) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.title.ifBlank { UrlUtils.formatDisplayHost(item.url) },
                            color = Color(0xFFF3F4F6),
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = UrlUtils.formatDisplayHost(item.url),
                            color = Color(0xFF9CA3AF),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    if (idx < favorites.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(borderColor)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .background(rowBg, RoundedCornerShape(4.dp))
                .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                .clickable { onAddFavoriteTap() }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Tambah",
                tint = Color(0xFF9CA3AF),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Tambah Bookmark",
                color = Color(0xFFD1D5DB),
                fontSize = 12.5.sp
            )
        }
    }
}
