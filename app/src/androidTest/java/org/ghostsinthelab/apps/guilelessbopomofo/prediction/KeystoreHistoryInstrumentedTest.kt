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

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * What the real Android Keystore makes of a kept history that was altered, is of a format it
 * does not know, or whose key is gone: it can never be read, and [EnglishPrediction] erases
 * it. A failure that may pass, though, leaves it as it is. Uses its own key alias and
 * directory, so the user's own history on a dev device is never touched.
 */
@RunWith(AndroidJUnit4::class)
class KeystoreHistoryInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory = File(context.cacheDir, "keystore-history-test")
    private val file = File(directory, "history.bin")
    private val cipher = KeystoreHistoryCipher(TEST_ALIAS)
    private val store = WordHistoryStore(file, cipher)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private val errors = CopyOnWriteArrayList<String>()

    /** The real cipher, but its next read fails with [failure] once, as a busy Keystore might. */
    private class FailingOnceCipher(private val cipher: HistoryCipher, failure: Exception) : HistoryCipher by cipher {
        @Volatile private var failure: Exception? = failure
        val reads = AtomicInteger()

        override fun decrypt(sealed: ByteArray): ByteArray {
            reads.incrementAndGet()
            failure?.let { failure = null; throw it }
            return cipher.decrypt(sealed)
        }
    }

    @Before
    fun setUp() {
        assertNotEquals(KeystoreHistoryCipher.DEFAULT_ALIAS, TEST_ALIAS)
        directory.mkdirs()
        store.erase()
    }

    @After
    fun tearDown() {
        scope.cancel()
        store.erase()
        directory.delete()
    }

    private fun newPrediction(store: WordHistoryStore) = EnglishPrediction(
        scope,
        openWordList = { context.assets.open(ScowlWordPredictor.ASSET_PATH) },
        openBigramList = { context.assets.open(BigramPredictor.ASSET_PATH) },
        openHistoryStore = { store },
        historyLock = lock,
        historySaveDelayMillis = 1,
        reportError = { message, _ -> errors += message },
    )

    private suspend fun <T> onMain(block: () -> T): T = withContext(Dispatchers.Main) { block() }

    // Every store operation asked for so far has had its turn: they take the lock in order.
    private suspend fun settle() = withContext(Dispatchers.Main) { lock.withLock {} }

    private suspend fun waitUntil(condition: suspend () -> Boolean) {
        // the caller's line in the stack trace, rather than a bare timeout from a timer
        val waitedFrom = AssertionError("timed out")
        if (withTimeoutOrNull(TIMEOUT_MILLIS) { while (!condition()) delay(POLL_MILLIS) } == null) throw waitedFrom
    }

    private fun keyExists(): Boolean =
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.containsAlias(TEST_ALIAS)

    private fun keep(vararg words: String) =
        store.write(WordHistory().apply { words.forEach { record("go", it) } }.encode())

    /** Alters what is kept on disk, past the version byte and the IV, inside the ciphertext. */
    private fun alterKept(at: (sealed: ByteArray) -> Int) {
        val sealed = file.readBytes()
        val index = at(sealed)
        sealed[index] = (sealed[index].toInt() xor 1).toByte()
        file.writeBytes(sealed)
    }

    private fun ciphertextStart(sealed: ByteArray) = HEADER_SIZE + 1 + sealed[HEADER_SIZE]

    private fun assertUnreadable(block: () -> Unit) {
        try {
            block()
            throw AssertionError("expected an UnreadableHistoryException")
        } catch (_: UnreadableHistoryException) {
        }
    }

    @Test
    fun aRoundTrip_givesBackWhatWasKept() {
        keep("ahead", "home")
        assertEquals(
            listOf(WordHistory.Entry("go", "ahead", 1), WordHistory.Entry("go", "home", 1)),
            store.read(),
        )
        assertTrue(keyExists())
    }

    @Test
    fun anAlteredCiphertextByte_canNeverBeRead() {
        keep("ahead")
        alterKept { ciphertextStart(it) }
        assertUnreadable { store.read() }
    }

    @Test
    fun anAlteredTag_canNeverBeRead() {
        keep("ahead")
        alterKept { it.size - 1 }
        assertUnreadable { store.read() }
    }

    @Test
    fun anUnknownVersion_canNeverBeRead() {
        keep("ahead")
        file.writeBytes(file.readBytes().also { it[0] = UNKNOWN_VERSION })
        assertUnreadable { store.read() }
    }

    @Test
    fun aMalformedIvLength_orACutOffFile_canNeverBeRead() {
        keep("ahead")
        val sealed = file.readBytes()
        file.writeBytes(sealed.copyOf().also { it[HEADER_SIZE] = 0 })
        assertUnreadable { store.read() }
        file.writeBytes(sealed.copyOf(HEADER_SIZE))
        assertUnreadable { store.read() }
    }

    @Test
    fun theKeyDeletedFromTheKeystore_leavesTheFileUnreadable() {
        keep("ahead")
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(TEST_ALIAS)
        assertTrue(file.exists())
        assertUnreadable { store.read() }
    }

    @Test
    fun aFileSealedByAnEarlierKey_canNeverBeRead() {
        keep("ahead")
        val sealedEarlier = file.readBytes()
        cipher.destroyKey()
        // a new key, made by the next seal
        keep("home")
        file.writeBytes(sealedEarlier)
        assertUnreadable { store.read() }
    }

    @Test
    fun anAlteredHistory_isErasedByPrediction_andLearningStartsAfresh() = runBlocking {
        keep("ahead")
        alterKept { ciphertextStart(it) }
        val prediction = newPrediction(store)
        onMain {
            prediction.isEnabled = true
            prediction.isLearningEnabled = true
        }
        waitUntil { !file.exists() && !keyExists() }
        assertEquals(listOf("The word history cannot be read, erasing it"), errors.toList())

        waitUntil { onMain { prediction.suggest("go", "h").isNotEmpty() } }
        onMain {
            prediction.learn("go", "home")
            prediction.isEnabled = false
        }
        waitUntil { file.exists() }
        settle()
        assertEquals(listOf(WordHistory.Entry("go", "home", 1)), store.read())
    }

    @Test
    fun aHistoryWhoseKeyIsGone_isErasedByPrediction() = runBlocking {
        keep("ahead")
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(TEST_ALIAS)
        val prediction = newPrediction(store)
        onMain {
            prediction.isEnabled = true
            prediction.isLearningEnabled = true
        }
        waitUntil { !file.exists() }
        assertFalse(keyExists())
    }

    @Test
    fun aSecurityFailureThatMayPass_leavesTheHistoryAsItIs() =
        aFailureThatMayPass_leavesTheHistoryAsItIs(GeneralSecurityException("the Keystore is busy"))

    @Test
    fun anIoFailureThatMayPass_leavesTheHistoryAsItIs() =
        aFailureThatMayPass_leavesTheHistoryAsItIs(IOException("the disk is busy"))

    private fun aFailureThatMayPass_leavesTheHistoryAsItIs(failure: Exception) = runBlocking {
        keep("ahead")
        val before = file.readBytes()
        val failingOnce = FailingOnceCipher(cipher, failure)
        val prediction = newPrediction(WordHistoryStore(file, failingOnce))
        onMain {
            prediction.isEnabled = true
            prediction.isLearningEnabled = true
        }
        waitUntil { failingOnce.reads.get() == 1 && onMain { prediction.suggest("go", "h").isNotEmpty() } }
        settle()

        // nothing learned meanwhile may replace it, not even as prediction is switched off
        onMain { prediction.learn("go", "home") }
        delay(SAVE_DUE_MILLIS)
        onMain { prediction.isEnabled = false }
        settle()

        assertArrayEquals(before, file.readBytes())
        assertTrue(keyExists())
        assertEquals(listOf("The word history cannot be read for now"), errors.toList())
        // and it still reads, once the failure has passed
        assertEquals(listOf(WordHistory.Entry("go", "ahead", 1)), WordHistoryStore(file, failingOnce).read())
    }

    private companion object {
        const val TEST_ALIAS = "english_word_history_keystore_test"
        const val HEADER_SIZE = 1
        const val UNKNOWN_VERSION: Byte = 2
        const val TIMEOUT_MILLIS = 10_000L
        const val POLL_MILLIS = 50L
        const val SAVE_DUE_MILLIS = 200L
    }
}
