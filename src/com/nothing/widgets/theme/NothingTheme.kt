/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.theme

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.nothing.widgets.util.WidgetPrefs

enum class WidgetThemeMode(val id: String, val label: String) {
    LUCENT("lucent", "Lucent"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "Follow system");

    companion object {
        fun fromId(id: String?): WidgetThemeMode =
            entries.firstOrNull { it.id == id } ?: LUCENT
    }
}

enum class WidgetStyleMode(val id: String, val label: String) {
    TRANSLUCENT("translucent", "Translucent"),
    CLASSIC("classic", "Classic"),
    DYNAMIC("dynamic", "Dynamic");

    companion object {
        fun fromId(id: String?): WidgetStyleMode =
            entries.firstOrNull { it.id == id } ?: TRANSLUCENT
    }
}

enum class WidgetAccentMode(val id: String, val label: String, val color: Int) {
    MONO("mono", "Mono", 0xFF4B4E57.toInt()),
    RED("red", "Red", 0xFFD71921.toInt()),
    BLUE("blue", "Blue", 0xFF4C94EB.toInt());

    companion object {
        fun fromId(id: String?): WidgetAccentMode =
            entries.firstOrNull { it.id == id } ?: RED
    }
}

/**
 * Exact Nothing OS 5.0 color tokens extracted from NothingCardLab (FroggerPro).
 */
data class NothingPalette(
    val isLucent: Boolean,
    val isDark: Boolean,
    val containerBackdrop: Int,
    val containerPrimary: Int,
    val containerSecondary: Int,
    val containerTertiary: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textTertiary: Int,
    val accentRed: Int,
    val accentBlue: Int,
    val accentYellow: Int,
    val borderTop: Int,
    val borderBottom: Int,
    val sheenTop: Int,
)

object NothingTheme {
    const val NOTHING_RED = 0xFFD71921.toInt()
    const val NOTHING_BLUE = 0xFF4C94EB.toInt()
    const val NOTHING_YELLOW = 0xFFFFC700.toInt()

    fun isSystemDark(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    fun resolve(context: Context, appWidgetId: Int = -1): NothingPalette {
        val style = WidgetPrefs.getStyleMode(context, appWidgetId)
        val dark = WidgetPrefs.isDarkTheme(context, appWidgetId)
        val accent = WidgetPrefs.getAccentMode(context, appWidgetId)
        val wallSeed = if (style == WidgetStyleMode.DYNAMIC) {
            runCatching {
                val wm = android.app.WallpaperManager.getInstance(context)
                wm.getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
            }.getOrNull()
        } else {
            null
        }
        return resolveFor(style, dark, accent, wallSeed)
    }

    fun resolveFor(
        style: WidgetStyleMode,
        dark: Boolean,
        accent: WidgetAccentMode,
        wallpaperSeedColor: Int? = null,
    ): NothingPalette {
        val base = when (style) {
            WidgetStyleMode.TRANSLUCENT -> lucentPalette(dark)
            WidgetStyleMode.CLASSIC -> if (dark) darkPalette() else lightPalette()
            WidgetStyleMode.DYNAMIC -> dynamicPalette(dark, wallpaperSeedColor)
        }
        val aRed = when (accent) {
            WidgetAccentMode.MONO -> if (dark) 0xFFE5E7EB.toInt() else 0xFF27282D.toInt()
            WidgetAccentMode.RED -> NOTHING_RED
            WidgetAccentMode.BLUE -> NOTHING_BLUE
        }
        val aBlue = when (accent) {
            WidgetAccentMode.MONO -> if (dark) 0xFFD1D5DB.toInt() else 0xFF3F4148.toInt()
            WidgetAccentMode.RED -> NOTHING_RED
            WidgetAccentMode.BLUE -> NOTHING_BLUE
        }
        val aYellow = when (accent) {
            WidgetAccentMode.MONO -> if (dark) 0xFFF3F4F6.toInt() else 0xFF1F2024.toInt()
            WidgetAccentMode.RED -> NOTHING_RED
            WidgetAccentMode.BLUE -> NOTHING_BLUE
        }
        return base.copy(accentRed = aRed, accentBlue = aBlue, accentYellow = aYellow)
    }

    private fun dynamicPalette(dark: Boolean, seed: Int?): NothingPalette {
        val hsv = FloatArray(3)
        if (seed != null) {
            Color.colorToHSV(seed, hsv)
            hsv[1] = hsv[1].coerceIn(0.16f, 0.42f)
            hsv[2] = if (dark) 0.17f else 0.93f
        } else {
            hsv[0] = 215f
            hsv[1] = if (dark) 0.24f else 0.16f
            hsv[2] = if (dark) 0.17f else 0.93f
        }
        val baseRgb = Color.HSVToColor(hsv) and 0x00FFFFFF
        val backdrop = ((if (dark) 0xB8 else 0xC4) shl 24) or baseRgb
        val base = if (dark) lucentPalette(true) else lucentPalette(false)
        return base.copy(
            isLucent = true,
            containerBackdrop = backdrop,
            sheenTop = if (dark) 0x26FFFFFF else 0x55FFFFFF,
            borderTop = if (dark) 0x52FFFFFF else 0xAAFFFFFF.toInt(),
        )
    }

    private fun lucentPalette(dark: Boolean): NothingPalette {
        return if (dark) {
            NothingPalette(
                isLucent = true,
                isDark = true,
                containerBackdrop = 0x8C141518.toInt(), // Frosted Lucent dark glass
                containerPrimary = 0x52FFFFFF,
                containerSecondary = 0x33FFFFFF,
                containerTertiary = 0x26FFFFFF,
                textPrimary = 0xFFF5F6F8.toInt(),
                textSecondary = 0xB8E2E4E9.toInt(),
                textTertiary = 0x59FFFFFF,
                accentRed = NOTHING_RED,
                accentBlue = NOTHING_BLUE,
                accentYellow = NOTHING_YELLOW,
                borderTop = 0x45FFFFFF,
                borderBottom = 0x1AFFFFFF,
                sheenTop = 0x1FFFFFFF,
            )
        } else {
            NothingPalette(
                isLucent = true,
                isDark = false,
                containerBackdrop = 0x99F5F6FA.toInt(), // Frosted Lucent light glass
                containerPrimary = 0x38000000,
                containerSecondary = 0x22000000,
                containerTertiary = 0x18000000,
                textPrimary = 0xFF1A1B1E.toInt(),
                textSecondary = 0xB03C3E45.toInt(),
                textTertiary = 0x48000000,
                accentRed = NOTHING_RED,
                accentBlue = NOTHING_BLUE,
                accentYellow = NOTHING_YELLOW,
                borderTop = 0x99FFFFFF.toInt(),
                borderBottom = 0x28000000,
                sheenTop = 0x45FFFFFF,
            )
        }
    }

    private fun darkPalette(): NothingPalette = NothingPalette(
        isLucent = false,
        isDark = true,
        containerBackdrop = 0xFF1C1C1C.toInt(),
        containerPrimary = 0xFF2B2C2F.toInt(),
        containerSecondary = 0xFF242528.toInt(),
        containerTertiary = 0xFF2F3034.toInt(),
        textPrimary = 0xFFF2F2F2.toInt(),
        textSecondary = 0xFF8E9095.toInt(),
        textTertiary = 0xFF47494E.toInt(),
        accentRed = NOTHING_RED,
        accentBlue = NOTHING_BLUE,
        accentYellow = NOTHING_YELLOW,
        borderTop = 0x16FFFFFF,
        borderBottom = 0x0AFFFFFF,
        sheenTop = 0x00000000,
    )

    private fun lightPalette(): NothingPalette = NothingPalette(
        isLucent = false,
        isDark = false,
        containerBackdrop = 0xFFF2F2F2.toInt(),
        containerPrimary = 0xFFE3E4E8.toInt(),
        containerSecondary = 0xFFEAEBEF.toInt(),
        containerTertiary = 0xFFDCDDE2.toInt(),
        textPrimary = 0xFF1C1C1C.toInt(),
        textSecondary = 0xFF6E7075.toInt(),
        textTertiary = 0xFFBCBEC4.toInt(),
        accentRed = NOTHING_RED,
        accentBlue = NOTHING_BLUE,
        accentYellow = NOTHING_YELLOW,
        borderTop = 0x14000000,
        borderBottom = 0x0A000000,
        sheenTop = 0x00000000,
    )

    /**
     * Draws a Nothing OS 5.0 widget card container with authentic Lucent glass sheen & hairline border
     * or matte Dark/Light surface.
     */
    fun drawCardBackground(
        canvas: Canvas,
        rect: RectF,
        cornerRadius: Float,
        palette: NothingPalette,
        circle: Boolean = false,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.FILL
        paint.color = palette.containerBackdrop
        if (circle) {
            val r = minOf(rect.width(), rect.height()) / 2f
            canvas.drawCircle(rect.centerX(), rect.centerY(), r, paint)
        } else {
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
        }

        if (palette.isLucent && Color.alpha(palette.sheenTop) > 0) {
            paint.shader = LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.bottom,
                palette.sheenTop,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
            if (circle) {
                val r = minOf(rect.width(), rect.height()) / 2f
                canvas.drawCircle(rect.centerX(), rect.centerY(), r, paint)
            } else {
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
            }
            paint.shader = null
        }

        // Specular hairline border
        val strokeW = (minOf(rect.width(), rect.height()) * 0.008f).coerceIn(1.5f, 3.0f)
        val inset = strokeW / 2f
        val borderRect = RectF(
            rect.left + inset,
            rect.top + inset,
            rect.right - inset,
            rect.bottom - inset,
        )
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokeW
        paint.shader = LinearGradient(
            borderRect.left,
            borderRect.top,
            borderRect.left,
            borderRect.bottom,
            palette.borderTop,
            palette.borderBottom,
            Shader.TileMode.CLAMP,
        )
        if (circle) {
            val r = minOf(borderRect.width(), borderRect.height()) / 2f
            canvas.drawCircle(borderRect.centerX(), borderRect.centerY(), r, paint)
        } else {
            canvas.drawRoundRect(borderRect, cornerRadius - inset, cornerRadius - inset, paint)
        }
    }
}
