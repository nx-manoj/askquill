package com.askquill.app

import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.askquill.app.data.WordNetDictionary
import com.askquill.app.ui.screens.QuickLookupScreen
import com.askquill.app.ui.theme.AskQuillTheme
import kotlin.math.roundToInt

class QuickLookupActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val selection = when (intent.action) {
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            else -> null
        }?.take(MAX_SELECTION_LENGTH)?.toString()?.trim()
        if (selection.isNullOrBlank()) {
            finish()
            return
        }

        setFinishOnTouchOutside(true)
        setContent {
            AskQuillTheme(styleSystemBars = false) {
                QuickLookupScreen(
                    selection = selection,
                    dictionary = WordNetDictionary.get(this),
                    onClose = ::finish,
                    onOpenWord = { word, sentence ->
                        MainActivity.openLookup(this, word, sentence)
                        finish()
                    }
                )
            }
        }
        val widthDp = (resources.configuration.screenWidthDp - 32).coerceIn(1, 420)
        window.setLayout((widthDp * resources.displayMetrics.density).roundToInt(), WRAP_CONTENT)
    }

    private companion object {
        const val MAX_SELECTION_LENGTH = 480
    }
}
