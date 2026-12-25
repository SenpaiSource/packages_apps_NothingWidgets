/*
 * Copyright (C) 2026 Lunaris CLO
 * SPDX-License-Identifier: Apache-2.0
 */
package com.nothing.widgets.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.IBinder
import com.nothing.widgets.NothingWidgetsApp
import com.nothing.widgets.R
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-asset ambient sound generator for Nothing OS 5.0 Scene Music widgets
 * (Focus / Calm & Rest / Sleep). Generates smooth filtered noise / soft harmonic drone.
 */
class AmbientSoundService : Service() {
    @Volatile
    private var playing = false
    private var worker: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val scene = intent?.getStringExtra(EXTRA_SCENE) ?: return START_NOT_STICKY
        if (intent.action == ACTION_STOP || (activeScene == scene && playing)) {
            stopAudio()
            stopSelf()
            return START_NOT_STICKY
        }
        startAudio(scene)
        return START_NOT_STICKY
    }

    private fun startAudio(scene: String) {
        stopAudio()
        activeScene = scene
        playing = true
        ensureChannel()
        val label = when (scene) {
            SCENE_FOCUS -> "Focus"
            SCENE_SLEEP -> "Sleep"
            else -> "Calm & Rest"
        }
        val notif = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_nothing_widgets)
            .setContentTitle("Scene Music · $label")
            .setContentText("Tap widget to stop")
            .setOngoing(true)
            .build()
        startForeground(NOTIF_ID, notif)
        NothingWidgetsApp.refreshAllWidgets(this)

        worker = Thread {
            val sampleRate = 24000
            val bufSamples = 2048
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(bufSamples * 2 * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val pcm = ShortArray(bufSamples)
            var last = 0f
            var phase = 0.0
            val freq = when (scene) {
                SCENE_FOCUS -> 174.0
                SCENE_SLEEP -> 108.0
                else -> 136.1
            }
            val filterAlpha = when (scene) {
                SCENE_FOCUS -> 0.14f
                SCENE_SLEEP -> 0.04f
                else -> 0.08f
            }
            val noiseAmp = when (scene) {
                SCENE_FOCUS -> 0.12f
                SCENE_SLEEP -> 0.18f
                else -> 0.14f
            }
            val droneAmp = when (scene) {
                SCENE_FOCUS -> 0.09f
                SCENE_SLEEP -> 0.04f
                else -> 0.07f
            }
            runCatching {
                track.play()
                while (playing) {
                    for (i in pcm.indices) {
                        val white = (Random.nextFloat() * 2f - 1f)
                        last += filterAlpha * (white - last)
                        val drone = sin(phase).toFloat() * droneAmp
                        phase += 2.0 * PI * freq / sampleRate
                        if (phase > 2.0 * PI * 1000) phase -= 2.0 * PI * 1000
                        val s = (last * noiseAmp + drone).coerceIn(-0.9f, 0.9f)
                        pcm[i] = (s * 32767).toInt().toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                }
            }
            runCatching { track.stop() }
            runCatching { track.release() }
        }.apply {
            name = "NothingAmbientAudio"
            isDaemon = true
            start()
        }
    }

    private fun stopAudio() {
        playing = false
        worker?.interrupt()
        worker = null
        activeScene = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        NothingWidgetsApp.refreshAllWidgets(this)
    }

    override fun onDestroy() {
        stopAudio()
        super.onDestroy()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Scene Music", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    companion object {
        const val SCENE_CALM = "calm"
        const val SCENE_FOCUS = "focus"
        const val SCENE_SLEEP = "sleep"
        const val EXTRA_SCENE = "scene"
        const val ACTION_TOGGLE = "com.nothing.widgets.ACTION_AMBIENT_TOGGLE"
        const val ACTION_STOP = "com.nothing.widgets.ACTION_AMBIENT_STOP"
        private const val CHANNEL_ID = "scene_music_channel"
        private const val NOTIF_ID = 4401

        @Volatile
        var activeScene: String? = null
            private set

        fun toggle(context: Context, scene: String) {
            val intent = Intent(context, AmbientSoundService::class.java).apply {
                action = if (activeScene == scene) ACTION_STOP else ACTION_TOGGLE
                putExtra(EXTRA_SCENE, scene)
            }
            context.startForegroundService(intent)
        }
    }
}
