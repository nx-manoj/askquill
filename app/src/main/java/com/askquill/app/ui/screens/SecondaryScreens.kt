package com.askquill.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.askquill.app.ai.OfflineModel
import com.askquill.app.data.WordEntry
import com.askquill.app.data.LookupHistory
import com.askquill.app.data.WordNetDictionary
import com.askquill.app.ui.components.FavouriteButton
import com.askquill.app.ui.components.OfflineModelCard
import com.askquill.app.ui.dictionaryResult
import com.askquill.app.ui.components.SearchPillBar
import com.askquill.app.ui.theme.QuillIndigoSoft
import com.askquill.app.ui.theme.QuillIndigoStart
import com.askquill.app.ui.theme.QuillInk
import com.askquill.app.ui.theme.QuillInkMuted
import com.askquill.app.ui.theme.QuillInkSecondary

@Composable
fun DictionaryScreen(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    lookup: Result<List<WordEntry>>?,
    dictionary: WordNetDictionary,
    onOpenWord: (WordEntry) -> Unit,
    onAskQuill: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val history = remember(context) { LookupHistory.get(context) }
    var pageStarts by remember { mutableStateOf(listOf<String?>(null)) }
    val browsing = searchQuery.isBlank()
    val page = if (browsing) {
        dictionaryResult(pageStarts.last()) { dictionary.browse(pageStarts.last()) }
    } else {
        lookup
    }
    val filtered = page?.getOrNull().orEmpty()
    val visibleEntries = filtered.take(WordNetDictionary.PAGE_SIZE)
    val listState = key(searchQuery, pageStarts.last()) { rememberLazyListState() }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 16.dp,
            bottom = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Offline Dictionary",
                    style = MaterialTheme.typography.displaySmall
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "WordNet 3.0 · Works offline",
                    style = MaterialTheme.typography.bodyMedium,
                    color = QuillInkSecondary
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            SearchPillBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                lookup = lookup,
                onSelectWord = onOpenWord,
                onAskQuill = onAskQuill,
                showSuggestions = false
            )
        }

        if (browsing && (page == null || page.isFailure)) {
            item {
                Text(
                    text = if (page == null) "Opening the offline dictionary…"
                    else "The offline dictionary could not be opened.",
                    color = QuillInkSecondary
                )
            }
        }

        items(visibleEntries, key = { it.word }, contentType = { "dictionaryEntry" }) { entry ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        history.record(entry.word)
                        onOpenWord(entry)
                    },
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 3.dp
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.word,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = QuillIndigoSoft
                        ) {
                            Text(
                                text = entry.partOfSpeech,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = QuillIndigoStart,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        FavouriteButton(entry.word)
                    }
                    if (entry.ipa.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = entry.ipa,
                            style = MaterialTheme.typography.bodySmall,
                            color = QuillInkMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = entry.definition,
                        style = MaterialTheme.typography.bodyMedium,
                        color = QuillInk
                    )
                }
            }
        }
        if (browsing && page?.isSuccess == true) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(
                        enabled = pageStarts.size > 1,
                        onClick = { pageStarts = pageStarts.dropLast(1) }
                    ) { Text("Previous page") }
                    TextButton(
                        enabled = filtered.size > WordNetDictionary.PAGE_SIZE,
                        onClick = { pageStarts = pageStarts + visibleEntries.last().word }
                    ) { Text("Next page") }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(model: OfflineModel, modifier: Modifier = Modifier) {
    val status by model.status.collectAsState()
    val context = LocalContext.current
    var licenseAsset by rememberSaveable { mutableStateOf<String?>(null) }
    licenseAsset?.let { asset ->
        val license = dictionaryResult(asset) {
            context.assets.open(asset).bufferedReader().use { it.readText() }
        }
        AlertDialog(
            onDismissRequest = { licenseAsset = null },
            title = { Text(if (asset == "wordnet-LICENSE.txt") "Princeton WordNet 3.0" else "Offline AI licenses") },
            text = {
                LazyColumn {
                    item {
                        Text(license?.getOrNull() ?: if (license == null) "Loading license…"
                        else "The license could not be opened.")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { licenseAsset = null }) { Text("Close") } }
        )
    }
    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.displaySmall)
        }
        item {
            OfflineModelCard(model, status)
        }
        item {
            TextButton(onClick = { licenseAsset = "wordnet-LICENSE.txt" }) { Text("WordNet data license") }
        }
        item {
            TextButton(onClick = { licenseAsset = "offline-ai-licenses.txt" }) { Text("Offline AI licenses") }
        }
    }
}
