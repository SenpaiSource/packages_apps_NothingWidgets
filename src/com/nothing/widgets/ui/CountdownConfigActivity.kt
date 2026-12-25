/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.app.DatePickerDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.util.WidgetPrefs
import com.nothing.widgets.widgets.CountdownWidgetProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class CountdownConfigActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val cal = Calendar.getInstance().apply {
            timeInMillis = WidgetPrefs.getCountdownTargetMillis(this@CountdownConfigActivity, appWidgetId)
        }
        val fmt = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault())
        lateinit var titleInput: EditText

        WidgetConfigChrome.scaffoldWithPreview(
            activity = this,
            title = "Countdown",
            primaryLabel = "Save",
            previewProviderClass = CountdownWidgetProvider::class.java.name,
            appWidgetId = appWidgetId,
            onPrimary = {
                WidgetPrefs.setCountdown(this, appWidgetId, titleInput.text.toString().ifBlank { "EVENT" }, cal.timeInMillis)
                WidgetConfigChrome.finishOk(this, appWidgetId)
            },
        ) { root, p, refreshPreview ->
            val card = WidgetConfigChrome.card(this, p)
            titleInput = WidgetConfigChrome.textField(
                this,
                p,
                "Event title",
                WidgetPrefs.getCountdownTitle(this, appWidgetId),
            ).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(10) }
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        WidgetPrefs.setCountdown(
                            this@CountdownConfigActivity,
                            appWidgetId,
                            s?.toString().orEmpty().ifBlank { "EVENT" },
                            cal.timeInMillis,
                        )
                        refreshPreview()
                    }
                })
            }
            card.addView(titleInput)

            // Clean date row opening a native DatePickerDialog instead of a bulky grey inline calendar
            val dateRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(13), dp(14), dp(13))
                background = RippleDrawable(
                    ColorStateList.valueOf(p.ripple),
                    GradientDrawable().apply {
                        setColor(p.tileBg)
                        cornerRadius = 14f * d
                    },
                    null,
                )
            }
            dateRow.addView(TextView(this).apply {
                text = "Target date"
                typeface = NothingFonts.geistRegular(this@CountdownConfigActivity)
                textSize = 14.5f
                setTextColor(p.subInk)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            val dateValue = TextView(this).apply {
                text = fmt.format(cal.time)
                typeface = NothingFonts.geistRegular(this@CountdownConfigActivity)
                paint.isFakeBoldText = true
                textSize = 14.5f
                setTextColor(p.ink)
            }
            dateRow.addView(dateValue)
            dateRow.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                DatePickerDialog(
                    this,
                    { _, year, month, dayOfMonth ->
                        cal.set(year, month, dayOfMonth, 0, 0, 0)
                        dateValue.text = fmt.format(cal.time)
                        WidgetPrefs.setCountdown(
                            this,
                            appWidgetId,
                            titleInput.text.toString().ifBlank { "EVENT" },
                            cal.timeInMillis,
                        )
                        refreshPreview()
                        NothingWidgetsApp.refreshAllWidgets(this)
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH),
                ).show()
            }
            card.addView(dateRow)
            root.addView(card)

            WidgetSettingsActivity.addThemeCard(this, root, appWidgetId, onStyleChanged = refreshPreview)
        }
    }
}
