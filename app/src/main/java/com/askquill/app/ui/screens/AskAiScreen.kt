package com.askquill.app.ui.screens

import android.database.sqlite.SQLiteException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.askquill.app.ai.AiAnswer
import com.askquill.app.ai.AiDraft
import com.askquill.app.ai.AiMode
import com.askquill.app.ai.DictionaryAi
import com.askquill.app.ai.ModelStatus
import com.askquill.app.ai.OfflineModel
import com.askquill.app.ui.components.OfflineModelCard
import com.askquill.app.ui.theme.QuillInkSecondary
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskAiScreen(
    model: OfflineModel,
    dictionaryAi: DictionaryAi,
    draft: AiDraft?,
    onConsumeDraft: () -> Unit,
    onOpenWord: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val status by model.status.collectAsState()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var word by rememberSaveable { mutableStateOf("") }
    var sentence by rememberSaveable { mutableStateOf("") }
    var otherWord by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(AiMode.Context) }
    var answer by remember { mutableStateOf<AiAnswer?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var task by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(draft) {
        if (draft == null) return@LaunchedEffect
        task?.cancel()
        word = draft.word
        mode = draft.mode
        otherWord = draft.otherWord
        sentence = draft.sentence.take(480)
        answer = null
        errorMessage = null
        onConsumeDraft()
    }

    fun clearAnswer() {
        answer = null
        errorMessage = null
    }

    fun ask() {
        if (working || status != ModelStatus.Installed) return
        focus.clearFocus()
        clearAnswer()
        working = true
        task = scope.launch {
            try {
                answer = when (mode) {
                    AiMode.Context -> dictionaryAi.explain(word, sentence.trim())
                    AiMode.Compare -> dictionaryAi.compare(word, otherWord)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: IOException) {
                errorMessage = error.message
            } catch (error: IllegalArgumentException) {
                errorMessage = error.message
            } catch (error: IllegalStateException) {
                errorMessage = error.message
            } catch (error: SQLiteException) {
                errorMessage = "The offline dictionary could not be opened."
            } finally {
                working = false
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ask Quill", style = MaterialTheme.typography.headlineMedium)
                Text("On-device AI", style = MaterialTheme.typography.bodyMedium, color = QuillInkSecondary)
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiMode.entries.forEach { option ->
                    FilterChip(
                        selected = option == mode,
                        enabled = !working,
                        label = { Text(option.label) },
                        onClick = {
                            mode = option
                            clearAnswer()
                        }
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = word,
                    onValueChange = {
                        word = it.take(100)
                        clearAnswer()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Word") },
                    singleLine = true,
                    enabled = !working
                )
                if (mode == AiMode.Context) {
                    OutlinedTextField(
                        value = sentence,
                        onValueChange = {
                            sentence = it.take(480)
                            clearAnswer()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Sentence") },
                        placeholder = { Text("Paste a sentence that uses the word") },
                        minLines = 3,
                        maxLines = 6,
                        enabled = !working
                    )
                } else {
                    OutlinedTextField(
                        value = otherWord,
                        onValueChange = {
                            otherWord = it.take(100)
                            clearAnswer()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Compare with") },
                        singleLine = true,
                        enabled = !working
                    )
                }
            }
        }
        if (status != ModelStatus.Installed) {
            item { OfflineModelCard(model, status) }
        } else {
            item {
                val details = if (mode == AiMode.Context) sentence else otherWord
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(enabled = !working && word.isNotBlank() && details.isNotBlank(), onClick = ::ask) {
                        Text(if (mode == AiMode.Context) "Explain" else "Compare")
                    }
                    if (working) {
                        TextButton(onClick = { task?.cancel() }) { Text("Cancel") }
                    }
                }
            }
        }
        if (working) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Working on this device…", color = QuillInkSecondary)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
        errorMessage?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        answer?.let { result ->
            item {
                Surface(color = Color.White, shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            if (result.showsPossibleMeanings) "Possible meanings" else "Quill’s explanation",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(result.explanation, style = MaterialTheme.typography.bodyLarge)
                        result.sources.forEach { entry ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (result.showsPossibleMeanings ||
                                    (mode == AiMode.Context && !result.explanation.contains(entry.definition.trimEnd('.')))
                                ) {
                                    Text(
                                        "${entry.word} · ${entry.partOfSpeech}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = QuillInkSecondary
                                    )
                                    Text(entry.definition)
                                }
                                if (!result.showsPossibleMeanings) {
                                    TextButton(onClick = { onOpenWord(entry.word) }) {
                                        Text("Open ${entry.word} in Dictionary")
                                    }
                                }
                            }
                        }
                        if (result.showsPossibleMeanings) {
                            result.sources.firstOrNull()?.let { entry ->
                                TextButton(onClick = { onOpenWord(entry.word) }) {
                                    Text("Open ${entry.word} in Dictionary")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
