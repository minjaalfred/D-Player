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
package com.dplayer.scanner

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for MusicScanner format inference logic.
 * Tests the MIME-type-to-format mapping and extension checks (pure functions, no Context needed).
 */
class MusicScannerFormatTest {

    @Test
    fun `mimeTypeToFormat returns MP3 for audio mpeg`() {
        assertEquals("MP3", MusicScanner.mimeTypeToFormat("audio/mpeg", "song.mp3"))
    }

    @Test
    fun `mimeTypeToFormat returns AAC for audio mp4`() {
        assertEquals("AAC", MusicScanner.mimeTypeToFormat("audio/mp4", "song.m4a"))
    }

    @Test
    fun `mimeTypeToFormat returns AAC for audio aac`() {
        assertEquals("AAC", MusicScanner.mimeTypeToFormat("audio/aac", "song.aac"))
    }

    @Test
    fun `mimeTypeToFormat returns OGG for audio ogg`() {
        assertEquals("OGG", MusicScanner.mimeTypeToFormat("audio/ogg", "song.ogg"))
    }

    @Test
    fun `mimeTypeToFormat returns FLAC for audio flac`() {
        assertEquals("FLAC", MusicScanner.mimeTypeToFormat("audio/flac", "song.flac"))
    }

    @Test
    fun `mimeTypeToFormat returns WAV for audio wav`() {
        assertEquals("WAV", MusicScanner.mimeTypeToFormat("audio/wav", "song.wav"))
    }

    @Test
    fun `format falls back to file extension when MIME type is null`() {
        assertEquals("MP3", MusicScanner.mimeTypeToFormat(null, "/path/to/song.mp3"))
        assertEquals("FLAC", MusicScanner.mimeTypeToFormat(null, "/path/to/song.flac"))
        assertEquals("OGG", MusicScanner.mimeTypeToFormat(null, "/path/to/song.ogg"))
        assertEquals("AAC", MusicScanner.mimeTypeToFormat(null, "/path/to/song.aac"))
        assertEquals("WAV", MusicScanner.mimeTypeToFormat(null, "/path/to/song.wav"))
    }

    @Test
    fun `format returns UNKNOWN for unrecognized extension`() {
        assertEquals("UNKNOWN", MusicScanner.mimeTypeToFormat(null, "/path/to/song.xyz"))
    }

    @Test
    fun `isAudioExtension correctly identifies audio files`() {
        assertTrue(MusicScanner.isAudioExtension(java.io.File("/music/test.mp3")))
        assertTrue(MusicScanner.isAudioExtension(java.io.File("/music/test.flac")))
        assertFalse(MusicScanner.isAudioExtension(java.io.File("/images/photo.jpg")))
        assertFalse(MusicScanner.isAudioExtension(java.io.File("/docs/manual.pdf")))
    }

    @Test
    fun `isAudioExtension handles case insensitivity`() {
        assertTrue(MusicScanner.isAudioExtension(java.io.File("/music/test.MP3")))
        assertTrue(MusicScanner.isAudioExtension(java.io.File("/music/test.FlaC")))
    }
}
