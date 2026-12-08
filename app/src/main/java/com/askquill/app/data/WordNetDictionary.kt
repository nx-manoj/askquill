package com.askquill.app.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.AtomicFile
import android.util.LruCache
import java.io.File
import java.util.Locale

class WordNetDictionary private constructor(context: Context) {
    private val db by lazy {
        val file = AtomicFile(File(context.noBackupFilesDir, DATABASE_ASSET))
        if (!file.baseFile.isFile) {
            val output = file.startWrite()
            try {
                context.assets.open(DATABASE_ASSET).use { input -> input.copyTo(output, 128 * 1024) }
                file.finishWrite(output)
            } catch (error: Exception) {
                file.failWrite(output)
                throw error
            }
        }
        SQLiteDatabase.openDatabase(
            file.baseFile.path,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        )
    }

    private val featured = SampleDictionary.entries.associateBy { normalize(it.word) }
    // The bundled database is immutable. Keep only recent results in this process.
    private val searches = LruCache<String, List<WordEntry>>(32)
    private val definitionsCache = LruCache<String, List<WordEntry>>(64)

    internal fun prepare() {
        db
    }

    fun search(query: String): List<WordEntry> {
        val term = normalize(query)
        if (term.isEmpty()) return emptyList()

        searches.get(term)?.let { return it }
        val rows = previews(
            "WHERE t.term >= ? AND t.term < ? ORDER BY t.term LIMIT $PAGE_SIZE",
            arrayOf(term, term + "\uffff")
        )
        // The ordered range already includes the exact match, if present.
        val matches = matchingForms(term, rows.firstOrNull()?.takeIf { normalize(it.word) == term })
        val prefixes = rows + featured.filterKeys { it.startsWith(term) }.values
        prefixes.map { normalize(it.word) to it }.sortedBy { it.first }.forEach { (key, entry) ->
            matches.putIfAbsent(key, entry)
        }
        return matches.values.take(PAGE_SIZE).also { searches.put(term, it) }
    }

    fun definitionsForLookup(word: String): List<WordEntry> {
        val term = normalize(word)
        if (term.isEmpty()) return emptyList()
        return matchingForms(term).values.flatMap { definitions(it.word) }
    }

    internal fun popupDefinitions(word: String): List<WordEntry> {
        val term = normalize(word)
        if (term.isEmpty()) return emptyList()
        val exact = definitionsCache.get(term) ?: loadDefinitions(term, limit = 3)
        val preview = exact.distinctBy { it.partOfSpeech to it.definition }.take(3)
        if (preview.size == 3) return preview
        return definitionsForLookup(word).distinctBy { it.partOfSpeech to it.definition }.take(3)
    }

    private fun matchingForms(
        term: String,
        exact: WordEntry? = previews("WHERE t.term = ?", arrayOf(term)).firstOrNull()
    ): LinkedHashMap<String, WordEntry> {
        val matches = linkedMapOf<String, WordEntry>()
        fun add(entry: WordEntry) {
            matches.putIfAbsent(normalize(entry.word), entry)
        }

        exact?.let(::add)
        featured[term]?.let(::add)
        previews(
            "JOIN exceptions e ON e.term = t.term WHERE e.form = ? ORDER BY t.term",
            arrayOf(term)
        ).forEach(::add)

        for ((part, rules) in suffixRules) {
            for ((ending, replacement) in rules) {
                if (term.length <= ending.length || !term.endsWith(ending)) continue
                val base = term.dropLast(ending.length) + replacement
                previews(
                    """
                    WHERE t.term = ? AND EXISTS (
                        SELECT 1 FROM term_senses ts JOIN senses s ON s.id = ts.sense_id
                        WHERE ts.term = t.term AND s.part_of_speech = ?
                    )
                    """.trimIndent(),
                    arrayOf(base, part)
                ).forEach(::add)
            }
        }

        return matches
    }

    fun definitions(word: String): List<WordEntry> {
        val term = normalize(word)
        return definitionsCache.get(term) ?: loadDefinitions(term).also { definitionsCache.put(term, it) }
    }

    private fun loadDefinitions(term: String, limit: Int = -1): List<WordEntry> {
        val curated = featured[term]
        val senses = db.rawQuery(
            """
            SELECT t.spelling, s.part_of_speech, s.definition, s.examples, s.synonyms
            FROM term_senses ts
            JOIN terms t ON t.term = ts.term
            JOIN senses s ON s.id = ts.sense_id
            WHERE ts.term = ?
            ORDER BY ts.ordinal
            LIMIT ?
            """.trimIndent(),
            arrayOf(term, limit.toString())
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        cursor.preview().copy(
                            example = cursor.getString(3).lineSequence()
                                .filter(String::isNotBlank)
                                .joinToString("\n") { "“$it”" },
                            synonyms = cursor.getString(4).lineSequence()
                                .filter { it.isNotBlank() && normalize(it) != term }
                                .distinctBy(::normalize)
                                .toList()
                        )
                    )
                }
            }
        }
        if (senses.isEmpty()) return listOfNotNull(curated)
        if (curated == null) return senses

        val curatedIndex = senses.indexOfFirst { it.partOfSpeech == curated.partOfSpeech }
        return senses.mapIndexed { index, sense ->
            if (index == curatedIndex) {
                sense.copy(
                    ipa = curated.ipa,
                    example = sense.example.ifBlank { curated.example },
                    etymology = curated.etymology,
                    aiInsight = curated.aiInsight,
                    nuanceTip = curated.nuanceTip
                )
            } else {
                sense
            }
        }
    }

    fun browse(after: String?): List<WordEntry> = previews(
        "WHERE t.term > ? ORDER BY t.term LIMIT ${PAGE_SIZE + 1}",
        arrayOf(after?.let(::normalize).orEmpty())
    )

    fun isException(form: String, word: String): Boolean = db.rawQuery(
        "SELECT 1 FROM exceptions WHERE form = ? AND term = ?",
        arrayOf(normalize(form), normalize(word))
    ).use { it.moveToFirst() }

    private fun previews(clause: String, args: Array<String>): List<WordEntry> =
        db.rawQuery(
            """
            SELECT t.spelling, p.part_of_speech, p.definition
            FROM terms t JOIN senses p ON p.id = t.first_sense
            $clause
            """.trimIndent(),
            args
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val entry = cursor.preview()
                    add(entry.copy(ipa = featured[normalize(entry.word)]?.ipa.orEmpty()))
                }
            }
        }

    private fun Cursor.preview() = WordEntry(
        word = getString(0),
        partOfSpeech = getString(1),
        definition = getString(2)
    )

    companion object {
        const val PAGE_SIZE = 40
        private const val DATABASE_ASSET = "wordnet-3.0.sqlite"
        private val whitespace = Regex("\\s+")

        @Volatile private var instance: WordNetDictionary? = null

        fun get(context: Context): WordNetDictionary = instance ?: synchronized(this) {
            instance ?: WordNetDictionary(context.applicationContext).also { instance = it }
        }

        private fun normalize(word: String): String = word.lowercase(Locale.ROOT)
            .replace('_', ' ')
            .replace('’', '\'')
            .trim()
            .replace(whitespace, " ")

        // WordNet's standard detachment rules, restricted to the matching part of speech.
        private val suffixRules = mapOf(
            "noun" to listOf(
                "s" to "", "ses" to "s", "xes" to "x", "zes" to "z",
                "ches" to "ch", "shes" to "sh", "men" to "man", "ies" to "y"
            ),
            "verb" to listOf(
                "s" to "", "ies" to "y", "es" to "e", "es" to "",
                "ed" to "e", "ed" to "", "ing" to "e", "ing" to ""
            ),
            "adjective" to listOf("er" to "", "est" to "", "er" to "e", "est" to "e")
        )
    }
}
