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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Flushing or resetting the user data when libchewing then cannot open a fresh context: the
 * old one is gone all the same, so whoever listens has to hear of it, and find no context.
 */
@RunWith(AndroidJUnit4::class)
class ChewingReconnectFailureInstrumentedTest {
    private lateinit var data: IsolatedChewingData

    // the context each reconnect listener call found
    private val contextsSeen = mutableListOf<Long>()
    private val listener: () -> Unit = { contextsSeen += ChewingBridge.chewing.context }

    @Before
    fun setUp() {
        data = IsolatedChewingData()
        ChewingBridge.addReconnectListener(listener)
    }

    @After
    fun tearDown() {
        ChewingBridge.removeReconnectListener(listener)
        data.close()
    }

    // libchewing refuses a data path that goes up a directory, even one leading back here
    private fun unopenablePath(): String = "${data.path}/../${data.dir.name}"

    @Test
    fun flushContext_whenTheFreshContextCannotOpen_throws_andStillTellsTheListeners() {
        data.installAndConnect()

        assertThrows(Chewing.ChewingInitException::class.java) { ChewingUtil.flushContext(unopenablePath()) }
        assertEquals(listOf(0L), contextsSeen)
        assertEquals(0L, ChewingBridge.chewing.context)
    }

    @Test
    fun resetUserPhraseData_whenTheDictionariesAreGone_throws_andStillTellsTheListeners() {
        data.installAndConnect()
        // the reset makes libchewing start afresh, which it cannot do without them
        ChewingUtil.listOfDataFiles().forEach { data.file(it).delete() }

        assertThrows(Chewing.ChewingInitException::class.java) { ChewingUtil.resetUserPhraseData(data.path) }
        assertEquals(listOf(0L), contextsSeen)
        assertEquals(0L, ChewingBridge.chewing.context)
    }

    @Test
    fun resetUserPhraseData_whenTheFreshContextCannotOpen_throws_andStillTellsTheListeners() {
        data.installAndConnect()

        assertThrows(Chewing.ChewingInitException::class.java) {
            ChewingUtil.resetUserPhraseData(unopenablePath())
        }
        assertEquals(listOf(0L), contextsSeen)
        assertEquals(0L, ChewingBridge.chewing.context)
    }

    @Test
    fun aFailedReconnect_withoutAContextBefore_tellsNobody() {
        data.install()
        ChewingBridge.chewing.delete()

        assertThrows(Chewing.ChewingInitException::class.java) { ChewingUtil.flushContext(unopenablePath()) }
        assertTrue("nothing changed for the listeners: $contextsSeen", contextsSeen.isEmpty())
        assertEquals(0L, ChewingBridge.chewing.context)
    }

    @Test
    fun aGoodReconnect_tellsTheListenersOfTheFreshContext() {
        data.installAndConnect()

        ChewingUtil.flushContext(data.path)
        assertEquals(1, contextsSeen.size)
        assertTrue(contextsSeen.single() != 0L)
        assertEquals(contextsSeen.single(), ChewingBridge.chewing.context)
    }
}
