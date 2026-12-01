package com.racikode.browser.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Non-intercepting full-screen Eye Care (warm blue-light filter) + Screen Dimmer overlay.
 * Passes 100% of touch events through to WebView and browser controls underneath.
 */
@Composable
fun EyeCareOverlay(
    enabled: Boolean,
    warmth: Float,
    dimmerLevel: Float,
    modifier: Modifier = Modifier
) {
    val targetWarmAlpha = if (enabled) (warmth.coerceIn(0f, 0.85f) * 0.40f) else 0f
    val targetDimAlpha = if (enabled) dimmerLevel.coerceIn(0f, 0.75f) else 0f

    val warmAlpha by animateFloatAsState(
        targetValue = targetWarmAlpha,
        animationSpec = tween(durationMillis = 240),
        label = "eye_care_warm_alpha"
    )
    val dimAlpha by animateFloatAsState(
        targetValue = targetDimAlpha,
        animationSpec = tween(durationMillis = 240),
        label = "eye_care_dim_alpha"
    )

    if (warmAlpha > 0.002f || dimAlpha > 0.002f) {
        Box(modifier = modifier.fillMaxSize()) {
            if (warmAlpha > 0.002f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFFF8F1F).copy(alpha = warmAlpha))
                )
            }
            if (dimAlpha > 0.002f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha))
                )
            }
        }
    }
}
