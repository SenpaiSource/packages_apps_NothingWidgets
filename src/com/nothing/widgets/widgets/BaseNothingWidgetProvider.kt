/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.nothing.widgets.R
import kotlin.math.max
import kotlin.math.roundToInt

abstract class BaseNothingWidgetProvider : AppWidgetProvider() {

    protected open val defaultWidthDp: Int = 110
    protected open val defaultHeightDp: Int = 110

    protected data class PreviewSink(
        val width: Int,
        val height: Int,
        var bitmap: Bitmap? = null,
    )

    fun previewAspect(): Float = defaultWidthDp.toFloat() / defaultHeightDp.toFloat().coerceAtLeast(1f)

    fun capturePreviewBitmap(
        context: Context,
        appWidgetId: Int,
        widthPx: Int,
        heightPx: Int,
    ): Bitmap? {
        val sink = PreviewSink(widthPx.coerceAtLeast(80), heightPx.coerceAtLeast(80))
        previewSink.set(sink)
        return try {
            updateWidget(context, AppWidgetManager.getInstance(context), appWidgetId)
            sink.bitmap
        } finally {
            previewSink.remove()
        }
    }

    protected fun currentPreviewSink(): PreviewSink? = previewSink.get()

    companion object {
        private val previewSink = ThreadLocal<PreviewSink?>()
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    protected fun sizeForDp(
        context: Context,
        wDp: Float,
        hDp: Float,
        maxSide: Int = 840,
    ): Pair<Int, Int> {
        val safeW = wDp.coerceAtLeast(40f)
        val safeH = hDp.coerceAtLeast(40f)
        val density = context.resources.displayMetrics.density
        val scale = density.coerceIn(1.5f, 2.5f)
        var rawW = safeW * scale
        var rawH = safeH * scale
        val largest = max(rawW, rawH)
        if (largest > maxSide) {
            val factor = maxSide.toFloat() / largest
            rawW *= factor
            rawH *= factor
        }
        return rawW.roundToInt().coerceAtLeast(80) to rawH.roundToInt().coerceAtLeast(80)
    }

    protected fun getHostSizes(
        context: Context,
        mgr: AppWidgetManager,
        appWidgetId: Int,
    ): List<SizeF> {
        val opts = mgr.getAppWidgetOptions(appWidgetId)
        val sizes = opts.getParcelableArrayList(
            AppWidgetManager.OPTION_APPWIDGET_SIZES,
            SizeF::class.java,
        )?.filter { it.width > 10f && it.height > 10f }.orEmpty()
        if (sizes.isNotEmpty()) {
            return sizes.distinctBy { "${it.width.roundToInt()}x${it.height.roundToInt()}" }.take(4)
        }
        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val wDp = if (isLandscape) {
            (if (maxW > 0) maxW else minW).takeIf { it > 0 } ?: defaultWidthDp
        } else {
            (if (minW > 0) minW else maxW).takeIf { it > 0 } ?: defaultWidthDp
        }
        val hDp = if (isLandscape) {
            (if (minH > 0) minH else maxH).takeIf { it > 0 } ?: defaultHeightDp
        } else {
            (if (maxH > 0) maxH else minH).takeIf { it > 0 } ?: defaultHeightDp
        }
        return listOf(SizeF(wDp.toFloat(), hDp.toFloat()))
    }

    protected fun resolveSizePx(
        context: Context,
        mgr: AppWidgetManager,
        appWidgetId: Int,
    ): Pair<Int, Int> {
        val s = getHostSizes(context, mgr, appWidgetId).first()
        return sizeForDp(context, s.width, s.height)
    }

    protected fun updateWithSizedRemoteViews(
        context: Context,
        mgr: AppWidgetManager,
        appWidgetId: Int,
        buildViews: (Int, Int) -> RemoteViews,
    ) {
        val sizes = getHostSizes(context, mgr, appWidgetId)
        val maxSide = if (sizes.size > 1) 720 else 840
        val rv = if (sizes.size > 1) {
            val map = LinkedHashMap<SizeF, RemoteViews>(sizes.size)
            for (size in sizes) {
                val (w, h) = sizeForDp(context, size.width, size.height, maxSide)
                map[size] = buildViews(w, h)
            }
            RemoteViews(map)
        } else {
            val (w, h) = sizeForDp(context, sizes[0].width, sizes[0].height, maxSide)
            buildViews(w, h)
        }
        mgr.updateAppWidget(appWidgetId, rv)
    }

    protected fun renderToRemoteViews(
        context: Context,
        mgr: AppWidgetManager,
        appWidgetId: Int,
        clickPendingIntent: PendingIntent?,
        draw: (Canvas, Int, Int) -> Unit,
    ) {
        val sink = previewSink.get()
        if (sink != null) {
            val bitmap = Bitmap.createBitmap(sink.width, sink.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            draw(canvas, sink.width, sink.height)
            sink.bitmap = bitmap
            return
        }
        updateWithSizedRemoteViews(context, mgr, appWidgetId) { w, h ->
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            draw(canvas, w, h)
            RemoteViews(context.packageName, R.layout.widget_canvas_root).apply {
                setImageViewBitmap(R.id.widget_canvas_image, bitmap)
                if (clickPendingIntent != null) {
                    setOnClickPendingIntent(R.id.widget_canvas_root, clickPendingIntent)
                }
            }
        }
    }

    abstract fun updateWidget(context: Context, mgr: AppWidgetManager, appWidgetId: Int)
}
