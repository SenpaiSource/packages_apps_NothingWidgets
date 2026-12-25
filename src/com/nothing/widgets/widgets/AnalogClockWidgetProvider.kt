/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Paint
import android.graphics.RectF
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.AppIntentResolver
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 1:1 Nothing OS 5.0 Analog Clock widget (circle dial, 12 major + 48 minor ticks, Nothing Red accent pip).
 * Tapping opens Google Clock / AOSP DeskClock.
 */
class AnalogClockWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            3100 + appWidgetId,
            AppIntentResolver.clockIntent(context),
        )
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR)
        val minute = cal.get(Calendar.MINUTE)

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val r = minSide / 2f
            NothingTheme.drawCardBackground(
                canvas,
                RectF(cx - r, cy - r, cx + r, cy + r),
                r,
                palette,
                circle = true,
            )

            // 60 tick dial (major at every 5, minor in between)
            val outerR = r * 0.86f
            val majorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                strokeWidth = (minSide * 0.015f).coerceAtLeast(2.5f)
                strokeCap = Paint.Cap.ROUND
            }
            val minorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textTertiary
                strokeWidth = (minSide * 0.009f).coerceAtLeast(1.5f)
                strokeCap = Paint.Cap.ROUND
            }
            for (i in 0 until 60) {
                val rad = Math.toRadians(i * 6.0 - 90.0)
                val isMajor = i % 5 == 0
                val inner = outerR - if (isMajor) r * 0.11f else r * 0.055f
                canvas.drawLine(
                    cx + cos(rad).toFloat() * inner,
                    cy + sin(rad).toFloat() * inner,
                    cx + cos(rad).toFloat() * outerR,
                    cy + sin(rad).toFloat() * outerR,
                    if (isMajor) majorPaint else minorPaint,
                )
            }

            // Hour hand
            val hourAngle = Math.toRadians((hour + minute / 60.0) * 30.0 - 90.0)
            val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                strokeCap = Paint.Cap.ROUND
                strokeWidth = minSide * 0.042f
            }
            canvas.drawLine(
                cx,
                cy,
                cx + cos(hourAngle).toFloat() * (r * 0.44f),
                cy + sin(hourAngle).toFloat() * (r * 0.44f),
                handPaint,
            )

            // Minute hand
            val minAngle = Math.toRadians(minute * 6.0 - 90.0)
            handPaint.strokeWidth = minSide * 0.028f
            canvas.drawLine(
                cx,
                cy,
                cx + cos(minAngle).toFloat() * (r * 0.66f),
                cy + sin(minAngle).toFloat() * (r * 0.66f),
                handPaint,
            )

            // Signature Nothing Red center pivot
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = palette.accentRed
            }
            canvas.drawCircle(cx, cy, minSide * 0.036f, dotPaint)
        }
    }
}
