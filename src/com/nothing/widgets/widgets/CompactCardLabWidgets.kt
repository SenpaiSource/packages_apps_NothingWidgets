/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.BatteryManager
import android.provider.CalendarContract
import android.text.TextUtils
import com.nothing.widgets.service.AwayTimeTracker
import com.nothing.widgets.service.GlyphTimerService
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.AwayTimeSettingsActivity
import com.nothing.widgets.ui.CollectorConfigActivity
import com.nothing.widgets.ui.GlyphTimerActivity
import com.nothing.widgets.ui.PhotoConfigActivity
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class AwayTimeWidget1x1Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 50
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val summary = AwayTimeTracker.queryToday(context)
        val colorMode = WidgetPrefs.getAwayColorMode(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            5100 + appWidgetId,
            Intent(context, AwayTimeSettingsActivity::class.java),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val r = minSide / 2f
            NothingTheme.drawCardBackground(canvas, RectF(cx - r, cy - r, cx + r, cy + r), r, palette, circle = true)

            val accent = if (colorMode == "classic_red") palette.accentRed else palette.accentBlue
            val ringR = r * 0.72f
            val frac = (summary.totalAwayMillis / (8f * 3_600_000f)).coerceIn(0f, 1f)
            val dots = 12
            val filled = (frac * dots).toInt().coerceIn(0, dots)
            val dotR = minSide * 0.042f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            for (i in 0 until dots) {
                val rad = Math.toRadians(i * (360.0 / dots) - 90.0)
                dotPaint.color = if (i < filled) accent else palette.containerTertiary
                canvas.drawCircle(
                    cx + cos(rad).toFloat() * ringR,
                    cy + sin(rad).toFloat() * ringR,
                    dotR,
                    dotPaint,
                )
            }
            val hrs = summary.totalAwayMillis / 3_600_000L
            val mins = (summary.totalAwayMillis % 3_600_000L) / 60_000L
            val label = if (hrs > 0) "${hrs}h" else "${mins}m"
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.25f
                textAlign = Paint.Align.CENTER
            }
            val fm = valPaint.fontMetrics
            canvas.drawText(label, cx, cy - (fm.ascent + fm.descent) / 2f, valPaint)
        }
    }
}

class AwayTimeWidget2x1Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val summary = AwayTimeTracker.queryToday(context)
        val colorMode = WidgetPrefs.getAwayColorMode(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            5150 + appWidgetId,
            Intent(context, AwayTimeSettingsActivity::class.java),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = min(h * 0.48f, minSide * 0.46f)
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)
            val padH = minSide * 0.24f
            val accent = if (colorMode == "classic_red") palette.accentRed else palette.accentBlue
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.16f
            }
            canvas.drawText("AWAY", padH, h * 0.37f, labelPaint)
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nTypeRegular(context)
                textSize = minSide * 0.30f
            }
            canvas.drawText(AwayTimeTracker.formatDuration(summary.totalAwayMillis), padH, h * 0.72f, valPaint)
        }
    }
}

class BatterySmallWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 50
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val click = AppIntentResolver.pendingActivity(
            context,
            5200 + appWidgetId,
            AppIntentResolver.batteryIntent(context),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val r = minSide / 2f
            NothingTheme.drawCardBackground(canvas, RectF(cx - r, cy - r, cx + r, cy + r), r, palette, circle = true)

            val ringR = r * 0.73f
            val dotR = minSide * 0.042f
            val dots = 12
            val filled = ((pct / 100f) * dots).toInt().coerceIn(0, dots)
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            for (i in 0 until dots) {
                val rad = Math.toRadians(i * (360.0 / dots) - 90.0)
                dotPaint.color = when {
                    i < filled && pct <= 20 -> palette.accentRed
                    i < filled && charging -> palette.accentBlue
                    i < filled -> palette.textPrimary
                    else -> palette.containerTertiary
                }
                canvas.drawCircle(
                    cx + cos(rad).toFloat() * ringR,
                    cy + sin(rad).toFloat() * ringR,
                    dotR,
                    dotPaint,
                )
            }
            val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.25f
                textAlign = Paint.Align.CENTER
            }
            val fm = pctPaint.fontMetrics
            canvas.drawText("$pct", cx, cy - (fm.ascent + fm.descent) / 2f, pctPaint)
        }
    }
}

class CollectorCircleWidget2x2Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val uris = WidgetPrefs.getCollectorUris(context, appWidgetId)
        val label = WidgetPrefs.getCollectorLabel(context, appWidgetId)
        val idx = WidgetPrefs.getCollectorIndex(context, appWidgetId).coerceIn(0, (uris.size - 1).coerceAtLeast(0))
        val click = if (uris.size > 1) {
            AppIntentResolver.pendingBroadcast(
                context,
                5300 + appWidgetId,
                Intent(context, CollectorCircleWidget2x2Provider::class.java).apply {
                    action = CollectorWidget2x2Provider.ACTION_NEXT_COLLECTOR
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                },
            )
        } else {
            AppIntentResolver.pendingActivity(
                context,
                5300 + appWidgetId,
                Intent(context, CollectorConfigActivity::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                },
            )
        }
        val bmp = uris.getOrNull(idx)?.let { CollectorWidget2x2Provider.decodeUriSampled(context, it, 512) }
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            CollectorWidget2x2Provider.drawCollectorCard(context, canvas, w, h, palette, "circle", label, bmp, idx, uris.size)
        }
        bmp?.recycle()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == CollectorWidget2x2Provider.ACTION_NEXT_COLLECTOR) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetPrefs.advanceCollectorIndex(context, id)
                updateWidget(context, AppWidgetManager.getInstance(context), id)
            }
            return
        }
        super.onReceive(context, intent)
    }
}

class CollectorOutlineWidget2x2Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val uris = WidgetPrefs.getCollectorUris(context, appWidgetId)
        val label = WidgetPrefs.getCollectorLabel(context, appWidgetId)
        val idx = WidgetPrefs.getCollectorIndex(context, appWidgetId).coerceIn(0, (uris.size - 1).coerceAtLeast(0))
        val click = if (uris.size > 1) {
            AppIntentResolver.pendingBroadcast(
                context,
                5350 + appWidgetId,
                Intent(context, CollectorOutlineWidget2x2Provider::class.java).apply {
                    action = CollectorWidget2x2Provider.ACTION_NEXT_COLLECTOR
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                },
            )
        } else {
            AppIntentResolver.pendingActivity(
                context,
                5350 + appWidgetId,
                Intent(context, CollectorConfigActivity::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                },
            )
        }
        val bmp = uris.getOrNull(idx)?.let { CollectorWidget2x2Provider.decodeUriSampled(context, it, 512) }
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            CollectorWidget2x2Provider.drawCollectorCard(context, canvas, w, h, palette, "outline", label, bmp, idx, uris.size)
        }
        bmp?.recycle()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == CollectorWidget2x2Provider.ACTION_NEXT_COLLECTOR) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetPrefs.advanceCollectorIndex(context, id)
                updateWidget(context, AppWidgetManager.getInstance(context), id)
            }
            return
        }
        super.onReceive(context, intent)
    }
}

class CompassSmallWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 50
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val deg = WidgetPrefs.getCompassDegrees(context)
        val click = AppIntentResolver.pendingBroadcast(
            context,
            5400 + appWidgetId,
            Intent(context, CompassWidgetProvider::class.java).setAction(CompassWidgetProvider.ACTION_SAMPLE_COMPASS),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val r = minSide / 2f
            NothingTheme.drawCardBackground(canvas, RectF(cx - r, cy - r, cx + r, cy + r), r, palette, circle = true)

            val outerR = r * 0.80f
            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
            for (i in 0 until 12) {
                val rad = Math.toRadians(i * 30.0 - deg - 90.0)
                val inner = outerR - if (i % 3 == 0) r * 0.16f else r * 0.08f
                tickPaint.color = if (i == 0) palette.accentRed else if (i % 3 == 0) palette.textPrimary else palette.textTertiary
                tickPaint.strokeWidth = if (i % 3 == 0) minSide * 0.025f else minSide * 0.015f
                canvas.drawLine(
                    cx + cos(rad).toFloat() * inner,
                    cy + sin(rad).toFloat() * inner,
                    cx + cos(rad).toFloat() * outerR,
                    cy + sin(rad).toFloat() * outerR,
                    tickPaint,
                )
            }
            val tri = Path().apply {
                moveTo(cx, cy - r * 0.88f)
                lineTo(cx - minSide * 0.04f, cy - r * 0.72f)
                lineTo(cx + minSide * 0.04f, cy - r * 0.72f)
                close()
            }
            canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentRed })
            val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            val heading = ((deg.roundToInt() % 360) + 360) % 360
            val dir = dirs[((heading + 22.5) / 45.0).toInt() % 8]
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.25f
                textAlign = Paint.Align.CENTER
            }
            val fm = paint.fontMetrics
            canvas.drawText(dir, cx, cy - (fm.ascent + fm.descent) / 2f, paint)
        }
    }
}

class GlyphTimerWidget1x1Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 50
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val state = GlyphTimerService.state
        val total = GlyphTimerService.totalMillis.coerceAtLeast(1000L)
        val remaining = GlyphTimerService.currentRemainingMillis()
        val frac = (remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val click = AppIntentResolver.pendingActivity(
            context,
            5450 + appWidgetId,
            Intent(context, GlyphTimerActivity::class.java),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val r = minSide / 2f
            NothingTheme.drawCardBackground(canvas, RectF(cx - r, cy - r, cx + r, cy + r), r, palette, circle = true)

            val ringR = r * 0.72f
            val dots = 12
            val filled = (frac * dots).toInt().coerceIn(0, dots)
            val accent = if (state == GlyphTimerService.STATE_ENDED) palette.accentRed else palette.accentYellow
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            for (i in 0 until dots) {
                val rad = Math.toRadians(i * (360.0 / dots) - 90.0)
                dotPaint.color = if (i < filled) accent else palette.containerTertiary
                canvas.drawCircle(
                    cx + cos(rad).toFloat() * ringR,
                    cy + sin(rad).toFloat() * ringR,
                    minSide * 0.042f,
                    dotPaint,
                )
            }
            val mins = ((remaining + 59_999L) / 60_000L).coerceAtLeast(0L)
            val secs = (remaining / 1000L).coerceAtLeast(0L)
            val label = if (remaining >= 60_000L) "${mins}m" else "${secs}s"
            val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.25f
                textAlign = Paint.Align.CENTER
            }
            val fm = tPaint.fontMetrics
            canvas.drawText(label, cx, cy - (fm.ascent + fm.descent) / 2f, tPaint)
        }
    }
}

class PhotoCircleWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val uriStr = WidgetPrefs.getPhotoUri(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            5500 + appWidgetId,
            Intent(context, PhotoConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        val bmp = uriStr?.let { CollectorWidget2x2Provider.decodeUriSampled(context, it, 600) }
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            CollectorWidget2x2Provider.drawCollectorCard(
                context,
                canvas,
                w,
                h,
                palette,
                style = "circle",
                label = "PHOTO",
                bmp = bmp,
                index = 0,
                total = if (bmp != null) 1 else 0,
            )
        }
        bmp?.recycle()
    }
}

class QuickLookCardWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            5550 + appWidgetId,
            AppIntentResolver.calendarIntent(context),
        )
        val now = Date()
        val dow = SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase()
        val dayNum = SimpleDateFormat("d", Locale.getDefault()).format(now)
        val month = SimpleDateFormat("MMM", Locale.getDefault()).format(now).uppercase()
        val next = queryNextEventTitle(context)

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), minSide * 0.16f, palette)
            val pad = minSide * 0.11f
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.accentRed
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.095f
            }
            canvas.drawText("$dow · $month", pad, pad + labelPaint.textSize, labelPaint)

            val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nTypeHeadline(context)
                textSize = minSide * 0.34f
            }
            canvas.drawText(dayNum, pad, h * 0.62f, dayPaint)

            val evPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.09f
            }
            val clipped = TextUtils.ellipsize(
                next ?: "No events today",
                android.text.TextPaint(evPaint),
                (w - pad * 2f).coerceAtLeast(30f),
                TextUtils.TruncateAt.END,
            ).toString()
            canvas.drawText(clipped, pad, h - pad, evPaint)
        }
    }

    private fun queryNextEventTitle(context: Context): String? {
        if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val now = System.currentTimeMillis()
        return runCatching {
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                .appendPath(now.toString())
                .appendPath((now + 24L * 3_600_000L).toString())
                .build()
            context.contentResolver.query(
                uri,
                arrayOf(CalendarContract.Instances.TITLE),
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()
    }
}

class WorldClockWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val city = WidgetPrefs.getWorldClockCity(context, appWidgetId)
        val zoneId = WidgetPrefs.getWorldClockZone(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            5600 + appWidgetId,
            AppIntentResolver.clockIntent(context),
        )
        val now = Date()
        val localFmt = SimpleDateFormat("HH:mm", Locale.US)
        val worldFmt = SimpleDateFormat("HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(zoneId)
        }
        val localCity = TimeZone.getDefault().id.substringAfterLast('/').replace('_', ' ').uppercase()
        val diffHours = (TimeZone.getTimeZone(zoneId).getOffset(now.time) -
            TimeZone.getDefault().getOffset(now.time)) / 3_600_000
        val diffStr = if (diffHours >= 0) "+${diffHours}H" else "${diffHours}H"

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), minSide * 0.16f, palette)
            val pad = minSide * 0.11f

            val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.accentRed
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.088f
            }
            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nTypeHeadline(context)
                textSize = minSide * 0.22f
            }
            canvas.drawText(city.take(10), pad, pad + cityPaint.textSize, cityPaint)
            canvas.drawText(worldFmt.format(now), pad, pad + cityPaint.textSize + timePaint.textSize * 1.08f, timePaint)

            val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.containerTertiary
                strokeWidth = 2f
            }
            canvas.drawLine(pad, h * 0.54f, w - pad, h * 0.54f, divPaint)

            val subCityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.075f
            }
            val subTimePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nTypeRegular(context)
                textSize = minSide * 0.17f
            }
            canvas.drawText("${localCity.take(7)} · $diffStr", pad, h * 0.68f, subCityPaint)
            canvas.drawText(localFmt.format(now), pad, h - pad, subTimePaint)
        }
    }
}

class DateWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            5650 + appWidgetId,
            AppIntentResolver.calendarIntent(context),
        )
        val now = Date()
        val dow = SimpleDateFormat("EEEE", Locale.getDefault()).format(now).uppercase()
        val day = SimpleDateFormat("dd", Locale.getDefault()).format(now)
        val monthYear = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(now).uppercase()

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), minSide * 0.16f, palette)
            val cx = w / 2f
            val pad = minSide * 0.11f

            val dowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.accentRed
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.095f
                textAlign = Paint.Align.CENTER
            }
            val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.42f
                textAlign = Paint.Align.CENTER
            }
            val myPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.078f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(dow, cx, pad + dowPaint.textSize, dowPaint)
            val fm = dayPaint.fontMetrics
            canvas.drawText(day, cx, h * 0.54f - (fm.ascent + fm.descent) / 2f, dayPaint)
            canvas.drawText(monthYear, cx, h - pad, myPaint)
        }
    }
}
