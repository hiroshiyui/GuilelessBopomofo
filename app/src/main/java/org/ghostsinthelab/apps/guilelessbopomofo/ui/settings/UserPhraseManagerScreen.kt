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

package org.ghostsinthelab.apps.guilelessbopomofo.ui.settings

import android.content.Context
import android.net.Uri
import android.os.Parcelable
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.parcelize.Parcelize
import org.ghostsinthelab.apps.guilelessbopomofo.BopomofoLookup
import org.ghostsinthelab.apps.guilelessbopomofo.Chewing
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingBridge
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingUtil
import org.ghostsinthelab.apps.guilelessbopomofo.R
import org.ghostsinthelab.apps.guilelessbopomofo.UserPhrase
import org.ghostsinthelab.apps.guilelessbopomofo.UserPhraseCsv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter

private const val LOG_TAG = "UserPhraseManager"
private const val BACKUP_FILE_NAME = "guileless_bopomofo_user_phrases.csv"
private const val BACKUP_MIME_TYPE = "text/csv"
private const val RESTORE_MIME_TYPE = "text/*"
private val ListBottomPadding = 72.dp
private val ActionBarHorizontalPadding = 8.dp
private val ActionBarVerticalPadding = 4.dp
private val ActionButtonSpacing = 8.dp
private val SearchFieldHorizontalPadding = 8.dp
private val SearchFieldVerticalPadding = 4.dp
private val EmptyStateTextSize = 16.sp
private val EmptyStateHorizontalPadding = 24.dp
private val FabMargin = 16.dp
private val ItemStartPadding = 16.dp
private val ItemEndPadding = 8.dp
private val ItemVerticalPadding = 8.dp
private val PhraseTextSize = 18.sp
private val BopomofoTextSize = 14.sp
private val DialogFieldSpacing = 8.dp
private val DialogHintSpacing = 4.dp
private val DialogHintTextSize = 12.sp

/**
 * The dialogs this screen can show; only one at a time. Parcelable, so that an open one
 * survives the activity being recreated, as on a rotation.
 */
private sealed interface UserPhraseDialog : Parcelable {
    @Parcelize
    data class ConfirmDelete(val phrase: String, val bopomofo: String) : UserPhraseDialog

    /**
     * Holds the file rather than its phrases, which may be too many to save with the
     * activity; it is read again once the user confirms.
     */
    @Parcelize
    data class ConfirmRestore(val uri: Uri, val count: Int) : UserPhraseDialog

    @Parcelize
    data object ConfirmResetFirst : UserPhraseDialog

    @Parcelize
    data object ConfirmResetSecond : UserPhraseDialog

    @Parcelize
    data object AddPhrase : UserPhraseDialog
}

/**
 * The user phrases on show and what can be done to them. Compose calls in on the main thread,
 * the only one libchewing may be used from.
 */
private class UserPhraseManagerState(private val context: Context) {
    var allPhrases by mutableStateOf(emptyList<UserPhrase>())
        private set

    /** False while libchewing cannot be connected; the screen then offers nothing to do. */
    var chewingAvailable by mutableStateOf(true)
        private set

    /** Connects libchewing if need be, as the settings may run without the input method. */
    fun connect() = withChewing { ChewingUtil.ensureChewingConnected(context) }

    fun remove(phrase: String, bopomofo: String) = withChewing {
        ChewingBridge.chewing.userphraseRemove(phrase, bopomofo)
        ChewingUtil.flushContext(context)
    }

    /** Whether libchewing took [phrase]; false also when it could not be connected. */
    fun add(phrase: String, bopomofo: String): Boolean {
        var added = false
        withChewing {
            added = ChewingBridge.chewing.userphraseAdd(phrase, bopomofo) > 0
            if (added) ChewingUtil.flushContext(context)
        }
        return added
    }

    /** How many of [phrases] libchewing took, or null if it could not be connected. */
    fun addAll(phrases: List<UserPhrase>): Int? {
        var added = 0
        val connected = withChewing {
            added = phrases.count { ChewingBridge.chewing.userphraseAdd(it.phrase, it.bopomofo) > 0 }
            ChewingUtil.flushContext(context)
        }
        return added.takeIf { connected }
    }

    fun reset(): Boolean = withChewing { ChewingUtil.resetUserPhraseData(context) }

    /**
     * Runs [action], which uses libchewing, and lists the phrases again. If libchewing cannot
     * be connected, the screen says so instead (with a toast the first time); returns false then.
     */
    private fun withChewing(action: () -> Unit): Boolean = try {
        action()
        allPhrases = ChewingUtil.enumerateUserPhrases()
        chewingAvailable = true
        true
    } catch (e: Chewing.ChewingInitException) {
        Log.e(LOG_TAG, "libchewing is unavailable", e)
        if (chewingAvailable) context.toast(R.string.user_phrases_chewing_unavailable, Toast.LENGTH_LONG)
        allPhrases = emptyList()
        chewingAvailable = false
        false
    }
}

@Composable
fun UserPhraseManagerScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember(context) { UserPhraseManagerState(context) }
    var query by rememberSaveable { mutableStateOf("") }
    var dialog by rememberSaveable { mutableStateOf<UserPhraseDialog?>(null) }

    LifecycleResumeEffect(state) {
        state.connect()
        onPauseOrDispose {}
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)
    ) { uri -> uri?.let { scope.launch { exportUserPhrases(context, it) } } }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val phrases = phrasesToRestore(context, readUserPhrases(context, uri)) ?: return@launch
            if (phrases.isEmpty()) {
                context.toast(R.string.restore_no_data)
            } else {
                dialog = UserPhraseDialog.ConfirmRestore(uri, phrases.size)
            }
        }
    }

    val trimmedQuery = query.trim()
    val shownPhrases = remember(state.allPhrases, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            state.allPhrases
        } else {
            state.allPhrases.filter { it.phrase.contains(trimmedQuery) || it.bopomofo.contains(trimmedQuery) }
        }
    }
    val emptyMessage = when {
        !state.chewingAvailable -> R.string.user_phrases_chewing_unavailable
        trimmedQuery.isNotEmpty() -> R.string.search_user_phrases_no_results
        else -> R.string.no_user_phrases
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ActionBarHorizontalPadding, vertical = ActionBarVerticalPadding),
                horizontalArrangement = Arrangement.spacedBy(ActionButtonSpacing, Alignment.End),
            ) {
                SettingsButton(
                    stringResource(R.string.backup_user_phrases),
                    { backupLauncher.launch(BACKUP_FILE_NAME) },
                    enabled = state.chewingAvailable,
                )
                SettingsButton(
                    stringResource(R.string.restore_user_phrases),
                    { restoreLauncher.launch(arrayOf(RESTORE_MIME_TYPE)) },
                    enabled = state.chewingAvailable,
                )
                SettingsButton(
                    stringResource(R.string.reset_user_phrase_data),
                    { dialog = UserPhraseDialog.ConfirmResetFirst },
                    enabled = state.chewingAvailable,
                )
            }
            HorizontalDivider()
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SearchFieldHorizontalPadding, vertical = SearchFieldVerticalPadding),
                placeholder = { Text(stringResource(R.string.search_user_phrases_hint)) },
                leadingIcon = { Icon(painterResource(android.R.drawable.ic_menu_search), contentDescription = null) },
                singleLine = true,
                colors = settingsTextFieldColors(),
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (shownPhrases.isEmpty()) {
                    Text(
                        text = stringResource(emptyMessage),
                        modifier = Modifier.padding(horizontal = EmptyStateHorizontalPadding),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = EmptyStateTextSize,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = ListBottomPadding),
                    ) {
                        items(shownPhrases, key = { "${it.phrase}\u0000${it.bopomofo}" }) { userPhrase ->
                            UserPhraseItem(userPhrase) {
                                dialog = UserPhraseDialog.ConfirmDelete(userPhrase.phrase, userPhrase.bopomofo)
                            }
                        }
                    }
                }
            }
        }
        if (state.chewingAvailable) {
            FloatingActionButton(
                onClick = { dialog = UserPhraseDialog.AddPhrase },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(FabMargin),
            ) {
                Icon(painterResource(android.R.drawable.ic_input_add), contentDescription = stringResource(R.string.add_user_phrase))
            }
        }
    }

    // A dialog kept from before libchewing went away would act on nothing.
    if (state.chewingAvailable) {
        UserPhraseDialogs(dialog, state, onDialogChange = { dialog = it })
    }
}

/** Shows [dialog], if any, and carries out what the user confirms in it. */
@Composable
private fun UserPhraseDialogs(
    dialog: UserPhraseDialog?,
    state: UserPhraseManagerState,
    onDialogChange: (UserPhraseDialog?) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val dismiss = { onDialogChange(null) }
    when (dialog) {
        null -> Unit
        is UserPhraseDialog.ConfirmDelete -> ConfirmDialog(
            title = stringResource(R.string.delete_user_phrase_title),
            message = stringResource(R.string.delete_user_phrase_message, dialog.phrase),
            confirmLabel = stringResource(R.string.delete_user_phrase),
            onDismiss = dismiss,
        ) {
            dismiss()
            state.remove(dialog.phrase, dialog.bopomofo)
        }

        is UserPhraseDialog.ConfirmRestore -> ConfirmDialog(
            title = stringResource(R.string.restore_user_phrases),
            message = stringResource(R.string.restore_confirm_message, dialog.count),
            confirmLabel = stringResource(R.string.restore_user_phrases),
            onDismiss = dismiss,
        ) {
            dismiss()
            // Back on the main thread after reading: libchewing may only be touched from there.
            scope.launch {
                val phrases = phrasesToRestore(context, readUserPhrases(context, dialog.uri)) ?: return@launch
                state.addAll(phrases)?.let { added -> context.toast(resources.getString(R.string.restore_success, added)) }
            }
        }

        // Asked twice on purpose: there is no undo for this one.
        UserPhraseDialog.ConfirmResetFirst -> ConfirmDialog(
            title = stringResource(R.string.reset_user_phrase_data),
            message = stringResource(R.string.reset_user_phrase_data_confirm_first),
            confirmLabel = stringResource(R.string.reset_user_phrase_data),
            onDismiss = dismiss,
        ) { onDialogChange(UserPhraseDialog.ConfirmResetSecond) }

        UserPhraseDialog.ConfirmResetSecond -> ConfirmDialog(
            title = stringResource(R.string.reset_user_phrase_data),
            message = stringResource(R.string.reset_user_phrase_data_confirm_second),
            confirmLabel = stringResource(R.string.reset_user_phrase_data),
            onDismiss = dismiss,
        ) {
            dismiss()
            if (state.reset()) context.toast(R.string.reset_user_phrase_data_done)
        }

        UserPhraseDialog.AddPhrase -> AddUserPhraseDialog(onDismiss = dismiss) { phrase, bopomofo ->
            if (phrase.isEmpty() || bopomofo.isEmpty()) {
                context.toast(R.string.user_phrase_input_empty)
                return@AddUserPhraseDialog
            }
            dismiss()
            if (!state.add(phrase, bopomofo) && state.chewingAvailable) {
                context.toast(R.string.user_phrase_add_failed)
            }
        }
    }
}

@Composable
private fun UserPhraseItem(userPhrase: UserPhrase, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ItemStartPadding, end = ItemEndPadding, top = ItemVerticalPadding, bottom = ItemVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = userPhrase.phrase, fontSize = PhraseTextSize, fontWeight = FontWeight.Bold)
            Text(
                text = userPhrase.bopomofo,
                fontSize = BopomofoTextSize,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                painterResource(android.R.drawable.ic_menu_delete),
                contentDescription = stringResource(R.string.delete_user_phrase),
            )
        }
    }
}

@Composable
private fun AddUserPhraseDialog(onDismiss: () -> Unit, onAdd: (phrase: String, bopomofo: String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phrase by rememberSaveable { mutableStateOf("") }
    var manualBopomofo by rememberSaveable { mutableStateOf("") }
    // Once analyzed, the dropdown of suggested readings replaces the manual field; kept, like
    // the rest, across a rotation. An ArrayList, so that it can be saved.
    var combinations by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var chosenBopomofo by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_user_phrase)) },
        text = {
            Column {
                OutlinedTextField(
                    value = phrase,
                    onValueChange = {
                        phrase = it
                        // readings of what the phrase was no longer apply
                        combinations = arrayListOf()
                        chosenBopomofo = ""
                    },
                    label = { Text(stringResource(R.string.user_phrase_input_hint)) },
                    singleLine = true,
                    colors = settingsTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                FilledTonalButton(
                    onClick = {
                        val trimmed = phrase.trim()
                        if (trimmed.isEmpty()) return@FilledTonalButton
                        scope.launch {
                            // The first time, this reads the whole word list: not on the main thread.
                            withContext(Dispatchers.IO) { BopomofoLookup.init(context) }
                            val found = BopomofoLookup.generateCombinations(trimmed)
                            if (found.isEmpty()) {
                                context.toast(R.string.analyze_bopomofo_no_results)
                            } else {
                                combinations = ArrayList(found)
                                chosenBopomofo = found.first()
                            }
                        }
                    },
                    modifier = Modifier.padding(top = DialogFieldSpacing),
                ) {
                    Text(stringResource(R.string.analyze_bopomofo))
                }
                if (combinations.isNotEmpty()) {
                    DropdownPreference(
                        entries = combinations,
                        values = combinations,
                        selected = chosenBopomofo,
                        onSelected = { chosenBopomofo = it },
                        label = stringResource(R.string.bopomofo_input_hint),
                    )
                } else {
                    OutlinedTextField(
                        value = manualBopomofo,
                        onValueChange = { manualBopomofo = it },
                        label = { Text(stringResource(R.string.bopomofo_input_hint)) },
                        singleLine = true,
                        colors = settingsTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = DialogFieldSpacing),
                    )
                }
                Text(
                    text = stringResource(R.string.analyze_bopomofo_hint),
                    modifier = Modifier.padding(top = DialogHintSpacing),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = DialogHintTextSize,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val bopomofo = if (combinations.isNotEmpty()) chosenBopomofo else manualBopomofo
                onAdd(phrase.trim(), bopomofo.trim())
            }) {
                Text(stringResource(R.string.add_user_phrase))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

private fun Context.toast(@StringRes message: Int, duration: Int = Toast.LENGTH_SHORT) {
    Toast.makeText(this, message, duration).show()
}

private fun Context.toast(message: String, duration: Int = Toast.LENGTH_SHORT) {
    Toast.makeText(this, message, duration).show()
}

/**
 * Writes the user phrases to the file at [uri]. They are listed on the main thread, the only
 * one libchewing may be used from, and written off it: the provider may be slow.
 */
private suspend fun exportUserPhrases(context: Context, uri: Uri) {
    val phrases = ChewingUtil.enumerateUserPhrases()
    if (phrases.isEmpty()) {
        context.toast(R.string.no_user_phrases)
        return
    }

    val written = withContext(Dispatchers.IO) {
        try {
            // "wt" truncates a file being written over; some providers leave the old tail with "w".
            val outputStream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("No stream to write the backup to")
            OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                writer.write(UserPhraseCsv.format(phrases))
            }
            true
        } catch (e: Exception) {
            Log.e(LOG_TAG, "Failed to export user phrases", e)
            false
        }
    }
    if (written) {
        context.toast(context.getString(R.string.backup_success, phrases.size))
    } else {
        context.toast(R.string.backup_failed)
    }
}

/**
 * Reads and checks the file at [uri], off the main thread: the user may have picked anything,
 * from a slow cloud provider, and [UserPhraseCsv.parse] stops at its size limit. Null if it
 * could not be read at all.
 */
private suspend fun readUserPhrases(context: Context, uri: Uri): UserPhraseCsv.ParseResult? =
    withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                InputStreamReader(inputStream, Charsets.UTF_8).use(UserPhraseCsv::parse)
            } ?: UserPhraseCsv.ParseResult.UnreadableFile
        } catch (e: Exception) {
            Log.e(LOG_TAG, "Failed to import user phrases", e)
            null
        }
    }

/** The phrases [result] holds, or null after telling the user why there are none to restore. */
private fun phrasesToRestore(context: Context, result: UserPhraseCsv.ParseResult?): List<UserPhrase>? = when (result) {
    null -> {
        context.toast(R.string.restore_failed)
        null
    }

    is UserPhraseCsv.ParseResult.Success -> result.phrases
    else -> {
        val message = describeParseFailure(context, result)
        Log.w(LOG_TAG, "CSV validation failed: $message")
        context.toast(message, Toast.LENGTH_LONG)
        null
    }
}

private fun describeParseFailure(context: Context, result: UserPhraseCsv.ParseResult): String = when (result) {
    is UserPhraseCsv.ParseResult.UnreadableFile -> context.getString(R.string.restore_invalid_file)
    is UserPhraseCsv.ParseResult.UnexpectedHeader -> context.getString(R.string.restore_invalid_header)
    is UserPhraseCsv.ParseResult.MalformedRow ->
        context.getString(R.string.restore_malformed_row, result.lineNumber)

    is UserPhraseCsv.ParseResult.InvalidBopomofo ->
        context.getString(R.string.restore_invalid_bopomofo, result.lineNumber)

    is UserPhraseCsv.ParseResult.Success -> ""
}
