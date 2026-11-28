package com.racikode.browser.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.ui.theme.LocalBrowserTheme

/**
 * Apple iOS 26 Liquid Glass lens surface:
 * - Translucent frosted glass core with multi-stop chromatic depth
 * - Curved upper inner lens specular highlight (creates authentic 3D liquid volume)
 * - Prismatic hairline rim (bright luminous top arc, subtle mid sides, gentle bottom caustics)
 * - Soft floating ambient shadow
 */
@Composable
fun LiquidGlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    isPrivate: Boolean = false,
    tintOverride: Color? = null,
    elevation: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val theme = LocalBrowserTheme.current
    val darkGlass = theme.isDark || isPrivate

    val baseFill = tintOverride ?: when {
        isPrivate -> Color(0xBD1B1A24)
        theme.isDark -> theme.glassPill.copy(alpha = 0.72f)
        else -> Color(0xC9F9FBFF)
    }

    val rimBrush = if (darkGlass) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.44f),
            0.22f to theme.secondaryAccent.copy(alpha = 0.22f),
            0.55f to theme.glassBorder.copy(alpha = 0.20f),
            0.85f to Color.White.copy(alpha = 0.14f),
            1.0f to Color.White.copy(alpha = 0.28f)
        )
    } else {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.98f),
            0.25f to Color(0x99E0ECFF),
            0.55f to Color(0x3894A3B8),
            0.85f to Color(0x55FFFFFF),
            1.0f to Color(0x99FFFFFF)
        )
    }

    val innerLensSheen = if (darkGlass) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.17f),
            0.42f to Color.White.copy(alpha = 0.04f),
            0.60f to Color.Transparent,
            1.0f to theme.primaryAccent.copy(alpha = 0.08f)
        )
    } else {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.62f),
            0.40f to Color.White.copy(alpha = 0.14f),
            0.65f to Color(0x080A84FF),
            1.0f to Color(0x140F172A)
        )
    }

    Surface(
        modifier = modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = if (darkGlass) Color.Black.copy(alpha = 0.75f) else Color(0x280B192C),
            spotColor = if (darkGlass) Color.Black.copy(alpha = 0.80f) else Color(0x330B192C)
        ),
        shape = shape,
        color = baseFill,
        border = BorderStroke(width = 1.15.dp, brush = rimBrush)
    ) {
        Box(
            modifier = Modifier.background(innerLensSheen),
            content = content
        )
    }
}

/**
 * Iconic iOS 26 detached circular Liquid Glass orb button with tactile bouncy press physics.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    size: Dp = 44.dp,
    isPrivate: Boolean = false,
    accentFill: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.89f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glass_orb_scale"
    )

    LiquidGlassContainer(
        modifier = modifier
            .size(size)
            .scale(scale),
        shape = CircleShape,
        isPrivate = isPrivate,
        tintOverride = accentFill,
        elevation = 14.dp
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

/**
 * Authentic Apple Safari overlapping-squares Tab Switcher glyph with live tab count
 * and optional Tab Group color ring accent.
 */
@Composable
fun SafariTabsGlyph(
    tabCount: Int,
    color: Color,
    groupAccentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 1.7.dp.toPx()
            val radiusPx = 4.2.dp.toPx()
            val backSize = Size(size.width * 0.68f, size.height * 0.68f)
            val frontSize = Size(size.width * 0.72f, size.height * 0.72f)

            // Back overlapping Safari square (top-right offset)
            drawRoundRect(
                color = (groupAccentColor ?: color).copy(alpha = 0.58f),
                topLeft = Offset(size.width - backSize.width - 1f, 1f),
                size = backSize,
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = strokePx)
            )
            // Front primary Safari square (bottom-left, 15.dp x 15.dp)
            drawRoundRect(
                color = color,
                topLeft = Offset(1f, size.height - frontSize.height - 1f),
                size = frontSize,
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = strokePx)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (tabCount > 99) "99" else tabCount.toString(),
                color = color,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
