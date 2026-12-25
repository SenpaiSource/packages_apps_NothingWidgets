/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.nothing.widgets.service.WeatherRepository
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingPalette
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.WeatherWidgetConfigActivity
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private fun drawDotTemp(
    context: Context,
    canvas: Canvas,
    temp: Int,
    x: Float,
    y: Float,
    textSize: Float,
    color: Int,
    centered: Boolean = false,
) {
    val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        typeface = NothingFonts.nDot55(context)
        this.textSize = textSize
        textAlign = if (centered) Paint.Align.CENTER else Paint.Align.LEFT
    }
    val txt = "$temp"
    val w = numPaint.measureText(txt)
    val startX = if (centered) x - textSize * 0.08f else x
    canvas.drawText(txt, startX, y, numPaint)
    val degX = (if (centered) startX + w / 2f else startX + w) + textSize * 0.14f
    val degY = y - textSize * 0.60f
    val degR = (textSize * 0.095f).coerceAtLeast(3f)
    canvas.drawCircle(degX, degY, degR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = (textSize * 0.055f).coerceAtLeast(2f)
    })
}

private fun drawWeatherIcon(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    r: Float,
    code: Int,
    palette: NothingPalette,
) {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = (r * 0.14f).coerceAtLeast(2f)
    }
    when {
        code == 0 -> {
            fill.color = palette.accentRed
            canvas.drawCircle(cx, cy, r * 0.56f, fill)
        }
        code in 1..3 -> {
            fill.color = palette.accentRed
            canvas.drawCircle(cx + r * 0.25f, cy - r * 0.22f, r * 0.30f, fill)
            fill.color = palette.textPrimary
            canvas.drawCircle(cx - r * 0.22f, cy + r * 0.12f, r * 0.28f, fill)
            canvas.drawCircle(cx + r * 0.12f, cy + r * 0.16f, r * 0.26f, fill)
            canvas.drawRoundRect(
                RectF(cx - r * 0.45f, cy + r * 0.10f, cx + r * 0.38f, cy + r * 0.42f),
                r * 0.16f, r * 0.16f, fill,
            )
        }
        code in 51..67 || code in 80..82 || code >= 95 -> {
            fill.color = palette.textPrimary
            canvas.drawCircle(cx - r * 0.20f, cy - r * 0.08f, r * 0.26f, fill)
            canvas.drawCircle(cx + r * 0.15f, cy - r * 0.04f, r * 0.24f, fill)
            canvas.drawRoundRect(
                RectF(cx - r * 0.42f, cy - r * 0.10f, cx + r * 0.36f, cy + r * 0.20f),
                r * 0.14f, r * 0.14f, fill,
            )
            stroke.color = if (code >= 95) palette.accentRed else palette.accentBlue
            for (i in -1..1) {
                val dx = cx + i * r * 0.24f
                canvas.drawLine(dx, cy + r * 0.32f, dx - r * 0.08f, cy + r * 0.56f, stroke)
            }
        }
        else -> {
            // Fog / snow / mist lines
            stroke.color = palette.textPrimary
            for (i in -1..1) {
                val y = cy + i * r * 0.28f
                canvas.drawLine(cx - r * 0.48f, y, cx + r * 0.48f, y, stroke)
            }
        }
    }
}

/**
 * 1:1 Nothing OS 5.0 Sunrise & Sunset wave pill widget (2x1) matching the screenshot exactly:
 * - Pill-shaped frosted Lucent card
 * - Mono sunrise/sunset timestamps top-left / top-right
 * - Dotted horizontal horizon line
 * - Smooth cosine solar curve transitioning from dark/active to pale/dim
 * - Coral-red sun marker dot with crisp white border halo
 */
class WeatherSunsetWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        WeatherRepository.refreshAsync(context)
        val palette = NothingTheme.resolve(context, appWidgetId)
        val snap = WeatherRepository.load(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            6100 + appWidgetId,
            Intent(context, WeatherWidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = min(h * 0.48f, minSide * 0.49f)
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)

            val padH = w * 0.14f
            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.175f
            }
            val riseStr = WeatherRepository.formatMinutes(snap.sunriseMinutes)
            val setStr = WeatherRepository.formatMinutes(snap.sunsetMinutes)
            canvas.drawText(riseStr, padH, h * 0.29f, timePaint)
            timePaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(setStr, w - padH, h * 0.29f, timePaint)

            // Dotted horizon line
            val horizonY = h * 0.56f
            val horizonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                alpha = (if (palette.isDark) 130 else 150)
                style = Paint.Style.STROKE
                strokeWidth = (minSide * 0.012f).coerceAtLeast(1.8f)
                pathEffect = DashPathEffect(floatArrayOf(4f, 6f), 0f)
            }
            canvas.drawLine(padH, horizonY, w - padH, horizonY, horizonPaint)

            // Full 2*PI cosine wave from trough -> sunrise -> noon peak -> sunset -> trough
            val curveLeft = padH
            val curveRight = w - padH
            val curveW = (curveRight - curveLeft).coerceAtLeast(1f)
            val amp = h * 0.22f
            val wavePath = Path()
            val steps = 72
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = curveLeft + curveW * t
                val y = horizonY + cos(t * 2.0 * PI).toFloat() * amp
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }

            val dayStart = snap.sunriseMinutes
            val dayEnd = snap.sunsetMinutes.coerceAtLeast(dayStart + 60)
            val nowMin = WeatherRepository.currentMinutes()
            // Map day [sunrise..sunset] -> t in [0.25..0.75] on cosine wave
            val sunT = when {
                nowMin in dayStart..dayEnd ->
                    0.25f + 0.50f * ((nowMin - dayStart).toFloat() / (dayEnd - dayStart).toFloat())
                nowMin < dayStart ->
                    (0.25f * (nowMin.toFloat() / dayStart.coerceAtLeast(1))).coerceIn(0f, 0.25f)
                else ->
                    (0.75f + 0.25f * ((nowMin - dayEnd).toFloat() / (1440 - dayEnd).coerceAtLeast(1))).coerceIn(0.75f, 1f)
            }
            val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeWidth = (minSide * 0.020f).coerceAtLeast(2.8f)
                shader = LinearGradient(
                    curveLeft, 0f, curveRight, 0f,
                    intArrayOf(palette.textTertiary, palette.textPrimary, palette.textPrimary, palette.textTertiary),
                    floatArrayOf(0f, 0.25f, 0.72f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawPath(wavePath, wavePaint)

            // Sun position dot with crisp white halo (matches Nothing OS 5.0 exactly)
            val sunX = curveLeft + curveW * sunT
            val sunY = horizonY + cos(sunT * 2.0 * PI).toFloat() * amp
            val dotR = minSide * 0.072f
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFF4F6FA.toInt()
                style = Paint.Style.FILL
            }
            canvas.drawCircle(sunX, sunY, dotR + (minSide * 0.018f).coerceAtLeast(2.2f), haloPaint)
            val sunColor = if (nowMin in dayStart..dayEnd) 0xFFE86A7A.toInt() else palette.textSecondary
            canvas.drawCircle(sunX, sunY, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sunColor })
        }
    }
}

class WeatherAirQualityWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        WeatherRepository.refreshAsync(context)
        val palette = NothingTheme.resolve(context, appWidgetId)
        val snap = WeatherRepository.load(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            6150 + appWidgetId,
            Intent(context, WeatherWidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = min(h * 0.48f, minSide * 0.49f)
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)
            val padH = w * 0.13f

            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.145f
            }
            canvas.drawText("AQI · ${snap.aqiLabel.uppercase()}", padH, h * 0.34f, lblPaint)

            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.30f
            }
            canvas.drawText("${snap.aqi}", padH, h * 0.72f, valPaint)

            // Mini 8-dot quality bar on right
            val frac = (snap.aqi / 200f).coerceIn(0f, 1f)
            val dots = 8
            val active = (frac * dots).toInt().coerceIn(1, dots)
            val barRight = w - padH
            val barLeft = barRight - minSide * 0.90f
            val dotR = minSide * 0.045f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            for (i in 0 until dots) {
                val dx = barLeft + (barRight - barLeft) * i / (dots - 1)
                dotPaint.color = when {
                    i < active && snap.aqi > 100 -> palette.accentRed
                    i < active -> palette.textPrimary
                    else -> palette.containerTertiary
                }
                canvas.drawCircle(dx, h * 0.63f, dotR, dotPaint)
            }
        }
    }
}

class WeatherCombo1x1WidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 50
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        WeatherRepository.refreshAsync(context)
        val palette = NothingTheme.resolve(context, appWidgetId)
        val snap = WeatherRepository.load(context)
        val metric = WidgetPrefs.getWeatherMetric(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            6200 + appWidgetId,
            Intent(context, WeatherWidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val r = minSide / 2f
            NothingTheme.drawCardBackground(canvas, RectF(cx - r, cy - r, cx + r, cy + r), r, palette, circle = true)

            if (metric == "status") {
                drawWeatherIcon(canvas, cx, cy, r * 0.62f, snap.weatherCode, palette)
                return@renderToRemoteViews
            }
            val (top, value) = when (metric) {
                "precip" -> "RAIN" to "${snap.precipProb}%"
                "humidity" -> "HUM" to "${snap.humidity}%"
                "wind" -> "WIND" to "${snap.windKmh}"
                "uv" -> "UV" to "${snap.uvIndex}"
                else -> "TEMP" to "${snap.tempC}°"
            }
            val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.145f
                textAlign = Paint.Align.CENTER
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = if (metric == "temp") NothingFonts.geistMono(context) else NothingFonts.nDot55(context)
                textSize = minSide * 0.28f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(top, cx, cy - r * 0.20f, topPaint)
            canvas.drawText(value, cx, cy + r * 0.26f, valPaint)
        }
    }
}

class WeatherCircleWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        WeatherRepository.refreshAsync(context)
        val palette = NothingTheme.resolve(context, appWidgetId)
        val snap = WeatherRepository.load(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            6250 + appWidgetId,
            Intent(context, WeatherWidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val r = minSide / 2f
            NothingTheme.drawCardBackground(canvas, RectF(cx - r, cy - r, cx + r, cy + r), r, palette, circle = true)

            drawWeatherIcon(canvas, cx, cy - r * 0.26f, r * 0.34f, snap.weatherCode, palette)
            drawDotTemp(context, canvas, snap.tempC, cx, cy + r * 0.24f, minSide * 0.24f, palette.textPrimary, centered = true)
            val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.08f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(snap.city.uppercase().take(12), cx, cy + r * 0.48f, cityPaint)
        }
    }
}

class WeatherComboWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        WeatherRepository.refreshAsync(context)
        val palette = NothingTheme.resolve(context, appWidgetId)
        val snap = WeatherRepository.load(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            6300 + appWidgetId,
            Intent(context, WeatherWidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), minSide * 0.16f, palette)
            val pad = minSide * 0.11f

            drawWeatherIcon(canvas, w - pad - minSide * 0.14f, pad + minSide * 0.14f, minSide * 0.14f, snap.weatherCode, palette)
            drawDotTemp(context, canvas, snap.tempC, pad, pad + minSide * 0.26f, minSide * 0.28f, palette.textPrimary)

            val condPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.095f
            }
            canvas.drawText(snap.condition, pad, h * 0.56f, condPaint)

            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.088f
            }
            canvas.drawText("H:${snap.highC}° L:${snap.lowC}°", pad, h * 0.74f, metaPaint)
            canvas.drawText("RAIN ${snap.precipProb}% · ${snap.windKmh}km/h", pad, h - pad, metaPaint.apply {
                color = palette.textSecondary
                textSize = minSide * 0.078f
            })
        }
    }
}

class WeatherSquareWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        WeatherRepository.refreshAsync(context)
        val palette = NothingTheme.resolve(context, appWidgetId)
        val snap = WeatherRepository.load(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            6350 + appWidgetId,
            Intent(context, WeatherWidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), minSide * 0.16f, palette)
            val pad = minSide * 0.11f

            val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.085f
            }
            canvas.drawText(snap.city.uppercase().take(12), pad, pad + cityPaint.textSize, cityPaint)

            drawWeatherIcon(canvas, w / 2f, h * 0.45f, minSide * 0.18f, snap.weatherCode, palette)

            val tempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.24f
            }
            canvas.drawText("${snap.tempC}°", pad, h - pad, tempPaint)
            val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.088f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("${snap.highC}°/${snap.lowC}°", w - pad, h - pad, hlPaint)
        }
    }
}

class WeatherForecastWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 250
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        WeatherRepository.refreshAsync(context)
        val palette = NothingTheme.resolve(context, appWidgetId)
        val snap = WeatherRepository.load(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            6400 + appWidgetId,
            Intent(context, WeatherWidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), minSide * 0.16f, palette)
            val padH = minSide * 0.12f
            val padV = minSide * 0.11f

            // Top row: city + temp + condition
            val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.15f
            }
            canvas.drawText("${snap.city} · ${snap.tempC}°", padH, padV + cityPaint.textSize * 0.9f, cityPaint)

            val condPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.095f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(snap.condition.uppercase(), w - padH, padV + cityPaint.textSize * 0.85f, condPaint)

            // 5-day columns
            val days = snap.daily.take(5)
            if (days.isNotEmpty()) {
                val colW = (w - padH * 2f) / days.size
                val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = NothingFonts.nDot57(context)
                    textSize = minSide * 0.088f
                    textAlign = Paint.Align.CENTER
                }
                val hiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textPrimary
                    typeface = NothingFonts.geistMono(context)
                    textSize = minSide * 0.105f
                    textAlign = Paint.Align.CENTER
                }
                val loPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textSecondary
                    typeface = NothingFonts.geistMono(context)
                    textSize = minSide * 0.088f
                    textAlign = Paint.Align.CENTER
                }
                days.forEachIndexed { i, day ->
                    val cx = padH + colW * i + colW / 2f
                    lblPaint.color = if (i == 0) palette.accentRed else palette.textSecondary
                    canvas.drawText(day.label, cx, h * 0.44f, lblPaint)
                    drawWeatherIcon(canvas, cx, h * 0.60f, minSide * 0.085f, day.code, palette)
                    canvas.drawText("${day.tempMax}°", cx, h * 0.79f, hiPaint)
                    canvas.drawText("${day.tempMin}°", cx, h - padV * 0.7f, loPaint)
                }
            }
        }
    }
}
