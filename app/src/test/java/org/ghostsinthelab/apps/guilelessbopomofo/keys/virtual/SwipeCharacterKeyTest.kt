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

import android.content.Context
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeAction
import org.ghostsinthelab.apps.guilelessbopomofo.keys.ImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.keys.SwipeDirection
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.BopomofoGlyph
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.CompactDachenKeypad
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.SwipeKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeCharacterKeyTest {
    // Taps and swipes need nothing of Android: only the vibration on the way down does.
    private class RecordingHost : ImeHost {
        val actions = mutableListOf<ImeAction>()
        override val context: Context get() = error("a tap or a swipe should not need a Context")
        override fun dispatch(action: ImeAction) {
            actions += action
        }
    }

    private val host = RecordingHost()

    // the 1 key: ㄅ, ㄆ up, ㄇ right, ㄈ left, and nothing down
    private val oneKey = SwipeCharacterKey(CompactDachenKeypad.rows[0][0])

    private fun typed(glyph: BopomofoGlyph) = ImeAction.PrintingKeyDown(glyph.dachenKeyCode)

    @Test
    fun theKey_watchesForSwipes() {
        assertTrue(oneKey.detectsSwipes)
    }

    @Test
    fun aTap_typesTheTapSymbol_asTheDachenKeyCarryingIt() {
        oneKey.onTap(host)
        assertEquals(listOf(typed(BopomofoGlyph.B)), host.actions)
        assertEquals("KEYCODE_1", (host.actions.single() as ImeAction.PrintingKeyDown).keyCodeString)
    }

    @Test
    fun eachSwipe_typesTheSymbolThatWay() {
        oneKey.onSwipe(host, SwipeDirection.UP)
        oneKey.onSwipe(host, SwipeDirection.RIGHT)
        oneKey.onSwipe(host, SwipeDirection.LEFT)
        assertEquals(listOf(typed(BopomofoGlyph.P), typed(BopomofoGlyph.M), typed(BopomofoGlyph.F)), host.actions)
    }

    @Test
    fun aSwipeWayWithNoSymbol_typesNothing() {
        oneKey.onSwipe(host, SwipeDirection.DOWN)
        assertEquals(emptyList<ImeAction>(), host.actions)
    }

    @Test
    fun theOnlyKeyWithADownSwipe_typesErThatWay() {
        val anKey = SwipeCharacterKey(SwipeKeySpec(BopomofoGlyph.AN, down = BopomofoGlyph.ER))
        anKey.onSwipe(host, SwipeDirection.DOWN)
        assertEquals(listOf(typed(BopomofoGlyph.ER)), host.actions)
    }

    @Test
    fun everySymbolOnTheKeypad_canBeTypedByATapOrASwipe() {
        CompactDachenKeypad.rows.flatten().forEach { spec ->
            val key = SwipeCharacterKey(spec)
            key.onTap(host)
            SwipeDirection.entries.forEach { key.onSwipe(host, it) }
        }
        assertEquals(BopomofoGlyph.entries.map(::typed).toSet(), host.actions.toSet())
        assertEquals("each symbol typed once", BopomofoGlyph.entries.size, host.actions.size)
    }
}
