package com.racikode.browser.ui.sheets

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.BuildConfig
import com.racikode.browser.browser.SearchEngine
import com.racikode.browser.data.BrowserPreferences
import com.racikode.browser.data.PreferencesManager
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlin.math.roundToInt

private enum class SettingsPage(val title: String) {
    ROOT("Settings"),
    PRIVACY("Shields & Privacy"),
    DOWNLOADS("Video & Downloads"),
    PERFORMANCE("Speed, RAM & Media"),
    DATA("History & Data"),
    ABOUT("About BrowserGuweh")
}

/**
 * Clean, uncluttered minimalist Settings hub with focused drill-down categories
 * instead of a crowded single-page wall of toggles.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    prefs: BrowserPreferences,
    preferencesManager: PreferencesManager,
    extractorVersion: String = "",
    isUpdatingExtractorRules: Boolean = false,
    onUpdateExtractorRules: () -> Unit = {},
    onToggleKeepAlive: (Boolean) -> Unit = {},
    onRequestBatteryOptimizationExemption: () -> Unit = {},
    onOpenAppearance: () -> Unit,
    onOpenDnsSettings: () -> Unit,
    onOpenShields: () -> Unit,
    onOpenOnboarding: () -> Unit = {},
    onImportHistory: () -> Unit = {},
    onExportHistoryJson: () -> Unit = {},
    onExportHistoryCsv: () -> Unit = {},
    onOpenUrl: (String) -> Unit,
    onClearBrowsingData: () -> Unit,
    onApplyWebPreferences: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var currentPage by remember { mutableStateOf(SettingsPage.ROOT) }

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
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header with clean back navigation on sub-pages
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (currentPage != SettingsPage.ROOT) {
                    IconButton(
                        onClick = { currentPage = SettingsPage.ROOT },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBackIosNew,
                            contentDescription = "Back",
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = currentPage.title,
                    color = theme.onSurface,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            AnimatedContent(targetState = currentPage, label = "settings_page") { page ->
                when (page) {
                    SettingsPage.ROOT -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsCard {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Palette,
                                    iconTint = theme.primaryAccent,
                                    title = "Appearance & Layout",
                                    subtitle = if (theme.isSpeedMode) {
                                        "Speed Mode (Ultra Minimal • Tanpa Blur)"
                                    } else {
                                        "${prefs.chromeUiStyle.displayName} • ${prefs.blurMode.displayName} ${(prefs.blurIntensity * 100f).toInt()}%"
                                    },
                                    onClick = { onDismiss(); onOpenAppearance() }
                                )
                                SettingsDivider()
                                SettingsNavRow(
                                    icon = Icons.Rounded.Shield,
                                    iconTint = theme.shieldGreen,
                                    title = "Shields, Ad Blocker & DNS",
                                    subtitle = if (prefs.shieldsEnabled) {
                                        "Ultra ON • Anti-Hijack ${if (prefs.blockVideoClickHijack) "ON" else "OFF"}"
                                    } else "Shields OFF",
                                    onClick = { currentPage = SettingsPage.PRIVACY }
                                )
                                SettingsDivider()
                                SettingsNavRow(
                                    icon = Icons.Rounded.DownloadForOffline,
                                    iconTint = theme.primaryAccent,
                                    title = "Video Grabber & Downloads",
                                    subtitle = "${prefs.downloadThreads}x threads • Rules ${extractorVersion.ifBlank { "auto" }}",
                                    onClick = { currentPage = SettingsPage.DOWNLOADS }
                                )
                                SettingsDivider()
                                SettingsNavRow(
                                    icon = Icons.Rounded.Speed,
                                    iconTint = theme.secondaryAccent,
                                    title = "Speed, RAM & Media",
                                    subtitle = "${prefs.searchEngine.displayName} • RAM Keep-Alive ${if (prefs.keepAliveInRam) "ON" else "OFF"}",
                                    onClick = { currentPage = SettingsPage.PERFORMANCE }
                                )
                                SettingsDivider()
                                SettingsNavRow(
                                    icon = Icons.Rounded.History,
                                    iconTint = theme.onSurfaceMuted,
                                    title = "History & Data",
                                    subtitle = "Import Chrome/Brave/Firefox, ekspor & bersihkan data",
                                    onClick = { currentPage = SettingsPage.DATA }
                                )
                                SettingsDivider()
                                SettingsNavRow(
                                    icon = Icons.Rounded.Info,
                                    iconTint = theme.onSurfaceMuted,
                                    title = "Default App & About",
                                    subtitle = "v${BuildConfig.VERSION_NAME} • vibecodingmom.ai",
                                    onClick = { currentPage = SettingsPage.ABOUT }
                                )
                            }
                        }
                    }

                    SettingsPage.PRIVACY -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsCard {
                                SettingsSwitchRow(
                                    title = "Ultra Ad Blocker (Max)",
                                    subtitle = "EasyList, uBlock, HaGeZi, AdGuard, ABPindo & YT ad blocker",
                                    checked = prefs.shieldsEnabled,
                                    onCheckedChange = { preferencesManager.setShieldsEnabled(it) }
                                )
                                SettingsDivider()
                                SettingsSwitchRow(
                                    title = "Anti-Hijack Klik Video (Default)",
                                    subtitle = "Blokir overlay iklan transparan, pop-under & redirect otomatis ke aplikasi lain saat klik video",
                                    checked = prefs.blockVideoClickHijack,
                                    onCheckedChange = {
                                        preferencesManager.setBlockVideoClickHijack(it)
                                        onApplyWebPreferences()
                                    }
                                )
                                SettingsDivider()
                                SettingsSwitchRow(
                                    title = "Tanya Sebelum Buka Aplikasi Lain",
                                    subtitle = "Konfirmasi jika link ingin membuka aplikasi eksternal",
                                    checked = prefs.askBeforeOpeningApps,
                                    onCheckedChange = { preferencesManager.setAskBeforeOpeningApps(it) }
                                )
                                SettingsDivider()
                                SettingsSwitchRow(
                                    title = "Strip Tracking & Auto HTTPS",
                                    subtitle = "Hapus fbclid/utm_* & paksa enkripsi HTTPS",
                                    checked = prefs.stripTrackingParams && prefs.httpsUpgrade,
                                    onCheckedChange = {
                                        preferencesManager.setStripTrackingParams(it)
                                        preferencesManager.setHttpsUpgrade(it)
                                    }
                                )
                                SettingsDivider()
                                SettingsSwitchRow(
                                    title = "Block 3rd-Party Cookies",
                                    subtitle = "Cegah pelacakan lintas situs",
                                    checked = prefs.blockThirdPartyCookies,
                                    onCheckedChange = {
                                        preferencesManager.setBlockThirdPartyCookies(it)
                                        onApplyWebPreferences()
                                    }
                                )
                            }

                            SettingsCard {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Shield,
                                    iconTint = theme.shieldGreen,
                                    title = "Kelola Filter Lists (14 Lists)",
                                    subtitle = "Lihat log terblokir & update daftar filter",
                                    onClick = { onDismiss(); onOpenShields() }
                                )
                                SettingsDivider()
                                SettingsNavRow(
                                    icon = Icons.Rounded.Dns,
                                    iconTint = theme.primaryAccent,
                                    title = "Secure DNS (DoH)",
                                    subtitle = if (prefs.dnsProvider.id == "custom" && prefs.customDnsAddress.isNotBlank()) {
                                        "Custom: ${prefs.customDnsAddress}"
                                    } else prefs.dnsProvider.displayName,
                                    onClick = { onDismiss(); onOpenDnsSettings() }
                                )
                            }
                        }
                    }

                    SettingsPage.DOWNLOADS -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsCard {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Video Grabber Rules (${extractorVersion.ifBlank { "default" }})",
                                        color = theme.onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Aturan ekstraksi YouTube & situs video diperbarui berkala otomatis setiap 24 jam tanpa perlu update APK.",
                                        color = theme.onSurfaceMuted,
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp
                                    )
                                    Button(
                                        onClick = onUpdateExtractorRules,
                                        enabled = !isUpdatingExtractorRules,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = theme.primaryAccent,
                                            contentColor = theme.onPrimaryAccent
                                        )
                                    ) {
                                        if (isUpdatingExtractorRules) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = theme.onPrimaryAccent
                                            )
                                        } else {
                                            Icon(Icons.Rounded.Update, null, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isUpdatingExtractorRules) "Memperbarui..." else "Update Extractor Rules Sekarang")
                                    }
                                }
                            }

                            SettingsCard {
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    Text(
                                        text = "Parallel Download Threads: ${prefs.downloadThreads}x",
                                        color = theme.onSurface,
                                        fontSize = 13.5.sp,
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
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Slider(
                                        value = prefs.maxConcurrentDownloads.toFloat(),
                                        onValueChange = { preferencesManager.setMaxConcurrentDownloads(it.roundToInt()) },
                                        valueRange = 1f..5f,
                                        steps = 3
                                    )
                                    SettingsDivider()
                                    SettingsSwitchRow(
                                        title = "Konfirmasi Sebelum Unduh",
                                        subtitle = "Pilih nama file & jumlah thread",
                                        checked = prefs.askBeforeDownload,
                                        onCheckedChange = { preferencesManager.setAskBeforeDownload(it) }
                                    )
                                }
                            }
                        }
                    }

                    SettingsPage.PERFORMANCE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsCard {
                                SettingsSwitchRow(
                                    title = "Keep Browser Alive di RAM",
                                    subtitle = "Cegah Android menutup browser & unduhan di background atau hilang dari Recent Apps",
                                    checked = prefs.keepAliveInRam,
                                    onCheckedChange = {
                                        preferencesManager.setKeepAliveInRam(it)
                                        onToggleKeepAlive(it)
                                    }
                                )
                                SettingsDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onRequestBatteryOptimizationExemption() }
                                        .padding(vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.BatteryChargingFull, null, tint = theme.shieldGreen, modifier = Modifier.size(20.dp))
                                        Column {
                                            Text("Bebaskan dari Pembatasan Baterai", color = theme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                            Text("Wajib di Xiaomi/Oppo/Vivo/Samsung agar download tak mati", color = theme.onSurfaceMuted, fontSize = 11.sp)
                                        }
                                    }
                                    Icon(Icons.Rounded.ChevronRight, null, tint = theme.onSurfaceMuted)
                                }
                            }

                            SettingsCard {
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    Text("Search Engine", color = theme.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(6.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(SearchEngine.entries) { engine ->
                                            val selected = engine == prefs.searchEngine
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { preferencesManager.setSearchEngine(engine) },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (selected) theme.primaryAccent.copy(alpha = 0.2f) else theme.surface,
                                                border = BorderStroke(1.dp, if (selected) theme.primaryAccent else theme.glassBorder)
                                            ) {
                                                Text(
                                                    text = engine.displayName,
                                                    color = if (selected) theme.primaryAccent else theme.onSurfaceMuted,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                SettingsDivider()
                                SettingsSwitchRow(
                                    title = "Background Media Play (YouTube)",
                                    subtitle = "Tetap putar audio saat layar mati atau pindah aplikasi",
                                    checked = prefs.backgroundMediaPlayback,
                                    onCheckedChange = {
                                        preferencesManager.setBackgroundMediaPlayback(it)
                                        onApplyWebPreferences()
                                    }
                                )
                                if (prefs.backgroundMediaPlayback) {
                                    SettingsDivider()
                                    SettingsSwitchRow(
                                        title = "Native Audio Engine (Anti Putus-Putus)",
                                        subtitle = "Putar audio-only YouTube via ExoPlayer saat layar mati/background (hemat baterai & 0% patah-patah)",
                                        checked = prefs.nativeYoutubeBgAudio,
                                        onCheckedChange = { preferencesManager.setNativeYoutubeBgAudio(it) }
                                    )
                                }
                                SettingsDivider()
                                SettingsSwitchRow(
                                    title = "Widevine DRM",
                                    subtitle = "Dukung pemutaran streaming terproteksi",
                                    checked = prefs.widevineDrmEnabled,
                                    onCheckedChange = { preferencesManager.setWidevineDrmEnabled(it) }
                                )
                                SettingsDivider()
                                SettingsSwitchRow(
                                    title = "Default Desktop Mode",
                                    subtitle = "Buka tab baru dalam tampilan desktop",
                                    checked = prefs.desktopModeDefault,
                                    onCheckedChange = { preferencesManager.setDesktopModeDefault(it) }
                                )
                            }
                        }
                    }

                    SettingsPage.DATA -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsCard {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Import & Export Riwayat",
                                        color = theme.onSurface,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Dukung file Chrome, Brave, Firefox, Edge, Safari (JSON, CSV, HTML, SQLite).",
                                        color = theme.onSurfaceMuted,
                                        fontSize = 12.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = onImportHistory,
                                            modifier = Modifier.weight(1.1f),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = theme.primaryAccent,
                                                contentColor = theme.onPrimaryAccent
                                            )
                                        ) {
                                            Text("Import", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = onExportHistoryJson,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("JSON", color = theme.onSurface, fontSize = 12.sp)
                                        }
                                        OutlinedButton(
                                            onClick = onExportHistoryCsv,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("CSV", color = theme.onSurface, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = onClearBrowsingData,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = theme.dangerRed.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Rounded.CleaningServices, null, tint = theme.dangerRed, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clear History, Cookies & Cache", color = theme.dangerRed, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    SettingsPage.ABOUT -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsCard {
                                SettingsNavRow(
                                    icon = Icons.Rounded.Language,
                                    iconTint = theme.primaryAccent,
                                    title = "Jadikan Browser Utama",
                                    subtitle = "Atur BrowserGuweh sebagai Default Browser Android",
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            )
                                        }
                                    }
                                )
                                SettingsDivider()
                                SettingsNavRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    iconTint = theme.primaryAccent,
                                    title = "Panduan Fitur Unggulan",
                                    subtitle = "Lihat ringkasan fitur BrowserGuweh",
                                    onClick = { onDismiss(); onOpenOnboarding() }
                                )
                            }

                            SettingsCard {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("BrowserGuweh v${BuildConfig.VERSION_NAME}", color = theme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Text("Fast, minimalist frosted-glass browser for Android", color = theme.onSurfaceMuted, fontSize = 12.sp)
                                    Text(
                                        text = "Made with love by vibecodingmom.ai",
                                        color = theme.primaryAccent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clickable { onOpenUrl("https://vibecodingmom.ai"); onDismiss() }
                                            .padding(top = 4.dp)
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
private fun SettingsCard(content: @Composable () -> Unit) {
    val theme = LocalBrowserTheme.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = theme.surfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(0.75.dp, theme.glassBorder.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsDivider() {
    val theme = LocalBrowserTheme.current
    HorizontalDivider(
        color = theme.glassBorder.copy(alpha = 0.35f),
        thickness = 0.5.dp
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = theme.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = theme.onSurfaceMuted, fontSize = 11.5.sp)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = theme.onSurfaceMuted, modifier = Modifier.size(18.dp))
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
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = theme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = theme.onSurfaceMuted, fontSize = 11.5.sp, lineHeight = 15.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
