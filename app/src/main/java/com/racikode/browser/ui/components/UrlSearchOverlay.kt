package com.racikode.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racikode.browser.browser.SearchEngine
import com.racikode.browser.data.BookmarkItem
import com.racikode.browser.data.HistoryItem
import com.racikode.browser.ui.theme.LocalBrowserTheme

@Composable
fun UrlSearchOverlay(
    currentUrl: String,
    activeSearchEngine: SearchEngine,
    bookmarks: List<BookmarkItem>,
    history: List<HistoryItem>,
    onSubmit: (String) -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    val clipboard = LocalClipboardManager.current
    val focusRequester = remember { FocusRequester() }

    var inputState by remember(currentUrl) {
        mutableStateOf(
            TextFieldValue(
                text = currentUrl,
                selection = TextRange(0, currentUrl.length)
            )
        )
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val query = inputState.text.trim().lowercase()
    val matchingBookmarks = remember(query, bookmarks) {
        if (query.isEmpty()) bookmarks.take(4)
        else bookmarks.filter {
            it.title.lowercase().contains(query) || it.url.lowercase().contains(query)
        }.take(4)
    }
    val matchingHistory = remember(query, history) {
        if (query.isEmpty()) history.take(6)
        else history.filter {
            it.title.lowercase().contains(query) || it.url.lowercase().contains(query)
        }.take(6)
    }

    val clipText = remember { clipboard.getText()?.text?.trim().orEmpty() }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = theme.background.copy(alpha = 0.96f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Search Input Capsule
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(theme.pillCornerRadius),
                    color = theme.surfaceElevated,
                    border = BorderStroke(1.2.dp, theme.primaryAccent.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = theme.primaryAccent,
                            modifier = Modifier.size(19.dp)
                        )
                        BasicTextField(
                            value = inputState,
                            onValueChange = { inputState = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = theme.onSurface,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(theme.primaryAccent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    if (inputState.text.isNotBlank()) {
                                        onSubmit(inputState.text)
                                        onDismiss()
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                                .focusRequester(focusRequester),
                            decorationBox = { inner ->
                                if (inputState.text.isEmpty()) {
                                    Text(
                                        text = "Search ${activeSearchEngine.displayName} or enter URL",
                                        color = theme.onSurfaceMuted,
                                        fontSize = 15.sp
                                    )
                                }
                                inner()
                            }
                        )
                        if (inputState.text.isNotEmpty()) {
                            IconButton(
                                onClick = { inputState = TextFieldValue("") },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = theme.onSurfaceMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Cancel",
                    color = theme.primaryAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }

            // Clipboard Paste & Go + Copy Current URL quick actions
            if (clipText.isNotEmpty() || currentUrl.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (clipText.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onSubmit(clipText)
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = theme.surfaceElevated,
                            border = BorderStroke(0.75.dp, theme.glassBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "Paste & Go: $clipText",
                                    color = theme.onSurface,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (currentUrl.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.clickable {
                                clipboard.setText(AnnotatedString(currentUrl))
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = theme.surfaceElevated,
                            border = BorderStroke(0.75.dp, theme.glassBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy URL",
                                    tint = theme.secondaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Copy",
                                    color = theme.onSurface,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            // Quick Search Engine Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 6.dp)
            ) {
                items(SearchEngine.entries) { engine ->
                    val selected = engine == activeSearchEngine
                    Surface(
                        modifier = Modifier.clickable { onSelectSearchEngine(engine) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) theme.primaryAccent.copy(alpha = 0.2f) else theme.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) theme.primaryAccent else theme.glassBorder
                        )
                    ) {
                        Text(
                            text = engine.displayName,
                            color = if (selected) theme.primaryAccent else theme.onSurfaceMuted,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Live Suggestions (Bookmarks & History)
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (inputState.text.isNotBlank()) {
                    item {
                        SuggestionRow(
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            title = "Search \"${inputState.text.trim()}\"",
                            subtitle = activeSearchEngine.displayName,
                            onClick = {
                                onSubmit(inputState.text)
                                onDismiss()
                            }
                        )
                    }
                }

                items(matchingBookmarks, key = { "bm_${it.id}" }) { bm ->
                    SuggestionRow(
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Bookmark,
                                contentDescription = null,
                                tint = theme.secondaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        title = bm.title,
                        subtitle = bm.url,
                        onClick = {
                            onSubmit(bm.url)
                            onDismiss()
                        }
                    )
                }

                items(matchingHistory, key = { "hist_${it.id}" }) { hist ->
                    SuggestionRow(
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = theme.onSurfaceMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        title = hist.title,
                        subtitle = hist.url,
                        onClick = {
                            onSubmit(hist.url)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val theme = LocalBrowserTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(theme.surfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = theme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = theme.onSurfaceMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
