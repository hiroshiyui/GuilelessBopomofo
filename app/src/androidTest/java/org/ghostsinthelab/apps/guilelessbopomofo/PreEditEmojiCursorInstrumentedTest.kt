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
import androidx.test.platform.app.InstrumentationRegistry
import org.ghostsinthelab.apps.guilelessbopomofo.buffers.PreEditBuffer
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeDispatcher
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.ImeUiState
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.characterCount
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.utf16RangeOfCharacter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * GitHub issue #11: a touch on an emoji in the pre-edit buffer puts libchewing's cursor on that
 * emoji. libchewing counts the buffer in grapheme clusters, so an emoji of many Unicode scalars
 * (a skin tone, a flag, a ZWJ sequence, VS16, a keycap) is one step of its cursor, and the input
 * view must count the text the same way.
 *
 * The data libchewing ships has no such emoji, so each test installs a symbol table of its own,
 * [SYMBOL_TABLE], in a data directory of its own, and types them from the symbol menu.
 */
@RunWith(AndroidJUnit4::class)
class PreEditEmojiCursorInstrumentedTest {
    private lateinit var data: IsolatedChewingData
    private val chewing get() = ChewingBridge.chewing
    private val uiState = ImeUiState()
    private val preEditBuffer = PreEditBuffer(uiState, ImeDispatcher {})

    @Before
    fun setUp() {
        data = IsolatedChewingData()
        data.install()
        data.file(SYMBOLS_FILE).writeText(SYMBOL_TABLE)
        ChewingUtil.connect(data.path)
        chewing.setChiEngMode(ChiEngMode.CHINESE.mode)
        chewing.setMaxChiSymbolLen(MAX_CHI_SYMBOL_LEN)
        chewing.setCandPerPage(CANDIDATES_PER_PAGE)
        chewing.setPhraseChoiceRearward(0)
    }

    @After
    fun tearDown() {
        data.close()
    }

    // The input view and libchewing must agree on where each character starts.
    @Test
    fun theInputView_countsAnEmojiAsLibchewingDoes() {
        for (emoji in EMOJI) {
            typeBufferWith(emoji)
            assertEquals(emoji, emoji, uiState.preEditText.substring(1, 1 + emoji.length))
            assertEquals(emoji, 3, chewing.bufferLen())
            assertEquals(emoji, chewing.bufferLen(), uiState.preEditText.characterCount())
            clearBuffer()
        }
    }

    @Test
    fun touchingAnEmoji_putsLibchewingsCursorOnIt() {
        for (emoji in EMOJI) {
            typeBufferWith(emoji)
            touch(1)
            assertEquals(emoji, 1, chewing.cursorCurrent())
            assertEquals(emoji, 1, uiState.preEditCursorIndex)
            assertEquals(emoji, 1 until 1 + emoji.length, uiState.preEditText.utf16RangeOfCharacter(1))
            clearBuffer()
        }
    }

    @Test
    fun touchingTheCharacterAfterAnEmoji_putsTheCursorThere() {
        for (emoji in EMOJI) {
            typeBufferWith(emoji)
            touch(2)
            assertEquals(emoji, 2, chewing.cursorCurrent())
            assertEquals(emoji, 2, uiState.preEditCursorIndex)
            val text = uiState.preEditText
            assertEquals(emoji, text.substring(1 + emoji.length), text.substring(text.utf16RangeOfCharacter(2)!!))
            clearBuffer()
        }
    }

    @Test
    fun touchingPastTheEnd_putsTheCursorOnTheLastCharacter() {
        typeBufferWith(EMOJI.last())
        touch(3)
        assertEquals(2, uiState.preEditCursorIndex)
    }

    @Test
    fun theCursor_stepsOverAnEmojiInOneMove() {
        for (emoji in EMOJI) {
            typeBufferWith(emoji)
            for (expected in 2 downTo 0) {
                chewing.handleLeft()
                assertEquals(emoji, expected, chewing.cursorCurrent())
            }
            clearBuffer()
        }
    }

    private fun touch(characterIndex: Int) = onMain { preEditBuffer.touchedAt(characterIndex) }

    private fun onMain(block: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    /** ㄘㄜˋ, then [emoji] from the symbol menu, then ㄕˋ, on the Dachen layout. */
    private fun typeBufferWith(emoji: String) {
        "hk4".forEach(chewing::handleDefault)
        chewing.candClose()
        chewing.handleDefault('`')
        chewing.candOpen()
        chewing.candChooseByIndex(EMOJI_CATEGORY_INDEX)
        chewing.candChooseByIndex(EMOJI.indexOf(emoji))
        "g4".forEach(chewing::handleDefault)
        onMain { preEditBuffer.update() }
    }

    private fun clearBuffer() {
        chewing.candClose()
        chewing.cleanPreeditBuf()
        onMain { preEditBuffer.update() }
    }

    private companion object {
        const val SYMBOLS_FILE = "symbols.dat"
        const val MAX_CHI_SYMBOL_LEN = 10
        const val CANDIDATES_PER_PAGE = 10

        val EMOJI = listOf(
            "😀", // 😀, one scalar: the case that already worked
            "👍🏽", // 👍🏽, emoji modifier
            "🇹🇼", // 🇹🇼, regional indicators
            "👨‍👩‍👧", // 👨‍👩‍👧, ZWJ sequence
            "❤️", // ❤️, base + VS16
            "1️⃣", // 1️⃣, keycap sequence
        )
        const val EMOJI_CATEGORY_INDEX = 0
        val SYMBOL_TABLE = "表情=${EMOJI.joinToString("")}\n"
    }
}
