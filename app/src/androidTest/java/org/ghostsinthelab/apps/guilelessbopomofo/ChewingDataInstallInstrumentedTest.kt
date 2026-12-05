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
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Installing the dictionaries, with an asset opener that counts what it is asked for or
 * breaks down part way, each test in a data directory of its own.
 */
@RunWith(AndroidJUnit4::class)
class ChewingDataInstallInstrumentedTest {
    private lateinit var data: IsolatedChewingData
    private val dataFiles = ChewingUtil.listOfDataFiles()
    private val appVersion = "${BuildConfig.VERSION_NAME}+${BuildConfig.CHEWING_REVISION}"

    // every asset the install asked for, in order
    private val opened = mutableListOf<String>()
    private val countingOpener: (String) -> InputStream = { name ->
        opened += name
        data.appContext.assets.open(name)
    }

    @Before
    fun setUp() {
        data = IsolatedChewingData()
    }

    @After
    fun tearDown() {
        data.close()
    }

    private fun install(openAsset: (String) -> InputStream = countingOpener) {
        ChewingUtil.setupChewingData(data.path, openAsset)
    }

    private fun asset(name: String): ByteArray = data.appContext.assets.open(name).use { it.readBytes() }

    private fun partialFiles(): List<String> =
        data.dir.list().orEmpty().filter { it.endsWith(PARTIAL_SUFFIX) }

    // Copies the first dictionaries whole, then fails reading [failingFile] after a few bytes,
    // the way a full disk or a broken APK would cut the copy short.
    private fun openerFailingMidway(failingFile: String = dataFiles[2]): (String) -> InputStream = { name ->
        val input = data.appContext.assets.open(name)
        if (name != failingFile) input else object : FilterInputStream(input) {
            private var served = 0

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (served >= BYTES_BEFORE_FAILING) throw IOException("cut short")
                val n = super.read(b, off, minOf(len, BYTES_BEFORE_FAILING - served))
                if (n > 0) served += n
                return n
            }

            override fun read(): Int {
                if (served >= BYTES_BEFORE_FAILING) throw IOException("cut short")
                served += 1
                return super.read()
            }
        }
    }

    @Test
    fun aFreshInstall_writesEveryDictionary_andTheVersionStamp() {
        install()
        assertEquals(dataFiles, opened)
        for (file in dataFiles) {
            assertArrayEquals("$file should be a whole copy", asset(file), data.file(file).readBytes())
        }
        assertEquals(appVersion, data.file(VERSION_FILE).readText())
        assertTrue(partialFiles().isEmpty())
    }

    @Test
    fun aMatchingStamp_withEveryDictionary_installsNothing() {
        install()
        val modified = dataFiles.associateWith { data.file(it).lastModified() }
        opened.clear()

        install()
        assertTrue("nothing should be opened, but $opened was", opened.isEmpty())
        assertEquals(modified, dataFiles.associateWith { data.file(it).lastModified() })
    }

    @Test
    fun aMissingStamp_reinstalls() {
        install()
        data.file(VERSION_FILE).delete()
        opened.clear()

        install()
        assertEquals(dataFiles, opened)
        assertEquals(appVersion, data.file(VERSION_FILE).readText())
    }

    @Test
    fun aDifferentStamp_reinstalls() {
        install()
        data.file(VERSION_FILE).writeText("0.0.0+0000000")
        data.file(dataFiles[0]).writeText("stale")
        opened.clear()

        install()
        assertEquals(dataFiles, opened)
        assertArrayEquals(asset(dataFiles[0]), data.file(dataFiles[0]).readBytes())
        assertEquals(appVersion, data.file(VERSION_FILE).readText())
    }

    @Test
    fun aLeftoverPartialFile_isNotTakenForAnInstalledOne_andIsGoneAfterwards() {
        install()
        // what an install cut short by the app being killed leaves behind
        val dictionary = data.file(dataFiles[0])
        val partial = data.file(dataFiles[0] + PARTIAL_SUFFIX)
        partial.writeBytes(dictionary.readBytes().copyOf(BYTES_BEFORE_FAILING))
        dictionary.delete()
        assertFalse(ChewingUtil.chewingDataFilesInstalled(data.path))
        opened.clear()

        install()
        assertEquals(dataFiles, opened)
        assertArrayEquals(asset(dataFiles[0]), dictionary.readBytes())
        assertFalse("${partial.name} should be gone", partial.exists())
        assertTrue(partialFiles().isEmpty())
    }

    @Test
    fun anInstallCutShort_throws_leavesNoStampNorPartialFile_andIsTriedAgain() {
        // an older install, whose stamp must not survive a failed reinstall either
        install()
        data.file(VERSION_FILE).writeText("0.0.0+0000000")

        assertThrows(IOException::class.java) { install(openerFailingMidway()) }
        assertFalse("no version stamp after a failed install", data.file(VERSION_FILE).exists())
        assertTrue("no partial file left: ${partialFiles()}", partialFiles().isEmpty())

        opened.clear()
        install()
        assertEquals(dataFiles, opened)
        for (file in dataFiles) {
            assertArrayEquals("$file should be a whole copy", asset(file), data.file(file).readBytes())
        }
        assertEquals(appVersion, data.file(VERSION_FILE).readText())
    }

    @Test
    fun aFreshInstallCutShort_leavesTheDictionaryItFailedOnMissing() {
        val failingFile = dataFiles[2]
        assertThrows(IOException::class.java) { install(openerFailingMidway(failingFile)) }
        assertFalse(data.file(failingFile).exists())
        assertFalse(ChewingUtil.chewingDataFilesInstalled(data.path))
        assertFalse(data.file(VERSION_FILE).exists())
        assertTrue(partialFiles().isEmpty())
    }

    @Test
    fun anOpenerThatThrows_propagatesTheIOException() {
        val exception = assertThrows(IOException::class.java) {
            install { name -> if (name == dataFiles[1]) throw IOException("no such asset") else countingOpener(name) }
        }
        assertEquals("no such asset", exception.message)
        assertFalse(data.file(VERSION_FILE).exists())
        assertTrue(partialFiles().isEmpty())
    }

    @Test
    fun ensureChewingConnected_wrapsAFailedInstall_inAnInitException() {
        ChewingBridge.chewing.delete()
        val exception = assertThrows(Chewing.ChewingInitException::class.java) {
            ChewingUtil.ensureChewingConnected(data.path, openerFailingMidway())
        }
        assertTrue("cause: ${exception.cause}", exception.cause is IOException)
        assertEquals(0L, ChewingBridge.chewing.context)
    }

    @Test
    fun ensureChewingConnected_installsAndConnects() {
        ChewingBridge.chewing.delete()
        ChewingUtil.ensureChewingConnected(data.path, countingOpener)
        assertTrue(ChewingBridge.chewing.context != 0L)
        assertEquals(dataFiles, opened)
        assertTrue(data.file(IsolatedChewingData.USER_DICT).exists())
    }

    private companion object {
        const val VERSION_FILE = "data_appversion.txt"
        const val PARTIAL_SUFFIX = ".partial"
        const val BYTES_BEFORE_FAILING = 4096
    }
}
