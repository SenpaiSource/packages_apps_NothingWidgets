/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.util

import android.content.Context
import android.content.SharedPreferences
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.theme.WidgetAccentMode
import com.nothing.widgets.theme.WidgetStyleMode
import com.nothing.widgets.theme.WidgetThemeMode

object WidgetPrefs {
    private const val PREF_NAME = "nothing_widgets_prefs"

    private const val KEY_GLOBAL_THEME = "global_theme_mode"
    private const val KEY_GLOBAL_STYLE = "global_style_mode"
    private const val KEY_GLOBAL_DARK = "global_dark_theme"
    private const val KEY_GLOBAL_ACCENT = "global_accent_mode"
    private const val KEY_AWAY_COLOR_MODE = "away_color_mode"
    private const val KEY_STEP_GOAL = "pedometer_step_goal"
    private const val KEY_STEP_BASELINE_DAY = "pedometer_baseline_day"
    private const val KEY_STEP_BASELINE_VALUE = "pedometer_baseline_value"
    private const val KEY_STEP_CURRENT = "pedometer_current_steps"
    private const val KEY_COMPASS_DEGREES = "compass_degrees"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getGlobalThemeMode(context: Context): WidgetThemeMode =
        WidgetThemeMode.fromId(prefs(context).getString(KEY_GLOBAL_THEME, WidgetThemeMode.LUCENT.id))

    fun setGlobalThemeMode(context: Context, mode: WidgetThemeMode) {
        prefs(context).edit().putString(KEY_GLOBAL_THEME, mode.id).apply()
    }

    fun getThemeMode(context: Context, appWidgetId: Int): WidgetThemeMode {
        if (appWidgetId > 0) {
            val override = prefs(context).getString("widget_theme_$appWidgetId", null)
            if (override != null) return WidgetThemeMode.fromId(override)
        }
        return getGlobalThemeMode(context)
    }

    fun setWidgetThemeMode(context: Context, appWidgetId: Int, mode: WidgetThemeMode?) {
        val editor = prefs(context).edit()
        if (mode == null) editor.remove("widget_theme_$appWidgetId")
        else editor.putString("widget_theme_$appWidgetId", mode.id)
        editor.apply()
    }

    // Style (Translucent / Classic / Dynamic)
    fun getGlobalStyleMode(context: Context): WidgetStyleMode =
        WidgetStyleMode.fromId(prefs(context).getString(KEY_GLOBAL_STYLE, WidgetStyleMode.TRANSLUCENT.id))

    fun setGlobalStyleMode(context: Context, mode: WidgetStyleMode) {
        prefs(context).edit().putString(KEY_GLOBAL_STYLE, mode.id).apply()
    }

    fun getStyleMode(context: Context, appWidgetId: Int): WidgetStyleMode {
        if (appWidgetId > 0) {
            val override = prefs(context).getString("widget_style_$appWidgetId", null)
            if (override != null) return WidgetStyleMode.fromId(override)
        }
        return getGlobalStyleMode(context)
    }

    fun setWidgetStyleMode(context: Context, appWidgetId: Int, mode: WidgetStyleMode?) {
        val editor = prefs(context).edit()
        if (mode == null) editor.remove("widget_style_$appWidgetId")
        else editor.putString("widget_style_$appWidgetId", mode.id)
        editor.apply()
    }

    // Dark theme polarity
    fun isGlobalDarkTheme(context: Context): Boolean {
        val p = prefs(context)
        return if (p.contains(KEY_GLOBAL_DARK)) {
            p.getBoolean(KEY_GLOBAL_DARK, NothingTheme.isSystemDark(context))
        } else {
            NothingTheme.isSystemDark(context)
        }
    }

    fun setGlobalDarkTheme(context: Context, dark: Boolean) {
        prefs(context).edit().putBoolean(KEY_GLOBAL_DARK, dark).apply()
    }

    fun isDarkTheme(context: Context, appWidgetId: Int): Boolean {
        val p = prefs(context)
        if (appWidgetId > 0 && p.contains("widget_dark_$appWidgetId")) {
            return p.getBoolean("widget_dark_$appWidgetId", isGlobalDarkTheme(context))
        }
        return isGlobalDarkTheme(context)
    }

    fun setWidgetDarkTheme(context: Context, appWidgetId: Int, dark: Boolean?) {
        val editor = prefs(context).edit()
        if (dark == null) editor.remove("widget_dark_$appWidgetId")
        else editor.putBoolean("widget_dark_$appWidgetId", dark)
        editor.apply()
    }

    // Accent color (Mono / Red / Blue)
    fun getGlobalAccentMode(context: Context): WidgetAccentMode =
        WidgetAccentMode.fromId(prefs(context).getString(KEY_GLOBAL_ACCENT, WidgetAccentMode.RED.id))

    fun setGlobalAccentMode(context: Context, mode: WidgetAccentMode) {
        prefs(context).edit().putString(KEY_GLOBAL_ACCENT, mode.id).apply()
    }

    fun getAccentMode(context: Context, appWidgetId: Int): WidgetAccentMode {
        if (appWidgetId > 0) {
            val override = prefs(context).getString("widget_accent_$appWidgetId", null)
            if (override != null) return WidgetAccentMode.fromId(override)
        }
        return getGlobalAccentMode(context)
    }

    fun setWidgetAccentMode(context: Context, appWidgetId: Int, mode: WidgetAccentMode?) {
        val editor = prefs(context).edit()
        if (mode == null) editor.remove("widget_accent_$appWidgetId")
        else editor.putString("widget_accent_$appWidgetId", mode.id)
        editor.apply()
    }

    // Away Time
    fun getAwayColorMode(context: Context): String =
        prefs(context).getString(KEY_AWAY_COLOR_MODE, "dynamic") ?: "dynamic"

    fun setAwayColorMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_AWAY_COLOR_MODE, mode).apply()
    }

    // Collectors (per-widget image list + style: rect, circle, outline)
    fun getCollectorUris(context: Context, appWidgetId: Int): List<String> {
        val raw = prefs(context).getString("collector_uris_$appWidgetId", "") ?: ""
        return raw.split('|').filter { it.isNotBlank() }
    }

    fun setCollectorUris(context: Context, appWidgetId: Int, uris: List<String>) {
        prefs(context).edit()
            .putString("collector_uris_$appWidgetId", uris.joinToString("|"))
            .putInt("collector_idx_$appWidgetId", 0)
            .apply()
    }

    fun getCollectorIndex(context: Context, appWidgetId: Int): Int =
        prefs(context).getInt("collector_idx_$appWidgetId", 0)

    fun advanceCollectorIndex(context: Context, appWidgetId: Int): Int {
        val list = getCollectorUris(context, appWidgetId)
        if (list.isEmpty()) return 0
        val next = (getCollectorIndex(context, appWidgetId) + 1) % list.size
        prefs(context).edit().putInt("collector_idx_$appWidgetId", next).apply()
        return next
    }

    fun getCollectorStyle(context: Context, appWidgetId: Int): String =
        prefs(context).getString("collector_style_$appWidgetId", "rect") ?: "rect"

    fun setCollectorStyle(context: Context, appWidgetId: Int, style: String) {
        prefs(context).edit().putString("collector_style_$appWidgetId", style).apply()
    }

    fun getCollectorLabel(context: Context, appWidgetId: Int): String =
        prefs(context).getString("collector_label_$appWidgetId", "COLLECTOR") ?: "COLLECTOR"

    fun setCollectorLabel(context: Context, appWidgetId: Int, label: String) {
        prefs(context).edit().putString("collector_label_$appWidgetId", label).apply()
    }

    // Photo frame
    fun getPhotoUri(context: Context, appWidgetId: Int): String? =
        prefs(context).getString("photo_uri_$appWidgetId", null)

    fun setPhotoUri(context: Context, appWidgetId: Int, uri: String) {
        prefs(context).edit().putString("photo_uri_$appWidgetId", uri).apply()
    }

    fun isPhotoCircle(context: Context, appWidgetId: Int): Boolean =
        prefs(context).getBoolean("photo_circle_$appWidgetId", false)

    fun setPhotoCircle(context: Context, appWidgetId: Int, circle: Boolean) {
        prefs(context).edit().putBoolean("photo_circle_$appWidgetId", circle).apply()
    }

    // World Clock
    fun getWorldClockZone(context: Context, appWidgetId: Int): String =
        prefs(context).getString("world_clock_tz_$appWidgetId", "Europe/London") ?: "Europe/London"

    fun getWorldClockCity(context: Context, appWidgetId: Int): String =
        prefs(context).getString("world_clock_city_$appWidgetId", "LONDON") ?: "LONDON"

    fun setWorldClock(context: Context, appWidgetId: Int, city: String, zoneId: String) {
        prefs(context).edit()
            .putString("world_clock_city_$appWidgetId", city)
            .putString("world_clock_tz_$appWidgetId", zoneId)
            .apply()
    }

    // Countdown
    fun getCountdownTitle(context: Context, appWidgetId: Int): String =
        prefs(context).getString("countdown_title_$appWidgetId", "EVENT") ?: "EVENT"

    fun getCountdownTargetMillis(context: Context, appWidgetId: Int): Long =
        prefs(context).getLong(
            "countdown_target_$appWidgetId",
            System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000,
        )

    fun setCountdown(context: Context, appWidgetId: Int, title: String, targetMillis: Long) {
        prefs(context).edit()
            .putString("countdown_title_$appWidgetId", title)
            .putLong("countdown_target_$appWidgetId", targetMillis)
            .apply()
    }

    // Pedometer
    fun getStepGoal(context: Context): Int =
        prefs(context).getInt(KEY_STEP_GOAL, 6000)

    fun setStepGoal(context: Context, goal: Int) {
        prefs(context).edit().putInt(KEY_STEP_GOAL, goal.coerceIn(1000, 50000)).apply()
    }

    fun getTodaySteps(context: Context): Int =
        prefs(context).getInt(KEY_STEP_CURRENT, 0)

    fun updateSensorSteps(context: Context, dayKey: String, sensorTotal: Int) {
        val p = prefs(context)
        val savedDay = p.getString(KEY_STEP_BASELINE_DAY, null)
        var base = p.getInt(KEY_STEP_BASELINE_VALUE, -1)
        if (savedDay != dayKey || base < 0 || sensorTotal < base) {
            base = sensorTotal
            p.edit()
                .putString(KEY_STEP_BASELINE_DAY, dayKey)
                .putInt(KEY_STEP_BASELINE_VALUE, base)
                .putInt(KEY_STEP_CURRENT, 0)
                .apply()
        } else {
            p.edit().putInt(KEY_STEP_CURRENT, (sensorTotal - base).coerceAtLeast(0)).apply()
        }
    }

    // Compass
    fun getCompassDegrees(context: Context): Float =
        prefs(context).getFloat(KEY_COMPASS_DEGREES, 0f)

    fun setCompassDegrees(context: Context, deg: Float) {
        prefs(context).edit().putFloat(KEY_COMPASS_DEGREES, ((deg % 360f) + 360f) % 360f).apply()
    }

    // Quick Settings widget tile binding
    fun getQsTileType(context: Context, appWidgetId: Int): String =
        prefs(context).getString("qs_tile_$appWidgetId", "torch") ?: "torch"

    fun setQsTileType(context: Context, appWidgetId: Int, typeId: String) {
        prefs(context).edit().putString("qs_tile_$appWidgetId", typeId).apply()
    }

    // Weather 1x1 selected metric (temp | status | precip | humidity | wind | uv)
    fun getWeatherMetric(context: Context, appWidgetId: Int): String =
        prefs(context).getString("weather_metric_$appWidgetId", "temp") ?: "temp"

    fun setWeatherMetric(context: Context, appWidgetId: Int, metric: String) {
        prefs(context).edit().putString("weather_metric_$appWidgetId", metric).apply()
    }
}
