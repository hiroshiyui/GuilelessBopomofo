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

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Test

class NumberFieldModeTest {
    private var mode = ChiEngMode.CHINESE.mode
    private val numberFieldMode = NumberFieldMode(currentMode = { mode }, setMode = { mode = it })

    private val text = InputType.TYPE_CLASS_TEXT
    private val number = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
    private val phone = InputType.TYPE_CLASS_PHONE

    @Test
    fun aNumberField_typesAlphanumerically() {
        numberFieldMode.onStartInput(number)
        assertEquals(ChiEngMode.SYMBOL.mode, mode)
    }

    @Test
    fun aPhoneField_typesAlphanumerically() {
        numberFieldMode.onStartInput(phone)
        assertEquals(ChiEngMode.SYMBOL.mode, mode)
    }

    @Test
    fun theNextTextField_getsTheModeTheUserHad() {
        numberFieldMode.onStartInput(phone)
        numberFieldMode.onStartInput(text)
        assertEquals(ChiEngMode.CHINESE.mode, mode)
    }

    @Test
    fun aRunOfNumberFields_stillGivesBackTheModeFromBeforeTheFirst() {
        numberFieldMode.onStartInput(number)
        numberFieldMode.onStartInput(phone)
        numberFieldMode.onStartInput(text)
        assertEquals(ChiEngMode.CHINESE.mode, mode)
    }

    @Test
    fun textFields_leaveTheUsersModeAlone() {
        mode = ChiEngMode.SYMBOL.mode
        numberFieldMode.onStartInput(text)
        numberFieldMode.onStartInput(null)
        assertEquals(ChiEngMode.SYMBOL.mode, mode)
        mode = ChiEngMode.CHINESE.mode
        numberFieldMode.onStartInput(text)
        assertEquals(ChiEngMode.CHINESE.mode, mode)
    }

    @Test
    fun theModeIsGivenBackOnlyOnce() {
        numberFieldMode.onStartInput(number)
        numberFieldMode.onStartInput(text)
        // the user switches to English in the text field, and it stays so in the next one
        mode = ChiEngMode.SYMBOL.mode
        numberFieldMode.onStartInput(text)
        assertEquals(ChiEngMode.SYMBOL.mode, mode)
    }
}
