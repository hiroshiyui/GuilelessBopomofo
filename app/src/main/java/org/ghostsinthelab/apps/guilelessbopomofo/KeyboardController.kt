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

package org.ghostsinthelab.apps.guilelessbopomofo

import android.content.SharedPreferences
import android.util.Log
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_DISPLAY_ETEN26_QWERTY_LAYOUT
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_DISPLAY_HSU_QWERTY_LAYOUT
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_ENABLE_DOUBLE_TOUCH_IME_SWITCH
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_ENABLE_IME_SWITCH
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_KEY_BUTTON_HEIGHT
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_OUTLINE_KEYS
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_PHYSICAL_KEYBOARD_LAYOUT
import org.ghostsinthelab.apps.guilelessbopomofo.GuilelessBopomofoEnv.USER_SOFT_KEYBOARD_LAYOUT
import org.ghostsinthelab.apps.guilelessbopomofo.enums.Layout
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeAction
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeDispatcher
import org.ghostsinthelab.apps.guilelessbopomofo.keys.physical.PhysicalKeyboard
import org.ghostsinthelab.apps.guilelessbopomofo.keys.virtual.ShiftKey
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.ImeUiState
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.ImeUiState.CandidateLayoutStyle
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.SoftKeyboard
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessDimens

/**
 * Decides which panel the input view shows (a keyboard, the candidates, the compact bar) and
 * keeps libchewing in step with it. It only writes [uiState]; drawing is left to Compose.
 */
class KeyboardController(
    private val uiState: ImeUiState,
    private val sharedPreferences: SharedPreferences,
    private val physicalKeyboard: PhysicalKeyboard,
    private val ime: ImeDispatcher,
) {
    private val logTag: String = "KeyboardController"

    // where libchewing's cursor was when the candidates last showed; NO_CURSOR starts afresh
    private var lastChewingCursor: Int = NO_CURSOR
    private var currentCandidatesList: Int = 0

    var currentLayout: Layout
        get() = uiState.layout
        private set(value) {
            if (uiState.layout == value) return
            uiState.layout = value
            // Read lazily from libchewing, the candidates are only good while they show.
            if (value != Layout.CANDIDATES && value != Layout.SYMBOLS) uiState.candidates = emptyList()
            // what sits around the panel, the suggestion strip say, depends on it too
            ime.dispatch(ImeAction.KeyboardLayoutSwitched)
        }

    /** Switches libchewing and the keyboard between Bopomofo and alphanumerical input. */
    fun toggleMainLayoutMode() {
        Log.d(logTag, "toggleMainLayoutMode()")

        when (ChewingBridge.chewing.getChiEngMode()) {
            ChiEngMode.SYMBOL.mode -> {
                ChewingBridge.chewing.setChiEngMode(ChiEngMode.CHINESE.mode)
                switchToBopomofoLayout()
            }

            ChiEngMode.CHINESE.mode -> {
                ChewingBridge.chewing.setChiEngMode(ChiEngMode.SYMBOL.mode)
                switchToAlphanumericalLayout()
            }
        }
    }

    /**
     * Shows [layout], or for [Layout.MAIN] whichever main keyboard the current mode calls for.
     * To get back to the main keyboard from the candidates or the symbols use
     * [returnToMainLayout] instead, which also closes libchewing's candidate window.
     */
    // Each switch sets currentLayout itself, once it knows what it ends up showing: MAIN may
    // turn out to be QWERTY or COMPACT, and setting it here first would announce two switches.
    fun switchToLayout(layout: Layout) {
        when (layout) {
            Layout.MAIN -> switchToMainLayout()
            Layout.CANDIDATES -> switchToCandidatesLayout()
            Layout.SYMBOLS -> switchToSymbolPicker()
            Layout.COMPACT -> switchToCompactLayout()
            // QWERTY is never asked for by name: switchToMainLayout() picks it from the
            // current Chinese / alphanumerical mode.
            Layout.QWERTY -> switchToMainLayout()
        }
    }

    private fun switchToMainLayout() {
        Log.d(logTag, "switchToMainLayout()")

        if (ChewingBridge.chewing.getChiEngMode() == ChiEngMode.CHINESE.mode) {
            switchToBopomofoLayout()
        } else {
            switchToAlphanumericalLayout()
        }
    }

    /**
     * Shows the compact bar for typing on a physical keyboard, and tells libchewing which
     * Bopomofo arrangement that keyboard has.
     */
    fun switchToCompactLayout() {
        Log.d(logTag, "switchToCompactLayout")
        currentLayout = Layout.COMPACT

        // get user preferred physical Bopomofo keyboard layout
        val userPhysicalKeyboardLayoutPreference = sharedPreferences.getString(
            USER_PHYSICAL_KEYBOARD_LAYOUT, BopomofoPhysicalKeyboards.KB_DEFAULT.layout
        )

        userPhysicalKeyboardLayoutPreference?.let {
            val newPhysicalKeyboardType = ChewingBridge.chewing.convKBStr2Num(it)
            ChewingBridge.chewing.setKBType(newPhysicalKeyboardType)
        }

        refreshCompactIndicators()
    }

    /** Brings the mode indicators of the compact layout up to date with libchewing. */
    fun refreshCompactIndicators() {
        uiState.compactChineseMode = ChewingBridge.chewing.getChiEngMode() == ChiEngMode.CHINESE.mode
        uiState.compactFullWidth = ChewingBridge.chewing.getShapeMode() == ShapeMode.FULL.mode
    }

    private fun switchToBopomofoLayout() {
        Log.d(logTag, "switchToBopomofoLayout()")

        // Toggle to compact layout when physical keyboard is enabled:
        if (physicalKeyboard.isPresent) {
            switchToCompactLayout()
            return
        }

        currentLayout = Layout.MAIN

        // 不同注音排列螢幕鍵盤的抽換 support different on-screen Bopomofo keyboard layouts
        val userSoftKeyboardLayoutPreference = sharedPreferences.getString(
            USER_SOFT_KEYBOARD_LAYOUT, BopomofoSoftKeyboards.KB_DEFAULT.layout
        )

        val softKeyboard = BopomofoSoftKeyboards.fromLayout(userSoftKeyboardLayoutPreference)

        // Chewing keeps its own notion of the layout, and the compact one sets it from a
        // different preference, so say it again on every switch.
        ChewingBridge.chewing.setKBType(ChewingBridge.chewing.convKBStr2Num(softKeyboard.chewingLayout))

        uiState.softKeyboard = softKeyboardFor(softKeyboard)
        applyKeyPreferences()
    }

    /**
     * The keyboard to draw for the chosen layout, with its QWERTY-labelled variant where the
     * user asked for one. A preference nobody has heard of, one left over from an older
     * release say, has already been read as the default Dachen keyboard by
     * [BopomofoSoftKeyboards.fromLayout].
     */
    private fun softKeyboardFor(softKeyboard: BopomofoSoftKeyboards): SoftKeyboard = when (softKeyboard) {
        BopomofoSoftKeyboards.KB_HSU ->
            if (sharedPreferences.getBoolean(USER_DISPLAY_HSU_QWERTY_LAYOUT, false)) {
                SoftKeyboard.HSU_QWERTY
            } else {
                SoftKeyboard.HSU
            }

        BopomofoSoftKeyboards.KB_ET26 ->
            if (sharedPreferences.getBoolean(USER_DISPLAY_ETEN26_QWERTY_LAYOUT, false)) {
                SoftKeyboard.ET26_QWERTY
            } else {
                SoftKeyboard.ET26
            }

        BopomofoSoftKeyboards.KB_ET -> SoftKeyboard.ET41
        BopomofoSoftKeyboards.KB_DACHEN_CP26 -> SoftKeyboard.DACHEN_CP26
        BopomofoSoftKeyboards.KB_DACHEN_COMPACT -> SoftKeyboard.DACHEN_COMPACT
        BopomofoSoftKeyboards.KB_DEFAULT -> SoftKeyboard.DACHEN
    }

    private fun applyKeyPreferences() {
        // a height saved before the floor was raised is lifted to it
        uiState.keyHeightDp = sharedPreferences.getInt(
            USER_KEY_BUTTON_HEIGHT, GuilelessDimens.KeyMinHeightDefault.value.toInt()
        ).coerceIn(GuilelessDimens.KeyHeightRangeDp)
        uiState.imeSwitchEnabled = sharedPreferences.getBoolean(USER_ENABLE_IME_SWITCH, false)
        uiState.outlineKeys = sharedPreferences.getBoolean(USER_OUTLINE_KEYS, false)
    }

    private fun switchToAlphanumericalLayout() {
        Log.d(logTag, "switchToAlphanumericalLayout()")

        if (physicalKeyboard.isPresent) {
            switchToCompactLayout()
            return
        }

        currentLayout = Layout.QWERTY
        applyKeyPreferences()
    }

    private fun switchToSymbolPicker() {
        currentLayout = Layout.SYMBOLS
        ChewingUtil.openSymbolCandidates()
        renderCandidatesLayout()
    }

    /** A selection key was pressed while the candidates were on screen. */
    fun candidateKeySelected() {
        if (ChewingUtil.candidateWindowClosed()) {
            leaveCandidatesLayout(moveCursorToEnd = false)
        } else {
            // enter to candidate sublist
            renderCandidatesLayout()
        }
    }

    /** A candidate was tapped on screen: pick it, then show its sub-list or leave the candidates. */
    fun candidateButtonSelected(candidate: Candidate) {
        ChewingBridge.chewing.candChooseByIndex(candidate.index)
        if (ChewingUtil.candidateWindowClosed()) {
            leaveCandidatesLayout(moveCursorToEnd = true)
        } else {
            // enter to candidate sublist
            renderCandidatesLayout()
        }
    }

    /**
     * Nothing left to choose from: put the candidates away and show the keyboard again.
     */
    private fun leaveCandidatesLayout(moveCursorToEnd: Boolean) {
        ChewingBridge.chewing.candClose()
        currentCandidatesList = 0
        ime.dispatch(ImeAction.UpdateBufferViews)
        if (moveCursorToEnd) {
            ime.dispatch(ImeAction.UpdateCursorPositionToEnd)
        }
        switchToMainLayout()
    }

    // list current offset's candidates in the candidate window
    private fun switchToCandidatesLayout() {
        Log.d(logTag, "switchToCandidatesLayout")

        // reset candidates list to 0 (longest possible phrase) if cursor has been changed
        if (ChewingBridge.chewing.cursorCurrent() != lastChewingCursor) {
            currentCandidatesList = 0
            lastChewingCursor = ChewingBridge.chewing.cursorCurrent()
        }

        // switch to the target candidates list
        repeat(currentCandidatesList) {
            ChewingBridge.chewing.candListNext()
        }

        // circulate candidates list cursor
        if (ChewingBridge.chewing.candListHasNext()) {
            currentCandidatesList += 1
        } else {
            currentCandidatesList = 0
        }

        renderCandidatesLayout()
    }

    /**
     * Shows libchewing's current candidates: a paged list with selection keys alongside a
     * physical keyboard, a scrollable grid of all of them otherwise.
     */
    fun renderCandidatesLayout() {
        Log.d(logTag, "renderCandidatesLayout")
        currentLayout = Layout.CANDIDATES

        if (physicalKeyboard.isPresent) {
            uiState.candidateLayoutStyle = CandidateLayoutStyle.LIST
            uiState.candidates = ChewingUtil.getCandidatesByPage(ChewingBridge.chewing.candCurrentPage())
        } else {
            uiState.candidateLayoutStyle = CandidateLayoutStyle.GRID
            uiState.candidates = ChewingCandidateList(ChewingBridge.chewing.candTotalChoice())
        }
        uiState.candidatesGeneration += 1
        // Opening the candidates discards a half-typed syllable: stop showing it.
        uiState.bopomofoText = ChewingBridge.chewing.bopomofoStringStatic()
    }

    /** Lets go of the on-screen Shift key, if it was pressed or held. */
    fun releaseShiftKey() {
        Log.d(logTag, "releaseShiftKey()")
        // Only the alphanumerical keyboard has a Shift key to release.
        if (uiState.shiftKeyState != ShiftKey.ShiftKeyState.RELEASED) {
            ShiftKey.switchToState(uiState, ShiftKey.ShiftKeyState.RELEASED)
        }
    }

    /** Whether the keyboard can be put away from here, rather than merely stepped back out of. */
    val isDismissible: Boolean get() = currentLayout in DISMISSIBLE_LAYOUTS

    /** Steps back out of the candidates or the symbols to the main keyboard, if in one of them. */
    fun exitSubLayout() {
        Log.d(logTag, "exitSubLayout()")
        if (currentLayout in SUB_LAYOUTS) returnToMainLayout()
    }

    /**
     * Back to the main keyboard, from wherever the panel is. Leaving the candidates or the
     * symbols closes libchewing's candidate window too, or the next selection key would still
     * pick from it, out of sight behind the keyboard.
     */
    fun returnToMainLayout() {
        if (currentLayout in SUB_LAYOUTS) {
            ChewingBridge.chewing.candClose()
            // the next candidates start from the longest phrase again, wherever the cursor is
            lastChewingCursor = NO_CURSOR
        }
        switchToMainLayout()
    }

    /**
     * Rebuilds the main keyboard if the preference under [key] is one it is built from.
     *
     * @return whether it was.
     */
    fun onPreferenceChanged(key: String?): Boolean {
        if (key in KEY_PREFERENCES) {
            applyKeyPreferences()
            return true
        }
        if (key !in LAYOUT_PREFERENCES) return false
        returnToMainLayout()
        return true
    }

    companion object {
        // The preferences every key is drawn with; a change shows at once, whichever panel is up.
        private val KEY_PREFERENCES = setOf(USER_KEY_BUTTON_HEIGHT, USER_ENABLE_IME_SWITCH, USER_OUTLINE_KEYS)

        // The preferences the keyboards are built from; a change to any means switching again.
        // Those in KEY_PREFERENCES need no switch, and are applied before this is looked at.
        private val LAYOUT_PREFERENCES = setOf(
            USER_SOFT_KEYBOARD_LAYOUT,
            USER_PHYSICAL_KEYBOARD_LAYOUT,
            USER_DISPLAY_HSU_QWERTY_LAYOUT,
            USER_DISPLAY_ETEN26_QWERTY_LAYOUT,
            USER_ENABLE_DOUBLE_TOUCH_IME_SWITCH,
        )

        // No cursor position libchewing has: the candidates were never shown, or were put away.
        private const val NO_CURSOR = -1

        // The layouts one can leave the keyboard from, rather than merely stepping back
        // into the main one.
        private val DISMISSIBLE_LAYOUTS = setOf(Layout.MAIN, Layout.COMPACT, Layout.QWERTY)

        // The layouts that are a detour from the main one, and can be stepped out of.
        private val SUB_LAYOUTS = setOf(Layout.SYMBOLS, Layout.CANDIDATES)
    }
}

/**
 * The candidates libchewing offers right now, fetched over JNI only as each one is asked
 * for, which is to say as the grid draws it: there can be hundreds, and only a screenful
 * shows at a time. Compares by identity, so that handing a new one to [ImeUiState] never
 * fetches the lot just to compare them. Only valid until the candidates change, by which
 * time the controller has replaced it.
 */
private class ChewingCandidateList(override val size: Int) : AbstractList<Candidate>() {
    private val fetched = arrayOfNulls<Candidate>(size)

    override fun get(index: Int): Candidate {
        checkElementIndex(index)
        return fetched[index] ?: Candidate(index, ChewingBridge.chewing.candStringByIndexStatic(index))
            .also { fetched[index] = it }
    }

    private fun checkElementIndex(index: Int) {
        if (index !in 0 until size) throw IndexOutOfBoundsException("index: $index, size: $size")
    }

    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = System.identityHashCode(this)
}
