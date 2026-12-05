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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.ghostsinthelab.apps.guilelessbopomofo.Candidate
import org.ghostsinthelab.apps.guilelessbopomofo.R
import org.ghostsinthelab.apps.guilelessbopomofo.RecordingImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeAction
import org.ghostsinthelab.apps.guilelessbopomofo.keys.virtual.ShiftKey
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.CANDIDATE_TEST_TAG
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.CandidatesPanel
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.ImeUiState
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.KEY_TEST_TAG
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.KeyLabels
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.Keyboard
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.LocalImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.PhoneKeypad
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.CompactDachenKeypad
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.FunctionKey
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.KeySpec
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.KeyboardSpecs
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.KeyboardVariant
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.SoftKeyboard
import org.ghostsinthelab.apps.guilelessbopomofo.ui.settings.BooleanPreferenceSwitch
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessTheme
import org.ghostsinthelab.apps.guilelessbopomofo.utils.appSharedPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImeComposeInstrumentedTest {
    @get:Rule(order = FrozenRotation.ORDER)
    val frozenRotation = FrozenRotation()

    @get:Rule
    val composeRule = createComposeRule()

    private val appContext = InstrumentationRegistry.getInstrumentation().targetContext
    private val host = RecordingImeHost(appContext)
    private val selectedCandidates: List<Candidate>
        get() = host.received<ImeAction.CandidateButtonSelected>().map { it.candidate }

    @After
    fun tearDown() {
        appContext.appSharedPreferences.edit().remove(TEST_PREFERENCE_KEY).commit()
    }

    private fun hasPaneTitle() = SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)

    /** The theme, with [host] standing in for the input method the keys act through. */
    @Composable
    private fun TestTheme(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalImeHost provides host) { GuilelessTheme(content) }
    }

    @Test
    fun keyboard_drawsOneKeyPerSpecKey() {
        val uiState = ImeUiState().apply { imeSwitchEnabled = true }
        var keyboard by mutableStateOf(SoftKeyboard.DACHEN)
        composeRule.setContent {
            TestTheme { Keyboard(rowsOf(keyboard), uiState) }
        }
        (SoftKeyboard.entries - SoftKeyboard.DACHEN_COMPACT).forEach { softKeyboard ->
            keyboard = softKeyboard
            composeRule.waitForIdle()
            val expected = rowsOf(softKeyboard).rows.sumOf { it.size }
            assertEquals("$softKeyboard", expected, composeRule.onAllNodesWithTag(KEY_TEST_TAG).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun phoneKeypad_drawsTheNumberPadAndItsFunctionKeys() {
        val uiState = ImeUiState().apply { imeSwitchEnabled = true }
        composeRule.setContent { TestTheme { PhoneKeypad(uiState) } }
        // 11 symbol keys and # (punctuation), then Aa, symbols, IME switch, Backspace, Space, Enter
        assertEquals(12 + 6, composeRule.onAllNodesWithTag(KEY_TEST_TAG).fetchSemanticsNodes().size)
    }

    @Test
    fun keyboard_leavesOutTheImeSwitchKeyUnlessEnabled() {
        val uiState = ImeUiState().apply { imeSwitchEnabled = false }
        val spec = rowsOf(SoftKeyboard.DACHEN)
        composeRule.setContent { TestTheme { Keyboard(spec, uiState) } }
        val imeSwitchKeys = spec.rows.flatten().count { it is KeySpec.Function && it.key == FunctionKey.IME_SWITCH }
        assertEquals(1, imeSwitchKeys)
        assertEquals(
            spec.rows.sumOf { it.size } - imeSwitchKeys,
            composeRule.onAllNodesWithTag(KEY_TEST_TAG).fetchSemanticsNodes().size,
        )
    }

    @Test
    fun everyKey_isALabelledButtonToAccessibilityServices() {
        val uiState = ImeUiState().apply { imeSwitchEnabled = true }
        var keyboard by mutableStateOf(SoftKeyboard.DACHEN)
        composeRule.setContent {
            TestTheme { Keyboard(rowsOf(keyboard), uiState) }
        }
        (SoftKeyboard.entries - SoftKeyboard.DACHEN_COMPACT).forEach { softKeyboard ->
            keyboard = softKeyboard
            composeRule.waitForIdle()
            composeRule.onAllNodesWithTag(KEY_TEST_TAG).fetchSemanticsNodes().forEach { node ->
                val description = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
                assertTrue("$softKeyboard: a key without a label", !description.isNullOrBlank())
                assertTrue("$softKeyboard: '$description' cannot be clicked", node.config.contains(SemanticsActions.OnClick))
            }
        }
    }

    @Test
    fun phoneKeypad_keysAreLabelledButtons() {
        val uiState = ImeUiState().apply { imeSwitchEnabled = true }
        composeRule.setContent { TestTheme { PhoneKeypad(uiState) } }
        composeRule.onAllNodesWithTag(KEY_TEST_TAG).fetchSemanticsNodes().forEach { node ->
            val description = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            assertTrue("a keypad key without a label", !description.isNullOrBlank())
            assertTrue("'$description' cannot be clicked", node.config.contains(SemanticsActions.OnClick))
        }
    }

    @Test
    fun clickingAKeyThroughAccessibility_typesIt() {
        val uiState = ImeUiState()
        composeRule.setContent { TestTheme { Keyboard(rowsOf(SoftKeyboard.DACHEN), uiState) } }
        composeRule.onNodeWithContentDescription("ㄅ").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(ImeAction.PrintingKeyDown("KEYCODE_1")), host.received<ImeAction.PrintingKeyDown>())
    }

    @Test
    fun candidates_readTheirTextAndCanBeClicked() {
        val uiState = ImeUiState().apply {
            candidates = listOf(Candidate(0, "測"), Candidate(1, "試"))
            candidateLayoutStyle = ImeUiState.CandidateLayoutStyle.GRID
        }
        composeRule.setContent { TestTheme { CandidatesPanel(uiState) } }
        composeRule.onNodeWithText("試").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Candidate(1, "試")), selectedCandidates)
    }

    @Test
    fun shiftKey_tellsItsStateWithoutColour() {
        val uiState = ImeUiState()
        composeRule.setContent { TestTheme { Keyboard(rowsOf(SoftKeyboard.QWERTY), uiState) } }
        val shiftLabel = appContext.getString(R.string.key_shift)
        fun stateDescription(): String? = composeRule.onNodeWithContentDescription(shiftLabel)
            .fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        assertEquals(appContext.getString(R.string.shift_state_off), stateDescription())
        composeRule.onNodeWithContentDescription(shiftLabel).performClick()
        composeRule.waitForIdle()
        assertEquals(ShiftKey.ShiftKeyState.PRESSED, uiState.shiftKeyState)
        assertEquals(appContext.getString(R.string.shift_state_next_key), stateDescription())
        composeRule.onNodeWithContentDescription(shiftLabel).performClick()
        composeRule.waitForIdle()
        assertEquals(appContext.getString(R.string.shift_state_locked), stateDescription())
    }

    @Test
    fun swipeKeys_offerTheirSwipesAsActions() {
        composeRule.setContent { TestTheme { PhoneKeypad(ImeUiState()) } }
        val key = CompactDachenKeypad.rows.flatten().first { it.up != null && it.down != null }
        val node = composeRule.onNodeWithContentDescription(KeyLabels.forSwipeKey(key)).fetchSemanticsNode()
        val actions = node.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        val expected = listOfNotNull(key.up, key.right, key.left, key.down)
            .map { appContext.getString(R.string.key_action_type, it.symbol) }
        assertEquals(expected, actions.map { it.label })
        actions.first().action()
        composeRule.waitForIdle()
        assertEquals(listOf(ImeAction.PrintingKeyDown(key.up!!.dachenKeyCode)), host.received<ImeAction.PrintingKeyDown>())
    }

    @Test
    fun candidatesPanel_isATitledPane() {
        val uiState = ImeUiState().apply { candidates = listOf(Candidate(0, "測")) }
        composeRule.setContent { TestTheme { CandidatesPanel(uiState) } }
        val titled = composeRule.onAllNodes(hasPaneTitle()).fetchSemanticsNodes()
        assertEquals(appContext.getString(R.string.candidates_pane_title), titled.single().config[SemanticsProperties.PaneTitle])
    }

    @Test
    fun candidates_tapPostsTheChosenCandidate() {
        val uiState = ImeUiState().apply {
            candidates = listOf(Candidate(0, "測"), Candidate(1, "試"))
            candidateLayoutStyle = ImeUiState.CandidateLayoutStyle.GRID
        }
        composeRule.setContent { TestTheme { CandidatesPanel(uiState) } }
        composeRule.onAllNodesWithTag(CANDIDATE_TEST_TAG).assertCountEquals(2)
        composeRule.onNodeWithText("試").performTouchInput { down(center); up() }
        composeRule.waitForIdle()
        assertEquals(listOf(Candidate(1, "試")), selectedCandidates)
    }

    @Test
    fun settingsSwitch_writesThePreference() {
        val preferences = appContext.appSharedPreferences
        preferences.edit().putBoolean(TEST_PREFERENCE_KEY, false).commit()
        composeRule.setContent {
            GuilelessTheme { BooleanPreferenceSwitch(R.string.english_prediction_switch, TEST_PREFERENCE_KEY, false) }
        }
        composeRule.onNodeWithText(appContext.getString(R.string.english_prediction_switch)).performClick()
        composeRule.waitForIdle()
        assertTrue(preferences.getBoolean(TEST_PREFERENCE_KEY, false))

        composeRule.onAllNodesWithText(appContext.getString(R.string.english_prediction_switch)).onFirst().performClick()
        composeRule.waitForIdle()
        assertFalse(preferences.getBoolean(TEST_PREFERENCE_KEY, true))
    }

    private fun rowsOf(keyboard: SoftKeyboard) = requireNotNull(KeyboardSpecs.of(keyboard, KeyboardVariant.DEFAULT))

    private companion object {
        const val TEST_PREFERENCE_KEY = "compose_test_switch"
    }
}
