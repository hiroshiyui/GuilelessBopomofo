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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_OUTLINE_KEYS
import org.ghostsinthelab.apps.guilelessbopomofo.R
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsComponentsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aDisabledButton_doesNotFire() {
        var clicks = 0
        composeRule.setContent {
            GuilelessTheme { SettingsButton(text = BUTTON, onClick = { clicks++ }, enabled = false) }
        }

        composeRule.onNodeWithText(BUTTON).assertIsNotEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(0, clicks)
    }

    @Test
    fun anEnabledButton_fires() {
        var clicks = 0
        composeRule.setContent { GuilelessTheme { SettingsButton(text = BUTTON, onClick = { clicks++ }) } }

        composeRule.onNodeWithText(BUTTON).performClick()
        composeRule.waitForIdle()

        assertEquals(1, clicks)
    }

    @Test
    fun aSwitchRow_togglesFromAnywhereOnIt() {
        composeRule.setContent {
            var checked by remember { mutableStateOf(false) }
            GuilelessTheme { SwitchPreferenceRow(text = SWITCH, checked = checked, onCheckedChange = { checked = it }) }
        }

        composeRule.onNodeWithText(SWITCH).assertIsOff().performClick()
        composeRule.onNodeWithText(SWITCH).assertIsOn().performClick()
        composeRule.onNodeWithText(SWITCH).assertIsOff()
    }

    @Test
    fun aRadioGroup_reportsTheValueOfTheTappedOption_andMarksIt() {
        val chosen = mutableListOf<Int>()
        composeRule.setContent {
            var selected by remember { mutableStateOf(1) }
            GuilelessTheme {
                RadioGroupPreference(
                    options = listOf("one" to 1, "two" to 2, "three" to 3),
                    selected = selected,
                    onSelected = {
                        chosen += it
                        selected = it
                    },
                )
            }
        }

        composeRule.onNodeWithText("one").assertIsSelected()
        composeRule.onNodeWithText("three").assertIsNotSelected().performClick()

        composeRule.onNodeWithText("three").assertIsSelected()
        composeRule.onNodeWithText("one").assertIsNotSelected()
        assertEquals(listOf(3), chosen)
    }

    @Test
    fun aDropdown_showsTheEntryOfTheSelectedValue_andReportsTheValueOfTheChosenOne() {
        val chosen = mutableListOf<String>()
        composeRule.setContent {
            var selected by remember { mutableStateOf("b") }
            GuilelessTheme {
                DropdownPreference(
                    entries = listOf("Alpha", "Bravo", "Charlie"),
                    values = listOf("a", "b", "c"),
                    selected = selected,
                    onSelected = {
                        chosen += it
                        selected = it
                    },
                )
            }
        }

        composeRule.onNodeWithText("Bravo").performClick()
        composeRule.onNodeWithText("Charlie").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("c"), chosen)
        composeRule.onNodeWithText("Charlie").assertExists()
        composeRule.onNodeWithText("Bravo").assertDoesNotExist()
    }

    @Test
    fun aDropdown_leavesOutAnEntryWithoutAValue() {
        composeRule.setContent {
            GuilelessTheme {
                DropdownPreference(
                    entries = listOf("Alpha", "Orphan"),
                    values = listOf("a"),
                    selected = "a",
                    onSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Alpha").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Orphan").assertDoesNotExist()
    }

    @Test
    fun aSlider_reportsWholeNumbers_withinItsRange() {
        val reported = mutableListOf<Int>()
        composeRule.setContent {
            var value by remember { mutableStateOf(5) }
            GuilelessTheme {
                IntSliderPreference(
                    value = value,
                    range = 0..10,
                    onValueChange = {
                        reported += it
                        value = it
                    },
                    label = SLIDER,
                )
            }
        }

        composeRule.onNodeWithContentDescription(SLIDER)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(7.6f) }
        composeRule.onNodeWithContentDescription(SLIDER)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(42f) }
        composeRule.waitForIdle()

        assertEquals(listOf(8, 10), reported)
    }

    @Test
    fun aConfirmDialog_confirms_orCancels() {
        var confirmed = 0
        var dismissed = 0
        composeRule.setContent {
            GuilelessTheme {
                ConfirmDialog(
                    title = "Title",
                    message = "Message",
                    confirmLabel = CONFIRM,
                    onDismiss = { dismissed++ },
                    onConfirm = { confirmed++ },
                )
            }
        }

        composeRule.onNodeWithText(SettingsTestSupport.string(android.R.string.cancel)).performClick()
        composeRule.onNodeWithText(CONFIRM).performClick()
        composeRule.waitForIdle()

        assertEquals(1, dismissed)
        assertEquals(1, confirmed)
    }

    @Test
    fun aBooleanPreferenceSwitch_startsFromItsDefault_andWritesItsKey() {
        val preferences = SettingsTestSupport.freshPreferences()
        composeRule.setContent {
            GuilelessTheme { SettingsScreen { BooleanPreferenceSwitch(R.string.outline_keys_switch, USER_OUTLINE_KEYS, true) } }
        }

        composeRule.row(R.string.outline_keys_switch).assertIsOn()
        assertFalse(preferences.contains(USER_OUTLINE_KEYS))

        composeRule.tapRow(R.string.outline_keys_switch)

        composeRule.row(R.string.outline_keys_switch).assertIsOff()
        assertTrue(preferences.contains(USER_OUTLINE_KEYS))
        assertFalse(preferences.getBoolean(USER_OUTLINE_KEYS, true))
    }

    @Test
    fun aBooleanPreferenceSwitch_followsAChangeMadeElsewhere() {
        val preferences = SettingsTestSupport.freshPreferences()
        composeRule.setContent {
            GuilelessTheme { SettingsScreen { BooleanPreferenceSwitch(R.string.outline_keys_switch, USER_OUTLINE_KEYS, false) } }
        }

        composeRule.row(R.string.outline_keys_switch).assertIsOff()
        // as the input method would, while the settings are showing
        preferences.edit().putBoolean(USER_OUTLINE_KEYS, true).commit()
        composeRule.waitForIdle()

        composeRule.row(R.string.outline_keys_switch).assertIsOn()
    }

    private companion object {
        const val BUTTON = "Press me"
        const val SWITCH = "A switch"
        const val SLIDER = "A slider"
        const val CONFIRM = "Do it"
    }
}
