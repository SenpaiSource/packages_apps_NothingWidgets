/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.RectF
import android.provider.CalendarContract
import android.text.TextUtils
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.AppIntentResolver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/**
 * 1:1 Nothing OS 5.0 Quick Look / Date widget showing day, date, and next calendar event.
 * Tapping opens Google Calendar / AOSP Calendar.
 */
class QuickLookWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 250
    override val defaultHeightDp = 90

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            3300 + appWidgetId,
            AppIntentResolver.calendarIntent(context),
        )
        val now = Date()
        val dayStr = SimpleDateFormat("EEEE", Locale.getDefault()).format(now).uppercase()
        val dateStr = SimpleDateFormat("d MMMM", Locale.getDefault()).format(now)
        val nextEvent = queryNextEvent(context)

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(
                canvas,
                RectF(0f, 0f, w.toFloat(), h.toFloat()),
                minSide * 0.22f,
                palette,
            )

            val padH = minSide * 0.16f
            val padV = minSide * 0.14f

            val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.accentRed
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.14f
            }
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nTypeHeadline(context)
                textSize = minSide * 0.24f
            }
            val eventPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.135f
            }

            val maxW = (w - padH * 2f).coerceAtLeast(40f)
            val clippedDate = TextUtils.ellipsize(
                dateStr,
                android.text.TextPaint(datePaint),
                maxW,
                TextUtils.TruncateAt.END,
            ).toString()
            canvas.drawText(dayStr, padH, padV + dayPaint.textSize, dayPaint)
            canvas.drawText(clippedDate, padH, padV + dayPaint.textSize + datePaint.textSize * 1.15f, datePaint)

            val eventLabel = nextEvent ?: "No upcoming events"
            val clipped = TextUtils.ellipsize(
                eventLabel,
                android.text.TextPaint(eventPaint),
                maxW,
                TextUtils.TruncateAt.END,
            ).toString()
            canvas.drawText(clipped, padH, h - padV, eventPaint)
        }
    }

    private fun queryNextEvent(context: Context): String? {
        if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val now = System.currentTimeMillis()
        val end = now + 24L * 60 * 60 * 1000
        return runCatching {
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                .appendPath(now.toString())
                .appendPath(end.toString())
                .build()
            context.contentResolver.query(
                uri,
                arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN),
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                if (c.moveToFirst()) {
                    val title = c.getString(0) ?: return@use null
                    val begin = c.getLong(1)
                    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(begin))
                    "$time · $title"
                } else {
                    null
                }
            }
        }.getOrNull()
    }
}
