/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.nothing.widgets.service.GlyphTimerService
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Nothing OS 5.0 Glyph Timer screen: live 30-tick dial, tactile preset pills,
 * and clean bottom Start/Pause/Reset controls.
 */
class GlyphTimerActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var dialView: GlyphDialView? = null
    private var primaryBtn: TextView? = null
    private var selectedMinutes = 5
    private val presetViews = mutableMapOf<Int, TextView>()

    private val ticker = object : Runnable {
        override fun run() {
            dialView?.invalidate()
            updatePrimaryLabel()
            if (GlyphTimerService.state == GlyphTimerService.STATE_RUNNING) {
                handler.postDelayed(this, 250L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setDecorFitsSystemWindows(false)

        val dark = NothingTheme.isSystemDark(this)
        val palette = NothingTheme.resolve(this)
        val bg = if (dark) 0xFF0E0F12.toInt() else 0xFFF2F3F6.toInt()
        val cardBg = if (dark) 0xFF1A1B1F.toInt() else 0xFFFFFFFF.toInt()
        val tileBg = if (dark) 0xFF24262C.toInt() else 0xFFECEDF1.toInt()
        val cardStroke = if (dark) 0x1AFFFFFF else 0x10000000
        val ink = if (dark) 0xFFF5F6F8.toInt() else 0xFF16171A.toInt()
        val subInk = if (dark) 0xFF90949C.toInt() else 0xFF6B7078.toInt()
        val rippleCol = if (dark) 0x22FFFFFF else 0x14000000
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        fun dpF(v: Float) = v * d

        selectedMinutes = (GlyphTimerService.totalMillis / 60_000L).toInt().coerceAtLeast(1)

        window.decorView.post {
            val ctrl = window.insetsController ?: return@post
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            ctrl.setSystemBarsAppearance(if (dark) 0 else mask, mask)
        }

        val shell = FrameLayout(this).apply {
            setBackgroundColor(bg)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(20))
        }

        // Top bar
        val topBar = FrameLayout(this).apply {
            setPadding(0, dp(2), 0, dp(8))
        }
        val backBtn = TextView(this).apply {
            text = "←"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(ink)
            background = RippleDrawable(
                ColorStateList.valueOf(rippleCol),
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.TRANSPARENT)
                },
                null,
            )
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                finish()
            }
        }
        topBar.addView(backBtn, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.START or Gravity.CENTER_VERTICAL))
        topBar.addView(TextView(this).apply {
            text = "Glyph Timer"
            typeface = NothingFonts.geistRegular(this@GlyphTimerActivity)
            paint.isFakeBoldText = true
            textSize = 17.5f
            setTextColor(ink)
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        root.addView(topBar)

        // Centered 30-tick Glyph dial
        val dialContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
        }
        val dial = GlyphDialView(this, palette.accentRed, ink, subInk, cardStroke).apply {
            layoutParams = FrameLayout.LayoutParams(dp(260), dp(260), Gravity.CENTER)
        }.also { dialView = it }
        dialContainer.addView(dial)
        root.addView(dialContainer)

        // Presets header
        root.addView(TextView(this).apply {
            text = "QUICK PRESETS"
            typeface = NothingFonts.nDot57(this@GlyphTimerActivity)
            textSize = 11.5f
            letterSpacing = 0.1f
            setTextColor(palette.accentRed)
            setPadding(dp(4), 0, dp(4), dp(10))
        })

        // 3x2 preset pill grid
        val presetCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dpF(24f)
                setStroke(dp(1), cardStroke)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(18) }
        }

        fun stylePresets() {
            presetViews.forEach { (min, tv) ->
                val active = min == selectedMinutes
                tv.setTextColor(if (active) (if (dark) 0xFF0E0F12.toInt() else Color.WHITE) else ink)
                tv.paint.isFakeBoldText = active
                tv.background = RippleDrawable(
                    ColorStateList.valueOf(rippleCol),
                    GradientDrawable().apply {
                        setColor(if (active) ink else tileBg)
                        cornerRadius = dpF(22f)
                    },
                    null,
                )
            }
        }

        listOf(listOf(1, 5, 10), listOf(15, 25, 45)).forEachIndexed { rIdx, rowMins ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { if (rIdx > 0) topMargin = dp(10) }
            }
            rowMins.forEachIndexed { cIdx, min ->
                val pill = TextView(this).apply {
                    text = "${min} min"
                    gravity = Gravity.CENTER
                    typeface = NothingFonts.geistMono(this@GlyphTimerActivity)
                    textSize = 14f
                    layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                        if (cIdx > 0) marginStart = dp(10)
                    }
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        selectedMinutes = min
                        stylePresets()
                        GlyphTimerService.sendAction(
                            this@GlyphTimerActivity,
                            GlyphTimerService.ACTION_START,
                            min * 60_000L,
                        )
                        handler.postDelayed(ticker, 100L)
                        dialView?.invalidate()
                        updatePrimaryLabel()
                    }
                }
                presetViews[min] = pill
                row.addView(pill)
            }
            presetCard.addView(row)
        }
        stylePresets()
        root.addView(presetCard)

        // Bottom pill action buttons
        val ctrlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        ctrlRow.addView(TextView(this).apply {
            text = "Reset"
            gravity = Gravity.CENTER
            typeface = NothingFonts.geistRegular(this@GlyphTimerActivity)
            paint.isFakeBoldText = true
            textSize = 15f
            setTextColor(ink)
            background = RippleDrawable(
                ColorStateList.valueOf(rippleCol),
                GradientDrawable().apply {
                    setColor(cardBg)
                    cornerRadius = dpF(28f)
                    setStroke(dp(1), cardStroke)
                },
                null,
            )
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                marginEnd = dp(10)
            }
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                GlyphTimerService.sendAction(this@GlyphTimerActivity, GlyphTimerService.ACTION_STOP)
                handler.removeCallbacks(ticker)
                handler.postDelayed({
                    dialView?.invalidate()
                    updatePrimaryLabel()
                }, 100L)
            }
        })
        val primary = TextView(this).apply {
            gravity = Gravity.CENTER
            typeface = NothingFonts.geistRegular(this@GlyphTimerActivity)
            paint.isFakeBoldText = true
            textSize = 15.5f
            setTextColor(if (dark) 0xFF0E0F12.toInt() else Color.WHITE)
            background = RippleDrawable(
                ColorStateList.valueOf(if (dark) 0x26000000 else 0x33FFFFFF),
                GradientDrawable().apply {
                    setColor(if (dark) 0xFFF5F6F8.toInt() else 0xFF16171A.toInt())
                    cornerRadius = dpF(28f)
                },
                null,
            )
            layoutParams = LinearLayout.LayoutParams(0, dp(52), 1.3f)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                when (GlyphTimerService.state) {
                    GlyphTimerService.STATE_RUNNING -> {
                        GlyphTimerService.sendAction(this@GlyphTimerActivity, GlyphTimerService.ACTION_PAUSE)
                    }
                    GlyphTimerService.STATE_PAUSED -> {
                        GlyphTimerService.sendAction(this@GlyphTimerActivity, GlyphTimerService.ACTION_RESUME)
                        handler.postDelayed(ticker, 100L)
                    }
                    else -> {
                        GlyphTimerService.sendAction(
                            this@GlyphTimerActivity,
                            GlyphTimerService.ACTION_START,
                            selectedMinutes * 60_000L,
                        )
                        handler.postDelayed(ticker, 100L)
                    }
                }
                handler.postDelayed({
                    dialView?.invalidate()
                    updatePrimaryLabel()
                }, 120L)
            }
        }.also { primaryBtn = it }
        ctrlRow.addView(primary)
        root.addView(ctrlRow)
        updatePrimaryLabel()

        shell.addView(root, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        ))

        shell.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            root.setPadding(dp(20), bars.top + dp(6), dp(20), bars.bottom + dp(16))
            insets
        }

        setContentView(shell)
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    private fun updatePrimaryLabel() {
        primaryBtn?.text = when (GlyphTimerService.state) {
            GlyphTimerService.STATE_RUNNING -> "Pause"
            GlyphTimerService.STATE_PAUSED -> "Resume"
            else -> "Start ${selectedMinutes}m"
        }
    }
}

private class GlyphDialView(
    context: Context,
    private val accent: Int,
    private val ink: Int,
    private val subInk: Int,
    private val tickOff: Int,
) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        val cx = width / 2f
        val cy = height / 2f
        val outerR = size * 0.46f

        val state = GlyphTimerService.state
        val total = GlyphTimerService.totalMillis.coerceAtLeast(1000L)
        val remaining = GlyphTimerService.currentRemainingMillis()
        val frac = (remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val sweepDeg = frac * 360.0

        // 30 radial Glyph ticks
        val majorLen = size * 0.085f
        val minorLen = size * 0.045f
        val stroke = (size * 0.011f).coerceAtLeast(2.5f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = stroke
        paint.style = Paint.Style.STROKE

        for (i in 0 until 30) {
            val deg = i * 12.0
            val active = sweepDeg > 0.0 && deg <= sweepDeg
            val innerR = outerR - if (active) majorLen else minorLen
            val rad = Math.toRadians(deg - 90.0)
            paint.color = if (active) ink else tickOff
            canvas.drawLine(
                cx + cos(rad).toFloat() * innerR,
                cy + sin(rad).toFloat() * innerR,
                cx + cos(rad).toFloat() * outerR,
                cy + sin(rad).toFloat() * outerR,
                paint,
            )
        }

        // Accent handle dot orbiting inside the active ticks
        val dotRad = Math.toRadians(sweepDeg - 90.0)
        val orbitR = outerR - majorLen - size * 0.045f
        paint.style = Paint.Style.FILL
        paint.color = if (state == GlyphTimerService.STATE_PAUSED) subInk else accent
        canvas.drawCircle(
            cx + cos(dotRad).toFloat() * orbitR,
            cy + sin(dotRad).toFloat() * orbitR,
            size * 0.026f,
            paint,
        )

        // Centered countdown time + status
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (state == GlyphTimerService.STATE_ENDED) NothingTheme.NOTHING_RED else ink
            typeface = NothingFonts.geistMono(context)
            textSize = size * 0.175f
            textAlign = Paint.Align.CENTER
        }
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subInk
            typeface = NothingFonts.nDot57(context)
            textSize = size * 0.052f
            letterSpacing = 0.12f
            textAlign = Paint.Align.CENTER
        }
        val status = when (state) {
            GlyphTimerService.STATE_RUNNING -> "RUNNING"
            GlyphTimerService.STATE_PAUSED -> "PAUSED"
            GlyphTimerService.STATE_ENDED -> "TIME UP"
            else -> "READY"
        }
        val fm = timePaint.fontMetrics
        val baseY = cy - (fm.ascent + fm.descent) / 2f - size * 0.02f
        canvas.drawText(GlyphTimerService.formatTime(remaining), cx, baseY, timePaint)
        canvas.drawText(status, cx, baseY + size * 0.105f, statusPaint)
    }
}
