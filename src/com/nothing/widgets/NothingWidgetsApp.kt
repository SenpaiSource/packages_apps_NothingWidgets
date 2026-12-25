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
                AwayTimeWidget1x1Provider::class.java,
                AwayTimeWidget2x1Provider::class.java,
                AwayTimeWidget2x2Provider::class.java,
                AwayTimeWidget4x2Provider::class.java,
                CollectorWidget2x2Provider::class.java,
                CollectorCircleWidget2x2Provider::class.java,
                CollectorOutlineWidget2x2Provider::class.java,
                CollectorWidget4x2Provider::class.java,
                GlyphTimerWidget1x1Provider::class.java,
                GlyphTimerWidget2x1Provider::class.java,
                GlyphTimerWidget2x2Provider::class.java,
                AnalogClockWidgetProvider::class.java,
                DigitalClockWidgetProvider::class.java,
                WorldClockWidgetProvider::class.java,
                DateWidgetProvider::class.java,
                QuickLookWidgetProvider::class.java,
                QuickLookCardWidgetProvider::class.java,
                ScreenTimeWidgetProvider::class.java,
                ScreenTimeDurationWidgetProvider::class.java,
                ScreenTimeExpressionWidgetProvider::class.java,
                ScreenTimeShapeWidgetProvider::class.java,
                PedometerWidgetProvider::class.java,
                PedometerDailyCountWidgetProvider::class.java,
                PedometerProgressWidgetProvider::class.java,
                PedometerWeeklyStreakWidgetProvider::class.java,
                CompassWidgetProvider::class.java,
                CompassSmallWidgetProvider::class.java,
                BatteryWidgetProvider::class.java,
                BatterySmallWidgetProvider::class.java,
                CountdownWidgetProvider::class.java,
                PhotoWidgetProvider::class.java,
                PhotoCircleWidgetProvider::class.java,
                MediaWidgetProvider::class.java,
                BreathCalmWidgetProvider::class.java,
                BreathFocusWidgetProvider::class.java,
                BreathRelaxWidgetProvider::class.java,
                SceneMusicCalmWidgetProvider::class.java,
                SceneMusicFocusWidgetProvider::class.java,
                SceneMusicSleepWidgetProvider::class.java,
                WeatherSunsetWidgetProvider::class.java,
                WeatherAirQualityWidgetProvider::class.java,
                WeatherCombo1x1WidgetProvider::class.java,
                WeatherCircleWidgetProvider::class.java,
                WeatherComboWidgetProvider::class.java,
                WeatherSquareWidgetProvider::class.java,
                WeatherForecastWidgetProvider::class.java,
                QsWidgetSmallProvider::class.java,
                QsWidgetMediumProvider::class.java,
                QsWidgetLargeProvider::class.java,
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
