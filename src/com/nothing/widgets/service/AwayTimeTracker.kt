/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.service

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import java.util.Calendar
import kotlin.math.max

data class AwayTimeSummary(
    val totalAwayMillis: Long,
    val longestSessionMillis: Long,
    val nowFraction: Float,
    /** Normalized [start, end] pairs in 0f..1f across the 24-hour day. */
    val awayIntervals: List<Pair<Float, Float>>,
)

/**
 * Computes today's phone-away (screen-off) intervals directly from UsageEvents
 * (SCREEN_NON_INTERACTIVE -> SCREEN_INTERACTIVE) so it works on all AOSP devices
 * without any Nothing-only background daemon.
 */
object AwayTimeTracker {
    private const val DAY_MS = 24f * 60f * 60f * 1000f

    fun queryToday(context: Context): AwayTimeSummary {
        val cal = Calendar.getInstance()
        val now = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val dayStart = cal.timeInMillis
        val nowFraction = ((now - dayStart) / DAY_MS).coerceIn(0.01f, 1f)

        val usm = context.getSystemService(UsageStatsManager::class.java)
            ?: return AwayTimeSummary(0L, 0L, nowFraction, emptyList())

        val intervals = mutableListOf<Pair<Float, Float>>()
        var totalAway = 0L
        var longest = 0L

        runCatching {
            val events = usm.queryEvents(dayStart, now)
            val event = UsageEvents.Event()
            var awayStart = dayStart
            var isAway = true // Assume phone was idle at midnight until first wake

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                when (event.eventType) {
                    UsageEvents.Event.SCREEN_INTERACTIVE -> {
                        if (isAway && event.timeStamp > awayStart) {
                            val dur = event.timeStamp - awayStart
                            if (dur >= 60_000L) { // Ignore brief <1m flickers
                                totalAway += dur
                                longest = max(longest, dur)
                                intervals.add(
                                    ((awayStart - dayStart) / DAY_MS).coerceIn(0f, 1f) to
                                        ((event.timeStamp - dayStart) / DAY_MS).coerceIn(0f, 1f),
                                )
                            }
                        }
                        isAway = false
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                        if (!isAway) {
                            awayStart = event.timeStamp
                            isAway = true
                        }
                    }
                }
            }
            if (isAway && now > awayStart) {
                val dur = now - awayStart
                if (dur >= 60_000L) {
                    totalAway += dur
                    longest = max(longest, dur)
                    intervals.add(
                        ((awayStart - dayStart) / DAY_MS).coerceIn(0f, 1f) to nowFraction,
                    )
                }
            }
        }

        return AwayTimeSummary(
            totalAwayMillis = totalAway,
            longestSessionMillis = longest,
            nowFraction = nowFraction,
            awayIntervals = intervals,
        )
    }

    fun formatDuration(millis: Long): String {
        val totalMin = (millis / 60_000L).coerceAtLeast(0L)
        val hours = totalMin / 60L
        val mins = totalMin % 60L
        return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
    }
}
