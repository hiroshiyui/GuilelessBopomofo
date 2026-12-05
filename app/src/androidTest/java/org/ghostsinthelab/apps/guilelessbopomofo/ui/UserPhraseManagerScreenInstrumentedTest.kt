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

package org.ghostsinthelab.apps.guilelessbopomofo.ui

import org.ghostsinthelab.apps.guilelessbopomofo.FrozenRotation
import android.net.Uri
import android.view.accessibility.AccessibilityEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingBridge
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingUtil
import org.ghostsinthelab.apps.guilelessbopomofo.IsolatedChewingData
import org.ghostsinthelab.apps.guilelessbopomofo.R
import org.ghostsinthelab.apps.guilelessbopomofo.UserPhrase
import org.ghostsinthelab.apps.guilelessbopomofo.UserPhraseCsv
import org.ghostsinthelab.apps.guilelessbopomofo.ui.settings.UserPhraseManagerScreen
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The user phrase manager's backup, restore and failure paths, driven through the screen.
 *
 * The v2 test rule runs what the screen launches on the main thread, as the app does; the
 * first one resumes it wherever it last waited, and libchewing must not be used off the main
 * thread. Its `LocalContext` is an [IsolatedChewingContext], so libchewing is connected, flushed and
 * written to in a directory of the test's own and the user's phrases on the device are never
 * read or touched; the files it backs up to and restores from are handed back by an
 * [ActivityResultRegistry] of the test's own instead of the system's document picker.
 */
@RunWith(AndroidJUnit4::class)
class UserPhraseManagerScreenInstrumentedTest {
    @get:Rule(order = FrozenRotation.ORDER)
    val frozenRotation = FrozenRotation()

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val appContext = instrumentation.targetContext
    private lateinit var data: IsolatedChewingData

    /** Where the screen keeps libchewing's data. */
    private lateinit var chewingDir: File
    private val isolatedContext get() = IsolatedChewingContext(appContext, chewingDir)

    /** The files the document picker hands back, in the order the screen asks for them. */
    private val pickedFiles = ArrayDeque<Uri>()

    private val registryOwner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                dispatchResult(requestCode, pickedFiles.removeFirst())
            }
        }
    }

    private val fixturePhrases = listOf(
        UserPhrase("測試", "ㄘㄜˋ ㄕˋ"),
        UserPhrase("花園", "ㄏㄨㄚ ㄩㄢˊ"),
    )

    @Before
    fun setUp() {
        data = IsolatedChewingData()
        chewingDir = data.dir
        // Whatever the input method had open is handed back, so that the screen connects here.
        onMain { ChewingBridge.chewing.delete() }
    }

    @After
    fun tearDown() {
        onMain {
            data.close()
            // Leave libchewing on the app's own data, as the input method expects to find it.
            ChewingUtil.ensureChewingConnected(appContext)
        }
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun string(@StringRes id: Int, vararg args: Any): String = appContext.getString(id, *args)

    @Composable
    private fun Screen() {
        CompositionLocalProvider(
            // the activity's, to keep what the screen finds through it, with the data moved
            LocalContext provides IsolatedChewingContext(LocalContext.current, chewingDir),
            LocalActivityResultRegistryOwner provides registryOwner,
        ) {
            GuilelessTheme { UserPhraseManagerScreen() }
        }
    }

    private fun show() {
        composeRule.activityRule.scenario.onActivity { it.setContent { Screen() } }
        composeRule.waitForIdle()
    }

    private fun addFixturePhrases() = onMain {
        ChewingUtil.ensureChewingConnected(isolatedContext)
        fixturePhrases.forEach { ChewingBridge.chewing.userphraseAdd(it.phrase, it.bopomofo) }
        ChewingUtil.flushContext(isolatedContext)
    }

    private fun userPhrases(): List<UserPhrase> = onMain { ChewingUtil.enumerateUserPhrases() }

    private fun csvFile(name: String, vararg lines: String): File =
        File(data.dir, name).apply { writeText(lines.joinToString("\n", postfix = "\n")) }

    private fun row(phrase: UserPhrase) = "\"${phrase.phrase}\",\"${phrase.bopomofo}\""

    private fun tapActionButton(@StringRes label: Int) {
        // The dialogs share the action buttons' names; these are the ones outside a dialog.
        composeRule.onNode(hasText(string(label)) and hasClickAction() and !hasAnyAncestor(isDialog()))
            .performClick()
    }

    @Test
    fun backup_writesEveryPhraseToTheChosenFile_overwritingWhatWasThere() {
        addFixturePhrases()
        // longer than the backup, to show the old tail is cut off
        val backup = File(data.dir, "backup.csv").apply { writeText("x".repeat(OLD_CONTENT_LENGTH)) }
        pickedFiles += Uri.fromFile(backup)
        show()

        tapActionButton(R.string.backup_user_phrases)

        // written off the main thread: wait for the whole of it
        composeRule.waitUntil(TIMEOUT_MILLIS) {
            val parsed = backup.reader().use(UserPhraseCsv::parse)
            (parsed as? UserPhraseCsv.ParseResult.Success)?.phrases?.toSet() == fixturePhrases.toSet()
        }
    }

    @Test
    fun theRestoreConfirmation_survivesRecreation_andThenRestores() {
        val restored = listOf(UserPhrase("樹木", "ㄕㄨˋ ㄇㄨˋ"), UserPhrase("森林", "ㄙㄣ ㄌㄧㄣˊ"))
        val file = csvFile("restore.csv", UserPhraseCsv.HEADER, *restored.map(::row).toTypedArray())
        pickedFiles += Uri.fromFile(file)
        show()

        tapActionButton(R.string.restore_user_phrases)
        val question = string(R.string.restore_confirm_message, restored.size)
        composeRule.waitUntil(TIMEOUT_MILLIS) { composeRule.onAllNodes(hasText(question)).fetchSemanticsNodes().isNotEmpty() }

        composeRule.activityRule.scenario.recreate()
        show()

        composeRule.onNodeWithText(question).assertExists()
        composeRule.onNode(hasText(string(R.string.restore_user_phrases)) and hasClickAction() and hasAnyAncestor(isDialog()))
            .performClick()

        composeRule.waitUntil(TIMEOUT_MILLIS) { userPhrases().containsAll(restored) }
        // written to the test's own directory, nowhere else
        val userDict = data.file(IsolatedChewingData.USER_DICT)
        composeRule.waitUntil(TIMEOUT_MILLIS) { userDict.exists() && restored.all { it.phrase in userDict.readText() } }
        composeRule.onNodeWithText(restored.first().phrase).assertExists()
    }

    @Test
    fun aMalformedBackup_isTurnedAway_namingTheRow() {
        val file = csvFile(
            "malformed.csv",
            UserPhraseCsv.HEADER,
            row(fixturePhrases.first()),
            "\"壞掉,\"ㄏㄨㄞˋ ㄉㄧㄠˋ",
        )
        pickedFiles += Uri.fromFile(file)
        show()

        val error = string(R.string.restore_malformed_row, MALFORMED_LINE)
        // The error is a toast, which only the accessibility event it sends gives away.
        val errorShown = AtomicBoolean(false)
        val uiAutomation = instrumentation.uiAutomation
        uiAutomation.setOnAccessibilityEventListener { event ->
            if (event.eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED &&
                event.text.any { it.toString() == error }
            ) {
                errorShown.set(true)
            }
        }
        try {
            tapActionButton(R.string.restore_user_phrases)
            composeRule.waitUntil(TOAST_TIMEOUT_MILLIS) { errorShown.get() }
        } finally {
            uiAutomation.setOnAccessibilityEventListener(null)
        }
        composeRule.onNode(hasAnyAncestor(isDialog())).assertDoesNotExist()
        assertEquals(emptyList<UserPhrase>(), userPhrases())
    }

    @Test
    fun withoutLibchewing_nothingIsOffered_andTheReasonIsShown() {
        // No directory to install the dictionaries into, so libchewing cannot be connected.
        chewingDir = File(data.dir, "missing/nested")
        show()

        composeRule.onNodeWithText(string(R.string.user_phrases_chewing_unavailable)).assertExists()
        listOf(R.string.backup_user_phrases, R.string.restore_user_phrases, R.string.reset_user_phrase_data).forEach {
            composeRule.onNodeWithText(string(it)).assertIsNotEnabled()
        }
        composeRule.onNodeWithContentDescription(string(R.string.add_user_phrase)).assertDoesNotExist()
    }

    @Test
    fun withLibchewing_theActionsAreOffered() {
        show()

        listOf(R.string.backup_user_phrases, R.string.restore_user_phrases, R.string.reset_user_phrase_data).forEach {
            composeRule.onNodeWithText(string(it)).assertIsEnabled()
        }
        composeRule.onNodeWithText(string(R.string.no_user_phrases)).assertExists()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L

        // The system shows one toast at a time: the ones the tests before left may come first.
        const val TOAST_TIMEOUT_MILLIS = 20_000L
        const val OLD_CONTENT_LENGTH = 4_096
        // the header is line 1, the good row line 2
        const val MALFORMED_LINE = 3
    }
}
