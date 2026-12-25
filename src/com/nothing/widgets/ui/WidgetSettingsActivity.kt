/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingPalette
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.theme.WidgetAccentMode
import com.nothing.widgets.theme.WidgetStyleMode
import com.nothing.widgets.util.WidgetPrefs
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Nothing OS 5.0 "Theme & Style" screen:
 * - Centered live widget preview punched directly through to the user's real home screen wallpaper
 * - Translucent / Classic / Dynamic segmented pill control
 * - Dark theme toggle & 3-dot Colour accent selector
 * - Real-time preview redraw + immediate widget updates
 */
class WidgetSettingsActivity : Activity() {

    private var usageBadge: TextView? = null
    private var notifBadge: TextView? = null
    private var livePreview: LiveWidgetPreviewView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setDecorFitsSystemWindows(false)

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        val hasId = appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && appWidgetId > 0
        if (hasId) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }

        val uiDark = NothingTheme.isSystemDark(this)
        val bg = if (uiDark) 0xFF0E0F12.toInt() else 0xFFF2F3F6.toInt()
        val cardBg = if (uiDark) 0xFF1A1B1F.toInt() else 0xFFFFFFFF.toInt()
        val segBg = if (uiDark) 0xFF1A1B1F.toInt() else 0xFFE6E8EC.toInt()
        val segActiveBg = if (uiDark) 0xFF2E3036.toInt() else 0xFFFFFFFF.toInt()
        val cardStroke = if (uiDark) 0x1AFFFFFF else 0x10000000
        val ink = if (uiDark) 0xFFF5F6F8.toInt() else 0xFF16171A.toInt()
        val subInk = if (uiDark) 0xFF90949C.toInt() else 0xFF6B7078.toInt()
        val dividerCol = if (uiDark) 0x18FFFFFF else 0x10000000
        val rippleCol = if (uiDark) 0x22FFFFFF else 0x14000000
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        fun dpF(v: Float) = v * d

        window.decorView.post {
            val ctrl = window.insetsController ?: return@post
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            ctrl.setSystemBarsAppearance(if (uiDark) 0 else mask, mask)
        }

        val wallpaperSeed = runCatching {
            WallpaperManager.getInstance(this)
                .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
        }.getOrNull()

        var style = if (hasId) WidgetPrefs.getStyleMode(this, appWidgetId) else WidgetPrefs.getGlobalStyleMode(this)
        var darkWidget = if (hasId) WidgetPrefs.isDarkTheme(this, appWidgetId) else WidgetPrefs.isGlobalDarkTheme(this)
        var accent = if (hasId) WidgetPrefs.getAccentMode(this, appWidgetId) else WidgetPrefs.getGlobalAccentMode(this)

        // Root uses a cutout mask canvas so the preview window reveals the REAL live wallpaper behind it
        val cutoutShell = WallpaperCutoutLayout(this, bg).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(84))
        }

        // Minimal top bar: back arrow + centered "Theme & Style"
        val topBar = FrameLayout(this).apply {
            setPadding(0, dp(2), 0, dp(10))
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

        val titleView = TextView(this).apply {
            text = "Theme & Style"
            typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
            paint.isFakeBoldText = true
            textSize = 17.5f
            setTextColor(ink)
            gravity = Gravity.CENTER
        }
        topBar.addView(titleView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER,
        ))
        val refreshTopBtn = TextView(this).apply {
            text = "↻"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(subInk)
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
                NothingWidgetsApp.refreshAllWidgets(this@WidgetSettingsActivity)
                livePreview?.invalidate()
                Toast.makeText(this@WidgetSettingsActivity, "Widgets refreshed", Toast.LENGTH_SHORT).show()
            }
        }
        topBar.addView(refreshTopBtn, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.END or Gravity.CENTER_VERTICAL))
        content.addView(topBar)

        // Live wallpaper-backed widget preview card (centered hero matching reference)
        val previewCard = LiveWidgetPreviewView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(274),
            ).apply {
                leftMargin = dp(8)
                rightMargin = dp(8)
                topMargin = dp(2)
                bottomMargin = dp(14)
            }
            updateState(NothingTheme.resolveFor(style, darkWidget, accent, wallpaperSeed))
        }.also { livePreview = it }
        content.addView(previewCard)

        // Hook up cutout hole tracking to the exact screen rect of previewCard
        cutoutShell.attachHoleView(previewCard, dpF(28f))

        fun applyAndRedraw() {
            val palette = NothingTheme.resolveFor(style, darkWidget, accent, wallpaperSeed)
            previewCard.updateState(palette)
            if (hasId) {
                WidgetPrefs.setWidgetStyleMode(this, appWidgetId, style)
                WidgetPrefs.setWidgetDarkTheme(this, appWidgetId, darkWidget)
                WidgetPrefs.setWidgetAccentMode(this, appWidgetId, accent)
            } else {
                WidgetPrefs.setGlobalStyleMode(this, style)
                WidgetPrefs.setGlobalDarkTheme(this, darkWidget)
                WidgetPrefs.setGlobalAccentMode(this, accent)
            }
            NothingWidgetsApp.refreshAllWidgets(this)
        }

        // Segmented pill selector: Translucent | Classic | Dynamic
        val segContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(segBg)
                cornerRadius = dpF(28f)
                setStroke(dp(1), cardStroke)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(44),
            ).apply { bottomMargin = dp(12) }
        }
        val segButtons = mutableMapOf<WidgetStyleMode, TextView>()
        fun styleSegments() {
            segButtons.forEach { (m, tv) ->
                val active = m == style
                tv.setTextColor(if (active) ink else subInk)
                tv.paint.isFakeBoldText = active
                tv.background = if (active) {
                    GradientDrawable().apply {
                        setColor(segActiveBg)
                        cornerRadius = dpF(24f)
                    }
                } else {
                    null
                }
                tv.elevation = if (active) dpF(2f) else 0f
                tv.invalidate()
            }
        }
        WidgetStyleMode.entries.forEach { m ->
            val tv = TextView(this).apply {
                text = m.label
                gravity = Gravity.CENTER
                typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
                textSize = 13.5f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    style = m
                    styleSegments()
                    applyAndRedraw()
                }
            }
            segButtons[m] = tv
            segContainer.addView(tv)
        }
        styleSegments()
        content.addView(segContainer)

        // Controls card: Dark theme toggle + Colour 3-dot selector
        val controlsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dpF(22f)
                setStroke(dp(1), cardStroke)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(12) }
        }

        // Row 1: Dark theme toggle
        val darkRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(12), dp(16), dp(12))
        }
        darkRow.addView(TextView(this).apply {
            text = "Dark theme"
            typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
            textSize = 15.5f
            setTextColor(ink)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val darkSwitch = NothingToggleSwitch(this, darkWidget, uiDark).apply {
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(28))
            onCheckedChange = { checked ->
                darkWidget = checked
                applyAndRedraw()
            }
        }
        darkRow.addView(darkSwitch)
        darkRow.setOnClickListener { darkSwitch.toggle() }
        controlsCard.addView(darkRow)

        controlsCard.addView(View(this).apply {
            setBackgroundColor(dividerCol)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1).coerceAtLeast(1)).apply {
                marginStart = dp(20)
                marginEnd = dp(20)
            }
        })

        // Row 2: Colour 3-dot pill
        val colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(14), dp(10))
        }
        colorRow.addView(TextView(this).apply {
            text = "Colour"
            typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
            textSize = 15.5f
            setTextColor(ink)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val dotPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(5), dp(6), dp(5))
            background = GradientDrawable().apply {
                setColor(if (uiDark) 0xFF25272C.toInt() else 0xFFEEF0F3.toInt())
                cornerRadius = dpF(24f)
            }
        }
        val dotViews = mutableMapOf<WidgetAccentMode, View>()
        fun styleDots() {
            dotViews.forEach { (m, v) ->
                val active = m == accent
                v.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(m.color)
                    if (active) {
                        setStroke(dp(3), if (uiDark) 0xFFFFFFFF.toInt() else 0xFF16171A.toInt())
                    }
                }
            }
        }
        WidgetAccentMode.entries.forEachIndexed { idx, m ->
            val dotWrap = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(30)).apply {
                    if (idx > 0) marginStart = dp(4)
                }
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    accent = m
                    styleDots()
                    applyAndRedraw()
                }
            }
            val dot = View(this)
            dotWrap.addView(dot, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
            dotViews[m] = dot
            dotPill.addView(dotWrap)
        }
        styleDots()
        colorRow.addView(dotPill)
        controlsCard.addView(colorRow)
        content.addView(controlsCard)

        // Compact Access & tools card
        val permCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dpF(24f)
                setStroke(dp(1), cardStroke)
            }
        }

        fun makeBadge(): TextView = TextView(this).apply {
            typeface = NothingFonts.geistMono(this@WidgetSettingsActivity)
            textSize = 10.5f
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }

        fun addMiniRow(title: String, trailing: View, last: Boolean = false, onClick: () -> Unit) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(12), dp(14), dp(12))
                background = RippleDrawable(ColorStateList.valueOf(rippleCol), null, GradientDrawable().apply {
                    setColor(Color.WHITE)
                    cornerRadius = dpF(16f)
                })
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                }
            }
            row.addView(TextView(this).apply {
                text = title
                typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
                textSize = 14.5f
                setTextColor(ink)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(trailing)
            permCard.addView(row)
            if (!last) {
                permCard.addView(View(this).apply {
                    setBackgroundColor(dividerCol)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1).coerceAtLeast(1)).apply {
                        marginStart = dp(20)
                        marginEnd = dp(20)
                    }
                })
            }
        }

        val uBadge = makeBadge().also { usageBadge = it }
        val nBadge = makeBadge().also { notifBadge = it }
        addMiniRow("Usage access", uBadge) {
            runCatching { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        }
        addMiniRow("Notification access", nBadge, last = true) {
            runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        content.addView(permCard)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            addView(content)
            viewTreeObserver.addOnScrollChangedListener {
                cutoutShell.invalidate()
            }
        }
        cutoutShell.addView(scroll, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        ))

        // Bottom pill action bar
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(14))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, bg and 0x00FFFFFF or (0xEB shl 24), bg),
            )
        }
        if (hasId) {
            bottomBar.addView(TextView(this).apply {
                text = "Apply to all"
                gravity = Gravity.CENTER
                typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
                paint.isFakeBoldText = true
                textSize = 14.5f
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
                layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    marginEnd = dp(10)
                }
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    WidgetPrefs.setGlobalStyleMode(this@WidgetSettingsActivity, style)
                    WidgetPrefs.setGlobalDarkTheme(this@WidgetSettingsActivity, darkWidget)
                    WidgetPrefs.setGlobalAccentMode(this@WidgetSettingsActivity, accent)
                    WidgetPrefs.setWidgetStyleMode(this@WidgetSettingsActivity, appWidgetId, null)
                    WidgetPrefs.setWidgetDarkTheme(this@WidgetSettingsActivity, appWidgetId, null)
                    WidgetPrefs.setWidgetAccentMode(this@WidgetSettingsActivity, appWidgetId, null)
                    NothingWidgetsApp.refreshAllWidgets(this@WidgetSettingsActivity)
                    Toast.makeText(this@WidgetSettingsActivity, "Applied ${style.label} to all widgets", Toast.LENGTH_SHORT).show()
                }
            })
        }
        bottomBar.addView(TextView(this).apply {
            text = "Done"
            gravity = Gravity.CENTER
            typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
            paint.isFakeBoldText = true
            textSize = 15f
            setTextColor(if (uiDark) 0xFF0E0E10.toInt() else 0xFFFFFFFF.toInt())
            background = RippleDrawable(
                ColorStateList.valueOf(if (uiDark) 0x26000000 else 0x33FFFFFF),
                GradientDrawable().apply {
                    setColor(if (uiDark) 0xFFF5F6F8.toInt() else 0xFF141518.toInt())
                    cornerRadius = dpF(28f)
                },
                null,
            )
            layoutParams = LinearLayout.LayoutParams(
                if (hasId) 0 else LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48),
                if (hasId) 1.15f else 0f,
            )
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                NothingWidgetsApp.refreshAllWidgets(this@WidgetSettingsActivity)
                if (hasId) {
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                }
                finish()
            }
        })
        cutoutShell.addView(bottomBar, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM,
        ))

        cutoutShell.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            content.setPadding(dp(20), bars.top + dp(4), dp(20), bars.bottom + dp(84))
            bottomBar.setPadding(dp(20), dp(12), dp(20), bars.bottom + dp(12))
            insets
        }

        setContentView(cutoutShell)
        refreshPermissionBadges()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionBadges()
        livePreview?.invalidate()
    }

    private fun refreshPermissionBadges() {
        val dark = NothingTheme.isSystemDark(this)
        val d = resources.displayMetrics.density
        val usageOk = hasUsageAccess(this)
        val notifOk = hasNotificationAccess(this)
        usageBadge?.let {
            it.text = if (usageOk) "ACTIVE" else "ENABLE"
            applyBadgeStyle(it, usageOk, dark, d)
        }
        notifBadge?.let {
            it.text = if (notifOk) "ACTIVE" else "ENABLE"
            applyBadgeStyle(it, notifOk, dark, d)
        }
    }

    private fun hasUsageAccess(context: Context): Boolean {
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

    private fun hasNotificationAccess(context: Context): Boolean {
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

    companion object {
        private fun applyBadgeStyle(view: TextView, ok: Boolean, dark: Boolean, d: Float) {
            val fg = if (ok) {
                if (dark) 0xFF6EE7A0.toInt() else 0xFF15803D.toInt()
            } else {
                NothingTheme.NOTHING_RED
            }
            val bg = if (ok) {
                if (dark) 0x226EE7A0 else 0x1A15803D
            } else {
                if (dark) 0x26D71921 else 0x1AD71921
            }
            view.setTextColor(fg)
            view.background = GradientDrawable().apply {
                setColor(bg)
                cornerRadius = 100f * d
            }
        }

        /**
         * Compact reusable style selector card for the 5 widget-specific config activities.
         */
        fun addThemeCard(
            activity: Activity,
            parent: LinearLayout,
            appWidgetId: Int,
            topMarginDp: Int = 16,
        ): () -> WidgetStyleMode {
            val uiDark = NothingTheme.isSystemDark(activity)
            val cardBg = if (uiDark) 0xFF1A1B1F.toInt() else 0xFFFFFFFF.toInt()
            val segBg = if (uiDark) 0xFF24262C.toInt() else 0xFFE6E8EC.toInt()
            val segActiveBg = if (uiDark) 0xFF3A3D45.toInt() else 0xFFFFFFFF.toInt()
            val cardStroke = if (uiDark) 0x1AFFFFFF else 0x10000000
            val ink = if (uiDark) 0xFFF5F6F8.toInt() else 0xFF16171A.toInt()
            val subInk = if (uiDark) 0xFF90949C.toInt() else 0xFF6B7078.toInt()
            val d = activity.resources.displayMetrics.density
            fun dp(v: Int) = (v * d).toInt()
            fun dpF(v: Float) = v * d

            val hasId = appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && appWidgetId > 0
            var style = if (hasId) WidgetPrefs.getStyleMode(activity, appWidgetId) else WidgetPrefs.getGlobalStyleMode(activity)
            var darkWidget = if (hasId) WidgetPrefs.isDarkTheme(activity, appWidgetId) else WidgetPrefs.isGlobalDarkTheme(activity)
            var accent = if (hasId) WidgetPrefs.getAccentMode(activity, appWidgetId) else WidgetPrefs.getGlobalAccentMode(activity)

            fun save() {
                if (hasId) {
                    WidgetPrefs.setWidgetStyleMode(activity, appWidgetId, style)
                    WidgetPrefs.setWidgetDarkTheme(activity, appWidgetId, darkWidget)
                    WidgetPrefs.setWidgetAccentMode(activity, appWidgetId, accent)
                } else {
                    WidgetPrefs.setGlobalStyleMode(activity, style)
                    WidgetPrefs.setGlobalDarkTheme(activity, darkWidget)
                    WidgetPrefs.setGlobalAccentMode(activity, accent)
                }
                NothingWidgetsApp.refreshAllWidgets(activity)
            }

            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(14), dp(14), dp(14))
                background = GradientDrawable().apply {
                    setColor(cardBg)
                    cornerRadius = dpF(22f)
                    setStroke(dp(1), cardStroke)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp(topMarginDp) }
            }

            card.addView(TextView(activity).apply {
                text = "STYLE"
                typeface = NothingFonts.nDot57(activity)
                textSize = 11.5f
                letterSpacing = 0.1f
                setTextColor(NothingTheme.NOTHING_RED)
                setPadding(dp(4), 0, dp(4), dp(10))
            })

            val seg = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(4), dp(4), dp(4), dp(4))
                background = GradientDrawable().apply {
                    setColor(segBg)
                    cornerRadius = dpF(24f)
                }
            }
            val btns = mutableMapOf<WidgetStyleMode, TextView>()
            fun refreshSeg() {
                btns.forEach { (m, tv) ->
                    val active = m == style
                    tv.setTextColor(if (active) ink else subInk)
                    tv.paint.isFakeBoldText = active
                    tv.background = if (active) GradientDrawable().apply {
                        setColor(segActiveBg)
                        cornerRadius = dpF(20f)
                    } else null
                }
            }
            WidgetStyleMode.entries.forEach { m ->
                val tv = TextView(activity).apply {
                    text = m.label
                    gravity = Gravity.CENTER
                    typeface = NothingFonts.geistRegular(activity)
                    textSize = 12.5f
                    layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        style = m
                        refreshSeg()
                        save()
                    }
                }
                btns[m] = tv
                seg.addView(tv)
            }
            refreshSeg()
            card.addView(seg)

            val bottom = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(12), dp(4), 0)
            }
            bottom.addView(TextView(activity).apply {
                text = "Dark"
                typeface = NothingFonts.geistRegular(activity)
                textSize = 14f
                setTextColor(ink)
            })
            val sw = NothingToggleSwitch(activity, darkWidget, uiDark).apply {
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(26)).apply { marginStart = dp(10) }
                onCheckedChange = {
                    darkWidget = it
                    save()
                }
            }
            bottom.addView(sw)
            bottom.addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 0, 1f) })
            val dots = mutableMapOf<WidgetAccentMode, View>()
            fun refreshDots() {
                dots.forEach { (m, v) ->
                    v.background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(m.color)
                        if (m == accent) setStroke(dp(2.5f.toInt()).coerceAtLeast(5), if (uiDark) Color.WHITE else ink)
                    }
                }
            }
            WidgetAccentMode.entries.forEachIndexed { idx, m ->
                val wrap = FrameLayout(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                        if (idx > 0) marginStart = dp(6)
                    }
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        accent = m
                        refreshDots()
                        save()
                    }
                }
                val dot = View(activity)
                wrap.addView(dot, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
                dots[m] = dot
                bottom.addView(wrap)
            }
            refreshDots()
            card.addView(bottom)

            parent.addView(card)
            return { style }
        }
    }
}

/**
 * Draws a solid theme background with a rounded-rectangle transparent hole directly behind
 * the LiveWidgetPreviewView so the user's real home screen wallpaper shines through cleanly.
 */
private class WallpaperCutoutLayout(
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
 * Live Nothing OS 5.0 widget showcase rendered directly over the real wallpaper cutout.
 * Updates instantaneously whenever style, Dark theme, or Colour changes.
 */
private class LiveWidgetPreviewView(context: Context) : View(context) {

    private var palette: NothingPalette = NothingTheme.resolve(context)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    fun updateState(newPalette: NothingPalette) {
        palette = newPalette
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val d = resources.displayMetrics.density
        val cr = 28f * d

        // Subtle glass frame around the wallpaper window
        val outer = RectF(1f, 1f, w - 1f, h - 1f)
        val clip = Path().apply { addRoundRect(outer, cr, cr, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)

        val pad = 16f * d
        val gap = 12f * d
        val halfW = (w - pad * 2f - gap) / 2f

        // Row 1: Date/Digital Clock (left) + Analog Clock circle (right)
        val row1H = halfW * 0.84f
        val left1 = RectF(pad, pad, pad + halfW, pad + row1H)
        val right1 = RectF(pad + halfW + gap, pad, w - pad, pad + row1H)
        drawDateCard(canvas, left1)
        drawAnalogClock(canvas, right1)

        // Row 2: Away Time (left) + Battery ring (right)
        val row2Top = left1.bottom + gap
        val row2H = (h - row2Top - pad - gap - 44f * d).coerceAtLeast(halfW * 0.54f)
        val left2 = RectF(pad, row2Top, pad + halfW, row2Top + row2H)
        val right2 = RectF(pad + halfW + gap, row2Top, w - pad, row2Top + row2H)
        drawAwayCard(canvas, left2)
        drawBatteryCard(canvas, right2)

        // Row 3: Glyph Timer pill
        val pillTop = left2.bottom + gap
        val pillH = (h - pillTop - pad).coerceAtLeast(36f * d)
        val pillRect = RectF(pad, pillTop, w - pad, pillTop + pillH)
        drawTimerPill(canvas, pillRect)

        canvas.restore()

        // Crisp hairline border on the live wallpaper frame
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * d
        paint.color = if (NothingTheme.isSystemDark(context)) 0x33FFFFFF else 0x26000000
        canvas.drawRoundRect(outer, cr, cr, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawDateCard(canvas: Canvas, r: RectF) {
        val m = min(r.width(), r.height())
        NothingTheme.drawCardBackground(canvas, r, m * 0.19f, palette)
        val now = Date()
        val day = SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase()
        val dateNum = SimpleDateFormat("d", Locale.getDefault()).format(now)
        val month = SimpleDateFormat("MMMM", Locale.getDefault()).format(now).uppercase()

        val pDay = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.accentRed
            typeface = NothingFonts.nDot57(context)
            textSize = m * 0.115f
        }
        val pNum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = NothingFonts.nTypeRegular(context)
            textSize = m * 0.44f
        }
        val pMon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            typeface = NothingFonts.geistMono(context)
            textSize = m * 0.088f
        }
        val p = m * 0.13f
        canvas.drawText(day, r.left + p, r.top + p + pDay.textSize, pDay)
        canvas.drawText(dateNum, r.left + p, r.bottom - p - pMon.textSize * 1.45f, pNum)
        canvas.drawText(month, r.left + p, r.bottom - p, pMon)
    }

    private fun drawAnalogClock(canvas: Canvas, r: RectF) {
        val m = min(r.width(), r.height())
        val cx = r.centerX()
        val cy = r.centerY()
        val rad = m / 2f
        val sq = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
        NothingTheme.drawCardBackground(canvas, sq, rad, palette, circle = true)

        val outer = rad * 0.85f
        val majorP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            strokeWidth = (m * 0.017f).coerceAtLeast(2f)
            strokeCap = Paint.Cap.ROUND
        }
        val minorP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textTertiary
            strokeWidth = (m * 0.01f).coerceAtLeast(1.2f)
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0 - 90.0)
            val major = i % 5 == 0
            val inner = outer - if (major) rad * 0.12f else rad * 0.06f
            canvas.drawLine(
                cx + cos(a).toFloat() * inner, cy + sin(a).toFloat() * inner,
                cx + cos(a).toFloat() * outer, cy + sin(a).toFloat() * outer,
                if (major) majorP else minorP,
            )
        }
        val cal = Calendar.getInstance()
        val hr = cal.get(Calendar.HOUR)
        val mn = cal.get(Calendar.MINUTE)
        val handP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            strokeCap = Paint.Cap.ROUND
            strokeWidth = m * 0.042f
        }
        val ha = Math.toRadians((hr + mn / 60.0) * 30.0 - 90.0)
        canvas.drawLine(cx, cy, cx + cos(ha).toFloat() * rad * 0.44f, cy + sin(ha).toFloat() * rad * 0.44f, handP)
        handP.strokeWidth = m * 0.028f
        val ma = Math.toRadians(mn * 6.0 - 90.0)
        canvas.drawLine(cx, cy, cx + cos(ma).toFloat() * rad * 0.66f, cy + sin(ma).toFloat() * rad * 0.66f, handP)
        paint.style = Paint.Style.FILL
        paint.color = palette.accentRed
        canvas.drawCircle(cx, cy, m * 0.04f, paint)
    }

    private fun drawAwayCard(canvas: Canvas, r: RectF) {
        val m = min(r.width(), r.height())
        NothingTheme.drawCardBackground(canvas, r, m * 0.22f, palette)
        val p = m * 0.13f
        val barH = r.height() * 0.21f
        val barW = r.width() - p * 2f
        val barRect = RectF(r.left + p, r.top + p, r.right - p, r.top + p + barH)
        paint.style = Paint.Style.FILL
        paint.color = palette.containerTertiary
        canvas.drawRoundRect(barRect, barH * 0.3f, barH * 0.3f, paint)

        paint.color = palette.accentBlue
        listOf(0.02f to 0.30f, 0.36f to 0.50f, 0.58f to 0.72f).forEach { (s, e) ->
            canvas.drawRoundRect(
                RectF(barRect.left + s * barW, barRect.top, barRect.left + e * barW, barRect.bottom),
                barH * 0.2f, barH * 0.2f, paint,
            )
        }
        val lblP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            typeface = NothingFonts.geistRegular(context)
            textSize = m * 0.115f
        }
        val valP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = NothingFonts.nTypeRegular(context)
            textSize = m * 0.22f
        }
        canvas.drawText("Away", r.left + p, r.bottom - p - valP.textSize * 1.05f, lblP)
        canvas.drawText("3h 18m", r.left + p, r.bottom - p, valP)
    }

    private fun drawBatteryCard(canvas: Canvas, r: RectF) {
        val m = min(r.width(), r.height())
        NothingTheme.drawCardBackground(canvas, r, m * 0.22f, palette)
        val cx = r.centerX()
        val cy = r.centerY()
        val ringR = m * 0.37f
        val dotR = ringR * 0.115f
        val dots = 16
        val filled = 13
        paint.style = Paint.Style.FILL
        for (i in 0 until dots) {
            val a = Math.toRadians(i * (360.0 / dots) - 90.0)
            paint.color = if (i < filled) palette.textPrimary else palette.containerTertiary
            canvas.drawCircle(cx + cos(a).toFloat() * ringR, cy + sin(a).toFloat() * ringR, dotR, paint)
        }
        val pctP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = NothingFonts.nDot55(context)
            textSize = ringR * 0.40f
            textAlign = Paint.Align.CENTER
        }
        val fm = pctP.fontMetrics
        canvas.drawText("84%", cx, cy - (fm.ascent + fm.descent) / 2f, pctP)
    }

    private fun drawTimerPill(canvas: Canvas, r: RectF) {
        val h = r.height()
        NothingTheme.drawCardBackground(canvas, r, h / 2f, palette)
        val pad = h * 0.30f
        val dotR = h * 0.15f
        paint.style = Paint.Style.FILL
        paint.color = palette.accentYellow
        canvas.drawCircle(r.left + pad + dotR, r.centerY(), dotR, paint)

        val timeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textPrimary
            typeface = NothingFonts.geistMono(context)
            textSize = h * 0.36f
        }
        val fm = timeP.fontMetrics
        canvas.drawText("05:00", r.left + pad + dotR * 3.1f, r.centerY() - (fm.ascent + fm.descent) / 2f, timeP)

        val barL = r.left + r.width() * 0.50f
        val barR = r.right - pad
        val barY = r.centerY()
        paint.strokeWidth = h * 0.10f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = palette.containerTertiary
        canvas.drawLine(barL, barY, barR, barY, paint)
        paint.color = palette.accentYellow
        canvas.drawLine(barL, barY, barL + (barR - barL) * 0.68f, barY, paint)
    }
}

/**
 * Clean Nothing-style animated pill toggle switch.
 */
private class NothingToggleSwitch(
    context: Context,
    initialChecked: Boolean,
    private val uiDark: Boolean,
) : View(context) {

    var isChecked = initialChecked
        private set
    var onCheckedChange: ((Boolean) -> Unit)? = null
    private var progress = if (initialChecked) 1f else 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var anim: ValueAnimator? = null

    init {
        setOnClickListener { toggle() }
    }

    fun toggle() {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        isChecked = !isChecked
        anim?.cancel()
        anim = ValueAnimator.ofFloat(progress, if (isChecked) 1f else 0f).apply {
            duration = 160L
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        onCheckedChange?.invoke(isChecked)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = h / 2f
        rect.set(0f, 0f, w, h)

        val offTrack = if (uiDark) 0xFF2B2D33.toInt() else 0xFFD5D8DE.toInt()
        val onTrack = if (uiDark) 0xFFF5F6F8.toInt() else 0xFF16171A.toInt()
        paint.style = Paint.Style.FILL
        paint.color = lerpColor(offTrack, onTrack, progress)
        canvas.drawRoundRect(rect, r, r, paint)

        val thumbPad = h * 0.14f
        val thumbR = r - thumbPad
        val cx = thumbPad + thumbR + progress * (w - 2f * (thumbPad + thumbR))
        val cy = h / 2f
        val offThumb = if (uiDark) 0xFFA2A6AE.toInt() else 0xFFFFFFFF.toInt()
        val onThumb = if (uiDark) 0xFF111215.toInt() else 0xFFFFFFFF.toInt()
        paint.color = lerpColor(offThumb, onThumb, progress)
        canvas.drawCircle(cx, cy, thumbR, paint)
    }

    private fun lerpColor(a: Int, b: Int, t: Float): Int {
        val ca = (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t).toInt()
        val cr = (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt()
        val cg = (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt()
        val cb = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
        return Color.argb(ca, cr, cg, cb)
    }
}
