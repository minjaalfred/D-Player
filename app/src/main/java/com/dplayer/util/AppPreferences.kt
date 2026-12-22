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

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dplayer_prefs")

class AppPreferences(private val dataStore: DataStore<Preferences>) {

    /** App constructor: uses the app's "dplayer_prefs" DataStore. */
    constructor(context: Context) : this(context.dataStore)

    companion object {
        // Theme & Display
        val THEME_MODE = stringPreferencesKey("theme_mode")

        // Equalizer: stores preset name OR custom gains string
        val EQUALIZER_ENABLED = booleanPreferencesKey("equalizer_enabled")
        val EQUALIZER_PRESET = stringPreferencesKey("equalizer_preset")  // "flat", "rock", or "custom:6.0,3.0,..."

        // Playback settings
        val CROSSFADE_DURATION = intPreferencesKey("crossfade_duration")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val HI_RES_AUDIO = booleanPreferencesKey("hi_res_audio")
        val VOLUME_LEVEL = intPreferencesKey("volume_level")

        // Player behavior
        val SLEEP_TIMER_MINUTES = intPreferencesKey("sleep_timer_minutes")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = intPreferencesKey("repeat_mode")

        // DLNA / UPnP Server
        val DLNA_ENABLED = booleanPreferencesKey("dlna_enabled")

        // Library scanning
        val LAST_SCAN_TIME = longPreferencesKey("last_scan_time")

        // Trial / Licensing
        val TRIAL_START_DATE = longPreferencesKey("trial_start_date")
        val IS_FULL_VERSION = booleanPreferencesKey("is_full_version")

        // Library folders the user selected in Settings (empty = all folders)
        val FOLDER_ROOTS = stringSetPreferencesKey("folder_roots")

        // Sound effects (0 = Off, 1 = Light, 2 = Medium, 3 = Strong)
        val SFX_WIDTH_MODE = intPreferencesKey("sfx_width_mode")
        val SFX_BASS_MODE = intPreferencesKey("sfx_bass_mode")
        val SFX_TREBLE_MODE = intPreferencesKey("sfx_treble_mode")

        // User-saved equalizer presets, stored as JSON: {"name": "g1,g2,..."}
        val EQ_SAVED_PRESETS = stringPreferencesKey("eq_saved_presets")

        // Equalizer master switch and effect controls
        val EQ_MASTER_ENABLED = booleanPreferencesKey("eq_master_enabled")
        val SFX_WIDTH_PCT = intPreferencesKey("sfx_width_pct")
        val SFX_BASS_PCT = intPreferencesKey("sfx_bass_pct")
        val SFX_REVERB = intPreferencesKey("sfx_reverb")
        val LIMITER_ENABLED = booleanPreferencesKey("limiter_enabled")
        val SFX_VOCAL_PCT = intPreferencesKey("sfx_vocal_pct")

        // Fade in and out length in seconds (0 = off)
        val FADE_SECONDS = intPreferencesKey("fade_seconds")
    }

    /** Reads one value from DataStore, falling back to [default] when it is not set. */
    private suspend fun <T> read(key: Preferences.Key<T>, default: T): T =
        dataStore.data.first()[key] ?: default

    // ---- Theme ----

    /** Live theme mode ("SYSTEM", "DARK" or "LIGHT"). The UI collects this so it updates immediately. */
    val themeModeFlow: Flow<String> = dataStore.data.map { it[THEME_MODE] ?: "SYSTEM" }

    suspend fun getThemeMode(): String = read(THEME_MODE, "SYSTEM")

    suspend fun setThemeMode(mode: String) {
        dataStore.edit { prefs -> prefs[THEME_MODE] = mode }
    }

    // ---- Equalizer ----

    suspend fun isEqualizerEnabled(): Boolean = read(EQUALIZER_ENABLED, false)

    suspend fun setEqualizerEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[EQUALIZER_ENABLED] = enabled }
    }

    /** Get the equalizer preset name or custom gains string. */
    suspend fun getEqualizerPreset(): String = read(EQUALIZER_PRESET, "flat")

    /** Set either a named preset ("rock") or custom gains ("custom:6.0,3.0,..."). */
    suspend fun setEqualizerPreset(presetOrGains: String) {
        dataStore.edit { prefs -> prefs[EQUALIZER_PRESET] = presetOrGains }
    }

    // ---- Playback ----

    suspend fun isGaplessPlayback(): Boolean = read(GAPLESS_PLAYBACK, true)

    suspend fun setGaplessPlayback(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun getCrossFadeDuration(): Int = read(CROSSFADE_DURATION, 0)

    suspend fun setCrossFadeDuration(seconds: Int) {
        dataStore.edit { prefs -> prefs[CROSSFADE_DURATION] = seconds.coerceIn(0, 12) }
    }

    suspend fun isHiResAudio(): Boolean = read(HI_RES_AUDIO, false)

    suspend fun setHiResAudio(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[HI_RES_AUDIO] = enabled }
    }

    suspend fun getVolumeLevel(): Int = read(VOLUME_LEVEL, 100)

    suspend fun setVolumeLevel(level: Int) {
        dataStore.edit { prefs -> prefs[VOLUME_LEVEL] = level.coerceIn(0, 100) }
    }

    // ---- Player behavior ----

    suspend fun isShuffleEnabled(): Boolean = read(SHUFFLE_ENABLED, false)

    suspend fun setShuffleEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[SHUFFLE_ENABLED] = enabled }
    }

    suspend fun getRepeatMode(): Int = read(REPEAT_MODE, 0)

    suspend fun setRepeatMode(mode: Int) {
        dataStore.edit { prefs -> prefs[REPEAT_MODE] = mode }
    }

    /** Sleep timer length in minutes chosen in Settings (0 = not set). */
    suspend fun getSleepTimerMinutes(): Int = read(SLEEP_TIMER_MINUTES, 0)

    suspend fun setSleepTimerMinutes(minutes: Int) {
        dataStore.edit { prefs -> prefs[SLEEP_TIMER_MINUTES] = minutes.coerceAtLeast(0) }
    }

    suspend fun isFullVersion(): Boolean = read(IS_FULL_VERSION, false)

    suspend fun setFullVersion(isFull: Boolean) {
        dataStore.edit { prefs -> prefs[IS_FULL_VERSION] = isFull }
    }

    // ---- Library ----

    suspend fun getLastScanTime(): Long = read(LAST_SCAN_TIME, 0L)

    suspend fun setLastScanTime(time: Long) {
        dataStore.edit { prefs -> prefs[LAST_SCAN_TIME] = time }
    }

    // ---- Trial ----

    suspend fun getTrialStartDate(): Long = read(TRIAL_START_DATE, System.currentTimeMillis())

    suspend fun setTrialStartDate(date: Long) {
        dataStore.edit { prefs -> prefs[TRIAL_START_DATE] = date }
    }

    // ---- Sound effects ----

    suspend fun getSfxWidthMode(): Int = read(SFX_WIDTH_MODE, 0)

    suspend fun setSfxWidthMode(mode: Int) {
        dataStore.edit { prefs -> prefs[SFX_WIDTH_MODE] = mode.coerceIn(0, 3) }
    }

    suspend fun getSfxBassMode(): Int = read(SFX_BASS_MODE, 0)

    suspend fun setSfxBassMode(mode: Int) {
        dataStore.edit { prefs -> prefs[SFX_BASS_MODE] = mode.coerceIn(0, 3) }
    }

    suspend fun getSfxTrebleMode(): Int = read(SFX_TREBLE_MODE, 0)

    suspend fun setSfxTrebleMode(mode: Int) {
        dataStore.edit { prefs -> prefs[SFX_TREBLE_MODE] = mode.coerceIn(0, 3) }
    }

    // ---- Equalizer controls ----

    suspend fun isEqMasterEnabled(): Boolean = read(EQ_MASTER_ENABLED, true)

    suspend fun setEqMasterEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[EQ_MASTER_ENABLED] = enabled }
    }

    suspend fun getSfxWidthPercent(): Int = read(SFX_WIDTH_PCT, 0)

    suspend fun setSfxWidthPercent(percent: Int) {
        dataStore.edit { prefs -> prefs[SFX_WIDTH_PCT] = percent.coerceIn(0, 100) }
    }

    suspend fun getSfxBassPercent(): Int = read(SFX_BASS_PCT, 0)

    suspend fun setSfxBassPercent(percent: Int) {
        dataStore.edit { prefs -> prefs[SFX_BASS_PCT] = percent.coerceIn(0, 100) }
    }

    suspend fun getSfxReverb(): Int = read(SFX_REVERB, 0)

    suspend fun setSfxReverb(preset: Int) {
        dataStore.edit { prefs -> prefs[SFX_REVERB] = preset.coerceIn(0, 3) }
    }

    suspend fun isLimiterEnabled(): Boolean = read(LIMITER_ENABLED, false)

    suspend fun setLimiterEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[LIMITER_ENABLED] = enabled }
    }

    suspend fun getSfxVocalPercent(): Int = read(SFX_VOCAL_PCT, 0)

    suspend fun setSfxVocalPercent(percent: Int) {
        dataStore.edit { prefs -> prefs[SFX_VOCAL_PCT] = percent.coerceIn(0, 100) }
    }

    // ---- Fade in and out ----

    /** Fade length in seconds at the start and end of each song. 0 = off. */
    val fadeSecondsFlow: Flow<Int> = dataStore.data.map { it[FADE_SECONDS] ?: 0 }

    suspend fun getFadeSeconds(): Int = read(FADE_SECONDS, 0)

    suspend fun setFadeSeconds(seconds: Int) {
        dataStore.edit { prefs -> prefs[FADE_SECONDS] = seconds.coerceIn(0, 10) }
    }

    // ---- Saved equalizer presets ----

    suspend fun getEqSavedPresets(): String = read(EQ_SAVED_PRESETS, "{}")

    suspend fun setEqSavedPresets(json: String) {
        dataStore.edit { prefs -> prefs[EQ_SAVED_PRESETS] = json }
    }

    // ---- Library folders ----

    /** The folders chosen in Settings. Empty means all folders. */
    val folderRootsFlow: Flow<Set<String>> = dataStore.data.map { it[FOLDER_ROOTS] ?: emptySet() }

    suspend fun getFolderRoots(): Set<String> = read(FOLDER_ROOTS, emptySet())

    suspend fun setFolderRoots(roots: Set<String>) {
        dataStore.edit { prefs -> prefs[FOLDER_ROOTS] = roots }
    }

    // ---- DLNA / UPnP ----

    suspend fun isDlnaEnabled(): Boolean = read(DLNA_ENABLED, false)

    suspend fun setDlnaEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[DLNA_ENABLED] = enabled }
    }
}
