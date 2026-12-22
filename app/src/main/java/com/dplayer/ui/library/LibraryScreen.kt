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
package com.dplayer.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LiveData
import com.dplayer.database.entities.Song
import com.dplayer.ui.components.AlbumList
import com.dplayer.ui.components.ArtistList
import com.dplayer.ui.components.MusicFolder
import com.dplayer.ui.components.MusicFolderList
import com.dplayer.ui.components.formatDuration
import com.dplayer.ui.player.qualityLabel
import com.dplayer.ui.playlists.AddToPlaylistDialog
import com.dplayer.ui.songs.SongMenu
import com.dplayer.ui.viewmodel.MainViewModel
import java.util.Locale

/** The filter chips across the top of the Library. */
enum class LibraryChip(val label: String) {
    TRACKS("Tracks"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FAVOURITES("Favourites"),
    FOLDERS("Folders"),
}

/**
 * Library home: search, filter chips, and the song, album, artist, favourite, and folder views.
 * [onPlay] starts playback of a list of songs from the given index.
 * [voiceResult] is a (counter, text) pair from voice search; a new counter fills the search box.
 */
@Composable
fun LibraryScreen(
    viewModel: MainViewModel,
    onPlay: (List<Song>, Int) -> Unit,
    voiceResult: Pair<Int, String>?,
    onVoiceSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var chip by remember { mutableStateOf(LibraryChip.TRACKS) }
    var query by remember { mutableStateOf("") }
    var openAlbum by remember { mutableStateOf<String?>(null) }
    var openArtist by remember { mutableStateOf<String?>(null) }
    var openFolder by remember { mutableStateOf<String?>(null) }
    var pendingSong by remember { mutableStateOf<Song?>(null) }

    val allSongs by viewModel.allSongs.observeAsState(emptyList())
    val playlists by viewModel.playlists.observeAsState(emptyList())

    LaunchedEffect(voiceResult) {
        voiceResult?.let { query = it.second }
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SearchField(query = query, onQueryChange = { query = it }, onVoice = onVoiceSearch)
        Spacer(Modifier.height(4.dp))
        Text(
            "${String.format(Locale.US, "%,d", allSongs.size)} tracks in library",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(8.dp))
        Spacer(Modifier.height(12.dp))
        ChipRow(
            selected = chip,
            onSelect = {
                chip = it
                openAlbum = null
                openArtist = null
                openFolder = null
            },
        )
        Spacer(Modifier.height(8.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (query.isNotBlank()) {
                val matches = allSongs.filter { song ->
                    song.title.contains(query, ignoreCase = true) ||
                        song.artist.contains(query, ignoreCase = true) ||
                        song.album.contains(query, ignoreCase = true)
                }
                SongRows(songs = matches, viewModel = viewModel, onPlay = onPlay, onMore = { pendingSong = it })
            } else {
                when (chip) {
                    LibraryChip.TRACKS -> TracksContent(
                        viewModel = viewModel,
                        onPlay = onPlay,
                        onMore = { pendingSong = it },
                    )

                    LibraryChip.ALBUMS -> {
                        val album = openAlbum
                        if (album == null) {
                            val albums by viewModel.albums.observeAsState(emptyList())
                            AlbumList(albums = albums) { openAlbum = it }
                        } else {
                            DetailFromLive(
                                title = album,
                                liveSongs = remember(album) { viewModel.getSongsByAlbum(album) },
                                viewModel = viewModel,
                                onBack = { openAlbum = null },
                                onPlay = onPlay,
                                onMore = { pendingSong = it },
                            )
                        }
                    }

                    LibraryChip.ARTISTS -> {
                        val artist = openArtist
                        if (artist == null) {
                            val artists by viewModel.artists.observeAsState(emptyList())
                            ArtistList(artists = artists) { openArtist = it }
                        } else {
                            DetailFromLive(
                                title = artist,
                                liveSongs = remember(artist) { viewModel.getSongsByArtist(artist) },
                                viewModel = viewModel,
                                onBack = { openArtist = null },
                                onPlay = onPlay,
                                onMore = { pendingSong = it },
                            )
                        }
                    }

                    LibraryChip.FAVOURITES -> {
                        val favourites by remember { viewModel.getFavoriteSongs() }.observeAsState(emptyList())
                        SongRows(songs = favourites, viewModel = viewModel, onPlay = onPlay, onMore = { pendingSong = it })
                    }

                    LibraryChip.FOLDERS -> FoldersContent(
                        viewModel = viewModel,
                        openFolder = openFolder,
                        onOpen = { openFolder = it },
                        onBack = { openFolder = null },
                        onPlay = onPlay,
                        onMore = { pendingSong = it },
                    )
                }
            }
        }
    }

    pendingSong?.let { song ->
        AddToPlaylistDialog(
            songTitle = song.title,
            playlists = playlists,
            onConfirm = { ids ->
                viewModel.addSongToPlaylists(song.id, ids)
                pendingSong = null
            },
            onDismiss = { pendingSong = null },
        )
    }
}

// ---- Tracks: Quick Picks and history ----

@Composable
private fun TracksContent(
    viewModel: MainViewModel,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
) {
    val recent by remember { viewModel.getRecentlyPlayed(50) }.observeAsState(emptyList())

    val allSongs by viewModel.allSongs.observeAsState(emptyList())
    // Every track in the library, A to Z, numbered 1 to N
    val sorted = remember(allSongs) { allSongs.sortedBy { it.title.lowercase() } }
    val numbers = remember(sorted) { sorted.withIndex().associate { it.value.id to it.index + 1 } }

    if (sorted.isEmpty()) {
        EmptyMessage("No music yet. Tap the refresh button at the top to scan your device.")
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (recent.isNotEmpty()) {
            item { SectionHeader("Recently Played") }
            itemsIndexed(recent) { index, song ->
                SongRow(
                    song = song,
                    onClick = { onPlay(recent, index) },
                    onFavorite = { viewModel.setFavorite(song.id, !song.isFavorite) },
                    onMore = { onMore(song) },
                    position = numbers[song.id],
                    useListNumber = true,
                )
            }
        }

        item { SectionHeader("All tracks · ${sorted.size}") }
        itemsIndexed(sorted) { index, song ->
            SongRow(
                song = song,
                onClick = { onPlay(sorted, index) },
                onFavorite = { viewModel.setFavorite(song.id, !song.isFavorite) },
                onMore = { onMore(song) },
                position = index + 1,
                useListNumber = true,
            )
        }
    }
}

// ---- Shared song views ----

/** A scrolling list of song rows. Tapping a row plays the list from that row. */
@Composable
internal fun SongRows(
    songs: List<Song>,
    viewModel: MainViewModel,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
) {
    if (songs.isEmpty()) {
        EmptyMessage("No songs to show.")
        return
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(songs) { index, song ->
            SongRow(
                song = song,
                onClick = { onPlay(songs, index) },
                onFavorite = { viewModel.setFavorite(song.id, !song.isFavorite) },
                onMore = { onMore(song) },
                position = index + 1,
            )
        }
    }
}

/** A song list with a back button, used for album, artist, folder, and playlist views. */
@Composable
internal fun DetailWithBack(
    title: String,
    songs: List<Song>,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            SongRows(songs = songs, viewModel = viewModel, onPlay = onPlay, onMore = onMore)
        }
    }
}

@Composable
private fun DetailFromLive(
    title: String,
    liveSongs: LiveData<List<Song>>,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
) {
    val songs by liveSongs.observeAsState(emptyList())
    DetailWithBack(title = title, songs = songs, viewModel = viewModel, onBack = onBack, onPlay = onPlay, onMore = onMore)
}

/**
 * Folders that contain music, and the songs in the folder that is open.
 * Also used by the Local Folders view in the Playlists tab.
 */
@Composable
internal fun FoldersContent(
    viewModel: MainViewModel,
    openFolder: String?,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
) {
    val folderRoots by viewModel.folderRootsFlow.collectAsState(initial = emptySet())
    val allSongs by viewModel.allSongs.observeAsState(emptyList())

    if (openFolder == null) {
        val folders by produceState(initialValue = emptyList<MusicFolder>(), folderRoots, allSongs) {
            value = viewModel.getMusicFolders(folderRoots)
        }
        MusicFolderList(folders = folders, onFolderClick = { onOpen(it.path) })
    } else {
        val songs by produceState(initialValue = emptyList<Song>(), openFolder, allSongs) {
            value = viewModel.getSongsInFolderPath(openFolder)
        }
        DetailWithBack(
            title = openFolder.substringAfterLast('/'),
            songs = songs,
            viewModel = viewModel,
            onBack = onBack,
            onPlay = onPlay,
            onMore = onMore,
        )
    }
}

// ---- Rows and small pieces ----

@Composable
internal fun SongRow(
    song: Song,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onMore: () -> Unit,
    position: Int? = null,
    useListNumber: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tagged = if (song.trackNumber >= 1000) song.trackNumber % 1000 else song.trackNumber
        // Use the track number from the file's tags; if the file has none, use the position in the list
        // Library lists show the list position; album and folder lists prefer the file's track tag
        val track = if (useListNumber && position != null) position else if (tagged > 0) tagged else (position ?: 0)
        if (track > 0) {
            Text(
                track.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(28.dp),
            )
        }
        ArtPlaceholder(size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                song.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    song.artist.ifEmpty { "Unknown Artist" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                val badge = qualityLabel(song)
                if (badge.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    QualityBadge(badge)
                }
            }
        }
        Text(
            formatDuration(song.duration),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        IconButton(onClick = onFavorite) {
            Icon(
                if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (song.isFavorite) "Remove from favourites" else "Add to favourites",
                tint = if (song.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SongMenu(song = song, onAddToPlaylist = onMore)
    }
}

@Composable
private fun QuickPickCard(song: Song, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(144.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        ArtPlaceholder(size = 124.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            song.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            song.artist.ifEmpty { "Unknown Artist" },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ArtPlaceholder(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(MaterialTheme.shapes.medium)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer,
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

@Composable
internal fun QualityBadge(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun EmptyMessage(text: String) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onVoice: () -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        placeholder = { Text("Search tracks, albums, FLAC...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
                IconButton(onClick = onVoice) {
                    Icon(Icons.Default.Mic, contentDescription = "Voice search")
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
private fun ChipRow(selected: LibraryChip, onSelect: (LibraryChip) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LibraryChip.entries.forEach { chip ->
            FilterChip(
                selected = chip == selected,
                onClick = { onSelect(chip) },
                label = { Text(chip.label) },
            )
        }
    }
}
