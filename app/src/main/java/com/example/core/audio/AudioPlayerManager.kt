package com.example.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import java.util.concurrent.Executors

/**
 * Manages soft-looping Background Music (BGM) for active Premium members
 * and outgoing Caller Tune playback during WebRTC call ringing.
 *
 * All MediaPlayer lifecycle calls are serialized onto a single background
 * executor so native IPC / network stream preparation never stalls the UI thread.
 */
object AudioPlayerManager {
    private const val TAG = "FleearnAudio"
    private const val BGM_VOLUME = 0.22f
    private const val CALLER_TUNE_VOLUME = 0.78f

    private val audioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "FleearnAudioWorker").apply { isDaemon = true }
    }

    private var bgmPlayer: MediaPlayer? = null
    private var callerTunePlayer: MediaPlayer? = null

    @Volatile private var desiredBgmEnabled: Boolean = false
    @Volatile private var desiredBgmUrl: String? = null
    @Volatile private var isInForeground: Boolean = true
    @Volatile private var isCallerTuneActive: Boolean = false
    @Volatile private var isCallConnected: Boolean = false
    private var loadedBgmUrl: String? = null

    fun updateBgmPreference(context: Context, enabled: Boolean, url: String?) {
        val cleanUrl = url?.trim()?.takeIf { it.isNotBlank() }
        if (desiredBgmEnabled == enabled && desiredBgmUrl == cleanUrl) {
            return
        }
        desiredBgmEnabled = enabled
        desiredBgmUrl = cleanUrl
        audioExecutor.execute {
            syncBgmPlaybackInternal()
        }
    }

    fun onAppForegrounded(context: Context) {
        if (isInForeground) return
        isInForeground = true
        audioExecutor.execute {
            syncBgmPlaybackInternal()
        }
    }

    fun onAppBackgrounded() {
        if (!isInForeground) return
        isInForeground = false
        audioExecutor.execute {
            pauseBgmInternal()
        }
    }

    fun onCallConnected(connected: Boolean, context: Context? = null) {
        isCallConnected = connected
        audioExecutor.execute {
            if (connected) {
                isCallerTuneActive = false
                stopCallerTunePlayerOnly()
                pauseBgmInternal()
            } else {
                syncBgmPlaybackInternal()
            }
        }
    }

    fun playCallerTune(context: Context, url: String?) {
        val cleanUrl = url?.trim()?.takeIf { it.isNotBlank() } ?: return
        isCallerTuneActive = true
        audioExecutor.execute {
            pauseBgmInternal()
            stopCallerTunePlayerOnly()
            runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    isLooping = true
                    setVolume(CALLER_TUNE_VOLUME, CALLER_TUNE_VOLUME)
                    setDataSource(cleanUrl)
                    setOnPreparedListener { player ->
                        if (isCallerTuneActive && !isCallConnected) {
                            runCatching { player.start() }
                        } else {
                            runCatching { player.release() }
                        }
                    }
                    setOnErrorListener { player, _, _ ->
                        runCatching { player.release() }
                        if (callerTunePlayer === player) callerTunePlayer = null
                        true
                    }
                    prepareAsync()
                }
                callerTunePlayer = mp
            }.onFailure {
                Log.w(TAG, "Failed to start caller tune: ${it.message}")
                isCallerTuneActive = false
                syncBgmPlaybackInternal()
            }
        }
    }

    fun stopCallerTune(context: Context? = null) {
        isCallerTuneActive = false
        audioExecutor.execute {
            stopCallerTunePlayerOnly()
            syncBgmPlaybackInternal()
        }
    }

    fun stopAll() {
        desiredBgmEnabled = false
        desiredBgmUrl = null
        isCallerTuneActive = false
        isCallConnected = false
        audioExecutor.execute {
            stopCallerTunePlayerOnly()
            releaseBgmInternal()
        }
    }

    private fun stopCallerTunePlayerOnly() {
        val player = callerTunePlayer ?: return
        callerTunePlayer = null
        runCatching {
            if (player.isPlaying) player.stop()
        }
        runCatching { player.release() }
    }

    private fun syncBgmPlaybackInternal() {
        val url = desiredBgmUrl
        val shouldPlay = desiredBgmEnabled &&
            !url.isNullOrBlank() &&
            isInForeground &&
            !isCallerTuneActive &&
            !isCallConnected

        if (!shouldPlay) {
            if (!desiredBgmEnabled || url.isNullOrBlank()) {
                releaseBgmInternal()
            } else {
                pauseBgmInternal()
            }
            return
        }

        val existing = bgmPlayer
        if (existing != null && loadedBgmUrl == url) {
            runCatching {
                existing.setVolume(BGM_VOLUME, BGM_VOLUME)
                if (!existing.isPlaying) existing.start()
            }
            return
        }

        releaseBgmInternal()
        loadedBgmUrl = url
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                isLooping = true
                setVolume(BGM_VOLUME, BGM_VOLUME)
                setDataSource(url)
                setOnPreparedListener { player ->
                    if (desiredBgmEnabled && isInForeground && !isCallerTuneActive && !isCallConnected && bgmPlayer === player) {
                        runCatching { player.start() }
                    }
                }
                setOnErrorListener { player, _, _ ->
                    runCatching { player.release() }
                    if (bgmPlayer === player) {
                        bgmPlayer = null
                        loadedBgmUrl = null
                    }
                    true
                }
                prepareAsync()
            }
            bgmPlayer = mp
        }.onFailure {
            Log.w(TAG, "Failed to start BGM: ${it.message}")
            loadedBgmUrl = null
        }
    }

    private fun pauseBgmInternal() {
        runCatching {
            bgmPlayer?.let { if (it.isPlaying) it.pause() }
        }
    }

    private fun releaseBgmInternal() {
        val player = bgmPlayer
        bgmPlayer = null
        loadedBgmUrl = null
        if (player != null) {
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.release() }
        }
    }
}
