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

import kotlin.math.abs

/**
 * Built-in sound effects, designed in-house:
 * - Virtualizer (stereo width): 0% is normal; higher values widen the stereo image up to 2x.
 * - Bass boost: a low-shelf filter at 100 Hz, up to +9 dB at 100%.
 * - Reverb: one of [Reverb.LABELS] (Off, Studio, Hall, Chamber).
 * - Hard limiter: keeps peaks below 0 dBFS (about 0.95 of full scale) by turning the gain down briefly.
 */
class SoundEffects {

    companion object {
        private const val BASS_FREQ = 100.0
        private const val MAX_BASS_DB = 6.0
        private const val LIMITER_CEILING = 0.95f
        private const val LIMITER_RELEASE = 0.0005f
        private const val MAX_VOCAL_DB = 4.0
        private const val VOCAL_FREQ = 2500.0
        private const val VOCAL_Q = 1.0
    }

    @Volatile private var widthPercent = 0
    @Volatile private var bassPercent = 0
    @Volatile private var limiterOn = false
    @Volatile private var vocalPercent = 0

    private val reverb = Reverb()

    private var appliedBassPercent = -1
    private var appliedVocalPercent = -1
    private var vocalFilters: Array<Biquad> = emptyArray()
    private var sampleRate = 44100
    private var bassFilters: Array<Biquad> = emptyArray()
    private var limiterGain = 1f

    /** Sets all effects. Percentages are clamped to 0..100; [reverbPreset] is an index into [Reverb.LABELS]. */
    fun setEffects(widthPercent: Int, bassPercent: Int, reverbPreset: Int, limiterOn: Boolean) {
        this.widthPercent = widthPercent.coerceIn(0, 100)
        this.bassPercent = bassPercent.coerceIn(0, 100)
        this.limiterOn = limiterOn
        reverb.setPreset(reverbPreset)
    }

    fun isEnabled(): Boolean = widthPercent > 0 || bassPercent > 0 || vocalPercent > 0 || limiterOn

    /** Vocal boost: 0..100 maps to 0..+6 dB around 2.5 kHz, where voices are most clear. */
    fun setVocalBoost(percent: Int) {
        vocalPercent = percent.coerceIn(0, 100)
    }

    /** Sets up the filters for a stream. Called by the audio processor when the format is known. */
    fun prepare(sampleRate: Int, channelCount: Int) {
        this.sampleRate = sampleRate
        bassFilters = Array(channelCount) { Biquad() }
        vocalFilters = Array(channelCount) { Biquad() }
        reverb.prepare(sampleRate, channelCount)
        appliedBassPercent = -1
        appliedVocalPercent = -1
        limiterGain = 1f
    }

    /** Rebuilds the bass filter when its amount changed. Call from the audio thread. */
    fun applyIfChanged() {
        if (bassFilters.isEmpty()) return
        val bass = bassPercent
        if (bass != appliedBassPercent) {
            appliedBassPercent = bass
            val gainDb = MAX_BASS_DB * bass / 100.0
            val coefficients = FilterDesign.lowShelf(BASS_FREQ, gainDb, sampleRate.toDouble())
            bassFilters.forEach { it.setCoefficients(coefficients) }
        }

        val vocal = vocalPercent
        if (vocal != appliedVocalPercent) {
            appliedVocalPercent = vocal
            val gainDb = MAX_VOCAL_DB * vocal / 100.0
            val coefficients = FilterDesign.peaking(VOCAL_FREQ, gainDb, sampleRate.toDouble(), VOCAL_Q)
            vocalFilters.forEach { it.setCoefficients(coefficients) }
        }
    }

    /** Runs one frame (one sample per channel) through the effects, in place. Call from the audio thread. */
    fun processFrame(frame: FloatArray) {
        val width = widthPercent
        if (width > 0 && frame.size >= 2) {
            val factor = 1f + width / 200f
            val left = frame[0]
            val right = frame[1]
            val mid = (left + right) / 2f
            val side = (left - right) / 2f * factor
            frame[0] = mid + side
            frame[1] = mid - side
        }

        if (bassPercent > 0) {
            for (channel in frame.indices) {
                if (channel < bassFilters.size) {
                    frame[channel] = bassFilters[channel].process(frame[channel].toDouble()).toFloat()
                }
            }
        }

        if (vocalPercent > 0) {
            for (channel in frame.indices) {
                if (channel < vocalFilters.size) {
                    frame[channel] = vocalFilters[channel].process(frame[channel].toDouble()).toFloat()
                }
            }
        }

        reverb.process(frame)

        if (limiterOn) applyLimiter(frame)
    }

    /** Turns the gain down when the loudest channel goes past the ceiling, then lets it recover slowly. */
    private fun applyLimiter(frame: FloatArray) {
        var peak = 0f
        for (sample in frame) peak = maxOf(peak, abs(sample))

        val target = if (peak > LIMITER_CEILING) LIMITER_CEILING / peak else 1f
        limiterGain = if (target < limiterGain) {
            target
        } else {
            (limiterGain + (1f - limiterGain) * LIMITER_RELEASE).coerceAtMost(1f)
        }

        if (limiterGain < 1f) {
            for (channel in frame.indices) frame[channel] *= limiterGain
        }
    }

    /** Clears filter memory and the limiter state, e.g. on seek or track change. */
    fun resetState() {
        bassFilters.forEach { it.reset() }
        vocalFilters.forEach { it.reset() }
        reverb.resetState()
        limiterGain = 1f
    }
}
