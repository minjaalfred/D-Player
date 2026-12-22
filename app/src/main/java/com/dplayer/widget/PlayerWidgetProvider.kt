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
package com.dplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.dplayer.R
import com.dplayer.service.MusicService

/**
 * Home screen player widget with playback controls.
 *
 * Each button sends a broadcast to this provider, which forwards the command to [MusicService].
 * Registered in the manifest with @xml/player_widget_info.
 */
class PlayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = buildViews(context)
        appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, views) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent) // handles APPWIDGET_UPDATE by calling onUpdate
        val action = intent.action ?: return
        if (action in CONTROL_ACTIONS) {
            context.startService(Intent(context, MusicService::class.java).setAction(action))
        }
    }

    companion object {
        private val CONTROL_ACTIONS = setOf(
            MusicService.ACTION_PLAY_PAUSE,
            MusicService.ACTION_NEXT,
            MusicService.ACTION_PREVIOUS,
            MusicService.ACTION_STOP
        )

        /** Redraws every placed instance of this widget. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PlayerWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        private fun buildViews(context: Context): RemoteViews =
            RemoteViews(context.packageName, R.layout.player_widget).apply {
                setOnClickPendingIntent(R.id.widget_previous, controlIntent(context, MusicService.ACTION_PREVIOUS, 1))
                setOnClickPendingIntent(R.id.widget_play_pause, controlIntent(context, MusicService.ACTION_PLAY_PAUSE, 2))
                setOnClickPendingIntent(R.id.widget_next, controlIntent(context, MusicService.ACTION_NEXT, 3))
                setOnClickPendingIntent(R.id.widget_stop, controlIntent(context, MusicService.ACTION_STOP, 4))
            }

        private fun controlIntent(context: Context, action: String, requestCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, PlayerWidgetProvider::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}

/** Kept for existing callers. Use [PlayerWidgetProvider.refresh]. */
fun updateWidget(context: Context) = PlayerWidgetProvider.refresh(context)
