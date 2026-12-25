/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.service

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import com.nothing.widgets.widgets.MediaWidgetProvider

/**
 * Bridges active Android MediaSession playback to Nothing Media Player widget.
 */
class MediaTrackerService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            syncFromController(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            syncFromController(activeController)
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindController(controllers?.firstOrNull())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        sessionManager = getSystemService(MediaSessionManager::class.java)
        val cn = ComponentName(this, MediaTrackerService::class.java)
        runCatching {
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, cn)
            bindController(sessionManager?.getActiveSessions(cn)?.firstOrNull())
        }
    }

    override fun onListenerDisconnected() {
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        bindController(null)
        super.onListenerDisconnected()
    }

    private fun bindController(controller: MediaController?) {
        activeController?.unregisterCallback(controllerCallback)
        activeController = controller
        activeController?.registerCallback(controllerCallback)
        syncFromController(controller)
    }

    private fun syncFromController(controller: MediaController?) {
        currentController = controller
        val meta = controller?.metadata
        trackTitle = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
        trackArtist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
        albumArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        isPlaying = controller?.playbackState?.state == PlaybackState.STATE_PLAYING
        mediaPackage = controller?.packageName
        notifyWidgets(this)
    }

    companion object {
        @Volatile var currentController: MediaController? = null
        @Volatile var trackTitle: String = ""
        @Volatile var trackArtist: String = ""
        @Volatile var albumArt: Bitmap? = null
        @Volatile var isPlaying: Boolean = false
        @Volatile var mediaPackage: String? = null

        fun playPause() {
            val c = currentController ?: return
            if (isPlaying) c.transportControls.pause() else c.transportControls.play()
        }

        fun skipNext() {
            currentController?.transportControls?.skipToNext()
        }

        fun skipPrev() {
            currentController?.transportControls?.skipToPrevious()
        }

        fun notifyWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, MediaWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, MediaWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
