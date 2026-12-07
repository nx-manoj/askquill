package com.askquill.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.askquill.app.data.WordEntry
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
        val scroll = key(word) { rememberScrollState() }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = 22.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entries.firstOrNull()?.word ?: word,
                    style = MaterialTheme.typography.displaySmall
                )
                if (pronunciation != null) {
                    Text(
                        text = pronunciation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = QuillInkSecondary
                    )
                }
            }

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

            entries.groupBy { it.partOfSpeech }.forEach { (part, senses) ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = part.replaceFirstChar { it.titlecase() },
                        style = MaterialTheme.typography.titleMedium,
                        color = QuillIndigoStart
                    )
                    senses.forEachIndexed { index, entry ->
                        DictionarySense(
                            entry = entry,
                            number = (index + 1).takeIf { senses.size > 1 },
                            onOpenSynonym = onOpenSynonym
                        )
                    }
                }
            }

            val note = entries.firstOrNull { it.aiInsight.isNotBlank() }
            if (note != null) {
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

            if (entries.isNotEmpty()) {
                TextButton(onClick = {
                    onDismiss()
                    onCompare("")
                }) { Text("Compare with another word") }
            }

            val origin = entries.firstOrNull { it.etymology.isNotBlank() }?.etymology
            if (origin != null) {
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
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = QuillQuoteBg,
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(entry.example, modifier = Modifier.padding(14.dp), style = QuoteTextStyle)
            }
        }
        if (entry.synonyms.isNotEmpty()) {
            Text(
                text = "Synonyms",
                style = MaterialTheme.typography.labelMedium,
                color = QuillInkSecondary
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                entry.synonyms.forEach { synonym ->
                    Surface(
                        onClick = { onOpenSynonym(synonym) },
                        color = QuillCoralSoft,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = synonym,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
