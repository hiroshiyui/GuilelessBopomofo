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

/**
 * Tells a text field newly started from the one being typed in all along. Android only says
 * that a field was left when the next one is in another window: moving between the fields of
 * one screen, Compose's say, merely restarts input, just as an app does to the very same
 * field when it changes its input type. A restart is taken for the same field only when the
 * field describes itself exactly as before and its selection is where it was last seen;
 * since what is being typed waits in the pre-edit buffer rather than in the field, the
 * field's selection does not move while it is typed.
 */
class TextFieldTracker {

    /** All a text field says of itself when input starts in it, as an EditorInfo has it. */
    data class Field(
        val packageName: String?,
        val fieldId: Int,
        val fieldName: String?,
        val inputType: Int,
        val imeOptions: Int,
        val privateImeOptions: String?,
        val hintText: String?,
    )

    private var current: Field? = null
    private var selectionStart = UNKNOWN_SELECTION
    private var selectionEnd = UNKNOWN_SELECTION

    /**
     * Input started in [field], with its selection from [selStart] to [selEnd] (negative if
     * the field does not say), [restarting] it if Android says so.
     *
     * @return whether it is another field than the one typed in so far.
     */
    fun onStartInput(field: Field, selStart: Int, selEnd: Int, restarting: Boolean): Boolean {
        val selectionKnown = selStart >= 0 && selectionStart >= 0
        val selectionMoved = selectionKnown && (selStart != selectionStart || selEnd != selectionEnd)
        val isAnotherField = !restarting || field != current || selectionMoved
        current = field
        selectionStart = selStart
        selectionEnd = selEnd
        return isAnotherField
    }

    /** The selection in the current field moved, to [selStart] to [selEnd]. */
    fun onSelectionUpdated(selStart: Int, selEnd: Int) {
        selectionStart = selStart
        selectionEnd = selEnd
    }

    private companion object {
        const val UNKNOWN_SELECTION = -1
    }
}
