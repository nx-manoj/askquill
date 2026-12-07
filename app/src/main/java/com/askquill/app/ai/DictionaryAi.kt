package com.askquill.app.ai

import com.askquill.app.data.WordEntry
import com.askquill.app.data.WordNetDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class AiMode(val label: String) {
    Context("Explain in context"),
    Compare("Compare words")
}

data class AiDraft(
    val word: String,
    val mode: AiMode = AiMode.Context,
    val otherWord: String = ""
)

data class AiAnswer(val explanation: String, val sources: List<WordEntry>)

class DictionaryAi(
    private val dictionary: WordNetDictionary,
    private val model: OfflineModel
) {
    suspend fun explain(word: String, sentence: String): AiAnswer {
        val entries = find(word)
        val name = entries.first().word
        val nameTokens = tokens(name)
        val stems = nameTokens.map(::stem)
        val sentenceTokens = tokens(sentence)
        val mentions = if (nameTokens.isEmpty()) emptyList() else sentenceTokens.windowed(nameTokens.size)
        val hasWord = mentions.any { phrase -> phrase.map(::stem) == stems } ||
            withContext(Dispatchers.IO) {
                mentions.any { phrase -> dictionary.isException(phrase.joinToString(" "), name) }
            }
        if (!hasWord) {
            return AiAnswer("Include “$name” in the sentence so Quill can explain how it’s used.", emptyList())
        }

        val clues = sentenceTokens.filterNot { it in commonWords }.map(::stem).toSet() - stems.toSet()
        val ranked = entries.map { entry -> entry to score(entry, clues) }
            .sortedByDescending { it.second }
        val (entry, score) = ranked.first()
        val runnerUp = ranked.getOrNull(1)?.second
        if (runnerUp != null && (score < 3 || score - runnerUp < 2)) {
            return AiAnswer(
                "There isn’t enough context to choose a meaning for “$name”. Try adding a clue about what happened or where it took place.",
                emptyList()
            )
        }

        val explanation = model.generate(
            system = """
                You are a dictionary tutor. Explain the given dictionary meaning in plain English.
                Use the supplied meaning and connect it to a detail in the sentence. Give one short sentence.
            """.trimIndent(),
            request = """
                Word: ${quoted(name)}
                Sentence: ${quoted(sentence)}
                Dictionary meaning (${entry.partOfSpeech}): ${quoted(entry.definition)}
                Explain this meaning in the sentence.
            """.trimIndent(),
            grammar = """root ::= [^\r\n]+"""
        )
        return AiAnswer(explanation, listOf(entry))
    }

    suspend fun compare(word: String, otherWord: String): AiAnswer {
        val left = find(word)
        val right = find(otherWord)
        if (left.first().word.equals(right.first().word, ignoreCase = true)) {
            throw IllegalArgumentException("Enter two different words to compare.")
        }
        val rightParts = right.map { it.partOfSpeech }.toSet()
        val sharedPart = left.firstOrNull { it.aiInsight.isNotBlank() && it.partOfSpeech in rightParts }
            ?.partOfSpeech ?: left.firstOrNull { it.partOfSpeech in rightParts }?.partOfSpeech
        val first = left.firstOrNull { it.partOfSpeech == sharedPart } ?: left.first()
        val second = right.firstOrNull { it.partOfSpeech == sharedPart } ?: right.first()
        val usageNotes = listOf(first.nuanceTip, second.nuanceTip).filter(String::isNotBlank)
            .joinToString(" ")
        val usageContrast = when {
            mentions(first.nuanceTip, second.word) -> first.nuanceTip
            mentions(second.nuanceTip, first.word) -> second.nuanceTip
            else -> null
        }
        val firstExample = first.example.lineSequence().firstOrNull { mentions(it, first.word) }
        val secondExample = second.example.lineSequence().firstOrNull { mentions(it, second.word) }
        val requested = buildMap {
            if (usageContrast == null) put("Difference", "Explain the main difference in everyday use.")
            if (firstExample == null) put("Example 1", "Write a natural sentence using ${quoted(first.word)}.")
            if (secondExample == null) put("Example 2", "Write a natural sentence using ${quoted(second.word)}.")
        }
        val generated = if (requested.isEmpty()) emptyMap() else {
            val lines = requested.keys.joinToString(" \"\\n\" ") { "\"$it: \" sentence" }
            model.generate(
                system = "You are a dictionary tutor. Use the given meanings and write one short sentence per requested line.",
                request = """
                    Word 1: ${quoted(first.word)} (${first.partOfSpeech}), ${quoted(first.definition)}
                    Word 2: ${quoted(second.word)} (${second.partOfSpeech}), ${quoted(second.definition)}
                    Usage notes: ${quoted(usageNotes)}
                    ${requested.entries.joinToString("\n") { "${it.key}: ${it.value}" }}
                """.trimIndent(),
                grammar = """
                    root ::= $lines
                    sentence ::= [^.!?\r\n]{4,115} [.!?]
                """.trimIndent()
            ).lineSequence().associate { it.substringBefore(": ") to it.substringAfter(": ", "") }
        }
        val explanation = buildList {
            add(usageContrast ?: generated["Difference"].orEmpty())
            val exampleOne = firstExample ?: generated["Example 1"]?.takeIf { mentions(it, first.word) }
            val exampleTwo = secondExample ?: generated["Example 2"]?.takeIf { mentions(it, second.word) }
            if (exampleOne != null) add("${first.word} example · $exampleOne")
            if (exampleTwo != null) add("${second.word} example · $exampleTwo")
        }.joinToString("\n\n")
        return AiAnswer(explanation, listOf(first, second))
    }

    private fun mentions(text: String, word: String): Boolean {
        val term = tokens(word)
        return term.isNotEmpty() && term in tokens(text).windowed(term.size)
    }

    private suspend fun find(word: String): List<WordEntry> = withContext(Dispatchers.IO) {
        dictionary.definitions(word.trim()).ifEmpty {
            throw IllegalArgumentException("There is no offline dictionary entry for “" + word.trim() + "”.")
        }
    }

    private fun quoted(value: String): String = JSONObject.quote(
        value.replace("<|", "< |").replace("|>", "| >").replace(0.toChar(), ' ')
    )

    private fun score(entry: WordEntry, clues: Set<String>): Int {
        val definition = tokens(entry.definition).map(::stem).toSet()
        val examples = tokens(entry.example).map(::stem).toSet()
        val synonyms = entry.synonyms.flatMap(::tokens).map(::stem).toSet()
        return clues.fold(0) { total, clue ->
            total + when (clue) {
                in definition -> 3
                in examples, in synonyms -> 2
                else -> 0
            }
        }
    }

    private fun tokens(text: String): List<String> = wordPattern.findAll(text.lowercase())
        .map { it.value }
        .toList()

    private fun stem(word: String): String = when {
        word.length > 4 && word.endsWith("ies") -> word.dropLast(3) + "y"
        word.length > 5 && word.endsWith("ing") -> word.dropLast(3)
        word.length > 4 && word.endsWith("ed") -> word.dropLast(2)
        word.length > 4 && word.endsWith("es") && word.dropLast(2).endsWith("ch") -> word.dropLast(2)
        word.length > 3 && word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
        else -> word
    }

    private companion object {
        val wordPattern = Regex("[\\p{L}\\p{N}]+")
        val commonWords = setOf(
            "a", "an", "and", "are", "as", "at", "be", "been", "being", "but", "by", "can", "could",
            "did", "do", "does", "for", "from", "go", "got", "had", "has", "have", "he", "her", "his", "i", "in",
            "is", "it", "its", "me", "my", "of", "on", "or", "our", "she", "so", "than", "that",
            "the", "their", "them", "there", "these", "they", "this", "those", "to", "up", "us",
            "was", "we", "went", "were", "what", "when", "where", "which", "who", "will", "with", "would",
            "you", "your"
        )
    }
}
