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
package com.dplayer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.KeyEvent
import com.dplayer.service.MusicService

/** Handles hardware and Bluetooth media buttons by forwarding them to [MusicService]. */
class MediaButtonIntentReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (Intent.ACTION_MEDIA_BUTTON != intent.action) return

        val keyEvent = getKeyEvent(intent) ?: return
        // Act on key-down only, so one press doesn't trigger twice
        if (keyEvent.action != KeyEvent.ACTION_DOWN) return

        val serviceAction = when (keyEvent.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE ->
                MusicService.ACTION_PLAY_PAUSE
            KeyEvent.KEYCODE_MEDIA_NEXT -> MusicService.ACTION_NEXT
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> MusicService.ACTION_PREVIOUS
            KeyEvent.KEYCODE_MEDIA_STOP -> MusicService.ACTION_STOP
            else -> null
        } ?: return

        context.startService(Intent(context, MusicService::class.java).setAction(serviceAction))
    }

    /** Reads the key event with the typed API on Android 13+, and the older API below that. */
    private fun getKeyEvent(intent: Intent): KeyEvent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
        }
}
