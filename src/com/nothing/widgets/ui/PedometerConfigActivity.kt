/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.WidgetPrefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PedometerConfigActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }
        if (checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), REQ_ACTIVITY)
        } else {
            sampleStepCounter()
        }

        val dark = NothingTheme.isSystemDark(this)
        val bg = if (dark) 0xFF101113.toInt() else 0xFFF5F6F8.toInt()
        val ink = if (dark) 0xFFF2F2F2.toInt() else 0xFF1C1C1C.toInt()
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(20), dp(44), dp(20), dp(28))
        }
        root.addView(TextView(this).apply {
            text = "PEDOMETER"
            typeface = NothingFonts.nDot55(this@PedometerConfigActivity)
            textSize = 24f
            setTextColor(ink)
        })
        val goalInput = EditText(this).apply {
            hint = "Daily step goal"
            setText(WidgetPrefs.getStepGoal(this@PedometerConfigActivity).toString())
            setTextColor(ink)
        }
        root.addView(goalInput)
        WidgetSettingsActivity.addThemeCard(this, root, appWidgetId)
        root.addView(Button(this).apply {
            text = "Save Goal"
            isAllCaps = false
            setOnClickListener {
                val g = goalInput.text.toString().toIntOrNull() ?: 6000
                WidgetPrefs.setStepGoal(this@PedometerConfigActivity, g)
                NothingWidgetsApp.refreshAllWidgets(this@PedometerConfigActivity)
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                }
                finish()
            }
        })
        setContentView(root)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_ACTIVITY && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            sampleStepCounter()
            NothingWidgetsApp.refreshAllWidgets(this)
        }
    }

    private fun sampleStepCounter() {
        val sm = getSystemService(SensorManager::class.java) ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
        val appCtx = applicationContext
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                sm.unregisterListener(this)
                val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                WidgetPrefs.updateSensorSteps(appCtx, dayKey, event.values[0].toInt())
                NothingWidgetsApp.refreshAllWidgets(appCtx)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    companion object {
        private const val REQ_ACTIVITY = 1
    }
}
