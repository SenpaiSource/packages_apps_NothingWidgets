/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import com.nothing.widgets.R
import com.nothing.widgets.ui.GlyphTimerActivity
import com.nothing.widgets.widgets.GlyphTimerWidget2x1Provider
import com.nothing.widgets.widgets.GlyphTimerWidget2x2Provider

/**
 * Hardware-independent Glyph Timer foreground countdown service.
 * Drives the 1:1 Nothing OS 5.0 Glyph Timer dial widgets on any Android device.
 */
class GlyphTimerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (state != STATE_RUNNING) return
            val left = (deadlineElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            remainingMillis = left
            if (left <= 0L) {
                state = STATE_ENDED
                remainingMillis = 0L
                onTimerEnded()
            } else {
                updateNotification()
                broadcastWidgetRefresh(this@GlyphTimerService)
                handler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        when (intent?.action) {
            ACTION_START -> {
                val dur = intent.getLongExtra(EXTRA_DURATION_MS, totalMillis).coerceIn(10_000L, 3_600_000L)
                stopAlarm()
                totalMillis = dur
                remainingMillis = dur
                deadlineElapsed = SystemClock.elapsedRealtime() + dur
                state = STATE_RUNNING
                startForeground(NOTIF_ID, buildNotification())
                handler.removeCallbacks(tickRunnable)
                handler.post(tickRunnable)
                broadcastWidgetRefresh(this)
            }
            ACTION_PAUSE -> {
                if (state == STATE_RUNNING) {
                    remainingMillis = (deadlineElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    state = STATE_PAUSED
                    handler.removeCallbacks(tickRunnable)
                    updateNotification()
                    broadcastWidgetRefresh(this)
                }
            }
            ACTION_RESUME -> {
                if (state == STATE_PAUSED && remainingMillis > 0L) {
                    deadlineElapsed = SystemClock.elapsedRealtime() + remainingMillis
                    state = STATE_RUNNING
                    startForeground(NOTIF_ID, buildNotification())
                    handler.removeCallbacks(tickRunnable)
                    handler.post(tickRunnable)
                    broadcastWidgetRefresh(this)
                }
            }
            ACTION_STOP, ACTION_RESET -> {
                stopAlarm()
                handler.removeCallbacks(tickRunnable)
                state = STATE_IDLE
                remainingMillis = totalMillis
                deadlineElapsed = 0L
                broadcastWidgetRefresh(this)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun onTimerEnded() {
        updateNotification()
        broadcastWidgetRefresh(this)
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(this, uri)?.also { it.play() }
        }
        runCatching {
            val vib = getSystemService(Vibrator::class.java)
            vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 250, 350, 250, 500), -1))
        }
    }

    private fun stopAlarm() {
        runCatching { ringtone?.stop() }
        ringtone = null
    }

    override fun onDestroy() {
        stopAlarm()
        handler.removeCallbacks(tickRunnable)
        super.onDestroy()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Glyph Timer",
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIF_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val openPi = PendingIntent.getActivity(
            this,
            10,
            Intent(this, GlyphTimerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPi = PendingIntent.getService(
            this,
            11,
            Intent(this, GlyphTimerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = when (state) {
            STATE_ENDED -> "Timer finished"
            STATE_PAUSED -> "Timer paused • ${formatTime(remainingMillis)}"
            else -> "Glyph Timer • ${formatTime(remainingMillis)}"
        }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_timer)
            .setContentTitle(title)
            .setContentIntent(openPi)
            .setOngoing(state == STATE_RUNNING || state == STATE_ENDED)
            .addAction(Notification.Action.Builder(null, "Stop", stopPi).build())
            .build()
    }

    companion object {
        const val STATE_IDLE = 0
        const val STATE_RUNNING = 2
        const val STATE_PAUSED = 3
        const val STATE_ENDED = 4

        const val ACTION_START = "com.nothing.widgets.GLYPH_TIMER_START"
        const val ACTION_PAUSE = "com.nothing.widgets.GLYPH_TIMER_PAUSE"
        const val ACTION_RESUME = "com.nothing.widgets.GLYPH_TIMER_RESUME"
        const val ACTION_STOP = "com.nothing.widgets.GLYPH_TIMER_STOP"
        const val ACTION_RESET = "com.nothing.widgets.GLYPH_TIMER_RESET"
        const val EXTRA_DURATION_MS = "duration_ms"

        private const val CHANNEL_ID = "glyph_timer_channel"
        private const val NOTIF_ID = 5001

        @Volatile var state: Int = STATE_IDLE
        @Volatile var totalMillis: Long = 5L * 60_000L
        @Volatile var remainingMillis: Long = 5L * 60_000L
        @Volatile var deadlineElapsed: Long = 0L

        fun currentRemainingMillis(): Long {
            return when (state) {
                STATE_RUNNING -> (deadlineElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                STATE_PAUSED -> remainingMillis.coerceAtLeast(0L)
                STATE_ENDED -> 0L
                else -> totalMillis
            }
        }

        fun formatTime(millis: Long): String {
            val totalSec = ((millis + 999L) / 1000L).coerceAtLeast(0L)
            val m = totalSec / 60L
            val s = totalSec % 60L
            return "%02d:%02d".format(m, s)
        }

        fun sendAction(context: Context, action: String, durationMs: Long? = null) {
            val i = Intent(context, GlyphTimerService::class.java).setAction(action)
            if (durationMs != null) i.putExtra(EXTRA_DURATION_MS, durationMs)
            if (action == ACTION_START || action == ACTION_RESUME) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }

        fun broadcastWidgetRefresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            listOf(
                GlyphTimerWidget2x2Provider::class.java,
                GlyphTimerWidget2x1Provider::class.java,
            ).forEach { cls ->
                val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, cls).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }
    }
}
