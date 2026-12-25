/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.CollectorConfigActivity
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs

class CollectorWidget4x2Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 250
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val uris = WidgetPrefs.getCollectorUris(context, appWidgetId)
        val style = WidgetPrefs.getCollectorStyle(context, appWidgetId)
        val label = WidgetPrefs.getCollectorLabel(context, appWidgetId)
        val idx = WidgetPrefs.getCollectorIndex(context, appWidgetId).coerceIn(0, (uris.size - 1).coerceAtLeast(0))

        val click = if (uris.size > 1) {
            AppIntentResolver.pendingBroadcast(
                context,
                2600 + appWidgetId,
                Intent(context, CollectorWidget4x2Provider::class.java).apply {
                    action = CollectorWidget2x2Provider.ACTION_NEXT_COLLECTOR
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                },
            )
        } else {
            AppIntentResolver.pendingActivity(
                context,
                2600 + appWidgetId,
                Intent(context, CollectorConfigActivity::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                },
            )
        }

        val currentBmp = uris.getOrNull(idx)?.let { CollectorWidget2x2Provider.decodeUriSampled(context, it, 720) }
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            CollectorWidget2x2Provider.drawCollectorCard(
                context, canvas, w, h, palette, style, label, currentBmp, idx, uris.size,
            )
        }
        currentBmp?.recycle()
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
