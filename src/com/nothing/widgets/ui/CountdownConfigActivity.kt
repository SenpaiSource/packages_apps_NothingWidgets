/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.DatePicker
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.WidgetPrefs
import java.util.Calendar

class CountdownConfigActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }

        val dark = NothingTheme.isSystemDark(this)
        val bg = if (dark) 0xFF101113.toInt() else 0xFFF5F6F8.toInt()
        val ink = if (dark) 0xFFF2F2F2.toInt() else 0xFF1C1C1C.toInt()
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(20), dp(44), dp(20), dp(28))
        }
        root.addView(TextView(this).apply {
            text = "COUNTDOWN"
            typeface = NothingFonts.nDot55(this@CountdownConfigActivity)
            textSize = 24f
            setTextColor(ink)
        })
        val titleInput = EditText(this).apply {
            hint = "Event title"
            setText(WidgetPrefs.getCountdownTitle(this@CountdownConfigActivity, appWidgetId))
            setTextColor(ink)
        }
        val datePicker = DatePicker(this)
        val cal = Calendar.getInstance().apply {
            timeInMillis = WidgetPrefs.getCountdownTargetMillis(this@CountdownConfigActivity, appWidgetId)
        }
        datePicker.updateDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))

        root.addView(titleInput)
        root.addView(datePicker)
        WidgetSettingsActivity.addThemeCard(this, root, appWidgetId)
        root.addView(Button(this).apply {
            text = "Save"
            isAllCaps = false
            setOnClickListener {
                val target = Calendar.getInstance().apply {
                    set(datePicker.year, datePicker.month, datePicker.dayOfMonth, 0, 0, 0)
                }.timeInMillis
                WidgetPrefs.setCountdown(this@CountdownConfigActivity, appWidgetId, titleInput.text.toString().ifBlank { "EVENT" }, target)
                NothingWidgetsApp.refreshAllWidgets(this@CountdownConfigActivity)
                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                finish()
            }
        })
        setContentView(ScrollView(this).apply {
            setBackgroundColor(bg)
            addView(root)
        })
    }
}
