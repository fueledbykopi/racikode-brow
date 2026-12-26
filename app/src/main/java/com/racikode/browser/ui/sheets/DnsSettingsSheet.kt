package com.racikode.browser.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.data.BrowserPreferences
import com.racikode.browser.network.DnsOverHttpsResolver
import com.racikode.browser.network.DnsProvider
import com.racikode.browser.network.DnsTestResult
import com.racikode.browser.ui.theme.LocalBrowserTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DnsSettingsSheet(
    prefs: BrowserPreferences,
    dnsResolver: DnsOverHttpsResolver,
    onSelectDnsProvider: (DnsProvider) -> Unit,
    onSaveCustomDns: (String) -> Unit,
    onToggleDohWebView: (Boolean) -> Unit,
    onToggleDnsPrefetch: (Boolean) -> Unit,
    onTogglePreRaster: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var customInput by remember(prefs.customDnsAddress) { mutableStateOf(prefs.customDnsAddress) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<DnsTestResult?>(null) }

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
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = theme.primaryAccent,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = "DNS & Internet Tweaks",
                        color = theme.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "DNS-over-HTTPS (DoH), Custom DNS & optimasi koneksi",
                        color = theme.onSurfaceMuted,
                        fontSize = 12.sp
                    )
                }
            }

            // DNS Provider Selection Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    DnsProvider.entries.forEachIndexed { idx, provider ->
                        val selected = prefs.dnsProvider == provider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectDnsProvider(provider)
                                    testResult = null
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = provider.displayName,
                                    color = if (selected) theme.primaryAccent else theme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = provider.subtitle,
                                    color = theme.onSurfaceMuted,
                                    fontSize = 11.sp
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        if (idx < DnsProvider.entries.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 14.dp),
                                color = theme.glassBorder.copy(alpha = 0.45f),
                                thickness = 0.5.dp
                            )
                        }
                    }
                }
            }

            // Custom DNS Input Box (shown when Custom DNS is selected)
            if (prefs.dnsProvider == DnsProvider.CUSTOM) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = theme.surfaceElevated,
                    border = BorderStroke(1.dp, theme.primaryAccent.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Custom DNS Endpoint (DoH URL atau IP)",
                            color = theme.primaryAccent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = customInput,
                            onValueChange = { customInput = it },
                            placeholder = { Text("https://dns.nextdns.io/xxxx atau 1.1.1.1") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val valid = DnsOverHttpsResolver.isValidCustomDnsInput(customInput)
                            Button(
                                onClick = {
                                    onSaveCustomDns(customInput.trim())
                                    testResult = null
                                },
                                enabled = valid,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent, contentColor = theme.onPrimaryAccent)
                            ) {
                                Text("Simpan Custom DNS")
                            }
                        }
                    }
                }
            }

            // Live DNS Speed Test Button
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
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Uji Koneksi DNS Aktif",
                            color = theme.onSurface,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = testResult?.message ?: "Ukur latency resolusi DNS saat ini",
                            color = when {
                                testResult == null -> theme.onSurfaceMuted
                                testResult!!.success -> theme.shieldGreen
                                else -> theme.dangerRed
                            },
                            fontSize = 11.5.sp
                        )
                    }
                    Button(
                        onClick = {
                            isTesting = true
                            val activeCustom = if (prefs.dnsProvider == DnsProvider.CUSTOM) customInput.trim() else prefs.customDnsAddress
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    dnsResolver.testDns(prefs.dnsProvider, activeCustom)
                                }
                                testResult = res
                                isTesting = false
                            }
                        },
                        enabled = !isTesting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent, contentColor = theme.onPrimaryAccent)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Speed, null, modifier = Modifier.size(16.dp))
                            Text(" Test", fontSize = 12.5.sp)
                        }
                    }
                }
            }

            // Latest Internet & Ultra-Smooth Engine Tweaks
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.surfaceElevated,
                border = BorderStroke(0.75.dp, theme.glassBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    DnsSwitchRow(
                        title = "Secure DoH Engine (HTTP/2)",
                        subtitle = "Gunakan DNS pilihan untuk download, filter, & bypass blokir DNS ISP",
                        checked = prefs.dohWebViewFallback,
                        onCheckedChange = onToggleDohWebView
                    )
                    DnsSwitchRow(
                        title = "Predictive DNS Prefetch",
                        subtitle = "Pre-resolve tautan halaman agar perpindahan situs jauh lebih instan",
                        checked = prefs.dnsPrefetchEnabled,
                        onCheckedChange = onToggleDnsPrefetch
                    )
                    DnsSwitchRow(
                        title = "Ultra-Smooth 120Hz Pre-Raster",
                        subtitle = "Pre-render tile WebView di luar layar untuk scrolling super mulus",
                        checked = prefs.offscreenPreRaster,
                        onCheckedChange = onTogglePreRaster
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun DnsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = theme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = theme.onSurfaceMuted, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
