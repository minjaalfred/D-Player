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

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.dplayer.database.entities.Song
import com.dplayer.service.MusicService
import com.dplayer.ui.theme.DPlayerTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

class PlayerActivity : ComponentActivity() {
    private var musicService: MusicService? = null
    private var isBound = false

    // Service connection — binds to MusicService for real playback control
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MusicService.LocalBinder
            musicService = binder.getService()
            isBound = true
            playerActivityServiceRef = musicService
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            musicService = null
            playerActivityServiceRef = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Receive song from Intent if available (for direct play-from-list navigation)
        val initialSong = IntentCompat.getParcelableExtra(intent, EXTRA_SONG, Song::class.java)

        setContent {
            DPlayerTheme {
                PlayerScreen(
                    service = musicService,
                    isBound = isBound,
                    initialSong = initialSong,
                    onBack = ::finish,
                )
            }
        }

        // Bind to MusicService for real playback
        val serviceIntent = Intent(this, MusicService::class.java)
        startService(serviceIntent) // Ensure service is running (foreground)
        bindService(serviceIntent, serviceConnection, BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isBound && musicService != null) {
            unbindService(serviceConnection)
            isBound = false
        }
        playerActivityServiceRef = null
    }

    companion object {
        const val EXTRA_SONG = "current_song"
    }
}

/** Mutable reference to the bound service, set by ServiceConnection */
var playerActivityServiceRef: MusicService? = null

@Composable
fun PlayerScreen(
    service: MusicService?,
    isBound: Boolean,
    initialSong: Song?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(value = false) }

    // Real-time progress update — polls service every 500ms for smooth slider tracking
    LaunchedEffect(isBound, initialSong?.id) {
        while (true) {
            delay(500.milliseconds)

            val svc = service ?: playerActivityServiceRef
            if (svc != null) {
                position = svc.getCurrentPositionMs()
                duration = svc.getDurationMs()
                isPlaying = svc.isCurrentlyPlaying()
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        // Top bar with back button
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Start,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        }

        // Album art with gradient background — loads real artwork from URI via Coil
        Box(
            modifier = Modifier.size(280.dp).clip(MaterialTheme.shapes.large),
            contentAlignment = Alignment.Center,
        ) {
            if (initialSong != null && initialSong.albumArtUri.isNotEmpty()) {
                AsyncImage(
                    model = initialSong.albumArtUri.toUri(),
                    contentDescription = "Album art for ${initialSong.title}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                // Fallback gradient background with music icon
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                        ),
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(80.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                }
            }

            // Play/pause overlay indicator (subtle)
            if (!isPlaying) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
        }

        // Song info — title and artist
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            if (initialSong != null && initialSong.title.isNotEmpty()) {
                Text(
                    initialSong.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    initialSong.artist.ifEmpty { "Unknown Artist" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text("No song selected", style = MaterialTheme.typography.titleLarge)
            }
        }

        // Progress bar with real-time position from service
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Slider(
                value = if (duration > 0 && duration != 1L) position.toFloat() / duration.toFloat() else 0f,
                onValueChange = { newValue ->
                    val seekPos = (newValue * duration).toLong().coerceIn(0, duration)
                    position = seekPos
                },
                onValueChangeFinished = {},
                modifier = Modifier.fillMaxWidth(),
                enabled = true,
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(position))
                Text(formatTime(duration))
            }
        }

        // Playback controls — wired to MusicService via service binding
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(
                onClick = {
                    val svc = service ?: playerActivityServiceRef
                    if (svc != null) svc.playPrevious() else Log.w("PlayerScreen", "Service not bound")
                },
            ) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous")
            }

            Spacer(modifier = Modifier.width(24.dp))

            // Play/Pause button — larger with circular background
            Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { 0.15f },
                    strokeWidth = 3.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(72.dp),
                )
                IconButton(
                    onClick = {
                        val svc = service ?: playerActivityServiceRef
                        if (svc != null) svc.togglePlayPause() else Log.w("PlayerScreen", "Service not bound")
                    },
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(modifier = Modifier.width(24.dp))

            IconButton(
                onClick = {
                    val svc = service ?: playerActivityServiceRef
                    if (svc != null) svc.playNext() else Log.w("PlayerScreen", "Service not bound")
                },
            ) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next")
            }
        }
    }
}

private fun formatTime(millis: Long): String {
    val minutes = millis / 60_000
    val seconds = (millis % 60_000) / 1_000
    return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
}
