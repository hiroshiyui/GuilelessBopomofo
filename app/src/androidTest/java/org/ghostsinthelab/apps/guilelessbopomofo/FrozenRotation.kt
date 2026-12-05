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

import android.provider.Settings
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.rules.ExternalResource

/**
 * Holds the screen in the rotation it has for the length of a test. With auto-rotate on, the
 * phone turning even a little recreates the activity under test, and a Compose test then finds
 * no Compose hierarchy halfway through. Auto-rotate is given back afterwards only if it was
 * on, so a phone kept in one rotation stays that way.
 *
 * Apply it outermost, before the activity is launched: `@get:Rule(order = FrozenRotation.ORDER)`.
 */
class FrozenRotation : ExternalResource() {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private var autoRotateWasOn = false

    override fun before() {
        autoRotateWasOn = Settings.System.getInt(
            instrumentation.targetContext.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0
        ) == 1
        device.freezeRotation()
    }

    override fun after() {
        if (autoRotateWasOn) device.unfreezeRotation()
    }

    companion object {
        /** Outside every other rule, so the rotation is held before any activity starts. */
        const val ORDER = Int.MIN_VALUE
    }
}
