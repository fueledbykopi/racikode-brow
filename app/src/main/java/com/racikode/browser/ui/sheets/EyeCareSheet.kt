package com.racikode.browser.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.EyeCarePreset
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EyeCareSheet(
    enabled: Boolean,
    warmth: Float,
    dimmerLevel: Float,
    onToggleEnabled: (Boolean) -> Unit,
    onWarmthChange: (Float) -> Unit,
    onDimmerChange: (Float) -> Unit,
    onApplyPreset: (EyeCarePreset) -> Unit,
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
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header with master switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFF9500).copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NightlightRound,
                            contentDescription = null,
                            tint = Color(0xFFFF9500),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Eye Care & Dimmer",
                            color = theme.onSurface,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Filter cahaya biru + peredup layar malam",
                            color = theme.onSurfaceMuted,
                            fontSize = 12.sp
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled
                )
            }

            // 1-Tap Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EyeCarePreset.entries.forEach { preset ->
                    val isMatched = enabled &&
                        kotlin.math.abs(warmth - preset.warmth) < 0.04f &&
                        kotlin.math.abs(dimmerLevel - preset.dimmer) < 0.04f

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onApplyPreset(preset) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isMatched) Color(0xFFFF9500).copy(alpha = 0.2f) else theme.surfaceElevated,
                        border = BorderStroke(
                            width = if (isMatched) 1.5.dp else 0.75.dp,
                            color = if (isMatched) Color(0xFFFF9500) else theme.glassBorder
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = preset.label,
                                color = if (isMatched) Color(0xFFFF9500) else theme.onSurface,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${(preset.warmth * 100).roundToInt()}% • Dim ${(preset.dimmer * 100).roundToInt()}%",
                                color = theme.onSurfaceMuted,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            // Blue-Light Filter Warmth Slider
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = Color(0xFFFF9500),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Blue-Light Filter (Warmth)",
                                color = theme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "${(warmth * 100).roundToInt()}%",
                            color = Color(0xFFFF9500),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFFE2E8F0), Color(0xFFFFCC80), Color(0xFFFF8F00))
                                )
                            )
                    )

                    Slider(
                        value = warmth,
                        onValueChange = {
                            if (!enabled) onToggleEnabled(true)
                            onWarmthChange(it)
                        },
                        valueRange = 0f..0.85f
                    )
                }
            }

            // Screen Dimmer Slider
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BrightnessLow,
                                contentDescription = null,
                                tint = theme.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Extra Screen Dimmer",
                                color = theme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "${(dimmerLevel * 100).roundToInt()}%",
                            color = theme.primaryAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "Redupkan layar lebih gelap dari batas minimum sistem (maks 75% agar tetap aman terlihat).",
                        color = theme.onSurfaceMuted,
                        fontSize = 11.sp
                    )

                    Slider(
                        value = dimmerLevel,
                        onValueChange = {
                            if (!enabled) onToggleEnabled(true)
                            onDimmerChange(it)
                        },
                        valueRange = 0f..0.75f
                    )
                }
            }
        }
    }
}
