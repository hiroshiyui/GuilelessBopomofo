/*
 * Guileless Bopomofo
 * Copyright (C) 2025.  YOU, Hui-Hong <hiroshi@miyabi-hiroshi.com>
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

import org.ghostsinthelab.apps.guilelessbopomofo.enums.SelectionKeys
import org.junit.Assert.assertEquals
import org.junit.Test

class ChewingSettingsTest {

    @Test
    fun selectionKeysFor_readsEveryStoredSet() {
        SelectionKeys.entries.forEach { entry ->
            assertEquals(entry, ChewingSettings.selectionKeysFor(entry.set))
        }
    }

    @Test
    fun selectionKeysFor_fallsBackToTheNumberRow() {
        assertEquals(SelectionKeys.NUMBER_ROW, ChewingSettings.selectionKeysFor("NO_SUCH_ROW"))
        assertEquals(SelectionKeys.NUMBER_ROW, ChewingSettings.selectionKeysFor(null))
    }
}
