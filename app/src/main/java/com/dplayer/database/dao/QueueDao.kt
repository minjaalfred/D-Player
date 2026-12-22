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
package com.dplayer.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dplayer.database.entities.QueueItem
import com.dplayer.database.entities.QueueState

@Dao
interface QueueDao {

    /** Song IDs of the saved queue, in play order. */
    @Query("SELECT songId FROM queue_items ORDER BY position ASC")
    suspend fun getQueueSongIds(): List<Long>

    @Query("DELETE FROM queue_items")
    suspend fun clearQueueItems()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueItems(items: List<QueueItem>)

    @Query("SELECT * FROM queue_state WHERE id = 1")
    suspend fun getQueueState(): QueueState?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveQueueState(state: QueueState)
}
