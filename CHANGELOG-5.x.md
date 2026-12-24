# Changelog — 5.x

## 5.3.9
- Fixed the native libraries depending on where they are built, which kept the published APKs from matching a build of the same commit elsewhere. `libchewing.so` named the crates' source files by their path in the builder's Cargo home, which also gave away the home directory; that path is now remapped to `/cargo`, and the C/C++ sources to relative paths. The native libraries built here no longer carry a linker build ID. Release builds of one commit from different checkouts and Cargo homes are now byte-identical.
- Updated the Ruby dependencies of the release tooling.

## 5.3.8
- Fixed the hidden keyboard taking the Back gesture on early Android 13 builds, in every app. There the framework registers the input method window's back callback at the default priority and never removes it once the keyboard hides. `android:enableOnBackInvokedCallback` is now off on API 33 only, through a resource. Affected since 3.7.3.
- Fixed the Back key closing the app along with the keyboard on Android 16. The keyboard was hidden before Back was passed on, so Android found nothing left to hide and gave the same press to the app. Hiding on Back is now left to `InputMethodService`; the Back gesture was not affected.
- Fixed touching characters in a pre-edit buffer that wraps: those at the right edge and on later lines could not be selected. A touch is now matched to its line first, then to a character in that line. Affected since 5.3.4.
- Fixed touching the pre-edit buffer while a syllable is half typed. libchewing takes no cursor key in that state, so the touched character was underlined but the candidates belonged to another one. The unfinished syllable is now discarded first, and likewise before the symbol picker opens, which offered the wrong candidates.
- Fixed the on-screen Shift staying pressed or locked after the keyboard hides, into the next text field or app.
- Fixed Han characters outside the BMP counting as two: the user phrase manager found no readings for phrases containing them, and listed a single one as a phrase.
- Added tests for each of these except the Android 16 Back key, whose existing UI tests now pass there.

## 5.3.7
- Upgraded libchewing to master `c130b320`, with libchewing-data 2026.12.19. `symbols.dat` now carries the full emoji sets up to Emoji 18.0, emoji with the presentation selector U+FE0F (❤️, ✈️), and the new 旅遊與地點 and 旗幟 categories with multi-code-point flags (🏳️‍🌈, 🇹🇼, tag sequences). This lifts the 5.3.4 limitation that the symbol menu offered only single-code-point emoji. libchewing also adds the option `chewing.auto_commit_symbols`, on by default, so the app keeps its behavior unchanged; a character typed while composing that maps to no symbol is now inserted into the pre-edit buffer instead of being ignored; and the decoder closes each path with an end-of-sentence marker.
- Added an instrumented test that selects and commits emoji through the symbol menu, from single code points to ZWJ, regional-indicator and tag-sequence flags, and checks the candidate counts of the emoji categories so that each flag counts as one grapheme cluster.

## 5.3.6
- Changed a hardware Esc on the main keyboard to go to libchewing before it hides the input view, so one Esc too many no longer puts the keyboard away with typing still in it. Esc still steps out of the candidates or the symbols first; while anything is being typed it calls `handleEsc()` with libchewing's default options, which clears a half-typed Bopomofo syllable and keeps the pre-edit buffer; with nothing typed it hides the input view. `ImeAction.StepBack` replaced `RequestHideIme`, which only Esc used.

## 5.3.5
- Upgraded libchewing to master `e90df2f9`. The decoder's correction bonus and manual-selection boost now scale with the input length of the word, so a user's correction or pick of a multi-syllable word wins out more reliably. The C API and libchewing-data (2026.12.10) are unchanged.

## 5.3.4
- Fixed the cursor landing past an emoji touched in the pre-edit buffer (GitHub issue #11). libchewing counts its buffer and cursor in grapheme clusters, but the input view mapped touches by code points, so an emoji of several scalars (👍🏽, 🇹🇼, 👨‍👩‍👧, ❤️, 1️⃣) sent the cursor past it; and `getOffsetForPosition()` rounded a touch to the nearest boundary, so the right half of a character selected the next one. The input view now counts grapheme clusters with `BreakIterator` and hit-tests a touch against each character's edges; the cursor's accessibility description counts the same way.
- Known limitation: grapheme clusters are now handled end to end, but the symbol table shipped by libchewing-data (`symbols.dat`) still lists only single-code-point emoji, so multi-scalar emoji are not offered in the symbol menu yet.
- Upgraded libchewing to master `cb582fe2`, with libchewing-data 2026.12.10. A user's correction among same-sound variants (他她它牠祂, 的得地) now suppresses the others, and conversion rules no longer override a user correction. The default user data directory moved on Windows only; the C API is unchanged.
- Added tests for emoji in the pre-edit buffer: a Compose test that touches each emoji as drawn, an instrumented test against libchewing with a symbol table of multi-scalar emoji, and unit tests of the grapheme-cluster hit-testing.

## 5.3.3
- Upgraded libchewing to master `eb570c48`. The pre-edit buffer now holds up to 250 syllables before libchewing commits its start, instead of 39 (`MAX_PHONE_SEQ_LEN` 50 to 261); the app keeps libchewing's default `auto_commit_threshold`, so users get the longer buffer. libchewing no longer ships `profile.json.gz`, which the F-Droid scanner had to delete, and libchewing-data stays at 2026.12.2.

## 5.3.2
- Fixed the release build on the F-Droid build server: a bare `rustup toolchain install` reads `rust-toolchain.toml` only from rustup 1.28 on, and the server's Debian trixie rustup 1.27.1 demanded a toolchain argument. `installSpecifiedRustToolchain` now reads the channel and targets from `rust-toolchain.toml` and passes them to rustup by name.

## 5.3.1
- Upgraded libchewing to master `6ab90509`, with libchewing-data 2026.12.2: faster decoding, and the user dictionary's `insert_with_pref()`.
- Fixed a crash in the English suggestion strip right after a space: a learned next word that the bigram list also had was offered twice, and the `LazyRow` keyed by word threw. `EnglishPrediction.rank()` now drops repeats there too.
- Fixed uncommitted text carrying over to the next text field or app, where Enter committed it and libchewing could learn it even from incognito fields. `onFinishInput()` discards the buffers and closes the candidates, and a `TextFieldTracker` does the same when moving between fields of one screen, which only restarts input.
- Left every hardware Ctrl shortcut to the app instead of replaying Ctrl-A/Z/X/C/V/R through `performContextMenuAction()`, which apps on a plain `BaseInputConnection` ignore; Ctrl-X/C/V now work in terminals and editors too. The pre-edit buffer is committed first.
- Fixed hardware keys the IME does not take reaching the app twice, so Tab and Forward Delete acted twice. Each key-up now goes the way its key-down went. Also: unused Ctrl/Alt shortcuts reach the app, volume keys work unless candidates are open, every keypad printing key types past libchewing after the pre-edit buffer, the on-screen Shift no longer leaves Shift held in the field, Shift/Alt-Space no longer toggles on auto-repeat, and phone and number fields give the Chinese/English mode back.
- Kept removed user phrases out of the user phrase manager and its backups: libchewing bans a removed phrase of more than one syllable, and its enumeration lists banned entries as well, so phrases that a lookup no longer finds are treated as soft-deleted.
- Made libchewing failures recoverable: a native library that fails to load is reported by `connect()` as `ChewingInitException` (now an `Exception`) instead of crashing in a static initializer; a failed reconnect still notifies listeners and shows libchewing as unavailable in the user phrase manager; dictionaries are copied to a `.partial` file and renamed into place, with the version stamp written last.
- Hardened the JNI bridge: no calls with an exception pending, selection keys clamped to `MAX_SELKEY`, unpaired surrogates sent as U+FFFD, per-key verbose logs compiled out of release builds, and the unused `free()` removed.
- Fixed English word history races: a save during the initial read no longer overwrites the stored history, and only data proven unreadable is erased.
- Excluded app data from Android 12+ device-to-device transfers, as `allowBackup="false"` already did for backups.
- Removed the `installRustup` Gradle task, which could never run: rustup is now a stated prerequisite, and the build installs the pinned toolchain through it.
- Clarified the two learning settings' descriptions.
- Added about 170 tests, among them UI Automator tests of typing through the real IME, libchewing failure paths, JNI edge cases, a property test of English suggestions, Keystore cipher tests, and Robolectric tests of the settings screens; added opt-in JaCoCo coverage reports for unit and instrumented tests (`-Pcoverage`); held the rotation in UI tests to keep them from flaking.

## 5.3.0
- Upgraded libchewing from 0.13.1 to 0.14.0-rc.3 (`6f6d0f33`), with libchewing-data 2026.11.29. The v4 dictionary (`static_dict.bin`, `static_words.bin`) and bigram language model (`static_lm.bin`) replace `tsi.dat` and `word.dat`, and candidates are ranked by context, learned bigrams and manual corrections included. The obsolete `tsi.dat`, `word.dat` and `rare_dict.bin` are deleted from the app's data directory and from the build's assets.
- Migrated the user phrases to libchewing's `v4/` user data directory: `userhash.dat` is copied to `chewing.dat`, which 0.14 converts into `v4/user_dict.csv` on its first start. The original stays for older builds; a reset deletes `v4/` and all the old files.
- Caught libchewing 0.14's silent fallback: `chewing_new2()` never fails, but without its dictionaries or after a failed migration it opens a context that converts nothing. A first start that writes no user dictionary is retried once, and a second failure throws `ChewingInitException`, which the service catches. A failed `chewing_Reset()` now frees the context.
- Reinstalled the dictionaries whenever the libchewing commit changes (`BuildConfig.CHEWING_REVISION`), not only the version name, and rebuilt them in the build when chewing-cli changes.
- Added a "Learning from your typing" setting (`chewing.auto_learn_user_history`, on by default) with a "Learn new words" option (`chewing.auto_learn_new_words`, off), and a Space cycling setting (`chewing.cycle_first_n_selects`, 2 to 5 candidates) shown while Space is the selection key. libchewing never learns in password fields or fields that set `IME_FLAG_NO_PERSONALIZED_LEARNING`.
- Added an opt-in English word history ("Learn from the words I choose?", off by default): tapped suggestions from the built-in word list are counted with the word before them and ranked ahead of the lists. The history lives in `noBackupFilesDir`, sealed with AES-256-GCM under an Android Keystore key and capped at 2,000 pairs; turning learning off or "Clear learned words" deletes it and its key.
- Updated the privacy policy on what is learned and how to turn it off, and the README's build steps: building now needs Git LFS for the language model sources in libchewing's nested `data` submodule.
- Added instrumented tests for the libchewing 0.14 integration, each in a data directory of its own: the JNI bridge and new options, installing dictionaries, migrating 0.13 user data, the learning and Space cycling settings, and the Shift punctuation table against what libchewing types.

## 5.2.3
- Fixed the user phrase manager crashing with Compose's "Key … was already used" `IllegalArgumentException`. libchewing's `TrieBuf::entries_iter` lists a user phrase twice, once from the trie on disk and once from the in-memory B-tree, while a frequency change to it (from using the phrase) waits to be saved; the manager keys its `LazyColumn` by phrase and Bopomofo. `ChewingUtil.enumerateUserPhrases()` now drops repeats, which also keeps them out of CSV backups.
- Added `UserPhraseManagerInstrumentedTest`, which makes libchewing list a phrase twice and checks that `enumerateUserPhrases()` and `UserPhraseManagerScreen` show it once.

## 5.2.2
- Added a table of libchewing's Shift + key punctuation shortcuts to the physical keyboard tips card: for each of the 21 chords it lists the key, the symbol it sends (on a US layout) and the full-width punctuation libchewing puts out, taken from libchewing's `SPECIAL_SYMBOLS`. "Shift" and the keys are drawn as key caps, each row reads as one item to screen readers, and the heading and column titles are translated into Traditional Chinese and Japanese.

## 5.2.1
- Fixed the pre-edit buffer's "move cursor left/right" accessibility actions, which only re-read libchewing's cursor and never moved it, leaving every character before the last out of a screen reader's reach. The buffer now also states the cursor position through a state description.
- Exposed long presses (common punctuation, input method picker) to accessibility services, and made an accessibility click on the IME switch key work when the double-touch switch is enabled (`VirtualKey.onAccessibilityClick`).
- Stopped announcing the buffers as a live region in password fields (`EnglishWords.isPasswordField`, `ImeUiState.inPasswordField`).
- Capped the font scale of candidates (1.3x) and suggestions (1.5x), whose fixed-height boxes cut the text off at large font sizes.
- Raised contrast in the settings: the selected tab label, and selected radio buttons, switches, sliders and focused text fields, now use the primary text color instead of the theme's too-faint secondary and primary.
- Laid the physical keyboard tips out as a bulleted list with a hanging indent, the bullet drawn by Compose rather than typed into the translated strings and hidden from screen readers, and set them in an information card.

## 5.2.0
- Made the on-screen keyboard usable with screen readers. Every key surface is one Button node with a label and a click action: Bopomofo keys read their symbols (taken from the keycap drawable's name, `KeyLabels`), function keys their action, Enter the editor action it will perform, candidates and suggestions their text. The compact keypad's swipe keys offer what their swipes type as accessibility actions.
- Announced keyboard state: the Shift key carries a state description (off, on for the next key, locked) and shows a dot or a bar under its arrow so the state no longer rests on color alone; the pre-edit buffer is a polite live region with "move cursor left/right" actions; the candidates panel is a titled pane; the compact bar and each paged candidate read as one node.
- Fixed glyph contrast on the colored keys: each Shift state draws its glyph in the color that belongs to its background, and the dark theme's Enter glyph uses base10, so every glyph-on-key pairing passes 3:1.
- Added an Accessibility section to the user interface settings with an optional 1dp outline around every key face (`USER_OUTLINE_KEYS`, off by default). Key preferences (height, IME switch key, outline) now apply the moment they change rather than at the next layout switch.
- Raised the key height floor to 48dp; a smaller saved value is lifted to it.
- Named the settings sliders for screen readers and marked the screen and section titles as headings. The settings header keeps its version line clear of the edges at large font sizes.
- Let a physical Enter perform the text field's editor action (Send, Done, ...) in multi-line fields too, with Shift+Enter or Alt+Enter for a line break; the on-screen Enter keeps Android's rule (a line break in multi-line fields) and shows an icon for the action it will perform (Send, Search, Go/Next, Previous, Done).
- Stripped the off-canvas paths from the 181 keycap and 8 key icon vectors, which carried every other glyph of their Inkscape sheet: 10,073 of 10,446 paths never drew. Each was verified pixel for pixel against its original. The drawables shrink from 7.8MB to under 1MB, the release APK from 13.0MB to 10.3MB, and keyboard composition is markedly faster.
- Added screenshots of every settings tab and refreshed the phone and tablet screenshots in `README.md` and the store listing.

## 5.1.6
- Added the hotkeys the physical keyboard tips were missing against `README.md`: Shift+Enter or Alt+Enter for a line break where Enter would submit, a long press of the right Shift for the punctuation candidates, and the ` key for the symbol categories, with ← and → paging. Enter, the arrows and ` are drawn as key caps by Libertinus Keyboard like the other key names.
- Reworded each tip to name the feature first and the keys after, and laid the tips out as a full-width list below the info icon, one tip per line with a solid bullet and a gap between tips. The lead-in line is its own string, `tips_using_physical_keyboard_intro`.
- Labelled the candidate selection key choices in capitals (`QWERTYUIOP`, `ASDFGHJKL;` and the rest), as physical key caps are printed; the stored preference names and the key codes passed to libchewing are unchanged.
- Upgraded the Android Gradle Plugin to 9.5.1.

## 5.1.5
- Set the physical key names in the physical keyboard tips (Shift, Alt, Space, I) in Libertinus Keyboard, whose `liga` ligatures draw each name as one key cap. The Traditional Chinese and Japanese tips now name the space bar "Space", since the font only ligates the English key names. The font (SIL Open Font License 1.1) ships as a font resource with its license in assets, credited in `NOTICES.md`.
- Drew the candidate selection key choices (`1234567890`, `asdfghjkl;` and the rest) as a row of key caps in the same typeface, one cap per key.
- Generalized the settings' bold-markup string helper into `markupStringResource`, which takes the span style the `<b>` markup stands for, and gave `RadioGroupPreference` an optional label style.

## 5.1.4
- Moved the last logic out of `GuilelessBopomofoService`: carrying out the Enter key into `EnterKeyAction`, and preference changes to the classes that own them, `KeyboardController` for the layout keys and `EnglishSuggestions` for the prediction keys, each covered by tests.

## 5.1.3
- Made punctuation typed right after a chosen English suggestion close up against the word: the space the suggestion was committed with is taken back before `, . ! ? ; : ) ] }` and `'`, so `word ,` becomes `word,`. The space is only taken back while the cursor is still right after that word; moving the cursor, deleting, pressing Enter or selecting text leaves it alone.
- Added UI Automator tests that drive the real keyboard in the engineering screen's text field, typing Bopomofo, converting, choosing a candidate, Backspace, Enter and the mode switch to English, and walk the settings tabs and a preference switch.
- Added tests for what had none: a JVM unit test for the action queue behind `ImeAction` dispatch, now its own `ActionQueue` class, and instrumented tests for `PhysicalKeyInput`, `ChewingSettings` and every on-screen key.
- Split `GuilelessBopomofoService` by concern: hardware key handling moved to `PhysicalKeyInput`, the English suggestion strip to `EnglishSuggestions` (now covered by JVM unit tests with a fake text field), libchewing configuration to `ChewingSettings`, and stepping back out of the candidates or symbols to `KeyboardController`. No change in behavior.
- Replaced the `physicalKeyboardPresented` global in `GuilelessBopomofoEnv` with a `PhysicalKeyboard` object the service owns and hands to the classes that read it, and gave the suggestion strip an explicit `shutDown()` for teardown so nothing touches libchewing after its context is freed.
- Removed greenrobot EventBus. Everything a key or panel asks of the input method is now a sealed `ImeAction` handed to an `ImeDispatcher` the service implements; keys receive it as an `ImeHost` and Compose reads it from `LocalImeHost`. Actions asked for while one is being carried out still run after it, as nested EventBus posts did; dispatch is checked to be on the main thread, and a failing handler is logged by action kind rather than taking the keyboard down. The settings screens tell the service about a libchewing reconnection through a listener on `ChewingBridge`. Dropped the dependency, its ProGuard keep rules and its notice.

## 5.1.2
- Made a Shift tap toggle Bopomofo and English only when it is a quick press on its own: Shift pressed while Ctrl, Alt or another modifier is held, a held-down Shift that auto-repeats, or a Shift + mouse click no longer toggles the mode.
- Kept the tap timeout below the system long-press timeout.
- Cleared a Shift press left over when the input view closes, so it no longer swallows the next tap of the other Shift key.
- Passed Left Shift through to apps again, as before 5.1.1; only Right Shift, whose long press opens the frequently used candidates, is kept by the keyboard.
- Updated four instrumented tests to match libchewing 0.13.1's version, symbol list and user data file behavior.

## 5.1.1
- Added tapping either Shift key on its own to toggle Bopomofo and English, like Shift + Space. Chords such as Shift + Space or Shift + A, holding Shift, and long presses keep their previous behavior.
- Updated the physical keyboard tips to describe the shortcut.
- Added a Japanese translation to the README.
- Upgraded Android Gradle Plugin to 9.5.0, activity-compose to 1.13.0 and core-ktx to 1.19.1.

## 5.1.0
- Added optional English next-word prediction: with English word prediction on, the keyboard suggests the words that most often follow the last one after each space, built from Simple English Wikipedia. Nothing typed is stored.

## 5.0.1
- Fixed the keyboard sitting too close to the IME navigation bar (back and keyboard-switch buttons) on Android 15 and later with gesture navigation.

## 5.0.0
- Migrated the whole input method UI, the settings screens and engineering mode from Views and XML layouts to Jetpack Compose, keeping the existing look.
- Added the Compact DaChen keyboard: Bopomofo on phone keypad keys, tap for the main symbol and swipe for the others.
- Added a theme choice (Light, Dark or follow the system) with optional dynamic color, and filled every Material 3 color role from the Morandi and Wine palettes.
- Added Alt + Enter on physical keyboards to insert a line break.
- Made the JNI getters return empty values instead of null where Kotlin expects non-null results.
- Addressed the findings of code reviews and security audits of the input method runtime, settings, theme and build.
- Removed unused resources, dependencies (including Material Components) and the bottom navigation menu.
- Upgraded the Gradle wrapper to 9.8.0 and updated the GPG public key with its extended expiry.
