/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.theme.NothingFonts
import com.nothing.widgets.theme.NothingTheme
import com.nothing.widgets.util.WidgetPrefs

class CollectorConfigActivity : Activity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var countLabel: TextView
    private lateinit var titleInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }

        val dark = NothingTheme.isSystemDark(this)
        val bg = if (dark) 0xFF101113.toInt() else 0xFFF5F6F8.toInt()
        val cardBg = if (dark) 0xFF1C1D21.toInt() else Color.WHITE
        val ink = if (dark) 0xFFF2F2F2.toInt() else 0xFF1C1C1C.toInt()
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(20), dp(44), dp(20), dp(28))
        }
        root.addView(TextView(this).apply {
            text = "COLLECTORS"
            typeface = NothingFonts.nDot55(this@CollectorConfigActivity)
            textSize = 24f
            setTextColor(ink)
        })

        countLabel = TextView(this).apply {
            text = "${WidgetPrefs.getCollectorUris(this@CollectorConfigActivity, appWidgetId).size} items selected"
            textSize = 14f
            setTextColor(ink)
            setPadding(0, dp(8), 0, dp(16))
        }
        root.addView(countLabel)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                setColor(cardBg)
                cornerRadius = dp(20).toFloat()
            }
        }
        titleInput = EditText(this).apply {
            hint = "Collection name"
            setText(WidgetPrefs.getCollectorLabel(this@CollectorConfigActivity, appWidgetId))
            setTextColor(ink)
        }
        card.addView(titleInput)

        val currentStyle = WidgetPrefs.getCollectorStyle(this, appWidgetId)
        val group = RadioGroup(this)
        listOf("rect" to "Rectangle", "circle" to "Circle", "outline" to "Outline (Dashed)").forEachIndexed { idx, (key, label) ->
            group.addView(RadioButton(this).apply {
                id = 300 + idx
                text = label
                setTextColor(ink)
                isChecked = key == currentStyle
                tag = key
            })
        }
        group.setOnCheckedChangeListener { rg, id ->
            val key = rg.findViewById<RadioButton>(id)?.tag as? String ?: return@setOnCheckedChangeListener
            WidgetPrefs.setCollectorStyle(this, appWidgetId, key)
            NothingWidgetsApp.refreshAllWidgets(this)
        }
        card.addView(group)
        root.addView(card)

        WidgetSettingsActivity.addThemeCard(this, root, appWidgetId)

        root.addView(Button(this).apply {
            text = "Pick Photos / Stickers"
            isAllCaps = false
            setOnClickListener {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
                startActivityForResult(pick, REQ_PICK)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(16) }
        })

        root.addView(Button(this).apply {
            text = "Done"
            isAllCaps = false
            setOnClickListener {
                WidgetPrefs.setCollectorLabel(this@CollectorConfigActivity, appWidgetId, titleInput.text.toString().ifBlank { "COLLECTOR" })
                NothingWidgetsApp.refreshAllWidgets(this@CollectorConfigActivity)
                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                finish()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) }
        })

        setContentView(root)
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
            NothingWidgetsApp.refreshAllWidgets(this)
        }
    }

    companion object {
        private const val REQ_PICK = 101
    }
}
