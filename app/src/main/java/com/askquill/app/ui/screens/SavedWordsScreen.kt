package com.askquill.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.askquill.app.R
import com.askquill.app.data.FavouriteWords
import com.askquill.app.data.WordNetDictionary
import com.askquill.app.ui.components.FavouriteButton
import com.askquill.app.ui.theme.QuillInkSecondary

@Composable
internal fun SavedWordsScreen(dictionary: WordNetDictionary, onOpenWord: (String) -> Unit) {
    val context = LocalContext.current
    val favourites = remember(context) { FavouriteWords.get(context) }
    val words by favourites.words.collectAsState()
    val sorted = remember(words) { words.values.sortedWith(String.CASE_INSENSITIVE_ORDER) }
    var reviewQueue by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }
    var reviewTotal by rememberSaveable { mutableIntStateOf(0) }

    fun startReview() {
        reviewTotal = sorted.size
        reviewQueue = ArrayList(sorted)
    }

    val queue = reviewQueue
    if (queue != null) {
        BackHandler { reviewQueue = null }
        FlashcardReviewScreen(
            dictionary = dictionary,
            currentWord = queue.firstOrNull(),
            remaining = queue.size,
            total = reviewTotal,
            onEnd = { reviewQueue = null },
            onAgain = { reviewQueue = ArrayList(queue.drop(1) + queue.take(1)) },
            onAdvance = { reviewQueue = ArrayList(queue.drop(1)) },
            onReviewAgain = if (sorted.isNotEmpty()) ::startReview else null
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(stringResource(R.string.saved_words), style = MaterialTheme.typography.displaySmall)
        }
        if (sorted.isNotEmpty()) {
            item {
                Button(onClick = ::startReview) {
                    Text(stringResource(R.string.review_flashcards))
                }
            }
        } else {
            item {
                Text(
                    stringResource(R.string.saved_words_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = QuillInkSecondary
                )
            }
        }
        items(sorted, key = { FavouriteWords.keyFor(it) }) { word ->
            Surface(
                onClick = { onOpenWord(word) },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(word, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    FavouriteButton(word)
                }
            }
        }
    }
}
