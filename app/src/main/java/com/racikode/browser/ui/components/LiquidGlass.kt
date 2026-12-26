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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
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
    blurRegion: BarBlurRegion = BarBlurRegion.BOTTOM,
    insideFrostedBar: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val theme = LocalBrowserTheme.current
    val darkGlass = theme.isDark || isPrivate

    // Ultra-lightweight flat path for Speed Mode: zero shadows, zero bitmaps, zero gradient passes!
    if (theme.isSpeedMode) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = tintOverride ?: if (isPrivate) theme.privatePill else theme.glassPill,
            border = BorderStroke(width = 0.85.dp, color = theme.glassBorder)
        ) {
            Box(content = content)
        }
        return
    }

    val liveBlur = LocalLiveBarBlur.current
    val effectiveBlurMode = liveBlur.blurMode

    // Ultra-fast solid path when user picks "Tanpa Blur" on ANY theme (zero shadows, zero bitmaps, zero alpha overdraw!)
    if (effectiveBlurMode == com.racikode.browser.data.BlurMode.NONE) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = tintOverride ?: if (isPrivate) theme.privatePill else theme.surface,
            border = BorderStroke(width = 0.8.dp, color = theme.glassBorder)
        ) {
            Box(content = content)
        }
        return
    }

    val isMinimalist = theme.motif == com.racikode.browser.ui.theme.ThemeMotif.MINIMALIST
    val isCakepbet = theme.isCakepbet

    val rimBrush = if (darkGlass) {
        if (isMinimalist || isCakepbet) {
            Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (isCakepbet) 0.28f else 0.22f),
                0.45f to Color.White.copy(alpha = 0.09f),
                1.0f to Color.White.copy(alpha = 0.14f)
            )
        } else {
            Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = 0.32f),
                0.24f to theme.primaryAccent.copy(alpha = 0.22f),
                0.55f to theme.glassBorder.copy(alpha = 0.20f),
                0.85f to theme.secondaryAccent.copy(alpha = 0.12f),
                1.0f to Color.White.copy(alpha = 0.18f)
            )
        }
    } else {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.96f),
            0.25f to Color(0xA6DCEBFF),
            0.55f to Color(0x4094A3B8),
            0.85f to Color(0x66FFFFFF),
            1.0f to Color(0xA6FFFFFF)
        )
    }

    val innerLensSheen = if (darkGlass) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = if (isCakepbet) 0.11f else if (isMinimalist) 0.08f else 0.12f),
            0.38f to Color.White.copy(alpha = 0.02f),
            0.65f to Color.Transparent,
            1.0f to if (isMinimalist || isCakepbet) Color.Black.copy(alpha = 0.08f) else theme.primaryAccent.copy(alpha = 0.08f)
        )
    } else {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.64f),
            0.40f to Color.White.copy(alpha = 0.15f),
            0.68f to Color(0x0A0066FF),
            1.0f to Color(0x100F172A)
        )
    }

    // When sitting inside FrostedWebBarBackdrop, stay crystal-translucent so the blurred/frosted top/bottom bar shines cleanly through!
    if (insideFrostedBar) {
        val capsuleFill = tintOverride ?: if (darkGlass) {
            Color.White.copy(alpha = 0.10f)
        } else {
            Color.Black.copy(alpha = 0.06f)
        }
        Surface(
            modifier = modifier,
            shape = shape,
            color = capsuleFill,
            border = BorderStroke(width = 0.8.dp, brush = rimBrush)
        ) {
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(innerLensSheen),
                content = content
            )
        }
        return
    }

    Surface(
        modifier = modifier.shadow(
            elevation = if (effectiveBlurMode == com.racikode.browser.data.BlurMode.FAKE) (elevation * 0.55f) else elevation,
            shape = shape,
            ambientColor = if (darkGlass) Color.Black.copy(alpha = 0.72f) else Color(0x280B192C),
            spotColor = if (darkGlass) Color.Black.copy(alpha = 0.78f) else Color(0x330B192C)
        ),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(width = if (isCakepbet) 0.9.dp else 1.1.dp, brush = rimBrush)
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .drawBehind {
                    val intensity = liveBlur.intensity.coerceIn(0f, 1f)
                    val stripBmp = if (effectiveBlurMode == com.racikode.browser.data.BlurMode.REAL &&
                        liveBlur.enabled && intensity > 0.02f && blurRegion != BarBlurRegion.NONE
                    ) {
                        if (blurRegion == BarBlurRegion.TOP) liveBlur.topBarBlur else liveBlur.bottomBarBlur
                    } else null

                    val veilAlpha = when {
                        stripBmp != null -> (0.68f - intensity * 0.24f).coerceIn(0.42f, 0.72f)
                        effectiveBlurMode == com.racikode.browser.data.BlurMode.FAKE ->
                            (0.92f - intensity * 0.24f).coerceIn(0.66f, 0.93f)
                        else -> 0.88f
                    }

                    val baseFill = tintOverride ?: when {
                        isPrivate -> Color(0xFF181722).copy(alpha = veilAlpha)
                        isCakepbet -> Color(0xFF14151B).copy(alpha = veilAlpha)
                        isMinimalist -> Color(0xFF1C1B1A).copy(alpha = veilAlpha)
                        theme.isDark -> theme.glassPill.copy(alpha = veilAlpha)
                        else -> Color(0xFFF7F9FC).copy(alpha = (veilAlpha + 0.10f).coerceAtMost(0.94f))
                    }

                    if (stripBmp != null) {
                        drawImage(
                            image = stripBmp,
                            dstSize = androidx.compose.ui.unit.IntSize(
                                size.width.toInt().coerceAtLeast(1),
                                size.height.toInt().coerceAtLeast(1)
                            )
                        )
                    }
                    drawRect(color = baseFill)
                    drawRect(brush = innerLensSheen)
                },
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
 * Modern Chrome / iOS-grade Tab Counter Icon:
 * - Crisp rounded-square counter box with subtle translucent fill
 * - Clean stacked depth rim on top-right when multiple tabs exist (or tinted with active Tab Group color)
 * - Bold centered tab count ("1..99", or ":D" at 100+ like Google Chrome)
 */
@Composable
fun ModernTabCounterGlyph(
    tabCount: Int,
    color: Color,
    groupAccentColor: Color? = null,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    val label = if (tabCount >= 100) ":D" else tabCount.coerceAtLeast(1).toString()
    val strokeColor = groupAccentColor ?: color

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 1.95.dp.toPx()
            val radiusPx = 5.2.dp.toPx()
            val inset = 2.dp.toPx()
            val boxSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)

            // Subtle stacked card offset shadow stroke when multiple tabs or inside a Tab Group
            if (tabCount > 1 || groupAccentColor != null) {
                drawRoundRect(
                    color = strokeColor.copy(alpha = 0.42f),
                    topLeft = Offset(inset + 2.2.dp.toPx(), inset - 1.8.dp.toPx()),
                    size = Size(boxSize.width - 1.5.dp.toPx(), boxSize.height - 1.5.dp.toPx()),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }

            // Soft inner tint fill
            drawRoundRect(
                color = strokeColor.copy(alpha = if (groupAccentColor != null) 0.16f else 0.08f),
                topLeft = Offset(inset, inset),
                size = boxSize,
                cornerRadius = CornerRadius(radiusPx, radiusPx)
            )

            // Crisp primary rounded square outline
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(inset, inset),
                size = boxSize,
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = strokePx)
            )

            // Active Tab Group colored indicator badge dot in top-right
            if (groupAccentColor != null) {
                drawCircle(
                    color = groupAccentColor,
                    radius = 2.8.dp.toPx(),
                    center = Offset(this.size.width - 2.4.dp.toPx(), 2.4.dp.toPx())
                )
            }
        }
        Text(
            text = label,
            color = strokeColor,
            style = TextStyle(
                fontSize = if (tabCount >= 10) 9.sp else 10.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun SafariTabsGlyph(
    tabCount: Int,
    color: Color,
    groupAccentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    SafariOverlappingTabsIcon(
        tabCount = tabCount,
        tint = color,
        groupAccentColor = groupAccentColor,
        size = 23.dp,
        modifier = modifier
    )
}
