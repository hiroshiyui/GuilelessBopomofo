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

package org.ghostsinthelab.apps.guilelessbopomofo.keys.virtual

import org.ghostsinthelab.apps.guilelessbopomofo.ChewingUtil
import org.ghostsinthelab.apps.guilelessbopomofo.enums.Layout
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeAction
import org.ghostsinthelab.apps.guilelessbopomofo.keys.ImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.keys.VirtualKey
import org.ghostsinthelab.apps.guilelessbopomofo.utils.Vibratable

/** The punctuation key: a tap types `，` or `,`, a long press opens the frequently used symbols. */
object PunctuationFunctionKey : VirtualKey {
    override val detectsLongPress: Boolean = true

    override fun onDown(host: ImeHost) {
        performVibration(host.context, Vibratable.VibrationStrength.NORMAL)
    }

    override fun onTap(host: ImeHost) {
        if (!host.isChewingConnected) return
        ChewingUtil.handleShiftComma()
        host.dispatch(ImeAction.UpdateBufferViews)
    }

    override fun onLongPress(host: ImeHost) {
        performVibration(host.context, Vibratable.VibrationStrength.STRONG)
        if (!host.isChewingConnected) return
        ChewingUtil.openFrequentlyUsedCandidates()
        host.dispatch(ImeAction.SwitchToLayout(Layout.CANDIDATES))
    }
}
