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
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.ghostsinthelab.apps.guilelessbopomofo.BopomofoPhysicalKeyboards
import org.ghostsinthelab.apps.guilelessbopomofo.ConversionEngines
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_CANDIDATE_SELECTION_KEYS_OPTION
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_CONVERSION_ENGINE
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_CONVERSION_ENGINE_WHEN_USING_PHYSICAL_KEYBOARD
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_PHYSICAL_KEYBOARD_LAYOUT
import org.ghostsinthelab.apps.guilelessbopomofo.R
import org.ghostsinthelab.apps.guilelessbopomofo.enums.SelectionKeys
import org.ghostsinthelab.apps.guilelessbopomofo.ui.settings.SettingsTestSupport.context
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhysicalKeyboardSettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var preferences: SharedPreferences

    private val layoutNames: Array<String>
        get() = context.resources.getStringArray(R.array.physical_bopomofo_keyboard_layouts)

    @Before
    fun setUp() {
        preferences = SettingsTestSupport.freshPreferences()
    }

    private fun show() {
        composeRule.setContent { GuilelessTheme { PhysicalKeyboardSettingsScreen() } }
    }

    @Test
    fun everyLayoutNamed_hasALayoutToStore() {
        // The dropdown leaves out a name without a layout: each one listed must be choosable.
        assertEquals(BopomofoPhysicalKeyboards.entries.size, layoutNames.size)
    }

    @Test
    fun choosingALayout_storesIt() {
        show()

        composeRule.onNodeWithText(layoutNames[0]).performScrollTo().performClick()
        // Hsu, the second in the list
        composeRule.onNodeWithText(layoutNames[1]).performClick()
        composeRule.waitForIdle()

        assertEquals(BopomofoPhysicalKeyboards.KB_HSU.layout, preferences.getString(USER_PHYSICAL_KEYBOARD_LAYOUT, null))
        composeRule.onNodeWithText(layoutNames[1]).assertExists()
    }

    @Test
    fun theStoredLayout_isTheOneShown() {
        preferences.edit().putString(USER_PHYSICAL_KEYBOARD_LAYOUT, BopomofoPhysicalKeyboards.KB_COLEMAK.layout).commit()
        show()

        composeRule.onNodeWithText(layoutNames.last()).performScrollTo()
    }

    @Test
    fun theSelectionKeys_areStoredAsTheirSet() {
        show()

        composeRule.onNodeWithText("1234567890").performScrollTo().assertIsSelected()
        composeRule.onNodeWithText("ASDFGHJKL;").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("ASDFGHJKL;").assertIsSelected()
        assertEquals(SelectionKeys.HOME_ROW.set, preferences.getString(USER_CANDIDATE_SELECTION_KEYS_OPTION, null))
    }

    @Test
    fun theConversionEngine_isStoredForThePhysicalKeyboardOnly() {
        show()

        composeRule.tapRow(R.string.radioButtonSimpleConversionEngine)

        assertEquals(
            ConversionEngines.SIMPLE_CONVERSION_ENGINE.mode,
            preferences.getInt(USER_CONVERSION_ENGINE_WHEN_USING_PHYSICAL_KEYBOARD, -1),
        )
        assertFalse(preferences.contains(USER_CONVERSION_ENGINE))
    }

    @Test
    fun thePunctuationTable_listsEveryShiftChord() {
        show()

        SHIFT_PUNCTUATION.forEach { (_, symbol, output) ->
            // each row is read out whole: "Shift + key", the symbol, then what it types
            composeRule.onNode(hasText(symbol) and hasText(output)).performScrollTo()
        }
    }
}
