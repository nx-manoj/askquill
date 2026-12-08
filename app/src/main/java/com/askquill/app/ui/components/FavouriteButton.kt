package com.askquill.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.askquill.app.R
import com.askquill.app.data.FavouriteWords

@Composable
internal fun FavouriteButton(word: String) {
    val context = LocalContext.current
    val favourites = remember(context) { FavouriteWords.get(context) }
    val words by favourites.words.collectAsState()
    val saved = FavouriteWords.keyFor(word) in words

    IconToggleButton(
        checked = saved,
        onCheckedChange = { favourites.setSaved(word, it) }
    ) {
        Icon(
            imageVector = if (saved) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = stringResource(
                if (saved) R.string.remove_favourite else R.string.add_favourite, word
            ),
            tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
