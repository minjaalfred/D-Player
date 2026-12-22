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
package com.dplayer.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One song in the play queue. [position] is its place in the queue, starting at 0. */
@Entity(tableName = "queue_items")
data class QueueItem(
    @PrimaryKey val position: Int,
    val songId: Long,
)

/** Where playback was: the current queue index and the position inside that song. Always one row, id 1. */
@Entity(tableName = "queue_state")
data class QueueState(
    @PrimaryKey val id: Long = 1L,
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
)
