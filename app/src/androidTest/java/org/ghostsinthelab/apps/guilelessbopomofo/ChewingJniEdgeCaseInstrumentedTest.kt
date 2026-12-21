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

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What crosses the JNI bridge at its edges: text beyond the Basic Multilingual Plane, which
 * JNI's own "UTF" functions would garble, broken UTF-16 the JVM allows and UTF-8 does not,
 * and more selection keys than libchewing has. Each test in a data directory of its own.
 */
@RunWith(AndroidJUnit4::class)
class ChewingJniEdgeCaseInstrumentedTest {
    private lateinit var data: IsolatedChewingData

    @Before
    fun setUp() {
        data = IsolatedChewingData()
        data.installAndConnect()
    }

    @After
    fun tearDown() {
        data.close()
    }

    private fun userPhrases(): List<UserPhrase> = ChewingUtil.enumerateUserPhrases()

    // region text beyond the BMP

    // One character, though two UTF-16 units: not a phrase, so not one of the user's.
    @Test
    fun aSingleCharacterOutsideTheBmp_isNotListedAsAPhrase() {
        assertEquals(1, ChewingBridge.chewing.userphraseAdd("𩣺", "ㄅㄣ"))
        assertTrue(userPhrases().none { it.phrase == "𩣺" })
    }

    // libchewing takes a user phrase of as many grapheme clusters as it has syllables, and
    // checks nothing else of it: the emoji counts as the third.
    @Test
    fun aUserPhraseWithAnEmoji_roundTripsUnchanged() {
        assertEquals(1, ChewingBridge.chewing.userphraseAdd(EMOJI_PHRASE, EMOJI_PHRASE_BOPOMOFO))
        assertEquals(1, ChewingBridge.chewing.userphraseLookup(EMOJI_PHRASE, EMOJI_PHRASE_BOPOMOFO))
        assertTrue(UserPhrase(EMOJI_PHRASE, EMOJI_PHRASE_BOPOMOFO) in userPhrases())
    }

    @Test
    fun aUserPhraseWithAnEmoji_survivesBeingWrittenOutAndReadBack() {
        ChewingBridge.chewing.userphraseAdd(EMOJI_PHRASE, EMOJI_PHRASE_BOPOMOFO)
        ChewingUtil.flushContext(data.path)

        assertTrue(data.file(IsolatedChewingData.USER_DICT).readText().contains(EMOJI_PHRASE))
        assertEquals(1, ChewingBridge.chewing.userphraseLookup(EMOJI_PHRASE, EMOJI_PHRASE_BOPOMOFO))
        assertTrue(UserPhrase(EMOJI_PHRASE, EMOJI_PHRASE_BOPOMOFO) in userPhrases())
    }

    @Test
    fun aUserPhraseWithAnEmoji_canBeRemoved() {
        ChewingBridge.chewing.userphraseAdd(EMOJI_PHRASE, EMOJI_PHRASE_BOPOMOFO)
        assertEquals(1, ChewingBridge.chewing.userphraseRemove(EMOJI_PHRASE, EMOJI_PHRASE_BOPOMOFO))
        assertEquals(0, ChewingBridge.chewing.userphraseLookup(EMOJI_PHRASE, EMOJI_PHRASE_BOPOMOFO))
    }

    // libchewing bans a phrase of more than one syllable rather than removing it, and
    // chewing_userphrase_enumerate() lists banned entries as well (it walks UserDict::iter(),
    // which does not skip boost == UserDict::MIN). The user phrase manager takes them for
    // soft-deleted and leaves them out, even after they are written out and read back.
    @Test
    fun aRemovedUserPhrase_isNoLongerListed() {
        ChewingBridge.chewing.userphraseAdd("測試", TWO_SYLLABLES)
        ChewingBridge.chewing.userphraseRemove("測試", TWO_SYLLABLES)
        assertTrue(userPhrases().none { it.phrase == "測試" })
        ChewingUtil.flushContext(data.path)
        assertTrue(userPhrases().none { it.phrase == "測試" })
    }

    @Test
    fun aRemovedUserPhraseAddedAgain_isListedAgain() {
        ChewingBridge.chewing.userphraseAdd("測試", TWO_SYLLABLES)
        ChewingBridge.chewing.userphraseRemove("測試", TWO_SYLLABLES)
        ChewingUtil.flushContext(data.path)
        ChewingBridge.chewing.userphraseAdd("測試", TWO_SYLLABLES)
        ChewingUtil.flushContext(data.path)
        assertTrue(UserPhrase("測試", TWO_SYLLABLES) in userPhrases())
    }

    // endregion

    // region lone surrogates

    // A lone surrogate has no UTF-8 form: it goes over as U+FFFD, and comes back as one.
    @Test
    fun aLoneHighSurrogate_becomesAReplacementCharacter() {
        ChewingBridge.chewing.userphraseAdd("測\uD83D", TWO_SYLLABLES)
        assertEquals(1, ChewingBridge.chewing.userphraseLookup("測�", TWO_SYLLABLES))
        assertTrue(UserPhrase("測�", TWO_SYLLABLES) in userPhrases())
    }

    @Test
    fun aLoneLowSurrogate_becomesAReplacementCharacter() {
        ChewingBridge.chewing.userphraseAdd("\uDE00試", TWO_SYLLABLES)
        assertEquals(1, ChewingBridge.chewing.userphraseLookup("�試", TWO_SYLLABLES))
        assertTrue(UserPhrase("�試", TWO_SYLLABLES) in userPhrases())
    }

    @Test
    fun aLoneSurrogateByItself_neitherCrashesNorMatchesAnything() {
        assertEquals(0, ChewingBridge.chewing.userphraseLookup("\uD83D", "ㄘㄜˋ"))
        assertEquals(0, ChewingBridge.chewing.configHasOption("\uD83D"))
        // the context is still good afterwards
        assertNotEquals(0L, ChewingBridge.chewing.context)
        assertEquals(1, ChewingBridge.chewing.configHasOption("chewing.keyboard_type"))
    }

    // endregion

    // region selection keys

    @Test
    fun moreCandidatesPerPageThanSelectionKeys_isRefused() {
        ChewingBridge.chewing.setCandPerPage(MAX_SELECTION_KEYS + 5)
        assertTrue(ChewingBridge.chewing.getCandPerPage() <= MAX_SELECTION_KEYS)
        assertTrue(ChewingBridge.chewing.getSelKey().size <= MAX_SELECTION_KEYS)
        assertEquals(-1, ChewingBridge.chewing.configSetInt(CANDIDATES_PER_PAGE, MAX_SELECTION_KEYS + 1))
    }

    @Test
    fun selectionKeys_numberAsManyAsTheCandidatesOnAPage() {
        for (perPage in 1..MAX_SELECTION_KEYS) {
            ChewingBridge.chewing.setCandPerPage(perPage)
            assertEquals("candidates per page: $perPage", perPage, ChewingBridge.chewing.getSelKey().size)
        }
    }

    @Test
    fun tooManySelectionKeys_areRefused_andNeverReturned() {
        val keys = "1234567890ab".map { it.code }.toIntArray()
        ChewingBridge.chewing.setSelKey(keys, keys.size)
        val selectionKeys = ChewingBridge.chewing.getSelKey()
        assertTrue(selectionKeys.size <= MAX_SELECTION_KEYS)
        assertTrue("the default keys stay: ${selectionKeys.toList()}", 'a'.code !in selectionKeys)
    }

    // endregion

    private companion object {
        const val EMOJI_PHRASE = "測試😀"
        const val EMOJI_PHRASE_BOPOMOFO = "ㄘㄜˋ ㄕˋ ㄒㄧㄠˋ"
        const val TWO_SYLLABLES = "ㄘㄜˋ ㄕˋ"
        const val MAX_SELECTION_KEYS = 10
        const val CANDIDATES_PER_PAGE = "chewing.candidates_per_page"
    }
}
