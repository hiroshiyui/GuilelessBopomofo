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

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextFieldTrackerTest {
    // InputType.TYPE_CLASS_TEXT and TYPE_CLASS_NUMBER, spelled out: android.text is a stub here
    private val textField = TextFieldTracker.Field(
        packageName = "org.example.app", fieldId = 7, fieldName = null,
        inputType = 0x00000001, imeOptions = 0, privateImeOptions = null, hintText = "Message",
    )
    private val numberField = textField.copy(inputType = 0x00000002, hintText = "Amount")

    private fun trackerTypingIn(field: TextFieldTracker.Field, selection: Int = 5) = TextFieldTracker().apply {
        onStartInput(field, selection, selection, restarting = false)
    }

    @Test
    fun theFirstField_isANewOne() {
        assertTrue(TextFieldTracker().onStartInput(textField, 0, 0, restarting = false))
    }

    @Test
    fun aFreshStart_isAlwaysAnotherField_evenWithTheSameLooks() {
        assertTrue(trackerTypingIn(textField).onStartInput(textField, 5, 5, restarting = false))
    }

    @Test
    fun theSameFieldRestarted_withTheSelectionWhereItWas_isTheSameField() {
        assertFalse(trackerTypingIn(textField).onStartInput(textField, 5, 5, restarting = true))
    }

    @Test
    fun theSameFieldRestarted_afterItsSelectionMovedThere_isTheSameField() {
        val tracker = trackerTypingIn(textField)
        tracker.onSelectionUpdated(9, 9)
        assertFalse(tracker.onStartInput(textField, 9, 9, restarting = true))
    }

    @Test
    fun aRestartIntoAFieldThatLooksDifferent_isAnotherField() {
        // moving from a text field to a number field of the same screen, as Compose does it
        assertTrue(trackerTypingIn(textField).onStartInput(numberField, 0, 0, restarting = true))
    }

    @Test
    fun aRestartIntoALookAlikeField_withTheSelectionElsewhere_isAnotherField() {
        assertTrue(trackerTypingIn(textField).onStartInput(textField, 0, 0, restarting = true))
    }

    @Test
    fun aFieldThatDoesNotTellItsSelection_isJudgedByItsLooksAlone() {
        val tracker = trackerTypingIn(textField, selection = -1)
        assertFalse(tracker.onStartInput(textField, -1, -1, restarting = true))
        assertTrue(tracker.onStartInput(numberField, -1, -1, restarting = true))
    }

    @Test
    fun goingBackToTheFirstField_isAnotherFieldAgain() {
        val tracker = trackerTypingIn(textField)
        tracker.onStartInput(numberField, 0, 0, restarting = true)
        assertTrue(tracker.onStartInput(textField, 5, 5, restarting = true))
    }
}
