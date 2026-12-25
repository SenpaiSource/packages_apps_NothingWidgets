/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.service.AwayTimeTracker
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.WidgetPrefs

class AwayTimeSettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }
        val dark = NothingTheme.isSystemDark(this)
        val bg = if (dark) 0xFF101113.toInt() else 0xFFF5F6F8.toInt()
        val cardBg = if (dark) 0xFF1C1D21.toInt() else Color.WHITE
        val ink = if (dark) 0xFFF2F2F2.toInt() else 0xFF1C1C1C.toInt()
        val subInk = if (dark) 0xFF8E9095.toInt() else 0xFF6E7075.toInt()
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val summary = AwayTimeTracker.queryToday(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(20), dp(44), dp(20), dp(28))
        }
        root.addView(TextView(this).apply {
            text = "AWAY TIME"
            typeface = NothingFonts.nDot55(this@AwayTimeSettingsActivity)
            textSize = 24f
            setTextColor(ink)
        })
        root.addView(TextView(this).apply {
            text = "Today away: ${AwayTimeTracker.formatDuration(summary.totalAwayMillis)} · Longest: ${AwayTimeTracker.formatDuration(summary.longestSessionMillis)}"
            typeface = NothingFonts.geistRegular(this@AwayTimeSettingsActivity)
            textSize = 14f
            setTextColor(subInk)
            setPadding(0, dp(6), 0, dp(20))
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dp(20).toFloat()
            }
        }
        val current = WidgetPrefs.getAwayColorMode(this)
        val group = RadioGroup(this)
        listOf("dynamic" to "Dynamic Blue (Nothing OS 5.0)", "classic_red" to "Classic Nothing Red").forEachIndexed { idx, (key, label) ->
            group.addView(RadioButton(this).apply {
                id = 200 + idx
                text = label
                textSize = 16f
                setTextColor(ink)
                isChecked = current == key
                tag = key
            })
        }
        group.setOnCheckedChangeListener { rg, checkedId ->
            val key = rg.findViewById<RadioButton>(checkedId)?.tag as? String ?: return@setOnCheckedChangeListener
            WidgetPrefs.setAwayColorMode(this, key)
            NothingWidgetsApp.refreshAllWidgets(this)
        }
        card.addView(group)
        root.addView(card)

        WidgetSettingsActivity.addThemeCard(this, root, appWidgetId)

        root.addView(Button(this).apply {
            text = "Open Usage Access Settings"
            isAllCaps = false
            setOnClickListener {
                runCatching { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(16) }
        })
        root.addView(Button(this).apply {
            text = "Done"
            isAllCaps = false
            setOnClickListener {
                NothingWidgetsApp.refreshAllWidgets(this@AwayTimeSettingsActivity)
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                }
                finish()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) }
        })
        setContentView(root)
    }
}
