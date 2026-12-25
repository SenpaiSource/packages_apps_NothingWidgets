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
import com.nothing.widgets.service.AwayTimeSummary
import com.nothing.widgets.service.AwayTimeTracker
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingPalette
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.ui.AwayTimeSettingsActivity
import com.nothing.widgets.util.AppIntentResolver
import com.nothing.widgets.util.WidgetPrefs
import kotlin.math.max
import kotlin.math.min

/**
 * 1:1 port of Nothing OS 5.0 Away Time 2x2 widget (AwayTimeBarView geometry & NType82 typography).
 */
class AwayTimeWidget2x2Provider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 110
    override val defaultHeightDp = 110

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val summary = AwayTimeTracker.queryToday(context)
        val colorMode = WidgetPrefs.getAwayColorMode(context)
        val click = AppIntentResolver.pendingActivity(
            context,
            2100 + appWidgetId,
            Intent(context, AwayTimeSettingsActivity::class.java),
        )
        renderToRemoteViews(context, mgr, appWidgetId, click) { canvas, w, h ->
            drawAwayTimeCard(context, canvas, w, h, palette, summary, colorMode, isWide = false)
        }
    }

    companion object {
        private const val MERGE_GAP_PX = 5.0f

        fun drawAwayTimeCard(
            context: Context,
            canvas: Canvas,
            w: Int,
            h: Int,
            palette: NothingPalette,
            summary: AwayTimeSummary,
            colorMode: String,
            isWide: Boolean,
        ) {
            val minSide = min(w, h).toFloat()
            val radius = minSide * 0.16f
            NothingTheme.drawCardBackground(canvas, RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, palette)

            val padH = minSide * 0.085f
            val padV = minSide * 0.085f

            // Exact AwayTimeBarView geometry from NothingCardLab
            val barLeft = padH
            val barRight = w - padH
            val barW = (barRight - barLeft).coerceAtLeast(1f)
            val barH = if (isWide) h * 0.24f else h * 0.19f
            val barTop = padV
            val barRect = RectF(barLeft, barTop, barRight, barTop + barH)
            val barCorner = 0.25f * barH

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.save()
            val clipPath = Path().apply { addRoundRect(barRect, barCorner, barCorner, Path.Direction.CW) }
            canvas.clipPath(clipPath)

            // Track background (lucent container_tertiary)
            paint.style = Paint.Style.FILL
            paint.color = palette.containerTertiary
            canvas.drawRect(barRect, paint)

            // Away intervals merged within MERGE_GAP_PX (exact AwayTimeBarView.onDraw logic)
            paint.color = if (colorMode == "classic_red") palette.accentRed else palette.accentBlue
            val scaled = summary.awayIntervals
                .map { (s, e) -> (barLeft + s * barW) to (barLeft + e * barW) }
                .sortedBy { it.first }
            val merged = mutableListOf<Pair<Float, Float>>()
            for ((s, e) in scaled) {
                val last = merged.lastOrNull()
                if (last == null || s - last.second > MERGE_GAP_PX) {
                    merged.add(s to e)
                } else {
                    merged[merged.lastIndex] = last.first to max(last.second, e)
                }
            }
            val segMaxCorner = (minSide * 0.015f).coerceAtLeast(2f)
            for ((s, rawE) in merged) {
                val e = max(rawE, s + 2f)
                val segCorner = min(segMaxCorner, min((e - s) / 2f, barH / 2f))
                canvas.drawRoundRect(RectF(s, barTop, e, barTop + barH), segCorner, segCorner, paint)
            }
            canvas.restore()

            // Vertical "now" indicator line directly under the bar
            val nowX = barLeft + summary.nowFraction * barW
            val nowTop = barTop + barH + minSide * 0.032f
            val nowH = minSide * 0.065f
            paint.color = palette.textPrimary
            paint.strokeWidth = (minSide * 0.009f).coerceAtLeast(2f)
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(nowX, nowTop, nowX, nowTop + nowH, paint)

            // Bottom labels matching widget_awaytime_2x2.xml:
            // "Away" in Geist Regular + duration "Xh Ym" in NType82-Regular
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.geistRegular(context)
                textSize = minSide * 0.095f
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textPrimary
                typeface = NothingFonts.nTypeRegular(context)
                textSize = minSide * (if (isWide) 0.21f else 0.175f)
            }
            val totalText = AwayTimeTracker.formatDuration(summary.totalAwayMillis)
            val rightVal = if (isWide) AwayTimeTracker.formatDuration(summary.longestSessionMillis) else ""
            val colMaxW = (w - padH * 2f) * (if (isWide) 0.46f else 0.88f)
            val maxMeasured = max(valuePaint.measureText(totalText), if (isWide) valuePaint.measureText(rightVal) else 0f)
            if (maxMeasured > colMaxW && maxMeasured > 0f) {
                valuePaint.textSize *= colMaxW / maxMeasured
            }

            val bottomBaseline = h - padV - minSide * 0.01f
            val labelBaseline = bottomBaseline - valuePaint.textSize * 1.05f
            canvas.drawText("Away", padH, labelBaseline, labelPaint)
            canvas.drawText(
                totalText,
                padH,
                bottomBaseline,
                valuePaint,
            )

            if (isWide) {
                // Right-aligned longest uninterrupted away streak on 4x2
                val rightLabel = "Longest"
                labelPaint.textAlign = Paint.Align.RIGHT
                valuePaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(rightLabel, w - padH, labelBaseline, labelPaint)
                canvas.drawText(rightVal, w - padH, bottomBaseline, valuePaint)
            } else {
                // Subtle dot indicator in bottom-right corner
                paint.style = Paint.Style.FILL
                paint.color = if (colorMode == "classic_red") palette.accentRed else palette.accentBlue
                val dotR = minSide * 0.022f
                canvas.drawCircle(w - padH - dotR, bottomBaseline - dotR * 2f, dotR, paint)
            }
        }
    }
}
