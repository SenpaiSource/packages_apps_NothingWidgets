/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.nothing.widgets.widgets.*

class NothingWidgetsApp : Application() {
    companion object {
        fun refreshAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val providers = listOf(
                AwayTimeWidget2x2Provider::class.java,
                AwayTimeWidget4x2Provider::class.java,
                CollectorWidget2x2Provider::class.java,
                CollectorWidget4x2Provider::class.java,
                GlyphTimerWidget2x2Provider::class.java,
                GlyphTimerWidget2x1Provider::class.java,
                AnalogClockWidgetProvider::class.java,
                DigitalClockWidgetProvider::class.java,
                QuickLookWidgetProvider::class.java,
                ScreenTimeWidgetProvider::class.java,
                PedometerWidgetProvider::class.java,
                CompassWidgetProvider::class.java,
                BatteryWidgetProvider::class.java,
                CountdownWidgetProvider::class.java,
                PhotoWidgetProvider::class.java,
                MediaWidgetProvider::class.java,
            )
            providers.forEach { cls ->
                val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, cls).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }
    }
}
