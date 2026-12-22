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
package com.dplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.widget.RemoteViews
import com.dplayer.R
import com.dplayer.service.MusicService

/**
 * PlaylistWidgetProvider — Home screen playlist quick-play widget.
 * Allows the user to play or shuffle a configured playlist directly from the home screen.
 */
class PlaylistWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_PLAY_PLAYLIST  = "com.dplayer.PLAY_PLAYLIST"
        const val ACTION_SHUFFLE_PLAYLIST = "com.dplayer.SHUFFLE_PLAYLIST"
        
        private const val PREFS_NAME = "dplayer_widget_prefs"
        private const val KEY_SELECTED_PLAYLIST_ID = "selected_playlist_id"

        fun getSelectedPlaylistId(context: Context): Long {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_SELECTED_PLAYLIST_ID, 0L)
        }

        /** Update all instances of this widget */
        fun updateWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val playlistId = prefs.getLong(KEY_SELECTED_PLAYLIST_ID, 0L)

            appWidgetIds.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.playlist_widget)

                // Set up click handlers (broadcast intents to onReceive)
                val playIntent = Intent(context, PlaylistWidgetProvider::class.java).apply {
                    action = ACTION_PLAY_PLAYLIST
                    putExtra("playlist_id", playlistId)
                }
                views.setOnClickPendingIntent(R.id.widget_play_playlist, PendingIntent.getBroadcast(
                    context, 0, playIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                ))

                val shuffleIntent = Intent(context, PlaylistWidgetProvider::class.java).apply {
                    action = ACTION_SHUFFLE_PLAYLIST
                    putExtra("playlist_id", playlistId)
                }
                views.setOnClickPendingIntent(R.id.widget_shuffle_playlist, PendingIntent.getBroadcast(
                    context, 1, shuffleIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                ))

                // Update playlist metadata display
                if (playlistId > 0) {
                    try {
                        val appCtx = if (context is android.app.Application) context else context.applicationContext
                        val dbClass = Class.forName("com.dplayer.MusicApplication")
                            .getDeclaredField("database").apply { isAccessible = true }

                        // Get database via application singleton
                        val app = (appCtx as android.app.Application)
                        val dbInstance = app.javaClass.getDeclaredField("database").apply { isAccessible = true }.get(app)
                        if (dbInstance != null) {
                            val playlistDaoMethod = dbInstance.javaClass.getMethod("playlistDao")
                            val playlistDao = playlistDaoMethod.invoke(dbInstance)

                            // Call getPlaylistById(playlistId)
                            val playlistMethod = playlistDao.javaClass.getMethod("getPlaylistById", Long::class.javaPrimitiveType)
                            val playlist = playlistMethod.invoke(playlistDao, playlistId) as? com.dplayer.database.entities.Playlist

                            if (playlist != null) {
                                views.setTextViewText(R.id.widget_playlist_title, playlist.name)
                                views.setTextViewText(R.id.widget_playlist_count, "${playlist.songCount} songs")
                            } else {
                                views.setTextViewText(R.id.widget_playlist_title, "No Playlist Selected")
                                views.setTextViewText(R.id.widget_playlist_count, "Tap to configure")
                            }
                        } else {
                            views.setTextViewText(R.id.widget_playlist_title, "Configure Widget")
                            views.setTextViewText(R.id.widget_playlist_count, "Select a playlist in settings")
                        }
                    } catch (_: Exception) {
                        views.setTextViewText(R.id.widget_playlist_title, "Playlist Widget")
                        views.setTextViewText(R.id.widget_playlist_count, "${playlistId}")
                    }
                } else {
                    views.setTextViewText(R.id.widget_playlist_title, "Configure Widget")
                    views.setTextViewText(R.id.widget_playlist_count, "Tap to select playlist")
                    
                    // If no playlist configured, clicking play opens the configure activity instead
                    val configIntent = Intent(context, com.dplayer.widget.PlaylistConfigureActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    views.setOnClickPendingIntent(R.id.widget_play_playlist, PendingIntent.getActivity(
                        context, 99, configIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    ))
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        android.util.Log.d("PlaylistWidget", "onUpdate called for ${appWidgetIds.size} widgets")
        updateWidget(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        val playlistId = intent.getLongExtra("playlist_id", getSelectedPlaylistId(context))
        
        android.util.Log.d("PlaylistWidget", "onReceive action=${intent.action} playlistId=$playlistId")

        when (intent.action) {
            ACTION_PLAY_PLAYLIST -> {
                if (playlistId <= 0) {
                    // No playlist configured — open configure activity
                    val configIntent = Intent(context, com.dplayer.widget.PlaylistConfigureActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    context.startActivity(configIntent)
                } else {
                    // Build the queue intent to start playback via MusicService
                    try {
                        val appCtx = if (context is android.app.Application) context else context.applicationContext
                        val app = (appCtx as android.app.Application)
                        
                        // Query songs from database for this playlist
                        val dbInstance = app.javaClass.getDeclaredField("database").apply { isAccessible = true }.get(app)
                        val playlistDaoMethod = dbInstance.javaClass.getMethod("playlistDao")
                        val playlistDao = playlistDaoMethod.invoke(dbInstance)

                        val getFullSongsMethod = playlistDao.javaClass.getMethod("getFullSongsInPlaylistSync", Long::class.javaPrimitiveType)
                        val songs = getFullSongsMethod.invoke(playlistDao, playlistId) as List<com.dplayer.database.entities.Song>

                        if (songs.isNotEmpty()) {
                            // Send PLAY_QUEUE intent to MusicService with song URIs
                            context.startForegroundService(Intent(app, MusicService::class.java).apply {
                                action = "com.dplayer.action.PLAY_QUEUE"
                                putExtra("song_uris", songs.map { it.data }.toTypedArray())
                                putExtra("start_index", 0)
                            })
                        } else {
                            android.util.Log.w("PlaylistWidget", "Playlist #$playlistId is empty")
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("PlaylistWidget", "Error playing playlist: ${e.message}")
                        // Fallback: open MainActivity to let user select manually
                        val mainIntent = Intent(context, com.dplayer.ui.MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        context.startActivity(mainIntent)
                    }
                }
            }

            ACTION_SHUFFLE_PLAYLIST -> {
                if (playlistId <= 0) {
                    val configIntent = Intent(context, com.dplayer.widget.PlaylistConfigureActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    context.startActivity(configIntent)
                } else {
                    // Shuffle: play the playlist with shuffle mode enabled first
                    try {
                        val appCtx = if (context is android.app.Application) context else context.applicationContext
                        val app = (appCtx as android.app.Application)

                        val dbInstance = app.javaClass.getDeclaredField("database").apply { isAccessible = true }.get(app)
                        val playlistDaoMethod = dbInstance.javaClass.getMethod("playlistDao")
                        val playlistDao = playlistDaoMethod.invoke(dbInstance)

                        val getFullSongsMethod = playlistDao.javaClass.getMethod("getFullSongsInPlaylistSync", Long::class.javaPrimitiveType)
                        var songs = getFullSongsMethod.invoke(playlistDao, playlistId) as List<com.dplayer.database.entities.Song>

                        // Shuffle the list in memory
                        java.util.Collections.shuffle(songs)

                        if (songs.isNotEmpty()) {
                            context.startForegroundService(Intent(app, MusicService::class.java).apply {
                                action = "com.dplayer.action.PLAY_QUEUE"
                                putExtra("song_uris", songs.map { it.data }.toTypedArray())
                                putExtra("start_index", 0)
                            })
                        } else {
                            android.util.Log.w("PlaylistWidget", "Shuffle: playlist #$playlistId is empty")
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("PlaylistWidget", "Error shuffling playlist: ${e.message}")
                        val mainIntent = Intent(context, com.dplayer.ui.MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        context.startActivity(mainIntent)
                    }
                }
            }
        }

        // Refresh widget display after action
        val manager = AppWidgetManager.getInstance(context)
        if (manager != null) {
            val ids = manager.getAppWidgetIds(ComponentName(context, PlaylistWidgetProvider::class.java))
            updateWidget(context, manager, ids)
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        android.util.Log.d("PlaylistWidget", "Widget first created")
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        android.util.Log.d("PlaylistWidget", "Last widget instance removed")
    }
}
