package com.racikode.browser.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
    val badge: String,
    val title: String,
    val description: String,
    val highlights: List<String>
)

private val FeatureSlides = listOf(
    OnboardingFeatureSlide(
        icon = Icons.Rounded.VerifiedUser,
        accent = Color(0xFF34D399),
        badge = "SHIELDS & AD BLOCKER",
        title = "Browsing Bersih Tanpa Iklan",
        description = "Blokir iklan mengganggu, pop-up nakal, tracker tersembunyi, hingga iklan YouTube secara otomatis dengan EasyList, EasyPrivacy, dan ABPindo.",
        highlights = listOf("YouTube Ad-Skip", "Anti-Popup", "Anti-Fingerprint")
    ),
    OnboardingFeatureSlide(
        icon = Icons.Rounded.OndemandVideo,
        accent = Color(0xFF2B8EFF),
        badge = "VIDEO GRABBER & DOWNLOADER",
        title = "Tangkap & Unduh Video Sekali Tap",
        description = "Deteksi otomatis video MP4 & stream HLS (.m3u8) di halaman web, beri rekomendasi kualitas terbaik, dan unduh super cepat dengan mesin multi-thread.",
        highlights = listOf("Auto Video Sniffer", "HLS Auto-Merge", "Multi-Thread 16x")
    ),
    OnboardingFeatureSlide(
        icon = Icons.Rounded.Headphones,
        accent = Color(0xFFA855F7),
        badge = "BACKGROUND MEDIA",
        title = "Putar Video & Musik di Latar",
        description = "YouTube dan media web tetap menyala mulus meski kamu pindah tab atau mematikan layar, lengkap dengan kontrol Play/Pause dan seekbar notifikasi.",
        highlights = listOf("Layar Mati Jalan", "Pindah Tab Mulus", "Seekbar Notifikasi")
    ),
    OnboardingFeatureSlide(
        icon = Icons.Rounded.DarkMode,
        accent = Color(0xFFF59E0B),
        badge = "NATIVE DARK & EYE CARE",
        title = "Dark Mode Asli Website & 7 Tema",
        description = "Otomatis gunakan Dark Mode bawaan situs bila tersedia agar tampilan tetap tajam, ditambah Eye Care + dimmer layar serta 7 tema mewah termasuk Dark AMOLED.",
        highlights = listOf("Dark Mode Bawaan Situs", "Eye Care & Dimmer", "7 Tema Premium")
    ),
    OnboardingFeatureSlide(
        icon = Icons.Rounded.Dns,
        accent = Color(0xFF06B6D4),
        badge = "PRIVATE DNS & TAB GROUPS",
        title = "Bebas Blokir & Penuh Kendali",
        description = "Aktifkan Private DNS (Cloudflare, AdGuard, Quad9, atau Custom DoH), atur Tab Groups, mode Private cepat, dan akses semua menu lewat ikon titik tiga (•••).",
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        theme.background,
                        activeAccent.copy(alpha = if (theme.isDark) 0.14f else 0.10f),
                        theme.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Brand + Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = theme.surfaceElevated,
                    border = BorderStroke(0.75.dp, theme.glassBorder)
                ) {
                    Text(
                        text = "BrowserGuweh",
                        color = theme.onSurface,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                TextButton(onClick = onFinish) {
                    Text(
                        text = "Lewati",
                        color = theme.onSurfaceMuted,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Fitur Unggulan Untukmu",
                color = theme.onSurfaceMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )

            // Swipeable Feature Carousel
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                val slide = FeatureSlides[page]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Glowing Hero Icon Orb
                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        slide.accent.copy(alpha = 0.30f),
                                        slide.accent.copy(alpha = 0.08f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.size(76.dp),
                            shape = CircleShape,
                            color = slide.accent.copy(alpha = 0.22f),
                            border = BorderStroke(1.25.dp, slide.accent.copy(alpha = 0.65f))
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

                    Spacer(modifier = Modifier.height(26.dp))

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = slide.accent.copy(alpha = 0.16f),
                        border = BorderStroke(0.75.dp, slide.accent.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = slide.badge,
                            color = slide.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = slide.title,
                        color = theme.onSurface,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        lineHeight = 30.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = slide.description,
                        color = theme.onSurfaceMuted,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 21.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        slide.highlights.forEach { chip ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = theme.surfaceElevated,
                                border = BorderStroke(0.75.dp, theme.glassBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(slide.accent)
                                    )
                                    Text(
                                        text = chip,
                                        color = theme.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Animated Page Indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(FeatureSlides.size) { index ->
                    val selected = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (selected) 26.dp else 7.dp,
                        label = "dot_width"
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(
                                if (selected) activeAccent else theme.onSurfaceMuted.copy(alpha = 0.35f)
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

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
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = activeAccent,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = if (isLastPage) "Mulai Jelajah" else "Lanjut",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (isLastPage) Icons.Rounded.Check else Icons.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
