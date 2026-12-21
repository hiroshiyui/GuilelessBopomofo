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

package org.ghostsinthelab.apps.guilelessbopomofo

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Characters outside the BMP, which take two UTF-16 units, have readings like any other. */
@RunWith(AndroidJUnit4::class)
class BopomofoLookupRareCharacterTest {
    @Before
    fun setUp() = BopomofoLookup.init(ApplicationProvider.getApplicationContext())

    @Test
    fun aCharacterOutsideTheBmp_isFound() {
        assertEquals(listOf("ㄅㄣ"), BopomofoLookup.generateCombinations("𩣺"))
    }

    @Test
    fun aPhraseWithOne_hasASyllableForEachCharacter() {
        assertEquals(listOf("ㄅㄣ ㄇㄚˇ"), BopomofoLookup.generateCombinations("𩣺馬"))
    }
}
