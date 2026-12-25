/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Interactive guided breathing session launched by Nothing OS 5.0 Breathing Break widgets
 * (Calm 4-4-4-4, Focus 4-4-4, Relax 4-7-8) with dot-matrix animated rings and haptics.
 */
class BreathingActivity : Activity() {
    private var animator: ValueAnimator? = null
    private lateinit var phaseView: TextView
    private lateinit var countView: TextView
    private lateinit var dotRing: DotBreathView
    private var running = false
    private var stepIndex = 0
    private var stepRemainingMs = 0L
    private var totalCycleDone = 0

    private lateinit var phases: List<Pair<String, Long>>
    private var accentColor = NothingTheme.NOTHING_RED
    private var vibrator: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_CALM
        vibrator = getSystemService(Vibrator::class.java)
        val title: String
        val subtitle: String
        when (mode) {
            MODE_FOCUS -> {
                title = "Focus"
                subtitle = "4 · 4 · 4 box breathing to sharpen attention"
                phases = listOf("INHALE" to 4000L, "HOLD" to 4000L, "EXHALE" to 4000L)
                accentColor = NothingTheme.NOTHING_RED
            }
            MODE_RELAX -> {
                title = "Relax"
                subtitle = "4 · 7 · 8 calm breath to ease tension"
                phases = listOf("INHALE" to 4000L, "HOLD" to 7000L, "EXHALE" to 8000L)
                accentColor = NothingTheme.NOTHING_BLUE
            }
            else -> {
                title = "Calm"
                subtitle = "4 · 4 · 4 · 4 steady rhythm for balance"
                phases = listOf("INHALE" to 4000L, "HOLD" to 4000L, "EXHALE" to 4000L, "HOLD" to 4000L)
                accentColor = NothingTheme.NOTHING_RED
            }
        }

        WidgetConfigChrome.scaffold(
            this,
            title = title,
            subtitle = subtitle,
            primaryLabel = "Finish",
            onPrimary = { finish() },
        ) { body, p ->
            val d = resources.displayMetrics.density
            val holder = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (280 * d).toInt(),
                ).apply { topMargin = (20 * d).toInt() }
            }
            dotRing = DotBreathView(this, p.dark, accentColor)
            holder.addView(dotRing, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ))
            val center = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            phaseView = TextView(this).apply {
                text = "READY"
                typeface = NothingFonts.nDot57(this@BreathingActivity)
                textSize = 14f
                letterSpacing = 0.14f
                setTextColor(accentColor)
                gravity = Gravity.CENTER
            }
            countView = TextView(this).apply {
                text = "TAP TO START"
                typeface = NothingFonts.nTypeRegular(this@BreathingActivity)
                textSize = 22f
                setTextColor(p.ink)
                gravity = Gravity.CENTER
                setPadding(0, (8 * d).toInt(), 0, 0)
            }
            center.addView(phaseView)
            center.addView(countView)
            holder.addView(center, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ))
            holder.setOnClickListener {
                if (running) pauseSession() else startPhase(stepIndex)
            }
            body.addView(holder)

            body.addView(WidgetConfigChrome.secondaryPill(this, p, "Reset") {
                pauseSession()
                stepIndex = 0
                totalCycleDone = 0
                phaseView.text = "READY"
                countView.text = "TAP TO START"
                dotRing.setProgress(0.35f)
            })
        }
        startPhase(0)
    }

    private fun startPhase(idx: Int) {
        animator?.cancel()
        running = true
        stepIndex = idx % phases.size
        val (label, durationMs) = phases[stepIndex]
        phaseView.text = label
        runCatching {
            vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        }
        val from = when (label) {
            "INHALE" -> 0.35f
            "EXHALE" -> 1.0f
            else -> if (stepIndex == 1) 1.0f else 0.35f
        }
        val to = when (label) {
            "INHALE" -> 1.0f
            "EXHALE" -> 0.35f
            else -> from
        }
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                dotRing.setProgress(from + (to - from) * f)
                val secLeft = (((1f - f) * durationMs) / 1000f).toInt() + 1
                countView.text = "${secLeft}s"
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    cancelled = true
                }
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!cancelled && running) {
                        val next = (stepIndex + 1) % phases.size
                        if (next == 0) totalCycleDone++
                        startPhase(next)
                    }
                }
            })
            start()
        }
    }

    private fun pauseSession() {
        running = false
        animator?.cancel()
        phaseView.text = "PAUSED"
    }

    override fun onDestroy() {
        running = false
        animator?.cancel()
        super.onDestroy()
    }

    private class DotBreathView(
        context: Context,
        private val dark: Boolean,
        private val accent: Int,
    ) : View(context) {
        private var progress = 0.35f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        fun setProgress(p: Float) {
            progress = p.coerceIn(0.25f, 1f)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val maxR = min(width, height) * 0.44f
            val outerR = maxR * (0.55f + 0.42f * progress)
            val innerR = outerR * 0.72f
            val dotR = min(width, height) * 0.017f
            val count = 24

            for (i in 0 until count) {
                val rad = Math.toRadians(i * (360.0 / count))
                paint.color = accent
                paint.alpha = (95 + (160 * progress).toInt()).coerceIn(60, 255)
                canvas.drawCircle(
                    cx + cos(rad).toFloat() * outerR,
                    cy + sin(rad).toFloat() * outerR,
                    dotR,
                    paint,
                )
                paint.color = if (dark) 0xFFFFFFFF.toInt() else 0xFF1A1B1E.toInt()
                paint.alpha = (45 + (95 * progress).toInt()).coerceIn(30, 160)
                canvas.drawCircle(
                    cx + cos(rad + 0.13).toFloat() * innerR,
                    cy + sin(rad + 0.13).toFloat() * innerR,
                    dotR * 0.78f,
                    paint,
                )
            }
        }
    }

    companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_CALM = "calm"
        const val MODE_FOCUS = "focus"
        const val MODE_RELAX = "relax"
    }
}
