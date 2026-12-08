package com.askquill.app

import android.app.Instrumentation
import android.os.Bundle
import android.os.SystemClock
import com.askquill.app.ai.*
import com.askquill.app.data.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File

class PhaseOne : Instrumentation() {
    private var phaseTwo = false
    private var refreshComparisons = false
    private var fresh = false
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        phaseTwo = arguments?.getString("phase") == "2"
        refreshComparisons = phaseTwo && arguments?.getString("refresh") == "compare"
        fresh = arguments?.getString("suite") == "fresh"
        start()
    }

    override fun onStart() {
        val dir = if (phaseTwo) File(targetContext.filesDir, "phase2").apply { mkdirs() } else targetContext.filesDir
        val db = WordNetDictionary.get(targetContext)
        if (fresh) {
            runFresh(db)
            finish(-1, Bundle())
            return
        }
        val selector = WordContext(db)
        val ai = DictionaryAi(db, OfflineModel.get(targetContext))
        val cases = File(targetContext.filesDir, "cases.jsonl").readLines().map { JSONObject(it) }
        require(cases.size == 500)
        File(dir, "routing.jsonl").bufferedWriter().use { out ->
            for (c in cases) {
                val w = c.getString("word")
                val q = c.getString("input")
                val entries = db.definitions(w)
                require(entries.isNotEmpty())
                val route = when {
                    c.getString("group") == "compare" -> "compare"
                    !selector.includesWord(entries.first().word, q) -> "absent"
                    else -> selector.bestMeaning(entries, entries.first().word, q)?.definition ?: "abstain"
                }
                out.appendLine(c.put("route", route).toString())
            }
        }
        if (phaseTwo) {
            val extra = File(targetContext.filesDir, "transfer.tsv")
            if (extra.exists()) File(dir, "transfer.tsv").bufferedWriter().use { out ->
                extra.forEachLine { line ->
                    val (word, sentence, expected) = line.split('\t')
                    val entries = db.definitions(word)
                    val selected = selector.bestMeaning(entries, word, sentence)
                    val result = when {
                        selected == null -> "abstain"
                        selected.definition.contains(expected, ignoreCase = true) -> "match"
                        else -> "other"
                    }
                    out.appendLine("$line\t$result\t${selected?.definition.orEmpty()}")
                }
            }
        }
        val results = File(dir, "answers.jsonl")
        if (refreshComparisons) {
            val saved = results.readLines().map { JSONObject(it) }
            require(saved.size == 500 && saved.map { it.getInt("id") } == cases.map { it.getInt("id") })
            val backup = File(dir, "before-comparison-review.jsonl")
            results.copyTo(backup)
            val retained = saved.filter { it.getString("group") != "compare" }
            require(retained.size == 450)
            val tmp = File(dir, "retained.tmp")
            tmp.bufferedWriter().use { out -> retained.forEach { out.appendLine(it.toString()) } }
            check(tmp.renameTo(results))
        }
        val done = if (results.exists()) results.readLines().map { JSONObject(it).getInt("id") }.toSet() else emptySet()
        for (c in cases) {
            if (c.getInt("id") in done) continue
            val w = c.getString("word")
            val q = c.getString("input")
            val start = SystemClock.elapsedRealtime()
            try {
                val answer = runBlocking {
                    if (c.getString("group") == "compare") ai.compare(w, q) else ai.explain(w, q)
                }
                c.put("answer", answer.explanation)
                c.put("sources", org.json.JSONArray(answer.sources.map { it.definition }))
            } catch (e: Exception) {
                c.put("error", e.toString())
            }
            c.put("ms", SystemClock.elapsedRealtime() - start)
            results.appendText(c.toString() + "\n")
        }
        finish(-1, Bundle())
    }

    private fun runFresh(db: WordNetDictionary) {
        val dir = targetContext.filesDir
        val ai = DictionaryAi(db, OfflineModel.get(targetContext))
        File(dir, "fresh-device-results.jsonl").bufferedWriter().use { out ->
            File(dir, "fresh-device-input.txt").forEachLine { line ->
                if (line.isBlank()) return@forEachLine
                val (word, sentence, part, meaning) = line.split('|')
                val row = JSONObject().put("word", word).put("sentence", sentence)
                    .put("expectedPart", part).put("expectedMeaning", meaning)
                val start = SystemClock.elapsedRealtime()
                try {
                    val answer = runBlocking { ai.explain(word, sentence) }
                    val source = answer.sources.singleOrNull().takeUnless { answer.showsPossibleMeanings }
                    row.put("answer", answer.explanation)
                    row.put("source", source?.definition.orEmpty())
                    row.put("part", source?.partOfSpeech.orEmpty())
                    if (answer.showsPossibleMeanings) {
                        row.put("options", org.json.JSONArray(answer.sources.map { it.definition }))
                    }
                    row.put("dictionaryWording",
                        source != null && answer.explanation.endsWith(" — " + source.definition.trimEnd('.') + "."))
                } catch (error: Exception) {
                    row.put("error", error.toString())
                }
                out.appendLine(row.put("ms", SystemClock.elapsedRealtime() - start).toString())
                out.flush()
            }
        }
    }
}
