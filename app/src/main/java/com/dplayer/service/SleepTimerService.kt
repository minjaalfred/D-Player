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
package com.dplayer.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

/**
 * Sleep timer. Uses AlarmManager so the timer still fires when the app is in the background.
 * When it expires, playback is paused (see [SleepTimerReceiver]).
 *
 * Shared state lives in the companion object, so it is safe to create separate instances
 * (for example, one in the Settings screen and one in the Application class).
 */
class SleepTimerService {

    companion object {
        const val TAG = "SleepTimer"

        const val ACTION_START_TIMER = "com.dplayer.action.START_SLEEP_TIMER"
        const val ACTION_CANCEL_TIMER = "com.dplayer.action.CANCEL_SLEEP_TIMER"

        /** Broadcast sent by AlarmManager when the timer expires: pause playback. */
        const val ACTION_PAUSE_ON_EXPIRE = "com.dplayer.action.SLEEP_TIMER_PLAY_PAUSE"
        /** Broadcast for a full stop on expiry (kept for compatibility with the manifest). */
        const val ACTION_STOP_ON_EXPIRE = "com.dplayer.action.SLEEP_TIMER_STOP"

        private const val ALARM_CODE_PAUSE = 1001
        private const val PREFS_NAME = "sleep_timer_prefs"
        private const val KEY_EXPIRES_AT_MS = "expires_at_ms"

        val PRESETS_MINUTES = listOf(5, 10, 15, 30, 45, 60)

        private val timerScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        private var countdownJob: Job? = null
    }

    private var alarmManager: AlarmManager? = null
    private var pausePendingIntent: PendingIntent? = null

    /** Sets up the alarm handles. Safe to call more than once. */
    fun init(context: Context) {
        if (alarmManager != null) return
        val app = context.applicationContext
        alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        pausePendingIntent = PendingIntent.getBroadcast(
            app,
            ALARM_CODE_PAUSE,
            Intent(app, SleepTimerReceiver::class.java).setAction(ACTION_PAUSE_ON_EXPIRE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun startTimer(context: Context, durationMinutes: Int) {
        init(context)
        val durationMs = TimeUnit.MINUTES.toMillis(durationMinutes.toLong())
        val expiresAt = System.currentTimeMillis() + durationMs

        prefs(context).edit().putLong(KEY_EXPIRES_AT_MS, expiresAt).apply()
        scheduleExpiry(expiresAt)
        startCountdown(context)

        Log.d(TAG, "Sleep timer started: $durationMinutes minutes")
    }

    fun cancelTimer(context: Context) {
        init(context)
        pausePendingIntent?.let { alarmManager?.cancel(it) }
        countdownJob?.cancel()
        prefs(context).edit().putLong(KEY_EXPIRES_AT_MS, 0L).apply()

        Log.d(TAG, "Sleep timer cancelled")
    }

    /** Re-arms the alarm after the app or device was restarted. Returns remaining ms, or null if no timer. */
    fun recoverTimer(context: Context): Long? {
        init(context)
        val remaining = getRemainingMs(context)
        if (remaining <= 0L) return null

        scheduleExpiry(System.currentTimeMillis() + remaining)
        startCountdown(context)
        Log.d(TAG, "Recovered sleep timer: ${remaining}ms remaining")
        return remaining
    }

    fun getRemainingMs(context: Context): Long {
        val expiresAt = prefs(context).getLong(KEY_EXPIRES_AT_MS, 0L)
        if (expiresAt <= 0L) return 0L
        return maxOf(expiresAt - System.currentTimeMillis(), 0L)
    }

    fun isActive(context: Context): Boolean = getRemainingMs(context) > 0L

    fun formatRemainingTime(remainingMs: Long): String {
        val totalSeconds = remainingMs / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60

        return when {
            hours > 0 -> String.format("%d:%02d:%02d", hours, minutes, seconds)
            else -> String.format("%d:%02d", minutes, seconds)
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Schedules the pause alarm. Uses an exact alarm when allowed, otherwise an inexact one. */
    private fun scheduleExpiry(expiresAt: Long) {
        val am = alarmManager ?: return
        val pi = pausePendingIntent ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, expiresAt, pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, expiresAt, pi)
        }
    }

    /** Updates the stored time left in the background, and clears the stored value when it runs out. */
    private fun startCountdown(context: Context) {
        countdownJob?.cancel()
        countdownJob = timerScope.launch {
            while (isActive) {
                delay(1000L)
                if (getRemainingMs(context) <= 0L) {
                    prefs(context).edit().putLong(KEY_EXPIRES_AT_MS, 0L).apply()
                    break
                }
            }
        }
    }
}

/**
 * Receives the AlarmManager broadcast when the sleep timer expires.
 * Pauses playback (it does not toggle, so a paused player stays paused).
 */
class SleepTimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            SleepTimerService.ACTION_PAUSE_ON_EXPIRE -> {
                context.startService(
                    Intent(context, MusicService::class.java).setAction(MusicService.ACTION_PAUSE)
                )
                SleepTimerService().cancelTimer(context)
            }

            SleepTimerService.ACTION_STOP_ON_EXPIRE -> {
                context.startService(
                    Intent(context, MusicService::class.java).setAction(MusicService.ACTION_STOP)
                )
                SleepTimerService().cancelTimer(context)
            }
        }
    }
}
