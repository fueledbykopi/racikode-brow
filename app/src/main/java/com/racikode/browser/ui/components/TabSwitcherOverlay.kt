package com.racikode.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.browser.TabGroupMode
import com.racikode.browser.browser.UrlUtils
import com.racikode.browser.ui.theme.LocalBrowserTheme

@Composable
fun TabSwitcherOverlay(
    tabs: List<BrowserTab>,
    activeTabId: String?,
    activeMode: TabGroupMode,
    normalCount: Int,
    privateCount: Int,
    onSwitchMode: (TabGroupMode) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCreateTab: () -> Unit,
    onCloseAllInMode: () -> Unit,
    onDone: () -> Unit
) {
    val theme = LocalBrowserTheme.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = theme.background.copy(alpha = 0.96f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top segmented Safari Normal / Private pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = theme.surfaceElevated,
                    border = BorderStroke(1.dp, theme.glassBorder)
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        ModeChip(
                            label = "$normalCount Tabs",
                            selected = activeMode == TabGroupMode.NORMAL,
                            accent = theme.primaryAccent,
                            textColor = theme.onSurface,
                            onClick = { onSwitchMode(TabGroupMode.NORMAL) }
                        )
                        ModeChip(
                            label = "Private ($privateCount)",
                            selected = activeMode == TabGroupMode.PRIVATE,
                            accent = theme.secondaryAccent,
                            textColor = theme.onSurface,
                            onClick = { onSwitchMode(TabGroupMode.PRIVATE) }
                        )
                    }
                }

                IconButton(onClick = onCloseAllInMode) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Close all tabs",
                        tint = theme.onSurfaceMuted
                    )
                }
            }

            // 2-Column Safari Tab Card Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(tabs, key = { it.id }) { tab ->
                    val isSelected = tab.id == activeTabId
                    SafariTabCard(
                        tab = tab,
                        isSelected = isSelected,
                        onSelect = {
                            onSelectTab(tab.id)
                            onDone()
                        },
                        onClose = { onCloseTab(tab.id) }
                    )
                }
            }

            // Bottom Floating Safari Tab Switcher Control Bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                shape = RoundedCornerShape(26.dp),
                color = theme.glassPill,
                border = BorderStroke(1.dp, theme.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        onCreateTab()
                        onDone()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New Tab",
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Text(
                        text = if (activeMode == TabGroupMode.PRIVATE) "Private" else "${tabs.size} Open",
                        color = theme.onSurfaceMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        text = "Done",
                        color = theme.primaryAccent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onDone() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    accent: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent
    ) {
        Text(
            text = label,
            color = if (selected) accent else textColor.copy(alpha = 0.72f),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun SafariTabCard(
    tab: BrowserTab,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.74f)
            .clickable { onSelect() },
        shape = RoundedCornerShape(18.dp),
        color = theme.surface,
        border = BorderStroke(
            width = if (isSelected) 2.2.dp else 1.dp,
            color = if (isSelected) theme.primaryAccent else theme.glassBorder
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Card Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.surfaceElevated)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val fav = tab.favicon
                if (fav != null) {
                    Image(
                        bitmap = fav.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                } else {
                    Icon(
                        imageVector = if (tab.isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                        contentDescription = null,
                        tint = if (tab.isPrivate) theme.secondaryAccent else theme.primaryAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Text(
                    text = tab.title,
                    color = theme.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(theme.onSurfaceMuted.copy(alpha = 0.16f))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close tab",
                        tint = theme.onSurface,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Card Preview Thumbnail
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(theme.gradientTop, theme.gradientBottom)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                val thumb = tab.thumbnail
                if (thumb != null && !tab.isStartPage) {
                    Image(
                        bitmap = thumb.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.primaryAccent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = UrlUtils.monogramForTitle(tab.title, tab.url),
                                color = theme.primaryAccent,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (tab.isStartPage) "Start Page" else UrlUtils.formatDisplayHost(tab.url),
                            color = theme.onSurfaceMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
