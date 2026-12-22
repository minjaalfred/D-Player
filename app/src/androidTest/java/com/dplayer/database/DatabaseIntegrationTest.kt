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
package com.dplayer.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dplayer.database.dao.PlaylistDao
import com.dplayer.database.dao.SongDao
import com.dplayer.database.entities.Song
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentation tests for Room database operations.
 * Uses an in-memory database to avoid needing real storage permissions.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseIntegrationTest {

    private lateinit var database: MusicDatabase
    private lateinit var songDao: SongDao
    private lateinit var playlistDao: PlaylistDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        database = Room.inMemoryDatabaseBuilder(
            context, MusicDatabase::class.java
        ).allowMainThreadQueries().build()

        songDao = database.songDao()
        playlistDao = database.playlistDao()
    }

    @After
    fun closeDb() {
        database.close()
    }

    // ---- Song CRUD Tests ----

    @Test
    fun insertSong_returnsCorrectId() = runBlocking {
        val id = songDao.insertSong(createSampleSong(title = "Insert Test"))

        assertTrue(id > 0)

        val fetched = songDao.getSongById(id)
        assertNotNull(fetched)
        assertEquals("Insert Test", fetched!!.title)
    }

    @Test
    fun insertSongs_bulkInsertsAllSongs() = runBlocking {
        val songs = (1..5).map { i ->
            Song(
                title = "Song $i",
                artist = "Artist A",
                album = "Album X",
                duration = 200000L,
                data = "/music/song$i.mp3"
            )
        }

        val ids = songDao.insertSongs(songs)

        assertEquals(5, ids.size)
        assertEquals(5, songDao.getAllSongsSync().size)
    }

    @Test
    fun getAllSongs_returnsSongsOrderedByTitle() = runBlocking {
        songDao.insertSongs(
            listOf(
                Song(title = "Zebra", data = "/z.mp3"),
                Song(title = "Apple", data = "/a.mp3"),
                Song(title = "Mango", data = "/m.mp3")
            )
        )

        val allSongs = songDao.getAllSongsSync()

        assertEquals("Apple", allSongs[0].title)
        assertEquals("Mango", allSongs[1].title)
        assertEquals("Zebra", allSongs[2].title)
    }

    @Test
    fun deleteSong_removesSingleSong() = runBlocking {
        val id = songDao.insertSong(createSampleSong(title = "To Delete"))

        songDao.deleteSong(id)

        assertNull(songDao.getSongById(id))
    }

    @Test
    fun deleteAllSongs_clearsTheDatabase() = runBlocking {
        repeat(10) { i ->
            songDao.insertSong(createSampleSong(title = "Song $i"))
        }
        assertEquals(10, songDao.getAllSongsSync().size)

        songDao.deleteAllSongs()

        assertTrue(songDao.getAllSongsSync().isEmpty())
    }

    @Test
    fun clearAll_clearsTheDatabase() = runBlocking {
        repeat(5) { i ->
            songDao.insertSong(createSampleSong(title = "Clear $i"))
        }

        songDao.clearAll()

        assertTrue(songDao.getAllSongsSync().isEmpty())
    }

    // ---- Play Count & Favorites Tests ----

    @Test
    fun incrementPlayCount_updatesCount() = runBlocking {
        val id = songDao.insertSong(createSampleSong(title = "Frequent"))

        songDao.incrementPlayCount(id, 1000L)
        assertEquals(1, songDao.getSongById(id)?.playCount)

        songDao.incrementPlayCount(id, 2000L)
        assertEquals(2, songDao.getSongById(id)?.playCount)
    }

    @Test
    fun setFavorite_togglesFavoriteStatus() = runBlocking {
        val id = songDao.insertSong(createSampleSong(title = "Favorite Me"))

        assertFalse(songDao.getSongById(id)?.isFavorite ?: true)

        songDao.setFavorite(id, true)
        assertTrue(songDao.getSongById(id)?.isFavorite ?: false)

        songDao.setFavorite(id, false)
        assertFalse(songDao.getSongById(id)?.isFavorite ?: true)
    }

    // ---- Browse Queries Tests ----

    @Test
    fun getAllArtists_returnsDistinctArtists() = runBlocking {
        songDao.insertSongs(
            listOf(
                Song(title = "A", artist = "Queen", data = "/a.mp3"),
                Song(title = "B", artist = "Beatles", data = "/b.mp3"),
                Song(title = "C", artist = "Queen", data = "/c.mp3")
            )
        )

        val artists = songDao.getAllArtistsSync()

        assertEquals(2, artists.size)
        assertTrue("Beatles" in artists)
        assertTrue("Queen" in artists)
    }

    @Test
    fun getAllAlbums_returnsDistinctAlbums() = runBlocking {
        songDao.insertSongs(
            listOf(
                Song(title = "A", album = "Album 1", data = "/a.mp3"),
                Song(title = "B", album = "Album 2", data = "/b.mp3")
            )
        )

        assertEquals(2, songDao.getAllAlbumsSync().size)
    }

    @Test
    fun searchSongs_findsByTitle() = runBlocking {
        songDao.insertSong(Song(title = "Bohemian Rhapsody", data = "/a.mp3"))
        songDao.insertSong(Song(title = "Hotel California", data = "/b.mp3"))

        val results = songDao.searchSongsSync("Bohemian")

        assertEquals(1, results.size)
        assertEquals("Bohemian Rhapsody", results[0].title)
    }

    @Test
    fun searchSongs_findsByArtist() = runBlocking {
        songDao.insertSong(Song(title = "A", artist = "Queen", data = "/a.mp3"))
        songDao.insertSong(Song(title = "B", artist = "Beatles", data = "/b.mp3"))

        assertEquals(1, songDao.searchSongsSync("Queen").size)
    }

    @Test
    fun searchSongs_findsByAlbum() = runBlocking {
        songDao.insertSong(Song(title = "A", album = "Dark Side of the Moon", data = "/a.mp3"))

        assertEquals(1, songDao.searchSongsSync("Dark").size)
    }

    // ---- Playlist Tests ----

    @Test
    fun createPlaylist_returnsValidId() = runBlocking {
        val id = playlistDao.createNewPlaylist("My Test Playlist")

        assertTrue(id > 0)

        val playlist = playlistDao.getPlaylistById(id)
        assertNotNull(playlist)
        assertEquals("My Test Playlist", playlist?.name)
    }

    @Test
    fun addSongToPlaylist_addsSongsToEnd() = runBlocking {
        val playlistId = playlistDao.createNewPlaylist("Add Song")
        val song1Id = songDao.insertSong(createSampleSong(title = "First"))
        val song2Id = songDao.insertSong(createSampleSong(title = "Second"))

        playlistDao.addSongToPlaylist(playlistId, song1Id)
        assertTrue(playlistDao.isSongInPlaylist(playlistId, song1Id))

        playlistDao.addSongToPlaylist(playlistId, song2Id)
        assertTrue(playlistDao.isSongInPlaylist(playlistId, song2Id))
    }

    @Test
    fun addSongToPlaylist_preventsDuplicates() = runBlocking {
        val playlistId = playlistDao.createNewPlaylist("No Duplicates")
        val songId = songDao.insertSong(createSampleSong(title = "Unique"))

        assertTrue(playlistDao.addSongToPlaylist(playlistId, songId))
        assertFalse(playlistDao.addSongToPlaylist(playlistId, songId)) // Should return false

        assertEquals(1, playlistDao.getSongsInPlaylistSync(playlistId).size)
    }

    @Test
    fun removeSongFromPlaylist_removesSong() = runBlocking {
        val playlistId = playlistDao.createNewPlaylist("Remove Song")
        val songId = songDao.insertSong(createSampleSong(title = "Removable"))

        playlistDao.addSongToPlaylist(playlistId, songId)
        assertTrue(playlistDao.isSongInPlaylist(playlistId, songId))

        playlistDao.removeSongFromPlaylist(playlistId, songId)
        assertFalse(playlistDao.isSongInPlaylist(playlistId, songId))
    }

    @Test
    fun deletePlaylist_removesPlaylist() = runBlocking {
        val playlistId = playlistDao.createNewPlaylist("To Delete")
        val songId = songDao.insertSong(createSampleSong(title = "In Playlist"))

        playlistDao.addSongToPlaylist(playlistId, songId)
        playlistDao.deletePlaylist(playlistId)

        assertNull(playlistDao.getPlaylistById(playlistId))
    }

    @Test
    fun getFullSongsInPlaylist_returnsCompleteSongs() = runBlocking {
        val playlistId = playlistDao.createNewPlaylist("Full Songs")
        val songId = songDao.insertSong(createSampleSong(title = "Full Test"))

        playlistDao.addSongToPlaylist(playlistId, songId)

        val fullSongs = playlistDao.getFullSongsInPlaylistSync(playlistId)

        assertEquals(1, fullSongs.size)
        assertEquals("Full Test", fullSongs[0].title)
    }

    // ---- Aggregation Tests ----

    @Test
    fun getTotalSongCount_returnsCorrectCount() = runBlocking {
        assertEquals(0, songDao.getTotalSongCountSync())

        repeat(3) { i ->
            songDao.insertSong(createSampleSong(title = "Count $i"))
        }

        assertEquals(3, songDao.getTotalSongCountSync())
    }

    @Test
    fun getRecentlyAdded_returnsNewestFirst() = runBlocking {
        val baseTime = System.currentTimeMillis()

        repeat(5) { i ->
            songDao.insertSong(
                Song(
                    title = "Song $i", data = "/s$i.mp3",
                    dateAdded = baseTime + i * 1000L
                )
            )
        }

        val newest = songDao.getRecentlyAddedSync(limit = 5)

        assertEquals(5, newest.size)
        assertEquals("Song 4", newest[0].title)
    }

    @Test
    fun getMostPlayed_returnsTopPlayedFirst() = runBlocking {
        val id1 = songDao.insertSong(createSampleSong(title = "Hit 1"))
        val id2 = songDao.insertSong(createSampleSong(title = "Hit 2"))

        repeat(5) { songDao.incrementPlayCount(id1, System.currentTimeMillis()) }
        repeat(3) { songDao.incrementPlayCount(id2, System.currentTimeMillis()) }

        val mostPlayed = songDao.getMostPlayedSync(limit = 5)

        assertEquals("Hit 1", mostPlayed.first().title)
    }

    // ---- Folder Query Tests ----

    @Test
    fun getSongsByFolder_returnsSongsInFolder() = runBlocking {
        songDao.insertSong(Song(title = "A", data = "/storage/emulated/0/Music/Rock/song.mp3"))
        songDao.insertSong(Song(title = "B", data = "/storage/emulated/0/Music/Jazz/song2.mp3"))

        val rockSongs = songDao.getSongsByFolder("Rock", "/storage/emulated/0/Music/Rock/")

        assertEquals(1, rockSongs.size)
        assertEquals("A", rockSongs[0].title)
    }

    // ---- Helper ----

    private fun createSampleSong(title: String = "Test Song"): Song {
        return Song(
            title = title,
            artist = "Test Artist",
            album = "Test Album",
            duration = 240000L,
            data = "/storage/emulated/0/Music/$title.mp3"
        )
    }
}
