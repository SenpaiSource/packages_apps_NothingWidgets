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
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.widget.EditText
import android.widget.LinearLayout
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.util.WidgetPrefs
import com.nothing.widgets.widgets.PedometerWidgetProvider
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
        lateinit var goalInput: EditText

        WidgetConfigChrome.scaffoldWithPreview(
            activity = this,
            title = "Pedometer",
            subtitle = "Today ${"%,d".format(WidgetPrefs.getTodaySteps(this))} steps",
            primaryLabel = "Save Goal",
            previewProviderClass = PedometerWidgetProvider::class.java.name,
            appWidgetId = appWidgetId,
            onPrimary = {
                val g = goalInput.text.toString().toIntOrNull() ?: 6000
                WidgetPrefs.setStepGoal(this, g)
                WidgetConfigChrome.finishOk(this, appWidgetId)
            },
        ) { root, p, refreshPreview ->
            root.addView(WidgetConfigChrome.sectionLabel(this, p, "Daily step goal", topDp = 0))
            val card = WidgetConfigChrome.card(this, p)
            goalInput = WidgetConfigChrome.textField(
                this,
                p,
                "6000",
                WidgetPrefs.getStepGoal(this).toString(),
                mono = true,
            ).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        val g = s?.toString()?.toIntOrNull() ?: return
                        if (g > 0) {
                            WidgetPrefs.setStepGoal(this@PedometerConfigActivity, g)
                            refreshPreview()
                        }
                    }
                })
            }
            card.addView(goalInput)
            root.addView(card)

            WidgetSettingsActivity.addThemeCard(this, root, appWidgetId, onStyleChanged = refreshPreview)
        }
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
