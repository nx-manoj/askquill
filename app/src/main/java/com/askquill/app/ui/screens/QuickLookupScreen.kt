package com.askquill.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.askquill.app.data.WordContext
import com.askquill.app.data.LookupHistory
import com.askquill.app.data.WordEntry
import com.askquill.app.data.WordNetDictionary
import com.askquill.app.ui.components.PronounceableWord
import com.askquill.app.ui.dictionaryResult
import com.askquill.app.ui.theme.QuillDivider
import com.askquill.app.ui.theme.QuillIndigoSoft
import com.askquill.app.ui.theme.QuillIndigoStart
import com.askquill.app.ui.theme.QuillInkSecondary
import com.askquill.app.ui.theme.QuillQuoteBg

private val selectableWord = Regex("[\\p{L}\\p{M}\\p{N}]+(?:[’'._-][\\p{L}\\p{M}\\p{N}]+)*")

private data class QuickDefinition(
    val word: String,
    val entries: List<WordEntry>,
    val contextualMeaning: WordEntry? = null
)

@Composable
internal fun QuickLookupScreen(
    selection: String,
    dictionary: WordNetDictionary,
    onClose: () -> Unit,
    onOpenWord: (word: String, sentence: String?) -> Unit
) {
    val words = remember(selection) { selectableWord.findAll(selection).toList() }
    val wordContext = remember(dictionary) { WordContext(dictionary) }
    var selectedIndex by rememberSaveable(selection) { mutableIntStateOf(-1) }
    val initial = dictionaryResult(selection) {
        if (words.size <= 1) {
            val word = words.firstOrNull()?.value ?: selection
            val entries = dictionary.popupDefinitions(selection).ifEmpty {
                if (word == selection) emptyList() else dictionary.popupDefinitions(word)
            }
            QuickDefinition(word, entries)
        } else {
            val entries = dictionary.definitions(selection).ifEmpty {
                val phrase = selection.trim('“', '”', '"', '.', '!', '?')
                if (phrase == selection) emptyList() else dictionary.definitions(phrase)
            }
            if (entries.isEmpty()) null else QuickDefinition(selection, entries)
        }
    }
    val sentenceMode = initial?.isSuccess == true && initial.getOrNull() == null
    val selected = words.getOrNull(selectedIndex)
    val result = if (sentenceMode && selected != null) {
        dictionaryResult(selectedIndex) {
            val entries = dictionary.definitionsForLookup(selected.value)
            QuickDefinition(
                word = selected.value,
                entries = entries,
                contextualMeaning = wordContext.bestMeaning(entries, selected.value, selection)
            )
        }
    } else {
        initial
    }
    val definition = result?.getOrNull()
    val context = LocalContext.current
    val history = remember(context) { LookupHistory.get(context) }
    LaunchedEffect(definition?.word) {
        if (definition != null && words.isNotEmpty()) {
            history.record(definition.word)
        }
    }
    val maxContentHeight = (LocalConfiguration.current.screenHeightDp * 0.68f).dp

    Surface(
        modifier = Modifier.fillMaxWidth().semantics { paneTitle = "Ask Quill lookup" },
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ask Quill", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close lookup")
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxContentHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (sentenceMode) {
                    SentencePicker(selection, words, selectedIndex) { selectedIndex = it }
                }

                when {
                    sentenceMode && selected == null -> Unit
                    result == null -> Text("Looking up…", style = MaterialTheme.typography.bodyMedium)
                    result.isFailure -> Text(
                        "The offline dictionary could not be opened.",
                        color = MaterialTheme.colorScheme.error
                    )
                    definition != null -> QuickDefinitions(
                        definition = definition,
                        sentence = selection.takeIf { sentenceMode },
                        onOpenWord = onOpenWord
                    )
                }
            }
        }
    }
}

@Composable
private fun SentencePicker(
    sentence: String,
    words: List<MatchResult>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val sentenceWithLinks = buildAnnotatedString {
        var offset = 0
        words.forEachIndexed { index, word ->
            append(sentence.substring(offset, word.range.first))
            val selected = index == selectedIndex
            withLink(
                LinkAnnotation.Clickable(
                    tag = "word-$index",
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = QuillIndigoStart,
                            background = if (selected) QuillIndigoSoft else Color.Unspecified,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    ),
                    linkInteractionListener = { onSelect(index) }
                )
            ) {
                append(word.value)
            }
            offset = word.range.last + 1
        }
        append(sentence.substring(offset))
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Tap a word in the sentence", style = MaterialTheme.typography.labelLarge, color = QuillInkSecondary)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Text(
                text = sentenceWithLinks,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 160.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            )
        }
    }
}

@Composable
private fun QuickDefinitions(
    definition: QuickDefinition,
    sentence: String?,
    onOpenWord: (String, String?) -> Unit
) {
    val contextual = definition.contextualMeaning
    val entries = definition.entries.distinctBy { it.partOfSpeech to it.definition }.take(3)
    val lead = contextual ?: entries.firstOrNull()
    PronounceableWord(
        word = lead?.word ?: definition.word,
        titleStyle = MaterialTheme.typography.headlineMedium,
        available = lead != null
    )
    if (lead == null) {
        Text("No offline definition found.", color = QuillInkSecondary)
        return
    }
    if (sentence != null) {
        Text(
            text = if (contextual != null) "Meaning in this sentence" else "Possible meanings",
            style = MaterialTheme.typography.labelLarge,
            color = QuillInkSecondary
        )
    }

    val shown = if (contextual == null) entries else listOf(contextual)
    shown.forEachIndexed { index, entry ->
        if (index > 0) HorizontalDivider(color = QuillDivider)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (entry.word == lead.word) entry.partOfSpeech else "${entry.word} · ${entry.partOfSpeech}",
                style = MaterialTheme.typography.labelLarge,
                color = QuillIndigoStart
            )
            Text(entry.definition, style = MaterialTheme.typography.bodyLarge)
        }
    }
    lead.example.lineSequence().firstOrNull(String::isNotBlank)?.let { example ->
        Surface(shape = RoundedCornerShape(14.dp), color = QuillQuoteBg) {
            Text(
                text = example,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            )
        }
    }
    if (sentence != null) {
        Button(onClick = { onOpenWord(lead.word, sentence) }) {
            Text("Explain with AI")
        }
    }
    TextButton(onClick = { onOpenWord(lead.word, null) }) {
        Text("Open in Dictionary")
    }
}
