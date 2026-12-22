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
package com.dplayer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.dplayer.R

/**
 * Roboto Flex, the variable font from the design spec.
 * Requires app/src/main/res/font/roboto_flex.ttf (download from Google Fonts: Roboto Flex).
 */
val RobotoFlex = FontFamily(
    Font(R.font.roboto_flex, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.roboto_flex, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.roboto_flex, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.roboto_flex, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private fun roboto(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = RobotoFlex,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
)

/** Type scale from the design spec (DESIGN.md). Tabular numerals are applied where times and rates appear. */
val Typography = Typography(
    displayLarge = roboto(36, 44, FontWeight.Bold, -0.02),
    headlineLarge = roboto(28, 36, FontWeight.SemiBold, -0.015),
    headlineMedium = roboto(24, 32, FontWeight.SemiBold, -0.01),
    headlineSmall = roboto(20, 28, FontWeight.SemiBold),
    titleLarge = roboto(18, 24, FontWeight.Medium),
    titleMedium = roboto(16, 22, FontWeight.Medium, 0.005),
    titleSmall = roboto(14, 20, FontWeight.Medium, 0.01),
    bodyLarge = roboto(16, 24, FontWeight.Normal),
    bodyMedium = roboto(14, 20, FontWeight.Normal),
    bodySmall = roboto(12, 16, FontWeight.Normal),
    labelLarge = roboto(14, 20, FontWeight.Medium, 0.01),
    labelMedium = roboto(12, 16, FontWeight.Medium, 0.02),
    labelSmall = roboto(11, 14, FontWeight.Medium, 0.03),
)
