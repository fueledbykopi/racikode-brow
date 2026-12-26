package com.racikode.browser.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.adblock.AdBlockStats
import com.racikode.browser.adblock.FilterListSubscription
import com.racikode.browser.adblock.SiteShieldSettings
import com.racikode.browser.download.DownloadChunkPlanner
import com.racikode.browser.ui.theme.LocalBrowserTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShieldsSheet(
    domain: String,
    tabBlockedCount: Int,
    stats: AdBlockStats,
    siteSettings: SiteShieldSettings,
    blockVideoClickHijack: Boolean = true,
    onToggleVideoClickHijack: (Boolean) -> Unit = {},
    subscriptions: List<FilterListSubscription>,
    isUpdatingLists: Boolean,
    onUpdateSiteSettings: (SiteShieldSettings) -> Unit,
    onToggleSubscription: (String, Boolean) -> Unit,
    onUpdateAllLists: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showBlockedLog by remember { mutableStateOf(false) }
    var showFilterLists by remember { mutableStateOf(false) }

    val recentForDomain = stats.recentBlockedByDomain[domain.ifBlank { "global" }].orEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = theme.surface.copy(alpha = 0.94f),
        contentColor = theme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(1.dp, if (siteSettings.shieldsEnabled) theme.shieldGreen.copy(alpha = 0.5f) else theme.glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (siteSettings.shieldsEnabled) theme.shieldGreen else theme.onSurfaceMuted).copy(alpha = 0.16f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (siteSettings.shieldsEnabled) theme.shieldGreen else theme.onSurfaceMuted,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column {
                            Text(
                                text = domain.ifBlank { "BrowserGuweh Shields" },
                                color = theme.onSurface,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (siteSettings.shieldsEnabled) {
                                    "Shields UP • $tabBlockedCount blocked on page"
                                } else {
                                    "Shields DOWN for this site"
                                },
                                color = if (siteSettings.shieldsEnabled) theme.shieldGreen else theme.dangerRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Switch(
                        checked = siteSettings.shieldsEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSiteSettings(siteSettings.copy(shieldsEnabled = enabled))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = theme.surface,
                            checkedTrackColor = theme.shieldGreen
                        )
                    )
                }
            }

            // Global Lifetime Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBox(
                    value = stats.totalBlockedCount.toString(),
                    label = "Total Blocked",
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    value = DownloadChunkPlanner.formatBytes(stats.estimatedBytesSaved),
                    label = "Data Saved",
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    value = "${stats.activeRulesCount}",
                    label = "Active Rules",
                    modifier = Modifier.weight(1f)
                )
            }

            // Granular Protection Controls
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    ShieldToggleRow(
                        title = "Anti-Hijack Klik Video (Default)",
                        subtitle = "Blokir overlay iklan transparan, pop-under & buka aplikasi lain saat play video",
                        checked = blockVideoClickHijack,
                        enabled = siteSettings.shieldsEnabled,
                        onCheckedChange = onToggleVideoClickHijack
                    )
                    ShieldToggleRow(
                        title = "Trackers & Ads Blocking (Max)",
                        subtitle = "EasyList, uBlock, HaGeZi, AdGuard & ABPindo engine",
                        checked = siteSettings.blockTrackers,
                        enabled = siteSettings.shieldsEnabled,
                        onCheckedChange = {
                            onUpdateSiteSettings(siteSettings.copy(blockTrackers = it))
                        }
                    )
                    ShieldToggleRow(
                        title = "Cosmetic Element Hiding",
                        subtitle = "Collapse blank ad boxes, banners & YT promos",
                        checked = siteSettings.cosmeticFiltering,
                        enabled = siteSettings.shieldsEnabled,
                        onCheckedChange = {
                            onUpdateSiteSettings(siteSettings.copy(cosmeticFiltering = it))
                        }
                    )
                    ShieldToggleRow(
                        title = "Upgrade Connections to HTTPS",
                        subtitle = "Automatically enforce encrypted HTTPS",
                        checked = siteSettings.httpsUpgrade,
                        enabled = siteSettings.shieldsEnabled,
                        onCheckedChange = {
                            onUpdateSiteSettings(siteSettings.copy(httpsUpgrade = it))
                        }
                    )
                    ShieldToggleRow(
                        title = "Anti-Fingerprinting & GPC",
                        subtitle = "Block canvas tracking & send Global Privacy Control",
                        checked = siteSettings.antiFingerprinting,
                        enabled = siteSettings.shieldsEnabled,
                        onCheckedChange = {
                            onUpdateSiteSettings(siteSettings.copy(antiFingerprinting = it))
                        }
                    )
                    ShieldToggleRow(
                        title = "Block 3rd-Party Scripts",
                        subtitle = "Strict mode for aggressive sites",
                        checked = siteSettings.blockScripts,
                        enabled = siteSettings.shieldsEnabled,
                        onCheckedChange = {
                            onUpdateSiteSettings(siteSettings.copy(blockScripts = it))
                        }
                    )
                    ShieldToggleRow(
                        title = "Block 3rd-Party Cookies",
                        subtitle = "Prevent cross-site ad retargeting",
                        checked = siteSettings.blockThirdPartyCookies,
                        enabled = siteSettings.shieldsEnabled,
                        onCheckedChange = {
                            onUpdateSiteSettings(siteSettings.copy(blockThirdPartyCookies = it))
                        }
                    )
                }
            }

            // Expandable Blocked Requests Log
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showBlockedLog = !showBlockedLog }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Blocked Requests (${recentForDomain.size})",
                            color = theme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (showBlockedLog) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = theme.onSurfaceMuted
                        )
                    }
                    AnimatedVisibility(visible = showBlockedLog) {
                        Column(
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (recentForDomain.isEmpty()) {
                                Text(
                                    text = "No blocked requests recorded for this domain yet.",
                                    color = theme.onSurfaceMuted,
                                    fontSize = 12.sp
                                )
                            } else {
                                recentForDomain.take(15).forEach { entry ->
                                    Column {
                                        Text(
                                            text = "${entry.domain} • ${entry.reason}",
                                            color = theme.shieldGreen,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = entry.requestUrl,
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
            }

            // Filter Lists & Live Updater
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showFilterLists = !showFilterLists }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Filter Lists (${subscriptions.count { it.enabled }} active)",
                            color = theme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (showFilterLists) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = theme.onSurfaceMuted
                        )
                    }
                    AnimatedVisibility(visible = showFilterLists) {
                        Column(
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            subscriptions.forEach { sub ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = sub.name,
                                            color = theme.onSurface,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = if (sub.ruleCount > 0) "${sub.ruleCount} remote rules cached" else sub.description,
                                            color = theme.onSurfaceMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Switch(
                                        checked = sub.enabled,
                                        onCheckedChange = { onToggleSubscription(sub.id, it) }
                                    )
                                }
                            }

                            Button(
                                onClick = onUpdateAllLists,
                                enabled = !isUpdatingLists,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = theme.primaryAccent,
                                    contentColor = theme.onPrimaryAccent
                                )
                            ) {
                                if (isUpdatingLists) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Update,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(if (isUpdatingLists) "Updating Filter Lists..." else "Update Filter Lists Now")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalBrowserTheme.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = theme.surfaceElevated,
        border = BorderStroke(0.75.dp, theme.glassBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = theme.primaryAccent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                color = theme.onSurfaceMuted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun ShieldToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                color = if (enabled) theme.onSurface else theme.onSurfaceMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = theme.onSurfaceMuted,
                fontSize = 11.sp
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = theme.surface,
                checkedTrackColor = theme.primaryAccent
            )
        )
    }
}
