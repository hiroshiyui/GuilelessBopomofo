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

import android.view.KeyEvent

/** Extra questions to ask a [KeyEvent]; implemented by whoever handles them. */
interface KeyEventExtension {
    /**
     * Whether the key is one of the numeric keypad's printing keys, which type past libchewing:
     * a keypad `.` is a decimal point, never a Chinese full stop. Its Enter is left to Enter.
     */
    fun KeyEvent.isNumPadKey(): Boolean = this.keyCode in NUM_PAD_PRINTING_KEYS
}

// The keypad's digits and operators run from NUMPAD_0 to NUMPAD_RIGHT_PAREN, Enter among them.
private val NUM_PAD_PRINTING_KEYS: Set<Int> =
    (KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_RIGHT_PAREN).toSet() - KeyEvent.KEYCODE_NUMPAD_ENTER