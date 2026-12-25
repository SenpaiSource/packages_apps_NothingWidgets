/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.RectF
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.PedometerConfigActivity
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 1:1 Nothing OS 5.0 Pedometer widget with dot-matrix arc progress and NType82 step count.
 */
class PedometerWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val steps = WidgetPrefs.getTodaySteps(context)
        val goal = WidgetPrefs.getStepGoal(context).coerceAtLeast(1)
        val frac = (steps.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
        val click = AppIntentResolver.pendingActivity(
            context,
            3500 + appWidgetId,
            Intent(context, PedometerConfigActivity::class.java),
        )

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(
                canvas,
                RectF(0f, 0f, w.toFloat(), h.toFloat()),
                minSide * 0.16f,
                palette,
            )

            // 20-dot semicircular arc progress
            val cx = w / 2f
            val cy = h * 0.56f
            val arcR = minSide * 0.34f
            val dotR = minSide * 0.021f
            val dotCount = 19
            val filled = (frac * dotCount).toInt()
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            for (i in 0 until dotCount) {
                val deg = 180.0 + (i * 180.0 / (dotCount - 1))
                val rad = Math.toRadians(deg)
                dotPaint.color = when {
                    i < filled && frac >= 1f -> palette.accentRed
                    i < filled -> palette.textPrimary
                    else -> palette.containerTertiary
                }
                canvas.drawCircle(
                    cx + cos(rad).toFloat() * arcR,
                    cy + sin(rad).toFloat() * arcR,
                    dotR,
                    dotPaint,
                )
            }

            val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.18f
                textAlign = Paint.Align.CENTER
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.08f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("%,d".format(steps), cx, cy + minSide * 0.06f, countPaint)
            canvas.drawText("STEPS / %,d".format(goal), cx, h - minSide * 0.11f, subPaint)
        }
    }
}
