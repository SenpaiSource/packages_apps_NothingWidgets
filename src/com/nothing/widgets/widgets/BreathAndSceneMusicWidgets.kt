/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.nothing.widgets.service.AmbientSoundService
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingPalette
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.BreathingActivity
import com.nothing.widgets.util.AppIntentResolver
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val ACTION_TOGGLE_SCENE = "com.nothing.widgets.ACTION_TOGGLE_SCENE_MUSIC"

private fun drawBreathCard(
    context: Context,
    canvas: Canvas,
    w: Int,
    h: Int,
    palette: NothingPalette,
    title: String,
    pattern: String,
    accent: Int,
) {
    val minSide = min(w, h).toFloat()
    NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), minSide * 0.16f, palette)
    val cx = w / 2f
    val cy = h * 0.44f
    val outerR = minSide * 0.29f
    val innerR = minSide * 0.18f
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    for (i in 0 until 16) {
        val rad = Math.toRadians(i * 22.5)
        dotPaint.color = accent
        dotPaint.alpha = 220
        canvas.drawCircle(cx + cos(rad).toFloat() * outerR, cy + sin(rad).toFloat() * outerR, minSide * 0.022f, dotPaint)
        dotPaint.color = palette.textPrimary
        dotPaint.alpha = 140
        canvas.drawCircle(cx + cos(rad + 0.19).toFloat() * innerR, cy + sin(rad + 0.19).toFloat() * innerR, minSide * 0.017f, dotPaint)
    }
    val lbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.textPrimary
        typeface = NothingFonts.nTypeHeadline(context)
        textSize = minSide * 0.125f
        textAlign = Paint.Align.CENTER
    }
    val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.textSecondary
        typeface = NothingFonts.nDot57(context)
        textSize = minSide * 0.08f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(title, cx, h - minSide * 0.17f, lbl)
    canvas.drawText(pattern, cx, h - minSide * 0.08f, sub)
}

class BreathCalmWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            6800 + appWidgetId,
            Intent(context, BreathingActivity::class.java).putExtra(BreathingActivity.EXTRA_MODE, BreathingActivity.MODE_CALM),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            drawBreathCard(context, canvas, w, h, palette, "Calm", "4 · 4 · 4 · 4", palette.accentRed)
        }
    }
}

class BreathFocusWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            6850 + appWidgetId,
            Intent(context, BreathingActivity::class.java).putExtra(BreathingActivity.EXTRA_MODE, BreathingActivity.MODE_FOCUS),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            drawBreathCard(context, canvas, w, h, palette, "Focus", "4 · 4 · 4", palette.textPrimary)
        }
    }
}

class BreathRelaxWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingActivity(
            context,
            6900 + appWidgetId,
            Intent(context, BreathingActivity::class.java).putExtra(BreathingActivity.EXTRA_MODE, BreathingActivity.MODE_RELAX),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            drawBreathCard(context, canvas, w, h, palette, "Relax", "4 · 7 · 8", palette.accentBlue)
        }
    }
}

private fun drawSceneMusicCard(
    context: Context,
    canvas: Canvas,
    w: Int,
    h: Int,
    palette: NothingPalette,
    title: String,
    scene: String,
) {
    val playing = AmbientSoundService.activeScene == scene
    val minSide = min(w, h).toFloat()
    NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), minSide * 0.16f, palette)
    val pad = minSide * 0.12f

    // Top status pill dot
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (playing) palette.accentRed else palette.textTertiary
        style = Paint.Style.FILL
    }
    canvas.drawCircle(w - pad - minSide * 0.04f, pad + minSide * 0.04f, minSide * 0.04f, dotPaint)

    // Minimalist dot-wave equalizer motif
    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeWidth = (minSide * 0.036f).coerceAtLeast(3f)
    }
    val heights = if (playing) floatArrayOf(0.18f, 0.34f, 0.24f, 0.42f, 0.28f, 0.16f)
    else floatArrayOf(0.10f, 0.18f, 0.12f, 0.24f, 0.15f, 0.09f)
    val startX = pad + minSide * 0.05f
    val span = (w - pad * 2f - minSide * 0.10f).coerceAtLeast(10f)
    val cy = h * 0.44f
    heights.forEachIndexed { idx, frac ->
        val bx = startX + span * idx / (heights.size - 1)
        val halfH = minSide * frac * 0.55f
        barPaint.color = if (playing && idx % 2 == 1) palette.accentRed else palette.textPrimary
        canvas.drawLine(bx, cy - halfH, bx, cy + halfH, barPaint)
    }

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = palette.textPrimary
        typeface = NothingFonts.nTypeHeadline(context)
        textSize = minSide * 0.125f
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (playing) palette.accentRed else palette.textSecondary
        typeface = NothingFonts.nDot57(context)
        textSize = minSide * 0.082f
    }
    canvas.drawText(title, pad, h - pad - subPaint.textSize * 1.35f, titlePaint)
    canvas.drawText(if (playing) "PLAYING" else "TAP TO PLAY", pad, h - pad, subPaint)
}

class SceneMusicCalmWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingBroadcast(
            context,
            6950 + appWidgetId,
            Intent(context, SceneMusicCalmWidgetProvider::class.java).setAction(ACTION_TOGGLE_SCENE),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            drawSceneMusicCard(context, canvas, w, h, palette, "Calm & Rest", AmbientSoundService.SCENE_CALM)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE_SCENE) {
            AmbientSoundService.toggle(context, AmbientSoundService.SCENE_CALM)
            return
        }
        super.onReceive(context, intent)
    }
}

class SceneMusicFocusWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingBroadcast(
            context,
            7000 + appWidgetId,
            Intent(context, SceneMusicFocusWidgetProvider::class.java).setAction(ACTION_TOGGLE_SCENE),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            drawSceneMusicCard(context, canvas, w, h, palette, "Focus", AmbientSoundService.SCENE_FOCUS)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE_SCENE) {
            AmbientSoundService.toggle(context, AmbientSoundService.SCENE_FOCUS)
            return
        }
        super.onReceive(context, intent)
    }
}

class SceneMusicSleepWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val click = AppIntentResolver.pendingBroadcast(
            context,
            7050 + appWidgetId,
            Intent(context, SceneMusicSleepWidgetProvider::class.java).setAction(ACTION_TOGGLE_SCENE),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            drawSceneMusicCard(context, canvas, w, h, palette, "Sleep", AmbientSoundService.SCENE_SLEEP)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE_SCENE) {
            AmbientSoundService.toggle(context, AmbientSoundService.SCENE_SLEEP)
            return
        }
        super.onReceive(context, intent)
    }
}
