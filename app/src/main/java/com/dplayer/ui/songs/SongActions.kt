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

import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.dplayer.database.entities.Song
import com.dplayer.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The actions in a song's three-dot menu, in the order they appear. */
enum class SongAction(val label: String, val icon: ImageVector) {
    PLAY_NEXT("Play next", Icons.Filled.PlaylistPlay),
    ADD_TO_PLAYLIST("Add to playlist", Icons.Filled.PlaylistAdd),
    MOVE("Move", Icons.Filled.DriveFileMove),
    COPY("Copy", Icons.Filled.ContentCopy),
    RENAME("Rename", Icons.Filled.Edit),
    DELETE("Delete", Icons.Filled.Delete),
    SHARE("Share music file", Icons.Filled.Share),
}

/** Lets song rows reach the actions controller without passing it through every screen. */
val LocalSongActions = compositionLocalOf<SongActionController?> { null }

/**
 * Runs file and playback actions for songs.
 *
 * Renaming, deleting, and moving use MediaStore. On Android 11 and newer the system asks the
 * user to confirm each of these, so the controller waits for that answer through [launchSystem].
 * Copy and move write to a folder the user picks with [launchFolderPicker].
 */
class SongActionController(
    private val context: Context,
    private val viewModel: MainViewModel,
    private val playNext: (Song) -> Unit,
    private val launchFolderPicker: () -> Unit,
    private val launchSystem: (IntentSender) -> Unit,
) {
    private val scope = MainScope()

    /** Dialog state, read by [SongActionDialogs]. */
    var renaming by mutableStateOf<Song?>(null)
    var deleting by mutableStateOf<Song?>(null)
    var transferring by mutableStateOf<Pair<Song, Boolean>?>(null)  // second value: true = move

    private var pendingTransfer: Pair<Song, Boolean>? = null
    private var onSystemApproved: (() -> Unit)? = null

    fun perform(song: Song, action: SongAction) {
        when (action) {
            SongAction.PLAY_NEXT -> {
                playNext(song)
                toast("\"${song.title}\" will play next")
            }
            SongAction.SHARE -> share(song)
            SongAction.RENAME -> renaming = song
            SongAction.DELETE -> deleting = song
            SongAction.MOVE -> transferring = song to true
            SongAction.COPY -> transferring = song to false
            SongAction.ADD_TO_PLAYLIST -> Unit  // handled by the list screen's playlist dialog
        }
    }

    /** Called after the user confirms a move or copy. Opens the folder picker. */
    fun startTransfer(song: Song, move: Boolean) {
        transferring = null
        pendingTransfer = song to move
        launchFolderPicker()
    }

    /** Called when the user has picked a destination folder. */
    fun onFolderPicked(treeUri: Uri) {
        val (song, move) = pendingTransfer ?: return
        pendingTransfer = null
        scope.launch {
            val copied = withContext(Dispatchers.IO) { copyToFolder(song, treeUri) }
            if (!copied) {
                toast("Couldn't copy \"${song.title}\" to that folder")
            } else if (move) {
                requestDelete(song, movedTo = true)
            } else {
                toast("Copied \"${song.title}\"")
                viewModel.scanMusic { }
            }
        }
    }

    fun confirmDelete(song: Song) {
        deleting = null
        requestDelete(song, movedTo = false)
    }

    fun rename(song: Song, newBaseName: String) {
        renaming = null
        val name = newBaseName.trim()
        if (name.isEmpty()) return

        val extension = File(song.data).extension
        val displayName = if (extension.isEmpty()) name else "$name.$extension"
        val resolver = context.contentResolver
        val uri = mediaUri(song)
        val values = ContentValues().apply { put(MediaStore.Audio.Media.DISPLAY_NAME, displayName) }

        val doRename = {
            try {
                resolver.update(uri, values, null, null)
                toast("Renamed to \"$displayName\"")
                viewModel.scanMusic { }
            } catch (_: Exception) {
                toast("Couldn't rename \"${song.title}\"")
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sender = MediaStore.createWriteRequest(resolver, listOf(uri)).intentSender
            awaitSystemApproval(sender, doRename)
        } else {
            try {
                doRename()
            } catch (e: SecurityException) {
                recoverableIntent(e)?.let { awaitSystemApproval(it, doRename) }
                    ?: toast("Permission needed to rename this file")
            }
        }
    }

    // ---- Share ----

    private fun share(song: Song) {
        val uri = mediaUri(song)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = context.contentResolver.getType(uri) ?: "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(song.title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share \"${song.title}\""))
    }

    // ---- Delete and move ----

    private fun requestDelete(song: Song, movedTo: Boolean) {
        val resolver = context.contentResolver
        val uri = mediaUri(song)
        val done = {
            toast(if (movedTo) "Moved \"${song.title}\"" else "Deleted \"${song.title}\"")
            viewModel.scanMusic { }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sender = MediaStore.createDeleteRequest(resolver, listOf(uri)).intentSender
            awaitSystemApproval(sender, done)
        } else {
            try {
                resolver.delete(uri, null, null)
                done()
            } catch (e: SecurityException) {
                recoverableIntent(e)?.let { awaitSystemApproval(it) { resolver.delete(uri, null, null); done() } }
                    ?: toast("Permission needed to delete this file")
            }
        }
    }

    /** Copies the song into the folder the user picked. Returns false if anything fails. */
    private fun copyToFolder(song: Song, treeUri: Uri): Boolean {
        val resolver = context.contentResolver
        return try {
            val source = mediaUri(song)
            val parent = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri),
            )
            val mimeType = resolver.getType(source) ?: "audio/*"
            val target = DocumentsContract.createDocument(
                resolver,
                parent,
                mimeType,
                File(song.data).name,
            ) ?: return false

            val input = resolver.openInputStream(source) ?: return false
            val output = resolver.openOutputStream(target) ?: run {
                input.close()
                return false
            }
            input.use { src -> output.use { dst -> src.copyTo(dst) } }
            true
        } catch (_: Exception) {
            false
        }
    }

    // ---- Helpers ----

    /** Runs [onApproved] once the user agrees to the system prompt. */
    private fun awaitSystemApproval(sender: IntentSender, onApproved: () -> Unit) {
        this.onSystemApproved = onApproved
        launchSystem(sender)
    }

    /** Called by the activity when the system prompt returns. */
    fun onSystemResult(approved: Boolean) {
        val callback = onSystemApproved
        onSystemApproved = null
        if (approved) callback?.invoke() else toast("Cancelled")
    }

    /** On Android 10 and newer, a permission error may carry an intent the user can accept. */
    private fun recoverableIntent(e: SecurityException): IntentSender? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
            return e.userAction.actionIntent.intentSender
        }
        return null
    }

    private fun mediaUri(song: Song): Uri =
        ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id)

    private fun toast(message: String) {
        scope.launch {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
}
