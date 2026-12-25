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
import com.nothing.widgets.service.GlyphTimerService
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.GlyphTimerActivity
import com.nothing.widgets.util.AppIntentResolver
import kotlin.math.min

/**
 * 1:1 compact 2x1 Glyph Timer pill widget.
 */
class GlyphTimerWidget2x1Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val state = GlyphTimerService.state
        val total = GlyphTimerService.totalMillis.coerceAtLeast(1000L)
        val remaining = GlyphTimerService.currentRemainingMillis()
        val click = AppIntentResolver.pendingActivity(
            context,
            2400 + appWidgetId,
            Intent(context, GlyphTimerActivity::class.java),
        )

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = min(h * 0.48f, minSide * 0.46f)
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)

            val padH = minSide * 0.24f
            val dotR = minSide * 0.09f
            val dotCx = padH + dotR
            val dotCy = h * 0.44f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = when (state) {
                    GlyphTimerService.STATE_RUNNING -> palette.accentYellow
                    GlyphTimerService.STATE_ENDED -> palette.accentRed
                    else -> palette.textSecondary
                }
            }
            canvas.drawCircle(dotCx, dotCy, dotR, dotPaint)

            val timeText = GlyphTimerService.formatTime(remaining)
            val textX = dotCx + dotR * 2.2f
            val maxTextW = (w - textX - padH).coerceAtLeast(30f)
            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.31f
            }
            val measured = timePaint.measureText(timeText)
            if (measured > maxTextW && measured > 0f) {
                timePaint.textSize *= maxTextW / measured
            }
            val fm = timePaint.fontMetrics
            val baseY = dotCy - (fm.ascent + fm.descent) / 2f
            canvas.drawText(timeText, textX, baseY, timePaint)

            // Progress bar aligned cleanly across bottom width
            val frac = (remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val barLeft = padH
            val barRight = w - padH
            val barY = h - minSide * 0.19f
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = (minSide * 0.036f).coerceAtLeast(3f)
                strokeCap = Paint.Cap.ROUND
            }
            barPaint.color = palette.containerTertiary
            canvas.drawLine(barLeft, barY, barRight, barY, barPaint)
            barPaint.color = if (state == GlyphTimerService.STATE_ENDED) palette.accentRed else palette.accentYellow
            canvas.drawLine(barLeft, barY, barLeft + (barRight - barLeft) * frac, barY, barPaint)
        }
    }
}
