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

package org.ghostsinthelab.apps.guilelessbopomofo.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VibratableTest {
    @Test
    fun theStrengths_growFromLightToStrong_withinAVibratorsAmplitudes() {
        val strengths = Vibratable.VibrationStrength.entries.map { it.strength }
        assertEquals(listOf(25, 50, 100), strengths)
        // VibrationEffect takes amplitudes from 1 to 255
        assertTrue(strengths.all { it in 1..255 })
    }

    @Test
    fun aKeyPress_vibratesForFiftyMilliseconds_unlessTheKeySaysOtherwise() {
        assertEquals(50L, Haptics.vibrationMilliSeconds)
        val longer = object : Vibratable {
            override val vibrationMilliSeconds: Long get() = 80
        }
        assertEquals(80L, longer.vibrationMilliSeconds)
    }
}
