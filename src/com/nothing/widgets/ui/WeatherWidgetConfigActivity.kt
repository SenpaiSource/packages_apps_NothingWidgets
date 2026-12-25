/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.os.Bundle
import com.nothing.widgets.service.WeatherRepository
import com.nothing.widgets.util.WidgetPrefs

/**
 * Config screen for Nothing OS 5.0 Weather widgets (metric picker + refresh + theme).
 */
class WeatherWidgetConfigActivity : Activity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        var metric = WidgetPrefs.getWeatherMetric(this, appWidgetId)

        WidgetConfigChrome.scaffold(
            this,
            title = "Weather Widget",
            subtitle = "Choose 1×1 metric or refresh live data",
            primaryLabel = "Save",
            onPrimary = {
                WidgetPrefs.setWeatherMetric(this, appWidgetId, metric)
                WeatherRepository.refreshAsync(this, force = true) {
                    runOnUiThread { WidgetConfigChrome.finishOk(this, appWidgetId) }
                }
                WidgetConfigChrome.finishOk(this, appWidgetId)
            },
        ) { body, p ->
            body.addView(WidgetConfigChrome.sectionLabel(this, "1×1 Condition Metric"))
            body.addView(
                WidgetConfigChrome.segmentedRow(
                    this,
                    p,
                    listOf("temp" to "Temp", "precip" to "Rain", "uv" to "UV"),
                    metric,
                ) { metric = it },
            )
            body.addView(WidgetConfigChrome.sectionLabel(this, "More Metrics"))
            body.addView(
                WidgetConfigChrome.segmentedRow(
                    this,
                    p,
                    listOf("humidity" to "Humid", "wind" to "Wind", "status" to "Sky"),
                    metric,
                ) { metric = it },
            )
            body.addView(WidgetConfigChrome.secondaryPill(this, p, "Refresh weather now") {
                WeatherRepository.refreshAsync(this, force = true) {
                    runOnUiThread { com.nothing.widgets.NothingWidgetsApp.refreshAllWidgets(this) }
                }
            })
            body.addView(WidgetConfigChrome.secondaryPill(this, p, "Widget theme") {
                startActivity(android.content.Intent(this, WidgetSettingsActivity::class.java))
            })
        }
    }
}
