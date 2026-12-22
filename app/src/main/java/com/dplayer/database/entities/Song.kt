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

import android.os.Parcel
import android.os.Parcelable
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class Song(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumId: Long = 0,
    val duration: Long = 0,
    val data: String = "",
    val dateAdded: Long = 0,
    val dateModified: Long = 0,
    val size: Long = 0,
    val bitrate: Int = 0,
    val sampleRate: Int = 44100,
    val channels: Int = 2,
    val format: String = "",
    val trackNumber: Int = 0,
    val year: Int = 0,
    val genre: String = "",
    val hasLyrics: Boolean = false,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayed: Long = 0,
    val albumArtUri: String = "",
) : Parcelable {
    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeLong(id)
        parcel.writeString(title)
        parcel.writeString(artist)
        parcel.writeString(album)
        parcel.writeLong(albumId)
        parcel.writeLong(duration)
        parcel.writeString(data)
        parcel.writeLong(dateAdded)
        parcel.writeLong(dateModified)
        parcel.writeLong(size)
        parcel.writeInt(bitrate)
        parcel.writeInt(sampleRate)
        parcel.writeInt(channels)
        parcel.writeString(format)
        parcel.writeInt(trackNumber)
        parcel.writeInt(year)
        parcel.writeString(genre)
        parcel.writeByte(if (hasLyrics) 1 else 0)
        parcel.writeByte(if (isFavorite) 1 else 0)
        parcel.writeInt(playCount)
        parcel.writeLong(lastPlayed)
        parcel.writeString(albumArtUri)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<Song> {
        override fun createFromParcel(parcel: Parcel): Song = Song(
            id = parcel.readLong(),
            title = parcel.readString() ?: "",
            artist = parcel.readString() ?: "",
            album = parcel.readString() ?: "",
            albumId = parcel.readLong(),
            duration = parcel.readLong(),
            data = parcel.readString() ?: "",
            dateAdded = parcel.readLong(),
            dateModified = parcel.readLong(),
            size = parcel.readLong(),
            bitrate = parcel.readInt(),
            sampleRate = parcel.readInt(),
            channels = parcel.readInt(),
            format = parcel.readString() ?: "",
            trackNumber = parcel.readInt(),
            year = parcel.readInt(),
            genre = parcel.readString() ?: "",
            hasLyrics = parcel.readByte() != 0.toByte(),
            isFavorite = parcel.readByte() != 0.toByte(),
            playCount = parcel.readInt(),
            lastPlayed = parcel.readLong(),
            albumArtUri = parcel.readString() ?: "",
        )

        override fun newArray(size: Int): Array<Song?> = arrayOfNulls(size)
    }
}
