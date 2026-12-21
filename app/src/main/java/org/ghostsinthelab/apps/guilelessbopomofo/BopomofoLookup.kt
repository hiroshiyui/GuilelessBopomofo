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

import android.content.Context
import android.util.Log

/**
 * Provides character-to-bopomofo reverse lookup using libchewing's word.csv dictionary.
 * Supports polyphone characters (多音字) by returning all possible readings.
 */
object BopomofoLookup {
    private const val logTag = "BopomofoLookup"
    // By code point: a character outside the BMP takes two Chars. Loaded off the main thread,
    // read on it.
    @Volatile
    private var charToBopomofoMap: Map<Int, List<String>>? = null

    /** Loads the dictionary once; safe to call again, and meant for a background thread. */
    fun init(context: Context) {
        if (charToBopomofoMap != null) return
        charToBopomofoMap = loadWordCsv(context)
        Log.d(logTag, "Loaded ${charToBopomofoMap?.size} character entries")
    }

    /**
     * Returns all possible bopomofo readings for a single character, given as a code point.
     */
    fun lookup(codePoint: Int): List<String> {
        return charToBopomofoMap?.get(codePoint) ?: emptyList()
    }

    /**
     * Generates all possible bopomofo reading combinations for a phrase.
     * Each character may have multiple readings (多音字), so the result
     * is the cartesian product of all per-character readings.
     *
     * Returns at most [maxCombinations] results to prevent memory issues.
     */
    fun generateCombinations(phrase: String, maxCombinations: Int = 100): List<String> {
        if (phrase.isEmpty()) return emptyList()

        val readingsPerChar = phrase.codePointList().map { codePoint ->
            val readings = lookup(codePoint)
            if (readings.isEmpty()) return emptyList()
            readings
        }

        return cartesianProduct(readingsPerChar, maxCombinations)
    }

    // String.codePoints() is only there from API 24 on.
    private fun String.codePointList(): List<Int> = buildList {
        var index = 0
        while (index < length) {
            val codePoint = codePointAt(index)
            add(codePoint)
            index += Character.charCount(codePoint)
        }
    }

    /**
     * Every reading of the phrase, one per character, at most [maxResults] of them. The cap
     * applies at every step, so a long phrase never builds an enormous list, but every
     * reading still covers every character.
     */
    internal fun cartesianProduct(lists: List<List<String>>, maxResults: Int): List<String> =
        lists.drop(1).fold(lists[0].take(maxResults)) { readings, nextReadings ->
            readings.asSequence()
                .flatMap { reading -> nextReadings.asSequence().map { "$reading $it" } }
                .take(maxResults)
                .toList()
        }

    private fun loadWordCsv(context: Context): Map<Int, List<String>> {
        val map = mutableMapOf<Int, MutableList<String>>()
        try {
            context.assets.open("word.csv").bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    if (line.startsWith("#") || line.isBlank()) return@forEach
                    val parts = line.split(",")
                    if (parts.size >= 3) {
                        val character = parts[0].codePointList().singleOrNull()
                        val bopomofo = parts[2]
                        // Only index single CJK characters, skip bopomofo symbols
                        if (character != null && bopomofo.isNotEmpty()) {
                            val list = map.getOrPut(character) { mutableListOf() }
                            if (!list.contains(bopomofo)) {
                                list.add(bopomofo)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(logTag, "Failed to load word.csv", e)
        }
        return map
    }
}
