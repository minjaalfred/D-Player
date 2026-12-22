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
package com.dplayer.service

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.dplayer.database.entities.Playlist
import com.dplayer.database.entities.Song

class MediaBrowserService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        // Initialize media session
        val player = androidx.media3.exoplayer.ExoPlayer.Builder(this).build()
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    private fun createMediaItem(id: String, title: String, description: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setTitle(title)
                    .setDescription(description)
                    .build()
            )
            .build()
    }

    private fun createSongMediaItem(song: Song): MediaItem {
        return MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.data)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setAlbumTitle(song.album)
                    .setDurationMs(song.duration)
                    .build()
            )
            .build()
    }

    private fun createPlaylistMediaItem(playlist: Playlist): MediaItem {
        return MediaItem.Builder()
            .setMediaId(playlist.id.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setTitle(playlist.name)
                    .setDescription("${playlist.songCount} songs")
                    .build()
            )
            .build()
    }

    private fun createArtistMediaItem(artist: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId("artist_$artist")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setTitle(artist)
                    .setDescription("Artist")
                    .build()
            )
            .build()
    }

    private fun createAlbumMediaItem(album: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId("album_$album")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setTitle(album)
                    .setDescription("Album")
                    .build()
            )
            .build()
    }

    private fun createFolderMediaItem(folder: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId("folder_$folder")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setTitle(folder)
                    .setDescription("Folder")
                    .build()
            )
            .build()
    }

    private fun getSampleSongs(): List<Song> {
        return listOf(
            Song(
                id = 1,
                title = "Sample Song 1",
                artist = "Sample Artist 1",
                album = "Sample Album 1",
                albumId = 1,
                duration = 240000,
                data = "/storage/emulated/0/Music/Sample Song 1.mp3",
                dateAdded = System.currentTimeMillis(),
                dateModified = System.currentTimeMillis(),
                size = 10000000,
                bitrate = 320,
                sampleRate = 44100,
                channels = 2,
                format = "MP3",
                trackNumber = 1,
                year = 2024,
                genre = "Pop"
            )
        )
    }

    private fun getSamplePlaylists(): List<Playlist> {
        return listOf(
            Playlist(
                id = 1,
                name = "Favorites",
                description = "Favorite songs",
                songCount = 10,
                duration = 2400000,
                dateCreated = System.currentTimeMillis(),
                dateModified = System.currentTimeMillis(),
                isSmart = false
            )
        )
    }

    private fun getSampleArtists(): List<String> =
        listOf("Sample Artist 1", "Sample Artist 2", "Sample Artist 3")

    private fun getSampleAlbums(): List<String> =
        listOf("Sample Album 1", "Sample Album 2", "Sample Album 3")

    private fun getSampleFolders(): List<String> =
        listOf("Music", "Downloads", "Podcasts")

    override fun onDestroy() {
        super.onDestroy()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
    }
}
