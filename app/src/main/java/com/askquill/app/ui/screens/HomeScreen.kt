package com.askquill.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.askquill.app.data.SampleDictionary
import com.askquill.app.data.WordEntry
import com.askquill.app.ui.components.SearchPillBar
import com.askquill.app.ui.theme.QuillIndigoStart
import com.askquill.app.ui.theme.QuillInk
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
        item {
            WordOfTheDaySection(entry = wordOfDay, onClick = { onOpenWord(wordOfDay) })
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
                Text(entry.word, style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${entry.partOfSpeech} · ${entry.ipa}",
                    style = MaterialTheme.typography.bodySmall,
                    color = QuillIndigoStart
                )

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
