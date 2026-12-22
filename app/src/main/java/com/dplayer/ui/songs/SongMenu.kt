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
package com.dplayer.ui.songs

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.dplayer.database.entities.Song
import com.dplayer.ui.playlists.NameDialog
import java.io.File

/**
 * The three-dot menu on a song row. [onAddToPlaylist] opens the playlist picker; every other
 * item is handled by the [SongActionController] provided through [LocalSongActions].
 */
@Composable
fun SongMenu(song: Song, onAddToPlaylist: () -> Unit) {
    val controller = LocalSongActions.current
    var open by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.Default.MoreVert,
                contentDescription = "More options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SongAction.entries.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    leadingIcon = { Icon(action.icon, contentDescription = null) },
                    onClick = {
                        open = false
                        if (action == SongAction.ADD_TO_PLAYLIST) {
                            onAddToPlaylist()
                        } else {
                            controller?.perform(song, action)
                        }
                    },
                )
            }
        }
    }
}

/** Dialogs for rename, delete, and move/copy. Place once, near the root of the screen. */
@Composable
fun SongActionDialogs(controller: SongActionController) {
    controller.renaming?.let { song ->
        NameDialog(
            title = "Rename song",
            initialName = File(song.data).nameWithoutExtension,
            confirmLabel = "Rename",
            onConfirm = { name -> controller.rename(song, name) },
            onDismiss = { controller.renaming = null },
        )
    }

    controller.deleting?.let { song ->
        AlertDialog(
            onDismissRequest = { controller.deleting = null },
            title = { Text("Delete song?") },
            text = {
                Text("\"${song.title}\" will be removed from your device. This can't be undone.")
            },
            confirmButton = {
                TextButton(onClick = { controller.confirmDelete(song) }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { controller.deleting = null }) { Text("Cancel") }
            },
        )
    }

    controller.transferring?.let { (song, move) ->
        AlertDialog(
            onDismissRequest = { controller.transferring = null },
            title = { Text(if (move) "Move song" else "Copy song") },
            text = {
                Text(
                    "Choose the folder to ${if (move) "move" else "copy"} " +
                        "\"${song.title}\" into. " +
                        if (move) "The original file is removed after it is copied." else "The original stays where it is."
                )
            },
            confirmButton = {
                TextButton(onClick = { controller.startTransfer(song, move) }) {
                    Text("Choose folder")
                }
            },
            dismissButton = {
                TextButton(onClick = { controller.transferring = null }) { Text("Cancel") }
            },
        )
    }
}
