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

package org.ghostsinthelab.apps.guilelessbopomofo

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A device the native library cannot be loaded on: [Chewing] is still made, says so, and
 * never calls into a library that is not there. Each test has a [Chewing] of its own, so
 * [ChewingBridge.chewing] is left alone.
 */
@RunWith(AndroidJUnit4::class)
class ChewingLibraryLoadFailureInstrumentedTest {
    private val loadFailure = UnsatisfiedLinkError("no libchewing_android_jni here")

    // constructing it must not throw, or ChewingBridge would fail to initialise
    private fun chewingWithoutTheLibrary(): Chewing = Chewing(loadLibrary = { throw loadFailure })

    @Test
    fun construction_doesNotThrow_andSaysTheLibraryIsMissing() {
        val chewing = chewingWithoutTheLibrary()
        assertFalse(chewing.isLibraryLoaded)
        assertEquals(0L, chewing.context)
    }

    @Test
    fun connect_throwsAnInitException_causedByTheLoadFailure() {
        val chewing = chewingWithoutTheLibrary()
        val exception = assertThrows(Chewing.ChewingInitException::class.java) {
            chewing.connect("/nonexistent")
        }
        assertSame(loadFailure, exception.cause)
        assertEquals(0L, chewing.context)
    }

    @Test
    fun version_isEmpty() {
        assertEquals("", chewingWithoutTheLibrary().version())
    }

    @Test
    fun convKBStr2Num_isTheDefaultKeyboard() {
        assertEquals(0, chewingWithoutTheLibrary().convKBStr2Num("KB_HSU"))
    }

    @Test
    fun delete_doesNothing() {
        val chewing = chewingWithoutTheLibrary()
        chewing.delete()
        chewing.delete()
        assertEquals(0L, chewing.context)
    }

    @Test
    fun theLoadedLibrary_isReportedAsLoaded() {
        val chewing = Chewing(loadLibrary = {})
        assertTrue(chewing.isLibraryLoaded)
    }
}
