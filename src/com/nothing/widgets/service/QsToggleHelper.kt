/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.service

import android.app.NotificationManager
import android.app.UiModeManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.PowerManager
import android.provider.Settings
import android.view.HapticFeedbackConstants

/**
 * Real system toggles for the Nothing OS 5.0 Quick Settings widgets (1x1, 2x1, 2x2).
 */
enum class QsTileType(val id: String, val label: String) {
    TORCH("torch", "Torch"),
    WIFI("wifi", "Wi-Fi"),
    BLUETOOTH("bluetooth", "Bluetooth"),
    RINGER("ringer", "Ringer"),
    DND("dnd", "DND"),
    ROTATION("rotation", "Auto-rotate"),
    DARK_THEME("dark_theme", "Dark mode"),
    BATTERY_SAVER("battery_saver", "Saver"),
    DATA("data", "Mobile data"),
    AIRPLANE("airplane", "Airplane"),
    HOTSPOT("hotspot", "Hotspot"),
    EXTRA_DIM("extra_dim", "Extra dim");

    companion object {
        fun fromId(id: String?): QsTileType =
            entries.firstOrNull { it.id == id } ?: TORCH
    }
}

object QsToggleHelper {
    @Volatile
    private var torchEnabled = false

    @Volatile
    private var torchCallbackRegistered = false

    fun ensureTorchCallback(context: Context, onChanged: () -> Unit) {
        if (torchCallbackRegistered) return
        val cm = context.applicationContext.getSystemService(CameraManager::class.java) ?: return
        torchCallbackRegistered = true
        runCatching {
            cm.registerTorchCallback(
                object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                        torchEnabled = enabled
                        onChanged()
                    }
                },
                null,
            )
        }
    }

    fun isActive(context: Context, type: QsTileType): Boolean = when (type) {
        QsTileType.TORCH -> torchEnabled
        QsTileType.WIFI -> runCatching {
            context.getSystemService(WifiManager::class.java)?.isWifiEnabled == true
        }.getOrDefault(false)
        QsTileType.BLUETOOTH -> runCatching {
            context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
        }.getOrDefault(false)
        QsTileType.RINGER -> runCatching {
            context.getSystemService(AudioManager::class.java)?.ringerMode == AudioManager.RINGER_MODE_NORMAL
        }.getOrDefault(true)
        QsTileType.DND -> runCatching {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm != null && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        }.getOrDefault(false)
        QsTileType.ROTATION -> runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        }.getOrDefault(false)
        QsTileType.DARK_THEME -> runCatching {
            context.getSystemService(UiModeManager::class.java)?.nightMode == UiModeManager.MODE_NIGHT_YES
        }.getOrDefault(false)
        QsTileType.BATTERY_SAVER -> runCatching {
            context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        }.getOrDefault(false)
        QsTileType.DATA -> runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            cm?.activeNetworkInfo?.isConnected == true
        }.getOrDefault(false)
        QsTileType.AIRPLANE -> runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        }.getOrDefault(false)
        QsTileType.HOTSPOT -> runCatching {
            val wm = context.getSystemService(WifiManager::class.java)
            val m = wm?.javaClass?.getMethod("isWifiApEnabled")
            (m?.invoke(wm) as? Boolean) == true
        }.getOrDefault(false)
        QsTileType.EXTRA_DIM -> runCatching {
            Settings.Secure.getInt(context.contentResolver, "reduce_bright_colors_activated", 0) == 1
        }.getOrDefault(false)
    }

    fun statusText(context: Context, type: QsTileType): String = when (type) {
        QsTileType.RINGER -> when (context.getSystemService(AudioManager::class.java)?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "Silent"
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
            else -> "Ring"
        }
        else -> if (isActive(context, type)) "On" else "Off"
    }

    @Suppress("DEPRECATION")
    fun toggle(context: Context, type: QsTileType) {
        when (type) {
            QsTileType.TORCH -> {
                val cm = context.getSystemService(CameraManager::class.java) ?: return
                val id = cm.cameraIdList.firstOrNull {
                    runCatching {
                        cm.getCameraCharacteristics(it)
                            .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                    }.getOrDefault(false)
                } ?: return
                val next = !torchEnabled
                runCatching {
                    cm.setTorchMode(id, next)
                    torchEnabled = next
                }
            }
            QsTileType.WIFI -> {
                val wm = context.getSystemService(WifiManager::class.java) ?: return
                val ok = runCatching { wm.setWifiEnabled(!wm.isWifiEnabled) }.getOrDefault(false)
                if (!ok) openPanel(context, Settings.Panel.ACTION_WIFI)
            }
            QsTileType.BLUETOOTH -> {
                val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
                val ok = if (adapter != null) {
                    runCatching {
                        if (adapter.isEnabled) adapter.disable() else adapter.enable()
                    }.getOrDefault(false)
                } else {
                    false
                }
                if (!ok) openPanel(context, Settings.ACTION_BLUETOOTH_SETTINGS)
            }
            QsTileType.RINGER -> {
                val am = context.getSystemService(AudioManager::class.java) ?: return
                val next = when (am.ringerMode) {
                    AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                    AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                    else -> AudioManager.RINGER_MODE_NORMAL
                }
                runCatching { am.ringerMode = next }
            }
            QsTileType.DND -> {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                val active = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                runCatching {
                    nm.setInterruptionFilter(
                        if (active) NotificationManager.INTERRUPTION_FILTER_ALL
                        else NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                    )
                }.onFailure { openPanel(context, "android.settings.ZEN_MODE_SETTINGS") }
            }
            QsTileType.ROTATION -> {
                val cur = Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                runCatching {
                    Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (cur == 1) 0 else 1)
                }.onFailure { openPanel(context, Settings.ACTION_DISPLAY_SETTINGS) }
            }
            QsTileType.DARK_THEME -> {
                val um = context.getSystemService(UiModeManager::class.java) ?: return
                val next = um.nightMode != UiModeManager.MODE_NIGHT_YES
                runCatching {
                    um.nightMode = if (next) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
                }.onFailure { openPanel(context, Settings.ACTION_DISPLAY_SETTINGS) }
            }
            QsTileType.BATTERY_SAVER -> {
                val pm = context.getSystemService(PowerManager::class.java) ?: return
                val ok = runCatching { pm.setPowerSaveModeEnabled(!pm.isPowerSaveMode) }.getOrDefault(false)
                if (!ok) openPanel(context, Settings.ACTION_BATTERY_SAVER_SETTINGS)
            }
            QsTileType.DATA -> openPanel(context, Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            QsTileType.AIRPLANE -> {
                val cur = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
                val ok = runCatching {
                    val next = !cur
                    Settings.Global.putInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, if (next) 1 else 0)
                    context.sendBroadcast(Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED).putExtra("state", next))
                    true
                }.getOrDefault(false)
                if (!ok) openPanel(context, Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            }
            QsTileType.HOTSPOT -> openPanel(context, "android.settings.TETHER_SETTINGS")
            QsTileType.EXTRA_DIM -> {
                val cur = Settings.Secure.getInt(context.contentResolver, "reduce_bright_colors_activated", 0)
                val ok = runCatching {
                    Settings.Secure.putInt(context.contentResolver, "reduce_bright_colors_activated", if (cur == 1) 0 else 1)
                }.getOrDefault(false)
                if (!ok) openPanel(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
            }
        }
    }

    private fun openPanel(context: Context, action: String) {
        runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
