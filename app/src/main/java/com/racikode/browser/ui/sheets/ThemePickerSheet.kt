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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.ui.theme.BrowserThemeId
import com.racikode.browser.ui.theme.BrowserThemes
import com.racikode.browser.ui.theme.LocalBrowserTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    selectedThemeId: BrowserThemeId,
    forceDarkWeb: Boolean,
    onSelectTheme: (BrowserThemeId) -> Unit,
    onToggleForceDarkWeb: (Boolean) -> Unit,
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
                text = "Choose Browser Theme",
                color = theme.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Live Safari glass styling, gradients, accents & HUD motifs",
                color = theme.onSurfaceMuted,
                fontSize = 13.sp
            )

            // Force Dark Web Pages toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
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
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Auto-darken bright webpages (Android 9+)",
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

            // All 7 Themes Preview Cards
            BrowserThemeId.entries.forEach { candidate ->
                val palette = BrowserThemes.paletteFor(candidate)
                val selected = candidate == selectedThemeId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectTheme(candidate) },
                    shape = RoundedCornerShape(18.dp),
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
                                    listOf(palette.gradientTop, palette.background)
                                )
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            // Mini swatches
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(palette.primaryAccent, palette.secondaryAccent, palette.tertiaryAccent)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = candidate.badgeTag,
                                    color = palette.surface,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Column {
                                Text(
                                    text = candidate.displayName,
                                    color = palette.onBackground,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = candidate.subtitle,
                                    color = palette.onSurfaceMuted,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                // Mini Safari Pill preview
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .width(56.dp)
                                            .height(10.dp)
                                            .clip(CircleShape)
                                            .background(palette.primaryAccent)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .height(10.dp)
                                            .clip(CircleShape)
                                            .background(palette.secondaryAccent)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(16.dp)
                                            .height(10.dp)
                                            .clip(CircleShape)
                                            .background(palette.tertiaryAccent)
                                    )
                                }
                            }
                        }

                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
