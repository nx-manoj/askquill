package com.askquill.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

internal class FavouriteWords private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("favourites", Context.MODE_PRIVATE)
    private val saved = MutableStateFlow(
        prefs.getStringSet(KEY, emptySet()).orEmpty().associateBy(::keyFor)
    )
    val words = saved.asStateFlow()

    @Synchronized
    fun setSaved(word: String, isSaved: Boolean) {
        val display = word.trim()
        if (display.isEmpty()) return
        val key = keyFor(display)
        val current = saved.value
        val updated = if (isSaved) current + (key to display) else current - key
        if (updated == current) return
        prefs.edit().putStringSet(KEY, updated.values.toSet()).apply()
        saved.value = updated
    }

    companion object {
        private const val KEY = "words"
        @Volatile private var instance: FavouriteWords? = null

        fun get(context: Context): FavouriteWords = instance ?: synchronized(this) {
            instance ?: FavouriteWords(context.applicationContext).also { instance = it }
        }

        fun keyFor(word: String): String = word.trim().lowercase(Locale.ROOT)
    }
}
