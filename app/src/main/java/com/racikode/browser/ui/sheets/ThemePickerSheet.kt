package com.racikode.browser.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.ui.theme.BrowserThemeId
import com.racikode.browser.ui.theme.BrowserThemePalette
import com.racikode.browser.ui.theme.BrowserThemes
import com.racikode.browser.ui.theme.LocalBrowserTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    selectedThemeId: BrowserThemeId,
    forceDarkWeb: Boolean,
    syncAppIconWithTheme: Boolean,
    onSelectTheme: (BrowserThemeId) -> Unit,
    onToggleForceDarkWeb: (Boolean) -> Unit,
    onToggleSyncAppIcon: (Boolean) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Themes & App Icon",
                color = theme.onSurface,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Pilih tema browser — warna UI, glass surfaces, dan ikon aplikasi otomatis menyesuaikan!",
                color = theme.onSurfaceMuted,
                fontSize = 12.5.sp
            )

            // Quick toggles card: Sync App Icon + Force Dark Web
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = null,
                                tint = theme.primaryAccent
                            )
                            Column {
                                Text(
                                    text = "Sync App Icon with Theme",
                                    color = theme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Otomatis ubah ikon BrowserGuweh di home screen",
                                    color = theme.onSurfaceMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = syncAppIconWithTheme,
                            onCheckedChange = onToggleSyncAppIcon
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = theme.primaryAccent
                            )
                            Column {
                                Text(
                                    text = "Force Dark Mode on Websites",
                                    color = theme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Gelapkan situs terang + Native YouTube Dark",
                                    color = theme.onSurfaceMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = forceDarkWeb,
                            onCheckedChange = onToggleForceDarkWeb
                        )
                    }
                }
            }

            // All 7 Upgraded Themes with Live Adaptive App Icon Preview
            BrowserThemeId.entries.forEach { candidate ->
                val palette = BrowserThemes.paletteFor(candidate)
                val selected = candidate == selectedThemeId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onSelectTheme(candidate) },
                    shape = RoundedCornerShape(20.dp),
                    color = palette.background,
                    border = BorderStroke(
                        width = if (selected) 2.2.dp else 1.dp,
                        color = if (selected) palette.primaryAccent else palette.glassBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(palette.gradientTop, palette.gradientMid, palette.background)
                                )
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(13.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            // Live Preview of the Theme's Matching Launcher App Icon!
                            ThemeAppIconPreview(palette = palette)

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text(
                                        text = candidate.displayName,
                                        color = palette.onBackground,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = palette.primaryAccent.copy(alpha = 0.2f),
                                        border = BorderStroke(0.6.dp, palette.primaryAccent.copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = candidate.badgeTag,
                                            color = palette.primaryAccent,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = candidate.subtitle,
                                    color = palette.onSurfaceMuted,
                                    fontSize = 11.5.sp
                                )
                                Spacer(modifier = Modifier.height(7.dp))
                                // Mini UI Palette Strip Preview
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(46.dp)
                                            .height(9.dp)
                                            .clip(CircleShape)
                                            .background(palette.primaryAccent)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .height(9.dp)
                                            .clip(CircleShape)
                                            .background(palette.secondaryAccent)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(16.dp)
                                            .height(9.dp)
                                            .clip(CircleShape)
                                            .background(palette.tertiaryAccent)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(16.dp)
                                            .height(9.dp)
                                            .clip(CircleShape)
                                            .background(palette.surfaceElevated)
                                    )
                                }
                            }
                        }

                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeAppIconPreview(palette: BrowserThemePalette) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(palette.iconBackdropTop, palette.iconBackdropBottom)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension * 0.42f

            // Orbital glass ring
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = r,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = palette.primaryAccent.copy(alpha = 0.85f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Compass North-East Needle
            val northPath = Path().apply {
                moveTo(cx + r * 0.65f, cy - r * 0.65f)
                lineTo(cx + r * 0.16f, cy + r * 0.16f)
                lineTo(cx - r * 0.16f, cy - r * 0.16f)
                close()
            }
            drawPath(northPath, color = palette.primaryAccent)

            // Compass South-West Wing
            val southPath = Path().apply {
                moveTo(cx - r * 0.65f, cy + r * 0.65f)
                lineTo(cx - r * 0.16f, cy - r * 0.16f)
                lineTo(cx + r * 0.16f, cy + r * 0.16f)
                close()
            }
            drawPath(southPath, color = Color.White.copy(alpha = 0.94f))

            // Center core dot
            drawCircle(color = Color.White, radius = 3.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = palette.primaryAccent, radius = 1.5.dp.toPx(), center = Offset(cx, cy))
        }
    }
}
