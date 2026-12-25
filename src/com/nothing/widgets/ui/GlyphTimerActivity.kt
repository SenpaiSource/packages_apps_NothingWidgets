/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.nothing.widgets.service.GlyphTimerService
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme

/**
 * Compact Nothing OS 5.0 Glyph Timer dialog adopted for all AOSP devices.
 */
class GlyphTimerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = NothingTheme.isSystemDark(this)
        val bg = if (dark) 0xFF101113.toInt() else 0xFFF5F6F8.toInt()
        val cardBg = if (dark) 0xFF1C1D21.toInt() else Color.WHITE
        val ink = if (dark) 0xFFF2F2F2.toInt() else 0xFF1C1C1C.toInt()
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(20), dp(44), dp(20), dp(28))
        }
        root.addView(TextView(this).apply {
            text = "GLYPH TIMER"
            typeface = NothingFonts.nDot55(this@GlyphTimerActivity)
            textSize = 24f
            setTextColor(ink)
        })
        root.addView(TextView(this).apply {
            text = GlyphTimerService.formatTime(GlyphTimerService.currentRemainingMillis())
            typeface = NothingFonts.geistMono(this@GlyphTimerActivity)
            textSize = 44f
            gravity = Gravity.CENTER
            setTextColor(ink)
            setPadding(0, dp(24), 0, dp(24))
        })

        // Preset row
        val presetCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dp(20).toFloat()
            }
        }
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(1, 5, 10).forEach { min ->
            row1.addView(Button(this).apply {
                text = "${min}m"
                isAllCaps = false
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    GlyphTimerService.sendAction(this@GlyphTimerActivity, GlyphTimerService.ACTION_START, min * 60_000L)
                    finish()
                }
            })
        }
        listOf(15, 25, 45).forEach { min ->
            row2.addView(Button(this).apply {
                text = "${min}m"
                isAllCaps = false
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    GlyphTimerService.sendAction(this@GlyphTimerActivity, GlyphTimerService.ACTION_START, min * 60_000L)
                    finish()
                }
            })
        }
        presetCard.addView(row1)
        presetCard.addView(row2)
        root.addView(presetCard)

        // Controls
        val ctrlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(18) }
        }
        val primaryLabel = when (GlyphTimerService.state) {
            GlyphTimerService.STATE_RUNNING -> "Pause"
            GlyphTimerService.STATE_PAUSED -> "Resume"
            else -> "Start 5m"
        }
        ctrlRow.addView(Button(this).apply {
            text = primaryLabel
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                when (GlyphTimerService.state) {
                    GlyphTimerService.STATE_RUNNING -> GlyphTimerService.sendAction(this@GlyphTimerActivity, GlyphTimerService.ACTION_PAUSE)
                    GlyphTimerService.STATE_PAUSED -> GlyphTimerService.sendAction(this@GlyphTimerActivity, GlyphTimerService.ACTION_RESUME)
                    else -> GlyphTimerService.sendAction(this@GlyphTimerActivity, GlyphTimerService.ACTION_START, GlyphTimerService.totalMillis)
                }
                finish()
            }
        })
        ctrlRow.addView(Button(this).apply {
            text = "Stop / Reset"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                GlyphTimerService.sendAction(this@GlyphTimerActivity, GlyphTimerService.ACTION_STOP)
                finish()
            }
        })
        root.addView(ctrlRow)
        setContentView(root)
    }
}
