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
import android.view.KeyEvent
import android.view.KeyEvent.ACTION_DOWN
import android.view.KeyEvent.ACTION_UP
import android.view.inputmethod.InputConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingBridge
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingTestSetup
import org.ghostsinthelab.apps.guilelessbopomofo.ChiEngMode
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.APP_SHARED_PREFERENCES
import org.ghostsinthelab.apps.guilelessbopomofo.KeyboardController
import org.ghostsinthelab.apps.guilelessbopomofo.RecordingImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.RecordingInputConnection
import org.ghostsinthelab.apps.guilelessbopomofo.enums.Layout
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeAction
import org.ghostsinthelab.apps.guilelessbopomofo.keys.physical.PhysicalKeyInput
import org.ghostsinthelab.apps.guilelessbopomofo.keys.physical.PhysicalKeyboard
import org.ghostsinthelab.apps.guilelessbopomofo.keys.virtual.ShiftKey
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.ImeUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhysicalKeyInputInstrumentedTest {
    private val appContext = InstrumentationRegistry.getInstrumentation().targetContext

    private class FakeEditor(private val textField: RecordingInputConnection) : PhysicalKeyInput.Editor {
        override var isInputViewShown = true
        override val inputConnection: InputConnection get() = textField.connection
        var hidden = false
        var keyboardDetected = false
        var pickerShown = false
        val sentToField = mutableListOf<KeyEvent>()
        override fun hideKeyboard() { hidden = true }
        override fun physicalKeyboardDetected() { keyboardDetected = true }
        override fun showInputMethodPicker() { pickerShown = true }
        override fun sendKeyEventToField(event: KeyEvent) { sentToField += event }
    }

    private val host = RecordingImeHost(appContext)
    private val field = RecordingInputConnection()
    private val editor = FakeEditor(field)
    private val uiState = ImeUiState()
    private val physicalKeyboard = PhysicalKeyboard()
    private lateinit var keyboardController: KeyboardController
    private lateinit var input: PhysicalKeyInput

    @Before
    fun setUp() {
        ChewingTestSetup.connect(appContext)
        ChewingBridge.chewing.setChiEngMode(ChiEngMode.CHINESE.mode)
        val preferences = appContext.getSharedPreferences(APP_SHARED_PREFERENCES, Context.MODE_PRIVATE)
        keyboardController = KeyboardController(uiState, preferences, physicalKeyboard, host)
        input = PhysicalKeyInput(host, uiState, keyboardController, physicalKeyboard, editor)
    }

    @After
    fun tearDown() {
        ChewingBridge.chewing.delete()
    }

    private fun down(keyCode: Int, metaState: Int = 0) = KeyEvent(0, 0, ACTION_DOWN, keyCode, 0, metaState)
    private fun up(keyCode: Int) = KeyEvent(0, 0, ACTION_UP, keyCode, 0, 0)
    private fun onMain(block: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    @Test
    fun aPrintingKey_typesIntoLibchewing_andAsksForTheBuffersToBeShown() {
        var handled = false
        onMain { handled = input.onKeyDown(KeyEvent.KEYCODE_J, down(KeyEvent.KEYCODE_J)) }
        assertTrue(handled)
        // 'j' is ㄨ on the Dachen layout, and sits in the Bopomofo buffer now
        assertTrue(ChewingBridge.chewing.bopomofoStringStatic().isNotEmpty())
        assertEquals(
            listOf<ImeAction>(ImeAction.UpdateBufferViews, ImeAction.UpdateCursorPosition),
            host.actions.filter { it is ImeAction.UpdateBufferViews || it is ImeAction.UpdateCursorPosition },
        )
    }

    @Test
    fun theFirstPrintingKey_tellsOfThePhysicalKeyboard() {
        assertFalse(physicalKeyboard.isPresent)
        onMain { input.onKeyDown(KeyEvent.KEYCODE_J, down(KeyEvent.KEYCODE_J)) }
        assertTrue(physicalKeyboard.isPresent)
        assertTrue(editor.keyboardDetected)
    }

    @Test
    fun withThePhysicalKeyboardPresent_aPrintingKeyBringsUpTheCompactLayout() {
        physicalKeyboard.isPresent = true
        onMain {
            keyboardController.switchToLayout(Layout.MAIN)
            input.onKeyDown(KeyEvent.KEYCODE_J, down(KeyEvent.KEYCODE_J))
        }
        assertEquals(Layout.COMPACT, keyboardController.currentLayout)
    }

    @Test
    fun back_hidesTheKeyboard_andIsLeftToAndroid() {
        var handled = true
        onMain { handled = input.onKeyDown(KeyEvent.KEYCODE_BACK, down(KeyEvent.KEYCODE_BACK)) }
        assertFalse(handled)
        assertTrue(editor.hidden)
    }

    @Test
    fun whileTheInputViewIsHidden_nothingIsTaken() {
        editor.isInputViewShown = false
        var handled = true
        onMain { handled = input.onKeyDown(KeyEvent.KEYCODE_J, down(KeyEvent.KEYCODE_J)) }
        assertFalse(handled)
        assertEquals("", ChewingBridge.chewing.bopomofoStringStatic())
        assertEquals(emptyList<ImeAction>(), host.actions)
    }

    @Test
    fun aFunctionKeyWithAHandler_isTaken() {
        var handled = false
        onMain { handled = input.onKeyDown(KeyEvent.KEYCODE_DEL, down(KeyEvent.KEYCODE_DEL)) }
        assertTrue(handled)
        // nothing in the buffers, so Backspace goes to the text field
        assertEquals(listOf<ImeAction>(ImeAction.SendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)), host.actions)
    }

    @Test
    fun aKeyNobodyAnswers_isLeftToAndroid_downAndUp() {
        var down = true
        var up = true
        onMain {
            down = input.onKeyDown(KeyEvent.KEYCODE_FORWARD_DEL, down(KeyEvent.KEYCODE_FORWARD_DEL))
            up = input.onKeyUp(KeyEvent.KEYCODE_FORWARD_DEL, up(KeyEvent.KEYCODE_FORWARD_DEL))
        }
        assertFalse(down)
        assertFalse(up)
        // Android hands it to the text field itself; sending it too would act twice
        assertEquals(emptyList<KeyEvent>(), field.sentKeyEvents)
    }

    @Test
    fun ctrlCutCopyPaste_areLeftToAndroid_downAndUp() {
        for (keyCode in listOf(KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_V)) {
            var down = true
            var up = true
            onMain {
                down = input.onKeyDown(keyCode, down(keyCode, KeyEvent.META_CTRL_ON))
                up = input.onKeyUp(keyCode, up(keyCode))
            }
            assertFalse(down)
            assertFalse(up)
        }
        // the app answers them itself, a terminal with its own Ctrl-C say: nothing done for it
        assertEquals(emptyList<Int>(), field.contextMenuActions)
        assertEquals(emptyList<KeyEvent>(), field.sentKeyEvents)
        assertEquals("", ChewingBridge.chewing.bopomofoStringStatic())
    }

    @Test
    fun aCtrlShortcut_commitsThePreEditBufferFirst() {
        var down = true
        onMain {
            // ㄨˇ: 五 or the like in the pre-edit buffer
            input.onKeyDown(KeyEvent.KEYCODE_J, down(KeyEvent.KEYCODE_J))
            input.onKeyDown(KeyEvent.KEYCODE_3, down(KeyEvent.KEYCODE_3))
            down = input.onKeyDown(KeyEvent.KEYCODE_V, down(KeyEvent.KEYCODE_V, KeyEvent.META_CTRL_ON))
        }
        assertFalse(down)
        // in the text field ahead of the paste, rather than left behind to land after it
        assertEquals(0, ChewingBridge.chewing.bufferLen())
    }

    @Test
    fun altI_showsTheInputMethodPicker() {
        onMain { input.onKeyDown(KeyEvent.KEYCODE_I, down(KeyEvent.KEYCODE_I, KeyEvent.META_ALT_ON)) }
        assertTrue(editor.pickerShown)
        assertEquals("", ChewingBridge.chewing.bopomofoStringStatic())
    }

    @Test
    fun aNumpadKey_goesStraightToTheTextField_downAndUp() {
        onMain {
            input.onKeyDown(KeyEvent.KEYCODE_NUMPAD_5, down(KeyEvent.KEYCODE_NUMPAD_5))
            input.onKeyUp(KeyEvent.KEYCODE_NUMPAD_5, up(KeyEvent.KEYCODE_NUMPAD_5))
        }
        assertEquals(
            listOf(KeyEvent.KEYCODE_NUMPAD_5 to ACTION_DOWN, KeyEvent.KEYCODE_NUMPAD_5 to ACTION_UP),
            editor.sentToField.map { it.keyCode to it.action },
        )
        assertEquals("", ChewingBridge.chewing.bopomofoStringStatic())
    }

    @Test
    fun aNumpadKey_commitsThePreEditBufferFirst() {
        onMain {
            // ㄨˇ: 五 or the like in the pre-edit buffer
            input.onKeyDown(KeyEvent.KEYCODE_J, down(KeyEvent.KEYCODE_J))
            input.onKeyDown(KeyEvent.KEYCODE_3, down(KeyEvent.KEYCODE_3))
            input.onKeyDown(KeyEvent.KEYCODE_NUMPAD_5, down(KeyEvent.KEYCODE_NUMPAD_5))
        }
        assertEquals(0, ChewingBridge.chewing.bufferLen())
        assertEquals(listOf(KeyEvent.KEYCODE_NUMPAD_5), editor.sentToField.map { it.keyCode })
    }

    @Test
    fun graveInChineseMode_opensTheSymbols() {
        onMain { input.onKeyDown(KeyEvent.KEYCODE_GRAVE, down(KeyEvent.KEYCODE_GRAVE)) }
        // the symbol picker shows its symbols as candidates
        assertTrue(keyboardController.currentLayout == Layout.SYMBOLS || keyboardController.currentLayout == Layout.CANDIDATES)
        assertFalse(keyboardController.isDismissible)
    }

    @Test
    fun aPrintingKeyUp_isTaken_butBackIsNot() {
        var printing = false
        var back = true
        onMain {
            input.onKeyDown(KeyEvent.KEYCODE_J, down(KeyEvent.KEYCODE_J))
            printing = input.onKeyUp(KeyEvent.KEYCODE_J, up(KeyEvent.KEYCODE_J))
            back = input.onKeyUp(KeyEvent.KEYCODE_BACK, up(KeyEvent.KEYCODE_BACK))
        }
        assertTrue(printing)
        assertFalse(back)
    }

    @Test
    fun theOnScreenShift_typesAShiftedCharacter_withoutHoldingShiftInTheTextField() {
        ChewingBridge.chewing.setChiEngMode(ChiEngMode.SYMBOL.mode)
        uiState.shiftKeyState = ShiftKey.ShiftKeyState.HOLD
        onMain { input.onPrintingKeyDown(KeyEvent(ACTION_DOWN, KeyEvent.KEYCODE_A)) }
        assertEquals(emptyList<KeyEvent>(), field.sentKeyEvents)
    }

    @Test
    fun aKeyUpWhoseDownWasTaken_isTaken_evenOnceTheInputViewIsGone() {
        var up = false
        onMain {
            input.onKeyDown(KeyEvent.KEYCODE_ESCAPE, down(KeyEvent.KEYCODE_ESCAPE))
            editor.isInputViewShown = false
            up = input.onKeyUp(KeyEvent.KEYCODE_ESCAPE, up(KeyEvent.KEYCODE_ESCAPE))
        }
        assertTrue(up)
    }
}
