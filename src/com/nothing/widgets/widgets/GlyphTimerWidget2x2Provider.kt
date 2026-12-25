/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.nothing.widgets.service.GlyphTimerService
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.GlyphTimerActivity
import com.nothing.widgets.util.AppIntentResolver
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 1:1 port of Nothing OS 5.0 Glyph Timer 2x2 widget (30-tick dial, yellow handle dot, GeistMono countdown).
 */
class GlyphTimerWidget2x2Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val state = GlyphTimerService.state
        val total = GlyphTimerService.totalMillis.coerceAtLeast(1000L)
        val remaining = GlyphTimerService.currentRemainingMillis()

        val click = if (state == GlyphTimerService.STATE_ENDED) {
            AppIntentResolver.pendingBroadcast(
                context,
                2300 + appWidgetId,
                Intent(context, GlyphTimerWidget2x2Provider::class.java).setAction(ACTION_STOP_TIMER),
            )
        } else {
            AppIntentResolver.pendingActivity(
                context,
                2300 + appWidgetId,
                Intent(context, GlyphTimerActivity::class.java),
            )
        }

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = minSide * 0.16f
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)

            val cx = w / 2f
            val cy = h / 2f
            val dialSize = minSide * 0.84f
            val outerR = dialSize / 2f

            // Exact GlyphTimerDialView.onDraw proportions (30 ticks, 12 deg each, -90 deg start)
            val tickSelectedLen = dialSize * (12f / 156f)
            val tickUnselectedLen = dialSize * (6f / 156f)
            val tickStroke = (dialSize * (1.8f / 156f)).coerceAtLeast(2f)
            val handleR = dialSize * (8f / 156f)
            val handleOrbitR = outerR - tickSelectedLen - handleR - dialSize * (6f / 156f)

            val dialMax = if (total > 60_000L) 3_600_000f else 60_000f
            val fraction = (remaining / dialMax).coerceIn(0f, 1f)
            val sweepDeg = fraction * 360.0

            val selectedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                strokeWidth = tickStroke
                strokeCap = Paint.Cap.SQUARE
            }
            val unselectedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textTertiary
                strokeWidth = tickStroke
                strokeCap = Paint.Cap.SQUARE
            }

            for (i in 0 until 30) {
                val deg = i * 12.0
                val active = sweepDeg > 0.0 && deg <= sweepDeg
                val innerR = outerR - if (active) tickSelectedLen else tickUnselectedLen
                val rad = Math.toRadians(deg - 90.0)
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                canvas.drawLine(
                    cx + cosA * innerR,
                    cy + sinA * innerR,
                    cx + cosA * outerR,
                    cy + sinA * outerR,
                    if (active) selectedPaint else unselectedPaint,
                )
            }

            // Accent handle dot (Nothing yellow when running/idle, muted when paused/ended)
            val dotAngleRad = Math.toRadians(sweepDeg - 90.0)
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = if (state == GlyphTimerService.STATE_PAUSED || state == GlyphTimerService.STATE_ENDED) {
                    palette.textSecondary
                } else {
                    palette.accentYellow
                }
            }
            canvas.drawCircle(
                cx + cos(dotAngleRad).toFloat() * handleOrbitR,
                cy + sin(dotAngleRad).toFloat() * handleOrbitR,
                handleR * 0.72f,
                dotPaint,
            )

            // Center GeistMono countdown
            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (state == GlyphTimerService.STATE_ENDED) palette.accentRed else palette.textPrimary
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.165f
                textAlign = Paint.Align.CENTER
            }
            val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.075f
                textAlign = Paint.Align.CENTER
            }

            val timeText = GlyphTimerService.formatTime(remaining)
            val statusText = when (state) {
                GlyphTimerService.STATE_RUNNING -> "RUNNING"
                GlyphTimerService.STATE_PAUSED -> "PAUSED"
                GlyphTimerService.STATE_ENDED -> "TAP TO STOP"
                else -> "TIMER"
            }

            val fm = timePaint.fontMetrics
            val textBaseY = cy - (fm.ascent + fm.descent) / 2f - minSide * 0.02f
            canvas.drawText(timeText, cx, textBaseY, timePaint)
            canvas.drawText(statusText, cx, textBaseY + minSide * 0.11f, statusPaint)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_STOP_TIMER) {
            GlyphTimerService.sendAction(context, GlyphTimerService.ACTION_STOP)
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_STOP_TIMER = "com.nothing.widgets.ACTION_STOP_GLYPH_TIMER"
    }
}
