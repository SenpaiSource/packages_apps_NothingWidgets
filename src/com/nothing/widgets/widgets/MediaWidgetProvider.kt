/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import com.nothing.widgets.R
import com.nothing.widgets.service.MediaTrackerService
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.AppIntentResolver
import kotlin.math.min

/**
 * 1:1 Nothing OS 5.0 Media Player 4x2 widget with album art and interactive transport controls.
 */
class MediaWidgetProvider : BaseNothingWidgetProvider() {
    override val defaultWidthDp = 340
    override val defaultHeightDp = 170

    override fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int) {
        val palette = NothingTheme.resolve(context, appWidgetId)
        val (w, h) = resolveSizePx(context, mgr, appWidgetId)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val minSide = min(w, h).toFloat()
        NothingTheme.drawCardBackground(
            canvas,
            RectF(0f, 0f, w.toFloat(), h.toFloat()),
            minSide * 0.16f,
            palette,
        )

        val pad = minSide * 0.10f
        val artSize = h - pad * 2f
        val artRect = RectF(pad, pad, pad + artSize, pad + artSize)
        val art = MediaTrackerService.albumArt
        if (art != null) {
            canvas.save()
            val p = Path().apply { addRoundRect(artRect, minSide * 0.11f, minSide * 0.11f, Path.Direction.CW) }
            canvas.clipPath(p)
            CollectorWidget2x2Provider.drawCenterCrop(canvas, art, artRect)
            canvas.restore()
        } else {
            val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.containerTertiary }
            canvas.drawRoundRect(artRect, minSide * 0.11f, minSide * 0.11f, ph)
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.textSecondary
                typeface = NothingFonts.nDot55(context)
                textSize = artSize * 0.34f
                textAlign = Paint.Align.CENTER
            }
            val fm = notePaint.fontMetrics
            canvas.drawText("♪", artRect.centerX(), artRect.centerY() - (fm.ascent + fm.descent) / 2f, notePaint)
        }

        val textX = artRect.right + pad * 0.9f
        val maxTextW = (w - textX - pad).coerceAtLeast(40f)
        val title = MediaTrackerService.trackTitle.ifBlank { "No media playing" }
        val artist = MediaTrackerService.trackArtist.ifBlank { "Tap to open music" }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = NothingFonts.nTypeHeadline(context)
            textSize = minSide * 0.13f
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            typeface = NothingFonts.geistRegular(context)
            textSize = minSide * 0.095f
        }
        val clippedTitle = TextUtils.ellipsize(title, TextPaint(titlePaint), maxTextW, TextUtils.TruncateAt.END).toString()
        val clippedArtist = TextUtils.ellipsize(artist, TextPaint(artistPaint), maxTextW, TextUtils.TruncateAt.END).toString()

        canvas.drawText(clippedTitle, textX, pad + titlePaint.textSize * 1.1f, titlePaint)
        canvas.drawText(clippedArtist, textX, pad + titlePaint.textSize * 2.2f, artistPaint)

        val rv = RemoteViews(context.packageName, R.layout.widget_media)
        rv.setImageViewBitmap(R.id.media_bg_image, bmp)
        rv.setTextViewText(R.id.media_play_pause, if (MediaTrackerService.isPlaying) "❚❚" else "▶")
        rv.setTextColor(R.id.media_prev, palette.textPrimary)
        rv.setTextColor(R.id.media_play_pause, palette.textPrimary)
        rv.setTextColor(R.id.media_next, palette.textPrimary)

        rv.setOnClickPendingIntent(
            R.id.media_bg_image,
            AppIntentResolver.pendingActivity(
                context,
                4000 + appWidgetId,
                AppIntentResolver.mediaAppIntent(context, MediaTrackerService.mediaPackage),
            ),
        )
        rv.setOnClickPendingIntent(
            R.id.media_prev,
            AppIntentResolver.pendingBroadcast(
                context,
                4010 + appWidgetId,
                Intent(context, MediaWidgetProvider::class.java).setAction(ACTION_PREV),
            ),
        )
        rv.setOnClickPendingIntent(
            R.id.media_play_pause,
            AppIntentResolver.pendingBroadcast(
                context,
                4020 + appWidgetId,
                Intent(context, MediaWidgetProvider::class.java).setAction(ACTION_PLAY_PAUSE),
            ),
        )
        rv.setOnClickPendingIntent(
            R.id.media_next,
            AppIntentResolver.pendingBroadcast(
                context,
                4030 + appWidgetId,
                Intent(context, MediaWidgetProvider::class.java).setAction(ACTION_NEXT),
            ),
        )
        mgr.updateAppWidget(appWidgetId, rv)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PLAY_PAUSE -> {
                MediaTrackerService.playPause()
                MediaTrackerService.notifyWidgets(context)
                return
            }
            ACTION_NEXT -> {
                MediaTrackerService.skipNext()
                MediaTrackerService.notifyWidgets(context)
                return
            }
            ACTION_PREV -> {
                MediaTrackerService.skipPrev()
                MediaTrackerService.notifyWidgets(context)
                return
            }
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.nothing.widgets.MEDIA_PLAY_PAUSE"
        const val ACTION_NEXT = "com.nothing.widgets.MEDIA_NEXT"
        const val ACTION_PREV = "com.nothing.widgets.MEDIA_PREV"
    }
}
