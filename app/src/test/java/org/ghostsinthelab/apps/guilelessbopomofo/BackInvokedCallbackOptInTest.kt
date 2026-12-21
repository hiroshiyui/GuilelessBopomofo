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

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Opted in on an early build of Android 13, the hidden keyboard may go on taking the Back
 * gesture from the app being typed in, once its service has started with a text field in focus.
 */
@RunWith(AndroidJUnit4::class)
class BackInvokedCallbackOptInTest {
    private val optedIn: Boolean
        get() = ApplicationProvider.getApplicationContext<Context>().resources
            .getBoolean(R.bool.on_back_invoked_callback_enabled)

    @Test
    @Config(sdk = [33])
    fun android13_isNotOptedIn() = assertFalse(optedIn)

    @Test
    @Config(sdk = [34])
    fun android14_isOptedIn() = assertTrue(optedIn)
}
