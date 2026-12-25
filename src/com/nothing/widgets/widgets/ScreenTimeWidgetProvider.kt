/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.app.usage.UsageStatsManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Paint
import android.graphics.RectF
import com.nothing.widgets.service.AwayTimeTracker
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.AppIntentResolver
import java.util.Calendar
import kotlin.math.min

/**
 * 1:1 Nothing OS 5.0 Screen Time widget (UsageStatsManager + dot-matrix bar + NType82).
 * Tapping opens Google Digital Wellbeing or Usage Access settings.
 */
class ScreenTimeWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            3400 + appWidgetId,
            AppIntentResolver.digitalWellbeingIntent(context),
        )
        val screenMs = queryTodayScreenTimeMillis(context)

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(
                canvas,
                RectF(0f, 0f, w.toFloat(), h.toFloat()),
                minSide * 0.16f,
                palette,
            )

            val pad = minSide * 0.10f
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.085f
            }
            canvas.drawText("SCREEN TIME", pad, pad + titlePaint.textSize, titlePaint)

            // 12-dot progress bar (target 6h = 100%)
            val frac = (screenMs / (6f * 3_600_000f)).coerceIn(0f, 1f)
            val dots = 12
            val filled = (frac * dots).toInt().coerceIn(0, dots)
            val dotR = minSide * 0.024f
            val spanW = w - pad * 2f - dotR * 2f
            val barY = h * 0.48f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            for (i in 0 until dots) {
                val dx = pad + dotR + (spanW * i / (dots - 1))
                dotPaint.color = when {
                    i < filled && frac > 0.8f -> palette.accentRed
                    i < filled -> palette.textPrimary
                    else -> palette.containerTertiary
                }
                canvas.drawCircle(dx, barY, dotR, dotPaint)
            }

            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nTypeRegular(context)
                textSize = minSide * 0.19f
            }
            canvas.drawText(AwayTimeTracker.formatDuration(screenMs), pad, h - pad, valPaint)
        }
    }

    private fun queryTodayScreenTimeMillis(context: Context): Long {
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return 0L
        val cal = Calendar.getInstance()
        val now = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return runCatching {
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, now)
            stats?.sumOf { it.totalTimeInForeground } ?: 0L
        }.getOrDefault(0L)
    }
}
