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
package com.dplayer.database.entities

import org.junit.Assert.*
import org.junit.Test

/**
 * Phase 11 — Unit tests for the Song entity data class.
 * Verifies default values, copy semantics, and equality.
 */
class SongEntityTest {

    private val sampleSong = Song(
        id = 1L,
        title = "Bohemian Rhapsody",
        artist = "Queen",
        album = "A Night at the Opera",
        albumId = 42L,
        duration = 354000L,
        data = "/storage/emulated/0/Music/Queen/Bohemian Rhapsody.mp3",
        dateAdded = 1700000000000L,
        dateModified = 1700000000000L,
        size = 8500000L,
        bitrate = 320,
        sampleRate = 44100,
        channels = 2,
        format = "MP3",
        trackNumber = 11,
        year = 1975,
        genre = "Rock"
    )

    @Test
    fun `song has correct default values`() {
        val song = Song(0L, "", "", "", 0L, 0, "", 0, 0, 0, 0, 44100, 2, "", 0, 0, "")

        assertFalse(song.hasLyrics)
        assertFalse(song.isFavorite)
        assertEquals(0, song.playCount)
        assertEquals(0L, song.lastPlayed)
        assertEquals("", song.albumArtUri)
    }

    @Test
    fun `song copy creates new instance with modified field`() {
        val favoriteSong = sampleSong.copy(isFavorite = true, playCount = 5)

        assertFalse(sampleSong.isFavorite)
        assertEquals(0, sampleSong.playCount)

        assertTrue(favoriteSong.isFavorite)
        assertEquals(5, favoriteSong.playCount)
        assertEquals(sampleSong.title, favoriteSong.title)
    }

    @Test
    fun `song equality based on all properties`() {
        val song1 = Song(1L, "Title", "Artist", "Album", 1L, 200000, "/path.mp3", 0, 0, 0, 0, 44100, 2, "MP3", 1, 2024, "")
        val song2 = Song(1L, "Title", "Artist", "Album", 1L, 200000, "/path.mp3", 0, 0, 0, 0, 44100, 2, "MP3", 1, 2024, "")
        val song3 = Song(2L, "Different", "Artist", "Album", 1L, 200000, "/path.mp3", 0, 0, 0, 0, 44100, 2, "MP3", 1, 2024, "")

        assertEquals(song1, song2)
        assertNotEquals(song1, song3)
    }

    @Test
    fun `song hashCode is consistent with equals`() {
        val song1 = Song(1L, "Title", "Artist", "Album", 1L, 200000, "/path.mp3", 0, 0, 0, 0, 44100, 2, "MP3", 1, 2024, "")
        val song2 = Song(1L, "Title", "Artist", "Album", 1L, 200000, "/path.mp3", 0, 0, 0, 0, 44100, 2, "MP3", 1, 2024, "")

        assertEquals(song1.hashCode(), song2.hashCode())
    }

    @Test
    fun `playlist defaults`() {
        val playlist = Playlist(0L, "My Playlist", "", 0, 0, System.currentTimeMillis(), System.currentTimeMillis())
        
        assertFalse(playlist.isSmart)
        assertNull(playlist.smartQuery)
        assertNull(playlist.weekSelector)
        assertFalse(playlist.isFavorite)
    }

    @Test
    fun `smart playlist properties`() {
        val smartPlaylist = Playlist(
            name = "Recently Added",
            isSmart = true,
            smartQuery = "recently_added,7"
        )

        assertTrue(smartPlaylist.isSmart)
        assertEquals("recently_added,7", smartPlaylist.smartQuery)
    }
}
