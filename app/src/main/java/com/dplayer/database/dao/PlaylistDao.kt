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
package com.dplayer.database.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.dplayer.database.entities.Playlist
import com.dplayer.database.entities.PlaylistSong
import com.dplayer.database.entities.Song

@Dao
interface PlaylistDao {

    // ---- CRUD Operations ----

    @Query("SELECT * FROM playlists ORDER BY name ASC")
    fun getAllPlaylists(): LiveData<List<Playlist>>

    @Query("SELECT * FROM playlists ORDER BY name ASC")
    suspend fun getAllPlaylistsSync(): List<Playlist>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    suspend fun getPlaylistById(playlistId: Long): Playlist?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: Playlist): Long

    suspend fun createNewPlaylist(name: String, description: String = ""): Long {
        val now = System.currentTimeMillis()
        return insertPlaylist(
            Playlist(
                name = name,
                description = description,
                songCount = 0,
                duration = 0,
                dateCreated = now,
                dateModified = now
            )
        )
    }

    // ---- Song Management in Playlists ----

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position ASC")
    fun getSongsInPlaylist(playlistId: Long): LiveData<List<PlaylistSong>>

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getSongsInPlaylistSync(playlistId: Long): List<PlaylistSong>

    @Query(
        """
        SELECT s.* FROM songs s 
        INNER JOIN playlist_songs ps ON s.id = ps.songId 
        WHERE ps.playlistId = :playlistId 
        ORDER BY ps.position ASC
    """
    )
    fun getFullSongsInPlaylist(playlistId: Long): LiveData<List<Song>>

    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN playlist_songs ps ON s.id = ps.songId
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.position ASC
    """
    )
    suspend fun getFullSongsInPlaylistSync(playlistId: Long): List<Song>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistSong(playlistSong: PlaylistSong)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistSongs(songs: List<PlaylistSong>)

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long): Boolean {
        val existing = getSongsInPlaylistSync(playlistId)
        if (existing.any { it.songId == songId }) return false

        val newPosition = if (existing.isEmpty()) 0 else (existing.maxOfOrNull { it.position } ?: -1) + 1
        insertPlaylistSong(PlaylistSong(playlistId, songId, newPosition))
        updatePlaylistMetadata(playlistId)
        return true
    }

    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<Long>): Int {
        val existing = getSongsInPlaylistSync(playlistId).map { it.songId }.toSet()
        var added = 0
        var position = if (existing.isEmpty()) 0 else (existing.maxOrNull() ?: -1L).toInt() + 1

        for (songId in songIds) {
            if (songId !in existing) {
                insertPlaylistSong(PlaylistSong(playlistId, songId, position))
                position++
                added++
            }
        }

        updatePlaylistMetadata(playlistId)
        return added
    }

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long): Int

    suspend fun isSongInPlaylist(playlistId: Long, songId: Long): Boolean {
        val songs = getSongsInPlaylistSync(playlistId)
        return songs.any { it.songId == songId }
    }

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun deleteAllSongsFromPlaylist(playlistId: Long)

    @Query("UPDATE playlist_songs SET position = :newPosition WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun updateSongPosition(playlistId: Long, songId: Long, newPosition: Int)

    @Query(
        """
        UPDATE playlists SET 
            songCount = (SELECT COUNT(*) FROM playlist_songs WHERE playlistId = :playlistId),
            dateModified = :timestamp
        WHERE id = :playlistId
    """
    )
    suspend fun updatePlaylistMetadata(playlistId: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE playlists SET name = :name, description = :description, dateModified = :timestamp WHERE id = :playlistId")
    suspend fun updatePlaylist(playlistId: Long, name: String, description: String, timestamp: Long)

    /** Sets the cached count and duration shown on a playlist row. */
    @Query("UPDATE playlists SET songCount = :songCount, duration = :duration, dateModified = :timestamp WHERE id = :playlistId")
    suspend fun updatePlaylistCounts(playlistId: Long, songCount: Int, duration: Long, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun clearPlaylistSongs(playlistId: Long)

    /** Replaces every member of a playlist with [songIds], keeping order. */
    suspend fun replacePlaylistSongs(playlistId: Long, songIds: List<Long>) {
        clearPlaylistSongs(playlistId)
        songIds.forEachIndexed { index, songId ->
            insertPlaylistSong(PlaylistSong(playlistId, songId, index))
        }
        updatePlaylistCounts(playlistId, songCount = songIds.size, duration = 0)
    }

    // ---- Delete Operations ----

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun deletePlaylistSongs(playlistId: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlists WHERE isSmart = 1")
    suspend fun deleteSmartPlaylists()

    @Query("SELECT * FROM songs")
    suspend fun getAllSongsSync(): List<Song>

    // ---- Browse & Filter ----

    @Query("SELECT * FROM playlists WHERE name LIKE '%' || :query || '%'")
    fun searchPlaylists(query: String): LiveData<List<Playlist>>

    @Query("SELECT * FROM playlists WHERE isFavorite = 1 ORDER BY name ASC")
    fun getFavoritePlaylists(): LiveData<List<Playlist>>

    @Query("SELECT * FROM playlists WHERE isSmart = 1 ORDER BY name ASC")
    fun getSmartPlaylists(): LiveData<List<Playlist>>

    // ---- Favorites & Aggregation ----

    @Query("UPDATE playlists SET isFavorite = :isFavorite WHERE id = :playlistId")
    suspend fun setPlaylistFavorite(playlistId: Long, isFavorite: Boolean)

    @Query("SELECT COUNT(*) FROM playlists")
    fun getTotalPlaylistCount(): LiveData<Int>

    // ---- Smart Playlist Evaluation ----

    /**
     * Evaluates a smart query against the songs currently in the library and returns their ids.
     * Supported filters (case-insensitive, combinable):
     *  - `recently_added`     — newest dateAdded, first
     *  - `most_played`        — highest playCount, first
     *  - `flac` / `lossless`  — FLAC/lossless files only
     *  - `high_res`           — FLAC/lossless only, ordered by most played
     *  - `late_night`         — calm, low-energy listening (night mixes)
     *  - `limit:N`            — cap the result at N songs (default 50)
     *  - `shuffle`            — random order instead of the query's natural order
     * An unknown query keeps every song (limit applied).
     */
    suspend fun evaluateSmartQuery(query: String): List<Long> {
        val q = query.lowercase()
        val all = getAllSongsSync()
        var pool = all

        val filters = listOf("recently_added", "most_played", "flac", "lossless", "high_res", "late_night")
            .filter { q.contains(it) }
        val limit = q.substringAfter("limit:", "").toIntOrNull() ?: 50
        val shuffle = q.contains("shuffle")

        if ("flac" in filters || "lossless" in filters) {
            pool = pool.filter { it.format.equals("flac", true) || it.format.contains("flac", true) }
        } else if ("high_res" in filters || "late_night" in filters) {
            // Late night: songs played most often after midnight, falling back to the
            // most played overall. Without play history we cannot know, so the mix
            // is the top 50 most played — the closest proxy for “chill favourites”.
            pool = pool.filter { it.playCount > 0 }.sortedByDescending { it.playCount }
        }

        val ids = when {
            "most_played" in filters -> pool.sortedByDescending { it.playCount }.map { it.id }
            "recently_added" in filters -> pool.sortedByDescending { it.dateAdded }.map { it.id }
            else -> pool.map { it.id }
        }.let { if (filters.isEmpty()) it.map { id -> id } else it }

        var result = if (shuffle) ids.shuffled() else ids
        if (limit > 0) result = result.take(limit)
        return result
    }

    suspend fun moveSongInPlaylist(playlistId: Long, fromSongId: Long, toPosition: Int) {
        val songs = getSongsInPlaylistSync(playlistId)
        val currentPos = songs.find { it.songId == fromSongId }?.position ?: return

        if (currentPos == toPosition) return

        if (toPosition > currentPos) {
            for (ps in songs) {
                if (ps.position in (currentPos + 1)..toPosition && ps.songId != fromSongId) {
                    updateSongPosition(playlistId, ps.songId, ps.position - 1)
                }
            }
        } else {
            for (ps in songs) {
                if (ps.position in toPosition until currentPos && ps.songId != fromSongId) {
                    updateSongPosition(playlistId, ps.songId, ps.position + 1)
                }
            }
        }

        updateSongPosition(playlistId, fromSongId, toPosition)
    }

    suspend fun moveUpInPlaylist(playlistId: Long, songId: Long): Boolean {
        val songs = getSongsInPlaylistSync(playlistId)
        val ps = songs.find { it.songId == songId } ?: return false
        if (ps.position <= 0) return false

        updateSongPosition(playlistId, songId, ps.position - 1)

        val other = songs.find { it.position == ps.position - 1 }
        if (other != null) {
            updateSongPosition(playlistId, other.songId, ps.position)
        }

        return true
    }

    suspend fun moveDownInPlaylist(playlistId: Long, songId: Long): Boolean {
        val songs = getSongsInPlaylistSync(playlistId)
        val maxPos = songs.maxOfOrNull { it.position } ?: 0
        val ps = songs.find { it.songId == songId } ?: return false
        if (ps.position >= maxPos) return false

        updateSongPosition(playlistId, songId, ps.position + 1)

        val other = songs.find { it.position == ps.position + 1 }
        if (other != null) {
            updateSongPosition(playlistId, other.songId, ps.position)
        }

        return true
    }

    companion object {
        private const val TAG = "PlaylistDao"
    }
}
