/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Paint
import android.graphics.RectF
import android.text.format.DateFormat
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.min

/**
 * 1:1 Nothing OS 5.0 Digital & World Clock widget (NDot-55 + NType82 typography).
 * Tapping opens Google Clock / AOSP DeskClock.
 */
class DigitalClockWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 250
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            3200 + appWidgetId,
            AppIntentResolver.clockIntent(context),
        )
        val is24h = DateFormat.is24HourFormat(context)
        val pattern = if (is24h) "HH:mm" else "h:mm"
        val now = Date()
        val localTime = SimpleDateFormat(pattern, Locale.getDefault()).format(now)
        val localDate = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now).uppercase()

        val worldCity = WidgetPrefs.getWorldClockCity(context, appWidgetId)
        val worldTz = TimeZone.getTimeZone(WidgetPrefs.getWorldClockZone(context, appWidgetId))
        val worldFmt = SimpleDateFormat(pattern, Locale.getDefault()).apply { timeZone = worldTz }
        val worldTime = worldFmt.format(now)

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(
                canvas,
                RectF(0f, 0f, w.toFloat(), h.toFloat()),
                minSide * 0.16f,
                palette,
            )

            val pad = minSide * 0.11f
            val isWide = w > h * 1.4f
            val divX = w * 0.58f
            val leftMaxW = (if (isWide) divX - pad * 1.5f else w - pad * 2f).coerceAtLeast(40f)
            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.36f
            }
            val measuredLocal = timePaint.measureText(localTime)
            if (measuredLocal > leftMaxW && measuredLocal > 0f) {
                timePaint.textSize *= leftMaxW / measuredLocal
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.095f
            }

            canvas.drawText(localDate, pad, pad + subPaint.textSize, subPaint)
            canvas.drawText(localTime, pad, h - pad - minSide * 0.04f, timePaint)

            if (isWide) {
                // World clock column on the right
                val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.containerTertiary
                    strokeWidth = 2f
                }
                canvas.drawLine(divX, pad, divX, h - pad, divPaint)

                val rightX = divX + pad * 0.8f
                val rightMaxW = (w - rightX - pad).coerceAtLeast(40f)
                val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.accentRed
                    typeface = NothingFonts.nDot57(context)
                    textSize = minSide * 0.09f
                }
                val worldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textPrimary
                    typeface = NothingFonts.nTypeRegular(context)
                    textSize = minSide * 0.24f
                }
                val measuredWorld = worldPaint.measureText(worldTime)
                if (measuredWorld > rightMaxW && measuredWorld > 0f) {
                    worldPaint.textSize *= rightMaxW / measuredWorld
                }
                canvas.drawText(worldCity.uppercase(), rightX, pad + cityPaint.textSize, cityPaint)
                canvas.drawText(worldTime, rightX, h - pad - minSide * 0.06f, worldPaint)
            }
        }
    }
}
