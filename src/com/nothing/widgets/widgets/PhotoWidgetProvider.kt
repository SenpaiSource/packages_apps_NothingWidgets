/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.PhotoConfigActivity
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs

/**
 * 1:1 Nothing OS 5.0 Photo frame widget (Square or Circle with Lucent glass border).
 */
class PhotoWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 170
    override val defaultHeightDp = 170

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val uriStr = WidgetPrefs.getPhotoUri(context, appWidgetId)
        val isCircle = WidgetPrefs.isPhotoCircle(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            3900 + appWidgetId,
            Intent(context, PhotoConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        val bmp = uriStr?.let { CollectorWidget2x2Provider.decodeUriSampled(context, it, 600) }
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            CollectorWidget2x2Provider.drawCollectorCard(
                context,
                canvas,
                w,
                h,
                palette,
                style = if (isCircle) "circle" else "rect",
                label = "PHOTO",
                bmp = bmp,
                index = 0,
                total = if (bmp != null) 1 else 0,
            )
        }
        bmp?.recycle()
    }
}
