/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.widget.RemoteViews
import com.nothing.widgets.R
import kotlin.math.roundToInt

abstract class BaseNothingWidgetProvider : AppWidgetProvider() {

    protected open val defaultWidthDp: Int = 180
    protected open val defaultHeightDp: Int = 180

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    protected fun resolveSizePx(
        context: Context,
        mgr: AppWidgetManager,
        appWidgetId: Int,
    ): Pair<Int, Int> {
        val opts = mgr.getAppWidgetOptions(appWidgetId)
        val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, defaultWidthDp)
            .coerceAtLeast(defaultWidthDp / 2)
        val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, defaultHeightDp)
            .coerceAtLeast(defaultHeightDp / 2)
        val density = context.resources.displayMetrics.density
        // Render at 2x dp (capped at 960px) for crisp HiDPI typography & safe RemoteViews IPC size
        val scale = density.coerceIn(2.0f, 3.0f)
        val wPx = (wDp * scale).roundToInt().coerceIn(180, 960)
        val hPx = (hDp * scale).roundToInt().coerceIn(120, 960)
        return wPx to hPx
    }

    protected fun renderToRemoteViews(
        context: Context,
        mgr: AppWidgetManager,
        appWidgetId: Int,
        clickPendingIntent: PendingIntent?,
        draw: (Canvas, Int, Int) -> Unit,
    ) {
        val (w, h) = resolveSizePx(context, mgr, appWidgetId)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        draw(canvas, w, h)
        val rv = RemoteViews(context.packageName, R.layout.widget_canvas_root)
        rv.setImageViewBitmap(R.id.widget_canvas_image, bitmap)
        if (clickPendingIntent != null) {
            rv.setOnClickPendingIntent(R.id.widget_canvas_root, clickPendingIntent)
        }
        mgr.updateAppWidget(appWidgetId, rv)
    }

    abstract fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int)
}
