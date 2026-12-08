package com.nexus.music.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.nexus.music.core.model.OnlineTrack
import com.nexus.music.core.model.SearchFilter
import com.nexus.music.download.DownloadRepository
import com.nexus.music.library.LibraryRepository
import com.nexus.music.player.PlayerConnection
import com.nexus.music.ui.components.Artwork
import com.nexus.music.ui.components.EmptyState
import com.nexus.music.ui.components.formatDuration
import com.nexus.music.online.MusicProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.SONGS,
    val results: List<OnlineTrack> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val searched: Boolean = false,
)

@UnstableApi
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val provider: MusicProvider,
    private val playerConnection: PlayerConnection,
    private val downloads: DownloadRepository,
    private val library: LibraryRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    fun onQueryChange(query: String) = _state.update { it.copy(query = query) }

    fun onFilterChange(filter: SearchFilter) {
        _state.update { it.copy(filter = filter) }
        if (_state.value.query.isNotBlank()) search()
    }

    fun search() {
        val current = _state.value
        if (current.query.isBlank() || current.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val outcome = runCatching { provider.search(current.query.trim(), current.filter) }
            _state.update { state ->
                outcome.fold(
                    onSuccess = { state.copy(loading = false, results = it, searched = true, error = null) },
                    onFailure = {
                        state.copy(
                            loading = false,
                            results = emptyList(),
                            searched = true,
                            error = it.message ?: "Search failed",
                        )
                    },
                )
            }
        }
    }

    fun play(index: Int) {
        val tracks = _state.value.results
        if (index !in tracks.indices) return
        val songs = tracks.map(OnlineTrack::toSong)
        viewModelScope.launch { library.remember(songs[index]) }
        playerConnection.playAll(songs, index)
    }

    fun queue(track: OnlineTrack) = playerConnection.addToQueue(track.toSong())

    fun download(track: OnlineTrack) {
        viewModelScope.launch { downloads.enqueue(track) }
    }
}

@UnstableApi
@Composable
fun SearchScreen(
    onPlayVideo: (String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxWidth()) {
        Text(
            "Search",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp),
        )

        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = { Text("Songs, artists, albums") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.search() }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchFilter.entries.forEach { filter ->
                FilterChip(
                    selected = state.filter == filter,
                    onClick = { viewModel.onFilterChange(filter) },
                    label = { Text(filter.label) },
                )
            }
        }

        when {
            state.loading -> Row(
                Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalArrangement = Arrangement.Center,
            ) { CircularProgressIndicator() }

            state.error != null -> EmptyState("Search failed", state.error!!)

            state.results.isEmpty() && state.searched -> EmptyState(
                "No results",
                "Nothing came back for that. Try different words.",
            )

            state.results.isEmpty() -> EmptyState(
                "Search online",
                "Results stream straight away. The download button saves the audio and its thumbnail for offline play.",
            )

            else -> LazyColumn {
                itemsIndexed(state.results) { index, track ->
                    TrackRow(
                        track = track,
                        onPlay = { viewModel.play(index) },
                        onQueue = { viewModel.queue(track) },
                        onDownload = { viewModel.download(track) },
                        onWatch = { onPlayVideo(track.videoId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackRow(
    track: OnlineTrack,
    onPlay: () -> Unit,
    onQueue: () -> Unit,
    onDownload: () -> Unit,
    onWatch: () -> Unit,
) {
    androidx.compose.material3.ListItem(
        headlineContent = {
            Text(track.title, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        },
        supportingContent = {
            Text(
                "${track.artist}  ·  ${formatDuration(track.durationMs)}",
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        },
        leadingContent = { Artwork(track.thumbnailUrl) },
        trailingContent = {
            Row {
                IconButton(onClick = onWatch) {
                    Icon(Icons.Filled.Videocam, contentDescription = "Watch video")
                }
                IconButton(onClick = onQueue) {
                    Icon(Icons.Filled.PlaylistAdd, contentDescription = "Add to queue")
                }
                IconButton(onClick = onDownload) {
                    Icon(Icons.Filled.Download, contentDescription = "Download")
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
    )
}
