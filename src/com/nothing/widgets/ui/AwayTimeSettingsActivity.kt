/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.service.AwayTimeTracker
import com.nothing.widgets.util.WidgetPrefs
import com.nothing.widgets.widgets.AwayTimeWidget2x2Provider

class AwayTimeSettingsActivity : Activity() {
    private var usageBtn: TextView? = null
    private var previewRefresh: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }
        val providerClass = WidgetConfigChrome.resolveProviderClass(
            this,
            appWidgetId,
            AwayTimeWidget2x2Provider::class.java.name,
        )
        val summary = AwayTimeTracker.queryToday(this)
        val sub = "Today ${AwayTimeTracker.formatDuration(summary.totalAwayMillis)} · Longest ${AwayTimeTracker.formatDuration(summary.longestSessionMillis)}"

        WidgetConfigChrome.scaffoldWithPreview(
            activity = this,
            title = "Away Time",
            subtitle = sub,
            primaryLabel = "Done",
            previewProviderClass = providerClass,
            appWidgetId = appWidgetId,
            onPrimary = { WidgetConfigChrome.finishOk(this, appWidgetId) },
        ) { root, p, refreshPreview ->
            previewRefresh = refreshPreview
            val card = WidgetConfigChrome.card(this, p)
            card.addView(
                WidgetConfigChrome.segmentedRow(
                    activity = this,
                    p = p,
                    options = listOf("dynamic" to "Dynamic Blue", "classic_red" to "Nothing Red"),
                    initialKey = WidgetPrefs.getAwayColorMode(this),
                ) { key ->
                    WidgetPrefs.setAwayColorMode(this, key)
                    refreshPreview()
                    NothingWidgetsApp.refreshAllWidgets(this)
                },
            )
            usageBtn = WidgetConfigChrome.secondaryPill(this, p, "Allow usage access") {
                runCatching { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            }.also {
                it.visibility = if (WidgetConfigChrome.hasUsageAccess(this)) View.GONE else View.VISIBLE
                card.addView(it)
            }
            root.addView(card)

            WidgetSettingsActivity.addThemeCard(this, root, appWidgetId, onStyleChanged = refreshPreview)
        }
    }

    override fun onResume() {
        super.onResume()
        usageBtn?.visibility = if (WidgetConfigChrome.hasUsageAccess(this)) View.GONE else View.VISIBLE
        previewRefresh?.invoke()
    }
}
