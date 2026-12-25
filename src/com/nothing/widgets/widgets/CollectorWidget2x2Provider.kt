/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingPalette
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.CollectorConfigActivity
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs
import kotlin.math.min

/**
 * 1:1 port of Nothing OS 5.0 Collectors 2x2 widget (Rectangle, Circle, and Outline styles).
 * Tapping cycles through collected items; tapping when empty opens the photo picker/configurator.
 */
class CollectorWidget2x2Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 170
    override val defaultHeightDp = 170

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val uris = WidgetPrefs.getCollectorUris(context, appWidgetId)
        val style = WidgetPrefs.getCollectorStyle(context, appWidgetId)
        val label = WidgetPrefs.getCollectorLabel(context, appWidgetId)
        val idx = WidgetPrefs.getCollectorIndex(context, appWidgetId).coerceIn(0, (uris.size - 1).coerceAtLeast(0))

        val click = if (uris.size > 1) {
            AppIntentResolver.pendingBroadcast(
                context,
                2500 + appWidgetId,
                Intent(context, CollectorWidget2x2Provider::class.java).apply {
                    action = ACTION_NEXT_COLLECTOR
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                },
            )
        } else {
            AppIntentResolver.pendingActivity(
                context,
                2500 + appWidgetId,
                Intent(context, CollectorConfigActivity::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                },
            )
        }

        val currentBmp = uris.getOrNull(idx)?.let { decodeUriSampled(context, it, 512) }
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            drawCollectorCard(context, canvas, w, h, palette, style, label, currentBmp, idx, uris.size)
        }
        currentBmp?.recycle()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_NEXT_COLLECTOR) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetPrefs.advanceCollectorIndex(context, id)
                updateWidget(context, AppWidgetManager.getInstance(context), id)
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_NEXT_COLLECTOR = "com.nothing.widgets.ACTION_NEXT_COLLECTOR"

        fun decodeUriSampled(context: Context, uriStr: String, maxDim: Int): Bitmap? {
            return runCatching {
                val uri = Uri.parse(uriStr)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                var sample = 1
                while (opts.outWidth / sample > maxDim * 2 || opts.outHeight / sample > maxDim * 2) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                }
            }.getOrNull()
        }

        fun drawCollectorCard(
            context: Context,
            canvas: Canvas,
            w: Int,
            h: Int,
            palette: NothingPalette,
            style: String,
            label: String,
            bmp: Bitmap?,
            index: Int,
            total: Int,
        ) {
            val minSide = min(w, h).toFloat()
            val isCircle = style == "circle"
            val isOutline = style == "outline"
            val radius = if (isCircle) minSide / 2f else minSide * 0.16f
            val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())

            NothingTheme.drawCardBackground(canvas, rect, radius, palette, circle = isCircle)

            if (bmp != null) {
                canvas.save()
                val pad = if (isOutline) minSide * 0.085f else minSide * 0.03f
                val imgRect = RectF(pad, pad, w - pad, h - pad)
                val clip = Path()
                if (isCircle) {
                    clip.addCircle(imgRect.centerX(), imgRect.centerY(), min(imgRect.width(), imgRect.height()) / 2f, Path.Direction.CW)
                } else {
                    val cr = (radius - pad * 0.6f).coerceAtLeast(minSide * 0.08f)
                    clip.addRoundRect(imgRect, cr, cr, Path.Direction.CW)
                }
                canvas.clipPath(clip)
                drawCenterCrop(canvas, bmp, imgRect)
                canvas.restore()

                if (isOutline) {
                    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.style = Paint.Style.STROKE
                        color = palette.textPrimary
                        strokeWidth = (minSide * 0.014f).coerceAtLeast(2.5f)
                        pathEffect = DashPathEffect(floatArrayOf(minSide * 0.03f, minSide * 0.02f), 0f)
                    }
                    val cr = (radius - pad * 0.6f).coerceAtLeast(minSide * 0.08f)
                    canvas.drawRoundRect(imgRect, cr, cr, strokePaint)
                }

                // Subtle item counter pill if multiple items collected
                if (total > 1) {
                    val pillText = "${index + 1}/$total"
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFFFFFFFF.toInt()
                        typeface = NothingFonts.geistMono(context)
                        textSize = minSide * 0.07f
                    }
                    val tw = tp.measureText(pillText)
                    val ph = minSide * 0.13f
                    val pw = tw + ph * 0.9f
                    val px = if (isCircle) (w - pw) / 2f else w - pw - minSide * 0.08f
                    val py = h - ph - minSide * 0.08f
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt() }
                    canvas.drawRoundRect(RectF(px, py, px + pw, py + ph), ph / 2f, ph / 2f, bgPaint)
                    val fm = tp.fontMetrics
                    canvas.drawText(pillText, px + (pw - tw) / 2f, py + ph / 2f - (fm.ascent + fm.descent) / 2f, tp)
                }
            } else {
                // Empty Collector placeholder with Nothing dot-matrix + icon
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textSecondary
                    this.style = Paint.Style.STROKE
                    strokeWidth = (minSide * 0.016f).coerceAtLeast(2.5f)
                    strokeCap = Paint.Cap.ROUND
                }
                val cx = w / 2f
                val cy = h * 0.44f
                val plus = minSide * 0.09f
                canvas.drawLine(cx - plus, cy, cx + plus, cy, p)
                canvas.drawLine(cx, cy - plus, cx, cy + plus, p)

                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textPrimary
                    typeface = NothingFonts.nDot55(context)
                    textSize = minSide * 0.095f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(label.uppercase(), cx, h * 0.72f, tp)
                val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textSecondary
                    typeface = NothingFonts.geistRegular(context)
                    textSize = minSide * 0.068f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("Tap to collect", cx, h * 0.83f, sub)
            }
        }

        fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, dst: RectF) {
            val bw = bmp.width.toFloat()
            val bh = bmp.height.toFloat()
            val scale = maxOf(dst.width() / bw, dst.height() / bh)
            val srcW = dst.width() / scale
            val srcH = dst.height() / scale
            val sx = ((bw - srcW) / 2f).toInt().coerceAtLeast(0)
            val sy = ((bh - srcH) / 2f).toInt().coerceAtLeast(0)
            val src = Rect(sx, sy, (sx + srcW).toInt().coerceAtMost(bmp.width), (sy + srcH).toInt().coerceAtMost(bmp.height))
            canvas.drawBitmap(bmp, src, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
    }
}
