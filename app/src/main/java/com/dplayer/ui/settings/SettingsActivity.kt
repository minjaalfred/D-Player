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
package com.dplayer.ui.settings

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.SingletonImageLoader
import com.dplayer.MusicApplication
import com.dplayer.service.DlnaServerService
import com.dplayer.service.SleepTimerService
import com.dplayer.ui.equalizer.EqualizerActivity
import com.dplayer.ui.theme.DPlayerTheme
import com.dplayer.ui.viewmodel.MainViewModel
import com.dplayer.ui.components.MusicFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val REPEAT_LABELS = listOf("Off", "One", "All")

class SettingsActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            DPlayerTheme {
                Scaffold(
                    topBar = { TopAppBar(title = { Text("Settings") }) }
                ) { padding ->
                    SettingsScreen(modifier = Modifier.padding(padding))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.applicationContext as MusicApplication
    val prefs = app.preferences
    val scope = rememberCoroutineScope()
    val mainViewModel: MainViewModel = viewModel()

    var hiResAudio by remember { mutableStateOf(false) }
    var gaplessPlayback by remember { mutableStateOf(true) }
    var fadeSeconds by remember { mutableIntStateOf(0) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatModeIndex by remember { mutableIntStateOf(0) }
    var repeatMenuExpanded by remember { mutableStateOf(false) }
    var dlnaEnabled by remember { mutableStateOf(false) }
    var sleepMinutes by remember { mutableIntStateOf(0) }
    var showCustomSleepInput by remember { mutableStateOf(false) }
    var customSleepText by remember { mutableStateOf("") }
    var isScanning by remember { mutableStateOf(false) }
    var isClearing by remember { mutableStateOf(false) }
    var selectedFolders by remember { mutableStateOf<Set<String>>(emptySet()) }
    var folderRoots by remember { mutableStateOf<List<MusicFolder>>(emptyList()) }
    var showFolderPicker by remember { mutableStateOf(false) }

    // Load saved values once
    LaunchedEffect(Unit) {
        hiResAudio = prefs.isHiResAudio()
        gaplessPlayback = prefs.isGaplessPlayback()
        fadeSeconds = prefs.getFadeSeconds()
        shuffleEnabled = prefs.isShuffleEnabled()
        repeatModeIndex = prefs.getRepeatMode().coerceIn(0, 2)
        dlnaEnabled = prefs.isDlnaEnabled()
        sleepMinutes = prefs.getSleepTimerMinutes()
        selectedFolders = prefs.getFolderRoots()
    }

    // ---- Actions ----

    fun startSleepTimer(minutes: Int) {
        sleepMinutes = minutes
        SleepTimerService().startTimer(context, minutes)
        scope.launch(Dispatchers.IO) { prefs.setSleepTimerMinutes(minutes) }
    }

    fun cancelSleepTimer() {
        sleepMinutes = 0
        SleepTimerService().cancelTimer(context)
        scope.launch(Dispatchers.IO) { prefs.setSleepTimerMinutes(0) }
    }

    fun setDlnaServerRunning(enabled: Boolean) {
        val intent = Intent(context, DlnaServerService::class.java).apply {
            action = if (enabled) DlnaServerService.ACTION_START else DlnaServerService.ACTION_STOP
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun rescanMusic() {
        isScanning = true
        mainViewModel.scanMusic { count ->
            isScanning = false
            Toast.makeText(context, "Found $count songs", Toast.LENGTH_SHORT).show()
        }
    }

    fun clearCacheAndLibrary() {
        isClearing = true
        scope.launch {
            withContext(Dispatchers.IO) {
                context.cacheDir.deleteRecursively()
                app.database.songDao().clearAll()
            }
            SingletonImageLoader.get(context).memoryCache?.clear()
            isClearing = false
            Toast.makeText(
                context,
                "Cache and library cleared. Tap Rescan Music to rebuild.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    if (showFolderPicker) {
        AlertDialog(
            onDismissRequest = { showFolderPicker = false },
            title = { Text("Music folders") },
            text = {
                Column {
                    val options = listOf(MusicFolder("", 0)) + folderRoots
                    options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    // "All folders" clears the selection; other rows toggle on and off
                                    selectedFolders = when {
                                        option.path.isEmpty() -> emptySet()
                                        option.path in selectedFolders -> selectedFolders - option.path
                                        else -> selectedFolders + option.path
                                    }
                                    val saved = selectedFolders
                                    scope.launch(Dispatchers.IO) { prefs.setFolderRoots(saved) }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = if (option.path.isEmpty()) selectedFolders.isEmpty() else option.path in selectedFolders,
                                onCheckedChange = null,
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(if (option.path.isEmpty()) "All folders" else option.path)
                                if (option.songCount > 0) {
                                    Text(
                                        "${option.songCount} songs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFolderPicker = false }) { Text("Close") }
            },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {

        // ---- Audio ----
        SettingsCard(title = "Audio") {
            SettingRow(icon = Icons.Default.Audiotrack, title = "Hi-Res Audio", description = "Enable high-resolution audio output") {
                Switch(checked = hiResAudio, onCheckedChange = { enabled ->
                    hiResAudio = enabled
                    scope.launch(Dispatchers.IO) { prefs.setHiResAudio(enabled) }
                })
            }

            Spacer(Modifier.height(8.dp))

            SettingRow(icon = Icons.Default.SkipNext, title = "Gapless Playback", description = "No silence between tracks") {
                Switch(checked = gaplessPlayback, onCheckedChange = { enabled ->
                    gaplessPlayback = enabled
                    scope.launch(Dispatchers.IO) { prefs.setGaplessPlayback(enabled) }
                })
            }

            Spacer(Modifier.height(8.dp))

            SettingRow(icon = Icons.Default.SkipNext, title = "Fade in & out", description = "Fade at the start and end of each song") {
                Text(if (fadeSeconds == 0) "Off" else "${fadeSeconds}s", style = MaterialTheme.typography.labelMedium)
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0, 1, 2, 3, 5, 8).forEach { seconds ->
                    FilterChip(
                        selected = fadeSeconds == seconds,
                        onClick = {
                            fadeSeconds = seconds
                            scope.launch(Dispatchers.IO) { prefs.setFadeSeconds(seconds) }
                        },
                        label = { Text(if (seconds == 0) "Off" else "${seconds}s") },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = { context.startActivity(Intent(context, EqualizerActivity::class.java)) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Earbuds, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Equalizer")
            }
        }

        // ---- Playback ----
        SettingsCard(title = "Playback") {
            SettingRow(icon = Icons.Default.Shuffle, title = "Shuffle", description = "Play songs in random order") {
                Switch(checked = shuffleEnabled, onCheckedChange = { enabled ->
                    shuffleEnabled = enabled
                    scope.launch(Dispatchers.IO) { prefs.setShuffleEnabled(enabled) }
                })
            }

            Spacer(Modifier.height(8.dp))

            SettingRow(icon = Icons.Default.Repeat, title = "Repeat") {
                Box {
                    OutlinedButton(onClick = { repeatMenuExpanded = true }) {
                        Text(REPEAT_LABELS[repeatModeIndex])
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(expanded = repeatMenuExpanded, onDismissRequest = { repeatMenuExpanded = false }) {
                        REPEAT_LABELS.forEachIndexed { idx, label ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    repeatModeIndex = idx
                                    repeatMenuExpanded = false
                                    scope.launch(Dispatchers.IO) { prefs.setRepeatMode(idx) }
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = { rescanMusic() },
                enabled = !isScanning,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isScanning) "Scanning..." else "Rescan Music")
            }
        }

        // ---- Library & System ----
        SettingsCard(title = "Library") {
            SettingRow(icon = Icons.Default.DeleteSweep, title = "Clear Cache and Library") {
                Button(onClick = { clearCacheAndLibrary() }, enabled = !isClearing) {
                    Text(if (isClearing) "Clearing..." else "Clear")
                }
            }

            Spacer(Modifier.height(12.dp))

            // Sleep timer: label on top, preset chips below
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text("Sleep Timer", style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = sleepMinutes == 0,
                    onClick = { cancelSleepTimer() },
                    label = { Text("Off") }
                )

                SleepTimerService.PRESETS_MINUTES.forEach { minutes ->
                    FilterChip(
                        selected = sleepMinutes == minutes,
                        onClick = { startSleepTimer(minutes) },
                        label = { Text("$minutes m") }
                    )
                }

                if (showCustomSleepInput) {
                    OutlinedTextField(
                        value = customSleepText,
                        onValueChange = { if (it.isEmpty() || it.toIntOrNull() != null) customSleepText = it },
                        modifier = Modifier.width(72.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    IconButton(onClick = {
                        val mins = (customSleepText.toIntOrNull() ?: 5).coerceIn(1, 480)
                        showCustomSleepInput = false
                        startSleepTimer(mins)
                    }) { Icon(Icons.Default.Check, contentDescription = "Start timer") }

                    IconButton(onClick = { showCustomSleepInput = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel")
                    }
                } else {
                    FilterChip(
                        selected = false,
                        onClick = { showCustomSleepInput = true },
                        label = { Text("Custom") }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            SettingRow(icon = Icons.Outlined.Settings, title = "DLNA Server") {
                Switch(checked = dlnaEnabled, onCheckedChange = { enabled ->
                    dlnaEnabled = enabled
                    scope.launch(Dispatchers.IO) { prefs.setDlnaEnabled(enabled) }
                    setDlnaServerRunning(enabled)
                })
            }

            Spacer(Modifier.height(12.dp))

            SettingRow(
                icon = Icons.Default.Folder,
                title = "Music folders",
                description = if (selectedFolders.isEmpty()) "All folders" else selectedFolders.joinToString(", ") { it.substringAfterLast('/') },
            ) {
                Button(onClick = {
                    scope.launch {
                        folderRoots = mainViewModel.getFolderRootCandidates()
                        showFolderPicker = true
                    }
                }) { Text("Choose") }
            }

            Spacer(Modifier.height(12.dp))

            SettingRow(icon = Icons.Default.BatteryChargingFull, title = "Background playback", description = "Stop your phone pausing music when the screen is off") {
                Button(onClick = {
                    context.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }) { Text("Battery") }
            }

            Spacer(Modifier.height(12.dp))

            SettingRow(icon = Icons.Default.Info, title = "About") {
                Text("v1.0.0")
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun SettingRow(
    icon: ImageVector? = null,
    title: String,
    description: String? = null,
    trailing: @Composable () -> Unit = {}
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (!description.isNullOrBlank()) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        trailing()
    }
}
