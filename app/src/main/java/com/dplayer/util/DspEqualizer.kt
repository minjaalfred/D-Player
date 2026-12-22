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

import java.util.Locale
import kotlin.math.pow

/**
 * 10-band graphic equalizer. Each band is a peaking filter centred on an octave frequency.
 * Gains are in dB, from -12 to +12.
 *
 * Settings can be changed from the UI thread. The audio thread picks the changes up through
 * [applyIfChanged], so the filters are never rebuilt in the middle of a buffer.
 */
class DspEqualizer {

    companion object {
        const val BAND_COUNT = 10
        const val MIN_GAIN_DB = -12f
        const val MAX_GAIN_DB = 12f
        private const val BAND_Q = 1.41

        val BAND_FREQUENCIES = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
        val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

        /** Built-in presets, keyed by the name stored in preferences. */
        val PRESETS: Map<String, FloatArray> = linkedMapOf(
            "flat" to floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            "rock" to floatArrayOf(5f, 4f, 3f, 1f, -1f, -1f, 1f, 3f, 4f, 5f),
            "pop" to floatArrayOf(-1f, 2f, 4f, 4f, 2f, 0f, -1f, -1f, 1f, 2f),
            "jazz" to floatArrayOf(3f, 2f, 1f, 2f, -2f, -2f, 0f, 1f, 2f, 3f),
            "classical" to floatArrayOf(3f, 2f, 1f, 1f, 0f, 0f, 0f, 1f, 2f, 3f),
            "hip hop" to floatArrayOf(5f, 4f, 1f, 3f, -1f, -1f, 1f, 0f, 2f, 3f),
            "electronic" to floatArrayOf(5f, 4f, 1f, 0f, -2f, 2f, 1f, 1f, 4f, 5f),
            "rb" to floatArrayOf(2f, 5f, 4f, 1f, -2f, -1f, 2f, 3f, 2f, 3f),
            "country" to floatArrayOf(-1f, 0f, 1f, 2f, 3f, 3f, 2f, 1f, 1f, 2f),
            "metal" to floatArrayOf(5f, 4f, 0f, -3f, -4f, -2f, 2f, 4f, 5f, 5f),
            "blues" to floatArrayOf(3f, 2f, 0f, 1f, 2f, 2f, 1f, 0f, 2f, 3f),
            "bass boost" to floatArrayOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f),
        )

        /** Names shown in the UI for the built-in presets. */
        val PRESET_LABELS: Map<String, String> = mapOf(
            "flat" to "Flat",
            "rock" to "Rock",
            "pop" to "Pop",
            "jazz" to "Jazz",
            "classical" to "Classical",
            "hip hop" to "Hip Hop",
            "electronic" to "Electronic",
            "rb" to "R&B",
            "country" to "Country",
            "metal" to "Metal",
            "blues" to "Blues",
            "bass boost" to "Bass Boost",
        )

        /** Parses 10 comma-separated gains. Returns null if the text is not valid. */
        fun parseGains(text: String): FloatArray? {
            val parts = text.split(",").mapNotNull { it.trim().toFloatOrNull() }
            if (parts.size != BAND_COUNT) return null
            return FloatArray(BAND_COUNT) { parts[it].coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) }
        }

        /** Formats gains as comma-separated text, e.g. "5.0,4.0,...". */
        fun formatGains(gains: FloatArray): String =
            gains.joinToString(",") { String.format(Locale.US, "%.1f", it) }
    }

    @Volatile private var gains = FloatArray(BAND_COUNT)
    @Volatile private var dirty = true

    /** Master switch. When false the equalizer passes audio through, and the band settings are kept. */
    @Volatile var enabled = true

    @Volatile private var preamp = 1f

    // filters[band][channel]
    private var filters: Array<Array<Biquad>> = emptyArray()
    private var sampleRate = 44100
    private var channelCount = 2

    fun getBandGain(index: Int): Float = gains[index]

    fun getGainsCopy(): FloatArray = gains.copyOf()

    fun setBandGain(index: Int, gainDb: Float) {
        require(index in 0 until BAND_COUNT) { "Band index must be 0-${BAND_COUNT - 1}, got $index" }
        val updated = gains.copyOf()
        updated[index] = gainDb.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        gains = updated
        dirty = true
    }

    fun setAllGains(gainArray: FloatArray) {
        require(gainArray.size == BAND_COUNT) { "Expected $BAND_COUNT band values, got ${gainArray.size}" }
        gains = FloatArray(BAND_COUNT) { gainArray[it].coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) }
        dirty = true
    }

    /** Loads a built-in preset by name. Unknown names are ignored. */
    fun loadPreset(preset: String) {
        val values = PRESETS[preset.lowercase()] ?: return
        setAllGains(values)
    }

    fun reset() = loadPreset("flat")

    /** True if any band is boosted or cut. */
    fun isEnabled(): Boolean = gains.any { it != 0f }

    fun toPreferencesString(): String = "custom:${formatGains(gains)}"

    /** Loads either a built-in preset name or a "custom:..." gains string. */
    fun fromPreferencesString(text: String): Boolean {
        return if (text.startsWith("custom:")) {
            val parsed = parseGains(text.substringAfter("custom:")) ?: return false
            setAllGains(parsed)
            true
        } else {
            loadPreset(text)
            true
        }
    }

    /** Sets up the filters for a stream. Called by the audio processor when the format is known. */
    fun prepare(sampleRate: Int, channelCount: Int) {
        this.sampleRate = sampleRate
        this.channelCount = channelCount
        filters = Array(BAND_COUNT) { Array(channelCount) { Biquad() } }
        dirty = true
    }

    /** Rebuilds the filter coefficients if the gains changed. Call from the audio thread. */
    fun applyIfChanged() {
        if (!dirty || filters.isEmpty()) return
        dirty = false
        val current = gains
        // Headroom: turn the whole signal down by the largest boost, so boosted peaks don't clip
        var largestBoost = 0f
        for (g in current) if (g > largestBoost) largestBoost = g
        preamp = 10.0.pow(-largestBoost / 20.0).toFloat()
        for (band in 0 until BAND_COUNT) {
            val coefficients = FilterDesign.peaking(
                BAND_FREQUENCIES[band].toDouble(),
                current[band].toDouble(),
                sampleRate.toDouble(),
                BAND_Q,
            )
            for (channel in 0 until channelCount) {
                filters[band][channel].setCoefficients(coefficients)
            }
        }
    }

    /** Runs one frame (one sample per channel) through the equalizer, in place. Call from the audio thread. */
    fun processFrame(frame: FloatArray) {
        if (!enabled || filters.isEmpty()) return
        for (c in frame.indices) frame[c] *= preamp
        val current = gains
        for (band in 0 until BAND_COUNT) {
            if (current[band] == 0f) continue
            val bandFilters = filters[band]
            for (channel in frame.indices) {
                if (channel < channelCount) {
                    frame[channel] = bandFilters[channel].process(frame[channel].toDouble()).toFloat()
                }
            }
        }
    }

    /** Clears filter memory, e.g. on seek or track change. */
    fun resetState() {
        for (bandFilters in filters) {
            for (filter in bandFilters) filter.reset()
        }
    }
}
