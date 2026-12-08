package com.nexus.music.desktop.audio

import javafx.beans.value.ChangeListener
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.util.Duration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.file.Path

/** Thin wrapper over one JavaFX MediaPlayer. Knows nothing about queues or libraries. */
class AudioEngine {

    data class Snapshot(
        val playing: Boolean = false,
        val positionMs: Long = 0,
        val durationMs: Long = 0,
        val error: String? = null,
    )

    private val _snapshot = MutableStateFlow(Snapshot())
    val snapshot: StateFlow<Snapshot> = _snapshot.asStateFlow()

    var onEndOfMedia: (() -> Unit)? = null

    @Volatile
    private var volume: Double = 0.8

    private var player: MediaPlayer? = null

    fun play(file: Path) {
        FxToolkit.run {
            disposeCurrent()
            runCatching {
                val mediaPlayer = MediaPlayer(Media(file.toUri().toString()))
                mediaPlayer.volume = volume

                val timeListener = ChangeListener<Duration> { _, _, _ -> publish(mediaPlayer) }
                mediaPlayer.currentTimeProperty().addListener(timeListener)
                mediaPlayer.setOnReady { publish(mediaPlayer) }
                mediaPlayer.setOnPlaying { publish(mediaPlayer) }
                mediaPlayer.setOnPaused { publish(mediaPlayer) }
                mediaPlayer.setOnStopped { publish(mediaPlayer) }
                mediaPlayer.setOnEndOfMedia { onEndOfMedia?.invoke() }
                mediaPlayer.setOnError {
                    _snapshot.value = _snapshot.value.copy(
                        playing = false,
                        error = mediaPlayer.error?.message ?: "Playback failed",
                    )
                }

                // Bands live on the player instance, so they are rebuilt per track.
                Equalizer.apply(
                    mediaPlayer,
                    com.nexus.music.desktop.NexusEnv.settings.eqGains,
                    com.nexus.music.desktop.NexusEnv.settings.eqEnabled,
                )

                player = mediaPlayer
                mediaPlayer.play()
                _snapshot.value = Snapshot(playing = true, error = null)
            }.onFailure { failure ->
                _snapshot.value = Snapshot(error = failure.message ?: "Could not open file")
            }
        }
    }

    fun pause() = FxToolkit.run { player?.pause() }

    fun resume() = FxToolkit.run { player?.play() }

    fun stop() = FxToolkit.run {
        disposeCurrent()
        _snapshot.value = Snapshot()
    }

    fun seekTo(positionMs: Long) = FxToolkit.run {
        player?.seek(Duration.millis(positionMs.toDouble()))
    }

    /** Re-applies bands to the track already playing, so sliders respond live. */
    fun applyEqualizer(gains: List<Double>, enabled: Boolean) = FxToolkit.run {
        player?.let { Equalizer.apply(it, gains, enabled) }
    }

    fun setVolume(value: Double) {
        volume = value.coerceIn(0.0, 1.0)
        FxToolkit.run { player?.volume = volume }
    }

    private fun disposeCurrent() {
        player?.let {
            runCatching { it.stop() }
            runCatching { it.dispose() }
        }
        player = null
    }

    private fun publish(mediaPlayer: MediaPlayer) {
        val total = mediaPlayer.totalDuration
        _snapshot.value = Snapshot(
            playing = mediaPlayer.status == MediaPlayer.Status.PLAYING,
            positionMs = mediaPlayer.currentTime?.toMillis()?.toLong() ?: 0L,
            durationMs = if (total == null || total.isUnknown || total.isIndefinite) {
                0L
            } else {
                total.toMillis().toLong()
            },
            error = null,
        )
    }
}
