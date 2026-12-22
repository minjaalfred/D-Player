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
package com.dplayer.scanner

import android.content.Context
import android.provider.MediaStore
import com.dplayer.database.entities.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Scans the device's MediaStore for audio files and returns a list of Song entities.
 */
class MusicScanner(private val context: Context) {

    companion object {
        private const val TAG = "MusicScanner"

        private val AUDIO_EXTENSIONS = listOf(
            ".mp3", ".aac", ".m4a", ".ogg", ".flac",
            ".wav", ".webm", ".wma", ".opus", ".ape", ".wv"
        )

        /** True if the file's extension is a supported audio type. */
        internal fun isAudioExtension(file: File): Boolean {
            val ext = file.extension.lowercase()
            return AUDIO_EXTENSIONS.any { it.endsWith(ext) }
                    || ext in listOf("mp3", "aac", "m4a", "ogg", "flac", "wav", "webm", "wma", "opus")
        }

        /** Maps a MIME type (or the file extension as a fallback) to a display format name. */
        internal fun mimeTypeToFormat(mimeType: String?, filePath: String): String {
            if (!mimeType.isNullOrEmpty()) return when (mimeType.lowercase()) {
                "audio/mpeg" -> "MP3"
                "audio/mp4", "audio/aac" -> "AAC"
                "audio/ogg" -> "OGG"
                "audio/flac" -> "FLAC"
                "audio/wav" -> "WAV"
                else -> mimeType.uppercase()
            }
            return when (filePath.substringAfterLast('.', "").lowercase()) {
                "mp3" -> "MP3"
                "aac", "m4a" -> "AAC"
                "ogg" -> "OGG"
                "flac" -> "FLAC"
                "wav" -> "WAV"
                "webm" -> "WEBM"
                "wma" -> "WMA"
                else -> "UNKNOWN"
            }
        }
    }

    /** Scan MediaStore and return all audio files found. */
    suspend fun scanAudioFiles(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.BITRATE,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.MIME_TYPE,
        )

        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val bitrateCol = cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val dateModifiedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
            val mimeTypeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)

            while (cursor.moveToNext()) {
                try {
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    if (filePath.isNullOrEmpty()) continue

                    val file = File(filePath)
                    if (!file.exists() || !isAudioExtension(file)) continue

                    val mimeType = if (mimeTypeCol >= 0) cursor.getString(mimeTypeCol) else null
                    val format = mimeTypeToFormat(mimeType, filePath)

                    songs.add(
                        Song(
                            id = cursor.getLong(idCol),
                            title = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else "Unknown Title",
                            artist = if (artistCol >= 0) {
                                val a = cursor.getString(artistCol)
                                if (a.isNullOrEmpty() || a == "Unknown") "" else a
                            } else "",
                            album = if (albumCol >= 0) {
                                val a = cursor.getString(albumCol)
                                if (a.isNullOrEmpty()) "(Unknown Album)" else a
                            } else "(Unknown Album)",
                            albumId = cursor.getLong(albumIdCol),
                            duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L,
                            data = filePath,
                            dateAdded = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) * 1000 else System.currentTimeMillis(),
                            dateModified = if (dateModifiedCol >= 0) cursor.getLong(dateModifiedCol) * 1000 else System.currentTimeMillis(),
                            size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L,
                            bitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0,
                            sampleRate = 44100,
                            channels = 2,
                            format = format,
                            trackNumber = if (trackCol >= 0 && !cursor.isNull(trackCol)) {
                                val trackStr = cursor.getString(trackCol) ?: "0"
                                trackStr.split("/").firstOrNull()?.toIntOrNull() ?: 0
                            } else 0,
                            year = if (yearCol >= 0) cursor.getInt(yearCol) else 0,
                            genre = "",
                            albumArtUri = buildAlbumArtUri(
                                cursor.getLong(albumIdCol).takeIf { it > 0 } ?: 0L
                            ),
                            hasLyrics = false,
                            isFavorite = false,
                            playCount = 0,
                            lastPlayed = 0,
                        )
                    )
                } catch (e: Exception) {
                    android.util.Log.w(TAG, "Error parsing song at cursor position", e)
                }
            }
        } ?: run {
            android.util.Log.e(TAG, "Failed to query MediaStore for audio files")
        }

        android.util.Log.d(TAG, "Scanned ${songs.size} audio files from MediaStore")
        songs
    }

    private fun buildAlbumArtUri(albumId: Long): String {
        if (albumId <= 0) return ""
        return "content://media/external/audio/albumart/$albumId"
    }

    suspend fun scanFolder(folderPath: String): List<Song> = withContext(Dispatchers.IO) {
        val folderFile = File(folderPath)
        if (!folderFile.isDirectory || !folderFile.exists()) return@withContext emptyList<Song>()
        // Delegate to the main scan and filter by folder
        scanAudioFiles().filter { it.data.startsWith(folderPath) }
    }
}
