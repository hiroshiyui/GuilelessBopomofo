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

package org.ghostsinthelab.apps.guilelessbopomofo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.ghostsinthelab.apps.guilelessbopomofo.FrozenRotation
import org.ghostsinthelab.apps.guilelessbopomofo.R
import org.ghostsinthelab.apps.guilelessbopomofo.RecordingImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeAction
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.ImeUiState
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.LocalImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.PreEditBufferText
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.characterCount
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.utf16RangeOfCharacter
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * GitHub issue #11: touching an emoji in the pre-edit buffer must put the cursor on that emoji,
 * however many Unicode scalars it is made of, and not on a character after it.
 */
@RunWith(AndroidJUnit4::class)
class PreEditBufferTouchInstrumentedTest {
    @get:Rule(order = FrozenRotation.ORDER)
    val frozenRotation = FrozenRotation()

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val host = RecordingImeHost(context)
    private val uiState = ImeUiState()

    @Test
    fun touchingAnyPartOfAnEmoji_movesTheCursorOntoIt() {
        composeRule.setContent {
            CompositionLocalProvider(LocalImeHost provides host) { GuilelessTheme { PreEditBufferText(uiState) } }
        }
        for (emoji in EMOJI) {
            val text = "測${emoji}試"
            composeRule.runOnIdle { uiState.preEditText = text }
            val node = composeRule.onNodeWithText(text)
            val layout = node.textLayout()
            val inset = node.horizontalInset(layout)
            val left = layout.getHorizontalPosition(1, usePrimaryDirection = true)
            val right = layout.getHorizontalPosition(1 + emoji.length, usePrimaryDirection = true)
            assertTrue("$emoji is drawn", right > left)

            for (fraction in listOf(0.15f, 0.5f, 0.85f)) {
                host.actions.clear()
                val x = inset + left + (right - left) * fraction
                node.performTouchInput { down(Offset(x, layout.size.height / 2f)); up() }
                composeRule.waitForIdle()
                assertEquals(
                    "$emoji touched at $fraction of its width",
                    listOf(ImeAction.PreEditBufferTouched(1)),
                    host.received<ImeAction.PreEditBufferTouched>(),
                )
            }
        }
    }

    /** The last character of a line, and every one on the lines below the first, can be touched. */
    @Test
    fun touchingAnyCharacterOfWrappedText_movesTheCursorOntoIt() {
        val text = "測試注音輸入法的預編輯區"
        uiState.preEditText = text
        composeRule.setContent {
            CompositionLocalProvider(LocalImeHost provides host) {
                GuilelessTheme { Box(Modifier.width(WRAPPING_WIDTH)) { PreEditBufferText(uiState) } }
            }
        }
        val node = composeRule.onNodeWithText(text)
        val layout = node.textLayout()
        assertTrue("the text wraps onto a third line", layout.lineCount >= 3)
        val inset = node.horizontalInset(layout)

        for (index in text.indices) {
            val box = layout.getBoundingBox(index)
            for (fraction in listOf(0.15f, 0.5f, 0.85f)) {
                host.actions.clear()
                node.performTouchInput { down(Offset(inset + box.left + box.width * fraction, box.center.y)); up() }
                composeRule.waitForIdle()
                assertEquals(
                    "character $index touched at $fraction of its width",
                    listOf(ImeAction.PreEditBufferTouched(index)),
                    host.received<ImeAction.PreEditBufferTouched>(),
                )
            }
        }

        // in the padding right of a line that wraps: still its last character
        host.actions.clear()
        node.performTouchInput { down(Offset(inset + layout.getLineRight(0) + 1f, layout.getLineBottom(0) / 2f)); up() }
        composeRule.waitForIdle()
        assertEquals(
            listOf(ImeAction.PreEditBufferTouched(layout.getLineEnd(0) - 1)),
            host.received<ImeAction.PreEditBufferTouched>(),
        )
    }

    /** Wherever the lines happen to break, emoji and Ext-B characters included. */
    @Test
    fun touchingAnyCharacter_worksAtAnyWidth() {
        val characters = "測試😀注音𠮷輸入👨‍👩‍👧法的👍🏽預編輯🇹🇼區".let { text ->
            (0 until text.characterCount()).map { requireNotNull(text.utf16RangeOfCharacter(it)) }.also { uiState.preEditText = text }
        }
        val text = uiState.preEditText
        var width by mutableStateOf(WIDTHS.first())
        composeRule.setContent {
            CompositionLocalProvider(LocalImeHost provides host) {
                GuilelessTheme { Box(Modifier.width(width)) { PreEditBufferText(uiState) } }
            }
        }
        val node = composeRule.onNodeWithText(text)
        for (candidateWidth in WIDTHS) for (cursorAtEnd in listOf(false, true)) {
            composeRule.runOnIdle {
                width = candidateWidth
                uiState.preEditCursorAtEnd = cursorAtEnd
            }
            composeRule.waitForIdle()
            val layout = node.textLayout()
            val layoutLeft = node.layoutLeft(layout, cursorAtEnd)
            characters.forEachIndexed { index, range ->
                val drawn = range.map(layout::getBoundingBox).filter { it.width > 0f }
                    .reduce { box, other -> box.expandToInclude(other) }
                host.actions.clear()
                node.performTouchInput { down(Offset(layoutLeft + drawn.center.x, drawn.center.y)); up() }
                composeRule.waitForIdle()
                assertEquals(
                    "character $index, ${text.substring(range)}, drawn at $drawn, $candidateWidth wide, cursor at end: $cursorAtEnd",
                    listOf(ImeAction.PreEditBufferTouched(index)),
                    host.received<ImeAction.PreEditBufferTouched>(),
                )
            }
        }
    }

    @Test
    fun theCursorOnAnEmoji_underlinesAndNamesAllOfIt() {
        composeRule.setContent {
            CompositionLocalProvider(LocalImeHost provides host) { GuilelessTheme { PreEditBufferText(uiState) } }
        }
        for (emoji in EMOJI) {
            val text = "測${emoji}試"
            composeRule.runOnIdle {
                uiState.preEditText = text
                uiState.preEditCursorIndex = 1
            }
            val description = composeRule.onNodeWithText(text).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.StateDescription)
            assertEquals(context.getString(R.string.pre_edit_cursor_on, emoji, 2, 3), description)
        }
    }

    // The node may or may not take in the text's padding; it is the same on either side.
    private fun SemanticsNodeInteraction.horizontalInset(layout: TextLayoutResult): Float =
        (fetchSemanticsNode().size.width - layout.size.width) / 2f

    private fun Rect.expandToInclude(other: Rect) =
        Rect(minOf(left, other.left), minOf(top, other.top), maxOf(right, other.right), maxOf(bottom, other.bottom))

    // As above, but the end padding doubles with the cursor at the end.
    private fun SemanticsNodeInteraction.layoutLeft(layout: TextLayoutResult, cursorAtEnd: Boolean): Float =
        (fetchSemanticsNode().size.width - layout.size.width) / if (cursorAtEnd) 3f else 2f

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private companion object {
        val WRAPPING_WIDTH = 160.dp
        val WIDTHS = listOf(110.dp, 135.dp, 160.dp, 185.dp, 210.dp, 360.dp)
        val EMOJI = listOf(
            "😀", // 😀
            "👍🏽", // 👍🏽
            "🇹🇼", // 🇹🇼
            "👨‍👩‍👧", // 👨‍👩‍👧
            "❤️", // ❤️
            "1️⃣", // 1️⃣
        )
    }
}
