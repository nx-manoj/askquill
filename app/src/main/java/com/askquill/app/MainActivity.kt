package com.askquill.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.askquill.app.ai.AiDraft
import com.askquill.app.ai.AiMode
import com.askquill.app.ai.DictionaryAi
import com.askquill.app.ai.OfflineModel
import com.askquill.app.data.WordNetDictionary
import com.askquill.app.ui.dictionaryResult
import com.askquill.app.ui.components.FloatingNavBar
import com.askquill.app.ui.components.QuillTab
import com.askquill.app.ui.screens.AskAiScreen
import com.askquill.app.ui.screens.DictionaryScreen
import com.askquill.app.ui.screens.HomeScreen
import com.askquill.app.ui.screens.SavedWordsScreen
import com.askquill.app.ui.screens.SettingsScreen
import com.askquill.app.ui.screens.WordDetailSheet
import com.askquill.app.ui.theme.AskQuillTheme
import com.askquill.app.ui.theme.QuillBg

class MainActivity : ComponentActivity() {
    private var incomingLookup by mutableStateOf<LookupRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) receiveLookup(intent)
        enableEdgeToEdge()
        setContent {
            AskQuillTheme {
                AskQuillApp(
                    dictionary = WordNetDictionary.get(this),
                    model = OfflineModel.get(this),
                    incomingLookup = incomingLookup,
                    onConsumeLookup = { incomingLookup = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiveLookup(intent)
    }

    private fun receiveLookup(intent: Intent) {
        if (intent.action != ACTION_OPEN_LOOKUP) return
        val word = intent.getStringExtra(EXTRA_WORD)?.trim()?.take(100).orEmpty()
        if (word.isBlank()) return
        incomingLookup = LookupRequest(word, intent.getStringExtra(EXTRA_SENTENCE)?.take(480))
    }

    companion object {
        private const val ACTION_OPEN_LOOKUP = "com.askquill.app.action.OPEN_LOOKUP"
        private const val EXTRA_WORD = "word"
        private const val EXTRA_SENTENCE = "sentence"

        internal fun openLookup(context: Context, word: String, sentence: String?) {
            context.startActivity(Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_LOOKUP
                putExtra(EXTRA_WORD, word)
                putExtra(EXTRA_SENTENCE, sentence)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            })
        }
    }
}

private data class LookupRequest(val word: String, val sentence: String?)

@Composable
private fun AskQuillApp(
    dictionary: WordNetDictionary,
    model: OfflineModel,
    incomingLookup: LookupRequest?,
    onConsumeLookup: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(QuillTab.Home) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedWord by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingAiDraft by remember { mutableStateOf<AiDraft?>(null) }
    val dictionaryAi = remember(dictionary, model) { DictionaryAi(dictionary, model) }

    // Start first-install extraction on IO while the user is on the home screen.
    dictionaryResult(dictionary) { dictionary.prepare() }
    val query = searchQuery
    val lookup = if (query.isBlank()) {
        Result.success(emptyList())
    } else {
        dictionaryResult(query, debounceMillis = 90) { dictionary.search(query) }
    }
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val tabStates = rememberSaveableStateHolder()
    val openAskQuill: (AiDraft) -> Unit = { draft ->
        pendingAiDraft = draft
        selectedTab = QuillTab.AskAi
    }
    LaunchedEffect(incomingLookup) {
        val lookupRequest = incomingLookup ?: return@LaunchedEffect
        if (lookupRequest.sentence == null) {
            selectedTab = QuillTab.Dictionary
            searchQuery = lookupRequest.word
            selectedWord = lookupRequest.word
        } else {
            selectedWord = null
            openAskQuill(AiDraft(lookupRequest.word, sentence = lookupRequest.sentence))
        }
        onConsumeLookup()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(QuillBg)
            .imePadding()
    ) {
        Box(modifier = Modifier.weight(1f)) {
            val tab = selectedTab
            tabStates.SaveableStateProvider(tab.name) {
                when (tab) {
                    QuillTab.Home -> HomeScreen(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        lookup = lookup,
                        onOpenWord = { selectedWord = it.word },
                        onOpenAskAi = { openAskQuill(AiDraft(it)) }
                    )

                    QuillTab.Dictionary -> DictionaryScreen(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        lookup = lookup,
                        dictionary = dictionary,
                        onOpenWord = { selectedWord = it.word },
                        onAskQuill = { openAskQuill(AiDraft(it)) }
                    )

                    QuillTab.AskAi -> AskAiScreen(
                        model = model,
                        dictionaryAi = dictionaryAi,
                        draft = pendingAiDraft,
                        onConsumeDraft = { pendingAiDraft = null },
                        onOpenWord = { selectedWord = it }
                    )

                    QuillTab.Saved -> SavedWordsScreen(
                        dictionary = dictionary,
                        onOpenWord = { selectedWord = it }
                    )
                    QuillTab.Settings -> SettingsScreen(model)
                }
            }
        }

        if (!keyboardVisible) {
            FloatingNavBar(selectedTab = selectedTab, onSelectTab = { selectedTab = it })
        }
    }

    selectedWord?.let { word ->
        WordDetailSheet(
            word = word,
            definitions = dictionaryResult(word) { dictionary.definitions(word) },
            onDismiss = { selectedWord = null },
            onExplain = { openAskQuill(AiDraft(word)) },
            onCompare = { openAskQuill(AiDraft(word, AiMode.Compare, it)) },
            onOpenSynonym = { selectedWord = it }
        )
    }
}
