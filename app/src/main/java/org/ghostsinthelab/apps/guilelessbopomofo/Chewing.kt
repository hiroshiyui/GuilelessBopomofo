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

import android.util.Log
import androidx.annotation.VisibleForTesting

/**
 * The JNI face of libchewing: one native context, kept as a raw pointer in [context], and
 * the C API as `external` functions that default to it. The native library is loaded on
 * construction, but a failure to load it is only remembered, for [connect] to report, so
 * that constructing this never throws. [context] then stays 0, and every `external` here
 * would throw [UnsatisfiedLinkError]: callers check [context], or [isLibraryLoaded], before
 * calling one. Everything here must be called from the main thread, as the context is not
 * thread-safe.
 */
class Chewing @VisibleForTesting internal constructor(loadLibrary: () -> Unit) {
    constructor() : this({ System.loadLibrary(NATIVE_LIBRARY) })

    private val logTag = "Chewing"

    // Why the native library could not be loaded, or null once it is. Tests hand in a
    // [loadLibrary] that fails, to play a device without the library.
    private val libraryLoadFailure: UnsatisfiedLinkError? = try {
        loadLibrary()
        null
    } catch (exception: UnsatisfiedLinkError) {
        Log.e(logTag, "Failed to load native library", exception)
        exception
    }

    /** Whether the native library is there to call into at all. */
    val isLibraryLoaded: Boolean
        get() = libraryLoadFailure == null

    // Chewing context pointer, represent its address as a Long; only connect() and delete()
    // change it, so that a context is never dropped without being handed back. Tests set it
    // to 0 to play a libchewing that failed to start.
    var context: Long = 0
        @VisibleForTesting internal set

    /** The native library could not be loaded, or libchewing could not open a context. */
    class ChewingInitException(message: String, cause: Throwable? = null) : Exception(message, cause)

    private external fun chewingNew(dataPath: String): Long
    external fun ack(chewingCtx: Long = context): Int
    external fun bopomofoString(chewingCtx: Long = context): String
    external fun bopomofoStringStatic(chewingCtx: Long = context): String
    external fun bufferCheck(chewingCtx: Long = context): Int
    external fun bufferLen(chewingCtx: Long = context): Int
    external fun bufferString(chewingCtx: Long = context): String
    external fun bufferStringStatic(chewingCtx: Long = context): String
    external fun candChoicePerPage(chewingCtx: Long = context): Int
    external fun candChooseByIndex(index: Int, chewingCtx: Long = context): Int
    external fun candClose(chewingCtx: Long = context): Int
    external fun candCurrentPage(chewingCtx: Long = context): Int
    external fun candEnumerate(chewingCtx: Long = context)
    external fun candHasNext(chewingCtx: Long = context): Int
    external fun candListFirst(chewingCtx: Long = context): Int
    external fun candListHasNext(chewingCtx: Long = context): Boolean
    external fun candListHasPrev(chewingCtx: Long = context): Boolean
    external fun candListLast(chewingCtx: Long = context): Int
    external fun candListNext(chewingCtx: Long = context): Int
    external fun candListPrev(chewingCtx: Long = context): Int
    external fun candOpen(chewingCtx: Long = context): Int
    external fun candString(chewingCtx: Long = context): String
    external fun candStringByIndexStatic(index: Int, chewingCtx: Long = context): String
    external fun candStringStatic(chewingCtx: Long = context): String
    external fun candTotalChoice(chewingCtx: Long = context): Int
    external fun candTotalPage(chewingCtx: Long = context): Int
    external fun cleanBopomofoBuf(chewingCtx: Long = context): Int
    external fun cleanPreeditBuf(chewingCtx: Long = context): Int
    external fun commitCheck(chewingCtx: Long = context): Int
    external fun commitPreeditBuf(chewingCtx: Long = context): Int
    external fun commitString(chewingCtx: Long = context): String
    external fun commitStringStatic(chewingCtx: Long = context): String
    external fun configGetInt(option: String, chewingCtx: Long = context): Int
    external fun configGetStr(option: String, chewingCtx: Long = context): String
    external fun configHasOption(option: String, chewingCtx: Long = context): Int
    external fun configSetInt(option: String, value: Int, chewingCtx: Long = context): Int
    external fun configSetStr(option: String, value: String, chewingCtx: Long = context): Int
    @JvmName("convKBStr2Num")
    private external fun nativeConvKBStr2Num(keyboardString: String): Int
    external fun cursorCurrent(chewingCtx: Long = context): Int
    // delete(): destroys the ChewingContext (wraps chewing_delete)
    // The JNI entry point is still Chewing.delete; Kotlin callers go through delete() below.
    @JvmName("delete")
    private external fun nativeDelete(chewingCtx: Long)
    external fun getCandPerPage(chewingCtx: Long = context): Int
    external fun getChiEngMode(chewingCtx: Long = context): Int
    external fun getEasySymbolInput(chewingCtx: Long = context): Int
    external fun getKBString(chewingCtx: Long = context): String
    external fun getKBType(chewingCtx: Long = context): Int
    external fun getMaxChiSymbolLen(chewingCtx: Long = context): Int
    external fun getPhraseChoiceRearward(chewingCtx: Long = context): Int
    external fun getSelKey(chewingCtx: Long = context): IntArray
    external fun getSpaceAsSelection(chewingCtx: Long = context): Int
    external fun getShapeMode(chewingCtx: Long = context): Int
    external fun handleBackspace(chewingCtx: Long = context)
    external fun handleDefault(key: Char, chewingCtx: Long = context)
    external fun handleEnd(chewingCtx: Long = context)
    external fun handleEnter(chewingCtx: Long = context)
    external fun handleEsc(chewingCtx: Long = context)
    external fun handleHome(chewingCtx: Long = context)
    external fun handleLeft(chewingCtx: Long = context)
    external fun handlePageDown(chewingCtx: Long = context)
    external fun handlePageUp(chewingCtx: Long = context)
    external fun handleRight(chewingCtx: Long = context)
    external fun handleSpace(chewingCtx: Long = context)
    external fun setCandPerPage(candidates: Int, chewingCtx: Long = context)
    external fun setChiEngMode(mode: Int, chewingCtx: Long = context)
    external fun setEasySymbolInput(mode: Int, chewingCtx: Long = context)
    external fun setKBType(type: Int, chewingCtx: Long = context): Int
    external fun setMaxChiSymbolLen(length: Int, chewingCtx: Long = context)
    external fun setPhraseChoiceRearward(mode: Int, chewingCtx: Long = context)
    external fun setSelKey(selKeys: IntArray, length: Int, chewingCtx: Long = context)
    external fun setSpaceAsSelection(mode: Int, chewingCtx: Long = context)
    external fun setShapeMode(mode: Int, chewingCtx: Long = context)
    // Returns all user phrases as Array<Array<String>>, each inner array is [phrase, bopomofo]
    external fun userphraseGetAll(chewingCtx: Long = context): Array<Array<String>>?
    external fun userphraseAdd(phrase: String, bopomofo: String, chewingCtx: Long = context): Int
    external fun userphraseRemove(phrase: String, bopomofo: String, chewingCtx: Long = context): Int
    external fun userphraseLookup(phrase: String, bopomofo: String, chewingCtx: Long = context): Int
    @JvmName("version")
    private external fun nativeVersion(): String

    /** libchewing's version, or an empty string if the native library could not be loaded. */
    @JvmName("versionOrEmpty")
    fun version(): String = if (isLibraryLoaded) nativeVersion() else ""

    /**
     * The keyboard type libchewing numbers [keyboardString] as, or 0, its default Dachen
     * keyboard, if the native library could not be loaded.
     */
    @JvmName("convKBStr2NumOrDefault")
    fun convKBStr2Num(keyboardString: String): Int =
        if (isLibraryLoaded) nativeConvKBStr2Num(keyboardString) else 0

    /**
     * Opens a context on the data in [dataPath], first handing back any context still open,
     * which would otherwise be leaked.
     *
     * @throws ChewingInitException if the native library could not be loaded, or libchewing
     * cannot open a context in [dataPath].
     */
    fun connect(dataPath: String): Long {
        libraryLoadFailure?.let { throw ChewingInitException("Unable to load the native library", it) }
        delete()
        context = chewingNew(dataPath)
        if (context == 0L) throw ChewingInitException("Unable to open a Chewing context")
        return context
    }

    /**
     * Hands the context back to libchewing, and forgets it: the pointer is freed native
     * memory from here on, and [context] being 0 is what everyone else checks before using it.
     * Without a context, as always when the native library could not be loaded, it does
     * nothing.
     */
    fun delete() {
        if (context == 0L) return
        nativeDelete(context)
        context = 0
    }

    private companion object {
        const val NATIVE_LIBRARY = "libchewing_android_jni"
    }
}
