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

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dplayer.database.entities.Playlist
import com.dplayer.database.entities.Song
import com.dplayer.ui.components.MusicFolder
import com.dplayer.ui.library.DetailWithBack
import com.dplayer.ui.library.FoldersContent
import com.dplayer.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

private enum class PlaylistsTab { PLAYLISTS, LOCAL_FOLDERS }

/**
 * Playlists tab, with two views: Playlists (Smart Mixes, your playlists, import and export)
 * and Local Folders (the music folders found in the library).
 */
@Composable
fun PlaylistsScreen(
    viewModel: MainViewModel,
    onPlay: (List<Song>, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableStateOf(PlaylistsTab.PLAYLISTS) }
    var openPlaylistId by remember { mutableStateOf<Long?>(null) }
    var openFolder by remember { mutableStateOf<String?>(null) }
    var pendingSong by remember { mutableStateOf<Song?>(null) }
    var showNewDialog by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Playlist?>(null) }

    val playlists by viewModel.playlists.observeAsState(emptyList())
    val allSongs by viewModel.allSongs.observeAsState(emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val fileName = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
                ?: "Imported playlist"
            viewModel.importM3u(uri, fileName) { added, missing ->
                val message = if (missing > 0) "Imported $added songs ($missing not found)" else "Imported $added songs"
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == PlaylistsTab.PLAYLISTS,
                    onClick = {
                        tab = PlaylistsTab.PLAYLISTS
                        openFolder = null
                    },
                    label = { Text("Playlists") },
                )
                FilterChip(
                    selected = tab == PlaylistsTab.LOCAL_FOLDERS,
                    onClick = {
                        tab = PlaylistsTab.LOCAL_FOLDERS
                        openPlaylistId = null
                    },
                    label = { Text("Local Folders") },
                )
            }
            Spacer(Modifier.height(12.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    PlaylistsTab.PLAYLISTS -> {
                        val openId = openPlaylistId
                        if (openId == null) {
                            PlaylistsOverview(
                                viewModel = viewModel,
                                playlists = playlists,
                                onPlay = onPlay,
                                onOpen = { openPlaylistId = it },
                                onNew = { showNewDialog = true },
                                onImport = { importLauncher.launch(arrayOf("*/*")) },
                                onRename = { renaming = it },
                                onDelete = { viewModel.deletePlaylist(it.id) },
                                onExport = { playlist ->
                                    scope.launch {
                                        val songs = viewModel.getSongsInPlaylistSync(playlist.id)
                                        sharePlaylist(context, playlist.name, viewModel.buildM3u(playlist.name, songs))
                                    }
                                },
                            )
                        } else {
                            val live = remember(openId) { viewModel.getSongsInPlaylist(openId) }
                            val songs by live.observeAsState(emptyList())
                            DetailWithBack(
                                title = playlists.firstOrNull { it.id == openId }?.name ?: "Playlist",
                                songs = songs,
                                viewModel = viewModel,
                                onBack = { openPlaylistId = null },
                                onPlay = onPlay,
                                onMore = { pendingSong = it },
                            )
                        }
                    }

                    PlaylistsTab.LOCAL_FOLDERS -> FoldersContent(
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

        // Instant Smart Mix: shuffles the whole library and starts playing it
        ExtendedFloatingActionButton(
            onClick = {
                if (allSongs.isNotEmpty()) {
                    val shuffled = allSongs.shuffled()
                    onPlay(shuffled, 0)
                }
            },
            icon = { Icon(Icons.Default.Shuffle, contentDescription = null) },
            text = { Text("Smart Mix") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }

    if (showNewDialog) {
        NameDialog(
            title = "New playlist",
            initialName = "",
            confirmLabel = "Create",
            onConfirm = { name ->
                viewModel.createPlaylist(name) { id ->
                    tab = PlaylistsTab.PLAYLISTS
                    openPlaylistId = id
                }
                showNewDialog = false
            },
            onDismiss = { showNewDialog = false },
        )
    }

    renaming?.let { playlist ->
        NameDialog(
            title = "Rename playlist",
            initialName = playlist.name,
            confirmLabel = "Save",
            onConfirm = { name ->
                viewModel.renamePlaylist(playlist.id, name)
                renaming = null
            },
            onDismiss = { renaming = null },
        )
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

@Composable
private fun PlaylistsOverview(
    viewModel: MainViewModel,
    playlists: List<Playlist>,
    onPlay: (List<Song>, Int) -> Unit,
    onOpen: (Long) -> Unit,
    onNew: () -> Unit,
    onImport: () -> Unit,
    onRename: (Playlist) -> Unit,
    onDelete: (Playlist) -> Unit,
    onExport: (Playlist) -> Unit,
) {
    // Smart mixes are persisted in the Room DB by the SmartMixRepository after every
    // library scan, and the view reads them straight back from here as a StateFlow.
    val smartMixes by viewModel.smartMixes.collectAsState(emptyList())

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 96.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item { SectionTitle(icon = Icons.Default.AutoAwesome, title = "Smart Mixes", autoUpdated = true) }

        items(smartMixes.chunked(2)) { rowMixes ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                rowMixes.forEach { mix -> SmartMixCard(
                    title = mix.title,
                    subtitle = mix.subtitle,
                    icon = mix.icon,
                    badge = mix.badge,
                    modifier = Modifier.weight(1f),
                    onClick = { if (mix.songs.isNotEmpty()) onPlay(mix.songs, 0) },
                ) }
                if (rowMixes.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Your Playlists",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onImport) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import")
                }
                TextButton(onClick = onNew) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        if (playlists.isEmpty()) {
            item {
                Text(
                    "No playlists yet. Create one, or import an .m3u file.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }

        items(playlists, key = { it.id }) { playlist ->
            PlaylistRow(
                playlist = playlist,
                onClick = { onOpen(playlist.id) },
                onExport = { onExport(playlist) },
                onRename = { onRename(playlist) },
                onDelete = { onDelete(playlist) },
            )
        }
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, title: String, autoUpdated: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        if (autoUpdated) {
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    "Auto-updated",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun SmartMixCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badge: String? = null,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(120.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.weight(1f))
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Icon(
                Icons.Default.PlayCircle,
                contentDescription = "Play",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Column {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    onClick: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                playlist.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${playlist.songCount} songs",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onExport) {
            Icon(Icons.Default.FileDownload, contentDescription = "Export playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Playlist options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Delete") },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

/** Shares an M3U playlist as text, so it can be saved to Files or sent to another app. */
private fun sharePlaylist(context: Context, name: String, m3u: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "audio/x-mpegurl"
        putExtra(Intent.EXTRA_SUBJECT, name)
        putExtra(Intent.EXTRA_TEXT, m3u)
    }
    context.startActivity(Intent.createChooser(intent, "Export $name"))
}
