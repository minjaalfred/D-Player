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
package com.dplayer.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dplayer.database.dao.PlaylistDao
import com.dplayer.database.dao.QueueDao
import com.dplayer.database.dao.SongDao
import com.dplayer.database.entities.Playlist
import com.dplayer.database.entities.PlaylistSong
import com.dplayer.database.entities.QueueItem
import com.dplayer.database.entities.QueueState
import com.dplayer.database.entities.Song

@Database(
    entities = [Song::class, Playlist::class, PlaylistSong::class, QueueItem::class, QueueState::class],
    version = 3,
    exportSchema = true
)
abstract class MusicDatabase : RoomDatabase() {

    companion object {
        // Migration from v1 to v2: adds album_art_uri column
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE songs ADD COLUMN album_art_uri TEXT NOT NULL DEFAULT ''")
            }
        }

        // Migration from v2 to v3: adds the saved play queue and its playback state
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `queue_items` (" +
                        "`position` INTEGER NOT NULL, " +
                        "`songId` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`position`))"
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `queue_state` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`currentIndex` INTEGER NOT NULL, " +
                        "`positionMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }
    }

    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun queueDao(): QueueDao
}
