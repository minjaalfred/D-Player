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
package com.dplayer.util

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * Unit tests for AppPreferences.
 * Uses a real DataStore backed by a temporary file, so the tests run on the JVM
 * without an Android Context.
 */
class AppPreferencesTest {

    private lateinit var file: File
    private lateinit var prefs: AppPreferences

    @Before
    fun setup() {
        file = File.createTempFile("test_prefs", ".preferences_pb").also { it.delete() }
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { file })
        prefs = AppPreferences(dataStore)
    }

    @After
    fun tearDown() {
        file.delete()
    }

    @Test
    fun `theme mode defaults to SYSTEM`() = runTest {
        assertEquals("SYSTEM", prefs.getThemeMode())
    }

    @Test
    fun `theme mode saves and loads correctly`() = runTest {
        prefs.setThemeMode("DARK")
        assertEquals("DARK", prefs.getThemeMode())

        prefs.setThemeMode("LIGHT")
        assertEquals("LIGHT", prefs.getThemeMode())
    }

    @Test
    fun `equalizer defaults to disabled with flat preset`() = runTest {
        assertFalse(prefs.isEqualizerEnabled())
        assertEquals("flat", prefs.getEqualizerPreset())
    }

    @Test
    fun `equalizer saves and loads enabled state`() = runTest {
        prefs.setEqualizerEnabled(true)
        assertTrue(prefs.isEqualizerEnabled())

        prefs.setEqualizerEnabled(false)
        assertFalse(prefs.isEqualizerEnabled())
    }

    @Test
    fun `equalizer preset saves custom gains string`() = runTest {
        val customGains = "custom:6.0,3.0,-2.0,-1.0,0.0,4.0,5.0"
        prefs.setEqualizerPreset(customGains)
        assertEquals(customGains, prefs.getEqualizerPreset())

        prefs.setEqualizerPreset("rock")
        assertEquals("rock", prefs.getEqualizerPreset())
    }

    @Test
    fun `gapless playback defaults to enabled`() = runTest {
        assertTrue(prefs.isGaplessPlayback())

        prefs.setGaplessPlayback(false)
        assertFalse(prefs.isGaplessPlayback())
    }

    @Test
    fun `crossfade duration defaults to 0 and saves correctly`() = runTest {
        assertEquals(0, prefs.getCrossFadeDuration())

        prefs.setCrossFadeDuration(5)
        assertEquals(5, prefs.getCrossFadeDuration())
    }

    @Test
    fun `crossfade duration is coerced to valid range`() = runTest {
        prefs.setCrossFadeDuration(-1)
        assertEquals(0, prefs.getCrossFadeDuration())

        prefs.setCrossFadeDuration(30)
        assertEquals(12, prefs.getCrossFadeDuration())
    }

    @Test
    fun `hi-res audio defaults to disabled`() = runTest {
        assertFalse(prefs.isHiResAudio())

        prefs.setHiResAudio(true)
        assertTrue(prefs.isHiResAudio())
    }

    @Test
    fun `volume level defaults to 100 and saves correctly`() = runTest {
        assertEquals(100, prefs.getVolumeLevel())

        prefs.setVolumeLevel(50)
        assertEquals(50, prefs.getVolumeLevel())
    }

    @Test
    fun `volume level is coerced to valid range`() = runTest {
        prefs.setVolumeLevel(-10)
        assertEquals(0, prefs.getVolumeLevel())

        prefs.setVolumeLevel(200)
        assertEquals(100, prefs.getVolumeLevel())
    }

    @Test
    fun `shuffle defaults to disabled`() = runTest {
        assertFalse(prefs.isShuffleEnabled())

        prefs.setShuffleEnabled(true)
        assertTrue(prefs.isShuffleEnabled())
    }

    @Test
    fun `repeat mode defaults to 0 (Off)`() = runTest {
        assertEquals(0, prefs.getRepeatMode())

        prefs.setRepeatMode(1)
        assertEquals(1, prefs.getRepeatMode())

        prefs.setRepeatMode(2)
        assertEquals(2, prefs.getRepeatMode())
    }

    @Test
    fun `sleep timer defaults to 0 and saves correctly`() = runTest {
        assertEquals(0, prefs.getSleepTimerMinutes())

        prefs.setSleepTimerMinutes(30)
        assertEquals(30, prefs.getSleepTimerMinutes())

        prefs.setSleepTimerMinutes(-5)
        assertEquals(0, prefs.getSleepTimerMinutes())
    }

    @Test
    fun `full version defaults to false`() = runTest {
        assertFalse(prefs.isFullVersion())

        prefs.setFullVersion(true)
        assertTrue(prefs.isFullVersion())
    }

    @Test
    fun `last scan time defaults to 0`() = runTest {
        assertEquals(0L, prefs.getLastScanTime())

        val now = System.currentTimeMillis()
        prefs.setLastScanTime(now)
        assertEquals(now, prefs.getLastScanTime())
    }

    @Test
    fun `DLNA enabled defaults to false`() = runTest {
        assertFalse(prefs.isDlnaEnabled())

        prefs.setDlnaEnabled(true)
        assertTrue(prefs.isDlnaEnabled())

        prefs.setDlnaEnabled(false)
        assertFalse(prefs.isDlnaEnabled())
    }

    @Test
    fun `all preferences survive independent saves`() = runTest {
        prefs.setThemeMode("DARK")
        prefs.setEqualizerEnabled(true)
        prefs.setEqualizerPreset("jazz")
        prefs.setGaplessPlayback(false)
        prefs.setCrossFadeDuration(3)
        prefs.setHiResAudio(true)
        prefs.setVolumeLevel(75)
        prefs.setShuffleEnabled(true)
        prefs.setRepeatMode(2)
        prefs.setFullVersion(true)
        prefs.setDlnaEnabled(true)

        assertEquals("DARK", prefs.getThemeMode())
        assertTrue(prefs.isEqualizerEnabled())
        assertEquals("jazz", prefs.getEqualizerPreset())
        assertFalse(prefs.isGaplessPlayback())
        assertEquals(3, prefs.getCrossFadeDuration())
        assertTrue(prefs.isHiResAudio())
        assertEquals(75, prefs.getVolumeLevel())
        assertTrue(prefs.isShuffleEnabled())
        assertEquals(2, prefs.getRepeatMode())
        assertTrue(prefs.isFullVersion())
        assertTrue(prefs.isDlnaEnabled())
    }
}
