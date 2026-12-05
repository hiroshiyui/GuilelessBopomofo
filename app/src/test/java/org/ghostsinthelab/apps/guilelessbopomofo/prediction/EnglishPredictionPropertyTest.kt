/*
 * Guileless Bopomofo
 * Copyright (C) 2026.  YOU, Hui-Hong <hiroshi@miyabi-hiroshi.com>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.ghostsinthelab.apps.guilelessbopomofo.prediction

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Locale
import java.util.Random
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * Whatever mix of learned words, bigram followers and word list completions [EnglishPrediction]
 * is given, the strip keys its buttons by word: each word has to come at most once, none of
 * them empty, and no more than [EnglishPrediction.MAX_SUGGESTIONS] of them. The cases are drawn
 * from a seeded random, so a failure is the same on every run.
 */
class EnglishPredictionPropertyTest {
    @get:Rule
    val folder = TemporaryFolder()

    // Keeps the bytes as they are: the cipher is not what is tested here.
    private class PlainCipher : HistoryCipher {
        override fun encrypt(plain: ByteArray) = plain.copyOf()
        override fun decrypt(sealed: ByteArray) = sealed.copyOf()
        override fun hasKey() = true
        override fun destroyKey() {}
    }

    private val main: ExecutorCoroutineDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + main)
    private val lock = Mutex()
    private val errors = CopyOnWriteArrayList<String>()

    @After
    fun tearDown() {
        scope.cancel()
        main.close()
        // nothing in a draw is malformed: no list or history should have failed to be read
        assertEquals(emptyList<String>(), errors.toList())
    }

    /** One draw: the three sources, each a plain list of lines or entries. */
    private class Sources(
        val wordList: List<Pair<String, Int>>,
        val bigrams: Map<String, List<String>>,
        val learned: List<WordHistory.Entry>,
    )

    private fun predictionOf(sources: Sources, nextWord: Boolean, name: String): EnglishPrediction {
        val store = WordHistoryStore(File(folder.root, "$name.bin"), PlainCipher())
        if (sources.learned.isNotEmpty()) {
            store.write(sources.learned.joinToString("") { "${it.previous}\t${it.word}\t${it.count}\n" }.toByteArray())
        }
        // a sentinel in each list tells when it has been read
        val wordList = (sources.wordList + (SENTINEL to 1)).joinToString("\n") { "${it.first}\t${it.second}" }
        val bigrams = (sources.bigrams + (SENTINEL to listOf(SENTINEL_FOLLOWER)))
            .entries.joinToString("\n") { "${it.key}\t${it.value.joinToString(" ")}" }
        return EnglishPrediction(
            scope,
            openWordList = { wordList.byteInputStream() },
            openBigramList = { bigrams.byteInputStream() },
            openHistoryStore = { store },
            historyLock = lock,
            reportError = { message, exception -> errors += "$message: $exception" },
        ).also { prediction ->
            runBlocking {
                onMain {
                    prediction.isNextWordEnabled = nextWord
                    prediction.isLearningEnabled = true
                    prediction.isEnabled = true
                }
                waitUntil {
                    onMain {
                        prediction.suggest("", SENTINEL.dropLast(1)).isNotEmpty() &&
                                (!nextWord || prediction.suggest(SENTINEL, "").isNotEmpty())
                    }
                }
                // the history's read holds the lock, and is merged in before letting go of it
                onMain { lock.withLock {} }
            }
        }
    }

    private suspend fun <T> onMain(block: suspend () -> T): T = withContext(main) { block() }

    private suspend fun waitUntil(condition: suspend () -> Boolean) {
        val waitedFrom = AssertionError("timed out")
        if (withTimeoutOrNull(TIMEOUT_MILLIS) { while (!condition()) delay(POLL_MILLIS) } == null) throw waitedFrom
    }

    private fun assertWellFormed(suggestions: List<String>, case: String) {
        assertEquals("duplicates for $case: $suggestions", suggestions.distinct(), suggestions)
        assertTrue("an empty word for $case: $suggestions", suggestions.none { it.isEmpty() })
        assertTrue("too many for $case: $suggestions", suggestions.size <= EnglishPrediction.MAX_SUGGESTIONS)
    }

    // The same few stems in every case, written each way the lists and the user might: lower
    // case, Capitalized and in capitals, so that the sources overlap a lot.
    private fun Random.word(): String {
        val stem = STEMS[nextInt(STEMS.size)]
        return when (nextInt(SPELLINGS)) {
            0 -> stem.replaceFirstChar { it.uppercaseChar() }
            1 -> stem.uppercase(Locale.ROOT)
            else -> stem
        }
    }

    private fun Random.words(max: Int): List<String> = List(nextInt(max + 1)) { word() }

    private fun Random.sources(): Sources = Sources(
        wordList = words(MAX_LIST_WORDS).map { it to nextInt(MAX_LEVEL) + 1 },
        bigrams = words(MAX_BIGRAM_KEYS).associate { it.lowercase(Locale.ROOT) to (words(MAX_FOLLOWERS) + word()) },
        learned = List(nextInt(MAX_LEARNED + 1)) {
            val previous = if (nextBoolean()) "" else word().lowercase(Locale.ROOT)
            WordHistory.Entry(previous, word(), nextInt(MAX_COUNT) + 1)
        },
    )

    // Typed so far: nothing yet, or the start of a stem in each case.
    private fun Random.prefixes(): List<String> {
        val start = STEMS[nextInt(STEMS.size)].let { it.take(nextInt(it.length) + 1) }
        return listOf(
            "",
            start,
            start.replaceFirstChar { it.uppercaseChar() },
            start.uppercase(Locale.ROOT),
            // two letters at least, or `T` reads as Capitalized rather than in capitals
            STEMS[nextInt(STEMS.size)].take(2).uppercase(Locale.ROOT),
        )
    }

    @Test
    fun randomMixes_neverOfferAWordTwice_norAnEmptyOne_norTooMany() = runBlocking {
        val random = Random(SEED)
        repeat(CASES) { index ->
            val sources = random.sources()
            listOf(true, false).forEach { nextWord ->
                val prediction = predictionOf(sources, nextWord, "case-$index-$nextWord")
                val previousWords = listOf("", random.word(), random.word().lowercase(Locale.ROOT)) +
                        sources.bigrams.keys.take(1) + sources.learned.map { it.previous }.take(1)
                previousWords.forEach { previous ->
                    random.prefixes().forEach { prefix ->
                        val suggestions = onMain { prediction.suggest(previous, prefix) }
                        assertWellFormed(suggestions, "case $index, next word $nextWord, '$previous' '$prefix'")
                    }
                }
                onMain { prediction.isEnabled = false }
            }
        }
    }

    @Test
    fun aLearnedFollowerAlsoInTheBigramList_isOfferedOnce() = runBlocking {
        // the crash fixed in bd9b0d65: "the" learned after "all", and the list has it too
        val sources = Sources(
            wordList = listOf("all" to 1, "the" to 1, "of" to 1, "time" to 1),
            bigrams = mapOf("all" to listOf("the", "of", "time")),
            learned = listOf(WordHistory.Entry("all", "the", 1)),
        )
        val prediction = predictionOf(sources, nextWord = true, name = "regression")
        assertEquals(listOf("the", "of", "time"), onMain { prediction.suggest("all", "") })
        listOf("t", "T", "TH").forEach { prefix ->
            assertWellFormed(onMain { prediction.suggest("all", prefix) }, "'all' '$prefix'")
        }
    }

    @Test
    fun manyMatches_areCutAtTheLimit() = runBlocking {
        val many = List(EnglishPrediction.MAX_SUGGESTIONS * 2) { "the" + ('a' + it / 26) + ('a' + it % 26) }
        val sources = Sources(
            wordList = many.map { it to 1 },
            bigrams = mapOf("all" to many),
            learned = many.map { WordHistory.Entry("all", it, 1) },
        )
        val prediction = predictionOf(sources, nextWord = true, name = "many")
        listOf("", "t", "Th", "THE").forEach { prefix ->
            val suggestions = onMain { prediction.suggest("all", prefix) }
            assertEquals("'$prefix'", EnglishPrediction.MAX_SUGGESTIONS, suggestions.size)
            assertWellFormed(suggestions, "'all' '$prefix'")
        }
    }

    private companion object {
        const val SEED = 20261205L
        const val CASES = 150
        const val TIMEOUT_MILLIS = 5_000L
        const val POLL_MILLIS = 2L

        const val SENTINEL = "zzsentinel"
        const val SENTINEL_FOLLOWER = "zzfollower"

        const val SPELLINGS = 4
        const val MAX_LIST_WORDS = 30
        const val MAX_LEVEL = 80
        const val MAX_BIGRAM_KEYS = 8
        const val MAX_FOLLOWERS = 12
        const val MAX_LEARNED = 25
        const val MAX_COUNT = 5

        val STEMS = listOf(
            "the", "then", "there", "they", "theirs", "them", "time", "to", "too",
            "all", "also", "us", "use", "user", "i", "it", "its", "it's", "of", "off", "office",
        )
    }
}
