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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.SAME_HAPTIC_FEEDBACK_TO_FUNCTION_BUTTONS
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_DYNAMIC_COLOR
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_ENABLE_DOUBLE_TOUCH_IME_SWITCH
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_ENABLE_IME_SWITCH
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_FULLSCREEN_WHEN_IN_LANDSCAPE
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_FULLSCREEN_WHEN_IN_PORTRAIT
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_HAPTIC_FEEDBACK_STRENGTH
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_KEY_BUTTON_HEIGHT
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_OUTLINE_KEYS
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_THEME_MODE
import org.ghostsinthelab.apps.guilelessbopomofo.R
import org.ghostsinthelab.apps.guilelessbopomofo.enums.ThemeMode
import org.ghostsinthelab.apps.guilelessbopomofo.ui.settings.SettingsTestSupport.context
import org.ghostsinthelab.apps.guilelessbopomofo.ui.settings.SettingsTestSupport.string
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessDimens
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UserInterfaceSettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var preferences: SharedPreferences

    @Before
    fun setUp() {
        preferences = SettingsTestSupport.freshPreferences()
    }

    private fun show() {
        composeRule.setContent { GuilelessTheme { UserInterfaceSettingsScreen() } }
    }

    private fun setSlider(label: Int, value: Float) {
        composeRule.onNodeWithContentDescription(string(label))
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(value) }
        composeRule.waitForIdle()
    }

    @Test
    fun theSwitches_writeTheirKeys_withTheirDefaults() {
        show()
        val switches = listOf(
            Triple(R.string.setting_apply_same_haptic_feedback_strength_to_function_buttons, SAME_HAPTIC_FEEDBACK_TO_FUNCTION_BUTTONS, false),
            Triple(R.string.fullscreen_when_in_landscape_setting_switch, USER_FULLSCREEN_WHEN_IN_LANDSCAPE, true),
            Triple(R.string.fullscreen_when_in_portrait_setting_switch, USER_FULLSCREEN_WHEN_IN_PORTRAIT, false),
            Triple(R.string.outline_keys_switch, USER_OUTLINE_KEYS, false),
            Triple(R.string.switch_setting_enable_ime_switch, USER_ENABLE_IME_SWITCH, false),
            Triple(R.string.switch_setting_ime_switch, USER_ENABLE_DOUBLE_TOUCH_IME_SWITCH, false),
        )

        switches.forEach { (label, key, default) ->
            if (default) composeRule.row(label).assertIsOn() else composeRule.row(label).assertIsOff()
            composeRule.tapRow(label)
            assertTrue(key, preferences.contains(key))
            assertEquals(key, !default, preferences.getBoolean(key, default))
        }
    }

    @Test
    fun theHapticStrengthSlider_storesAndShowsItsLevel() {
        show()

        setSlider(R.string.haptic_feedback_strength, 200f)

        assertEquals(200, preferences.getInt(USER_HAPTIC_FEEDBACK_STRENGTH, -1))
        composeRule.onNodeWithText(context.getString(R.string.haptic_feedback_strength_setting, 200)).assertExists()
    }

    @Test
    fun theKeyHeightSlider_staysWithinItsRange() {
        show()

        setSlider(R.string.key_button_height_label, Float.MAX_VALUE)

        val tallest = GuilelessDimens.KeyHeightRangeDp.last
        assertEquals(tallest, preferences.getInt(USER_KEY_BUTTON_HEIGHT, -1))
        composeRule.onNodeWithText(context.getString(R.string.key_button_height_setting, tallest)).assertExists()
    }

    @Test
    fun theSliders_showWhatIsStored() {
        preferences.edit().putInt(USER_HAPTIC_FEEDBACK_STRENGTH, 17).putInt(USER_KEY_BUTTON_HEIGHT, 60).commit()
        show()

        composeRule.onNodeWithText(context.getString(R.string.haptic_feedback_strength_setting, 17)).assertExists()
        composeRule.onNodeWithText(context.getString(R.string.key_button_height_setting, 60)).performScrollTo()
    }

    @Test
    fun theTheme_isStoredAsItsValue() {
        show()

        composeRule.row(R.string.theme_follow_system).assertIsSelected()
        composeRule.tapRow(R.string.theme_dark)

        composeRule.row(R.string.theme_dark).assertIsSelected()
        assertEquals(ThemeMode.DARK.value, preferences.getString(USER_THEME_MODE, null))
    }

    @Test
    fun dynamicColor_isOfferedWhereTheSystemHasIt() {
        // Robolectric runs the target SDK, well past Android 12.
        show()

        composeRule.tapRow(R.string.dynamic_color_setting_switch)
        assertTrue(preferences.getBoolean(USER_DYNAMIC_COLOR, false))
        assertFalse(preferences.contains(USER_THEME_MODE))
    }
}
