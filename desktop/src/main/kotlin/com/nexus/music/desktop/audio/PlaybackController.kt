package com.nexus.music.desktop.audio

import com.nexus.music.core.model.Song
import com.nexus.music.desktop.isDesktopPlayable
import com.nexus.music.desktop.media.StreamCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class RepeatMode { OFF, ALL, ONE }

/** Owns the queue and turns a [Song] into something the engine can actually open. */
class PlaybackController(
    private val engine: AudioEngine,
    private val cache: StreamCache,
    private val scope: CoroutineScope,
) {
    data class State(
        val queue: List<Song> = emptyList(),
        val index: Int = 0,
        val current: Song? = null,
        val playing: Boolean = false,
        val positionMs: Long = 0,
        val durationMs: Long = 0,
        val preparing: Boolean = false,
        val fetchPercent: Int = 0,
        val fetchTotalBytes: Long = 0,
        val error: String? = null,
        val shuffle: Boolean = false,
        val repeat: RepeatMode = RepeatMode.OFF,
        val volume: Double = 0.8,
    ) {
        val progress: Float
            get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var prepareJob: Job? = null

    /** Called whenever a track actually starts, so the library can record it. */
    var onTrackStarted: ((Song) -> Unit)? = null

    init {
        engine.onEndOfMedia = { onCompleted() }
        scope.launch {
            engine.snapshot.collect { snapshot ->
                _state.value = _state.value.copy(
                    playing = snapshot.playing,
                    // While fetching, keep the last known duration rather than flashing zero.
                    positionMs = snapshot.positionMs,
                    durationMs = if (snapshot.durationMs > 0) snapshot.durationMs else _state.value.durationMs,
                    error = snapshot.error ?: _state.value.error,
                )
            }
        }
    }

    fun playAll(songs: List<Song>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        _state.value = _state.value.copy(queue = songs, error = null)
        startAt(startIndex.coerceIn(songs.indices))
    }

    fun playNow(song: Song) = playAll(listOf(song))

    fun enqueue(song: Song) {
        _state.value = _state.value.copy(queue = _state.value.queue + song)
    }

    fun removeFromQueue(index: Int) {
        val queue = _state.value.queue
        if (index !in queue.indices || index == _state.value.index) return
        val updated = queue.toMutableList().also { it.removeAt(index) }
        val newIndex = if (index < _state.value.index) _state.value.index - 1 else _state.value.index
        _state.value = _state.value.copy(queue = updated, index = newIndex)
    }

    fun togglePlayPause() {
        val state = _state.value
        when {
            state.current == null -> state.queue.firstOrNull()?.let { startAt(0) }
            state.playing -> engine.pause()
            else -> engine.resume()
        }
    }

    fun next() {
        val state = _state.value
        if (state.queue.isEmpty()) return
        val nextIndex = when {
            state.shuffle -> state.queue.indices.random()
            state.index + 1 < state.queue.size -> state.index + 1
            state.repeat == RepeatMode.ALL -> 0
            else -> return
        }
        startAt(nextIndex)
    }

    fun previous() {
        val state = _state.value
        // Restart the track first, as every other player does.
        if (state.positionMs > 3_000) {
            engine.seekTo(0)
            return
        }
        if (state.index - 1 >= 0) startAt(state.index - 1)
    }

    /** Jump straight to a queue position, used by the full-screen queue. */
    fun skipTo(index: Int) = startAt(index)

    fun seekTo(positionMs: Long) = engine.seekTo(positionMs)

    fun seekToFraction(fraction: Float) {
        val duration = _state.value.durationMs
        if (duration > 0) engine.seekTo((duration * fraction).toLong())
    }

    fun toggleShuffle() {
        _state.value = _state.value.copy(shuffle = !_state.value.shuffle)
    }

    fun cycleRepeat() {
        _state.value = _state.value.copy(
            repeat = when (_state.value.repeat) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            },
        )
    }

    fun setVolume(value: Double) {
        engine.setVolume(value)
        _state.value = _state.value.copy(volume = value)
    }

    private fun onCompleted() {
        if (_state.value.repeat == RepeatMode.ONE) {
            startAt(_state.value.index)
        } else {
            next()
        }
    }

    private fun startAt(index: Int) {
        val song = _state.value.queue.getOrNull(index) ?: return

        if (!song.isDesktopPlayable()) {
            _state.value = _state.value.copy(
                index = index,
                current = song,
                preparing = false,
                error = "${song.title}: this build plays MP3, M4A/AAC, WAV and AIFF only.",
            )
            return
        }

        prepareJob?.cancel()
        _state.value = _state.value.copy(
            index = index,
            current = song,
            preparing = true,
            fetchPercent = 0,
            fetchTotalBytes = 0,
            positionMs = 0,
            durationMs = song.durationMs,
            error = null,
        )

        prepareJob = scope.launch {
            runCatching {
                cache.playableFile(song) { percent, total ->
                    _state.value = _state.value.copy(
                        fetchPercent = percent,
                        fetchTotalBytes = total,
                    )
                }
            }.onSuccess { file ->
                _state.value = _state.value.copy(preparing = false)
                engine.play(file)
                onTrackStarted?.invoke(song)
            }.onFailure { failure ->
                _state.value = _state.value.copy(
                    preparing = false,
                    error = failure.message ?: "Could not play ${song.title}",
                )
            }
        }
    }
}
