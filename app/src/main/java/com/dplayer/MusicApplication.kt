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
package com.dplayer

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.ComponentName
import android.os.Build
import androidx.room.Room
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.dplayer.database.MusicDatabase
import com.dplayer.service.MusicService
import com.dplayer.util.AppPreferences
import kotlinx.coroutines.*

class MusicApplication : Application() {
    
    companion object {
        const val NOTIFICATION_CHANNEL_ID = "dplayer_music_channel"
        const val NOTIFICATION_CHANNEL_NAME = "D-Player Music"
    }
    
    @get:JvmName("getDatabaseInstance")
    lateinit var database: MusicDatabase
        private set
    
    lateinit var preferences: AppPreferences
        private set

    /**
     * A media controller connected to MusicService for the life of the app. While a controller is
     * connected, the service stays alive with the screen off or the activity closed, so the queue
     * and playback are kept. Without it, the service stops as soon as playback pauses or the UI unbinds.
     */
    private var serviceController: Any? = null
    
    override fun onCreate() {
        super.onCreate()
        
        // Initialize database
        database = Room.databaseBuilder(
            applicationContext,
            MusicDatabase::class.java,
            "music_database"
        )
        .addMigrations(MusicDatabase.MIGRATION_1_2, MusicDatabase.MIGRATION_2_3)
        .fallbackToDestructiveMigrationOnDowngrade()  // In dev: wipe and recreate on downgrade
        .build()
        
        // Initialize preferences
        preferences = AppPreferences(this)

        // Auto-start DLNA server if previously enabled
        CoroutineScope(Dispatchers.IO).launch {
            if (preferences.isDlnaEnabled()) {
                android.content.Intent(applicationContext, com.dplayer.service.DlnaServerService::class.java).apply {
                    action = "com.dplayer.action.START_DLNA"
                }.also { androidx.core.content.ContextCompat.startForegroundService(applicationContext, it) }
            }
        }

        // Initialize and recover sleep timer state (may be active from previous session)
        com.dplayer.service.SleepTimerService().init(applicationContext)
        
        // Create notification channel
        createNotificationChannel()

        // Connect to the playback service so it stays alive (queue and playback survive screen-off)
        serviceController = MediaController.Builder(
            this,
            SessionToken(this, ComponentName(this, MusicService::class.java)),
        ).buildAsync()
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                NOTIFICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Music playback controls"
                setShowBadge(false)
            }
            
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    fun getDatabase(): MusicDatabase {
        return database
    }
}
