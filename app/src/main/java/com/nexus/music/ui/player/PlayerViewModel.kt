package com.nexus.music.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.nexus.music.core.model.Song
import com.nexus.music.library.LibraryRepository
import com.nexus.music.player.PlaybackUiState
import com.nexus.music.player.PlayerConnection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Shared across the whole app: the mini player, the now-playing screen and the queue. */
@UnstableApi
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playerConnection: PlayerConnection,
    private val library: LibraryRepository,
) : ViewModel() {

    val state: StateFlow<PlaybackUiState> = playerConnection.state

    val isCurrentFavorite: StateFlow<Boolean> =
        combine(playerConnection.state, library.favorites) { playback, favorites ->
            val id = playback.nowPlaying?.mediaId ?: return@combine false
            favorites.any { it.id == id }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun togglePlayPause() = playerConnection.togglePlayPause()
    fun next() = playerConnection.next()
    fun previous() = playerConnection.previous()
    fun seekToFraction(fraction: Float) = playerConnection.seekToFraction(fraction)
    fun toggleShuffle() = playerConnection.toggleShuffle()
    fun cycleRepeat() = playerConnection.cycleRepeat()
    fun skipToQueueIndex(index: Int) = playerConnection.skipToQueueIndex(index)
    fun removeFromQueue(index: Int) = playerConnection.removeFromQueue(index)
    fun pause() = playerConnection.pause()

    fun toggleFavorite() {
        val nowPlaying = state.value.nowPlaying ?: return
        viewModelScope.launch {
            library.toggleFavorite(
                Song(
                    id = nowPlaying.mediaId,
                    title = nowPlaying.title,
                    artist = nowPlaying.artist,
                    artworkUri = nowPlaying.artworkUri,
                    playbackUri = nowPlaying.videoId?.let(Song::ytPlaceholderUri).orEmpty(),
                    source = nowPlaying.source,
                    hasVideo = nowPlaying.hasVideo,
                ),
            )
        }
    }
}
