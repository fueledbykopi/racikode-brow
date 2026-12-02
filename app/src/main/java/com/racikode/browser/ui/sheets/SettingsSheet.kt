package com.racikode.browser.ui.sheets

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.BuildConfig
import com.racikode.browser.browser.SafariBarLayout
import com.racikode.browser.browser.SearchEngine
import com.racikode.browser.data.BrowserPreferences
import com.racikode.browser.data.PreferencesManager
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    prefs: BrowserPreferences,
    preferencesManager: PreferencesManager,
    onOpenThemePicker: () -> Unit,
    onOpenToolbarCustomization: () -> Unit,
    onOpenEyeCare: () -> Unit,
    onOpenDnsSettings: () -> Unit,
    onOpenShields: () -> Unit,
    onOpenOnboarding: () -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onClearBrowsingData: () -> Unit,
    onApplyWebPreferences: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val context = LocalContext.current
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Settings",
                color = theme.onSurface,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            // Safari Tab Bar Layout Picker (Compact / Bottom / Top)
            SettingsSectionCard(title = "Safari Tabs Layout") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SafariBarLayout.entries.forEach { layoutOption ->
                        val selected = prefs.safariBarLayout == layoutOption
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { preferencesManager.setSafariBarLayout(layoutOption) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) theme.primaryAccent.copy(alpha = 0.18f) else theme.surface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 0.75.dp,
                                color = if (selected) theme.primaryAccent else theme.glassBorder
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = layoutOption.displayName,
                                    color = if (selected) theme.primaryAccent else theme.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = when (layoutOption) {
                                        SafariBarLayout.BOTTOM -> "Default 5-Icon"
                                        SafariBarLayout.COMPACT -> "iOS 26 Pill"
                                        SafariBarLayout.TOP -> "Top Bar"
                                    },
                                    color = theme.onSurfaceMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }

            // Appearance & Theme Card
            SettingsSectionCard(title = "Appearance & Safari Controls") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenThemePicker()
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = theme.primaryAccent)
                        Column {
                            Text("Theme", color = theme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(prefs.selectedTheme.displayName, color = theme.onSurfaceMuted, fontSize = 12.sp)
                        }
                    }
                    Text("Change", color = theme.primaryAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenToolbarCustomization()
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = theme.primaryAccent)
                        Column {
                            Text("Customize Toolbar Icons", color = theme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("${prefs.toolbarActions.size} active icons", color = theme.onSurfaceMuted, fontSize = 12.sp)
                        }
                    }
                    Text("Edit", color = theme.primaryAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenEyeCare()
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.NightlightRound, contentDescription = null, tint = theme.primaryAccent)
                        Column {
                            Text("Eye Care & Screen Dimmer", color = theme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (prefs.eyeCareEnabled) {
                                    "ON • Warm ${(prefs.eyeCareWarmth * 100).roundToInt()}% • Dim ${(prefs.screenDimmerLevel * 100).roundToInt()}%"
                                } else {
                                    "Off • Blue-light filter & night dimmer"
                                },
                                color = theme.onSurfaceMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Text("Adjust", color = theme.primaryAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                SettingsSwitchRow(
                    title = "Auto-Hide Floating Bar on Scroll",
                    subtitle = "Compact Safari capsule pill while reading",
                    checked = prefs.autoHideBottomBar,
                    onCheckedChange = { preferencesManager.setAutoHideBottomBar(it) }
                )
                SettingsSwitchRow(
                    title = "Swipe Pill to Switch Tabs",
                    subtitle = "Drag horizontally across the address bar",
                    checked = prefs.swipeTabsEnabled,
                    onCheckedChange = { preferencesManager.setSwipeTabsEnabled(it) }
                )
                SettingsSwitchRow(
                    title = "Dark Mode Bawaan Website",
                    subtitle = "Gunakan tema gelap asli situs jika tersedia (tanpa invert)",
                    checked = prefs.preferNativeWebsiteDarkMode,
                    onCheckedChange = {
                        preferencesManager.setPreferNativeWebsiteDarkMode(it)
                        onApplyWebPreferences()
                    }
                )
                SettingsSwitchRow(
                    title = "Force Dark Mode (Fallback)",
                    subtitle = "Gelapkan situs terang yang tidak punya dark mode bawaan",
                    checked = prefs.forceDarkWeb,
                    onCheckedChange = {
                        preferencesManager.setForceDarkWeb(it)
                        onApplyWebPreferences()
                    }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenOnboarding()
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = theme.primaryAccent)
                        Column {
                            Text("Fitur Unggulan BrowserGuweh", color = theme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("Lihat panduan singkat fitur utama", color = theme.onSurfaceMuted, fontSize = 12.sp)
                        }
                    }
                    Text("Lihat", color = theme.primaryAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                SettingsSwitchRow(
                    title = "Default to Desktop Mode",
                    subtitle = "Load desktop web layout on new tabs",
                    checked = prefs.desktopModeDefault,
                    onCheckedChange = { preferencesManager.setDesktopModeDefault(it) }
                )
            }

            // Search Engine Section
            SettingsSectionCard(title = "Default Search Engine") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    items(SearchEngine.entries) { engine ->
                        val selected = engine == prefs.searchEngine
                        Surface(
                            modifier = Modifier.clickable { preferencesManager.setSearchEngine(engine) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) theme.primaryAccent.copy(alpha = 0.2f) else theme.surface,
                            border = BorderStroke(1.dp, if (selected) theme.primaryAccent else theme.glassBorder)
                        ) {
                            Text(
                                text = engine.displayName,
                                color = if (selected) theme.primaryAccent else theme.onSurfaceMuted,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Internet & DNS Tweaks Section
            SettingsSectionCard(title = "Internet & Secure DNS (DoH)") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenDnsSettings()
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = theme.primaryAccent)
                        Column {
                            Text("DNS Provider & Custom DNS", color = theme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            val activeDnsLabel = if (prefs.dnsProvider.id == "custom" && prefs.customDnsAddress.isNotBlank()) {
                                "Custom: ${prefs.customDnsAddress}"
                            } else {
                                prefs.dnsProvider.displayName
                            }
                            Text(activeDnsLabel, color = theme.onSurfaceMuted, fontSize = 12.sp)
                        }
                    }
                    Text("Configure", color = theme.primaryAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Media & Playback Section (YouTube Background Play + Widevine DRM)
            SettingsSectionCard(title = "Media & DRM Playback") {
                SettingsSwitchRow(
                    title = "YouTube & Media Background Play",
                    subtitle = "Tetap putar audio YouTube saat layar mati atau pindah aplikasi",
                    checked = prefs.backgroundMediaPlayback,
                    onCheckedChange = {
                        preferencesManager.setBackgroundMediaPlayback(it)
                        onApplyWebPreferences()
                    }
                )
                SettingsSwitchRow(
                    title = "Widevine DRM Support",
                    subtitle = "Aktifkan pemutaran konten terproteksi (Netflix, Spotify, Vidio, dll.)",
                    checked = prefs.widevineDrmEnabled,
                    onCheckedChange = { preferencesManager.setWidevineDrmEnabled(it) }
                )
            }

            // Privacy & Ad Blocker Section
            SettingsSectionCard(title = "Privacy & Ultra Ad Blocker") {
                SettingsSwitchRow(
                    title = "BrowserGuweh Shields (Ultra)",
                    subtitle = "EasyList, uBlock, AdGuard DNS, ABPindo & YT ad pruner",
                    checked = prefs.shieldsEnabled,
                    onCheckedChange = { preferencesManager.setShieldsEnabled(it) }
                )
                SettingsSwitchRow(
                    title = "Always Ask Before Opening Apps",
                    subtitle = "Selalu tanyakan dulu jika website ingin membuka aplikasi eksternal",
                    checked = prefs.askBeforeOpeningApps,
                    onCheckedChange = { preferencesManager.setAskBeforeOpeningApps(it) }
                )
                SettingsSwitchRow(
                    title = "Strip Tracking Query Params",
                    subtitle = "Remove fbclid, gclid, utm_*, igshid from URLs",
                    checked = prefs.stripTrackingParams,
                    onCheckedChange = { preferencesManager.setStripTrackingParams(it) }
                )
                SettingsSwitchRow(
                    title = "Auto-Upgrade HTTP to HTTPS",
                    subtitle = "Upgrade insecure links automatically",
                    checked = prefs.httpsUpgrade,
                    onCheckedChange = { preferencesManager.setHttpsUpgrade(it) }
                )
                SettingsSwitchRow(
                    title = "Block Third-Party Cookies",
                    subtitle = "Prevent cross-site tracking cookies",
                    checked = prefs.blockThirdPartyCookies,
                    onCheckedChange = {
                        preferencesManager.setBlockThirdPartyCookies(it)
                        onApplyWebPreferences()
                    }
                )
                Text(
                    text = "Manage Filter Lists & Blocked Log →",
                    color = theme.primaryAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable {
                            onDismiss()
                            onOpenShields()
                        }
                        .padding(vertical = 8.dp)
                )
            }

            // Advanced Download Manager Settings
            SettingsSectionCard(title = "Advanced Download Engine") {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Text(
                        text = "Default Parallel Threads: ${prefs.downloadThreads}x",
                        color = theme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Slider(
                        value = prefs.downloadThreads.toFloat(),
                        onValueChange = { preferencesManager.setDownloadThreads(it.roundToInt()) },
                        valueRange = 1f..16f,
                        steps = 14
                    )

                    Text(
                        text = "Max Concurrent Downloads: ${prefs.maxConcurrentDownloads}",
                        color = theme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Slider(
                        value = prefs.maxConcurrentDownloads.toFloat(),
                        onValueChange = { preferencesManager.setMaxConcurrentDownloads(it.roundToInt()) },
                        valueRange = 1f..5f,
                        steps = 3
                    )

                    SettingsSwitchRow(
                        title = "Ask Before Downloading",
                        subtitle = "Confirm file name & thread count",
                        checked = prefs.askBeforeDownload,
                        onCheckedChange = { preferencesManager.setAskBeforeDownload(it) }
                    )
                }
            }

            // Default Browser & Data Management
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = theme.surfaceElevated)
                ) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = theme.primaryAccent, modifier = Modifier.size(18.dp))
                    Text(" Default App", color = theme.onSurface, fontSize = 13.sp)
                }

                Button(
                    onClick = onClearBrowsingData,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = theme.dangerRed.copy(alpha = 0.16f))
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = theme.dangerRed, modifier = Modifier.size(18.dp))
                    Text(" Clear Data", color = theme.dangerRed, fontSize = 13.sp)
                }
            }

            // About & Credit Section
            SettingsSectionCard(title = "About BrowserGuweh") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "BrowserGuweh v${BuildConfig.VERSION_NAME}",
                        color = theme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Fast, modern iOS-inspired browser • Android 9–15+ WebView Engine",
                        color = theme.onSurfaceMuted,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Made with love by vibecodingmom.ai",
                        color = theme.primaryAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable {
                                onOpenUrl("https://vibecodingmom.ai")
                                onDismiss()
                            }
                            .padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            color = theme.primaryAccent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = theme.surfaceElevated,
            border = BorderStroke(0.75.dp, theme.glassBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = theme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = theme.onSurfaceMuted, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
