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

/**
 * A small reverb (Schroeder design): four comb filters in parallel feeding two all-pass filters,
 * per channel. Presets: 0 = Off, 1 = Studio, 2 = Hall, 3 = Chamber.
 */
class Reverb {

    companion object {
        const val OFF = 0
        const val STUDIO = 1
        const val HALL = 2
        const val CHAMBER = 3

        val LABELS = listOf("Off", "Studio", "Hall", "Chamber")

        /** Comb feedback (room size) per preset. */
        private val FEEDBACK = floatArrayOf(0f, 0.78f, 0.86f, 0.82f)

        /** Wet mix per preset. */
        private val WET = floatArrayOf(0f, 0.18f, 0.28f, 0.22f)

        /** Classic Schroeder comb delays, in milliseconds. */
        private val COMB_MS = doubleArrayOf(29.7, 37.1, 41.1, 43.7)

        /** All-pass delays, in milliseconds. */
        private val ALLPASS_MS = doubleArrayOf(5.0, 1.7)

        private const val ALLPASS_GAIN = 0.5f
    }

    @Volatile private var preset = OFF
    private var channels = 0
    private var combs: Array<Array<Comb>> = emptyArray()
    private var allPasses: Array<Array<AllPass>> = emptyArray()

    fun setPreset(index: Int) {
        preset = index.coerceIn(OFF, LABELS.lastIndex)
    }

    fun prepare(sampleRate: Int, channelCount: Int) {
        channels = channelCount
        combs = Array(channelCount) {
            Array(COMB_MS.size) { i -> Comb(samplesFor(COMB_MS[i], sampleRate)) }
        }
        allPasses = Array(channelCount) {
            Array(ALLPASS_MS.size) { i -> AllPass(samplesFor(ALLPASS_MS[i], sampleRate), ALLPASS_GAIN) }
        }
    }

    /** Runs one frame through the reverb, in place. Call from the audio thread. */
    fun process(frame: FloatArray) {
        val current = preset
        if (current == OFF || combs.isEmpty()) return

        val feedback = FEEDBACK[current]
        val wet = WET[current]
        for (channel in frame.indices) {
            if (channel >= channels) break
            val input = frame[channel]

            var sum = 0f
            for (comb in combs[channel]) sum += comb.process(input, feedback)
            var out = sum / combs[channel].size

            for (allPass in allPasses[channel]) out = allPass.process(out)

            frame[channel] = input * (1f - wet) + out * wet
        }
    }

    fun resetState() {
        combs.forEach { row -> row.forEach { it.reset() } }
        allPasses.forEach { row -> row.forEach { it.reset() } }
    }

    private fun samplesFor(ms: Double, sampleRate: Int): Int =
        (ms * sampleRate / 1000.0).toInt().coerceAtLeast(1)

    private class Comb(size: Int) {
        private val buffer = FloatArray(size)
        private var index = 0

        fun process(input: Float, feedback: Float): Float {
            val delayed = buffer[index]
            buffer[index] = input + delayed * feedback
            index = (index + 1) % buffer.size
            return delayed
        }

        fun reset() = buffer.fill(0f)
    }

    private class AllPass(size: Int, private val gain: Float) {
        private val buffer = FloatArray(size)
        private var index = 0

        fun process(input: Float): Float {
            val delayed = buffer[index]
            val output = -input + delayed
            buffer[index] = input + delayed * gain
            index = (index + 1) % buffer.size
            return output
        }

        fun reset() = buffer.fill(0f)
    }
}
