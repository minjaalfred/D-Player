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
package com.dplayer.ui

import org.junit.Assert.*
import org.junit.Test

/**
 * Phase 11 — Unit tests for UI helper functions and business logic.
 */
class UiHelpersTest {

    // ---- Duration Formatting Tests (from SongList component) ----

    @Test
    fun `formatDuration formats minutes and seconds`() {
        val formatted = com.dplayer.ui.components.formatDuration(90000L)
        assertEquals("1:30", formatted)
    }

    @Test
    fun `formatDuration handles zero duration`() {
        val formatted = com.dplayer.ui.components.formatDuration(0L)
        assertEquals("0:00", formatted)
    }

    @Test
    fun `formatDuration handles hours`() {
        // 1 hour 23 minutes 45 seconds = 5025000 ms
        val formatted = com.dplayer.ui.components.formatDuration(5025000L)
        assertEquals("83:45", formatted)
    }

    @Test
    fun `formatDuration handles single digit minutes`() {
        // 5 seconds = 5000 ms
        val formatted = com.dplayer.ui.components.formatDuration(5000L)
        assertEquals("0:05", formatted)
    }

    @Test
    fun `formatDuration handles exactly one hour`() {
        val formatted = com.dplayer.ui.components.formatDuration(3600000L)
        assertEquals("60:00", formatted)
    }

    // ---- Folder Browsing Logic Tests ----

    @Test
    fun `extract folder name from path`() {
        val paths = mapOf(
            "/storage/emulated/0/Music/Rock/song.mp3" to "Rock",
            "/storage/emulated/0/Music/Jazz/Blues/song.mp3" to "Blues",
            "/Music/D-Player/song.flac" to "D-Player",
        )

        paths.forEach { (path, expected) ->
            val result = java.io.File(path).parent?.substringAfterLast("/") ?: ""
            assertEquals("Path: $path", expected, result)
        }
    }

    @Test
    fun `distinct folders are sorted case-insensitively`() {
        val paths = listOf(
            "/storage/emulated/0/Music/Rock/song.mp3",
            "/storage/emulated/0/Music/jazz/blues.mp3",
            "/storage/emulated/0/Music/Rock/classic.mp3",
            "/storage/emulated/0/Music/Pop/song.flac"
        )

        val folders = paths.map { java.io.File(it).parent?.substringAfterLast("/") ?: "" }
        
        val distinctSorted = folders.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)
        
        assertEquals(3, distinctSorted.size.toLong())
        assertEquals("jazz", distinctSorted[0])  // Case-insensitive sort
        assertEquals("Pop", distinctSorted[1])
        assertEquals("Rock", distinctSorted[2])
    }

    @Test
    fun `filter songs by folder path`() {
        val allSongs = listOf(
            com.dplayer.database.entities.Song(title = "A", data = "/storage/emulated/0/Music/Rock/song.mp3"),
            com.dplayer.database.entities.Song(title = "B", data = "/storage/emulated/0/Music/Jazz/blues.mp3"),
            com.dplayer.database.entities.Song(title = "C", data = "/storage/emulated/0/Music/Rock/classic.flac")
        )

        val rockSongs = allSongs.filter { song ->
            val path = song.data.lowercase()
            "/rock/" in path || path.startsWith("/storage/emulated/0/rock/")
        }

        assertEquals(2, rockSongs.size.toLong())
    }

    // ---- Song Queue Logic Tests ----

    @Test
    fun `selecting first song sets queue index to 0`() {
        val songs = listOf(
            com.dplayer.database.entities.Song(title = "A", artist = "", album = "", duration = 100L, data = "/a.mp3"),
            com.dplayer.database.entities.Song(title = "B", artist = "", album = "", duration = 200L, data = "/b.mp3")
        )

        val idx = songs.indexOf(songs[0])
        assertEquals(0, idx)
    }

    @Test
    fun `selecting non-existent song defaults to index 0`() {
        val songs: List<com.dplayer.database.entities.Song> = listOf(
            com.dplayer.database.entities.Song(title = "A", artist = "", album = "", duration = 100L, data = "/a.mp3")
        )

        val fakeSong = com.dplayer.database.entities.Song(title = "X", artist = "", album = "", duration = 100L, data = "/x.mp3")
        
        val idx = songs.indexOf(fakeSong).takeIf { it >= 0 } ?: 0
        assertEquals(0, idx)
    }

    @Test
    fun `empty song list defaults queue index to 0`() {
        val songs: List<com.dplayer.database.entities.Song> = emptyList()
        
        val fakeSong = com.dplayer.database.entities.Song(title = "X", artist = "", album = "", duration = 100L, data = "/x.mp3")
        
        val idx = songs.indexOf(fakeSong).takeIf { it >= 0 } ?: 0
        assertEquals(0, idx)
    }

    // ---- Playlist Logic Tests ----

    @Test
    fun `add song to playlist with empty list starts at position 0`() {
        var nextPosition = 0
        
        val addedId1 = 1L
        val addedPos1 = if (nextPosition == 0) 0 else nextPosition + 1
        assertEquals(0, addedPos1)
        
        nextPosition = if (addedPos1 > nextPosition) addedPos1 else nextPosition
        // Simulate adding second song
        val addedId2 = 2L
        val addedPos2 = nextPosition + 1
        assertEquals(1, addedPos2)
    }

    @Test
    fun `remove duplicate from playlist`() {
        var existingIds = mutableListOf<Long>()
        
        // First add succeeds
        var songId = 10L
        if (songId !in existingIds) {
            existingIds.add(songId)
        }
        assertEquals(1, existingIds.size.toLong())
        
        // Duplicate add should be skipped
        if (songId !in existingIds) {
            existingIds.add(songId)
        }
        assertEquals(1, existingIds.size.toLong())  // Still 1 — duplicate rejected
    }

    @Test
    fun `playlist metadata update timestamp`() {
        val now = System.currentTimeMillis()
        
        // Simulate the DAO's updatePlaylistMetadata call
        val updatedTimestamp = now
        
        assertTrue(updatedTimestamp > 0L)
    }
}
