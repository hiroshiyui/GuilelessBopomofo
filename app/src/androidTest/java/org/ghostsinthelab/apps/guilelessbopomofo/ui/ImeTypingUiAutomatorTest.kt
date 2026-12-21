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
package org.ghostsinthelab.apps.guilelessbopomofo.ui

import org.ghostsinthelab.apps.guilelessbopomofo.FrozenRotation
import android.view.KeyEvent
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingBridge
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingUtil
import org.ghostsinthelab.apps.guilelessbopomofo.ChiEngMode
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ImeDriver.Companion.NUMBER_FIELD
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ImeDriver.Companion.TEXT_FIELD
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.FunctionKey
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.SoftKeyboard
import org.ghostsinthelab.apps.guilelessbopomofo.utils.appSharedPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Typing on the real keyboard, in a real text field: what the user sees, end to end.
 * Needs the phone unlocked, and leaves Guileless Bopomofo enabled as a keyboard.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class ImeTypingUiAutomatorTest {
    @get:Rule(order = FrozenRotation.ORDER)
    val frozenRotation = FrozenRotation()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val driver = ImeDriver(device)
    private val dachen = SoftKeyboard.DACHEN

    @Before
    fun setUp() {
        // the defaults: Dachen keyboard, no IME switch key, Space opens the candidates
        instrumentation.targetContext.appSharedPreferences.edit().clear().commit()
        driver.takeOverInputMethod()
        driver.openTestField()
    }

    @After
    fun tearDown() {
        // the mode outlives the text field: the next test expects to start in Bopomofo
        driver.onMainThread { ChewingBridge.chewing.setChiEngMode(ChiEngMode.CHINESE.mode) }
        driver.closeTestField()
        driver.restoreInputMethod()
    }

    private fun Char.isHan(): Boolean = Character.UnicodeScript.of(code) == Character.UnicodeScript.HAN

    @Test
    fun theDachenKeyboard_comesUpWithAllItsKeys() {
        assertEquals(driver.specKeys(dachen).size, driver.keys().size)
    }

    @Test
    fun bopomofo_showsInTheBuffer_andBackspaceTakesItBack() {
        driver.tapCharacter(dachen, "J") // ㄨ
        assertTrue("ㄨ should be in the Bopomofo buffer", driver.keyboardShows("ㄨ"))
        driver.tapFunction(dachen, FunctionKey.BACKSPACE)
        assertTrue("the buffer should be empty again", driver.keyboardNoLongerShows("ㄨ"))
        assertEquals("", driver.fieldText())
    }

    @Test
    fun shift_isLetGoOf_whenTheKeyboardIsHidden() {
        driver.tapFunction(dachen, FunctionKey.MODE_SWITCH_TO_ENGLISH)
        driver.tapFunction(SoftKeyboard.QWERTY, FunctionKey.SHIFT)
        device.pressBack()
        assertTrue("Back should hide the keyboard", driver.keyboardGone())
        driver.tapField(TEXT_FIELD)
        driver.tapCharacter(SoftKeyboard.QWERTY, "A")
        driver.waitForFieldText("a")
    }

    @Test
    fun aSyllable_convertsToAHanCharacter_andEnterCommitsIt() {
        driver.tapCharacter(dachen, "J") // ㄨ
        driver.tapCharacter(dachen, "I") // ㄛ
        driver.tapCharacter(dachen, "3") // ˇ
        // Which character libchewing picks depends on what it has learned, so only its kind is
        // checked: the Bopomofo is gone from the buffer, and one Han character comes out.
        assertTrue("the syllable should have been converted", driver.keyboardNoLongerShows("ㄨㄛˇ"))
        assertEquals("nothing is committed before Enter", "", driver.fieldText())
        driver.tapFunction(dachen, FunctionKey.ENTER)
        val committed = driver.waitForFieldLength(1)
        assertTrue("$committed should be a Han character", committed.single().isHan())
    }

    @Test
    fun space_opensTheCandidates_andChoosingOnePutsItInTheBuffer() {
        driver.tapCharacter(dachen, "J")
        driver.tapCharacter(dachen, "I")
        driver.tapCharacter(dachen, "3")
        driver.tapFunction(dachen, FunctionKey.SPACE)
        val candidates = driver.waitForCandidates()
        assertTrue("there should be more than one candidate for ㄨㄛˇ", candidates.size > 1)
        // the second one, so that the choice is seen to replace what was converted first
        val chosen = candidates[1]
        val chosenText = requireNotNull(chosen.findObject(By.clazz(TextView::class.java))?.text) { "a candidate without text" }
        chosen.click()
        device.waitForIdle()
        // the candidates are gone, the keys are back, and the choice is in the buffer
        assertEquals(driver.specKeys(dachen).size, driver.keys().size)
        assertTrue(driver.keyboardShows(chosenText))
        driver.tapFunction(dachen, FunctionKey.ENTER)
        driver.waitForFieldText(chosenText)
    }

    @Test
    fun theModeKey_switchesToEnglish_whichTypesStraightIntoTheField() {
        driver.tapFunction(dachen, FunctionKey.MODE_SWITCH_TO_ENGLISH)
        device.waitForIdle()
        assertEquals(driver.specKeys(SoftKeyboard.QWERTY).size, driver.keys().size)
        driver.tapCharacter(SoftKeyboard.QWERTY, "A")
        driver.waitForFieldText("a")
        // and back again
        driver.tapFunction(SoftKeyboard.QWERTY, FunctionKey.MODE_SWITCH_TO_BOPOMOFO)
        device.waitForIdle()
        assertEquals(driver.specKeys(dachen).size, driver.keys().size)
    }

    // ========== Leaving a text field ==========

    /** Types ㄨㄛˇ, which converts, and ㄅ after it, left in the Bopomofo buffer: nothing committed yet. */
    private fun typeWithoutCommitting() {
        driver.tapCharacter(dachen, "J") // ㄨ
        driver.tapCharacter(dachen, "I") // ㄛ
        driver.tapCharacter(dachen, "3") // ˇ
        driver.tapCharacter(dachen, "1") // ㄅ
        assertTrue("ㄅ should be in the Bopomofo buffer", driver.keyboardShows("ㄅ"))
        assertTrue("something should wait in the buffers", driver.onMainThread { ChewingUtil.anyBufferIsNotEmpty() })
        assertEquals("nothing is committed yet", "", driver.fieldText(TEXT_FIELD))
    }

    private fun buffersAreEmpty(): Boolean = driver.waitOnMainThreadFor { !ChewingUtil.anyBufferIsNotEmpty() }

    @Test
    fun movingToAnotherField_dropsWhatWasBeingTyped_ratherThanTypingItThere() {
        typeWithoutCommitting()
        driver.tapField(NUMBER_FIELD)
        // a key typed in the second field, and Enter, bring in only that key
        driver.tapCharacter(SoftKeyboard.QWERTY, "1")
        driver.tapFunction(SoftKeyboard.QWERTY, FunctionKey.ENTER)
        device.waitForIdle()
        val leftOver = driver.onMainThread {
            ChewingBridge.chewing.bufferStringStatic() + "|" + ChewingBridge.chewing.bopomofoStringStatic()
        }
        assertEquals(
            "the second field should hold only the 1 typed there (buffers: $leftOver)",
            "1", driver.fieldText(NUMBER_FIELD),
        )
        assertEquals("the first field never gets what was being typed for it", "", driver.fieldText(TEXT_FIELD))
        assertTrue("the buffers should be empty (have $leftOver)", buffersAreEmpty())
    }

    @Test
    fun comingBackToTheFirstField_findsNothingLeftOverToCommit() {
        typeWithoutCommitting()
        driver.tapField(NUMBER_FIELD)
        driver.tapField(TEXT_FIELD)
        assertTrue(buffersAreEmpty())
        // With the buffers empty, Enter is the text field's own: a line break, and no Han
        // character that was waiting from before.
        driver.tapFunction(dachen, FunctionKey.ENTER)
        device.waitForIdle()
        val texts = listOf(driver.fieldText(TEXT_FIELD), driver.fieldText(NUMBER_FIELD))
        assertFalse("nothing typed before may come out, have $texts", texts.any { text -> text.any { it.isHan() || it == 'ㄅ' } })
    }

    @Test
    fun leavingTheApp_dropsWhatWasBeingTyped() {
        typeWithoutCommitting()
        device.pressHome()
        assertTrue("the keyboard should go with the app", driver.keyboardGone())
        assertTrue("the buffers should be emptied as the field is left", buffersAreEmpty())
        // back in a fresh test screen, Enter has nothing waiting from before to commit
        driver.openTestField()
        assertTrue(buffersAreEmpty())
        driver.tapFunction(dachen, FunctionKey.ENTER)
        device.waitForIdle()
        val text = driver.fieldText(TEXT_FIELD)
        assertFalse("nothing typed before may come out, have '$text'", text.any { it.isHan() || it == 'ㄅ' })
    }

    // ========== Number fields ==========

    @Test
    fun aNumberField_typesAlphanumerically_andAPlainFieldAfterItIsChineseAgain() {
        assertEquals(ChiEngMode.CHINESE.mode, driver.onMainThread { ChewingBridge.chewing.getChiEngMode() })
        driver.tapField(NUMBER_FIELD)
        assertTrue(
            "a number field should switch to alphanumerical mode",
            driver.waitOnMainThreadFor { ChewingBridge.chewing.getChiEngMode() == ChiEngMode.SYMBOL.mode },
        )
        assertTrue("the QWERTY keyboard should show in a number field", driver.showsKeyboard(SoftKeyboard.QWERTY))
        driver.tapCharacter(SoftKeyboard.QWERTY, "7")
        driver.waitForFieldText(NUMBER_FIELD, "7")

        driver.tapField(TEXT_FIELD)
        assertTrue(
            "the plain field after it should be back in Chinese mode",
            driver.waitOnMainThreadFor { ChewingBridge.chewing.getChiEngMode() == ChiEngMode.CHINESE.mode },
        )
        assertTrue("the Bopomofo keyboard should be back", driver.showsKeyboard(dachen))
        driver.tapCharacter(dachen, "J")
        assertTrue("ㄨ should be typed into the buffer again", driver.keyboardShows("ㄨ"))
    }

    // ========== Candidates left open as the keyboard goes ==========

    /** Opens the candidates for ㄨㄛˇ, puts the keyboard away with Back, and taps the field to bring it back. */
    private fun hideTheKeyboardWithTheCandidatesOpen_andBringItBack() {
        driver.tapCharacter(dachen, "J")
        driver.tapCharacter(dachen, "I")
        driver.tapCharacter(dachen, "3")
        driver.tapFunction(dachen, FunctionKey.SPACE)
        assertTrue("the candidates should be open", driver.waitForCandidates().isNotEmpty())
        device.pressBack()
        assertTrue("Back should have put the keyboard away", driver.keyboardGone())
        driver.tapField(TEXT_FIELD)
        assertTrue(
            "the candidates should be closed once the keyboard is back",
            driver.waitOnMainThreadFor { ChewingUtil.candidateWindowClosed() },
        )
    }

    @Test
    fun candidatesLeftOpenBehindAHiddenKeyboard_doNotTakeTheNextOnScreenKey() {
        hideTheKeyboardWithTheCandidatesOpen_andBringItBack()
        assertTrue("the main keyboard should show, not the candidates", driver.showsKeyboard(dachen))
        // On the Dachen keyboard 1 is ㄅ: it is typed, not taken to choose the first candidate.
        driver.tapCharacter(dachen, "1")
        assertTrue("1 should type ㄅ", driver.keyboardShows("ㄅ"))
        assertEquals("ㄅ", driver.onMainThread { ChewingBridge.chewing.bopomofoStringStatic() })
        assertEquals("nothing is committed", "", driver.fieldText(TEXT_FIELD))
    }

    @Test
    fun candidatesLeftOpenBehindAHiddenKeyboard_doNotTakeTheNextHardwareKey() {
        hideTheKeyboardWithTheCandidatesOpen_andBringItBack()
        device.pressKeyCode(KeyEvent.KEYCODE_1)
        device.waitForIdle()
        // a hardware key brings up the compact bar, and types as the Dachen keyboard would
        assertTrue(
            "1 should type ㄅ, not choose a candidate",
            driver.waitOnMainThreadFor { ChewingBridge.chewing.bopomofoStringStatic() == "ㄅ" },
        )
        assertTrue("the candidates should stay closed", driver.onMainThread { ChewingUtil.candidateWindowClosed() })
        assertEquals("nothing is committed", "", driver.fieldText(TEXT_FIELD))
    }
}
