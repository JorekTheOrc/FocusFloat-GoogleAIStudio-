package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.PowerManager
import com.example.data.model.SoundSourceType
import com.example.data.repository.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SoundAlertManager(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaPlayer: MediaPlayer? = null
    private var alertJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    fun startCrescendo(
        settings: AppSettings,
        crescendoDurationMs: Long = 18_000L,
        autoTimeoutMs: Long = 45_000L,
        manualDismiss: Boolean = false,
    ) {
        stop()

        val uri = resolveAlertUri(settings) ?: return

        val player = createPlayer(uri) ?: resolveFallbackUri()?.let { createPlayer(it) } ?: return
        mediaPlayer = player
        _isPlaying.value = true

        alertJob = scope.launch {
            try {
                player.setVolume(0.02f, 0.02f)
                player.start()

                val stepMs = 100L
                val totalSteps = (crescendoDurationMs / stepMs).coerceAtLeast(1L)
                var elapsedMs = 0L

                while (isActive && (manualDismiss || elapsedMs < autoTimeoutMs)) {
                    val progress = (elapsedMs.toFloat() / (totalSteps * stepMs)).coerceIn(0f, 1f)
                    // Smooth ease-in curve so volume rises gently at first and reaches full volume cleanly
                    val volume = (0.02f + 0.98f * (progress * progress)).coerceIn(0.02f, 1f)
                    runCatching { player.setVolume(volume, volume) }
                    if (manualDismiss && progress >= 1f) {
                        delay(500L)
                    } else {
                        delay(stepMs)
                        elapsedMs += stepMs
                    }
                }
            } finally {
                stopInternal()
            }
        }
    }

    fun stop() {
        alertJob?.cancel()
        alertJob = null
        stopInternal()
    }

    private fun stopInternal() {
        val player = mediaPlayer
        mediaPlayer = null
        if (player != null) {
            runCatching {
                if (player.isPlaying) {
                    player.stop()
                }
            }
            runCatching { player.release() }
        }
        _isPlaying.value = false
    }

    private fun createPlayer(uri: Uri): MediaPlayer? {
        return runCatching {
            MediaPlayer().apply {
                setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
            }
        }.getOrNull()
    }

    private fun resolveAlertUri(settings: AppSettings): Uri? {
        return when (settings.soundSourceType) {
            SoundSourceType.CUSTOM_URI -> {
                settings.customSoundUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    ?: resolveFallbackUri()
            }
            SoundSourceType.SYSTEM_NOTIFICATION -> {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: resolveFallbackUri()
            }
            SoundSourceType.SYSTEM_ALARM -> {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            }
        }
    }

    private fun resolveFallbackUri(): Uri? {
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
    }
}
