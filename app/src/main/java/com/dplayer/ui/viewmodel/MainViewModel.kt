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
package com.dplayer.ui.viewmodel

import android.app.Application
import androidx.lifecycle.*
import com.dplayer.database.MusicDatabase
import com.dplayer.database.entities.Playlist
import com.dplayer.MusicApplication
import com.dplayer.database.entities.Song
import com.dplayer.ui.components.MusicFolder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.dplayer.scanner.MusicScanner
import com.dplayer.ui.playlists.SmartMixRepository
import com.dplayer.ui.playlists.SmartMix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = (application as com.dplayer.MusicApplication).database
    private val songDao = database.songDao()
    private val playlistDao = database.playlistDao()

    private val preferences = (application as MusicApplication).preferences

    /** The folders chosen in Settings (empty = all folders). */
    val folderRootsFlow: Flow<Set<String>> = preferences.folderRootsFlow
    
    // ---- LiveData from Room (auto-updates when DB changes) ----
    val allSongs: LiveData<List<Song>> = songDao.getAllSongs()
    val artists: LiveData<List<String>> = songDao.getAllArtists()
    val albums: LiveData<List<String>> = songDao.getAllAlbums()
    val genres: LiveData<List<String>> = songDao.getAllGenres()
    
    // ---- Transformed views (computed from allSongs) ----
    private val _songs = MutableLiveData<List<Song>>(emptyList())
    val songs: List<Song> get() = _songs.value ?: emptyList()

    private var currentSongIndex = 0
    
    // ---- Playback state ----
    // ---- Current song & playback state ----
    private val _currentSong = MutableLiveData<Song?>(null)
    val currentSong: LiveData<Song?> = _currentSong
    
    private val _isPlaying = MutableLiveData(false)
    val isPlaying: Boolean get() = _isPlaying.value ?: false

    // ---- Playlist data (LiveData-backed for collectAsState) ----
    private val _playlists = MutableLiveData<List<Playlist>>(emptyList())
    val playlists: LiveData<List<Playlist>> = _playlists

    // ---- Smart mixes (persisted smart playlists, refreshed from the library) ----
    private val smartMixRepository = SmartMixRepository(playlistDao)
    private val _smartMixes = MutableStateFlow<List<SmartMix>>(emptyList())
    val smartMixes: StateFlow<List<SmartMix>> = _smartMixes.asStateFlow()

    /** Get full songs for a specific playlist */
    fun getSongsInPlaylist(playlistId: Long): LiveData<List<Song>> {
        return playlistDao.getFullSongsInPlaylist(playlistId)
    }

    suspend fun getSongsInPlaylistSync(playlistId: Long): List<Song> {
        return playlistDao.getFullSongsInPlaylistSync(playlistId)
    }

    // ---- Queue management ----
    private val _queue = MutableLiveData<List<Song>>(emptyList())
    val queue: List<Song> get() = _queue.value ?: emptyList()

    init {
        // Observe allSongs and update computed views whenever the database changes
        allSongs.observeForever { rawSongs ->
            _songs.value = rawSongs ?: emptyList()
        }
        
        // Observe playlists from database
        playlistDao.getAllPlaylists().observeForever { rawPlaylists ->
            _playlists.value = rawPlaylists ?: emptyList()
        }

        // Persisted smart playlists feed the UI directly; library changes refresh
        // them on disk so the mixes always match what is on the device.
        allSongs.observeForever { _ ->
            viewModelScope.launch(Dispatchers.IO) {
                val songs = songDao.getAllSongsSync()
                val mixes = smartMixRepository.refresh(songs)
                _smartMixes.value = mixes
            }
        }
    }

    /** Scan device storage, clear old DB entries, insert new songs. */
    fun scanMusic(onComplete: ((Int) -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val scanner = MusicScanner(getApplication())
            
            // Scan the device first. If nothing is found (for example, no permission), keep the library as it is.
            val scannedSongs = scanner.scanAudioFiles()
            val existing = songDao.getAllSongsSync().associateBy { it.id }

            if (scannedSongs.isNotEmpty()) {
                // Keep what the user has done: favourites, play counts, and last played time
                val merged = scannedSongs.map { song ->
                    val old = existing[song.id]
                    if (old == null) song else song.copy(
                        isFavorite = old.isFavorite,
                        playCount = old.playCount,
                        lastPlayed = old.lastPlayed,
                    )
                }
                songDao.insertSongs(merged)

                // Remove only the songs that are no longer on the device
                val scannedIds = scannedSongs.map { it.id }.toSet()
                existing.keys.filterNot { it in scannedIds }.forEach { songDao.deleteSong(it) }
            }

            withContext(Dispatchers.Main) {
                onComplete?.invoke(scannedSongs.size)
            }
        }
    }

    // ---- Browse queries (use LiveData for auto-updates) ----
    fun getSongsByArtist(artist: String): LiveData<List<Song>> = songDao.getSongsByArtist(artist)
    
    fun getSongsByAlbum(album: String): LiveData<List<Song>> = songDao.getSongsByAlbum(album)

    fun getFavoriteSongs(): LiveData<List<Song>> = songDao.getFavoriteSongs()
    
    fun getMostPlayed(limit: Int = 50): LiveData<List<Song>> = songDao.getMostPlayed(limit)
    
    fun getRecentlyPlayed(limit: Int = 50): LiveData<List<Song>> = songDao.getRecentlyPlayed(limit)

    fun getRecentlyAdded(): LiveData<List<Song>> = songDao.getRecentlyAdded()

    /** Search songs by title, artist, or album */
    fun searchSongs(query: String): LiveData<List<Song>> {
        return if (query.isBlank()) allSongs else songDao.searchSongs(query)
    }

    // ---- Folder browsing ----
    suspend fun getTopLevelFolders(): List<String> = withContext(Dispatchers.IO) {
        val allSongs = songDao.getAllSongsSync()
        allSongs.mapNotNull { song ->
            val path = song.data.trim()
            if (path.isEmpty()) null else {
                // Extract the first meaningful directory after the base path.
                try {
                    File(path).parent?.substringAfterLast("/") ?: ""
                } catch (_: Exception) { "" }
            }
        }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    suspend fun getSongsInFolder(folderName: String): List<Song> = withContext(Dispatchers.IO) {
        val allSongs = songDao.getAllSongsSync()
        allSongs.filter { song ->
            val path = song.data.lowercase()
            "/$folderName/" in path || path.startsWith("/storage/emulated/0/$folderName/")
        }
    }

    // ---- Playback actions (delegate to MusicService via Intent or binder) ----
    fun playSong(song: Song) {
        _currentSong.value = song
        _isPlaying.value = true
        
        // Set up queue starting from this song
        val idx = songs.indexOf(song).takeIf { it >= 0 } ?: 0
        currentSongIndex = idx
        _queue.value = songs.toList()

        // Delegate to MusicService for real playback via Intent action
        val app = getApplication<android.app.Application>()
        android.content.Intent(app, com.dplayer.service.MusicService::class.java).apply {
            action = "com.dplayer.action.PLAY_SONG"
            putExtra("song_data", song.data)
        }.also { app.startService(it) }
    }

    fun recordPlay(song: Song) {
        viewModelScope.launch(Dispatchers.IO) {
            songDao.incrementPlayCount(song.id, System.currentTimeMillis())
        }
    }

    /** Toggle favorite status for a song */
    fun setFavorite(songId: Long, isFav: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            songDao.setFavorite(songId, isFav)
        }
    }

    // ---- DLNA / UPnP Server (placeholder methods - would need actual implementation) ----
    fun startDlnaServer() {
        // Start DLNA server service via intent
        val app = getApplication<android.app.Application>()
        android.content.Intent(app, com.dplayer.service.DlnaServerService::class.java).apply {
            action = "com.dplayer.action.START_DLNA"
        }.also { app.startService(it) }
    }

    fun stopDlnaServer() {
        // Stop DLNA server service via intent
        val app = getApplication<android.app.Application>()
        android.content.Intent(app, com.dplayer.service.DlnaServerService::class.java).apply {
            action = "com.dplayer.action.STOP_DLNA"
        }.also { app.startService(it) }
    }

    // ---- Music folders ----

    /** Folders that contain music. When [roots] is not empty, only folders inside one of them are kept. */
    suspend fun getMusicFolders(roots: Set<String>): List<MusicFolder> = withContext(Dispatchers.IO) {
        songDao.getAllSongsSync()
            .mapNotNull { File(it.data).parent }
            .filter { folder -> roots.isEmpty() || roots.any { folder.startsWith(it) } }
            .groupingBy { it }
            .eachCount()
            .map { (path, count) -> MusicFolder(path, count) }
            .sortedBy { it.path.lowercase() }
    }

    /** Top-level folders a user can choose as their music root, such as /storage/emulated/0/Music. */
    suspend fun getFolderRootCandidates(): List<MusicFolder> = withContext(Dispatchers.IO) {
        songDao.getAllSongsSync()
            .mapNotNull { File(it.data).parent }
            .groupingBy { rootOf(it) }
            .eachCount()
            .map { (path, count) -> MusicFolder(path, count) }
            .sortedBy { it.path.lowercase() }
    }

    /** Songs whose file sits directly inside [folderPath]. */
    suspend fun getSongsInFolderPath(folderPath: String): List<Song> = withContext(Dispatchers.IO) {
        songDao.getAllSongsSync().filter { File(it.data).parent == folderPath }
    }

    private fun rootOf(path: String): String {
        val prefix = "/storage/emulated/0/"
        return if (path.startsWith(prefix)) {
            prefix + path.removePrefix(prefix).substringBefore('/')
        } else {
            "/" + path.removePrefix("/").substringBefore('/')
        }
    }

    // ---- Playlists ----

    fun createPlaylist(name: String, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = playlistDao.createNewPlaylist(name.trim().ifEmpty { "New playlist" })
            withContext(Dispatchers.Main) { onCreated(id) }
        }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = playlistDao.getPlaylistById(playlistId) ?: return@launch
            playlistDao.updatePlaylist(
                playlistId,
                name.trim().ifEmpty { current.name },
                current.description,
                System.currentTimeMillis(),
            )
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            playlistDao.deleteAllSongsFromPlaylist(playlistId)
            playlistDao.deletePlaylist(playlistId)
        }
    }

    /** Adds one song to each of the chosen playlists. Playlists that already have it are skipped. */
    fun addSongToPlaylists(songId: Long, playlistIds: List<Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            playlistIds.forEach { playlistDao.addSongToPlaylist(it, songId) }
        }
    }

    /**
     * Imports an .m3u or .m3u8 file as a new playlist. Entries are matched to library songs by
     * their full file path. [onDone] receives how many songs were added and how many were not found.
     */
    fun importM3u(uri: android.net.Uri, fileName: String, onDone: (added: Int, missing: Int) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val lines = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readLines() }
                ?: emptyList()
            val entries = lines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            val byPath = songDao.getAllSongsSync().associateBy { it.data }
            val ids = entries.mapNotNull { byPath[it]?.id }

            val name = fileName.substringBeforeLast('.').ifEmpty { "Imported playlist" }
            val playlistId = playlistDao.createNewPlaylist(name)
            val added = playlistDao.addSongsToPlaylist(playlistId, ids)

            withContext(Dispatchers.Main) { onDone(added, entries.size - ids.size) }
        }
    }

    /** Builds an extended M3U playlist (text) from songs, for exporting. */
    fun buildM3u(name: String, songs: List<Song>): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#PLAYLIST:$name")
        songs.forEach { song ->
            appendLine("#EXTINF:${song.duration / 1000},${song.artist.ifEmpty { "Unknown" }} - ${song.title}")
            appendLine(song.data)
        }
    }

    fun isDlnaServerRunning(): Boolean {
        // Would need to check service state - placeholder for now
        return false
    }
}
