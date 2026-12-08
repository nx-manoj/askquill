package com.askquill.app.data

internal class WordContext(private val dictionary: WordNetDictionary) {
    fun includesWord(word: String, sentence: String): Boolean {
        val term = tokens(word).map(::stem)
        if (term.isEmpty()) return false
        val phrases = tokens(sentence).windowed(term.size)
        return phrases.any { phrase -> phrase.map(::stem) == term } ||
            phrases.any { phrase -> dictionary.isException(phrase.joinToString(" "), word) }
    }

    fun possibleMeanings(entries: List<WordEntry>, word: String, sentence: String): List<WordEntry> {
        val words = tokens(sentence)
        val target = tokens(word).map(::stem)
        if (target.isEmpty()) return entries.take(3)
        val position = words.map(::stem).windowed(target.size).indexOf(target)
        val previous = words.getOrNull(position - 1)
        val preferred = when (previous) {
            in determiners -> "noun"
            "can", "could", "may", "might", "must", "should", "will", "would" -> "verb"
            else -> null
        }
        return entries.sortedBy { if (it.partOfSpeech == preferred) 0 else 1 }
            .distinctBy { it.partOfSpeech to it.definition }
            .take(3)
    }

    fun bestMeaning(entries: List<WordEntry>, word: String, sentence: String): WordEntry? {
        if (entries.size < 2) return entries.firstOrNull()
        val words = tokens(sentence)
        // An attested phrase is stronger evidence than an isolated overlapping word.
        if (words.size >= 4) {
            entries.singleOrNull { e -> e.example.lineSequence().any { tokens(it) == words } }
                ?.let { return it }
        }
        val ignored = (entries.map { it.word } + word).flatMap(::tokens).map(::stem).toSet()
        val clues = words.filterNot { it in commonWords }.map(::stem).toSet() - ignored
        if (clues.isEmpty()) return null
        val index = words.indexOfFirst { stem(it) in ignored }
        val previous = words.getOrNull(index - 1)
        val likelyNoun = previous in determiners ||
            (words.getOrNull(index - 2) in determiners && previous !in commonWords)
        // Expand nearby terms through their most frequent sense. Keep database work bounded.
        val expansion = words.distinct().filter { it.length > 3 && it !in commonWords &&
            stem(it) !in ignored && stem(it) !in weakClues
        }.take(6).flatMap { token ->
            val neighbour = dictionary.definitions(token).firstOrNull()
            if (neighbour == null) emptyList() else tokens(neighbour.definition)
        }.filter { it.length >= 4 && it !in commonWords }.map(::stem).toSet() - weakClues - ignored
        val compounds = words.windowed(2).filter { pair ->
            word.lowercase() in pair && pair.none { it in commonWords }
        }.take(2).flatMap { pair -> dictionary.definitions(pair.joinToString(" ")).take(1) }
        val phraseTerms = compounds.flatMap { tokens(it.definition) }
            .filter { it.length >= 4 && it !in commonWords }.map(::stem).toSet() - weakClues - ignored
        val active = topics.filter { topic -> clues.any { it in topic } }
        val ranked = entries.mapIndexed { position, entry ->
            val definition = tokens(entry.definition).map(::stem).toSet() - ignored
            val examples = tokens(entry.example).map(::stem).toSet()
            val synonyms = entry.synonyms.flatMap(::tokens).map(::stem).toSet() - ignored
            val direct = clues.fold(0) { total, clue ->
                total + when {
                    clue in weakClues -> 0
                    clue in definition -> 5
                    clue.startsWith("un") && clue.length >= 6 && clue.drop(2) in definition -> 3
                    clue in examples || clue in synonyms -> 2
                    else -> 0
                }
            }
            val related = active.fold(0) { total, topic ->
                val hits = topic.count { it in definition || it in synonyms }
                total + if (hits == 0) 0 else 3 + hits.coerceAtMost(3)
            }
            val terms = definition + synonyms
            val support = terms.count { it in expansion }.coerceAtMost(3) * 2
            val phrase = terms.count { it in phraseTerms }.coerceAtMost(3) * 3
            val proper = biographical.containsMatchIn(entry.definition)
            val penalty = when {
                proper && word.firstOrNull()?.isLowerCase() == true -> 12
                likelyNoun && entry.partOfSpeech != "noun" -> 8
                else -> 0
            }
            val prior = if (position == 0 && direct + related + phrase + support >= 4) 2 else 0
            entry to (direct + related + support + phrase + prior - penalty)
        }.sortedByDescending { it.second }
        val (entry, score) = ranked.first()
        return entry.takeIf { score >= 4 && score - ranked[1].second >= 2 }
    }

    fun clueFor(entry: WordEntry, sentence: String): String? {
        val terms = tokens(entry.definition + " " + entry.synonyms.joinToString(" ")).map(::stem).toSet() - tokens(entry.word).map(::stem).toSet()
        val ignored = tokens(entry.word).map(::stem)
        val clues = tokens(sentence).filter { it !in commonWords && stem(it) !in ignored && stem(it) !in weakClues }
        return clues.firstOrNull { stem(it) in terms }
            ?: clues.firstOrNull { clue -> topics.any { stem(clue) in it && it.any(terms::contains) } }
    }

    private fun stem(word: String): String = when {
        word.length > 4 && word.endsWith("ies") -> word.dropLast(3) + "y"
        word.length > 5 && word.endsWith("ing") -> word.dropLast(3)
        word.length > 4 && word.endsWith("ed") -> word.dropLast(2)
        word.length > 4 && word.endsWith("es") && word.dropLast(2).endsWith("ch") -> word.dropLast(2)
        word.length > 3 && word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
        else -> word
    }

    // Shared topic vocabulary links sentence clues to WordNet glosses across headwords.
    private val topics by lazy {
        domains.map { line -> line.split(" ").map(::stem).toSet() }
    }

    companion object {
        private val biographical = Regex("""\b(?:born in |\d{4}-\d{4})""")
        private val determiners = setOf("the", "a", "an", "my", "his", "your", "our", "their", "this", "that", "no")
        private val weakClues = setOf("front", "back", "one", "other", "first", "last", "small", "large", "new", "old", "made", "make", "used", "use", "like", "thing", "part", "place", "time", "put")
        private val domains = listOf(
            "financial money loan mortgage deposit credit cash lending account savings salary debt withdraw payment finance",
            "river stream shore flood waterside creek lake slope land waterway",
            "lock unlock door padlock latch bolt locksmith",
            "computer electronic cursor click keyboard screen button software monitor pointer laptop input digital desktop",
            "data disk record save document folder storage database download upload",
            "dog canine puppy growl woof kennel hound barking",
            "tree oak pine woody stem forest branch timber shrub maple wood",
            "nocturnal mammal cave dusk night wing flying flew",
            "marine ocean arctic ice flipper sea swimming swam mammal aquatic",
            "bird feather wing wading marsh beak nest flight plumage",
            "rodent rat cheese gnaw trap tail pantry pest",
            "aircraft airplane airport runway pilot jet passenger landing flight aviation",
            "electric lamp switch bulb illumination bedroom fixture lighting electricity",
            "traffic driver signal warning road intersection stop pedestrian crossing",
            "boxing boxer wrestling fight rope arena referee punch",
            "sport contest tournament tennis soccer game team win won competition player score",
            "baseball hitting ball pitch batter swing swung softball",
            "fire flame ignite candle burn lighter spark fuel",
            "season growth flower bloom winter summer autumn weather garden",
            "jewelry finger diamond gold gem engagement wedding precious",
            "music musical piano note melody guitar chord pitch band song musician",
            "timepiece clock wrist noon hour minute dial timekeeping",
            "sea water ocean beach tide surf coast wind crest",
            "greeting gesture hand greet farewell friendly signal goodbye",
            "air breeze cool ventilation ceiling blade rotate current",
            "admirer devotee enthusiast singer celebrity supporter audience devoted",
            "fruit strawberry toast preserve sugar jelly bread berry breakfast",
            "weigh weight pound kilogram gram measurement mass measuring",
            "association society membership join chess organization group member",
            "finger toe thumb manicure polish cuticle fingernail",
            "mail post message envelope address stamp correspondence written send",
            "transparent brittle material window pane silica solid",
            "container drinking drink liquid fill empty cup beverage juice",
            "calendar day month year today birthday schedule deadline",
            "waterproof leak leaking tight closure gasket rubber fastener",
            "disaster difficulty trouble predicament problem dilemma situation",
            "stone mineral hard boulder pebble cliff mountain"
        )
        private val wordPattern = Regex("[\\p{L}\\p{N}]+")

        fun tokens(text: String): List<String> = wordPattern.findAll(text.lowercase())
            .map { it.value }
            .toList()

        private val commonWords = setOf(
            "a", "an", "and", "are", "as", "at", "be", "been", "being", "but", "by", "can", "could",
            "did", "do", "does", "for", "from", "go", "got", "had", "has", "have", "he", "her", "his", "i", "in",
            "is", "it", "its", "me", "my", "of", "on", "or", "our", "she", "so", "than", "that",
            "the", "their", "them", "there", "these", "they", "this", "those", "to", "up", "us",
            "was", "we", "went", "were", "what", "when", "where", "which", "who", "will", "with", "would",
            "you", "your"
        )
    }
}
