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

package org.ghostsinthelab.apps.guilelessbopomofo.prediction

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.GeneralSecurityException

/** Seals the word history before it touches the disk, and opens it again. */
interface HistoryCipher {
    /** @throws GeneralSecurityException if it cannot be sealed. */
    fun encrypt(plain: ByteArray): ByteArray

    /**
     * @throws UnreadableHistoryException if [sealed] was not sealed by this cipher, was altered,
     * or its key is gone.
     * @throws GeneralSecurityException if it cannot be opened for now, the key store being busy say.
     */
    fun decrypt(sealed: ByteArray): ByteArray

    /** Whether there is a key, whether or not anything sealed by it is still kept. */
    fun hasKey(): Boolean

    /** Throws the key away for good, so that no copy of anything it sealed can be read again. */
    fun destroyKey()
}

/**
 * The kept history can never be read again, however often it is tried: its key is gone, or
 * the file is not one this app wrote, or it was altered. Unlike any other failure to read it,
 * which may well pass, this one means it is to be erased. Its message never holds any of the
 * history.
 */
class UnreadableHistoryException(message: String, cause: Throwable? = null) :
    GeneralSecurityException(message, cause)

/**
 * Keeps the word history, sealed by [cipher], in a single file. Meant to be run off the main
 * thread, one call at a time.
 *
 * @param file where it is kept: the app's no-backup directory, out of reach of other apps, of
 * Android's backups, and of anyone before the device is first unlocked.
 */
class WordHistoryStore(private val file: File, private val cipher: HistoryCipher) {
    private val pending = File(file.path + PENDING_SUFFIX)

    /**
     * @return the history, or null if none has been kept.
     * @throws UnreadableHistoryException if it can never be read, it should then be [erase]d.
     * @throws IOException, GeneralSecurityException if it cannot be read for now: it is to be
     * kept as it is, and nothing written over it until it has been read.
     */
    fun read(): List<WordHistory.Entry>? {
        if (!file.exists()) return null
        val plain = cipher.decrypt(file.readBytes())
        return try {
            WordHistory.decode(plain)
        } catch (exception: IllegalArgumentException) {
            throw UnreadableHistoryException("Malformed word history", exception)
        } finally {
            plain.fill(0)
        }
    }

    /**
     * Replaces what is kept with [plain], as [WordHistory.encode] gave it, and wipes [plain].
     * The file is swapped in whole, so a crash halfway leaves the previous one.
     *
     * @throws IOException, GeneralSecurityException
     */
    fun write(plain: ByteArray) {
        val sealed = try {
            cipher.encrypt(plain)
        } finally {
            plain.fill(0)
        }
        FileOutputStream(pending).use { output ->
            output.write(sealed)
            output.fd.sync()
        }
        if (!pending.renameTo(file)) {
            pending.delete()
            throw IOException("Failed to replace the word history")
        }
    }

    /**
     * Deletes the history and its key. Flash storage may keep the deleted bytes around for a
     * while, but without the key they can no longer be read.
     *
     * @throws IOException if the file could not be deleted, its key is destroyed anyway.
     * @throws GeneralSecurityException if the key could not be destroyed, the files are gone anyway.
     */
    fun erase() {
        file.delete()
        pending.delete()
        cipher.destroyKey()
        if (file.exists() || pending.exists()) throw IOException("Failed to delete the word history")
    }

    /**
     * Whether anything is kept at all, a key left over by a failed [erase] included. The files
     * are looked at first, the key store only when there are none.
     *
     * @throws GeneralSecurityException if the key store cannot be asked.
     */
    fun holdsAnything(): Boolean = file.exists() || pending.exists() || cipher.hasKey()

    /**
     * [erase]s the history if anything of it is kept at all, so that turning learning off, as
     * every start of the input method does when it is off, costs little more than a look.
     * Failures are told to [report] rather than thrown.
     *
     * @return whether it is all gone.
     */
    fun eraseIfKept(report: (message: String, exception: Exception) -> Unit): Boolean =
        try {
            if (holdsAnything()) erase()
            true
        } catch (exception: IOException) {
            report("Failed to erase the word history", exception)
            false
        } catch (exception: GeneralSecurityException) {
            report("Failed to destroy the word history key", exception)
            false
        }

    private companion object {
        const val PENDING_SUFFIX = ".new"
    }
}
