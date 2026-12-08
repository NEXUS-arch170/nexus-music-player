package com.nexus.music.ui.player

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.nexus.music.core.model.ResolvedStream
import com.nexus.music.online.MusicProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface VideoState {
    data object Loading : VideoState
    data class Ready(val stream: ResolvedStream) : VideoState
    data class Failed(val message: String) : VideoState
}

/**
 * Video plays on its own ExoPlayer rather than the service's: watching is a foreground
 * activity, and keeping it separate means it cannot fight the audio queue.
 *
 * The stream is resolved before the player is built, unlike audio. ExoPlayer chooses its
 * media source from the URI and MIME type up front, and YouTube now serves video as an
 * HLS manifest, which a lazily-resolved placeholder URI would mis-detect as progressive.
 */
@UnstableApi
@HiltViewModel
class VideoViewModel @Inject constructor(
    val dataSourceFactory: DataSource.Factory,
    private val provider: MusicProvider,
) : ViewModel() {

    private val _state = MutableStateFlow<VideoState>(VideoState.Loading)
    val state: StateFlow<VideoState> = _state.asStateFlow()

    fun load(videoId: String) {
        if (_state.value != VideoState.Loading) return
        viewModelScope.launch {
            _state.value = runCatching { provider.resolveVideo(videoId) }.fold(
                onSuccess = { VideoState.Ready(it) },
                onFailure = { VideoState.Failed(it.message ?: "Could not resolve this video") },
            )
        }
    }
}

@UnstableApi
@Composable
fun VideoScreen(
    videoId: String,
    onBack: () -> Unit,
    viewModel: VideoViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(videoId) { viewModel.load(videoId) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when (val current = state) {
            is VideoState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

            is VideoState.Failed -> Text(
                current.message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            )

            is VideoState.Ready -> VideoSurface(
                stream = current.stream,
                dataSourceFactory = viewModel.dataSourceFactory,
            )
        }

        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
    }
}

@UnstableApi
@Composable
private fun VideoSurface(stream: ResolvedStream, dataSourceFactory: DataSource.Factory) {
    val context = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }

    val player = remember(stream.url) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onPlayerError(e: PlaybackException) {
                        error = e.message ?: "Playback failed"
                    }
                })
                val item = MediaItem.Builder()
                    .setUri(stream.url)
                    .apply { stream.mimeType?.let { setMimeType(it) } }
                    .build()
                setMediaItem(item)
                prepare()
                playWhenReady = true
            }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            )
        }
    }
}
