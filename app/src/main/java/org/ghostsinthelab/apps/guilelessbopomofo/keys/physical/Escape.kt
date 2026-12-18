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

package org.ghostsinthelab.apps.guilelessbopomofo.keys.physical

import android.view.KeyEvent
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeAction
import org.ghostsinthelab.apps.guilelessbopomofo.keys.ImeHost

/**
 * Escape: steps out of the candidates or the symbols; on the main keyboard libchewing answers
 * it while anything is being typed, and with nothing typed it puts the keyboard away.
 */
class Escape : PhysicalKeyHandler {
    override fun onKeyDown(
        host: ImeHost,
        keyCode: Int,
        event: KeyEvent?,
    ): Boolean {
        host.dispatch(ImeAction.StepBack)
        host.dispatch(ImeAction.UpdateCursorPosition)
        return true
    }
}