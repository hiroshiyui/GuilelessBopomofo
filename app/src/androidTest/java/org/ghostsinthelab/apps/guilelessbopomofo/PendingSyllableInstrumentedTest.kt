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

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.ghostsinthelab.apps.guilelessbopomofo.buffers.PreEditBuffer
import org.ghostsinthelab.apps.guilelessbopomofo.enums.Layout
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeDispatcher
import org.ghostsinthelab.apps.guilelessbopomofo.keys.physical.PhysicalKeyboard
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.ImeUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * While a syllable is being spelled, libchewing takes no cursor key and no symbol key: what
 * asks for either has to put the unfinished syllable away first.
 */
@RunWith(AndroidJUnit4::class)
class PendingSyllableInstrumentedTest {
    private lateinit var data: IsolatedChewingData
    private val chewing get() = ChewingBridge.chewing
    private val uiState = ImeUiState()
    private val ime = ImeDispatcher {}
    private val preEditBuffer = PreEditBuffer(uiState, ime)

    @Before
    fun setUp() {
        data = IsolatedChewingData()
        data.installAndConnect()
        chewing.setChiEngMode(ChiEngMode.CHINESE.mode)
        chewing.setMaxChiSymbolLen(10)
        chewing.setCandPerPage(10)
        chewing.setPhraseChoiceRearward(0)
    }

    @After
    fun tearDown() = data.close()

    @Test
    fun touchingACharacter_movesTheCursorOntoIt() {
        for (index in 0..2) {
            typeThreeCharactersAndHalfASyllable()
            onMain { preEditBuffer.touchedAt(index) }
            assertEquals("libchewing's cursor", index, chewing.cursorCurrent())
            assertEquals("the underlined character", index, uiState.preEditCursorIndex)
            assertTrue("candidates are on offer", ChewingUtil.candidateWindowOpened())
            assertEquals("", chewing.bopomofoStringStatic())
            assertEquals("the characters stay", 3, chewing.bufferLen())
            clear()
        }
    }

    @Test
    fun theSymbolPicker_opensOnTheSymbols() {
        ChewingUtil.openSymbolCandidates()
        val symbols = candidates()
        clear()

        typeThreeCharactersAndHalfASyllable()
        ChewingUtil.openSymbolCandidates()
        assertEquals(symbols, candidates())
    }

    @Test
    fun theCandidatesPanel_noLongerShowsTheSyllable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("pending_syllable_test", Context.MODE_PRIVATE)
        val controller = KeyboardController(uiState, preferences, PhysicalKeyboard(), ime)
        typeThreeCharactersAndHalfASyllable()
        uiState.bopomofoText = chewing.bopomofoStringStatic()

        ChewingUtil.openCandidates(ime)
        onMain { controller.switchToLayout(Layout.CANDIDATES) }
        assertEquals("", uiState.bopomofoText)
    }

    // The next field starts afresh: the first symbol key there opens the symbols.
    @Test
    fun discarded_itLeavesLibchewingReadyForTheNextKey() {
        "j".forEach(chewing::handleDefault)
        ChewingUtil.discardPendingSyllable()
        assertEquals("", chewing.bopomofoStringStatic())
        chewing.handleDefault('`')
        assertTrue("the symbols are on offer", ChewingUtil.candidateWindowOpened())
    }

    @Test
    fun discardingNothing_leavesTheCharactersAlone() {
        "hk4g4".forEach(chewing::handleDefault)
        ChewingUtil.discardPendingSyllable()
        assertEquals(2, chewing.bufferLen())
    }

    // ㄘㄜˋ ㄕˋ ㄘㄜˋ and then ㄨ, on the Dachen layout
    private fun typeThreeCharactersAndHalfASyllable() {
        "hk4g4hk4j".forEach(chewing::handleDefault)
        assertEquals("ㄨ", chewing.bopomofoStringStatic())
        assertEquals(3, chewing.bufferLen())
        onMain { preEditBuffer.update() }
    }

    private fun candidates() = (0 until chewing.candTotalChoice()).map { chewing.candStringByIndexStatic(it) }

    private fun clear() {
        chewing.candClose()
        chewing.handleEsc()
        chewing.cleanPreeditBuf()
    }

    private fun onMain(block: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(block)
}
