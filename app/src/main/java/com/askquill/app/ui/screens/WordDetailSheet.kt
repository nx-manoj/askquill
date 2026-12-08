package com.askquill.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.askquill.app.data.WordEntry
import com.askquill.app.ui.components.PronounceableWord
import com.askquill.app.ui.theme.QuillCoralSoft
import com.askquill.app.ui.theme.QuillIndigoSoft
import com.askquill.app.ui.theme.QuillIndigoStart
import com.askquill.app.ui.theme.QuillInkSecondary
import com.askquill.app.ui.theme.QuillQuoteBg
import com.askquill.app.ui.theme.QuoteTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordDetailSheet(
    word: String,
    definitions: Result<List<WordEntry>>?,
    onDismiss: () -> Unit,
    onExplain: () -> Unit,
    onCompare: (String) -> Unit,
    onOpenSynonym: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val entries = definitions?.getOrNull().orEmpty()
    val pronunciation = entries.firstOrNull { it.ipa.isNotBlank() }?.ipa

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        val scroll = key(word) { rememberLazyListState() }
        val groups = remember(entries) { entries.groupBy { it.partOfSpeech } }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            state = scroll,
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "title") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PronounceableWord(
                        word = entries.firstOrNull()?.word ?: word,
                        titleStyle = MaterialTheme.typography.displaySmall,
                        available = entries.isNotEmpty()
                    )
                    if (pronunciation != null) {
                        Text(pronunciation, style = MaterialTheme.typography.bodyMedium, color = QuillInkSecondary)
                    }
                }
            }

            item(key = "context") {
                if (entries.isEmpty()) {
                    Text(
                        text = when {
                            definitions == null -> "Loading definitions…"
                            definitions.isFailure -> "The offline dictionary could not be opened."
                            else -> "No dictionary entry for “$word”."
                        },
                        color = QuillInkSecondary
                    )
                } else {
                    TextButton(onClick = {
                        onDismiss()
                        onExplain()
                    }) { Text("Explain in context") }
                }
            }

            groups.forEach { (part, senses) ->
                item(key = "part-$part") {
                    Text(
                        text = part.replaceFirstChar { it.titlecase() },
                        style = MaterialTheme.typography.titleMedium,
                        color = QuillIndigoStart
                    )
                }
                itemsIndexed(
                    senses,
                    key = { index, _ -> "$part-$index" },
                    contentType = { _, sense -> (if (sense.example.isBlank()) 0 else 1) +
                        (if (sense.synonyms.isEmpty()) 0 else 2) }
                ) { index, entry ->
                    DictionarySense(
                        entry = entry,
                        number = (index + 1).takeIf { senses.size > 1 },
                        onOpenSynonym = onOpenSynonym
                    )
                }
            }

            val note = entries.firstOrNull { it.aiInsight.isNotBlank() }
            if (note != null) item(key = "usage") {
                Surface(
                    color = QuillIndigoSoft.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Usage note",
                            style = MaterialTheme.typography.labelLarge,
                            color = QuillIndigoStart
                        )
                        Text(note.aiInsight, style = MaterialTheme.typography.bodyMedium)
                        if (note.nuanceTip.isNotBlank()) {
                            Text(
                                text = note.nuanceTip,
                                style = MaterialTheme.typography.bodySmall,
                                color = QuillInkSecondary
                            )
                        }
                    }
                }
            }

            if (entries.isNotEmpty()) item(key = "compare") {
                TextButton(onClick = {
                    onDismiss()
                    onCompare("")
                }) { Text("Compare with another word") }
            }

            val origin = entries.firstOrNull { it.etymology.isNotBlank() }?.etymology
            if (origin != null) item(key = "origin") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Etymology", style = MaterialTheme.typography.labelLarge)
                    Text(origin, style = MaterialTheme.typography.bodyMedium, color = QuillInkSecondary)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictionarySense(
    entry: WordEntry,
    number: Int?,
    onOpenSynonym: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (number == null) entry.definition else "$number. ${entry.definition}",
            style = MaterialTheme.typography.bodyLarge
        )
        if (entry.example.isNotBlank()) {
            Text(
                entry.example,
                modifier = Modifier.fillMaxWidth()
                    .background(QuillQuoteBg, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                style = QuoteTextStyle
            )
        }
        if (entry.synonyms.isNotEmpty()) {
            Text(
                text = "Synonyms",
                style = MaterialTheme.typography.labelMedium,
                color = QuillInkSecondary
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                entry.synonyms.forEach { synonym ->
                    Text(
                        text = synonym,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.clip(RoundedCornerShape(16.dp))
                            .background(QuillCoralSoft)
                            .clickable { onOpenSynonym(synonym) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
