package com.askquill.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.askquill.app.R
import com.askquill.app.data.LookupHistory
import com.askquill.app.data.SampleDictionary
import com.askquill.app.data.WordEntry
import com.askquill.app.ui.components.FavouriteButton
import com.askquill.app.ui.components.SearchPillBar
import com.askquill.app.ui.theme.QuillDivider
import com.askquill.app.ui.theme.QuillIndigoStart
import com.askquill.app.ui.theme.QuillInk
import com.askquill.app.ui.theme.QuillInkSecondary
import com.askquill.app.ui.theme.QuillQuoteBg
import com.askquill.app.ui.theme.QuoteTextStyle
import java.time.LocalDate

@Composable
fun HomeScreen(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    lookup: Result<List<WordEntry>>?,
    onOpenWord: (WordEntry) -> Unit,
    onOpenAskAi: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val history = remember(context) { LookupHistory.get(context) }
    val recent by history.queries.collectAsState()
    val entries = SampleDictionary.entries
    val wordOfDay = entries[LocalDate.now().toEpochDay().mod(entries.size)]

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Ask Quill", style = MaterialTheme.typography.headlineMedium)
        }
        item {
            SearchPillBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                lookup = lookup,
                onSelectWord = onOpenWord,
                onAskQuill = onOpenAskAi
            )
        }
        if (searchQuery.isBlank() && recent.isNotEmpty()) {
            item {
                RecentSearches(
                    queries = recent,
                    onRunSearch = {
                        history.record(it)
                        onSearchQueryChange(it)
                    },
                    onClear = history::clear
                )
            }
        }
        item {
            WordOfTheDaySection(entry = wordOfDay, onClick = { onOpenWord(wordOfDay) })
        }
    }
}

@Composable
private fun RecentSearches(
    queries: List<String>,
    onRunSearch: (String) -> Unit,
    onClear: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.recent_searches),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onClear) { Text(stringResource(R.string.clear_lookup_history)) }
        }
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                queries.forEachIndexed { index, query ->
                    if (index > 0) HorizontalDivider(color = QuillDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRunSearch(query) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = QuillInkSecondary)
                        Text(query, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun WordOfTheDaySection(
    entry: WordEntry,
    onClick: () -> Unit
) {
    Column {
        Text("Word of the day", style = MaterialTheme.typography.titleLarge)

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(26.dp),
            color = Color.White,
            shadowElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.word, style = MaterialTheme.typography.headlineSmall)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${entry.partOfSpeech} · ${entry.ipa}",
                            style = MaterialTheme.typography.bodySmall,
                            color = QuillIndigoStart
                        )
                    }
                    FavouriteButton(entry.word)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = entry.definition,
                    style = MaterialTheme.typography.bodyLarge,
                    color = QuillInk
                )

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(QuillQuoteBg)
                        .padding(14.dp)
                ) {
                    Text(
                        text = entry.example,
                        style = QuoteTextStyle
                    )
                }
            }
        }
    }
}
