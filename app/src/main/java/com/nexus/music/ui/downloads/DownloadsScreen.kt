package com.nexus.music.ui.downloads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.nexus.music.core.db.DownloadEntity
import com.nexus.music.core.model.DownloadState
import com.nexus.music.core.model.Song
import com.nexus.music.download.DownloadRepository
import com.nexus.music.library.LibraryRepository
import com.nexus.music.player.PlayerConnection
import com.nexus.music.ui.components.EmptyState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@UnstableApi
@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val repository: DownloadRepository,
    private val library: LibraryRepository,
    private val playerConnection: PlayerConnection,
) : ViewModel() {

    val downloads: StateFlow<List<DownloadEntity>> =
        repository.downloads.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val downloadedSongs: StateFlow<List<Song>> =
        library.downloadedSongs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun play(songId: String) {
        val songs = downloadedSongs.value
        val index = songs.indexOfFirst { it.id == songId }
        if (index >= 0) playerConnection.playAll(songs, index)
    }

    fun cancel(songId: String) = viewModelScope.launch {
        repository.cancel(songId.removePrefix("yt:"))
    }.let { }

    fun delete(songId: String) = viewModelScope.launch { repository.delete(songId) }.let { }
}

@UnstableApi
@Composable
fun DownloadsScreen(viewModel: DownloadsViewModel = hiltViewModel()) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxWidth()) {
        Text(
            "Downloads",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp),
        )

        if (downloads.isEmpty()) {
            EmptyState(
                "No downloads yet",
                "Tap the download icon on a search result. Audio and its thumbnail are saved for offline play.",
            )
            return@Column
        }

        LazyColumn {
            itemsIndexed(downloads) { _, download ->
                Column {
                    ListItem(
                        headlineContent = {
                            Text(download.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Text(
                                when (download.state) {
                                    DownloadState.QUEUED -> "Queued · ${download.artist}"
                                    DownloadState.RUNNING -> "${download.progress}% · ${download.artist}"
                                    DownloadState.COMPLETED -> "Saved · ${download.artist}"
                                    DownloadState.FAILED -> download.error ?: "Failed"
                                },
                                maxLines = 2,
                                color = if (download.state == DownloadState.FAILED) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        },
                        trailingContent = {
                            Row {
                                if (download.state == DownloadState.RUNNING ||
                                    download.state == DownloadState.QUEUED
                                ) {
                                    IconButton(onClick = { viewModel.cancel(download.songId) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Cancel")
                                    }
                                } else {
                                    IconButton(onClick = { viewModel.delete(download.songId) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete")
                                    }
                                }
                            }
                        },
                        modifier = Modifier.clickable(
                            enabled = download.state == DownloadState.COMPLETED,
                        ) { viewModel.play(download.songId) },
                    )
                    if (download.state == DownloadState.RUNNING) {
                        LinearProgressIndicator(
                            progress = { download.progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        )
                    }
                }
            }
        }
    }
}
