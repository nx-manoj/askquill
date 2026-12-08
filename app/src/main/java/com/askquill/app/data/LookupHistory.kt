package com.askquill.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import java.util.Locale

internal class LookupHistory private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("lookup_history", Context.MODE_PRIVATE)
    private val recent = MutableStateFlow(readQueries())
    val queries = recent.asStateFlow()

    @Synchronized
    fun record(query: String) {
        val display = query.trim().take(MAX_QUERY_LENGTH).trimEnd()
        if (display.isEmpty()) return
        val key = keyFor(display)
        val updated = (listOf(display) + recent.value.filterNot { keyFor(it) == key }).take(MAX_RECENT)
        if (updated == recent.value) return
        prefs.edit().putString(KEY, JSONArray(updated).toString()).apply()
        recent.value = updated
    }

    @Synchronized
    fun clear() {
        prefs.edit().remove(KEY).apply()
        recent.value = emptyList()
    }

    private fun readQueries(): List<String> = try {
        val stored = JSONArray(prefs.getString(KEY, "[]") ?: "[]")
        (0 until minOf(stored.length(), MAX_RECENT)).mapNotNull { stored.optString(it).takeIf(String::isNotBlank) }
    } catch (_: JSONException) {
        emptyList()
    }

    companion object {
        private const val KEY = "queries"
        private const val MAX_RECENT = 8
        private const val MAX_QUERY_LENGTH = 100
        private val whitespace = Regex("\\s+")

        @Volatile private var instance: LookupHistory? = null

        fun get(context: Context): LookupHistory = instance ?: synchronized(this) {
            instance ?: LookupHistory(context.applicationContext).also { instance = it }
        }

        private fun keyFor(query: String) = query.lowercase(Locale.ROOT).replace(whitespace, " ")
    }
}
