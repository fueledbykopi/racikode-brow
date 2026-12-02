package com.racikode.browser.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.VerifiedUser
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

private data class OnboardingFeatureSlide(
    val icon: ImageVector,
    val accent: Color,
    val darkTextOnAccent: Boolean,
    val badge: String,
    val title: String,
    val description: String,
    val highlights: List<String>
)

private val FeatureSlides = listOf(
    OnboardingFeatureSlide(
        icon = Icons.Rounded.VerifiedUser,
        accent = Color(0xFF22C55E),
        darkTextOnAccent = true,
        badge = "SHIELDS & AD BLOCKER",
        title = "Browsing Bersih Tanpa Iklan",
        description = "Blokir iklan mengganggu, pop-up nakal, tracker tersembunyi, hingga iklan YouTube secara otomatis dengan EasyList, EasyPrivacy, dan ABPindo.",
        highlights = listOf("YouTube Ad-Skip", "Anti-Popup", "Anti-Fingerprint")
    ),
    OnboardingFeatureSlide(
        icon = Icons.Rounded.OndemandVideo,
        accent = Color(0xFF2B8EFF),
        darkTextOnAccent = false,
        badge = "VIDEO GRABBER & DOWNLOADER",
        title = "Tangkap & Unduh Video Sekali Tap",
        description = "Deteksi otomatis video MP4 & stream HLS (.m3u8) di halaman web lengkap dengan ukuran filenya, rekomendasikan kualitas terbaik, lalu unduh cepat.",
        highlights = listOf("Auto Video Sniffer", "Info Ukuran Video", "Multi-Thread 16x")
    ),
    OnboardingFeatureSlide(
        icon = Icons.Rounded.Headphones,
        accent = Color(0xFF9333EA),
        darkTextOnAccent = false,
        badge = "BACKGROUND MEDIA",
        title = "Putar Video & Musik di Latar",
        description = "YouTube dan media web tetap menyala mulus meski kamu pindah tab atau mematikan layar, lengkap dengan kontrol Play/Pause dan seekbar notifikasi.",
        highlights = listOf("Layar Mati Jalan", "Pindah Tab Mulus", "Seekbar Notifikasi")
    ),
    OnboardingFeatureSlide(
        icon = Icons.Rounded.DarkMode,
        accent = Color(0xFFF59E0B),
        darkTextOnAccent = true,
        badge = "DARK WEB & EYE CARE",
        title = "Dark Mode Otomatis & 7 Tema",
        description = "Gunakan Dark Mode bawaan situs dulu lalu otomatis gelapkan situs terang agar nyaman di mata, plus Eye Care, dimmer layar, dan 7 tema premium.",
        highlights = listOf("Native + Force Dark", "Eye Care & Dimmer", "7 Tema Premium")
    ),
    OnboardingFeatureSlide(
        icon = Icons.Rounded.Dns,
        accent = Color(0xFF06B6D4),
        darkTextOnAccent = true,
        badge = "PRIVATE DNS & MENU CEPAT",
        title = "Bebas Blokir & Penuh Kendali",
        description = "Aktifkan Private DNS (Cloudflare, AdGuard, Quad9, Custom DoH), atur Tab Groups, mode Private cepat, dan akses semua fitur lewat menu titik tiga (•••).",
        highlights = listOf("DNS-over-HTTPS", "Tab Groups", "Menu Titik 3 (•••)")
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeOnboardingOverlay(
    onFinish: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { FeatureSlides.size })
    val currentSlide = FeatureSlides[pagerState.currentPage]
    val activeAccent by animateColorAsState(
        targetValue = currentSlide.accent,
        label = "onboarding_accent"
    )
    val isLastPage = pagerState.currentPage == FeatureSlides.lastIndex

    // 100% opaque, ultra-high-contrast palette guaranteed readable on every screen & theme
    val solidScreenBg = if (theme.isDark) Color(0xFF06080E) else Color(0xFFF2F5FA)
    val solidCardBg = if (theme.isDark) Color(0xFF111622) else Color(0xFFFFFFFF)
    val chipBg = if (theme.isDark) Color(0xFF1A2233) else Color(0xFFEEF3FA)
    val titleColor = if (theme.isDark) Color(0xFFFFFFFF) else Color(0xFF0B1220)
    val bodyColor = if (theme.isDark) Color(0xFFD5DFEE) else Color(0xFF334155)
    val mutedColor = if (theme.isDark) Color(0xFF9FB0C7) else Color(0xFF475569)
    val cardBorder = if (theme.isDark) activeAccent.copy(alpha = 0.42f) else activeAccent.copy(alpha = 0.35f)
    val buttonTextColor = if (currentSlide.darkTextOnAccent) Color(0xFF06080E) else Color.White

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        color = solidScreenBg
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = if (theme.isDark) 0.16f else 0.10f),
                            Color.Transparent,
                            Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top bar: Brand + Step Counter + Skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = solidCardBg,
                        border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "BrowserGuweh  •  ${pagerState.currentPage + 1}/${FeatureSlides.size}",
                            color = titleColor,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                        )
                    }

                    TextButton(onClick = onFinish) {
                        Text(
                            text = "Lewati",
                            color = bodyColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Kenali Fitur Unggulan BrowserGuweh",
                    color = mutedColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Swipeable High-Contrast Feature Cards
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    val slide = FeatureSlides[page]
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp),
                            color = solidCardBg,
                            border = BorderStroke(1.2.dp, slide.accent.copy(alpha = 0.45f)),
                            shadowElevation = 12.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 22.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                // Hero Icon Orb
                                Box(
                                    modifier = Modifier
                                        .size(96.dp)
                                        .clip(CircleShape)
                                        .background(slide.accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        modifier = Modifier.size(68.dp),
                                        shape = CircleShape,
                                        color = slide.accent.copy(alpha = 0.24f),
                                        border = BorderStroke(1.5.dp, slide.accent)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = slide.icon,
                                                contentDescription = null,
                                                tint = slide.accent,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(20.dp))

                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = slide.accent.copy(alpha = 0.2f),
                                    border = BorderStroke(0.75.dp, slide.accent.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = slide.badge,
                                        color = if (theme.isDark) slide.accent else titleColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = slide.title,
                                    color = titleColor,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 28.sp
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = slide.description,
                                    color = bodyColor,
                                    fontSize = 14.5.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 22.sp
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    slide.highlights.forEach { chip ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = chipBg,
                                            border = BorderStroke(0.8.dp, cardBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(slide.accent)
                                                )
                                                Text(
                                                    text = chip,
                                                    color = titleColor,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Page Indicator Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(FeatureSlides.size) { index ->
                        val selected = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (selected) 28.dp else 8.dp,
                            label = "dot_width"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (selected) activeAccent else mutedColor.copy(alpha = 0.4f)
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Primary Action Button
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
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = activeAccent,
                        contentColor = buttonTextColor
                    )
                ) {
                    Text(
                        text = if (isLastPage) "Mulai Jelajah" else "Lanjut",
                        color = buttonTextColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = if (isLastPage) Icons.Rounded.Check else Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = buttonTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
