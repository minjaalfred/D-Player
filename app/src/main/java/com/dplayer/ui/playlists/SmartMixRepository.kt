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
package com.dplayer.ui.playlists

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.ui.graphics.vector.ImageVector
import com.dplayer.database.dao.PlaylistDao
import com.dplayer.database.entities.Playlist
import com.dplayer.database.entities.Song

/**
 * A computed smart playlist shown on the Playlists tab. The mix is rebuilt from the
 * library whenever it changes and persisted as a smart playlist in Room, so the cards
 * survive app restarts and stay in sync with whatever is on the device.
 *
 * @property title    Display name of the mix, e.g. "Most Played".
 * @property subtitle Track count + total duration, e.g. "142 tracks - 9h 18m".
 * @property icon     Material icon for the card.
 * @property badge    Optional badge rendered on the card, e.g. "24-BIT".
 * @property query    Smart-query persisted on the playlist row, e.g. "most_played limit:50".
 * @property songs    Resolved tracks in play order, carried along so the card can play
 *                    the mix without another database lookup.
 */
data class SmartMix(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badge: String? = null,
    val query: String,
    val songs: List<Song> = emptyList(),
)

/** Formats a duration in ms for mix subtitles, e.g. 9h 18m / 42m / 1m 05s. */
fun formatMixDuration(durationMs: Long): String {
    if (durationMs <= 0) return "0m"
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        minutes > 0 && seconds > 0 -> "${minutes}m ${seconds}s"
        minutes > 0 -> "${minutes}m"
        else -> "${seconds}s"
    }
}

/** "142 tracks - 9h 18m" - shared subtitle builder for every mix card. */
fun mixSubtitle(trackCount: Int, totalDurationMs: Long): String {
    if (trackCount == 0) return "No tracks yet"
    val tracks = if (trackCount == 1) "1 track" else "$trackCount tracks"
    return "$tracks - ${formatMixDuration(totalDurationMs)}"
}

/**
 * Rebuilds the four smart mixes (Most Played, Recently Added, Hi-Res Only, Late Night Chill)
 * from the current library and persists each one as a smart playlist in Room, so the DB
 * stays the single source of truth for what the Playlists tab shows.
 */
class SmartMixRepository(
    private val playlistDao: PlaylistDao,
) {

    companion object {
        private const val MAX_MIX_SIZE = 50
    }

    /** Recompute all four mixes and return them for the UI. */
    suspend fun refresh(songs: List<Song>): List<SmartMix> {
        val now = System.currentTimeMillis()
        val lossless = songs.filter { it.format.contains("flac", ignoreCase = true) }

        val mostPlayed = songs.filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }
            .take(MAX_MIX_SIZE)
        val recentlyAdded = songs.sortedByDescending { it.dateAdded }
            .take(MAX_MIX_SIZE)
        val hiRes = lossless.sortedByDescending { it.playCount }
            .take(MAX_MIX_SIZE)
        val lateNight = mostPlayed

        val mixes = listOf(
            SmartMix(
                title = "Most Played",
                subtitle = mixSubtitle(mostPlayed.size, mostPlayed.sumOf { it.duration }),
                icon = Icons.Default.TrendingUp,
                query = "most_played limit:$MAX_MIX_SIZE",
                songs = mostPlayed,
            ),
            SmartMix(
                title = "Recently Added",
                subtitle = mixSubtitle(recentlyAdded.size, recentlyAdded.sumOf { it.duration }),
                icon = Icons.Default.NewReleases,
                query = "recently_added limit:$MAX_MIX_SIZE",
                songs = recentlyAdded,
            ),
            SmartMix(
                title = "Hi-Res Only",
                subtitle = if (hiRes.isEmpty()) "No lossless files found"
                else mixSubtitle(hiRes.size, hiRes.sumOf { it.duration }),
                icon = Icons.Default.HighQuality,
                badge = "24-BIT",
                query = "high_res limit:$MAX_MIX_SIZE",
                songs = hiRes,
            ),
            SmartMix(
                title = "Late Night Chill",
                subtitle = if (lateNight.isEmpty()) "Play songs to build this"
                else mixSubtitle(lateNight.size, lateNight.sumOf { it.duration }),
                icon = Icons.Default.DarkMode,
                query = "late_night limit:$MAX_MIX_SIZE",
                songs = lateNight,
            ),
        )

        val songIds = mapOf(
            "most_played" to mostPlayed.map { it.id },
            "recently_added" to recentlyAdded.map { it.id },
            "high_res" to hiRes.map { it.id },
            "late_night" to lateNight.map { it.id },
        )

        playlistDao.deleteSmartPlaylists()
        for (mix in mixes) {
            val queryKey = mix.query.substringBefore(" ")
            val ids = songIds[queryKey].orEmpty()
            val duration = ids.sumOf { id -> songs.find { it.id == id }?.duration ?: 0 }
            val playlistId = playlistDao.insertPlaylist(
                Playlist(
                    name = mix.title,
                    description = mix.subtitle,
                    songCount = ids.size,
                    duration = duration,
                    dateCreated = now,
                    dateModified = now,
                    isSmart = true,
                    smartQuery = mix.query,
                ),
            )
            playlistDao.replacePlaylistSongs(playlistId, ids)
        }
        return mixes
    }
}
