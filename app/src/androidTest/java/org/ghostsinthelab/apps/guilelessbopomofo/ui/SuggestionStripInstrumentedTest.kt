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

import org.ghostsinthelab.apps.guilelessbopomofo.FrozenRotation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.ghostsinthelab.apps.guilelessbopomofo.RecordingImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeAction
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.LocalImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.SuggestionStrip
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The English suggestion strip on its own: what it shows, what a tap on it asks for. */
@RunWith(AndroidJUnit4::class)
class SuggestionStripInstrumentedTest {
    @get:Rule(order = FrozenRotation.ORDER)
    val frozenRotation = FrozenRotation()

    @get:Rule
    val composeRule = createComposeRule()

    private val host = RecordingImeHost(InstrumentationRegistry.getInstrumentation().targetContext)
    private val selectedWords: List<String>
        get() = host.received<ImeAction.SuggestionSelected>().map { it.word }

    @Composable
    private fun TestTheme(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalImeHost provides host) { GuilelessTheme(content) }
    }

    private fun strip() = composeRule.onNode(hasScrollToNodeAction())

    @Test
    fun everyWord_isShown_onceScrolledTo() {
        composeRule.setContent { TestTheme { SuggestionStrip(AFTER_THE) } }
        AFTER_THE.forEach { word ->
            strip().performScrollToNode(hasText(word))
            composeRule.onNodeWithText(word).assertIsDisplayed()
        }
    }

    @Test
    fun tappingAWord_asksForThatWord() {
        composeRule.setContent { TestTheme { SuggestionStrip(AFTER_THE) } }
        composeRule.onNodeWithText("first").performTouchInput { down(center); up() }
        composeRule.waitForIdle()
        assertEquals(listOf("first"), selectedWords)
    }

    @Test
    fun aWordFurtherAlong_isAskedForToo_andByAccessibilityServices() {
        composeRule.setContent { TestTheme { SuggestionStrip(AFTER_THE) } }
        val last = AFTER_THE.last()
        strip().performScrollToNode(hasText(last))
        composeRule.onNodeWithText(last).performTouchInput { down(center); up() }
        composeRule.waitForIdle()
        // a screen reader clicks through the semantics action, not a touch
        val beforeLast = AFTER_THE[AFTER_THE.size - 2]
        composeRule.onNodeWithText(beforeLast).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals(listOf(last, beforeLast), selectedWords)
    }

    @Test
    fun aNewList_startsFromItsBeginning() {
        var words by mutableStateOf(AFTER_THE)
        composeRule.setContent { TestTheme { SuggestionStrip(words) } }
        strip().performScrollToNode(hasText(AFTER_THE.last()))
        // scrolled out of sight, a lazy row's item is either gone from the tree or laid out off it
        if (composeRule.onAllNodesWithText(AFTER_THE.first()).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText(AFTER_THE.first()).assertIsNotDisplayed()
        }

        words = WHILE_TYPING_TH
        composeRule.waitForIdle()
        composeRule.onNodeWithText(WHILE_TYPING_TH.first()).assertIsDisplayed()
    }

    private companion object {
        // the bigram list's followers of "the", as the strip gets them right after a space
        val AFTER_THE = listOf(
            "first", "same", "United", "most", "world", "end", "city", "game", "new", "other",
            "following", "song", "only", "band", "largest", "second",
        )

        // then "th" typed: the completions, some of them spelled as the list does
        val WHILE_TYPING_TH = listOf(
            "the", "that", "this", "they", "there", "their", "them", "then", "than", "these",
            "think", "though", "through", "three", "thing", "those",
        )
    }
}
