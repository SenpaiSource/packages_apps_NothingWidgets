/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.Manifest
import android.appwidget.AppWidgetManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.RectF
import android.os.BatteryManager
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.AppIntentResolver
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 1:1 Nothing OS 5.0 Battery widget showing phone + connected Bluetooth devices
 * with dot-matrix battery rings. Tapping opens Android Battery Settings.
 */
class BatteryWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 250
    override val defaultHeightDp = 110

    data class DeviceBattery(val name: String, val level: Int, val charging: Boolean)

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            3700 + appWidgetId,
            AppIntentResolver.batteryIntent(context),
        )
        val devices = collectDevices(context)

        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            NothingTheme.drawCardBackground(
                canvas,
                RectF(0f, 0f, w.toFloat(), h.toFloat()),
                minSide * 0.16f,
                palette,
            )

            val maxSlots = if (w > h * 1.4f) 3 else 1
            val shown = devices.take(maxSlots)
            val slotW = w.toFloat() / shown.size

            shown.forEachIndexed { idx, dev ->
                val cx = slotW * idx + slotW / 2f
                val cy = h * 0.45f
                val ringR = min(slotW * 0.32f, h * 0.28f)
                val dotR = (ringR * 0.11f).coerceAtLeast(2.5f)
                val dotCount = 16
                val filled = ((dev.level / 100f) * dotCount).toInt().coerceIn(0, dotCount)

                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
                for (i in 0 until dotCount) {
                    val rad = Math.toRadians(i * (360.0 / dotCount) - 90.0)
                    dotPaint.color = when {
                        i < filled && dev.level <= 20 -> palette.accentRed
                        i < filled && dev.charging -> palette.accentBlue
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
                    textSize = ringR * 0.46f
                    textAlign = Paint.Align.CENTER
                }
                val pctText = "${dev.level}%"
                val maxPctW = ringR * 1.45f
                val measuredPct = pctPaint.measureText(pctText)
                if (measuredPct > maxPctW && measuredPct > 0f) {
                    pctPaint.textSize *= maxPctW / measuredPct
                }
                val fm = pctPaint.fontMetrics
                canvas.drawText(pctText, cx, cy - (fm.ascent + fm.descent) / 2f, pctPaint)

                val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textSecondary
                    typeface = NothingFonts.geistRegular(context)
                    textSize = minSide * 0.085f
                    textAlign = Paint.Align.CENTER
                }
                val shortName = if (dev.name.length > 10) dev.name.take(9) + "…" else dev.name
                canvas.drawText(shortName, cx, h - minSide * 0.10f, namePaint)
            }
        }
    }

    private fun collectDevices(context: Context): List<DeviceBattery> {
        val list = mutableListOf<DeviceBattery>()
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        list.add(DeviceBattery("Phone", pct, charging))

        if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
            runCatching {
                val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
                adapter?.bondedDevices?.forEach { dev ->
                    val bat = dev.batteryLevel
                    if (bat in 0..100) {
                        list.add(DeviceBattery(dev.name ?: "BT Device", bat, false))
                    }
                }
            }
        }
        return list
    }
}
