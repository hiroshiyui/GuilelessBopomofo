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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingBridge
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingUtil
import org.ghostsinthelab.apps.guilelessbopomofo.IsolatedChewingData
import org.ghostsinthelab.apps.guilelessbopomofo.UserPhrase
import org.ghostsinthelab.apps.guilelessbopomofo.ui.settings.UserPhraseManagerScreen
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * libchewing 0.13 listed a user phrase twice while a change to it waited to be written over the
 * copy on disk, and the user phrase manager, which keys its list by phrase and Bopomofo, used to
 * crash on that with "Key ... was already used". 0.14 keeps the user dictionary in memory as one
 * trie and lists a phrase once; these tests keep the manager from ever showing it twice anyway.
 */
@RunWith(AndroidJUnit4::class)
class UserPhraseManagerInstrumentedTest {
    @get:Rule(order = FrozenRotation.ORDER)
    val frozenRotation = FrozenRotation()

    @get:Rule
    val composeRule = createComposeRule()

    private val phrase = UserPhrase("重複測試", "ㄔㄨㄥˊ ㄈㄨˋ ㄘㄜˋ ㄕˋ")

    private val appContext = InstrumentationRegistry.getInstrumentation().targetContext

    // libchewing's data of the test's own, so the user's phrases on the device are never touched
    private val data = IsolatedChewingData()

    @Before
    fun listThePhraseTwice() {
        data.installAndConnect()
        val chewing = ChewingBridge.chewing

        chewing.userphraseAdd(phrase.phrase, phrase.bopomofo)
        // Adding it again bumps its frequency, as using it does, and that change has the next
        // key write the user dictionary to disk, on a thread.
        chewing.userphraseAdd(phrase.phrase, phrase.bopomofo)
        chewing.handleEsc()
        Thread.sleep(DICTIONARY_WRITE_MILLIS)
        // One more bump, kept in memory; the next key reloads the dictionary just written,
        // which holds the phrase as well.
        chewing.userphraseAdd(phrase.phrase, phrase.bopomofo)
        chewing.handleEsc()
    }

    @After
    fun tearDown() {
        // the phrase goes with the test's directory
        data.close()
        // Leave libchewing on the app's own data, as the input method expects to find it.
        ChewingUtil.ensureChewingConnected(appContext)
    }

    @Test
    fun enumerateUserPhrases_listsThePhraseOnce() {
        assertEquals(1, ChewingUtil.enumerateUserPhrases().count { it == phrase })
    }

    @Test
    fun theManager_showsThePhraseOnce() {
        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides IsolatedChewingContext(LocalContext.current, data.dir)) {
                GuilelessTheme { UserPhraseManagerScreen() }
            }
        }
        composeRule.onAllNodesWithText(phrase.phrase).assertCountEquals(1)
    }

    private companion object {
        // the user dictionary is tiny, writing it takes a few milliseconds
        const val DICTIONARY_WRITE_MILLIS = 500L
    }
}
