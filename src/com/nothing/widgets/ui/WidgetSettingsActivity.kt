/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.theme.WidgetThemeMode
import com.nothing.widgets.util.WidgetPrefs

/**
 * Global Nothing Widgets hub: choose Lucent / Dark / Light / Follow system theme
 * and manage optional permissions (Usage Access, Notification Access).
 */
class WidgetSettingsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = NothingTheme.isSystemDark(this)
        val bg = if (dark) 0xFF101113.toInt() else 0xFFF5F6F8.toInt()
        val cardBg = if (dark) 0xFF1C1D21.toInt() else Color.WHITE
        val ink = if (dark) 0xFFF2F2F2.toInt() else 0xFF1C1C1C.toInt()
        val subInk = if (dark) 0xFF8E9095.toInt() else 0xFF6E7075.toInt()
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(20), dp(44), dp(20), dp(28))
        }

        root.addView(TextView(this).apply {
            text = "NOTHING WIDGETS"
            typeface = NothingFonts.nDot55(this@WidgetSettingsActivity)
            textSize = 24f
            setTextColor(ink)
        })
        root.addView(TextView(this).apply {
            text = "Nothing OS 5.0 theme & AOSP integration"
            typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
            textSize = 14f
            setTextColor(subInk)
            setPadding(0, dp(4), 0, dp(20))
        })

        // Theme card
        val themeCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dp(20).toFloat()
            }
        }
        themeCard.addView(TextView(this).apply {
            text = "WIDGET THEME"
            typeface = NothingFonts.nDot57(this@WidgetSettingsActivity)
            textSize = 13f
            setTextColor(NothingTheme.NOTHING_RED)
            setPadding(0, 0, 0, dp(10))
        })

        val current = WidgetPrefs.getGlobalThemeMode(this)
        val radioGroup = RadioGroup(this)
        WidgetThemeMode.entries.forEach { mode ->
            val rb = RadioButton(this).apply {
                id = mode.ordinal + 100
                text = when (mode) {
                    WidgetThemeMode.LUCENT -> "Lucent (Translucent Glass)"
                    WidgetThemeMode.DARK -> "Dark"
                    WidgetThemeMode.LIGHT -> "Light"
                    WidgetThemeMode.SYSTEM -> "Follow system"
                }
                typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
                textSize = 16f
                setTextColor(ink)
                setPadding(dp(8), dp(10), dp(8), dp(10))
                isChecked = mode == current
            }
            radioGroup.addView(rb)
        }
        radioGroup.setOnCheckedChangeListener { _, checkedId ->
            val mode = WidgetThemeMode.entries.getOrNull(checkedId - 100) ?: return@setOnCheckedChangeListener
            WidgetPrefs.setGlobalThemeMode(this, mode)
            NothingWidgetsApp.refreshAllWidgets(this)
        }
        themeCard.addView(radioGroup)
        root.addView(themeCard)

        // Permissions card
        val permCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dp(20).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(16) }
        }
        permCard.addView(TextView(this).apply {
            text = "PERMISSIONS"
            typeface = NothingFonts.nDot57(this@WidgetSettingsActivity)
            textSize = 13f
            setTextColor(NothingTheme.NOTHING_RED)
            setPadding(0, 0, 0, dp(10))
        })

        fun addActionButton(label: String, onClick: () -> Unit) {
            permCard.addView(Button(this).apply {
                text = label
                isAllCaps = false
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setTextColor(ink)
                setBackgroundColor(Color.TRANSPARENT)
                typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
                setOnClickListener { onClick() }
            })
        }
        addActionButton("Usage access (Away Time & Screen Time)") {
            runCatching { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        }
        addActionButton("Notification access (Media Player widget)") {
            runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        addActionButton("Refresh all widgets now") {
            NothingWidgetsApp.refreshAllWidgets(this)
        }
        root.addView(permCard)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            addView(root)
        }
        setContentView(scroll)
    }
}
