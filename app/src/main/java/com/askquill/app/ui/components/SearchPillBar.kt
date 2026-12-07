package com.askquill.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.askquill.app.data.WordEntry
import com.askquill.app.ui.theme.QuillDivider
import com.askquill.app.ui.theme.QuillIndigoStart
import com.askquill.app.ui.theme.QuillInk
import com.askquill.app.ui.theme.QuillInkMuted
import com.askquill.app.ui.theme.QuillInkSecondary

@Composable
fun SearchPillBar(
    query: String,
    onQueryChange: (String) -> Unit,
    lookup: Result<List<WordEntry>>?,
    onSelectWord: (WordEntry) -> Unit,
    onAskQuill: ((String) -> Unit)? = null,
    showSuggestions: Boolean = true,
    modifier: Modifier = Modifier
) {
    val suggestions = lookup?.getOrNull().orEmpty()
    val focusManager = LocalFocusManager.current
    val matchingEntry = suggestions.firstOrNull().takeIf { query.isNotBlank() }
    var submitWhenReady by remember(query) { mutableStateOf(false) }

    fun openMatch() {
        focusManager.clearFocus()
        matchingEntry?.let(onSelectWord)
    }
    fun submitSearch() {
        if (query.isBlank()) return
        if (lookup == null) submitWhenReady = true else openMatch()
    }
    LaunchedEffect(submitWhenReady, lookup) {
        if (submitWhenReady && lookup != null) {
            submitWhenReady = false
            openMatch()
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(30.dp),
            color = Color.White,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = QuillIndigoStart,
                    modifier = Modifier.size(22.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search for a word",
                            style = MaterialTheme.typography.bodyLarge.copy(color = QuillInkSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = QuillInk,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(QuillIndigoStart),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                        modifier = Modifier.fillMaxWidth().semantics {
                            contentDescription = "Search for a word"
                        }
                    )
                }

                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = QuillInkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                IconButton(
                    onClick = ::submitSearch,
                    enabled = query.isNotBlank() && lookup?.isFailure != true,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Submit search"
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showSuggestions && query.isNotBlank() && suggestions.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 10.dp
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    suggestions.take(4).forEachIndexed { index, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    focusManager.clearFocus()
                                    onSelectWord(entry)
                                }
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = entry.word,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = QuillInk
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = entry.partOfSpeech,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = QuillIndigoStart
                                    )
                                }
                                Text(
                                    text = entry.definition,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = QuillInkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (entry.ipa.isNotBlank()) {
                                Text(
                                    text = entry.ipa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = QuillInkMuted
                                )
                            }
                        }
                        if (index < suggestions.take(4).lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 18.dp),
                                color = QuillDivider
                            )
                        }
                    }
                }
            }
        }
        if (query.isNotBlank() && lookup == null) {
            Text(
                text = "Looking up words…",
                style = MaterialTheme.typography.bodyMedium,
                color = QuillInkSecondary,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp)
            )
        } else if (lookup?.isFailure == true) {
            Text(
                text = "The offline dictionary could not be opened.",
                style = MaterialTheme.typography.bodyMedium,
                color = QuillInkSecondary,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp)
            )
        } else if (query.isNotBlank() && suggestions.isEmpty()) {
            Text(
                text = "No dictionary matches for “${query.trim()}”",
                style = MaterialTheme.typography.bodyMedium,
                color = QuillInkSecondary,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp)
            )
            onAskQuill?.let { ask ->
                TextButton(onClick = {
                    focusManager.clearFocus()
                    ask(query.trim())
                }) { Text("Ask Quill about this") }
            }
        }
    }
}
