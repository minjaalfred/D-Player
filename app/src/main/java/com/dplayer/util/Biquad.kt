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

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One second-order (biquad) IIR filter for one audio channel. */
internal class Biquad {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0

    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    /** Takes normalized coefficients in the order [b0, b1, b2, a1, a2]. */
    fun setCoefficients(c: DoubleArray) {
        b0 = c[0]
        b1 = c[1]
        b2 = c[2]
        a1 = c[3]
        a2 = c[4]
    }

    fun process(x: Double): Double {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1
        x1 = x
        y2 = y1
        y1 = y
        return y
    }

    /** Clears the filter memory so a new track doesn't start with an old tail. */
    fun reset() {
        x1 = 0.0
        x2 = 0.0
        y1 = 0.0
        y2 = 0.0
    }
}

/** Filter designs from the RBJ Audio EQ Cookbook. Each returns normalized [b0, b1, b2, a1, a2]. */
internal object FilterDesign {

    /** Peaking filter: boosts or cuts around [freq]. */
    fun peaking(freq: Double, gainDb: Double, sampleRate: Double, q: Double): DoubleArray {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2 * PI * freq / sampleRate
        val cosW = cos(w0)
        val alpha = sin(w0) / (2 * q)
        return normalize(
            1 + alpha * a, -2 * cosW, 1 - alpha * a,
            1 + alpha / a, -2 * cosW, 1 - alpha / a,
        )
    }

    /** Low shelf: boosts or cuts everything below [freq]. */
    fun lowShelf(freq: Double, gainDb: Double, sampleRate: Double): DoubleArray {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2 * PI * freq / sampleRate
        val cosW = cos(w0)
        val alpha = sin(w0) / 2 * sqrt(2.0)
        val tsa = 2 * sqrt(a) * alpha
        return normalize(
            a * ((a + 1) - (a - 1) * cosW + tsa),
            2 * a * ((a - 1) - (a + 1) * cosW),
            a * ((a + 1) - (a - 1) * cosW - tsa),
            (a + 1) + (a - 1) * cosW + tsa,
            -2 * ((a - 1) + (a + 1) * cosW),
            (a + 1) + (a - 1) * cosW - tsa,
        )
    }

    /** High shelf: boosts or cuts everything above [freq]. */
    fun highShelf(freq: Double, gainDb: Double, sampleRate: Double): DoubleArray {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2 * PI * freq / sampleRate
        val cosW = cos(w0)
        val alpha = sin(w0) / 2 * sqrt(2.0)
        val tsa = 2 * sqrt(a) * alpha
        return normalize(
            a * ((a + 1) + (a - 1) * cosW + tsa),
            -2 * a * ((a - 1) + (a + 1) * cosW),
            a * ((a + 1) + (a - 1) * cosW - tsa),
            (a + 1) - (a - 1) * cosW + tsa,
            2 * ((a - 1) - (a + 1) * cosW),
            (a + 1) - (a - 1) * cosW - tsa,
        )
    }

    private fun normalize(
        b0: Double, b1: Double, b2: Double,
        a0: Double, a1: Double, a2: Double,
    ): DoubleArray = doubleArrayOf(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
}
