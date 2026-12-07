package com.askquill.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.askquill.app.ui.screens.SettingsScreen
import com.askquill.app.ui.screens.WordDetailSheet
import com.askquill.app.ui.theme.AskQuillTheme
import com.askquill.app.ui.theme.QuillBg

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AskQuillTheme {
                AskQuillApp(WordNetDictionary.get(this), OfflineModel.get(this))
            }
        }
    }
}

@Composable
fun AskQuillApp(dictionary: WordNetDictionary, model: OfflineModel) {
    var selectedTab by remember { mutableStateOf(QuillTab.Home) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedWord by remember { mutableStateOf<String?>(null) }
    var pendingAiDraft by remember { mutableStateOf<AiDraft?>(null) }
    val dictionaryAi = remember(dictionary, model) { DictionaryAi(dictionary, model) }

    val lookup = if (searchQuery.isBlank()) {
        Result.success(emptyList())
    } else {
        dictionaryResult(searchQuery) { dictionary.search(searchQuery) }
    }
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val tabStates = rememberSaveableStateHolder()
    val openAskQuill: (AiDraft) -> Unit = { draft ->
        pendingAiDraft = draft
        selectedTab = QuillTab.AskAi
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(QuillBg)
            .imePadding()
    ) {
        Crossfade(
            targetState = selectedTab,
            modifier = Modifier.weight(1f),
            animationSpec = tween(durationMillis = 220),
            label = "tabCrossfade"
        ) { tab ->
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
