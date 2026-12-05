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

package org.ghostsinthelab.apps.guilelessbopomofo.ui.settings

import android.content.SharedPreferences
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.ghostsinthelab.apps.guilelessbopomofo.BopomofoSoftKeyboards
import org.ghostsinthelab.apps.guilelessbopomofo.ConversionEngines
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_CONVERSION_ENGINE
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_DISPLAY_HSU_QWERTY_LAYOUT
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_ENABLE_ENGLISH_LEARNING
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_ENABLE_ENGLISH_NEXT_WORD_PREDICTION
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_ENABLE_ENGLISH_PREDICTION
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_ENABLE_SPACE_AS_SELECTION
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_LEARN_FROM_TYPING
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_LEARN_NEW_WORDS
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_PHRASE_CHOICE_REARWARD
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_SOFT_KEYBOARD_LAYOUT
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_SPACE_CYCLES_CANDIDATES
import org.ghostsinthelab.apps.guilelessbopomofo.R
import org.ghostsinthelab.apps.guilelessbopomofo.ui.settings.SettingsTestSupport.string
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GeneralSettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var preferences: SharedPreferences

    @Before
    fun setUp() {
        preferences = SettingsTestSupport.freshPreferences()
    }

    private fun show() {
        composeRule.setContent { GuilelessTheme { GeneralSettingsScreen() } }
    }

    private fun entry(array: Int, index: Int): String =
        SettingsTestSupport.context.resources.getStringArray(array)[index]

    @Test
    fun theSwitches_writeTheirKeys() {
        show()

        composeRule.row(R.string.rearward_phrase_choice_switch).assertIsOff()
        composeRule.tapRow(R.string.rearward_phrase_choice_switch)
        assertTrue(preferences.getBoolean(USER_PHRASE_CHOICE_REARWARD, false))

        composeRule.row(R.string.space_as_selection_key_switch_label).assertIsOn()
        composeRule.tapRow(R.string.space_as_selection_key_switch_label)
        assertFalse(preferences.getBoolean(USER_ENABLE_SPACE_AS_SELECTION, true))

        composeRule.row(R.string.learning_from_typing_switch).assertIsOn()
        composeRule.tapRow(R.string.learning_from_typing_switch)
        assertFalse(preferences.getBoolean(USER_LEARN_FROM_TYPING, true))
    }

    @Test
    fun theSwitches_showWhatIsStored() {
        preferences.edit().putBoolean(USER_PHRASE_CHOICE_REARWARD, true).commit()
        show()

        composeRule.row(R.string.rearward_phrase_choice_switch).assertIsOn()
    }

    @Test
    fun learningNewWords_isOfferedOnlyWhileLearningFromTyping() {
        show()

        composeRule.tapRow(R.string.learn_new_words_switch)
        assertTrue(preferences.getBoolean(USER_LEARN_NEW_WORDS, false))

        composeRule.tapRow(R.string.learning_from_typing_switch)

        composeRule.onNodeWithText(string(R.string.learn_new_words_switch)).assertDoesNotExist()
    }

    @Test
    fun cyclingCandidates_isOfferedOnlyWithSpaceAsTheSelectionKey_andStoresTheCount() {
        show()

        composeRule.onNodeWithText(entry(R.array.space_cycles_candidates_entries, 0)).performScrollTo().performClick()
        composeRule.onNodeWithText(entry(R.array.space_cycles_candidates_entries, 2)).performClick()
        composeRule.waitForIdle()
        assertEquals(3, preferences.getInt(USER_SPACE_CYCLES_CANDIDATES, 0))

        composeRule.tapRow(R.string.space_as_selection_key_switch_label)

        composeRule.onNodeWithText(string(R.string.space_cycles_candidates_description)).assertDoesNotExist()
    }

    @Test
    fun englishPredictionSettings_appearOnlyOnceItIsOn() {
        show()

        composeRule.onNodeWithText(string(R.string.english_next_word_prediction_switch)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.english_learning_switch)).assertDoesNotExist()

        composeRule.tapRow(R.string.english_prediction_switch)
        assertTrue(preferences.getBoolean(USER_ENABLE_ENGLISH_PREDICTION, false))

        composeRule.tapRow(R.string.english_next_word_prediction_switch)
        assertTrue(preferences.getBoolean(USER_ENABLE_ENGLISH_NEXT_WORD_PREDICTION, false))
        // nothing learned yet, nothing to clear
        composeRule.onNodeWithText(string(R.string.english_learning_clear)).assertDoesNotExist()
    }

    @Test
    fun clearingLearnedWords_asksFirst_andCancellingKeepsTheSetting() {
        preferences.edit()
            .putBoolean(USER_ENABLE_ENGLISH_PREDICTION, true)
            .putBoolean(USER_ENABLE_ENGLISH_LEARNING, true)
            .commit()
        show()

        composeRule.tapRow(R.string.english_learning_clear)
        composeRule.onNodeWithText(string(R.string.english_learning_clear_confirm_message)).assertExists()

        composeRule.onNodeWithText(string(android.R.string.cancel)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(R.string.english_learning_clear_confirm_message)).assertDoesNotExist()
        composeRule.row(R.string.english_learning_switch).assertIsOn()
    }

    @Test
    fun choosingTheHsuKeyboard_storesIt_andOffersItsQwertyKeycaps() {
        show()

        composeRule.onNodeWithText(string(R.string.switch_display_hsu_qwerty_layout)).assertDoesNotExist()

        composeRule.onNodeWithText(entry(R.array.on_screen_bopomofo_keyboard_layouts, 0)).performScrollTo().performClick()
        composeRule.onNodeWithText(entry(R.array.on_screen_bopomofo_keyboard_layouts, 1)).performClick()
        composeRule.waitForIdle()

        assertEquals(BopomofoSoftKeyboards.KB_HSU.layout, preferences.getString(USER_SOFT_KEYBOARD_LAYOUT, null))
        composeRule.tapRow(R.string.switch_display_hsu_qwerty_layout)
        assertTrue(preferences.getBoolean(USER_DISPLAY_HSU_QWERTY_LAYOUT, false))
    }

    @Test
    fun theStoredKeyboard_isTheOneShown() {
        preferences.edit().putString(USER_SOFT_KEYBOARD_LAYOUT, BopomofoSoftKeyboards.KB_ET26.layout).commit()
        show()

        composeRule.onNodeWithText(entry(R.array.on_screen_bopomofo_keyboard_layouts, 2)).performScrollTo()
        composeRule.row(R.string.switch_display_eten26_qwerty_layout).assertIsOff()
    }

    @Test
    fun theConversionEngine_isStoredAsItsMode() {
        show()

        composeRule.row(R.string.radioButtonChewingConversionEngine).assertIsSelected()
        composeRule.tapRow(R.string.radioButtonFuzzyChewingConversionEngine)

        composeRule.row(R.string.radioButtonFuzzyChewingConversionEngine).assertIsSelected()
        assertEquals(ConversionEngines.FUZZY_CHEWING_CONVERSION_ENGINE.mode, preferences.getInt(USER_CONVERSION_ENGINE, -1))
    }

    @Test
    fun theServiceStatus_saysWhetherTheInputMethodIsEnabled() {
        // Robolectric enables no input method.
        show()

        composeRule.onNodeWithText(string(R.string.service_is_disabled)).assertExists()
    }
}
