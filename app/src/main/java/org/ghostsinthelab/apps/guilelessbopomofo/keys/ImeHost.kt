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

package org.ghostsinthelab.apps.guilelessbopomofo.keys

import android.content.Context
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingBridge
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeDispatcher
import org.ghostsinthelab.apps.guilelessbopomofo.utils.Vibratable

/**
 * What a key acts through: the input method, which carries out the actions a key asks
 * for, and its Android [context], for haptics, toasts and preferences.
 */
interface ImeHost : ImeDispatcher {
    val context: Context

    /** How strongly the character keys vibrate, as the user set it. */
    val hapticFeedbackStrength: Int get() = Vibratable.VibrationStrength.NORMAL.strength

    /**
     * Whether libchewing is there to type through. It is not if it failed to start, and then
     * nothing may call into it: the keys fall back to typing straight into the text field,
     * or do nothing.
     */
    val isChewingConnected: Boolean get() = ChewingBridge.chewing.context != 0L
}
