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
import com.nothing.widgets.ui.CountdownConfigActivity
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs
import kotlin.math.ceil
import kotlin.math.min

/**
 * 1:1 Nothing OS 5.0 Countdown widget (NDot-55 days remaining + NType82 title).
 */
class CountdownWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 170
    override val defaultHeightDp = 170

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val title = WidgetPrefs.getCountdownTitle(context, appWidgetId)
        val target = WidgetPrefs.getCountdownTargetMillis(context, appWidgetId)
        val diffMs = (target - System.currentTimeMillis()).coerceAtLeast(0L)
        val daysLeft = ceil(diffMs / (24.0 * 60 * 60 * 1000)).toInt()

        val click = AppIntentResolver.pendingActivity(
            context,
            3800 + appWidgetId,
            Intent(context, CountdownConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(
                canvas,
                RectF(0f, 0f, w.toFloat(), h.toFloat()),
                minSide * 0.16f,
                palette,
            )

            val pad = minSide * 0.11f
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.accentRed
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.095f
            }
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.34f
            }
            val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.09f
            }

            canvas.drawText(title.uppercase().take(14), pad, pad + titlePaint.textSize, titlePaint)
            canvas.drawText(daysLeft.toString(), pad, h * 0.68f, numPaint)
            canvas.drawText(if (daysLeft == 1) "DAY LEFT" else "DAYS LEFT", pad, h - pad, unitPaint)
        }
    }
}
