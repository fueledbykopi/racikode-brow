package com.racikode.browser.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Authentic Apple latest iOS Safari SF-Symbol-accurate Canvas vector icons:
 * Clean thin rounded strokes matching iOS 18 / iOS 26 Safari geometry.
 */

@Composable
fun SafariChevronBackIcon(
    tint: Color,
    size: Dp = 21.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(width = 1.95.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.64f, h * 0.16f)
            lineTo(w * 0.30f, h * 0.50f)
            lineTo(w * 0.64f, h * 0.84f)
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun SafariChevronForwardIcon(
    tint: Color,
    size: Dp = 21.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(width = 1.95.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.36f, h * 0.16f)
            lineTo(w * 0.70f, h * 0.50f)
            lineTo(w * 0.36f, h * 0.84f)
        }
        drawPath(path, color = tint, style = stroke)
    }
}

/**
 * Authentic Apple SF Symbol `square.and.arrow.up` (iOS Safari Share button).
 */
@Composable
fun SafariShareBoxIcon(
    tint: Color,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = 1.75.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        // Open-top rounded box
        val left = w * 0.18f
        val right = w * 0.82f
        val top = h * 0.37f
        val bottom = h * 0.89f
        val cr = w * 0.12f

        val boxPath = Path().apply {
            moveTo(w * 0.36f, top)
            lineTo(left + cr, top)
            quadraticTo(left, top, left, top + cr)
            lineTo(left, bottom - cr)
            quadraticTo(left, bottom, left + cr, bottom)
            lineTo(right - cr, bottom)
            quadraticTo(right, bottom, right, bottom - cr)
            lineTo(right, top + cr)
            quadraticTo(right, top, right - cr, top)
            lineTo(w * 0.64f, top)
        }
        drawPath(boxPath, color = tint, style = stroke)

        // Vertical arrow shaft
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.62f),
            end = Offset(w * 0.50f, h * 0.12f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )

        // Upward chevron tip
        val arrowPath = Path().apply {
            moveTo(w * 0.33f, h * 0.27f)
            lineTo(w * 0.50f, h * 0.10f)
            lineTo(w * 0.67f, h * 0.27f)
        }
        drawPath(arrowPath, color = tint, style = stroke)
    }
}

/**
 * Authentic Apple SF Symbol `book` (iOS Safari Open Book Bookmarks icon).
 */
@Composable
fun SafariOpenBookIcon(
    tint: Color,
    size: Dp = 23.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = 1.7.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        val leftPage = Path().apply {
            moveTo(w * 0.50f, h * 0.26f)
            cubicTo(w * 0.38f, h * 0.17f, w * 0.20f, h * 0.18f, w * 0.11f, h * 0.23f)
            lineTo(w * 0.11f, h * 0.78f)
            cubicTo(w * 0.20f, h * 0.73f, w * 0.38f, h * 0.73f, w * 0.50f, h * 0.82f)
        }
        val rightPage = Path().apply {
            moveTo(w * 0.50f, h * 0.26f)
            cubicTo(w * 0.62f, h * 0.17f, w * 0.80f, h * 0.18f, w * 0.89f, h * 0.23f)
            lineTo(w * 0.89f, h * 0.78f)
            cubicTo(w * 0.80f, h * 0.73f, w * 0.62f, h * 0.73f, w * 0.50f, h * 0.82f)
        }
        drawPath(leftPage, color = tint, style = stroke)
        drawPath(rightPage, color = tint, style = stroke)

        // Spine line
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.26f),
            end = Offset(w * 0.50f, h * 0.82f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Authentic Apple latest iOS Safari overlapping rounded-squares Tabs glyph (`square.on.square`)
 * with crisp, completely unobstructed centered tab count and optional Tab Group color ring.
 */
@Composable
fun SafariOverlappingTabsIcon(
    tabCount: Int,
    tint: Color,
    groupAccentColor: Color? = null,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val label = if (tabCount >= 100) ":D" else tabCount.coerceAtLeast(1).toString()
    val strokeTint = groupAccentColor ?: tint

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sw = 1.65.dp.toPx()
            val w = this.size.width
            val h = this.size.height
            val cr = 3.8.dp.toPx()

            val pad = 1.2.dp.toPx()
            val offset = 3.6.dp.toPx()
            val frontW = w - pad * 2f - offset
            val frontH = h - pad * 2f - offset
            val frontLeft = pad
            val frontTop = pad + offset

            // Back overlapping rounded corner strictly OUTSIDE the front square (never crosses the number!)
            val backRight = w - pad
            val backTop = pad
            val backLeft = frontLeft + offset
            val backBottom = frontTop + frontH - offset

            val backPath = Path().apply {
                moveTo(backLeft, frontTop - 1.5.dp.toPx())
                lineTo(backLeft, backTop + cr)
                quadraticTo(backLeft, backTop, backLeft + cr, backTop)
                lineTo(backRight - cr, backTop)
                quadraticTo(backRight, backTop, backRight, backTop + cr)
                lineTo(backRight, backBottom - cr)
                quadraticTo(backRight, backBottom, backRight - cr, backBottom)
                lineTo(frontLeft + frontW + 1.5.dp.toPx(), backBottom)
            }
            drawPath(
                path = backPath,
                color = strokeTint.copy(alpha = 0.65f),
                style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Front rounded square
            drawRoundRect(
                color = strokeTint.copy(alpha = if (groupAccentColor != null) 0.14f else 0.05f),
                topLeft = Offset(frontLeft, frontTop),
                size = Size(frontW, frontH),
                cornerRadius = CornerRadius(cr, cr)
            )
            drawRoundRect(
                color = strokeTint,
                topLeft = Offset(frontLeft, frontTop),
                size = Size(frontW, frontH),
                cornerRadius = CornerRadius(cr, cr),
                style = Stroke(width = sw)
            )
        }

        // Crisp unobstructed count centered precisely inside the front square
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 3.8.dp, end = 3.8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = strokeTint,
                style = TextStyle(
                    fontSize = if (tabCount >= 10) 9.sp else 10.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Authentic latest iOS 18 / iOS 26 Safari Page Menu glyph (left icon inside the URL capsule).
 */
@Composable
fun SafariPageSettingsIcon(
    tint: Color,
    size: Dp = 17.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = 1.45.dp.toPx()
        val w = this.size.width
        val h = this.size.height

        // Top rounded page rectangle
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.12f, h * 0.14f),
            size = Size(w * 0.76f, h * 0.36f),
            cornerRadius = CornerRadius(2.4.dp.toPx(), 2.4.dp.toPx()),
            style = Stroke(width = sw)
        )
        // Two crisp lines below (exact iOS 18/26 Safari Page Menu icon!)
        drawLine(
            color = tint,
            start = Offset(w * 0.12f, h * 0.69f),
            end = Offset(w * 0.88f, h * 0.69f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.12f, h * 0.87f),
            end = Offset(w * 0.62f, h * 0.87f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Authentic Apple SF Symbol `arrow.clockwise` (iOS Safari Reload icon).
 */
@Composable
fun SafariReloadArrowIcon(
    tint: Color,
    size: Dp = 17.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = 1.65.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        val pad = w * 0.16f

        drawArc(
            color = tint,
            startAngle = -55f,
            sweepAngle = 295f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2f, h - pad * 2f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )

        // Arrowhead at top-right of arc
        val tipX = w * 0.78f
        val tipY = h * 0.25f
        val head = Path().apply {
            moveTo(tipX - w * 0.16f, tipY + h * 0.04f)
            lineTo(tipX, tipY)
            lineTo(tipX - w * 0.02f, tipY - h * 0.17f)
        }
        drawPath(
            path = head,
            color = tint,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Authentic Apple SF Symbol `ellipsis` (3 crisp evenly spaced dots).
 */
@Composable
fun SafariEllipsisDotsIcon(
    tint: Color,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val r = 1.7.dp.toPx()
        val cy = this.size.height / 2f
        val w = this.size.width
        drawCircle(tint, r, Offset(w * 0.22f, cy))
        drawCircle(tint, r, Offset(w * 0.50f, cy))
        drawCircle(tint, r, Offset(w * 0.78f, cy))
    }
}

/**
 * Redesigned sleek Apple iOS SF Symbol `gearshape` precision Settings icon:
 * Clean 8-tooth sculpted outer contour with rounded stroke + subtle inner sheen + precision center ring.
 */
@Composable
fun SafariSettingsGearIcon(
    tint: Color,
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = 1.65.dp.toPx()
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = this.size.minDimension * 0.44f
        val valleyR = this.size.minDimension * 0.33f
        val teeth = 8

        val gearPath = Path()
        for (i in 0 until teeth) {
            val baseAngle = (i * 2.0 * PI / teeth) - (PI / 2.0)
            val step = (2.0 * PI / teeth)

            val a1 = baseAngle - step * 0.22
            val a2 = baseAngle - step * 0.13
            val a3 = baseAngle + step * 0.13
            val a4 = baseAngle + step * 0.22
            val a5 = baseAngle + step * 0.50

            val p1 = Offset(cx + (valleyR * cos(a1)).toFloat(), cy + (valleyR * sin(a1)).toFloat())
            val p2 = Offset(cx + (outerR * cos(a2)).toFloat(), cy + (outerR * sin(a2)).toFloat())
            val p3 = Offset(cx + (outerR * cos(a3)).toFloat(), cy + (outerR * sin(a3)).toFloat())
            val p4 = Offset(cx + (valleyR * cos(a4)).toFloat(), cy + (valleyR * sin(a4)).toFloat())
            val p5 = Offset(cx + (valleyR * cos(a5)).toFloat(), cy + (valleyR * sin(a5)).toFloat())

            if (i == 0) {
                gearPath.moveTo(p1.x, p1.y)
            } else {
                gearPath.lineTo(p1.x, p1.y)
            }
            gearPath.lineTo(p2.x, p2.y)
            gearPath.lineTo(p3.x, p3.y)
            gearPath.lineTo(p4.x, p4.y)
            gearPath.lineTo(p5.x, p5.y)
        }
        gearPath.close()

        // Subtle translucent body fill + crisp Apple stroke
        drawPath(path = gearPath, color = tint.copy(alpha = 0.08f))
        drawPath(
            path = gearPath,
            color = tint,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Precision center ring
        drawCircle(
            color = tint,
            radius = this.size.minDimension * 0.155f,
            center = Offset(cx, cy),
            style = Stroke(width = sw)
        )
    }
}
