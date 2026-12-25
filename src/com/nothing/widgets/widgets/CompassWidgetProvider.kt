/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 1:1 Nothing OS 5.0 Compass widget with red North pip and tap-to-sample heading.
 */
class CompassWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 170
    override val defaultHeightDp = 170

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val deg = WidgetPrefs.getCompassDegrees(context)
        val click = AppIntentResolver.pendingBroadcast(
            context,
            3600 + appWidgetId,
            Intent(context, CompassWidgetProvider::class.java).setAction(ACTION_SAMPLE_COMPASS),
        )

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

            // 36 radial ticks rotating opposite to device azimuth
            val outerR = r * 0.85f
            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeCap = Paint.Cap.ROUND
            }
            for (i in 0 until 36) {
                val angleDeg = i * 10.0 - deg - 90.0
                val rad = Math.toRadians(angleDeg)
                val cardinal = i % 9 == 0
                val inner = outerR - if (cardinal) r * 0.13f else r * 0.06f
                tickPaint.color = if (i == 0) palette.accentRed else if (cardinal) palette.textPrimary else palette.textTertiary
                tickPaint.strokeWidth = if (cardinal) minSide * 0.016f else minSide * 0.009f
                canvas.drawLine(
                    cx + cos(rad).toFloat() * inner,
                    cy + sin(rad).toFloat() * inner,
                    cx + cos(rad).toFloat() * outerR,
                    cy + sin(rad).toFloat() * outerR,
                    tickPaint,
                )
            }

            // Fixed top red pointer triangle
            val tri = Path().apply {
                val tipY = cy - r * 0.92f
                val baseY = cy - r * 0.80f
                val halfW = minSide * 0.032f
                moveTo(cx, tipY)
                lineTo(cx - halfW, baseY)
                lineTo(cx + halfW, baseY)
                close()
            }
            canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accentRed })

            val degPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nDot55(context)
                textSize = minSide * 0.20f
                textAlign = Paint.Align.CENTER
            }
            val dirPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.accentRed
                typeface = NothingFonts.geistMono(context)
                textSize = minSide * 0.095f
                textAlign = Paint.Align.CENTER
            }
            val heading = deg.roundToInt() % 360
            canvas.drawText("${heading}°", cx, cy + minSide * 0.04f, degPaint)
            canvas.drawText(cardinalName(heading), cx, cy + minSide * 0.17f, dirPaint)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SAMPLE_COMPASS) {
            sampleOnce(context)
            return
        }
        super.onReceive(context, intent)
    }

    private fun sampleOnce(context: Context) {
        val sm = context.getSystemService(SensorManager::class.java) ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return
        val appCtx = context.applicationContext
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                sm.unregisterListener(this)
                val rotMat = FloatArray(9)
                val orient = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(rotMat, event.values)
                SensorManager.getOrientation(rotMat, orient)
                val azimuthDeg = Math.toDegrees(orient[0].toDouble()).toFloat()
                WidgetPrefs.setCompassDegrees(appCtx, azimuthDeg)
                val mgr = AppWidgetManager.getInstance(appCtx)
                val ids = mgr.getAppWidgetIds(ComponentName(appCtx, CompassWidgetProvider::class.java))
                ids.forEach { updateWidget(appCtx, mgr, it) }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    private fun cardinalName(deg: Int): String {
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        return dirs[((deg + 22) / 45) % 8]
    }

    companion object {
        const val ACTION_SAMPLE_COMPASS = "com.nothing.widgets.ACTION_SAMPLE_COMPASS"
    }
}
