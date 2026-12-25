/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.util.WidgetPrefs
import com.nothing.widgets.widgets.PhotoWidgetProvider

class PhotoConfigActivity : Activity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var previewRefresh: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }

        WidgetConfigChrome.scaffoldWithPreview(
            activity = this,
            title = "Photo Frame",
            primaryLabel = "Done",
            previewProviderClass = PhotoWidgetProvider::class.java.name,
            appWidgetId = appWidgetId,
            onPrimary = { WidgetConfigChrome.finishOk(this, appWidgetId) },
        ) { root, p, refreshPreview ->
            previewRefresh = refreshPreview
            val card = WidgetConfigChrome.card(this, p)
            card.addView(
                WidgetConfigChrome.segmentedRow(
                    activity = this,
                    p = p,
                    options = listOf("square" to "Square", "circle" to "Circle"),
                    initialKey = if (WidgetPrefs.isPhotoCircle(this, appWidgetId)) "circle" else "square",
                ) { key ->
                    WidgetPrefs.setPhotoCircle(this, appWidgetId, key == "circle")
                    refreshPreview()
                    NothingWidgetsApp.refreshAllWidgets(this)
                },
            )
            card.addView(
                WidgetConfigChrome.secondaryPill(this, p, "Choose photo") {
                    val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                    }
                    startActivityForResult(pick, 102)
                },
            )
            root.addView(card)

            WidgetSettingsActivity.addThemeCard(this, root, appWidgetId, onStyleChanged = refreshPreview)
        }
    }

    @Deprecated("Uses standard activity result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (requestCode == 102 && resultCode == RESULT_OK) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            WidgetPrefs.setPhotoUri(this, appWidgetId, uri.toString())
            previewRefresh?.invoke()
            NothingWidgetsApp.refreshAllWidgets(this)
        }
    }
}
