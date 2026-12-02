package com.racikode.browser.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.BrowserTab
import com.racikode.browser.ui.theme.LocalBrowserTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageMenuSheet(
    tab: BrowserTab,
    isBookmarked: Boolean,
    eyeCareEnabled: Boolean,
    detectedVideoCount: Int = 0,
    onNewTab: () -> Unit,
    onTogglePrivateMode: () -> Unit,
    onStartPage: () -> Unit,
    onToggleReaderMode: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onFindInPage: () -> Unit,
    onAdjustZoom: (Int) -> Unit,
    onToggleBookmark: () -> Unit,
    onSharePage: () -> Unit,
    onOpenVideoGrabber: () -> Unit,
    onOpenEyeCare: () -> Unit,
    onOpenToolbarCustomization: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = theme.surface,
        contentColor = theme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Safari-style Top Quick Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickTile(
                    icon = Icons.Rounded.AddBox,
                    label = "New Tab",
                    modifier = Modifier.weight(1f),
                    onClick = { onNewTab(); onDismiss() }
                )
                QuickTile(
                    icon = if (tab.isPrivate) Icons.Rounded.Public else Icons.Rounded.VisibilityOff,
                    label = if (tab.isPrivate) "Normal" else "Private",
                    active = tab.isPrivate,
                    modifier = Modifier.weight(1f),
                    onClick = { onTogglePrivateMode(); onDismiss() }
                )
                QuickTile(
                    icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = if (isBookmarked) "Saved" else "Bookmark",
                    active = isBookmarked,
                    modifier = Modifier.weight(1f),
                    onClick = { onToggleBookmark(); onDismiss() }
                )
                QuickTile(
                    icon = Icons.Rounded.IosShare,
                    label = "Share",
                    modifier = Modifier.weight(1f),
                    onClick = { onSharePage(); onDismiss() }
                )
            }

            // Safari Text Size Zoom Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Page Zoom",
                        color = theme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onAdjustZoom(-10) }) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom Out", tint = theme.onSurface)
                        }
                        Text(
                            text = "${tab.textZoom}%",
                            color = theme.primaryAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(onClick = { onAdjustZoom(10) }) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom In", tint = theme.onSurface)
                        }
                    }
                }
            }

            // Safari Page Actions List
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (!tab.isStartPage) {
                        MenuActionRow(
                            icon = Icons.Rounded.OndemandVideo,
                            title = if (detectedVideoCount > 0) {
                                "Video Grabber ($detectedVideoCount ditemukan)"
                            } else {
                                "Scan & Grab Videos"
                            },
                            accent = detectedVideoCount > 0,
                            onClick = { onDismiss(); onOpenVideoGrabber() }
                        )
                        MenuActionRow(
                            icon = Icons.Rounded.MenuBook,
                            title = if (tab.isReaderMode) "Exit Reader View" else "Show Reader View",
                            accent = tab.isReaderMode,
                            onClick = { onToggleReaderMode(); onDismiss() }
                        )
                        MenuActionRow(
                            icon = if (tab.isDesktopMode) Icons.Rounded.PhoneAndroid else Icons.Rounded.DesktopWindows,
                            title = if (tab.isDesktopMode) "Request Mobile Website" else "Request Desktop Website",
                            accent = tab.isDesktopMode,
                            onClick = { onToggleDesktopMode(); onDismiss() }
                        )
                        MenuActionRow(
                            icon = Icons.Rounded.FindInPage,
                            title = "Find on Page",
                            onClick = { onFindInPage(); onDismiss() }
                        )
                        MenuActionRow(
                            icon = Icons.Rounded.Home,
                            title = "Go to Start Page",
                            onClick = { onStartPage(); onDismiss() }
                        )
                    }
                    MenuActionRow(
                        icon = Icons.Rounded.Bedtime,
                        title = if (eyeCareEnabled) "Eye Care & Dimmer (Active)" else "Eye Care & Dimmer",
                        accent = eyeCareEnabled,
                        onClick = { onDismiss(); onOpenEyeCare() }
                    )
                    MenuActionRow(
                        icon = Icons.Rounded.Tune,
                        title = "Customize Toolbar Icons",
                        onClick = { onDismiss(); onOpenToolbarCustomization() }
                    )
                    MenuActionRow(
                        icon = Icons.Rounded.Palette,
                        title = "Themes & Dynamic App Icon",
                        onClick = { onDismiss(); onOpenThemes() }
                    )
                    MenuActionRow(
                        icon = Icons.Rounded.DownloadForOffline,
                        title = "Download Manager",
                        onClick = { onDismiss(); onOpenDownloads() }
                    )
                    MenuActionRow(
                        icon = Icons.Rounded.Settings,
                        title = "Browser Settings",
                        onClick = { onDismiss(); onOpenSettings() }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = if (active) theme.primaryAccent.copy(alpha = 0.2f) else theme.surfaceElevated,
        border = BorderStroke(0.75.dp, if (active) theme.primaryAccent else theme.glassBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) theme.primaryAccent else theme.onSurface,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = label,
                color = if (active) theme.primaryAccent else theme.onSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    title: String,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (accent) theme.primaryAccent else theme.onSurface,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            color = if (accent) theme.primaryAccent else theme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.weight(1f))
    }
}
