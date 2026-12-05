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

package org.ghostsinthelab.apps.guilelessbopomofo.prediction

import android.text.InputType
import android.view.inputmethod.EditorInfo
import java.util.Locale

/** Pure text helpers for English prediction: finding words around the cursor, matching case, and which fields want suggestions. */
object EnglishWords {
    private const val APOSTROPHE = '\''
    private const val SPACE = ' '

    private fun Char.isWordChar(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this == APOSTROPHE

    /**
     * The English word the cursor sits at the end of, or an empty string if there is none.
     * Anything else, a Han character say, ends it, and so do quotes in front of it:
     * `我喜歡Andr` gives `Andr`, `'hel` gives `hel`.
     */
    fun trailingWord(textBeforeCursor: CharSequence): String =
        textBeforeCursor.substring(trailingWordStart(textBeforeCursor)).trimStart(APOSTROPHE)

    /**
     * The English word before the one the cursor sits at the end of, when only spaces part
     * them, or an empty string otherwise: `What's ` and `What's u` give `What's`, but
     * `end. `, `我喜歡 ` and a new line give nothing, as a new sentence starts there.
     */
    fun previousWord(textBeforeCursor: CharSequence): String {
        val beforeTrailingWord = textBeforeCursor.subSequence(0, trailingWordStart(textBeforeCursor))
        val beforeSpaces = beforeTrailingWord.trimEnd { it == SPACE }
        if (beforeSpaces.length == beforeTrailingWord.length) return ""
        return trailingWord(beforeSpaces)
    }

    private fun trailingWordStart(text: CharSequence): Int = text.indexOfLast { !it.isWordChar() } + 1

    /**
     * Whether [committed] opens with a mark that closes up against the word before it, so
     * that the space a chosen suggestion came with should go: `word,` not `word ,`.
     */
    fun closesUpToPreviousWord(committed: CharSequence): Boolean =
        committed.isNotEmpty() && committed[0] in CLOSING_PUNCTUATION

    // No double quote: after a chosen word one is as likely to open a quotation as to close it.
    private const val CLOSING_PUNCTUATION = ",.!?;:)]}'"

    /**
     * Writes [word] the way [prefix] was typed: `TH` makes it all capitals, `Th` capitalizes
     * it, and anything else, nothing typed yet included, leaves it as the dictionary spells it,
     * so that `i` still gives `I`.
     */
    fun matchCase(word: String, prefix: String): String = when {
        prefix.isEmpty() -> word
        prefix.length > 1 && prefix.none { it.isLowerCase() } -> word.uppercase(Locale.ROOT)
        prefix.first().isUpperCase() -> word.replaceFirstChar { it.uppercaseChar() }
        else -> word
    }

    /**
     * Whether a text field of the given input type wants word suggestions at all: plain text
     * fields do, unless they hold a password or have asked not to get any.
     */
    fun fieldAllowsSuggestions(inputType: Int): Boolean {
        if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
        if (inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0) return false
        return !isPasswordField(inputType)
    }

    /**
     * Whether the choices made in a text field may be learned: only where suggestions are
     * welcome, and never where the app asks for incognito typing, a private browser tab say.
     */
    fun fieldAllowsLearning(inputType: Int, imeOptions: Int): Boolean =
        fieldAllowsSuggestions(inputType) && imeOptions and NO_PERSONALIZED_LEARNING == 0

    // A compile-time constant from API 26 on, inlined, so it is safe to test against on older
    // versions too, where apps simply never set it.
    @Suppress("InlinedApi")
    private const val NO_PERSONALIZED_LEARNING = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING

    /** Whether a text field of the given input type holds a password. */
    fun isPasswordField(inputType: Int): Boolean =
        inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT &&
            inputType and InputType.TYPE_MASK_VARIATION in PASSWORD_VARIATIONS

    private val PASSWORD_VARIATIONS = setOf(
        InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
    )
}
