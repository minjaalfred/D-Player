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
package com.dplayer.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import android.content.pm.ServiceInfo
import androidx.media3.common.AudioAttributes
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.dplayer.MusicApplication
import com.dplayer.R
import com.dplayer.database.entities.Song
import com.dplayer.util.AppPreferences
import com.dplayer.util.DspEqualizerAudioProcessor
import com.dplayer.util.DspEqualizer
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.media3.common.Timeline
import com.dplayer.database.entities.QueueItem
import com.dplayer.database.entities.QueueState

class MusicService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var notificationJob: Job? = null
    private var preferences: AppPreferences? = null

    // The DSP equalizer engine — shared between service and UI
    val equalizerProcessor = DspEqualizerAudioProcessor(DspEqualizer())

    companion object {
        const val NOTIFICATION_ID = 1
        const val CHANNEL_ID = "dplayer_music_channel"
        const val ACTION_PLAY_PAUSE = "com.dplayer.action.PLAY_PAUSE"
        const val ACTION_NEXT = "com.dplayer.action.NEXT"
        const val ACTION_PREVIOUS = "com.dplayer.action.PREVIOUS"
        const val ACTION_STOP = "com.dplayer.action.STOP"
        const val ACTION_PAUSE = "com.dplayer.action.PAUSE"

        /** Get the service instance for external binding (widgets, etc.) */
        fun getServiceInstance(context: Context): MusicService? {
            return try {
                context.startService(Intent(context, MusicService::class.java))
                null // Use startService; binder access requires binding
            } catch (_: Exception) {
                null
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        preferences = (application as MusicApplication).preferences

        // Create notification channel
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "D-Player Music",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Music playback controls"
                setShowBadge(false)
            }

            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }

        initializePlayer()
        settingsScope.launch {
            loadSavedSoundSettings()
            restoreQueue()
        }
        // Follow the fade setting live, and keep the volume ramp running
        settingsScope.launch {
            preferences?.fadeSecondsFlow?.collect { seconds -> fadeMs = seconds * 1000L }
        }
        settingsScope.launch { fadeLoop() }
    }

    private fun initializePlayer() {
        // Route decoded audio through the equalizer and sound effects before it reaches the output
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf<AudioProcessor>(equalizerProcessor))
                .build()
        }
        player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_READY -> if (player?.isPlaying == true) updateNotificationAndForeground()
                            Player.STATE_ENDED -> playNext()
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (isPlaying) startForegroundService()
                        else updateNotification()
                        saveQueue()
                    }

                    override fun onPositionDiscontinuity(
                        oldPosition: Player.PositionInfo,
                        newPosition: Player.PositionInfo,
                        reason: Int
                    ) {
                        updateNotificationAndForeground()
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        saveQueue()
                        // Count a play whenever a song starts, not only the one the user tapped
                        if (mediaItem != null && reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
                            recordPlay(mediaItem)
                        }
                    }

                    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                        saveQueue()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        android.util.Log.e("MusicService", "Playback error: ${error.message}")
                    }
                })
            }

        // Every play, pause, skip, and stop command goes through the fade logic, whether it comes from
        // the app, the notification, a headset, or a speaker's remote
        val exo = player!!
        val controlled = object : ForwardingPlayer(exo) {
            override fun play() = smoothPlay()
            override fun pause() = smoothPause()
            override fun setPlayWhenReady(playWhenReady: Boolean) {
                if (playWhenReady) smoothPlay() else smoothPause()
            }
            override fun seekToNext() = smoothChange { exo.seekToNext() }
            override fun seekToPrevious() = smoothChange { exo.seekToPrevious() }
            override fun stop() = smoothChange { exo.stop() }
        }
        mediaSession = MediaSession.Builder(this, controlled).build()
    }

    private fun startForegroundService() {
        val notification = createNotification()
        // Declaring the media playback type keeps playback alive with the screen off (Android 14+)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
    }

    private fun updateNotificationAndForeground() {
        if (isForegroundService()) {
            updateNotification()
        } else {
            startForegroundService()
        }
    }

    private fun isForegroundService(): Boolean = true

    private fun createNotification(): android.app.Notification {
        val currentMetadata = player?.currentMediaItem?.mediaMetadata

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(currentMetadata?.title ?: "D-Player")
            .setContentText(currentMetadata?.artist ?: "Now Playing")
            .setSubText(currentMetadata?.albumTitle ?: "")
            .setSmallIcon(R.drawable.ic_music_note)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)

        // Load album art if available
        currentMetadata?.artworkUri?.let { artworkUri ->
            if (artworkUri != android.net.Uri.EMPTY) {
                try {
                    val bitmap = android.graphics.BitmapFactory.decodeStream(
                        contentResolver.openInputStream(artworkUri)
                    )
                    if (bitmap != null) builder.setLargeIcon(bitmap)
                } catch (_: Exception) { /* URI not loadable, skip */ }
            }
        }

        return builder.build()
    }

    private fun updateNotification() {
        val notification = createNotification()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    private val settingsScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    /** Applies the saved equalizer and effect settings, so playback starts with the user's sound. */
    private suspend fun loadSavedSoundSettings() {
        val prefs = preferences ?: return
        equalizerProcessor.equalizer.fromPreferencesString(prefs.getEqualizerPreset())
        equalizerProcessor.equalizer.enabled = prefs.isEqMasterEnabled()
        equalizerProcessor.effects.setEffects(
            prefs.getSfxWidthPercent(),
            prefs.getSfxBassPercent(),
            prefs.getSfxReverb(),
            prefs.isLimiterEnabled(),
        )
        equalizerProcessor.effects.setVocalBoost(prefs.getSfxVocalPercent())
        fadeMs = prefs.getFadeSeconds() * 1000L
    }

    /** Sets the effects: width and bass as 0..100, a reverb preset index, and the limiter on or off. */
    fun applyEffects(widthPercent: Int, bassPercent: Int, reverbPreset: Int, limiterOn: Boolean) {
        equalizerProcessor.effects.setEffects(widthPercent, bassPercent, reverbPreset, limiterOn)
    }

    /**
     * Sets the player volume from the position in the song: it ramps up over the first [fadeMs]
     * and down over the last [fadeMs]. Runs every few tens of milliseconds.
     */
    private fun applyFade() {
        val p = player ?: return
        var gain = 1f
        if (fadeMs > 0L) {
            val position = p.currentPosition.coerceAtLeast(0L)
            if (position < fadeMs) {
                gain = kotlin.math.min(gain, position.toFloat() / fadeMs)
            }
            val duration = p.duration
            if (duration > 0L) {
                val remaining = (duration - position).coerceAtLeast(0L)
                if (remaining < fadeMs) {
                    gain = kotlin.math.min(gain, remaining.toFloat() / fadeMs)
                }
            }
        }
        if (kotlin.math.abs(p.volume - gain * duckGain) > 0.005f) p.volume = gain * duckGain
    }

    /**
     * Runs a change of track (switch, skip, or stop) with a short fade out first and a fade in after,
     * so the change doesn't click. If nothing is playing, the change happens straight away.
     */
    private fun smoothChange(change: () -> Unit) {
        val p = player ?: return
        transitionJob?.cancel()
        if (!p.isPlaying) {
            duckGain = 1f
            change()
            return
        }
        transitionJob = settingsScope.launch {
            run {
                // Fade out over the chosen fade length (or a short 0.3 s if fades are off)
                val outMs = if (fadeMs > 0L) fadeMs else 300L
                rampDuck(duckGain, 0f, outMs)
                change()
                if (fadeMs > 0L) {
                    // The new track fades in from its start (see applyFade), so don't fade it twice
                    duckGain = 1f
                } else {
                    duckGain = 0f
                    rampDuck(0f, 1f, 300L)
                }
            }
        }
    }

    /** Fades out, then pauses. */
    private fun smoothPause() {
        val p = player ?: return
        transitionJob?.cancel()
        if (!p.isPlaying) {
            duckGain = 1f
            p.pause()
            return
        }
        transitionJob = settingsScope.launch {
            rampDuck(duckGain, 0f, if (fadeMs > 0L) fadeMs else 300L)
            p.pause()
            duckGain = 1f
        }
    }

    /** Starts playing, then fades in. */
    private fun smoothPlay() {
        val p = player ?: return
        transitionJob?.cancel()
        if (p.isPlaying) {
            // A pause fade may have been cancelled part way: bring the sound back up
            val from = duckGain
            transitionJob = settingsScope.launch {
                rampDuck(from, 1f, if (fadeMs > 0L) fadeMs else 300L)
            }
            return
        }
        duckGain = 0f
        p.play()
        transitionJob = settingsScope.launch {
            rampDuck(0f, 1f, if (fadeMs > 0L) fadeMs else 300L)
        }
    }

    private suspend fun rampDuck(from: Float, to: Float, ms: Long) {
        val steps = (ms / 10L).toInt().coerceAtLeast(1)
        for (i in 1..steps) {
            duckGain = from + (to - from) * i / steps
            delay(ms / steps)
        }
        duckGain = to
    }

    private suspend fun fadeLoop() {
        while (true) {
            applyFade()
            delay(15L)
        }
    }

    /** Vocal boost amount, 0..100 (up to +4 dB around 2.5 kHz). */
    fun applyVocalBoost(percent: Int) {
        equalizerProcessor.effects.setVocalBoost(percent)
    }

    /** Master switch for the equalizer. The band settings are kept when it is off. */
    fun setEqualizerEnabled(enabled: Boolean) {
        equalizerProcessor.equalizer.enabled = enabled
    }

    /** Applies 10 band gains, for example a saved custom preset. */
    fun applyCustomGains(gains: FloatArray) {
        equalizerProcessor.equalizer.setAllGains(gains)
    }

    // ---- Playback Methods ----

    fun playSong(song: Song) = smoothChange { playSongNow(song) }

    private fun playSongNow(song: Song) {
        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist.ifEmpty { "Unknown Artist" })
            .setAlbumTitle(song.album)
            .setArtworkUri(
                if (song.albumArtUri.isNotEmpty()) android.net.Uri.parse(song.albumArtUri) else null
            )
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(song.data)
            .setMediaMetadata(mediaMetadata)
            .setMediaId(song.id.toString())
            .build()

        player?.setMediaItem(mediaItem, true)
        player?.prepare()
        player?.play()
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0) = smoothChange { playQueueNow(songs, startIndex) }

    private fun playQueueNow(songs: List<Song>, startIndex: Int) {
        val mediaItems = songs.map { song ->
            MediaItem.Builder()
                .setUri(song.data)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist.ifEmpty { "Unknown Artist" })
                        .setAlbumTitle(song.album)
                        .setArtworkUri(
                            if (song.albumArtUri.isNotEmpty()) android.net.Uri.parse(song.albumArtUri) else null
                        )
                        .build()
                )
                .setMediaId(song.id.toString())
                .build()
        }

        player?.setMediaItems(mediaItems, startIndex, 0)
        player?.prepare()
        player?.play()
    }

    // ---- Saved queue (kept in the database, so it survives the app closing) ----

    private val queueMutex = Mutex()

    /** False until the saved queue has been read back, so an empty player at startup can't wipe it. */
    private var queueRestored = false

    /** Length of the fade in and out at the start and end of each song, in ms. 0 = off. */
    @Volatile private var fadeMs = 0L

    /** Extra volume multiplier used for smooth track changes (0 = silent, 1 = full). */
    @Volatile private var duckGain = 1f
    private var transitionJob: Job? = null
    private val fadeOutMs = 120L
    private val fadeInMs = 150L

    private fun buildMediaItem(song: Song): MediaItem = MediaItem.Builder()
        .setUri(song.data)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist.ifEmpty { "Unknown Artist" })
                .setAlbumTitle(song.album)
                .setArtworkUri(
                    if (song.albumArtUri.isNotEmpty()) android.net.Uri.parse(song.albumArtUri) else null
                )
                .build()
        )
        .setMediaId(song.id.toString())
        .build()

    /** Counts a play and stamps the time, so Recently Played and Most Played stay up to date. */
    private fun recordPlay(mediaItem: MediaItem) {
        val id = mediaItem.mediaId.toLongOrNull() ?: return
        val dao = (application as MusicApplication).database.songDao()
        settingsScope.launch(Dispatchers.IO) {
            dao.incrementPlayCount(id, System.currentTimeMillis())
        }
    }

    /** Writes the current queue and playback position to the database. */
    private fun saveQueue() {
        if (!queueRestored) return
        val p = player ?: return
        val ids = queueMediaIds()
        val index = p.currentMediaItemIndex.coerceAtLeast(0)
        val position = p.currentPosition.coerceAtLeast(0L)
        val dao = (application as MusicApplication).database.queueDao()
        settingsScope.launch(Dispatchers.IO) {
            queueMutex.withLock {
                dao.clearQueueItems()
                if (ids.isNotEmpty()) {
                    dao.insertQueueItems(ids.mapIndexed { i, id -> QueueItem(i, id) })
                }
                dao.saveQueueState(QueueState(1L, index, position))
            }
        }
    }

    /** Reads the saved queue back into the player, paused, so it is ready to resume. */
    private suspend fun restoreQueue() {
        val app = application as MusicApplication
        val dao = app.database.queueDao()
        val (ids, state) = withContext(Dispatchers.IO) {
            dao.getQueueSongIds() to dao.getQueueState()
        }
        val p = player
        if (ids.isEmpty() || p == null || p.mediaItemCount > 0) {
            queueRestored = true
            return
        }

        val songs = withContext(Dispatchers.IO) {
            app.database.songDao().getAllSongsSync().associateBy { it.id }
        }
        // Skip songs deleted from the library, and keep the saved index on the same song
        val found = ids.mapNotNull { songs[it] }
        if (found.isNotEmpty()) {
            val savedIndex = (state?.currentIndex ?: 0).coerceIn(0, ids.lastIndex)
            val newIndex = ids.take(savedIndex).count { songs.containsKey(it) }
                .coerceIn(0, found.lastIndex)
            p.setMediaItems(found.map { buildMediaItem(it) }, newIndex, state?.positionMs ?: 0L)
            p.prepare() // ready to resume, but paused
        }
        queueRestored = true
    }

    /** Inserts [song] right after the current track. If nothing is queued yet, starts it now. */
    fun insertAfterCurrent(song: Song) {
        val p = player ?: return
        if (p.mediaItemCount == 0) {
            playSong(song)
            return
        }
        val mediaItem = MediaItem.Builder()
            .setUri(song.data)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist.ifEmpty { "Unknown Artist" })
                    .setAlbumTitle(song.album)
                    .build()
            )
            .setMediaId(song.id.toString())
            .build()
        val index = (p.currentMediaItemIndex + 1).coerceAtMost(p.mediaItemCount)
        p.addMediaItem(index, mediaItem)
    }

    fun playNext() = smoothChange { player?.seekToNext() }

    fun seekToMs(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, player?.duration ?: 0L)
        player?.seekTo(clamped)
    }

    fun playPrevious() = smoothChange { player?.seekToPrevious() }

    fun togglePlayPause() {
        if (player?.isPlaying == true) smoothPause() else smoothPlay()
    }

    fun setVolume(volume: Float) { player?.volume = volume }
    fun setShuffleEnabled(enabled: Boolean) { player?.shuffleModeEnabled = enabled }

    fun setRepeatMode(mode: Int) {
        player?.repeatMode = when (mode) {
            0 -> Player.REPEAT_MODE_OFF
            1 -> Player.REPEAT_MODE_ONE
            2 -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun stopPlayback() = smoothChange {
        player?.stop()
        player?.clearMediaItems()
    }

    fun applyEqualizerPreset(presetName: String) {
        equalizerProcessor.equalizer.loadPreset(presetName)
    }

    fun setBandGain(bandIndex: Int, gainDb: Float) {
        equalizerProcessor.equalizer.setBandGain(bandIndex, gainDb)
    }

    fun getEqualizerGains(): FloatArray = equalizerProcessor.equalizer.getGainsCopy()

    /** The media IDs (song IDs) of everything in the queue, in play order. */
    fun queueMediaIds(): List<Long> {
        val p = player ?: return emptyList()
        return (0 until p.mediaItemCount).mapNotNull { p.getMediaItemAt(it).mediaId.toLongOrNull() }
    }

    /** Whether shuffle is on, as the player reports it. */
    fun isShuffleOn(): Boolean = player?.shuffleModeEnabled == true

    /** Current repeat mode: 0 = off, 1 = one, 2 = all. */
    fun currentRepeatMode(): Int = player?.repeatMode ?: 0

    /** Starts playing the queue item at [index]. */
    fun playQueueItem(index: Int) {
        smoothChange {
            val p = player ?: return@smoothChange
            if (index !in 0 until p.mediaItemCount) return@smoothChange
            p.seekTo(index, 0L)
            p.play()
        }
    }

    fun getCurrentSongTitle(): String {
        return player?.currentMediaItem?.mediaMetadata?.title?.toString() ?: ""
    }

    fun getCurrentArtist(): String {
        return player?.currentMediaItem?.mediaMetadata?.artist?.toString() ?: ""
    }

    fun getCurrentAlbum(): String {
        return player?.currentMediaItem?.mediaMetadata?.albumTitle?.toString() ?: ""
    }

    fun isCurrentlyPlaying(): Boolean = player?.isPlaying == true
    fun getCurrentPositionMs(): Long = player?.currentPosition ?: 0L
    fun getDurationMs(): Long = player?.duration ?: 0L
    val currentSongId: Long?
        get() = player?.currentMediaItem?.mediaId?.toLongOrNull()

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    private fun handleAction(intent: Intent) {
        when (intent.action) {
            ACTION_PLAY_PAUSE -> togglePlayPause()
            ACTION_NEXT       -> playNext()
            ACTION_PREVIOUS   -> playPrevious()
            ACTION_STOP       -> stopPlayback()
        }
    }

    override fun onStartCommand(intent: android.content.Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "com.dplayer.action.PLAY_SONG" -> {
                val songUri = intent.getStringExtra("song_data") ?: ""
                if (songUri.isNotEmpty()) {
                    playSongByUri(songUri)
                } else {
                    startForegroundService()
                }
            }
            "com.dplayer.action.PLAY_QUEUE" -> {
                val songUris = intent.getStringArrayExtra("song_uris") ?: emptyArray()
                if (songUris.isNotEmpty()) {
                    playQueueByUris(songUris.toList(), 0)
                } else {
                    startForegroundService()
                }
            }
            ACTION_PLAY_PAUSE -> togglePlayPause()
            ACTION_NEXT -> playNext()
            ACTION_PREVIOUS -> playPrevious()
            ACTION_STOP -> stopPlayback()
            ACTION_PAUSE -> smoothPause()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun playSongByUri(songUri: String) {
        val mediaMetadata = MediaMetadata.Builder()
            .setTitle("Now Playing")
            .setArtist("D-Player")
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(songUri)
            .setMediaMetadata(mediaMetadata)
            .build()

        player?.setMediaItem(mediaItem, true)
        player?.prepare()
        player?.play()
        startForegroundService()
    }

    private fun playQueueByUris(uris: List<String>, startIndex: Int = 0) {
        val mediaItems = uris.map { uri ->
            MediaItem.Builder()
                .setUri(uri)
                .build()
        }

        player?.setMediaItems(mediaItems, startIndex.coerceAtMost(uris.size - 1), 0)
        player?.prepare()
        player?.play()
        startForegroundService()
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaSession?.release()
        player?.release()
        notificationJob?.cancel()
        settingsScope.cancel()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    inner class LocalBinder : android.os.Binder() {
        fun getService(): MusicService = this@MusicService
    }

    private val localBinder = LocalBinder()

    override fun onBind(intent: Intent?): IBinder? {
        // Media3 clients bind with the MediaSessionService action; the app's own screens bind without one
        return if (intent?.action == MediaSessionService.SERVICE_INTERFACE) super.onBind(intent) else localBinder
    }
}
