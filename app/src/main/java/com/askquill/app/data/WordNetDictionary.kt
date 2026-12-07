package com.askquill.app.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.AtomicFile
import java.io.File
import java.util.Locale

class WordNetDictionary private constructor(context: Context) {
    private val db by lazy {
        val file = AtomicFile(File(context.noBackupFilesDir, DATABASE_ASSET))
        if (!file.baseFile.isFile) {
            val output = file.startWrite()
            try {
                context.assets.open(DATABASE_ASSET).use { input -> input.copyTo(output) }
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

    fun search(query: String): List<WordEntry> {
        val term = normalize(query)
        if (term.isEmpty()) return emptyList()

        val matches = linkedMapOf<String, WordEntry>()
        fun add(entry: WordEntry) {
            matches.putIfAbsent(normalize(entry.word), entry)
        }

        previews("WHERE t.term = ?", arrayOf(term)).forEach(::add)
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

        val prefixes = previews(
            "WHERE t.term >= ? AND t.term < ? ORDER BY t.term LIMIT $PAGE_SIZE",
            arrayOf(term, term + "\uffff")
        ) + featured.filterKeys { it.startsWith(term) }.values
        prefixes.sortedBy { normalize(it.word) }.forEach(::add)
        return matches.values.take(PAGE_SIZE)
    }

    fun definitions(word: String): List<WordEntry> {
        val term = normalize(word)
        val curated = featured[term]
        val senses = db.rawQuery(
            """
            SELECT t.spelling, s.part_of_speech, s.definition, s.examples, s.synonyms
            FROM term_senses ts
            JOIN terms t ON t.term = ts.term
            JOIN senses s ON s.id = ts.sense_id
            WHERE ts.term = ?
            ORDER BY ts.ordinal
            """.trimIndent(),
            arrayOf(term)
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
