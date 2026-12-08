package com.askquill.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.askquill.app.R
import com.askquill.app.data.WordNetDictionary
import com.askquill.app.ui.dictionaryResult
import com.askquill.app.ui.theme.QuillDivider
import com.askquill.app.ui.theme.QuillIndigoStart
import com.askquill.app.ui.theme.QuillInkSecondary
import com.askquill.app.ui.theme.QuoteTextStyle

@Composable
internal fun FlashcardReviewScreen(
    dictionary: WordNetDictionary,
    currentWord: String?,
    remaining: Int,
    total: Int,
    onEnd: () -> Unit,
    onAgain: () -> Unit,
    onAdvance: () -> Unit,
    onReviewAgain: (() -> Unit)?
) {
    var revealed by rememberSaveable(currentWord) { mutableStateOf(false) }
    val lookup = if (revealed && currentWord != null) {
        dictionaryResult(currentWord) { dictionary.definitions(currentWord).take(3) }
    } else {
        null
    }
    val meanings = lookup?.getOrNull().orEmpty()
    val listState = key(currentWord) { rememberLazyListState() }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.flashcard_review),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onEnd) { Text(stringResource(R.string.saved_words)) }
            }
        }

        if (currentWord == null) {
            item {
                Text(stringResource(R.string.review_complete), style = MaterialTheme.typography.displaySmall)
            }
            if (onReviewAgain != null) {
                item {
                    Button(onClick = onReviewAgain) { Text(stringResource(R.string.review_again)) }
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.review_remaining, remaining, total),
                        style = MaterialTheme.typography.bodyMedium,
                        color = QuillInkSecondary
                    )
                    LinearProgressIndicator(
                        progress = { (total - remaining).toFloat() / total.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(currentWord, style = MaterialTheme.typography.displaySmall)
                        if (revealed) {
                            if (lookup == null) {
                                Text(stringResource(R.string.loading_flashcard_meaning), color = QuillInkSecondary)
                            } else if (meanings.isEmpty()) {
                                Text(stringResource(R.string.flashcard_meaning_unavailable), color = QuillInkSecondary)
                            }
                            meanings.forEach { entry ->
                                HorizontalDivider(color = QuillDivider)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        entry.partOfSpeech,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = QuillIndigoStart
                                    )
                                    Text(entry.definition, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                            meanings.firstOrNull()?.example?.lineSequence()?.firstOrNull(String::isNotBlank)?.let {
                                Text(it, style = QuoteTextStyle)
                            }
                        }
                    }
                }
            }
            item {
                if (!revealed) {
                    Button(onClick = { revealed = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.reveal_meaning))
                    }
                } else if (lookup != null && meanings.isEmpty()) {
                    TextButton(onClick = {
                        revealed = false
                        onAdvance()
                    }) {
                        Text(stringResource(R.string.skip_flashcard))
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = {
                                revealed = false
                                onAgain()
                            },
                            enabled = meanings.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.flashcard_again)) }
                        Button(
                            onClick = {
                                revealed = false
                                onAdvance()
                            },
                            enabled = meanings.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.flashcard_got_it)) }
                    }
                }
            }
        }
    }
}
