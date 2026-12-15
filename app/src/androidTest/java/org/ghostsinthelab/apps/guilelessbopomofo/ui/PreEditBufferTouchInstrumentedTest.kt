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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.ghostsinthelab.apps.guilelessbopomofo.FrozenRotation
import org.ghostsinthelab.apps.guilelessbopomofo.R
import org.ghostsinthelab.apps.guilelessbopomofo.RecordingImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeAction
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.ImeUiState
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.LocalImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.PreEditBufferText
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
            // The node may or may not take in the text's padding; it is the same on either side.
            val inset = (node.fetchSemanticsNode().size.width - layout.size.width) / 2f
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

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private companion object {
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
