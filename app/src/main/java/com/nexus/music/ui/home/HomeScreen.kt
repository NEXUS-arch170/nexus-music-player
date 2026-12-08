package com.nexus.music.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.nexus.music.core.model.Song
import com.nexus.music.library.LibraryRepository
import com.nexus.music.player.PlayerConnection
import com.nexus.music.ui.components.EmptyState
import com.nexus.music.ui.components.SectionHeader
import com.nexus.music.ui.components.SongRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@UnstableApi
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val playerConnection: PlayerConnection,
) : ViewModel() {

    val recent: StateFlow<List<Song>> =
        library.recentlyPlayed.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val downloaded: StateFlow<List<Song>> =
        library.downloadedSongs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val localSongs: StateFlow<List<Song>> =
        library.localSongs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    fun rescan() {
        if (_scanning.value) return
        viewModelScope.launch {
            _scanning.value = true
            runCatching { library.rescanLocal() }
            _scanning.value = false
        }
    }

    fun play(songs: List<Song>, index: Int) = playerConnection.playAll(songs, index)

    fun shuffleAll() {
        val songs = localSongs.value + downloaded.value
        if (songs.isEmpty()) return
        playerConnection.playAll(songs.shuffled(), 0)
    }
}

@UnstableApi
@Composable
fun HomeScreen(
    permissionsSettled: Boolean,
    onOpenSearch: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val downloaded by viewModel.downloaded.collectAsStateWithLifecycle()
    val local by viewModel.localSongs.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()

    // Scan once the storage permission prompt has been answered.
    LaunchedEffect(permissionsSettled) {
        if (permissionsSettled) viewModel.rescan()
    }

    LazyColumn(Modifier.fillMaxWidth()) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 24.dp, bottom = 4.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Nexus", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        if (scanning) "Scanning your library…" else "${local.size} on this device",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = viewModel::rescan) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Rescan library")
                }
            }
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(onClick = viewModel::shuffleAll) { Text("Shuffle all") }
                Button(onClick = onOpenSearch) { Text("Search online") }
            }
        }

        if (recent.isNotEmpty()) {
            item { SectionHeader("Recently played") }
            itemsIndexed(recent) { index, song ->
                SongRow(song = song, onClick = { viewModel.play(recent, index) })
            }
        }

        if (downloaded.isNotEmpty()) {
            item { SectionHeader("Downloaded") }
            itemsIndexed(downloaded) { index, song ->
                SongRow(song = song, onClick = { viewModel.play(downloaded, index) })
            }
        }

        item { SectionHeader("On this device") }
        if (local.isEmpty()) {
            item {
                EmptyState(
                    title = "No local music found",
                    detail = if (permissionsSettled) {
                        "Nexus scanned your device and found no audio files. Grant media access in system settings, or search online."
                    } else {
                        "Grant access to your audio files to build your offline library."
                    },
                )
            }
        } else {
            itemsIndexed(local.take(50)) { index, song ->
                SongRow(song = song, onClick = { viewModel.play(local, index) })
            }
        }
    }
}
