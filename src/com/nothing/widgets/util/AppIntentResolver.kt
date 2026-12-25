/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.util

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings

/**
 * Resolves widget tap intents to installed Google / AOSP apps cleanly
 * without any Nothing-only package dependencies.
 */
object AppIntentResolver {

    private fun launchIfAvailable(context: Context, vararg intents: Intent): Intent {
        val pm = context.packageManager
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(pm) != null) {
                return intent
            }
        }
        return intents.last().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun clockIntent(context: Context): Intent {
        val pm = context.packageManager
        val googleClock = pm.getLaunchIntentForPackage("com.google.android.deskclock")
        val aospClock = pm.getLaunchIntentForPackage("com.android.deskclock")
        val actionClock = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        val candidates = listOfNotNull(googleClock, aospClock, actionClock)
        return launchIfAvailable(context, *candidates.toTypedArray())
    }

    fun calendarIntent(context: Context): Intent {
        val uri = ContentUris.appendId(
            CalendarContract.CONTENT_URI.buildUpon().appendPath("time"),
            System.currentTimeMillis(),
        ).build()
        val viewCalendar = Intent(Intent.ACTION_VIEW, uri)
        val pm = context.packageManager
        val googleCal = pm.getLaunchIntentForPackage("com.google.android.calendar")
        val aospCal = pm.getLaunchIntentForPackage("com.android.calendar")
        val candidates = listOfNotNull(viewCalendar, googleCal, aospCal)
        return launchIfAvailable(context, *candidates.toTypedArray())
    }

    fun digitalWellbeingIntent(context: Context): Intent {
        val pm = context.packageManager
        val wellbeing = pm.getLaunchIntentForPackage("com.google.android.apps.wellbeing")
        val usageSettings = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        val candidates = listOfNotNull(wellbeing, usageSettings, Intent(Settings.ACTION_SETTINGS))
        return launchIfAvailable(context, *candidates.toTypedArray())
    }

    fun batteryIntent(context: Context): Intent =
        launchIfAvailable(
            context,
            Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
            Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )

    fun mediaAppIntent(context: Context, packageName: String?): Intent {
        val pm = context.packageManager
        val target = packageName?.let { pm.getLaunchIntentForPackage(it) }
        if (target != null) return target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val music = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
        return launchIfAvailable(context, music, Intent(Settings.ACTION_SOUND_SETTINGS))
    }

    fun pendingActivity(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun pendingBroadcast(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
