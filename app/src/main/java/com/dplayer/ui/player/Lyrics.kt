/*
 * Copyright (C) 2026 minjaalfred
 *
 * This file is part of D-Player.
 *
 * D-Player is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * D-Player is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with D-Player.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.dplayer.ui.player

import java.io.File

/** One line of synced lyrics: the time it starts (ms) and its text. */
data class LyricLine(val timeMs: Long, val text: String)

private val TIME_TAG = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

/**
 * Loads synced lyrics from an .lrc file with the same name as the song, in the same folder.
 * Returns an empty list if there is no file. Embedded tag lyrics are not read.
 */
fun loadLyrics(songPath: String?): List<LyricLine> {
    if (songPath.isNullOrEmpty()) return emptyList()

    val song = File(songPath)
    val folder = song.parentFile ?: return emptyList()
    val lrc = File(folder, song.nameWithoutExtension + ".lrc")
    if (!lrc.isFile) return emptyList()

    val lines = mutableListOf<LyricLine>()
    lrc.forEachLine { raw ->
        val tags = TIME_TAG.findAll(raw).toList()
        if (tags.isEmpty()) return@forEachLine

        val text = raw.substringAfterLast(']').trim()
        for (tag in tags) {
            val minutes = tag.groupValues[1].toLong()
            val seconds = tag.groupValues[2].toLong()
            val fraction = tag.groupValues[3]
            val millis = if (fraction.isEmpty()) 0L else fraction.padEnd(3, '0').toLong()
            lines += LyricLine(minutes * 60_000 + seconds * 1_000 + millis, text)
        }
    }
    return lines.sortedBy { it.timeMs }
}
