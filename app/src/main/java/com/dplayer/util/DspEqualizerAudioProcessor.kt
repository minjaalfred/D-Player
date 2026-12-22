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

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * Audio processor that runs decoded audio through the equalizer and sound effects.
 * Handles 16-bit and float PCM. Any other format passes through unchanged.
 */
class DspEqualizerAudioProcessor(
    val equalizer: DspEqualizer,
    val effects: SoundEffects = SoundEffects(),
) : AudioProcessor {

    private var supported = false
    private var channelCount = 2
    private var bytesPerSample = 2
    private var frame = FloatArray(2)

    private var scratch: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.LITTLE_ENDIAN)
    private var outputBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false

    private companion object {
        /** Level above which the soft clipper starts to bend peaks. */
        const val KNEE = 0.98f
    }

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val encoding = inputAudioFormat.encoding
        supported = inputAudioFormat.sampleRate > 0 &&
            (encoding == C.ENCODING_PCM_16BIT || encoding == C.ENCODING_PCM_FLOAT) &&
            inputAudioFormat.channelCount in 1..8

        if (supported) {
            channelCount = inputAudioFormat.channelCount
            bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
            frame = FloatArray(channelCount)
            equalizer.prepare(inputAudioFormat.sampleRate, channelCount)
            effects.prepare(inputAudioFormat.sampleRate, channelCount)
        }
        return inputAudioFormat
    }

    override fun isActive(): Boolean = supported

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return

        if (!supported) {
            outputBuffer = copyThrough(inputBuffer)
            return
        }

        // Nothing switched on: pass the audio through untouched, so the source quality is kept
        val processing = (equalizer.enabled && equalizer.isEnabled()) || effects.isEnabled()
        if (!processing) {
            outputBuffer = copyThrough(inputBuffer)
            return
        }

        equalizer.applyIfChanged()
        effects.applyIfChanged()

        val input = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        val frameBytes = channelCount * bytesPerSample
        val usableBytes = input.remaining() - input.remaining() % frameBytes

        if (usableBytes == 0) {
            input.position(input.limit())
            outputBuffer = AudioProcessor.EMPTY_BUFFER
            return
        }

        val out = obtainScratch(usableBytes)
        val end = input.position() + usableBytes
        while (input.position() < end) {
            for (channel in 0 until channelCount) {
                frame[channel] = readSample(input)
            }
            equalizer.processFrame(frame)
            effects.processFrame(frame)
            for (channel in 0 until channelCount) {
                writeSample(out, frame[channel])
            }
        }

        // Consume any partial frame so the input buffer is fully used
        input.position(input.limit())
        out.flip()
        outputBuffer = out
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val out = outputBuffer
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        return out
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === AudioProcessor.EMPTY_BUFFER

    override fun flush() {
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
        equalizer.resetState()
        effects.resetState()
    }

    override fun reset() {
        flush()
        supported = false
    }

    private fun readSample(buffer: ByteBuffer): Float =
        if (bytesPerSample == 4) buffer.getFloat() else buffer.getShort() / 32768f

    private fun writeSample(buffer: ByteBuffer, value: Float) {
        val shaped = softClip(value)
        if (bytesPerSample == 4) {
            buffer.putFloat(shaped)
        } else {
            buffer.putShort((shaped * 32768f + (kotlin.random.Random.nextFloat() - kotlin.random.Random.nextFloat()))
                .roundToInt().coerceIn(-32768, 32767).toShort())
        }
    }

    /**
     * Soft clipper: values below the knee pass unchanged. Above it, peaks bend smoothly towards
     * full scale instead of being cut off flat, which is what makes clipping sound harsh.
     */
    private fun softClip(x: Float): Float {
        val magnitude = abs(x)
        if (magnitude <= KNEE) return x
        val over = (magnitude - KNEE) / (1f - KNEE)
        val shaped = KNEE + (1f - KNEE) * tanh(over)
        return if (x < 0f) -shaped else shaped
    }

    /** Reuses one output buffer, growing it only when a bigger one is needed. */
    private fun obtainScratch(size: Int): ByteBuffer {
        if (scratch.capacity() < size) {
            scratch = ByteBuffer.allocateDirect(size).order(ByteOrder.LITTLE_ENDIAN)
        }
        scratch.clear()
        return scratch
    }

    private fun copyThrough(inputBuffer: ByteBuffer): ByteBuffer {
        val out = obtainScratch(inputBuffer.remaining())
        out.put(inputBuffer)
        out.flip()
        return out
    }
}
