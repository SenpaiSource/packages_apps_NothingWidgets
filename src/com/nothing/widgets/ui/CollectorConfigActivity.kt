/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.util.WidgetPrefs
import com.nothing.widgets.widgets.CollectorWidget2x2Provider

class CollectorConfigActivity : Activity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var countLabel: TextView
    private lateinit var titleInput: EditText
    private var previewRefresh: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }
        val providerClass = WidgetConfigChrome.resolveProviderClass(
            this,
            appWidgetId,
            CollectorWidget2x2Provider::class.java.name,
        )
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        WidgetConfigChrome.scaffoldWithPreview(
            activity = this,
            title = "Collectors",
            primaryLabel = "Done",
            previewProviderClass = providerClass,
            appWidgetId = appWidgetId,
            onPrimary = {
                WidgetPrefs.setCollectorLabel(this, appWidgetId, titleInput.text.toString().ifBlank { "COLLECTOR" })
                WidgetConfigChrome.finishOk(this, appWidgetId)
            },
        ) { root, p, refreshPreview ->
            previewRefresh = refreshPreview
            countLabel = TextView(this).apply {
                text = "${WidgetPrefs.getCollectorUris(this@CollectorConfigActivity, appWidgetId).size} items selected"
                typeface = NothingFonts.geistMono(this@CollectorConfigActivity)
                textSize = 12f
                setTextColor(p.subInk)
                setPadding(dp(6), 0, dp(6), dp(8))
            }
            root.addView(countLabel)

            val card = WidgetConfigChrome.card(this, p)
            titleInput = WidgetConfigChrome.textField(
                this,
                p,
                "Collection name",
                WidgetPrefs.getCollectorLabel(this, appWidgetId),
            ).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(12) }
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        WidgetPrefs.setCollectorLabel(this@CollectorConfigActivity, appWidgetId, s?.toString().orEmpty().ifBlank { "COLLECTOR" })
                        refreshPreview()
                    }
                })
            }
            card.addView(titleInput)
            card.addView(
                WidgetConfigChrome.segmentedRow(
                    activity = this,
                    p = p,
                    options = listOf("rect" to "Rect", "circle" to "Circle", "outline" to "Outline"),
                    initialKey = WidgetPrefs.getCollectorStyle(this, appWidgetId),
                ) { key ->
                    WidgetPrefs.setCollectorStyle(this, appWidgetId, key)
                    refreshPreview()
                    NothingWidgetsApp.refreshAllWidgets(this)
                },
            )
            card.addView(
                WidgetConfigChrome.secondaryPill(this, p, "Pick photos / stickers") {
                    val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                    startActivityForResult(pick, REQ_PICK)
                },
            )
            root.addView(card)

            WidgetSettingsActivity.addThemeCard(this, root, appWidgetId, onStyleChanged = refreshPreview)
        }
    }

    @Deprecated("Uses standard activity result without ActivityResultContracts dependency")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK || resultCode != RESULT_OK || data == null) return
        val uris = mutableListOf<String>()
        val clip = data.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                val uri = clip.getItemAt(i).uri
                runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                uris.add(uri.toString())
            }
        } else if (data.data != null) {
            val uri = data.data!!
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            uris.add(uri.toString())
        }
        if (uris.isNotEmpty()) {
            WidgetPrefs.setCollectorUris(this, appWidgetId, uris)
            countLabel.text = "${uris.size} items selected"
            previewRefresh?.invoke()
            NothingWidgetsApp.refreshAllWidgets(this)
        }
    }

    companion object {
        private const val REQ_PICK = 101
    }
}
