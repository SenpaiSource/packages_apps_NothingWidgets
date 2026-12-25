/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import com.nothing.widgets.service.AwayTimeTracker
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.AwayTimeSettingsActivity
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs

class AwayTimeWidget4x2Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 340
    override val defaultHeightDp = 170

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val summary = AwayTimeTracker.queryToday(context)
        val colorMode = WidgetPrefs.getAwayColorMode(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            2200 + appWidgetId,
            Intent(context, AwayTimeSettingsActivity::class.java),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            AwayTimeWidget2x2Provider.drawAwayTimeCard(
                context, canvas, w, h, palette, summary, colorMode, isWide = true,
            )
        }
    }
}
