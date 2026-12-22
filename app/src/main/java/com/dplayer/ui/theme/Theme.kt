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

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.dplayer.MusicApplication
import kotlinx.coroutines.flow.flowOf

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFCAC4D3),
    onPrimary = Color(0xFF322F3A),
    primaryContainer = Color(0xFF2B2833),
    onPrimaryContainer = Color(0xFF948E9C),
    secondary = Color(0xFFCAC5CB),
    onSecondary = Color(0xFF312F34),
    secondaryContainer = Color(0xFF4A484D),
    onSecondaryContainer = Color(0xFFBBB7BD),
    tertiary = Color(0xFFCDC6AF),
    onTertiary = Color(0xFF343120),
    background = Color(0xFF141314),
    onBackground = Color(0xFFE6E1E2),
    surface = Color(0xFF141314),
    onSurface = Color(0xFFE6E1E2),
    surfaceVariant = Color(0xFF363435),
    onSurfaceVariant = Color(0xFFCAC5CC),
    outline = Color(0xFF938F96),
    outlineVariant = Color(0xFF48464B),
    surfaceContainerLowest = Color(0xFF0F0E0F),
    surfaceContainerLow = Color(0xFF1C1B1C),
    surfaceContainer = Color(0xFF201F20),
    surfaceContainerHigh = Color(0xFF2B2A2A),
    surfaceContainerHighest = Color(0xFF363435),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF5E5773),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7E0EF),
    onPrimaryContainer = Color(0xFF1D1A24),
    secondary = Color(0xFF5F5C66),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6E1E8),
    onSecondaryContainer = Color(0xFF1C1B1F),
    tertiary = Color(0xFF6E6847),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFBF8FB),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFBF8FB),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE7E0E8),
    onSurfaceVariant = Color(0xFF48454E),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4CF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F2F6),
    surfaceContainer = Color(0xFFEFEBF0),
    surfaceContainerHigh = Color(0xFFE9E5EA),
    surfaceContainerHighest = Color(0xFFE3DFE4),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

/** Determine dark theme from the saved preference (single source of truth). */
@Composable
fun shouldUseDarkTheme(): Boolean {
    val context = LocalContext.current
    val prefs = (context.applicationContext as? MusicApplication)?.preferences
    val themeMode by (prefs?.themeModeFlow ?: flowOf("SYSTEM")).collectAsState(initial = "SYSTEM")

    return when (themeMode.uppercase()) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme() // SYSTEM follows the device setting
    }
}

@Composable
fun DPlayerTheme(
    darkTheme: Boolean = shouldUseDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.primary.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
