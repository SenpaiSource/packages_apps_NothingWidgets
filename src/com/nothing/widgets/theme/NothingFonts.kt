/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.theme

import android.content.Context
import android.graphics.Typeface
import java.util.concurrent.ConcurrentHashMap

object NothingFonts {
    private val cache = ConcurrentHashMap<String, Typeface>()

    private fun load(context: Context, assetName: String, fallback: Typeface): Typeface {
        return cache.getOrPut(assetName) {
            runCatching {
                Typeface.createFromAsset(context.assets, "fonts/$assetName")
            }.getOrDefault(fallback)
        }
    }

    fun nTypeRegular(context: Context): Typeface =
        load(context, "NType82-Regular.otf", Typeface.SANS_SERIF)

    fun nTypeHeadline(context: Context): Typeface =
        load(context, "NType82-Headline.otf", Typeface.DEFAULT_BOLD)

    fun nDot55(context: Context): Typeface =
        load(context, "Ndot-55.otf", Typeface.MONOSPACE)

    fun nDot57(context: Context): Typeface =
        load(context, "Ndot-57.otf", Typeface.MONOSPACE)

    fun geistRegular(context: Context): Typeface =
        load(context, "Geist-Regular.ttf", Typeface.SANS_SERIF)

    fun geistMono(context: Context): Typeface =
        load(context, "GeistMono-Regular.ttf", Typeface.MONOSPACE)

    fun letteraMono(context: Context): Typeface =
        load(context, "LetteraMonoLL-Regular.otf", Typeface.MONOSPACE)
}
