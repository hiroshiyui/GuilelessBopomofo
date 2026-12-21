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

package org.ghostsinthelab.apps.guilelessbopomofo.ui.ime

import android.os.Build
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.ghostsinthelab.apps.guilelessbopomofo.BuildConfig
import org.ghostsinthelab.apps.guilelessbopomofo.ChewingUtil
import org.ghostsinthelab.apps.guilelessbopomofo.R
import org.ghostsinthelab.apps.guilelessbopomofo.enums.Layout
import org.ghostsinthelab.apps.guilelessbopomofo.enums.DirectionKey
import org.ghostsinthelab.apps.guilelessbopomofo.events.ImeAction
import org.ghostsinthelab.apps.guilelessbopomofo.keys.ImeHost
import org.ghostsinthelab.apps.guilelessbopomofo.keys.virtual.SuggestionButton
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.KeyboardSpecs
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.KeyboardVariant
import org.ghostsinthelab.apps.guilelessbopomofo.ui.ime.layouts.SoftKeyboard
import org.ghostsinthelab.apps.guilelessbopomofo.ui.settings.SettingsCurrentValue
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessColors
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessDimens
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.GuilelessFonts
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.LocalGuilelessThemeExtras
import org.ghostsinthelab.apps.guilelessbopomofo.ui.theme.cappedAtFontScale
import org.ghostsinthelab.apps.guilelessbopomofo.utils.Haptics
import org.ghostsinthelab.apps.guilelessbopomofo.utils.Vibratable
import java.text.BreakIterator
import kotlin.math.abs

/**
 * Resource id the input view answers to, for UI Automator, as the root of the old
 * `ime_layout.xml` did.
 */
const val IME_ROOT_TEST_TAG = "keyboardView"

/** The whole input view: buffers or suggestions, then whichever panel [uiState] asks for. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ImeRoot(uiState: ImeUiState, host: ImeHost) {
    CompositionLocalProvider(LocalImeHost provides host, LocalOutlineKeys provides uiState.outlineKeys) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                // UI Automator tests (debug builds) find the input view by this tag.
                .then(if (BuildConfig.DEBUG) Modifier.semantics { testTagsAsResourceId = true } else Modifier)
                .testTag(IME_ROOT_TEST_TAG),
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (uiState.showBuffers) {
                    BufferArea(uiState)
                }
                if (uiState.suggestions.isNotEmpty()) {
                    SuggestionStrip(uiState.suggestions)
                }
                KeyboardPanel(
                    uiState,
                    Modifier.padding(vertical = GuilelessDimens.KeyboardPanelVerticalPadding),
                )
                BottomGradientSpacer()
            }
        }
    }
}

@Composable
private fun KeyboardPanel(uiState: ImeUiState, modifier: Modifier = Modifier) {
    val variant = currentKeyboardVariant()
    when (uiState.layout) {
        Layout.MAIN -> rememberKeyboardSpec(uiState.softKeyboard, variant)
            ?.let { Keyboard(it, uiState, modifier) }
            ?: PhoneKeypad(uiState, modifier)

        Layout.QWERTY -> Keyboard(requireNotNull(rememberKeyboardSpec(SoftKeyboard.QWERTY, variant)), uiState, modifier)
        Layout.CANDIDATES, Layout.SYMBOLS -> CandidatesPanel(uiState, modifier)
        Layout.COMPACT -> CompactBar(uiState, modifier)
    }
}

/** The spec is built anew only when the keyboard or the screen changes, not on every recomposition. */
@Composable
private fun rememberKeyboardSpec(keyboard: SoftKeyboard, variant: KeyboardVariant) =
    remember(keyboard, variant) { KeyboardSpecs.of(keyboard, variant) }

/**
 * From Android 15 on the input view reaches down behind the navigation bar; fill that part
 * with a gradient rather than leave the keys under it. With gesture navigation the system
 * reports the IME's own back/switcher bar as a caption bar inset, taller than the gesture
 * handle that [WindowInsets.navigationBars] covers, so take whichever is larger.
 */
@Composable
private fun BottomGradientSpacer() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsBottomHeight(WindowInsets.navigationBars.union(WindowInsets.captionBar))
            .background(BottomGradient),
    )
}

private val BottomGradient = Brush.verticalGradient(
    0f to Color.Transparent,
    0.2f to Color(0x11AAAAAA),
    1f to Color(0x7C666666),
)

/** The pre-edit and Bopomofo buffers, side by side, wrapping when they get long. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BufferArea(uiState: ImeUiState) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = GuilelessDimens.BufferElevation,
    ) {
        // One thing to a screen reader, read again as it changes; but never a password out loud
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    if (!uiState.inPasswordField) liveRegion = LiveRegionMode.Polite
                },
        ) {
            PreEditBufferText(uiState)
            Text(
                text = uiState.bopomofoText,
                modifier = Modifier
                    .heightIn(min = GuilelessDimens.BufferMinHeight)
                    .background(GuilelessColors.BopomofoBufferBackground)
                    .padding(horizontal = GuilelessDimens.BopomofoBufferPadding),
                color = GuilelessColors.BopomofoBufferText,
                style = BufferTextStyle,
            )
        }
    }
}

private val BufferTextStyle = TextStyle(
    fontFamily = GuilelessFonts.Buffer,
    fontSize = GuilelessDimens.BufferTextSize,
    lineHeight = GuilelessDimens.BufferLineHeight,
)

/**
 * The converted text, the character under the cursor underlined. Touching a character moves
 * the cursor there and offers the candidates for it.
 */
@VisibleForTesting
@Composable
internal fun PreEditBufferText(uiState: ImeUiState) {
    val host = LocalImeHost.current
    val context = host.context
    val layoutDirection = LocalLayoutDirection.current
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val text = uiState.preEditText
    val cursorIndex = uiState.preEditCursorIndex

    // Keep the text clear of the edges, so the characters at either end are easy to hit.
    val padding = when {
        text.isEmpty() -> PaddingValues(0.dp)
        uiState.preEditCursorAtEnd -> PaddingValues(
            start = GuilelessDimens.PreEditBufferPadding, end = GuilelessDimens.PreEditBufferPadding * 2
        )

        else -> PaddingValues(horizontal = GuilelessDimens.PreEditBufferPadding)
    }
    val currentPadding by rememberUpdatedState(padding)

    // Without a touch, the cursor moves by these; the same arrows a physical keyboard sends.
    val moveLeft = stringResource(R.string.pre_edit_move_cursor_left)
    val moveRight = stringResource(R.string.pre_edit_move_cursor_right)
    val cursorActions = remember(moveLeft, moveRight, host) {
        listOf(
            CustomAccessibilityAction(moveLeft) { moveCursor(host, DirectionKey.LEFT) },
            CustomAccessibilityAction(moveRight) { moveCursor(host, DirectionKey.RIGHT) },
        )
    }

    // The underline, for whom cannot see it.
    val cursorRange = text.utf16RangeOfCharacter(cursorIndex)
    val cursorPosition = cursorRange?.let {
        stringResource(R.string.pre_edit_cursor_on, text.substring(it), cursorIndex + 1, text.characterCount())
    } ?: stringResource(R.string.pre_edit_cursor_at_end)

    Text(
        text = buildAnnotatedString {
            append(text)
            cursorRange?.let { range ->
                addStyle(SpanStyle(textDecoration = TextDecoration.Underline), range.first, range.last + 1)
            }
        },
        modifier = Modifier
            .background(GuilelessColors.PreEditBufferBackground)
            .pointerInput(context, layoutDirection) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val startPadding = currentPadding.calculateLeftPadding(layoutDirection).toPx()
                    // the padding is horizontal only
                    val offset = textLayout?.characterIndexAt(down.position.x - startPadding, down.position.y) ?: 0
                    Haptics.performVibration(context, Vibratable.VibrationStrength.LIGHT)
                    if (waitForUpOrCancellation() != null) {
                        host.dispatch(ImeAction.PreEditBufferTouched(offset))
                    }
                }
            }
            .padding(padding)
            .semantics {
                if (text.isNotEmpty()) {
                    customActions = cursorActions
                    stateDescription = cursorPosition
                }
            },
        color = GuilelessColors.PreEditBufferText,
        style = BufferTextStyle,
        onTextLayout = { textLayout = it },
    )
}

// libchewing counts the buffer in grapheme clusters, the characters a reader sees, and Compose
// text in UTF-16 units. An Ext-B Han character takes two units, and an emoji may take many: 👍🏽
// four, 👨‍👩‍👧 eight. Both sides follow Unicode's extended grapheme clusters (UAX #29).

/** Where each character of this string starts, in UTF-16 units, followed by its length. */
private fun String.characterBoundaries(): IntArray {
    val breaks = BreakIterator.getCharacterInstance().also { it.setText(this) }
    return generateSequence(breaks.first()) { breaks.next().takeIf { it != BreakIterator.DONE } }.toList().toIntArray()
}

/** How many characters (grapheme clusters) this string has. */
internal fun String.characterCount(): Int = characterBoundaries().size - 1

/**
 * The character of this single line drawn at [x], which [edgeAt] tells the horizontal position
 * of any UTF-16 offset for; the character count if [x] lies past the end, 0 if before the start.
 */
internal fun String.characterIndexAt(x: Float, edgeAt: (utf16Offset: Int) -> Float): Int {
    val edges = characterBoundaries().map(edgeAt)
    val count = edges.size - 1
    val touched = (0 until count).firstOrNull { i ->
        x >= minOf(edges[i], edges[i + 1]) && x < maxOf(edges[i], edges[i + 1])
    }
    return touched ?: if (abs(x - edges.last()) < abs(x - edges.first())) count else 0
}

/**
 * The character drawn at ([x], [y]) of this text, which may have wrapped onto several lines.
 * Past the end of a line that is its last character; only past the end of the text is it the
 * character count.
 */
internal fun TextLayoutResult.characterIndexAt(x: Float, y: Float): Int {
    // the text as it was laid out, which these offsets belong to
    val text = layoutInput.text.text
    val line = getLineForVerticalPosition(y)
    val start = getLineStart(line)
    val end = getLineEnd(line)
    val isLastLine = line == lineCount - 1

    val lineText = text.substring(start, end)
    val indexInLine = lineText.characterIndexAt(x) { offsetInLine ->
        val offset = start + offsetInLine
        when {
            // The offset a line wraps at is also where the next line starts, and that is the
            // position getHorizontalPosition() gives for it.
            offset < end || isLastLine -> getHorizontalPosition(offset, usePrimaryDirection = true)
            getParagraphDirection(start) == ResolvedTextDirection.Rtl -> getLineLeft(line)
            else -> getLineRight(line)
        }
    }
    val lastIndexInLine = lineText.characterCount() - if (isLastLine) 0 else 1
    return text.substring(0, start).characterCount() + indexInLine.coerceAtMost(lastIndexInLine)
}

/** The UTF-16 units of this string's [characterIndex]-th character, or null if there is none. */
internal fun String.utf16RangeOfCharacter(characterIndex: Int): IntRange? {
    val boundaries = characterBoundaries()
    if (characterIndex !in 0 until boundaries.size - 1) return null
    return boundaries[characterIndex] until boundaries[characterIndex + 1]
}

/** English words to pick from, most likely first; swipe it for the less likely ones. */
@VisibleForTesting
@Composable
internal fun SuggestionStrip(words: List<String>) {
    val listState = rememberLazyListState()
    // A new list starts from its beginning.
    LaunchedEffect(words) { listState.scrollToItem(0) }

    LazyRow(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .height(GuilelessDimens.SuggestionStripHeight),
        contentPadding = PaddingValues(horizontal = GuilelessDimens.SuggestionStripPadding),
    ) {
        items(words, key = { it }) { word ->
            val virtualKey = remember(word) { SuggestionButton(word) }
            KeySurface(
                key = virtualKey,
                minHeight = GuilelessDimens.SuggestionStripHeight,
                background = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = GuilelessDimens.SuggestionMargin),
            ) {
                Text(
                    text = word,
                    modifier = Modifier
                        .widthIn(min = GuilelessDimens.SuggestionMinWidth)
                        .padding(horizontal = GuilelessDimens.SuggestionHorizontalPadding),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = GuilelessDimens.SuggestionTextSize.cappedAtFontScale(GuilelessDimens.SuggestionMaxFontScale),
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private val CompactBarSpacing = 8.dp
private val CompactBarValueSpacing = 2.dp

/**
 * What is left of the keyboard with a physical one attached: which modes are on, centred in
 * the panel as the old KeyboardPanel's gravity had it.
 */
@Composable
private fun CompactBar(uiState: ImeUiState, modifier: Modifier = Modifier) {
    Row(
        // one thing to a screen reader: "Mode: Bopomofo, half width"
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_guileless_bopomofo_statusbar_icon),
            contentDescription = stringResource(R.string.app_name),
        )
        Text(
            text = stringResource(R.string.current_mode),
            modifier = Modifier.padding(start = CompactBarSpacing),
            color = LocalGuilelessThemeExtras.current.primaryText,
            fontWeight = FontWeight.Bold,
        )
        SettingsCurrentValue(
            text = stringResource(if (uiState.compactChineseMode) R.string.mode_bopomofo else R.string.mode_alphanumerical),
            modifier = Modifier.padding(start = CompactBarValueSpacing),
        )
        Text(
            text = stringResource(if (uiState.compactFullWidth) R.string.full_width_mode else R.string.half_width_mode),
            modifier = Modifier.padding(start = CompactBarSpacing),
        )
    }
}

// Only with libchewing there: without it the buffers hold nothing to move through.
private fun moveCursor(host: ImeHost, direction: DirectionKey): Boolean {
    if (!host.isChewingConnected) return false
    ChewingUtil.moveCursorHorizontally(host, direction)
    return true
}
