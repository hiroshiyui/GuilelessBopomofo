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

package org.ghostsinthelab.apps.guilelessbopomofo.ui.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The pre-edit buffer's cursor counts characters as libchewing does, in grapheme clusters;
 * its text counts UTF-16 units (GitHub issue #11).
 */
class PreEditIndexTest {
    // 𠮷 is outside the BMP: one character, two UTF-16 units.
    private val text = "𠮷好"

    // 👨‍👩‍👧 is three emoji joined by ZWJs: one character, eight UTF-16 units.
    private val mixed = "測${FAMILY}試"

    // Lays each UTF-16 unit out 10 px wide, left to right, so a long emoji is drawn wide.
    private val ltr: (Int) -> Float = { it * UNIT_WIDTH }

    @Test
    fun character_mapsToAllOfItsUtf16Units() {
        assertEquals(0..1, text.utf16RangeOfCharacter(0))
        assertEquals(2..2, text.utf16RangeOfCharacter(1))
        assertNull(text.utf16RangeOfCharacter(2))
        assertNull(text.utf16RangeOfCharacter(-1))
    }

    @Test
    fun bmpText_isOneUnitPerCharacter() {
        assertEquals(1..1, "你好".utf16RangeOfCharacter(1))
        assertEquals(2, "你好".characterCount())
    }

    @Test
    fun anEmojiOfManyScalars_isOneCharacter() {
        for (emoji in EMOJI) {
            assertEquals(emoji, 1, emoji.characterCount())
            assertEquals(emoji, 3, "測${emoji}試".characterCount())
            assertEquals(emoji, 1 until 1 + emoji.length, "測${emoji}試".utf16RangeOfCharacter(1))
            assertEquals(emoji, 1 + emoji.length..1 + emoji.length, "測${emoji}試".utf16RangeOfCharacter(2))
        }
    }

    @Test
    fun aTouchAnywhereOnAnEmoji_landsOnIt() {
        val emojiEnd = 1 + FAMILY.length
        for (x in listOf(UNIT_WIDTH, emojiEnd * UNIT_WIDTH / 2, emojiEnd * UNIT_WIDTH - 1)) {
            assertEquals("x = $x", 1, mixed.characterIndexAt(x, ltr))
        }
    }

    // A touch near a character's right edge is on that character, not the next one.
    @Test
    fun aTouchOnTheRightHalfOfACharacter_staysOnIt() {
        assertEquals(0, mixed.characterIndexAt(UNIT_WIDTH * 0.9f, ltr))
        assertEquals(2, mixed.characterIndexAt((mixed.length - 0.1f) * UNIT_WIDTH, ltr))
    }

    @Test
    fun aTouchOutsideTheText_landsAtTheNearerEnd() {
        assertEquals(0, mixed.characterIndexAt(-5f, ltr))
        assertEquals("past the end", 3, mixed.characterIndexAt(mixed.length * UNIT_WIDTH + 5f, ltr))
        assertEquals(0, "".characterIndexAt(5f, ltr))
    }

    @Test
    fun rightToLeftText_isHitTestedByItsEdges() {
        val rtl: (Int) -> Float = { (mixed.length - it) * UNIT_WIDTH }
        assertEquals(2, mixed.characterIndexAt(UNIT_WIDTH / 2, rtl))
        assertEquals(1, mixed.characterIndexAt(mixed.length * UNIT_WIDTH / 2, rtl))
    }

    private companion object {
        const val UNIT_WIDTH = 10f
        const val FAMILY = "👨‍👩‍👧" // 👨‍👩‍👧
        val EMOJI = listOf(
            "😀", // 😀
            "👍🏽", // 👍🏽
            "🇹🇼", // 🇹🇼
            FAMILY,
            "❤️", // ❤️
            "1️⃣", // 1️⃣
        )
    }
}
