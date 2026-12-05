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

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.ghostsinthelab.apps.guilelessbopomofo.utils.appSharedPreferences

/** What the settings screen tests share: the app's context, its preferences, and finding rows by label. */
internal object SettingsTestSupport {
    val context: Context get() = ApplicationProvider.getApplicationContext()

    /** The preferences file the screens write to, emptied so each test starts from the defaults. */
    fun freshPreferences(): SharedPreferences =
        context.appSharedPreferences.also { it.edit().clear().commit() }

    fun string(@StringRes id: Int): String = context.getString(id)
}

/** The row labelled [label], scrolled into view, as the settings screens scroll. */
internal fun ComposeContentTestRule.row(@StringRes label: Int): SemanticsNodeInteraction =
    onNodeWithText(SettingsTestSupport.string(label)).performScrollTo()

/** Taps the row labelled [label] and lets the screen settle. */
internal fun ComposeContentTestRule.tapRow(@StringRes label: Int) {
    row(label).performClick()
    waitForIdle()
}
