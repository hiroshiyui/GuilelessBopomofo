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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.GeneralSecurityException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * The word history as [EnglishPrediction] reads, saves and erases it, with a store whose reads
 * can be held up or made to fail, and a single thread standing in for the main one.
 */
class EnglishPredictionHistoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    /**
     * Flips every bit, with a key made on the first seal like the Keystore's. A read waits for
     * [gate], then throws [failure] once, if there is one.
     */
    private class FakeCipher : HistoryCipher {
        @Volatile var keyExists = false
        @Volatile var gate = CountDownLatch(0)
        @Volatile var failure: GeneralSecurityException? = null
        val destroyCalls = AtomicInteger()
        val reads = AtomicInteger()

        override fun encrypt(plain: ByteArray): ByteArray {
            keyExists = true
            return flip(plain)
        }

        override fun decrypt(sealed: ByteArray): ByteArray {
            reads.incrementAndGet()
            gate.await(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
            failure?.let { failure = null; throw it }
            if (!keyExists) throw UnreadableHistoryException("the key is gone")
            return flip(sealed)
        }

        override fun hasKey() = keyExists

        override fun destroyKey() {
            destroyCalls.incrementAndGet()
            keyExists = false
        }

        companion object {
            fun flip(bytes: ByteArray) = bytes.map { it.toInt().inv().toByte() }.toByteArray()
        }
    }

    private val cipher = FakeCipher()
    private val file: File by lazy { File(folder.root, "history.bin") }
    private val store by lazy { WordHistoryStore(file, cipher) }
    private val lock = Mutex()
    private val main: ExecutorCoroutineDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + main)

    @After
    fun tearDown() {
        scope.cancel()
        main.close()
    }

    private fun newPrediction() = EnglishPrediction(
        scope,
        openWordList = { "chosen\t1\nstored\t1\nwritten\t1\n".byteInputStream() },
        openBigramList = { "".byteInputStream() },
        openHistoryStore = { store },
        historyLock = lock,
        historySaveDelayMillis = 1,
        reportError = { _, _ -> },
    )

    private fun keep(vararg words: String) =
        store.write(WordHistory().apply { words.forEach { record("", it) } }.encode())

    /** The words kept on disk, read past the fake cipher's gate and failures. */
    private fun kept(): Set<String> =
        if (!file.exists()) emptySet()
        else WordHistory.decode(FakeCipher.flip(file.readBytes())).map { it.word }.toSet()

    private suspend fun <T> onMain(block: () -> T): T = withContext(main) { block() }

    // Every store operation asked for so far has had its turn: they take the lock in order.
    private suspend fun settle() = withContext(main) { lock.withLock {} }

    private suspend fun waitUntil(condition: suspend () -> Boolean) {
        val waitedFrom = AssertionError("timed out")
        if (withTimeoutOrNull(TIMEOUT_MILLIS) { while (!condition()) delay(POLL_MILLIS) } == null) throw waitedFrom
    }

    /** Learning on, with the stored history's read held at the gate. */
    private suspend fun startLearningWithTheReadHeld(prediction: EnglishPrediction): CountDownLatch {
        val gate = CountDownLatch(1).also { cipher.gate = it }
        onMain {
            prediction.isLearningEnabled = true
            prediction.isEnabled = true
        }
        // the word list has to be in, only its words are learned
        waitUntil { onMain { prediction.suggest("", "cho").isNotEmpty() } && cipher.reads.get() == 1 }
        return gate
    }

    @Test
    fun turnedOffWhileTheHistoryIsRead_theStoredWordsAreKeptAlongWithTheNewOnes() = runBlocking {
        keep("stored")
        val prediction = newPrediction()
        val gate = startLearningWithTheReadHeld(prediction)
        onMain {
            prediction.learn("", "chosen")
            prediction.isEnabled = false
        }
        gate.countDown()
        waitUntil { kept() == setOf("stored", "chosen") }
    }

    @Test
    fun aSaveDueWhileTheHistoryIsRead_waitsForIt() = runBlocking {
        keep("stored")
        val prediction = newPrediction()
        val gate = startLearningWithTheReadHeld(prediction)
        onMain { prediction.learn("", "chosen") }
        // well past the save's delay
        delay(SAVE_DUE_MILLIS)
        gate.countDown()
        waitUntil { kept() == setOf("stored", "chosen") }
    }

    @Test
    fun aHistoryThatCannotBeReadForNow_isLeftAsItIs_andNothingIsLearned() = runBlocking {
        keep("stored")
        val before = file.readBytes()
        val prediction = newPrediction()
        cipher.failure = GeneralSecurityException("the Keystore is busy")
        val gate = startLearningWithTheReadHeld(prediction)
        gate.countDown()
        settle()
        onMain { prediction.learn("", "chosen") }
        delay(SAVE_DUE_MILLIS)
        onMain { prediction.isEnabled = false }
        settle()
        assertArrayEquals(before, file.readBytes())
        assertEquals(0, cipher.destroyCalls.get())
    }

    @Test
    fun aHistoryThatCanNeverBeRead_isErased() = runBlocking {
        keep("stored")
        val prediction = newPrediction()
        cipher.failure = UnreadableHistoryException("altered")
        startLearningWithTheReadHeld(prediction).countDown()
        waitUntil { !file.exists() && !cipher.keyExists }
        // and learning starts afresh
        onMain { prediction.learn("", "chosen") }
        waitUntil { kept() == setOf("chosen") }
    }

    @Test
    fun aHistoryThatCanNeverBeRead_isErasedBeforeAnythingQueuedAfterTheRead() = runBlocking {
        keep("stored")
        val prediction = newPrediction()
        cipher.failure = UnreadableHistoryException("altered")
        val gate = startLearningWithTheReadHeld(prediction)
        // someone else sharing the store, the settings say, writes while the read is under way
        withContext(main) {
            scope.launch { lock.withLock { withContext(Dispatchers.IO) { keep("written") } } }
        }
        gate.countDown()
        waitUntil { cipher.destroyCalls.get() == 1 }
        settle()
        assertEquals(setOf("written"), kept())
    }

    @Test
    fun learningOff_withNothingKept_erasesNothing() = runBlocking {
        val prediction = newPrediction()
        onMain { prediction.isLearningEnabled = false }
        settle()
        assertEquals(0, cipher.destroyCalls.get())
    }

    @Test
    fun learningOff_erasesWhatIsKept() = runBlocking {
        keep("stored")
        val prediction = newPrediction()
        onMain { prediction.isLearningEnabled = false }
        settle()
        assertFalse(file.exists())
        assertEquals(1, cipher.destroyCalls.get())
    }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
        const val POLL_MILLIS = 10L
        const val SAVE_DUE_MILLIS = 100L
    }
}
