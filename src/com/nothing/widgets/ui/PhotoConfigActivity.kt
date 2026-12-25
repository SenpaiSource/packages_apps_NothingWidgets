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
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.WidgetPrefs

class PhotoConfigActivity : Activity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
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
            text = "PHOTO WIDGET"
            typeface = NothingFonts.nDot55(this@PhotoConfigActivity)
            textSize = 24f
            setTextColor(ink)
        })
        val circleCheck = CheckBox(this).apply {
            text = "Circle frame"
            setTextColor(ink)
            isChecked = WidgetPrefs.isPhotoCircle(this@PhotoConfigActivity, appWidgetId)
            setOnCheckedChangeListener { _, isChecked ->
                WidgetPrefs.setPhotoCircle(this@PhotoConfigActivity, appWidgetId, isChecked)
                NothingWidgetsApp.refreshAllWidgets(this@PhotoConfigActivity)
            }
        }
        root.addView(circleCheck)
        WidgetSettingsActivity.addThemeCard(this, root, appWidgetId)
        root.addView(Button(this).apply {
            text = "Choose Photo"
            isAllCaps = false
            setOnClickListener {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                startActivityForResult(pick, 102)
            }
        })
        root.addView(Button(this).apply {
            text = "Done"
            isAllCaps = false
            setOnClickListener {
                NothingWidgetsApp.refreshAllWidgets(this@PhotoConfigActivity)
                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                finish()
            }
        })
        setContentView(root)
    }

    @Deprecated("Uses standard activity result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (requestCode == 102 && resultCode == RESULT_OK) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            WidgetPrefs.setPhotoUri(this, appWidgetId, uri.toString())
            NothingWidgetsApp.refreshAllWidgets(this)
        }
    }
}
