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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.dplayer.database.entities.Song
import com.dplayer.service.MusicService
import kotlinx.coroutines.delay
import java.util.Locale

/** A snapshot of playback, refreshed a few times a second while it is on screen. */
data class PlaybackSnapshot(
    val songId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queueIds: List<Long> = emptyList(),
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
) {
    /** Playback progress from 0 to 1. */
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/** Polls the bound service, so the mini player and Now Playing screen stay in sync. */
@Composable
fun rememberPlaybackSnapshot(service: MusicService?, intervalMs: Long = 250L): PlaybackSnapshot {
    var snapshot by remember { mutableStateOf(PlaybackSnapshot()) }

    LaunchedEffect(service) {
        while (true) {
            if (service != null) {
                snapshot = PlaybackSnapshot(
                    songId = service.currentSongId,
                    title = service.getCurrentSongTitle(),
                    artist = service.getCurrentArtist(),
                    album = service.getCurrentAlbum(),
                    isPlaying = service.isCurrentlyPlaying(),
                    positionMs = service.getCurrentPositionMs().coerceAtLeast(0L),
                    durationMs = service.getDurationMs().coerceAtLeast(0L),
                    queueIds = service.queueMediaIds(),
                    shuffle = service.isShuffleOn(),
                    repeatMode = service.currentRepeatMode(),
                )
            }
            delay(intervalMs)
        }
    }
    return snapshot
}

/** Short quality label for a song, such as "FLAC · 44.1 kHz". Empty if nothing is known. */
fun qualityLabel(song: Song): String {
    val rate = if (song.sampleRate > 0) {
        String.format(Locale.US, "%.1f kHz", song.sampleRate / 1000.0)
    } else {
        ""
    }
    return listOf(song.format.ifEmpty { null }, rate.ifEmpty { null })
        .filterNotNull()
        .joinToString(" · ")
}
