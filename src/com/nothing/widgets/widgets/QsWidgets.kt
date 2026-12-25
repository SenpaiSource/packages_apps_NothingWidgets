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
import android.graphics.Path
import android.graphics.RectF
import com.nothing.widgets.service.QsTileType
import com.nothing.widgets.service.QsToggleHelper
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingPalette
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val ACTION_QS_TOGGLE = "com.nothing.widgets.ACTION_QS_TOGGLE"

private fun drawQsIcon(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    r: Float,
    type: QsTileType,
    color: Int,
    cutoutColor: Int,
) {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = (r * 0.16f).coerceAtLeast(2.2f)
    }
    when (type) {
        QsTileType.TORCH -> {
            // Classic Nothing OS flashlight glyph (matches screenshot exactly!)
            val headW = r * 0.72f
            val headTop = cy - r * 0.88f
            val headBot = cy - r * 0.44f
            canvas.drawRect(cx - headW / 2f, headTop, cx + headW / 2f, headBot, fill)
            val neck = Path().apply {
                moveTo(cx - headW / 2f, headBot + r * 0.06f)
                lineTo(cx + headW / 2f, headBot + r * 0.06f)
                lineTo(cx + r * 0.22f, cy - r * 0.12f)
                lineTo(cx + r * 0.22f, cy + r * 0.82f)
                lineTo(cx - r * 0.22f, cy + r * 0.82f)
                lineTo(cx - r * 0.22f, cy - r * 0.12f)
                close()
            }
            canvas.drawPath(neck, fill)
            // Small power dot punchout inside handle
            canvas.drawCircle(cx, cy + r * 0.20f, r * 0.09f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = cutoutColor
                style = Paint.Style.FILL
            })
        }
        QsTileType.WIFI -> {
            for (k in 0..2) {
                val ar = r * (0.34f + k * 0.26f)
                canvas.drawArc(RectF(cx - ar, cy + r * 0.38f - ar * 1.35f, cx + ar, cy + r * 0.38f + ar * 0.65f), 225f, 90f, false, stroke)
            }
            canvas.drawCircle(cx, cy + r * 0.45f, r * 0.13f, fill)
        }
        QsTileType.BLUETOOTH -> {
            val p = Path().apply {
                moveTo(cx, cy - r * 0.72f)
                lineTo(cx, cy + r * 0.72f)
                lineTo(cx + r * 0.42f, cy + r * 0.32f)
                lineTo(cx - r * 0.38f, cy - r * 0.36f)
                moveTo(cx, cy - r * 0.72f)
                lineTo(cx + r * 0.42f, cy - r * 0.32f)
                lineTo(cx - r * 0.38f, cy + r * 0.36f)
            }
            canvas.drawPath(p, stroke)
        }
        QsTileType.DND -> {
            canvas.drawCircle(cx, cy, r * 0.68f, stroke)
            canvas.drawLine(cx - r * 0.34f, cy, cx + r * 0.34f, cy, stroke)
        }
        QsTileType.DARK_THEME -> {
            val moon = Path().apply {
                addCircle(cx - r * 0.08f, cy, r * 0.62f, Path.Direction.CW)
            }
            val cut = Path().apply {
                addCircle(cx + r * 0.28f, cy - r * 0.18f, r * 0.50f, Path.Direction.CW)
            }
            moon.op(cut, Path.Op.DIFFERENCE)
            canvas.drawPath(moon, fill)
        }
        QsTileType.RINGER -> {
            val bell = Path().apply {
                moveTo(cx - r * 0.54f, cy + r * 0.36f)
                lineTo(cx + r * 0.54f, cy + r * 0.36f)
                lineTo(cx + r * 0.36f, cy - r * 0.20f)
                arcTo(RectF(cx - r * 0.36f, cy - r * 0.64f, cx + r * 0.36f, cy + r * 0.08f), 0f, -180f, false)
                close()
            }
            canvas.drawPath(bell, fill)
            canvas.drawCircle(cx, cy + r * 0.56f, r * 0.14f, fill)
        }
        QsTileType.AIRPLANE -> {
            val p = Path().apply {
                moveTo(cx, cy - r * 0.72f)
                lineTo(cx + r * 0.16f, cy - r * 0.18f)
                lineTo(cx + r * 0.72f, cy + r * 0.14f)
                lineTo(cx + r * 0.72f, cy + r * 0.32f)
                lineTo(cx + r * 0.16f, cy + r * 0.14f)
                lineTo(cx + r * 0.12f, cy + r * 0.54f)
                lineTo(cx + r * 0.32f, cy + r * 0.68f)
                lineTo(cx - r * 0.32f, cy + r * 0.68f)
                lineTo(cx - r * 0.12f, cy + r * 0.54f)
                lineTo(cx - r * 0.16f, cy + r * 0.14f)
                lineTo(cx - r * 0.72f, cy + r * 0.32f)
                lineTo(cx - r * 0.72f, cy + r * 0.14f)
                lineTo(cx - r * 0.16f, cy - r * 0.18f)
                close()
            }
            canvas.drawPath(p, fill)
        }
        else -> {
            // Crisp sun/gear/toggle dot-ring fallback
            canvas.drawCircle(cx, cy, r * 0.32f, fill)
            for (i in 0 until 8) {
                val rad = Math.toRadians(i * 45.0)
                canvas.drawLine(
                    cx + cos(rad).toFloat() * r * 0.50f,
                    cy + sin(rad).toFloat() * r * 0.50f,
                    cx + cos(rad).toFloat() * r * 0.72f,
                    cy + sin(rad).toFloat() * r * 0.72f,
                    stroke,
                )
            }
        }
    }
}

private fun drawQsCardBackground(
    canvas: Canvas,
    rect: RectF,
    radius: Float,
    palette: NothingPalette,
    active: Boolean,
    circle: Boolean = false,
) {
    if (active) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (palette.isDark) 0xFFF2F3F7.toInt() else palette.accentRed
            style = Paint.Style.FILL
        }
        if (circle) {
            canvas.drawCircle(rect.centerX(), rect.centerY(), min(rect.width(), rect.height()) / 2f, fill)
        } else {
            canvas.drawRoundRect(rect, radius, radius, fill)
        }
    } else {
        NothingTheme.drawCardBackground(canvas, rect, radius, palette, circle = circle)
    }
}

class QsWidgetSmallProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 50
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val type = QsTileType.fromId(WidgetPrefs.getQsTileType(context, appWidgetId))
        if (type == QsTileType.TORCH) {
            QsToggleHelper.ensureTorchCallback(context) {
                updateWidget(context, mgr, appWidgetId)
            }
        }
        val palette = NothingTheme.resolve(context, appWidgetId)
        val active = QsToggleHelper.isActive(context, type)
        val click = AppIntentResolver.pendingBroadcast(
            context,
            6500 + appWidgetId,
            Intent(context, QsWidgetSmallProvider::class.java).apply {
                action = ACTION_QS_TOGGLE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val cx = w / 2f
            val cy = h / 2f
            val r = minSide / 2f
            drawQsCardBackground(canvas, RectF(cx - r, cy - r, cx + r, cy + r), r, palette, active, circle = true)
            val fg = if (active) (if (palette.isDark) 0xFF141518.toInt() else 0xFFFFFFFF.toInt()) else palette.textPrimary
            val cutout = if (active) (if (palette.isDark) 0xFFF2F3F7.toInt() else palette.accentRed) else palette.containerBackdrop
            drawQsIcon(canvas, cx, cy, r * 0.44f, type, fg, cutout)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_QS_TOGGLE) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val type = QsTileType.fromId(WidgetPrefs.getQsTileType(context, id))
                QsToggleHelper.toggle(context, type)
                updateWidget(context, AppWidgetManager.getInstance(context), id)
            }
            return
        }
        super.onReceive(context, intent)
    }
}

/**
 * 1:1 Nothing OS 5.0 Quick Settings 2x1 pill widget (default: Torch, matching the screenshot!).
 */
class QsWidgetMediumProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 50

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val type = QsTileType.fromId(WidgetPrefs.getQsTileType(context, appWidgetId))
        if (type == QsTileType.TORCH) {
            QsToggleHelper.ensureTorchCallback(context) {
                updateWidget(context, mgr, appWidgetId)
            }
        }
        val palette = NothingTheme.resolve(context, appWidgetId)
        val active = QsToggleHelper.isActive(context, type)
        val click = AppIntentResolver.pendingBroadcast(
            context,
            6600 + appWidgetId,
            Intent(context, QsWidgetMediumProvider::class.java).apply {
                action = ACTION_QS_TOGGLE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            val radius = min(h * 0.48f, minSide * 0.49f)
            drawQsCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette, active)

            val fg = if (active) (if (palette.isDark) 0xFF141518.toInt() else 0xFFFFFFFF.toInt()) else palette.textPrimary
            val cutout = if (active) (if (palette.isDark) 0xFFF2F3F7.toInt() else palette.accentRed) else palette.containerBackdrop
            val subFg = if (active) fg else palette.textPrimary
            val iconCx = w * 0.24f
            val iconCy = h * 0.50f
            drawQsIcon(canvas, iconCx, iconCy, minSide * 0.22f, type, fg, cutout)

            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = subFg
                alpha = if (active) 255 else 210
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.24f
            }
            val fm = lblPaint.fontMetrics
            canvas.drawText(
                if (type == QsTileType.RINGER) QsToggleHelper.statusText(context, type) else type.label,
                w * 0.36f,
                iconCy - (fm.ascent + fm.descent) / 2f,
                lblPaint,
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_QS_TOGGLE) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val type = QsTileType.fromId(WidgetPrefs.getQsTileType(context, id))
                QsToggleHelper.toggle(context, type)
                updateWidget(context, AppWidgetManager.getInstance(context), id)
            }
            return
        }
        super.onReceive(context, intent)
    }
}

class QsWidgetLargeProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val type = QsTileType.fromId(WidgetPrefs.getQsTileType(context, appWidgetId))
        if (type == QsTileType.TORCH) {
            QsToggleHelper.ensureTorchCallback(context) {
                updateWidget(context, mgr, appWidgetId)
            }
        }
        val palette = NothingTheme.resolve(context, appWidgetId)
        val active = QsToggleHelper.isActive(context, type)
        val click = AppIntentResolver.pendingBroadcast(
            context,
            6700 + appWidgetId,
            Intent(context, QsWidgetLargeProvider::class.java).apply {
                action = ACTION_QS_TOGGLE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            val minSide = min(w, h).toFloat()
            drawQsCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), minSide * 0.16f, palette, active)

            val fg = if (active) (if (palette.isDark) 0xFF141518.toInt() else 0xFFFFFFFF.toInt()) else palette.textPrimary
            val cutout = if (active) (if (palette.isDark) 0xFFF2F3F7.toInt() else palette.accentRed) else palette.containerBackdrop
            val subFg = if (active) (if (palette.isDark) 0xAA141518.toInt() else 0xCCFFFFFF.toInt()) else palette.textSecondary
            val pad = minSide * 0.12f

            drawQsIcon(canvas, pad + minSide * 0.12f, pad + minSide * 0.12f, minSide * 0.13f, type, fg, cutout)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fg
                typeface = NothingFonts.nTypeHeadline(context)
                textSize = minSide * 0.145f
            }
            val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = subFg
                typeface = NothingFonts.nDot57(context)
                textSize = minSide * 0.095f
            }
            canvas.drawText(type.label, pad, h - pad - statusPaint.textSize * 1.35f, titlePaint)
            canvas.drawText(QsToggleHelper.statusText(context, type).uppercase(), pad, h - pad, statusPaint)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_QS_TOGGLE) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val type = QsTileType.fromId(WidgetPrefs.getQsTileType(context, id))
                QsToggleHelper.toggle(context, type)
                updateWidget(context, AppWidgetManager.getInstance(context), id)
            }
            return
        }
        super.onReceive(context, intent)
    }
}
