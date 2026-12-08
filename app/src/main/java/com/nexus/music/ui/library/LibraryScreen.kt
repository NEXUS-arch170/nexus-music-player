package com.nexus.music.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.nexus.music.core.model.Playlist
import com.nexus.music.core.model.Song
import com.nexus.music.library.LibraryRepository
import com.nexus.music.player.PlayerConnection
import com.nexus.music.ui.components.EmptyState
import com.nexus.music.ui.components.SongRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@UnstableApi
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val playerConnection: PlayerConnection,
) : ViewModel() {

    private val selectedPlaylistId = MutableStateFlow<Long?>(null)
    val openPlaylist: StateFlow<Long?> = selectedPlaylistId

    val songs: StateFlow<List<Song>> =
        library.offlineSongs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favorites: StateFlow<List<Song>> =
        library.favorites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<Playlist>> =
        library.playlists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlistSongs: StateFlow<List<Song>> = selectedPlaylistId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else library.playlistSongs(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun openPlaylist(id: Long?) { selectedPlaylistId.value = id }

    fun play(songs: List<Song>, index: Int) = playerConnection.playAll(songs, index)

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { library.createPlaylist(name.trim()) }
    }

    fun deletePlaylist(id: Long) = viewModelScope.launch {
        library.deletePlaylist(id)
        if (selectedPlaylistId.value == id) selectedPlaylistId.value = null
    }.let { }

    fun removeFromPlaylist(playlistId: Long, songId: String) =
        viewModelScope.launch { library.removeFromPlaylist(playlistId, songId) }.let { }
}

@UnstableApi
@Composable
fun LibraryScreen(viewModel: LibraryViewModel = hiltViewModel()) {
    val tabs = listOf("Songs", "Favourites", "Playlists")
    var selectedTab by remember { mutableStateOf(0) }
    val openPlaylistId by viewModel.openPlaylist.collectAsStateWithLifecycle()

    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistSongs by viewModel.playlistSongs.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    if (openPlaylistId != null) {
        val playlist = playlists.firstOrNull { it.id == openPlaylistId }
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { viewModel.openPlaylist(null) }) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    playlist?.name ?: "Playlist",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { viewModel.play(playlistSongs, 0) },
                    enabled = playlistSongs.isNotEmpty(),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play playlist")
                }
            }
            if (playlistSongs.isEmpty()) {
                EmptyState("Nothing here yet", "Add tracks from your library or from search.")
            } else {
                LazyColumn {
                    itemsIndexed(playlistSongs) { index, song ->
                        SongRow(
                            song = song,
                            onClick = { viewModel.play(playlistSongs, index) },
                            trailing = {
                                IconButton(onClick = {
                                    openPlaylistId?.let { viewModel.removeFromPlaylist(it, song.id) }
                                }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove")
                                }
                            },
                        )
                    }
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            "Library",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp),
        )
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, label ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(label) },
                )
            }
        }

        when (selectedTab) {
            0 -> SongList(songs, "No offline tracks", "Scan your device from Home, or download something.") { i ->
                viewModel.play(songs, i)
            }
            1 -> SongList(favorites, "No favourites yet", "Tap the heart on the now-playing screen.") { i ->
                viewModel.play(favorites, i)
            }
            else -> Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${playlists.size} playlists", style = MaterialTheme.typography.bodyMedium)
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "New playlist")
                    }
                }
                if (playlists.isEmpty()) {
                    EmptyState("No playlists", "Create one with the + button.")
                } else {
                    LazyColumn {
                        itemsIndexed(playlists) { _, playlist ->
                            ListItem(
                                headlineContent = { Text(playlist.name) },
                                supportingContent = { Text("${playlist.trackCount} tracks") },
                                trailingContent = {
                                    IconButton(onClick = { viewModel.deletePlaylist(playlist.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete playlist")
                                    }
                                },
                                modifier = Modifier.clickable { viewModel.openPlaylist(playlist.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.createPlaylist(newPlaylistName)
                    newPlaylistName = ""
                    showCreateDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SongList(
    songs: List<Song>,
    emptyTitle: String,
    emptyDetail: String,
    onPlay: (Int) -> Unit,
) {
    if (songs.isEmpty()) {
        EmptyState(emptyTitle, emptyDetail)
        return
    }
    LazyColumn {
        itemsIndexed(songs) { index, song ->
            SongRow(song = song, onClick = { onPlay(index) })
        }
    }
}
