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

import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ApplicationInfo
import java.io.File

/**
 * The app's context, but with its libchewing data under [chewingDataDir]: the user phrase
 * manager, given this as its `LocalContext`, connects, flushes and resets libchewing there,
 * and never on the phrases the user has on the device.
 */
class IsolatedChewingContext(base: Context, val chewingDataDir: File) : ContextWrapper(base) {
    private val isolatedApplicationInfo = ApplicationInfo(base.applicationInfo).apply {
        dataDir = chewingDataDir.absolutePath
    }

    override fun getApplicationInfo(): ApplicationInfo = isolatedApplicationInfo
}
