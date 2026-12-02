package com.racikode.browser.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlinx.coroutines.launch

private data class SimpleFeatureSlide(
    val icon: ImageVector,
    val accent: Color,
    val title: String,
    val subtitle: String
)

private val SimpleFeatureSlides = listOf(
    SimpleFeatureSlide(
        icon = Icons.Rounded.Shield,
        accent = Color(0xFF34D399),
        title = "Cepat & Tanpa Iklan",
        subtitle = "Blokir iklan web, tracker, dan iklan YouTube otomatis lengkap dengan Google DNS."
    ),
    SimpleFeatureSlide(
        icon = Icons.Rounded.OndemandVideo,
        accent = Color(0xFF38BDF8),
        title = "Video Grabber & Audio Latar",
        subtitle = "Unduh video langsung dari halaman web dan putar YouTube mulus meski layar mati."
    ),
    SimpleFeatureSlide(
        icon = Icons.Rounded.Palette,
        accent = Color(0xFFA78BFA),
        title = "Nyaman & Penuh Kendali",
        subtitle = "Dark Mode bawaan situs, Tab Groups, import riwayat Chrome/Firefox, dan 7 tema modern."
    )
)

/**
 * Refined, ultra-simple 3-slide welcome onboarding with ambient radial glow,
 * clean editorial typography, and smooth morphing dot indicators.
 */
@Composable
fun WelcomeOnboardingOverlay(
    onFinish: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { SimpleFeatureSlides.size })
    val currentSlide = SimpleFeatureSlides[pagerState.currentPage]
    val activeAccent by animateColorAsState(
        targetValue = currentSlide.accent,
        animationSpec = tween(durationMillis = 360),
        label = "onboarding_accent"
    )
    val isLastPage = pagerState.currentPage == SimpleFeatureSlides.lastIndex

    val bgColor = if (theme.isDark) Color(0xFF07090F) else Color(0xFFF8FAFC)
    val titleColor = if (theme.isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val subtitleColor = if (theme.isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    val ctaTextColor = Color(0xFF06090F)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        color = bgColor
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = if (theme.isDark) 0.18f else 0.14f),
                            activeAccent.copy(alpha = if (theme.isDark) 0.05f else 0.03f),
                            Color.Transparent
                        ),
                        radius = 900f
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Minimal Top Bar: Brand wordmark + Skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BrowserGuweh",
                        color = titleColor.copy(alpha = 0.85f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    )
                    TextButton(onClick = onFinish) {
                        Text(
                            text = "Lewati",
                            color = subtitleColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Airy Centered Pager
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    val slide = SimpleFeatureSlides[page]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        // Luminous Floating Glass Icon Orb
                        Box(
                            modifier = Modifier
                                .size(136.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            slide.accent.copy(alpha = if (theme.isDark) 0.26f else 0.20f),
                                            slide.accent.copy(alpha = 0.03f),
                                            Color.Transparent
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier.size(84.dp),
                                shape = RoundedCornerShape(28.dp),
                                color = if (theme.isDark) Color(0xFF111622) else Color.White,
                                border = BorderStroke(1.2.dp, slide.accent.copy(alpha = 0.55f)),
                                shadowElevation = 10.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = slide.icon,
                                        contentDescription = null,
                                        tint = slide.accent,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(34.dp))

                        Text(
                            text = slide.title,
                            color = titleColor,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.6).sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 33.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = slide.subtitle,
                            color = subtitleColor,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            lineHeight = 23.sp,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }

                // Morphing Pill Indicator Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(SimpleFeatureSlides.size) { index ->
                        val selected = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (selected) 26.dp else 7.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "onboarding_dot"
                        )
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (selected) activeAccent else subtitleColor.copy(alpha = 0.3f)
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                // Sleek Full-Pill CTA Button
                Button(
                    onClick = {
                        if (isLastPage) {
                            onFinish()
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = activeAccent,
                        contentColor = ctaTextColor
                    )
                ) {
                    Text(
                        text = if (isLastPage) "Mulai Jelajah" else "Lanjut",
                        color = ctaTextColor,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = if (isLastPage) Icons.Rounded.Check else Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = ctaTextColor,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
