/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.app.usage.UsageStatsManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.RectF
import com.nothing.widgets.service.AwayTimeTracker
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.PedometerConfigActivity
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs
import java.util.Calendar
import kotlin.math.min

private fun queryTodayScreenMs(context: Context): Long {
    val usm = context.getSystemService(UsageStatsManager::class.java) ?: return 0L
    val cal = Calendar.getInstance()
    val now = cal.timeInMillis
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return runCatching {
        usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, now)
            ?.sumOf { it.totalTimeInForeground } ?: 0L
    }.getOrDefault(0L)
}

class PedometerDailyCountWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val steps = WidgetPrefs.getTodaySteps(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            5700 + appWidgetId,
            Intent(context, PedometerConfigActivity::class.java),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = min(h * 0.48f, minSide * 0.46f)
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)
            val padH = minSide * 0.24f
            val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.16f
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.34f
            }
            canvas.drawText("STEPS", padH, h * 0.36f, lbl)
            canvas.drawText("%,d".format(steps), padH, h * 0.74f, valPaint)
        }
    }
}

class PedometerProgressWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val steps = WidgetPrefs.getTodaySteps(context)
        val goal = WidgetPrefs.getStepGoal(context).coerceAtLeast(1)
        val frac = (steps.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
        val pct = (frac * 100f).toInt()
        val click = AppIntentResolver.pendingActivity(
            context,
            5750 + appWidgetId,
            Intent(context, PedometerConfigActivity::class.java),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = min(h * 0.48f, minSide * 0.46f)
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)
            val padH = minSide * 0.24f
            val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.22f
            }
            canvas.drawText("$pct%", padH, h * 0.40f, topPaint)
            val goalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.17f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("%,d / %,d".format(steps, goal), w - padH, h * 0.40f, goalPaint)

            val dots = 16
            val filled = (frac * dots).toInt().coerceIn(0, dots)
            val dotR = (minSide * 0.048f).coerceAtLeast(2.5f)
            val span = (w - padH * 2f - dotR * 2f).coerceAtLeast(10f)
            val y = h * 0.68f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            for (i in 0 until dots) {
                dotPaint.color = when {
                    i < filled && frac >= 1f -> palette.accentRed
                    i < filled -> palette.textPrimary
                    else -> palette.containerTertiary
                }
                canvas.drawCircle(padH + dotR + span * i / (dots - 1), y, dotR, dotPaint)
            }
        }
    }
}

class PedometerWeeklyStreakWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val steps = WidgetPrefs.getTodaySteps(context)
        val goal = WidgetPrefs.getStepGoal(context).coerceAtLeast(1)
        val reachedToday = steps >= goal
        val todayDow = (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0..Sun=6
        val click = AppIntentResolver.pendingActivity(
            context,
            5800 + appWidgetId,
            Intent(context, PedometerConfigActivity::class.java),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = min(h * 0.48f, minSide * 0.46f)
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)
            val padH = minSide * 0.24f
            val letters = arrayOf("M", "T", "W", "T", "F", "S", "S")
            val span = (w - padH * 2f).coerceAtLeast(10f)
            val stepX = span / 6f
            val dotR = minSide * 0.085f
            val cy = h * 0.42f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.16f
                textAlign = Paint.Align.CENTER
            }
            for (i in 0 until 7) {
                val cx = padH + i * stepX
                val active = i == todayDow && reachedToday
                val isToday = i == todayDow
                dotPaint.color = when {
                    active -> palette.accentRed
                    isToday -> palette.textPrimary
                    else -> palette.containerTertiary
                }
                canvas.drawCircle(cx, cy, dotR, dotPaint)
                lblPaint.color = if (isToday) palette.textPrimary else palette.textSecondary
                canvas.drawText(letters[i], cx, h * 0.78f, lblPaint)
            }
        }
    }
}

class ScreenTimeDurationWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val screenMs = queryTodayScreenMs(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            5850 + appWidgetId,
            AppIntentResolver.digitalWellbeingIntent(context),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = min(h * 0.48f, minSide * 0.46f)
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)
            val padH = minSide * 0.24f
            val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.15f
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nTypeRegular(context)
                textSize = minSide * 0.30f
            }
            canvas.drawText("SCREEN TIME", padH, h * 0.37f, lbl)
            canvas.drawText(AwayTimeTracker.formatDuration(screenMs), padH, h * 0.73f, valPaint)
        }
    }
}

class ScreenTimeExpressionWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 50
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val screenMs = queryTodayScreenMs(context)
        val hours = screenMs / 3_600_000f
        val click = AppIntentResolver.pendingActivity(
            context,
            5900 + appWidgetId,
            AppIntentResolver.digitalWellbeingIntent(context),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val r = minSide / 2f
            NothingTheme.drawCardBackground(canvas, RectF(cx - r, cy - r, cx + r, cy + r), r, palette, circle = true)

            val moodColor = if (hours >= 5f) palette.accentRed else palette.textPrimary
            val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = moodColor
                style = Paint.Style.FILL
            }
            val eyeR = minSide * 0.068f
            val eyeY = cy - r * 0.18f
            canvas.drawCircle(cx - r * 0.24f, eyeY, eyeR, eyePaint)
            canvas.drawCircle(cx + r * 0.24f, eyeY, eyeR, eyePaint)

            // Dot-matrix mouth: smile (<3h), neutral (3-5h), frown (>=5h)
            val mouthDots = 5
            val span = r * 0.62f
            val baseY = cy + r * 0.24f
            for (i in 0 until mouthDots) {
                val t = (i / (mouthDots - 1f)) * 2f - 1f // -1..1
                val curve = when {
                    hours < 3f -> (1f - t * t) * r * 0.15f
                    hours < 5f -> 0f
                    else -> -(1f - t * t) * r * 0.14f
                }
                canvas.drawCircle(
                    cx + t * span * 0.5f,
                    baseY + curve,
                    minSide * 0.042f,
                    eyePaint,
                )
            }
        }
    }
}

class ScreenTimeShapeWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val screenMs = queryTodayScreenMs(context)
        val frac = (screenMs / (6f * 3_600_000f)).coerceIn(0f, 1f)
        val click = AppIntentResolver.pendingActivity(
            context,
            5950 + appWidgetId,
            AppIntentResolver.digitalWellbeingIntent(context),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = min(h * 0.48f, minSide * 0.46f)
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)
            val padH = minSide * 0.22f
            val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.15f
            }
            canvas.drawText("USAGE", padH, h * 0.36f, lbl)
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (frac > 0.8f) palette.accentRed else palette.textPrimary
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.20f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("${(frac * 100).toInt()}%", w - padH, h * 0.36f, valPaint)

            // Horizontal pill usage bar with rounded cap
            val barH = minSide * 0.22f
            val barTop = h * 0.52f
            val barRect = RectF(padH, barTop, w - padH, barTop + barH)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            paint.color = palette.containerTertiary
            canvas.drawRoundRect(barRect, barH / 2f, barH / 2f, paint)
            val fillW = (barRect.width() * frac).coerceAtLeast(barH)
            paint.color = if (frac > 0.8f) palette.accentRed else palette.textPrimary
            canvas.drawRoundRect(
                RectF(barRect.left, barRect.top, barRect.left + fillW, barRect.bottom),
                barH / 2f,
                barH / 2f,
                paint,
            )
        }
    }
}
