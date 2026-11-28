package com.racikode.browser.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.racikode.browser.ui.theme.LocalBrowserTheme

/**
 * Authentic iOS 26 Liquid Glass container with translucent refractive fill,
 * top-to-bottom specular highlight rim, and floating ambient depth.
 */
@Composable
fun LiquidGlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    isPrivate: Boolean = false,
    tintOverride: Color? = null,
    elevation: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val theme = LocalBrowserTheme.current
    val baseFill = tintOverride ?: if (isPrivate) {
        theme.privatePill.copy(alpha = 0.86f)
    } else if (theme.isDark) {
        theme.glassPill.copy(alpha = 0.80f)
    } else {
        Color(0xD9FFFFFF)
    }

    val specularTop = if (theme.isDark || isPrivate) {
        Color.White.copy(alpha = 0.30f)
    } else {
        Color.White.copy(alpha = 0.92f)
    }
    val specularBottom = if (theme.isDark || isPrivate) {
        theme.glassBorder.copy(alpha = 0.45f)
    } else {
        Color(0x388A9AB0)
    }

    Surface(
        modifier = modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = if (theme.isDark) Color.Black.copy(alpha = 0.65f) else Color(0x2A0F172A),
            spotColor = if (theme.isDark) Color.Black.copy(alpha = 0.72f) else Color(0x300F172A)
        ),
        shape = shape,
        color = baseFill,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    specularTop,
                    theme.glassBorder.copy(alpha = 0.25f),
                    specularBottom
                )
            )
        )
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (theme.isDark || isPrivate) 0.11f else 0.34f),
                        Color.Transparent,
                        Color.Black.copy(alpha = if (theme.isDark || isPrivate) 0.12f else 0.03f)
                    )
                )
            ),
            content = content
        )
    }
}

/**
 * Iconic iOS 26 detached circular Liquid Glass button (used for ‹ Back, ••• More, +, ✓ Done).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    size: Dp = 46.dp,
    isPrivate: Boolean = false,
    accentFill: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glass_circle_scale"
    )

    LiquidGlassContainer(
        modifier = modifier
            .size(size)
            .scale(scale),
        shape = CircleShape,
        isPrivate = isPrivate,
        tintOverride = accentFill,
        elevation = 12.dp
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}
