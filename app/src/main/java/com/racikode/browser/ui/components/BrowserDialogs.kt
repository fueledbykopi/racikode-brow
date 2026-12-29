package com.racikode.browser.ui.components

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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.WebDialogRequest
import com.racikode.browser.ui.theme.LocalBrowserTheme

@Composable
fun WebDialogHost(
    request: WebDialogRequest,
    onOpenNewTab: (String, Boolean) -> Unit,
    onOpenInNewTabGroup: (url: String, inBackground: Boolean) -> Unit = { _, _ -> },
    onBookmarkUrl: (title: String, url: String) -> Unit = { _, _ -> },
    onDownloadUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onRequestAndroidPermissions: (List<String>, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val clipboard = LocalClipboardManager.current

    when (request) {
        is WebDialogRequest.JsAlert -> {
            AlertDialog(
                onDismissRequest = { request.result.cancel(); onDismiss() },
                containerColor = theme.surface,
                titleContentColor = theme.onSurface,
                textContentColor = theme.onSurface,
                title = { Text("Page Message", fontWeight = FontWeight.Bold) },
                text = { Text(request.message) },
                confirmButton = {
                    Button(onClick = { request.result.confirm(); onDismiss() }) {
                        Text("OK")
                    }
                }
            )
        }

        is WebDialogRequest.JsConfirm -> {
            AlertDialog(
                onDismissRequest = { request.result.cancel(); onDismiss() },
                containerColor = theme.surface,
                titleContentColor = theme.onSurface,
                textContentColor = theme.onSurface,
                title = { Text("Confirm Action", fontWeight = FontWeight.Bold) },
                text = { Text(request.message) },
                confirmButton = {
                    Button(onClick = { request.result.confirm(); onDismiss() }) {
                        Text("OK")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { request.result.cancel(); onDismiss() }) {
                        Text("Cancel")
                    }
                }
            )
        }

        is WebDialogRequest.JsPrompt -> {
            var input by remember(request) { mutableStateOf(request.defaultValue) }
            AlertDialog(
                onDismissRequest = { request.result.cancel(); onDismiss() },
                containerColor = theme.surface,
                titleContentColor = theme.onSurface,
                textContentColor = theme.onSurface,
                title = { Text("Page Prompt", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(request.message)
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = { request.result.confirm(input); onDismiss() }) {
                        Text("OK")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { request.result.cancel(); onDismiss() }) {
                        Text("Cancel")
                    }
                }
            )
        }

        is WebDialogRequest.SslWarning -> {
            AlertDialog(
                onDismissRequest = { request.handler.cancel(); onDismiss() },
                containerColor = theme.surface,
                titleContentColor = theme.dangerRed,
                textContentColor = theme.onSurface,
                icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = theme.dangerRed) },
                title = { Text("Connection Not Private", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "The SSL certificate for ${request.url} could not be verified. Attackers might be trying to steal your information."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { request.handler.cancel(); onDismiss() },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent, contentColor = theme.onPrimaryAccent)
                    ) {
                        Text("Back to Safety")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { request.handler.proceed(); onDismiss() }) {
                        Text("Proceed Anyway", color = theme.dangerRed)
                    }
                }
            )
        }

        is WebDialogRequest.WebPermission -> {
            val friendly = request.resources.joinToString(", ") { res ->
                when {
                    res.contains("VIDEO", true) -> "Camera"
                    res.contains("AUDIO", true) -> "Microphone"
                    res.contains("MIDI", true) -> "MIDI Devices"
                    res.contains("PROTECTED_MEDIA", true) -> "Protected Media (DRM)"
                    else -> res
                }
            }
            AlertDialog(
                onDismissRequest = { request.request.deny(); onDismiss() },
                containerColor = theme.surface,
                titleContentColor = theme.onSurface,
                textContentColor = theme.onSurface,
                title = { Text("Website Permission", fontWeight = FontWeight.Bold) },
                text = { Text("${request.origin} wants to access: $friendly") },
                confirmButton = {
                    Button(onClick = {
                        val androidPerms = buildList {
                            if (request.resources.any { it.contains("VIDEO", true) }) {
                                add(android.Manifest.permission.CAMERA)
                            }
                            if (request.resources.any { it.contains("AUDIO", true) }) {
                                add(android.Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        if (androidPerms.isEmpty()) {
                            request.request.grant(request.resources.toTypedArray())
                            onDismiss()
                        } else {
                            onRequestAndroidPermissions(androidPerms) {
                                request.request.grant(request.resources.toTypedArray())
                            }
                            onDismiss()
                        }
                    }) {
                        Text("Allow")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { request.request.deny(); onDismiss() }) {
                        Text("Block")
                    }
                }
            )
        }

        is WebDialogRequest.GeolocationPrompt -> {
            AlertDialog(
                onDismissRequest = { request.callback.invoke(request.origin, false, false); onDismiss() },
                containerColor = theme.surface,
                titleContentColor = theme.onSurface,
                textContentColor = theme.onSurface,
                title = { Text("Location Access", fontWeight = FontWeight.Bold) },
                text = { Text("${request.origin} wants to know your location.") },
                confirmButton = {
                    Button(onClick = {
                        onRequestAndroidPermissions(
                            listOf(
                                android.Manifest.permission.ACCESS_COARSE_LOCATION,
                                android.Manifest.permission.ACCESS_FINE_LOCATION
                            )
                        ) {
                            request.callback.invoke(request.origin, true, true)
                        }
                        onDismiss()
                    }) {
                        Text("Allow")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        request.callback.invoke(request.origin, false, false)
                        onDismiss()
                    }) {
                        Text("Deny")
                    }
                }
            )
        }

        is WebDialogRequest.LinkContextMenu -> {
            val targetUrl = request.url ?: request.imageUrl ?: return
            val host = com.racikode.browser.browser.UrlUtils.formatDisplayHost(targetUrl)
            val initial = host.firstOrNull()?.uppercaseChar()?.toString() ?: "L"
            androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = theme.surface,
                    border = BorderStroke(0.8.dp, theme.glassBorder),
                    tonalElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Chrome-style header with circular favicon badge + title + short URL
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(theme.surfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initial,
                                    color = theme.onSurface,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = request.title?.takeIf { it.isNotBlank() } ?: host.ifBlank { targetUrl },
                                    color = theme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = targetUrl.removePrefix("https://").removePrefix("http://"),
                                    color = theme.onSurfaceMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.8.dp)
                                .background(theme.glassBorder)
                        )

                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            if (request.url != null) {
                                ChromeContextActionRow("Open in new tab") {
                                    onOpenNewTab(request.url, false)
                                    onDismiss()
                                }
                                ChromeContextActionRow("Open in new tab in group", highlight = true) {
                                    onOpenInNewTabGroup(request.url, true)
                                    onDismiss()
                                }
                                ChromeContextActionRow("Open in Incognito tab") {
                                    onOpenNewTab(request.url, true)
                                    onDismiss()
                                }
                            }
                            ChromeContextActionRow("Copy link address") {
                                clipboard.setText(AnnotatedString(targetUrl))
                                onDismiss()
                            }
                            if (request.imageUrl != null) {
                                ChromeContextActionRow("Download image") {
                                    onDownloadUrl(request.imageUrl)
                                    onDismiss()
                                }
                            } else if (request.url != null) {
                                ChromeContextActionRow("Download link") {
                                    onDownloadUrl(request.url)
                                    onDismiss()
                                }
                            }
                            if (request.url != null) {
                                ChromeContextActionRow("Add to bookmarks") {
                                    onBookmarkUrl(request.title?.takeIf { it.isNotBlank() } ?: host, request.url)
                                    onDismiss()
                                }
                            }
                            ChromeContextActionRow("Share link") {
                                onShareUrl(targetUrl)
                                onDismiss()
                            }
                        }
                    }
                }
            }
        }

        is WebDialogRequest.ExternalAppPrompt -> {
            val targetLabel = request.appName
                ?: request.packageName
                ?: request.targetUrl.substringBefore(':').ifBlank { "Aplikasi Eksternal" }

            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = theme.surface,
                titleContentColor = theme.onSurface,
                textContentColor = theme.onSurface,
                shape = RoundedCornerShape(22.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = theme.primaryAccent
                    )
                },
                title = {
                    Text("Buka Aplikasi Eksternal?", fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${request.sourceDomain} ingin membuka aplikasi \"$targetLabel\".",
                            fontSize = 14.sp
                        )
                        Text(
                            text = request.targetUrl,
                            color = theme.onSurfaceMuted,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onDismiss()
                            request.onAllow()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = theme.primaryAccent, contentColor = theme.onPrimaryAccent)
                    ) {
                        Text("Buka Aplikasi")
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (request.onFallback != null) {
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    request.onFallback.invoke()
                                }
                            ) {
                                Text("Di Browser")
                            }
                        }
                        TextButton(onClick = onDismiss) {
                            Text("Batal")
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun ChromeContextActionRow(
    label: String,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = if (highlight) theme.primaryAccent else theme.onSurface,
            fontSize = 15.sp,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
fun AddBookmarkDialog(
    initialTitle: String,
    initialUrl: String,
    initialFavorite: Boolean,
    onSave: (title: String, url: String, isFavorite: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var isFavorite by remember(initialFavorite) { mutableStateOf(initialFavorite) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.surface,
        titleContentColor = theme.onSurface,
        textContentColor = theme.onSurface,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Simpan Bookmark", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tandai sebagai Bookmark Favorit", fontSize = 13.sp)
                    Switch(checked = isFavorite, onCheckedChange = { isFavorite = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (url.isNotBlank()) {
                        onSave(title.ifBlank { url }, url.trim(), isFavorite)
                        onDismiss()
                    }
                },
                enabled = url.isNotBlank()
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
