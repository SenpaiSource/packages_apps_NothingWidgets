/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.app.AppOpsManager
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.widgets.BaseNothingWidgetProvider
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Draws a solid theme background with a rounded-rectangle transparent hole directly behind
 * the preview view so the user's real home screen wallpaper shines through cleanly.
 */
class WallpaperCutoutLayout(
    context: Context,
    private val bgColor: Int,
) : FrameLayout(context) {

    private var holeView: View? = null
    private var holeRadius = 0f
    private val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val selfLoc = IntArray(2)
    private val holeLoc = IntArray(2)
    private val holeRect = RectF()

    init {
        setWillNotDraw(false)
    }

    fun attachHoleView(view: View, radiusPx: Float) {
        holeView = view
        holeRadius = radiusPx
        view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> invalidate() }
        post { invalidate() }
    }

    override fun dispatchDraw(canvas: Canvas) {
        canvas.drawColor(bgColor)
        val hv = holeView
        if (hv != null && hv.width > 0 && hv.height > 0) {
            getLocationInWindow(selfLoc)
            hv.getLocationInWindow(holeLoc)
            val l = (holeLoc[0] - selfLoc[0]).toFloat()
            val t = (holeLoc[1] - selfLoc[1]).toFloat()
            holeRect.set(l, t, l + hv.width, t + hv.height)
            canvas.drawRoundRect(holeRect, holeRadius, holeRadius, clearPaint)
        }
        super.dispatchDraw(canvas)
    }
}

/**
 * Renders ONLY the specific widget being configured, using its real AppWidgetProvider draw path,
 * centered over the live home screen wallpaper cutout.
 */
class SingleWidgetPreviewView(
    context: Context,
    private val appWidgetId: Int,
    private var providerClassName: String,
) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dstRect = RectF()
    private var cachedBitmap: Bitmap? = null
    private var providerInstance: BaseNothingWidgetProvider? = instantiate(providerClassName)
    private var lastW = 0
    private var lastH = 0

    private fun instantiate(className: String): BaseNothingWidgetProvider? {
        return runCatching {
            Class.forName(className).getDeclaredConstructor().newInstance() as? BaseNothingWidgetProvider
        }.getOrNull()
    }

    fun setProvider(className: String) {
        if (providerClassName == className && providerInstance != null) return
        providerClassName = className
        providerInstance = instantiate(className)
        refresh()
    }

    fun refresh() {
        renderNow()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && (w != lastW || h != lastH)) {
            lastW = w
            lastH = h
            renderNow()
        }
    }

    private fun renderNow() {
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return
        val provider = providerInstance ?: return
        val d = resources.displayMetrics.density
        val padX = 24f * d
        val padY = 22f * d
        val availW = (w - padX * 2f).coerceAtLeast(80f)
        val availH = (h - padY * 2f).coerceAtLeast(80f)
        val aspect = provider.previewAspect().coerceIn(0.6f, 3.2f)

        var drawW = availW
        var drawH = drawW / aspect
        if (drawH > availH) {
            drawH = availH
            drawW = drawH * aspect
        }
        val bmpW = drawW.roundToInt().coerceIn(100, 960)
        val bmpH = drawH.roundToInt().coerceIn(80, 960)

        cachedBitmap = runCatching {
            provider.capturePreviewBitmap(context, appWidgetId, bmpW, bmpH)
        }.getOrNull()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val d = resources.displayMetrics.density
        val cr = 26f * d
        val outer = RectF(1f, 1f, w - 1f, h - 1f)

        val clip = Path().apply { addRoundRect(outer, cr, cr, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)

        val bmp = cachedBitmap
        if (bmp != null && !bmp.isRecycled) {
            val padX = 24f * d
            val padY = 22f * d
            val availW = (w - padX * 2f).coerceAtLeast(60f)
            val availH = (h - padY * 2f).coerceAtLeast(60f)
            val scale = min(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())
            val dw = bmp.width * scale
            val dh = bmp.height * scale
            val left = (w - dw) / 2f
            val top = (h - dh) / 2f
            dstRect.set(left, top, left + dw, top + dh)
            paint.isFilterBitmap = true
            canvas.drawBitmap(bmp, null, dstRect, paint)
        }
        canvas.restore()

        // Hairline frame around the live wallpaper window
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f * d
        paint.color = if (NothingTheme.isSystemDark(context)) 0x2EFFFFFF else 0x1F000000
        canvas.drawRoundRect(outer, cr, cr, paint)
        paint.style = Paint.Style.FILL
    }
}

/**
 * Shared clean Nothing OS 5.0 visual chrome for all widget configuration activities.
 */
object WidgetConfigChrome {
    data class Palette(
        val dark: Boolean,
        val bg: Int,
        val cardBg: Int,
        val tileBg: Int,
        val stroke: Int,
        val ink: Int,
        val subInk: Int,
        val divider: Int,
        val ripple: Int,
    )

    fun palette(activity: Activity): Palette {
        val dark = NothingTheme.isSystemDark(activity)
        return Palette(
            dark = dark,
            bg = if (dark) 0xFF0E0F12.toInt() else 0xFFF2F3F6.toInt(),
            cardBg = if (dark) 0xFF1A1B1F.toInt() else 0xFFFFFFFF.toInt(),
            tileBg = if (dark) 0xFF24262C.toInt() else 0xFFECEDF1.toInt(),
            stroke = if (dark) 0x18FFFFFF else 0x0E000000,
            ink = if (dark) 0xFFF5F6F8.toInt() else 0xFF16171A.toInt(),
            subInk = if (dark) 0xFF90949C.toInt() else 0xFF6B7078.toInt(),
            divider = if (dark) 0x16FFFFFF else 0x0F000000,
            ripple = if (dark) 0x22FFFFFF else 0x14000000,
        )
    }

    fun resolveProviderClass(context: Context, appWidgetId: Int, fallbackClass: String): String {
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && appWidgetId > 0) {
            val info = runCatching { AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId) }.getOrNull()
            val cls = info?.provider?.className
            if (!cls.isNullOrBlank()) return cls
        }
        return fallbackClass
    }

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = runCatching {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }.getOrDefault(AppOpsManager.MODE_DEFAULT)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasNotificationAccess(context: Context): Boolean {
        val cn = ComponentName(context, "com.nothing.widgets.service.MediaTrackerService")
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm != null && runCatching { nm.isNotificationListenerAccessGranted(cn) }.getOrDefault(false)) {
            return true
        }
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val me = cn.flattenToString()
        val meShort = cn.flattenToShortString()
        return flat.split(':').any { it == me || it == meShort || it.startsWith("${context.packageName}/") }
    }

    fun scaffold(
        activity: Activity,
        title: String,
        subtitle: String? = null,
        primaryLabel: String = "Done",
        previewProviderClass: String? = null,
        appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
        previewHeightDp: Int = 224,
        onPrimary: () -> Unit,
        buildBody: (LinearLayout, Palette) -> Unit,
    ) {
        scaffoldWithPreview(
            activity = activity,
            title = title,
            subtitle = subtitle,
            primaryLabel = primaryLabel,
            previewProviderClass = previewProviderClass,
            appWidgetId = appWidgetId,
            previewHeightDp = previewHeightDp,
            onPrimary = onPrimary,
        ) { root, p, _ -> buildBody(root, p) }
    }

    fun scaffoldWithPreview(
        activity: Activity,
        title: String,
        subtitle: String? = null,
        primaryLabel: String = "Done",
        previewProviderClass: String? = null,
        appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
        previewHeightDp: Int = 224,
        onPrimary: () -> Unit,
        buildBody: (LinearLayout, Palette, () -> Unit) -> Unit,
    ) {
        if (previewProviderClass != null) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        }
        activity.window.setDecorFitsSystemWindows(false)
        val p = palette(activity)
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        fun dpF(v: Float) = v * d

        activity.window.decorView.post {
            val ctrl = activity.window.insetsController ?: return@post
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            ctrl.setSystemBarsAppearance(if (p.dark) 0 else mask, mask)
        }

        val shell: FrameLayout = if (previewProviderClass != null) {
            WallpaperCutoutLayout(activity, p.bg).apply {
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
            }
        } else {
            FrameLayout(activity).apply { setBackgroundColor(p.bg) }
        }

        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(92))
        }

        // Clean top bar: back arrow + centered title
        val topBar = FrameLayout(activity).apply { setPadding(0, dp(2), 0, dp(10)) }
        val backBtn = TextView(activity).apply {
            text = "←"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(p.ink)
            background = RippleDrawable(
                ColorStateList.valueOf(p.ripple),
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.TRANSPARENT)
                },
                null,
            )
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                activity.finish()
            }
        }
        topBar.addView(backBtn, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.START or Gravity.CENTER_VERTICAL))
        topBar.addView(TextView(activity).apply {
            text = title
            typeface = NothingFonts.geistRegular(activity)
            paint.isFakeBoldText = true
            textSize = 17.5f
            setTextColor(p.ink)
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        content.addView(topBar)

        var previewView: SingleWidgetPreviewView? = null
        if (previewProviderClass != null) {
            previewView = SingleWidgetPreviewView(activity, appWidgetId, previewProviderClass).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(previewHeightDp),
                ).apply {
                    leftMargin = dp(4)
                    rightMargin = dp(4)
                    topMargin = dp(2)
                    bottomMargin = dp(12)
                }
            }
            content.addView(previewView)
            (shell as? WallpaperCutoutLayout)?.attachHoleView(previewView, dpF(26f))
        }

        if (!subtitle.isNullOrBlank()) {
            content.addView(TextView(activity).apply {
                text = subtitle
                typeface = NothingFonts.geistRegular(activity)
                textSize = 13f
                setTextColor(p.subInk)
                gravity = Gravity.CENTER
                setPadding(dp(12), 0, dp(12), dp(12))
            })
        }

        val refreshPreview: () -> Unit = { previewView?.refresh() }
        buildBody(content, p, refreshPreview)

        val scroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            addView(content)
            if (shell is WallpaperCutoutLayout) {
                viewTreeObserver.addOnScrollChangedListener { shell.invalidate() }
            }
        }
        shell.addView(scroll, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        ))

        val bottomBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(20), dp(12), dp(20), dp(14))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, p.bg and 0x00FFFFFF or (0xEB shl 24), p.bg),
            )
        }
        bottomBar.addView(TextView(activity).apply {
            text = primaryLabel
            gravity = Gravity.CENTER
            typeface = NothingFonts.geistRegular(activity)
            paint.isFakeBoldText = true
            textSize = 15.5f
            setTextColor(if (p.dark) 0xFF0E0E10.toInt() else 0xFFFFFFFF.toInt())
            background = RippleDrawable(
                ColorStateList.valueOf(if (p.dark) 0x26000000 else 0x33FFFFFF),
                GradientDrawable().apply {
                    setColor(if (p.dark) 0xFFF5F6F8.toInt() else 0xFF141518.toInt())
                    cornerRadius = dpF(28f)
                },
                null,
            )
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onPrimary()
            }
        })
        shell.addView(bottomBar, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM,
        ))

        shell.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            content.setPadding(dp(20), bars.top + dp(4), dp(20), bars.bottom + dp(86))
            bottomBar.setPadding(dp(20), dp(12), dp(20), bars.bottom + dp(12))
            insets
        }

        activity.setContentView(shell)
    }

    fun sectionLabel(activity: Activity, text: String, topDp: Int = 12): TextView =
        sectionLabel(activity, palette(activity), text, topDp)

    fun sectionLabel(activity: Activity, p: Palette, text: String, topDp: Int = 12): TextView {
        val d = activity.resources.displayMetrics.density
        return TextView(activity).apply {
            this.text = text
            typeface = NothingFonts.geistRegular(activity)
            paint.isFakeBoldText = true
            textSize = 12.5f
            setTextColor(p.subInk)
            setPadding((6 * d).toInt(), (topDp * d).toInt(), (6 * d).toInt(), (6 * d).toInt())
        }
    }

    fun card(activity: Activity, p: Palette, padDp: Int = 14): LinearLayout {
        val d = activity.resources.displayMetrics.density
        val pad = (padDp * d).toInt()
        return LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                setColor(p.cardBg)
                cornerRadius = 22f * d
                setStroke((1 * d).toInt().coerceAtLeast(1), p.stroke)
            }
        }
    }

    fun textField(
        activity: Activity,
        p: Palette,
        hintText: String,
        initialValue: String,
        mono: Boolean = false,
    ): EditText {
        val d = activity.resources.displayMetrics.density
        return EditText(activity).apply {
            hint = hintText
            setHintTextColor(p.subInk)
            setText(initialValue)
            setTextColor(p.ink)
            typeface = if (mono) NothingFonts.geistMono(activity) else NothingFonts.geistRegular(activity)
            textSize = 15f
            isSingleLine = true
            setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
            background = GradientDrawable().apply {
                setColor(p.tileBg)
                cornerRadius = 14f * d
            }
        }
    }

    fun secondaryPill(activity: Activity, p: Palette, label: String, onClick: () -> Unit): TextView {
        val d = activity.resources.displayMetrics.density
        return TextView(activity).apply {
            text = label
            gravity = Gravity.CENTER
            typeface = NothingFonts.geistRegular(activity)
            paint.isFakeBoldText = true
            textSize = 14f
            setTextColor(p.ink)
            background = RippleDrawable(
                ColorStateList.valueOf(p.ripple),
                GradientDrawable().apply {
                    setColor(p.tileBg)
                    cornerRadius = 22f * d
                },
                null,
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (44 * d).toInt(),
            ).apply { topMargin = (10 * d).toInt() }
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
        }
    }

    fun segmentedRow(
        activity: Activity,
        p: Palette,
        options: List<Pair<String, String>>,
        initialKey: String,
        onSelect: (String) -> Unit,
    ): LinearLayout {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        var current = initialKey
        val activeBg = if (p.dark) 0xFF3A3D45.toInt() else 0xFFFFFFFF.toInt()
        val seg = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(if (p.dark) 0xFF24262C.toInt() else 0xFFE6E8EC.toInt())
                cornerRadius = 24f * d
            }
        }
        val views = mutableMapOf<String, TextView>()
        fun style() {
            views.forEach { (k, tv) ->
                val active = k == current
                tv.setTextColor(if (active) p.ink else p.subInk)
                tv.paint.isFakeBoldText = active
                tv.background = if (active) GradientDrawable().apply {
                    setColor(activeBg)
                    cornerRadius = 20f * d
                } else null
            }
        }
        options.forEach { (key, label) ->
            val tv = TextView(activity).apply {
                text = label
                gravity = Gravity.CENTER
                typeface = NothingFonts.geistRegular(activity)
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    current = key
                    style()
                    onSelect(key)
                }
            }
            views[key] = tv
            seg.addView(tv)
        }
        style()
        return seg
    }

    fun finishOk(activity: Activity, appWidgetId: Int) {
        NothingWidgetsApp.refreshAllWidgets(activity)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && appWidgetId > 0) {
            activity.setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }
        activity.finish()
    }
}
