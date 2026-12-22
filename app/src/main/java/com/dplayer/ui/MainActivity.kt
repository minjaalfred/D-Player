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
package com.dplayer.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import com.dplayer.ui.songs.LocalSongActions
import com.dplayer.ui.songs.SongActionController
import com.dplayer.ui.songs.SongActionDialogs
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.activity.compose.BackHandler
import com.dplayer.ui.player.QueueScreen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dplayer.database.entities.Song
import com.dplayer.service.MusicService
import com.dplayer.ui.equalizer.EqualizerActivity
import com.dplayer.ui.library.LibraryScreen
import com.dplayer.ui.player.NowPlayingScreen
import com.dplayer.ui.player.PlaybackSnapshot
import com.dplayer.ui.player.rememberPlaybackSnapshot
import com.dplayer.ui.playlists.PlaylistsScreen
import com.dplayer.ui.theme.DPlayerTheme
import com.dplayer.ui.viewmodel.MainViewModel

/** The four bottom-navigation destinations. Equalizer opens its own screen. */
enum class Destination(val label: String, val icon: ImageVector) {
    LIBRARY("Library", Icons.Default.LibraryMusic),
    QUEUE("Queue", Icons.AutoMirrored.Filled.QueueMusic),
    EQUALIZER("Equalizer", Icons.Default.Tune),
    PLAYLISTS("Playlists", Icons.AutoMirrored.Filled.QueueMusic),
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    /** Lets the user pick the folder that a song is copied or moved into. */
    private val folderPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) songActions.onFolderPicked(uri)
    }

    /** Shows Android's confirmation prompt for rename, delete, and move (Android 10+). */
    private val systemApprovalLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        songActions.onSystemResult(result.resultCode == RESULT_OK)
    }

    private val songActions: SongActionController by lazy {
        SongActionController(
            context = this,
            viewModel = viewModel,
            playNext = ::playSongNext,
            launchFolderPicker = { folderPicker.launch(null) },
            launchSystem = { sender ->
                systemApprovalLauncher.launch(IntentSenderRequest.Builder(sender).build())
            },
        )
    }

    private var isScanning by mutableStateOf(value = false)
    private var scanCount by mutableIntStateOf(0)

    /** Bound to MusicService for playback. Null until the connection is made. */
    private var musicService by mutableStateOf<MusicService?>(null)

    /** The list the current playback was started from; used by Now Playing's queue. */
    private var currentQueue by mutableStateOf<List<Song>>(emptyList())

    /** Result of the last voice search: a counter (so repeats still fire) and the recognised text. */
    private var voiceCounter = 0
    private var voiceResult by mutableStateOf<Pair<Int, String>?>(null)

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) {
            voiceCounter += 1
            voiceResult = voiceCounter to text
        }
    }

    private val musicConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            musicService = (service as? MusicService.LocalBinder)?.getService()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            musicService = null
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        if (permissions.values.all { it }) startScan()
        else Toast.makeText(this, "Storage permission required to scan music", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            DPlayerTheme {
                CompositionLocalProvider(LocalSongActions provides songActions) {
                MainScreen(
                    viewModel = viewModel,
                    isScanning = isScanning,
                    scanCount = scanCount,
                    musicService = musicService,
                    queue = currentQueue,
                    voiceResult = voiceResult,
                    onVoiceSearch = ::startVoiceSearch,
                    onPlay = ::playSongs,
                    onScanMusic = ::startScan,
                    onOpenEqualizer = { startActivity(Intent(this, EqualizerActivity::class.java)) },
                    onOpenDlnaSettings = {
                        startActivity(Intent(this, com.dplayer.ui.settings.SettingsActivity::class.java))
                    },
                    onOpenAbout = {
                        startActivity(Intent(this, com.dplayer.ui.settings.AboutActivity::class.java))
                    },
                )
                SongActionDialogs(songActions)
                }
            }
        }

        if (intent?.action == "com.dplayer.action.TRIGGER_SCAN") startScan()
        else checkPermissions()
    }

    override fun onStart() {
        super.onStart()
        bindService(Intent(this, MusicService::class.java), musicConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onStop() {
        super.onStop()
        unbindService(musicConnection)
        musicService = null
    }

    /**
     * Plays [songs] starting at [index] as a queue, so Next and Previous move through the list.
     * Falls back to single-track playback if the service isn't connected yet.
     */
    private fun playSongs(songs: List<Song>, index: Int) {
        if (songs.isEmpty()) return
        val start = index.coerceIn(0, songs.size - 1)
        currentQueue = songs
        val service = musicService
        if (service != null) {
            service.playQueue(songs, start)
        } else {
            viewModel.playSong(songs[start])
        }
    }

    /** Adds [song] to the front of the queue, so it plays after the current track. */
    private fun playSongNext(song: Song) {
        val service = musicService
        if (service != null) {
            service.insertAfterCurrent(song)
        } else {
            viewModel.playSong(song)
        }
    }

    private fun startVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Search your music")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Voice search is not available on this device", Toast.LENGTH_LONG).show()
        }
    }

    private fun startScan() {
        isScanning = true
        scanCount = 0
        viewModel.scanMusic { count ->
            isScanning = false
            scanCount = count
            Toast.makeText(
                this,
                if (count > 0) "Found $count songs" else "No music files found",
                if (count > 0) Toast.LENGTH_SHORT else Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun checkPermissions() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) startScan()
        else requestPermissionLauncher.launch(missing.toTypedArray())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    isScanning: Boolean,
    scanCount: Int,
    musicService: MusicService?,
    queue: List<Song>,
    voiceResult: Pair<Int, String>?,
    onVoiceSearch: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onScanMusic: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenDlnaSettings: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    var destination by remember { mutableStateOf(Destination.LIBRARY) }
    var nowPlayingOpen by remember { mutableStateOf(false) }
    val snapshot = rememberPlaybackSnapshot(musicService)
    val allSongs by viewModel.allSongs.observeAsState(emptyList())
    val nowSong = allSongs.firstOrNull { it.id == snapshot.songId }
    // The queue as the service has it, so songs added with "Play next" appear in order
    val queueSongs = snapshot.queueIds.mapNotNull { id -> allSongs.firstOrNull { it.id == id } }

    if (isScanning) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Scanning Music Library") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("Found $scanCount songs so far...")
                }
            },
            confirmButton = {},
        )
    }

    // The full Now Playing screen covers the app when the floating mini player is tapped
    if (nowPlayingOpen) {
        BackHandler { nowPlayingOpen = false }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Now Playing") },
                    navigationIcon = {
                        IconButton(onClick = { nowPlayingOpen = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close")
                        }
                    },
                )
            },
        ) { padding ->
            NowPlayingScreen(
                snapshot = snapshot,
                song = nowSong,
                songPath = nowSong?.data,
                queue = queueSongs,
                service = musicService,
                onToggleFavorite = { s -> viewModel.setFavorite(s.id, !s.isFavorite) },
                onPlayQueueIndex = { index -> musicService?.playQueueItem(index) },
                modifier = Modifier.padding(padding).fillMaxSize(),
            )
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("D-Player") },
                actions = {
                    IconButton(onClick = onScanMusic) {
                        Icon(Icons.Default.Refresh, contentDescription = "Rescan Music")
                    }
                    IconButton(onClick = onOpenDlnaSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                    IconButton(onClick = onOpenAbout) {
                        Icon(Icons.Default.Info, contentDescription = "About")
                    }
                },
            )
        },
        bottomBar = {
            Column {
                if (snapshot.songId != null) {
                    MiniPlayer(
                        snapshot = snapshot,
                        title = nowSong?.title ?: snapshot.title,
                        service = musicService,
                        onOpen = { nowPlayingOpen = true },
                    )
                }
                NavigationBar {
                    Destination.entries.forEach { item ->
                        NavigationBarItem(
                            selected = destination == item,
                            onClick = {
                                if (item == Destination.EQUALIZER) onOpenEqualizer() else destination = item
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (destination) {
                Destination.LIBRARY -> LibraryScreen(
                    viewModel = viewModel,
                    voiceResult = voiceResult,
                    onVoiceSearch = onVoiceSearch,
                    onPlay = onPlay,
                    modifier = Modifier.fillMaxSize(),
                )

                Destination.QUEUE -> QueueScreen(
                    songs = queueSongs,
                    currentSongId = snapshot.songId,
                    onPlayIndex = { index -> musicService?.playQueueItem(index) },
                    modifier = Modifier.fillMaxSize(),
                )

                Destination.PLAYLISTS -> PlaylistsScreen(
                    viewModel = viewModel,
                    onPlay = onPlay,
                    modifier = Modifier.fillMaxSize(),
                )

                // Equalizer opens its own screen from the navigation bar
                Destination.EQUALIZER -> Unit
            }
        }
    }
}

/** Bar above the navigation bar. Tapping it opens Now Playing. */
@Composable
private fun MiniPlayer(
    snapshot: PlaybackSnapshot,
    title: String,
    service: MusicService?,
    onOpen: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 4.dp)
                        .clickable(onClick = onOpen),
                ) {
                    Text(
                        title.ifEmpty { "Now playing" },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        snapshot.artist.ifEmpty { "Unknown Artist" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { service?.togglePlayPause() }) {
                    Icon(
                        if (snapshot.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (snapshot.isPlaying) "Pause" else "Play",
                    )
                }
                IconButton(onClick = { service?.playNext() }) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next")
                }
            }
            LinearProgressIndicator(
                progress = { snapshot.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(2.dp),
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}


