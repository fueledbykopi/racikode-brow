package com.racikode.browser.ui.sheets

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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.ChromeUiStyle
import com.racikode.browser.browser.SafariBarLayout
import com.racikode.browser.data.BrowserPreferences
import com.racikode.browser.ui.theme.BrowserThemeId
import com.racikode.browser.ui.theme.BrowserThemes
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlin.math.roundToInt

/**
 * Unified Appearance Hub combining Themes & App Icon, Frosted Blur Intensity, Tabs/Bar Layout,
 * iOS Chrome Style (#2-#5), Custom Toolbar Icons, Eye Care, and Website Dark Mode in one clean sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSheet(
    prefs: BrowserPreferences,
    onSelectTheme: (BrowserThemeId) -> Unit,
    onOpenFullThemePicker: () -> Unit,
    onToggleSyncAppIcon: (Boolean) -> Unit,
    onSelectBlurMode: (com.racikode.browser.data.BlurMode) -> Unit = {},
    onBlurIntensityChange: (Float) -> Unit = {},
    onSelectBarLayout: (SafariBarLayout) -> Unit,
    onSelectChromeUiStyle: (ChromeUiStyle) -> Unit = {},
    onOpenToolbarCustomization: () -> Unit,
    onOpenEyeCare: () -> Unit,
    onToggleNativeWebDark: (Boolean) -> Unit,
    onToggleForceDarkWeb: (Boolean) -> Unit,
    onToggleAutoHideBar: (Boolean) -> Unit,
    onToggleSwipeTabs: (Boolean) -> Unit,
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = "Appearance",
                    color = theme.onSurface,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Atur tema, mode blur (Real / Fake / Tanpa Blur), layout bar & mode gelap",
                    color = theme.onSurfaceMuted,
                    fontSize = 12.5.sp
                )
            }

            // 1. Themes & Dynamic App Icon Section
            AppearanceSectionCard(
                title = "Themes",
                trailingAction = {
                    TextButton(onClick = { onDismiss(); onOpenFullThemePicker() }) {
                        Text("Semua Tema", color = theme.primaryAccent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    items(BrowserThemeId.entries) { candidate ->
                        val palette = BrowserThemes.paletteFor(candidate)
                        val selected = candidate == prefs.selectedTheme
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectTheme(candidate) },
                            shape = RoundedCornerShape(14.dp),
                            color = palette.background,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 0.85.dp,
                                color = if (selected) palette.primaryAccent else palette.glassBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(palette.primaryAccent)
                                )
                                Text(
                                    text = candidate.displayName,
                                    color = palette.onBackground,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.45f), thickness = 0.5.dp)

                // 3-Way Blur Mode Picker: Real Blur | Fake Blur (0 MB RAM) | Tanpa Blur
                val effectiveMode = if (theme.isSpeedMode) com.racikode.browser.data.BlurMode.NONE else prefs.blurMode
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Mode Blur Tema",
                        color = theme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (theme.isSpeedMode) {
                            "Speed Mode otomatis memakai Tanpa Blur demi kecepatan & RAM terendah"
                        } else {
                            effectiveMode.subtitle
                        },
                        color = theme.onSurfaceMuted,
                        fontSize = 11.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        com.racikode.browser.data.BlurMode.entries.forEach { modeOption ->
                            val selected = effectiveMode == modeOption
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !theme.isSpeedMode) {
                                        onSelectBlurMode(modeOption)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) theme.primaryAccent.copy(alpha = 0.18f) else theme.surface,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 0.75.dp,
                                    color = if (selected) theme.primaryAccent else theme.glassBorder
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = modeOption.displayName,
                                        color = if (selected) theme.primaryAccent else theme.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Text(
                                        text = when (modeOption) {
                                            com.racikode.browser.data.BlurMode.REAL -> "GPU Live"
                                            com.racikode.browser.data.BlurMode.FAKE -> "0 MB RAM"
                                            com.racikode.browser.data.BlurMode.NONE -> "Tercepat"
                                        },
                                        color = theme.onSurfaceMuted,
                                        fontSize = 9.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                if (effectiveMode != com.racikode.browser.data.BlurMode.NONE && !theme.isSpeedMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (effectiveMode == com.racikode.browser.data.BlurMode.FAKE) {
                                    "Transparansi Fake Blur"
                                } else {
                                    "Intensitas Blur"
                                },
                                color = theme.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${(prefs.blurIntensity * 100f).roundToInt()}%",
                                color = theme.primaryAccent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = prefs.blurIntensity,
                            onValueChange = onBlurIntensityChange,
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = theme.primaryAccent,
                                activeTrackColor = theme.primaryAccent
                            )
                        )
                    }
                }

                HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.45f), thickness = 0.5.dp)

                AppearanceSwitchRow(
                    title = "Sync App Icon with Theme",
                    subtitle = "Ikon home screen ikut berubah sesuai tema",
                    checked = prefs.syncAppIconWithTheme,
                    onCheckedChange = onToggleSyncAppIcon
                )
            }

            // 1.5 iOS Top & Bottom Bar Style Picker (#2 Safari Dynamic, #3 Smoked Dock, #4 iOS 26 Islands, #5 Safari Segmented, Classic)
            AppearanceSectionCard(title = "Gaya Bar Atas & Bawah (iOS)") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (theme.isSpeedMode) {
                            "Nonaktifkan Speed Mode untuk memakai gaya kaca iOS"
                        } else {
                            "Pilih tampilan Top Bar, Tab Group Strip & Bottom Bar (mendukung Real / Fake / Tanpa Blur)"
                        },
                        color = theme.onSurfaceMuted,
                        fontSize = 11.5.sp
                    )
                    ChromeUiStyle.entries.forEach { styleOption ->
                        val selected = prefs.chromeUiStyle == styleOption
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !theme.isSpeedMode) {
                                    onSelectChromeUiStyle(styleOption)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) theme.primaryAccent.copy(alpha = 0.16f) else theme.surface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 0.75.dp,
                                color = if (selected) theme.primaryAccent else theme.glassBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) theme.primaryAccent else theme.surfaceElevated,
                                    border = BorderStroke(
                                        0.75.dp,
                                        if (selected) theme.primaryAccent else theme.glassBorder
                                    )
                                ) {
                                    Text(
                                        text = styleOption.badge,
                                        color = if (selected) theme.onPrimaryAccent else theme.onSurface,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = styleOption.displayName,
                                        color = if (selected) theme.primaryAccent else theme.onSurface,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                    )
                                    Text(
                                        text = styleOption.description,
                                        color = theme.onSurfaceMuted,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Tabs & Address Bar Layout Section
            AppearanceSectionCard(title = "Tabs & Bar Layout") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val orderedLayouts = listOf(
                        SafariBarLayout.SLIM_TOP,
                        SafariBarLayout.TOP,
                        SafariBarLayout.COMPACT,
                        SafariBarLayout.BOTTOM
                    )
                    orderedLayouts.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { layoutOption ->
                                val selected = prefs.safariBarLayout == layoutOption
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectBarLayout(layoutOption) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) theme.primaryAccent.copy(alpha = 0.18f) else theme.surface,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 0.75.dp,
                                        color = if (selected) theme.primaryAccent else theme.glassBorder
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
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
                                                SafariBarLayout.SLIM_TOP -> "Langsing di atas saja"
                                                SafariBarLayout.TOP -> "Atas + Dock bawah"
                                                SafariBarLayout.COMPACT -> "iOS 26 Pill bawah"
                                                SafariBarLayout.BOTTOM -> "Classic Safari bawah"
                                            },
                                            color = theme.onSurfaceMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.45f), thickness = 0.5.dp)

                AppearanceSwitchRow(
                    title = "Auto-Hide Bar on Scroll",
                    subtitle = "Sembunyikan bar otomatis saat membaca",
                    checked = prefs.autoHideBottomBar,
                    onCheckedChange = onToggleAutoHideBar
                )
                AppearanceSwitchRow(
                    title = "Swipe Ikon Tab & Address Bar",
                    subtitle = "Geser kiri/kanan pada ikon Tab atau bar untuk pindah tab",
                    checked = prefs.swipeTabsEnabled,
                    onCheckedChange = onToggleSwipeTabs
                )
            }

            // 3. Custom Toolbar Icons Section
            AppearanceSectionCard(title = "Toolbar Icons") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDismiss(); onOpenToolbarCustomization() }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = theme.primaryAccent)
                        Column {
                            Text(
                                text = "Customize Toolbar Icons",
                                color = theme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = prefs.toolbarActions.joinToString(" • ") { it.label },
                                color = theme.onSurfaceMuted,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = theme.onSurfaceMuted
                    )
                }
            }

            // 4. Web Dark Mode & Eye Care Section
            AppearanceSectionCard(title = "Dark Mode & Eye Care") {
                AppearanceSwitchRow(
                    title = "Dark Mode Bawaan Website",
                    subtitle = "Aktifkan dark mode asli situs terlebih dahulu bila tersedia",
                    checked = prefs.preferNativeWebsiteDarkMode,
                    onCheckedChange = onToggleNativeWebDark
                )
                AppearanceSwitchRow(
                    title = "Force Dark Mode (Default)",
                    subtitle = "Otomatis gelapkan situs terang yang belum punya dark mode",
                    checked = prefs.forceDarkWeb,
                    onCheckedChange = onToggleForceDarkWeb
                )
                HorizontalDivider(color = theme.glassBorder.copy(alpha = 0.45f), thickness = 0.5.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDismiss(); onOpenEyeCare() }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.NightlightRound, contentDescription = null, tint = theme.primaryAccent)
                        Column {
                            Text(
                                text = "Eye Care & Screen Dimmer",
                                color = theme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (prefs.eyeCareEnabled) {
                                    "ON • Warm ${(prefs.eyeCareWarmth * 100).roundToInt()}% • Dim ${(prefs.screenDimmerLevel * 100).roundToInt()}%"
                                } else {
                                    "Filter cahaya biru & peredup layar malam"
                                },
                                color = theme.onSurfaceMuted,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = theme.onSurfaceMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceSectionCard(
    title: String,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = theme.surfaceElevated,
        border = BorderStroke(0.75.dp, theme.glassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title.uppercase(),
                    color = theme.primaryAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                trailingAction?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun AppearanceSwitchRow(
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
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = theme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = theme.onSurfaceMuted, fontSize = 11.5.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
