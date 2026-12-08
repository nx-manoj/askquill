package com.askquill.app.ui.components

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.askquill.app.R
import com.askquill.app.ui.theme.QuillIndigoSoft
import com.askquill.app.ui.theme.QuillIndigoStart
import com.askquill.app.ui.theme.QuillInkSecondary
import java.util.Locale

@Composable
internal fun PronounceableWord(word: String, titleStyle: TextStyle, available: Boolean) {
    if (!available) {
        Text(word, style = titleStyle)
        return
    }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var message by remember(word) { mutableStateOf<Int?>(null) }
    val speech = remember(context, word) { OfflinePronouncer(context) { message = it } }
    DisposableEffect(speech, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) speech.stop()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            speech.close()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(word, style = titleStyle, modifier = Modifier.weight(1f))
            FavouriteButton(word)
            IconButton(
                onClick = { speech.speak(word) },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = QuillIndigoSoft, contentColor = QuillIndigoStart
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = stringResource(R.string.pronounce_word, word))
            }
        }
        message?.let {
            Text(
                stringResource(it),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = QuillInkSecondary
            )
        }
    }
}

private class OfflinePronouncer(context: Context, private val showMessage: (Int?) -> Unit) {
    private val appContext = context.applicationContext
    private val locale = context.resources.configuration.locales[0]
    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var closed = false
    private var pendingWord: String? = null
    private var utteranceId: String? = null
    private var nextId = 0

    fun speak(word: String) {
        pendingWord = word
        if (ready) {
            playPending()
        } else {
            showMessage(R.string.pronunciation_preparing)
            if (engine == null) {
                engine = TextToSpeech(appContext) { status -> main.post { initialized(status) } }
            }
        }
    }

    private fun initialized(status: Int) {
        val tts = engine ?: return
        if (status != TextToSpeech.SUCCESS) {
            tts.shutdown()
            engine = null
            pendingWord = null
            showMessage(R.string.pronunciation_no_voice)
            return
        }
        ready = true
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) = Unit
            override fun onDone(id: String) = complete(id, null)
            @Deprecated("Called by older engines")
            override fun onError(id: String) = complete(id, R.string.pronunciation_failed)
            override fun onError(id: String, errorCode: Int) = complete(
                id,
                if (errorCode == TextToSpeech.ERROR_NOT_INSTALLED_YET) R.string.pronunciation_no_voice
                else R.string.pronunciation_failed
            )
        })
        playPending()
    }

    private fun playPending() {
        val tts = engine ?: return
        val word = pendingWord ?: return
        pendingWord = null
        val default = tts.defaultVoice
        val voices = tts.voices.orEmpty()
            .filter { voice ->
                voice.locale.language == Locale.ENGLISH.language && !voice.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features.orEmpty()
            }
            .sortedWith(compareByDescending<Voice> { it == default }
                .thenByDescending { it.locale.country == locale.country }
                .thenByDescending { it.locale.country == Locale.US.country }
                .thenByDescending { it.quality }
                .thenBy { it.name })
        if (voices.none { tts.setVoice(it) == TextToSpeech.SUCCESS }) {
            showMessage(R.string.pronunciation_no_voice)
            return
        }
        val id = "word-${++nextId}"
        utteranceId = id
        showMessage(null)
        if (tts.speak(word, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) {
            utteranceId = null
            showMessage(R.string.pronunciation_failed)
        }
    }

    private fun complete(id: String, message: Int?) {
        main.post {
            if (!closed && id == utteranceId) {
                utteranceId = null
                showMessage(message)
            }
        }
    }

    fun stop() {
        pendingWord = null
        utteranceId = null
        engine?.stop()
        showMessage(null)
    }

    fun close() {
        closed = true
        pendingWord = null
        engine?.shutdown()
        engine = null
    }
}
