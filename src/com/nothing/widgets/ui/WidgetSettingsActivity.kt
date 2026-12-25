/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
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
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.theme.WidgetAccentMode
import com.nothing.widgets.theme.WidgetStyleMode
import com.nothing.widgets.util.WidgetPrefs
import com.nothing.widgets.widgets.DigitalClockWidgetProvider

/**
 * Nothing OS 5.0 "Theme & Style" screen:
 * - Centered live preview of ONLY the specific widget being configured over the real wallpaper cutout
 * - Translucent / Classic / Dynamic segmented pill control
 * - Dark theme toggle & 3-dot Colour accent selector
 * - Shows access rows ONLY when permission is missing (hidden once granted)
 */
class WidgetSettingsActivity : Activity() {

    private var permCard: LinearLayout? = null
    private var usageRow: View? = null
    private var permDivider: View? = null
    private var notifRow: View? = null
    private var livePreview: SingleWidgetPreviewView? = null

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

        val providerClass = WidgetConfigChrome.resolveProviderClass(
            this,
            appWidgetId,
            DigitalClockWidgetProvider::class.java.name,
        )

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

        var style = if (hasId) WidgetPrefs.getStyleMode(this, appWidgetId) else WidgetPrefs.getGlobalStyleMode(this)
        var darkWidget = if (hasId) WidgetPrefs.isDarkTheme(this, appWidgetId) else WidgetPrefs.isGlobalDarkTheme(this)
        var accent = if (hasId) WidgetPrefs.getAccentMode(this, appWidgetId) else WidgetPrefs.getGlobalAccentMode(this)

        val cutoutShell = WallpaperCutoutLayout(this, bg).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(84))
        }

        // Minimal top bar: back arrow + centered "Theme & Style" + refresh icon
        val topBar = FrameLayout(this).apply { setPadding(0, dp(2), 0, dp(10)) }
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
            text = "Theme & Style"
            typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
            paint.isFakeBoldText = true
            textSize = 17.5f
            setTextColor(ink)
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(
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
                livePreview?.refresh()
                Toast.makeText(this@WidgetSettingsActivity, "Widgets refreshed", Toast.LENGTH_SHORT).show()
            }
        }
        topBar.addView(refreshTopBtn, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.END or Gravity.CENTER_VERTICAL))
        content.addView(topBar)

        // Live wallpaper-backed preview of ONLY this specific widget
        val previewCard = SingleWidgetPreviewView(this, appWidgetId, providerClass).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(274),
            ).apply {
                leftMargin = dp(4)
                rightMargin = dp(4)
                topMargin = dp(4)
                bottomMargin = dp(16)
            }
        }.also { livePreview = it }
        content.addView(previewCard)
        cutoutShell.attachHoleView(previewCard, dpF(26f))

        fun applyAndRedraw() {
            if (hasId) {
                WidgetPrefs.setWidgetStyleMode(this, appWidgetId, style)
                WidgetPrefs.setWidgetDarkTheme(this, appWidgetId, darkWidget)
                WidgetPrefs.setWidgetAccentMode(this, appWidgetId, accent)
            } else {
                WidgetPrefs.setGlobalStyleMode(this, style)
                WidgetPrefs.setGlobalDarkTheme(this, darkWidget)
                WidgetPrefs.setGlobalAccentMode(this, accent)
            }
            previewCard.refresh()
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

        // Missing-access prompt card — completely hidden once permissions are granted
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dpF(22f)
                setStroke(dp(1), cardStroke)
            }
        }.also { permCard = it }

        fun makeActionRow(title: String, onClick: () -> Unit): View {
            return LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(13), dp(16), dp(13))
                background = RippleDrawable(
                    ColorStateList.valueOf(rippleCol),
                    null,
                    GradientDrawable().apply {
                        setColor(Color.WHITE)
                        cornerRadius = dpF(16f)
                    },
                )
                addView(TextView(this@WidgetSettingsActivity).apply {
                    text = title
                    typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
                    textSize = 14.5f
                    setTextColor(ink)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(TextView(this@WidgetSettingsActivity).apply {
                    text = "Allow"
                    typeface = NothingFonts.geistRegular(this@WidgetSettingsActivity)
                    paint.isFakeBoldText = true
                    textSize = 13f
                    setTextColor(NothingTheme.NOTHING_RED)
                })
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                }
            }
        }

        usageRow = makeActionRow("Usage access") {
            runCatching { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        }.also { card.addView(it) }

        permDivider = View(this).apply {
            setBackgroundColor(dividerCol)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1).coerceAtLeast(1)).apply {
                marginStart = dp(20)
                marginEnd = dp(20)
            }
        }.also { card.addView(it) }

        notifRow = makeActionRow("Notification access") {
            runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }.also { card.addView(it) }

        content.addView(card)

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
                    previewCard.refresh()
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
        updateAccessVisibility()
    }

    override fun onResume() {
        super.onResume()
        updateAccessVisibility()
        livePreview?.refresh()
    }

    private fun updateAccessVisibility() {
        val needUsage = !WidgetConfigChrome.hasUsageAccess(this)
        val needNotif = !WidgetConfigChrome.hasNotificationAccess(this)
        usageRow?.visibility = if (needUsage) View.VISIBLE else View.GONE
        notifRow?.visibility = if (needNotif) View.VISIBLE else View.GONE
        permDivider?.visibility = if (needUsage && needNotif) View.VISIBLE else View.GONE
        permCard?.visibility = if (needUsage || needNotif) View.VISIBLE else View.GONE
    }

    companion object {
        /**
         * Compact reusable style selector card for widget-specific config activities.
         */
        fun addThemeCard(
            activity: Activity,
            parent: LinearLayout,
            appWidgetId: Int,
            topMarginDp: Int = 12,
            onStyleChanged: (() -> Unit)? = null,
        ): () -> WidgetStyleMode {
            val uiDark = NothingTheme.isSystemDark(activity)
            val cardBg = if (uiDark) 0xFF1A1B1F.toInt() else 0xFFFFFFFF.toInt()
            val segBg = if (uiDark) 0xFF24262C.toInt() else 0xFFE6E8EC.toInt()
            val segActiveBg = if (uiDark) 0xFF3A3D45.toInt() else 0xFFFFFFFF.toInt()
            val cardStroke = if (uiDark) 0x18FFFFFF else 0x0E000000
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
                onStyleChanged?.invoke()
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
                    textSize = 13f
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
                textSize = 14.5f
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
                    layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply {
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
                wrap.addView(dot, FrameLayout.LayoutParams(dp(21), dp(21), Gravity.CENTER))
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
