/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.widget.LinearLayout
import android.widget.TextView
import com.nothing.widgets.service.QsTileType
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.WidgetPrefs

/**
 * Lets the user choose which Quick Settings toggle a 1x1, 2x1 or 2x2 QS widget controls.
 */
class QsWidgetConfigActivity : Activity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        var selected = WidgetPrefs.getQsTileType(this, appWidgetId)

        WidgetConfigChrome.scaffold(
            this,
            title = "Quick Settings",
            subtitle = "Pick a toggle for this widget",
            primaryLabel = "Save",
            onPrimary = {
                WidgetPrefs.setQsTileType(this, appWidgetId, selected)
                WidgetConfigChrome.finishOk(this, appWidgetId)
            },
        ) { body, p ->
            val d = resources.displayMetrics.density
            fun dp(v: Int) = (v * d).toInt()
            body.addView(WidgetConfigChrome.sectionLabel(this, "Toggle"))
            val card = WidgetConfigChrome.card(this, p, 8)
            val rows = mutableMapOf<String, TextView>()
            fun refresh() {
                rows.forEach { (id, tv) ->
                    val on = id == selected
                    tv.setTextColor(if (on) 0xFFFFFFFF.toInt() else p.ink)
                    tv.background = GradientDrawable().apply {
                        setColor(if (on) NothingTheme.NOTHING_RED else p.tileBg)
                        cornerRadius = 16f * d
                    }
                }
            }
            QsTileType.entries.forEach { tile ->
                val tv = TextView(this).apply {
                    text = tile.label
                    typeface = NothingFonts.geistRegular(this@QsWidgetConfigActivity)
                    paint.isFakeBoldText = true
                    textSize = 15f
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(16), 0, dp(16), 0)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(46),
                    ).apply { bottomMargin = dp(6) }
                    setOnClickListener {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        selected = tile.id
                        refresh()
                    }
                }
                rows[tile.id] = tv
                card.addView(tv)
            }
            refresh()
            body.addView(card)
            body.addView(WidgetConfigChrome.secondaryPill(this, p, "Widget theme") {
                startActivity(android.content.Intent(this, WidgetSettingsActivity::class.java))
            })
        }
    }
}
