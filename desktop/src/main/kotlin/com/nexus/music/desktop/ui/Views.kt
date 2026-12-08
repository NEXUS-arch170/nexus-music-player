package com.nexus.music.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexus.music.core.model.SearchFilter
import com.nexus.music.core.model.Song
import com.nexus.music.core.model.SourceType
import com.nexus.music.desktop.AppModel
import com.nexus.music.desktop.AudioQuality
import com.nexus.music.desktop.audio.Equalizer
import com.nexus.music.desktop.DownloadStatus
import com.nexus.music.desktop.NexusEnv
import javax.swing.JFileChooser

// ---- small shared pieces ---------------------------------------------------------------

@Composable
private fun MiniIcon(
    icon: ImageVector,
    description: String,
    tint: Color = TextMid,
    size: Dp = 18.dp,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (hovered) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .hoverable(interaction)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (hovered) TextHigh else tint,
            modifier = Modifier.size(size),
        )
    }
}

@Composable
private fun PageHeader(
    title: String,
    subtitle: String,
    actions: @Composable (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, end = 28.dp, top = 30.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.displaySmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        actions?.let {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { it() }
        }
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .padding(start = 28.dp, top = 18.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Hairline, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                Modifier
                    .clip(CircleShape)
                    .then(if (active) Modifier.background(AccentBrush) else Modifier)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) Color(0xFF04222A) else TextMid,
                )
            }
        }
    }
}

@Composable
private fun TextEntry(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit = {},
    leadingIcon: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Row(
        modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, if (hovered) HairlineBright else Hairline, CircleShape)
            .hoverable(interaction)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = TextLow,
                modifier = Modifier.size(18.dp),
            )
        }
        Box(
            Modifier
                .weight(1f)
                .padding(start = if (leadingIcon) 12.dp else 0.dp),
        ) {
            if (value.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = TextLow)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextHigh),
                cursorBrush = SolidColor(Cyan),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 8.dp)
            .glass(corner = 16.dp)
            .padding(20.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun FavouriteIcon(isFavorite: Boolean, onClick: () -> Unit) {
    MiniIcon(
        icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
        description = "Favourite",
        tint = if (isFavorite) Coral else TextMid,
        onClick = onClick,
    )
}

// ---- Home -------------------------------------------------------------------------------

@Composable
fun HomeView(model: AppModel, onNavigate: (Screen) -> Unit) {
    val library by model.library.collectAsState()
    val scanning by model.scanning.collectAsState()
    val playback by model.player.state.collectAsState()

    val local = library.songs.filter { it.source == SourceType.LOCAL }
    val downloaded = library.songs.filter { it.source == SourceType.DOWNLOADED }
    val recent = model.recentSongs()
    val everything = local + downloaded

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            PageHeader(
                title = "Your library",
                subtitle = when {
                    scanning -> "Scanning your folders…"
                    everything.isEmpty() -> "Nothing here yet — add a folder or search online"
                    else -> "${local.size} local  ·  ${downloaded.size} downloaded"
                },
            ) {
                GradientButton(
                    "Shuffle all",
                    onClick = {
                        if (everything.isNotEmpty()) model.player.playAll(everything.shuffled(), 0)
                    },
                    enabled = everything.isNotEmpty(),
                )
                GhostButton("Search online", onClick = { onNavigate(Screen.SEARCH) })
            }
        }

        if (recent.isNotEmpty()) {
            item { SectionLabel("Recently played") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp)) {
                    itemsIndexed(recent) { index, song ->
                        MediaCard(
                            title = song.title,
                            subtitle = song.artist,
                            artwork = song.artworkUri,
                            onPlay = { model.player.playAll(recent, index) },
                        )
                    }
                }
            }
        }

        if (downloaded.isNotEmpty()) {
            item { SectionLabel("Downloaded") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp)) {
                    itemsIndexed(downloaded) { index, song ->
                        MediaCard(
                            title = song.title,
                            subtitle = song.artist,
                            artwork = song.artworkUri,
                            onPlay = { model.player.playAll(downloaded, index) },
                        )
                    }
                }
            }
        }

        item { SectionLabel("On this computer") }
        if (local.isEmpty()) {
            item {
                EmptyState(
                    "No local music found",
                    "Add a folder in Settings, then rescan. Nexus reads tags and embedded cover art.",
                )
            }
        } else {
            itemsIndexed(local.take(120)) { index, song ->
                TrackRow(
                    song = song,
                    onPlay = { model.player.playAll(local, index) },
                    nowPlaying = playback.current?.id == song.id,
                    isFavorite = library.favorites.contains(song.id),
                    actions = {
                        FavouriteIcon(library.favorites.contains(song.id)) {
                            model.toggleFavorite(song)
                        }
                    },
                )
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

// ---- Library ----------------------------------------------------------------------------

@Composable
fun LibraryView(model: AppModel) {
    val library by model.library.collectAsState()
    val playback by model.player.state.collectAsState()
    var tab by remember { mutableStateOf(0) }
    var openPlaylist by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf<Triple<String, String, List<Song>>?>(null) }

    val offline = library.songs.filter { it.source != SourceType.ONLINE }
    val playlistId = openPlaylist

    if (playlistId != null) {
        val playlist = library.playlists.firstOrNull { it.id == playlistId }
        val tracks = model.playlistSongs(playlistId)
        Column(Modifier.fillMaxSize()) {
            PageHeader(
                title = playlist?.name ?: "Playlist",
                subtitle = "${tracks.size} tracks",
            ) {
                GradientButton(
                    "Play",
                    onClick = { model.player.playAll(tracks, 0) },
                    enabled = tracks.isNotEmpty(),
                )
                GhostButton("Back", onClick = { openPlaylist = null })
            }
            if (tracks.isEmpty()) {
                EmptyState("Empty playlist", "Add tracks from your library or from search.")
            } else {
                LazyColumn(Modifier.padding(top = 12.dp)) {
                    itemsIndexed(tracks) { index, song ->
                        TrackRow(
                            song = song,
                            onPlay = { model.player.playAll(tracks, index) },
                            nowPlaying = playback.current?.id == song.id,
                            actions = {
                                MiniIcon(Icons.Filled.Delete, "Remove") {
                                    model.removeFromPlaylist(playlistId, song.id)
                                }
                            },
                        )
                    }
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader("Library", "Everything available offline")
        Segmented(listOf("Songs", "Albums", "Artists", "Favourites", "Playlists"), tab) {
            tab = it
            detail = null
        }
        Spacer(Modifier.height(14.dp))

        val openDetail = detail
        if (openDetail != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(openDetail.first, style = MaterialTheme.typography.headlineMedium)
                    Text(openDetail.second, style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradientButton("Play", onClick = { model.player.playAll(openDetail.third, 0) })
                    GhostButton("Back", onClick = { detail = null })
                }
            }
            Spacer(Modifier.height(8.dp))
            TrackList(model, openDetail.third, playback.current?.id, library.favorites)
            return@Column
        }

        when (tab) {
            0 -> TrackList(model, offline, playback.current?.id, library.favorites)
            1 -> {
                val albums = model.albums()
                if (albums.isEmpty()) {
                    EmptyState("No albums", "Tracks need an album tag to group here.")
                } else {
                    CoverGrid(
                        count = albums.size,
                        titleAt = { albums[it].name },
                        subtitleAt = { "${albums[it].artist}  ·  ${albums[it].songs.size} tracks" },
                        artworkAt = { albums[it].artwork },
                    ) { index ->
                        val album = albums[index]
                        detail = Triple(album.name, album.artist, album.songs)
                    }
                }
            }
            2 -> {
                val artists = model.artists()
                if (artists.isEmpty()) {
                    EmptyState("No artists", "Scan a folder to populate your library.")
                } else {
                    CoverGrid(
                        count = artists.size,
                        titleAt = { artists[it].name },
                        subtitleAt = { "${artists[it].songs.size} tracks" },
                        artworkAt = { artists[it].artwork },
                        circular = true,
                    ) { index ->
                        val artist = artists[index]
                        detail = Triple(artist.name, "${artist.songs.size} tracks", artist.songs)
                    }
                }
            }
            3 -> TrackList(model, model.favoriteSongs(), playback.current?.id, library.favorites)
            else -> PlaylistList(
                model = model,
                onOpen = { openPlaylist = it },
                onCreate = { showCreate = true },
            )
        }
    }

    if (showCreate) {
        AlertDialog(
            containerColor = PanelHigh,
            onDismissRequest = { showCreate = false },
            title = { Text("New playlist") },
            text = {
                TextEntry(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = "Name",
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) model.createPlaylist(newName)
                    newName = ""
                    showCreate = false
                }) { Text("Create", color = Cyan) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Cancel", color = TextMid) }
            },
        )
    }
}

/** Shared card grid for albums and artists; artists get circular art. */
@Composable
private fun CoverGrid(
    count: Int,
    titleAt: (Int) -> String,
    subtitleAt: (Int) -> String,
    artworkAt: (Int) -> String?,
    circular: Boolean = false,
    onOpen: (Int) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 168.dp),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
    ) {
        items(count) { index ->
            val interaction = remember { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            Column(
                Modifier
                    .padding(6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (hovered) Color.White.copy(alpha = 0.05f) else Color.Transparent)
                    .hoverable(interaction)
                    .clickable { onOpen(index) }
                    .padding(10.dp),
                horizontalAlignment = if (circular) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                Artwork(
                    artworkAt(index),
                    size = 138.dp,
                    corner = if (circular) 69.dp else 12.dp,
                    elevation = if (hovered) 10.dp else 2.dp,
                )
                Text(
                    titleAt(index),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 10.dp),
                )
                Text(
                    subtitleAt(index),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PlaylistList(model: AppModel, onOpen: (String) -> Unit, onCreate: () -> Unit) {
    val library by model.library.collectAsState()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${library.playlists.size} playlists", style = MaterialTheme.typography.bodySmall)
            GhostButton("New playlist", onClick = onCreate)
        }

        if (library.playlists.isEmpty()) {
            EmptyState("No playlists yet", "Create one, then add tracks to it.")
            return@Column
        }

        LazyColumn {
            items(library.playlists) { playlist ->
                val interaction = remember { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 3.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (hovered) Color.White.copy(alpha = 0.045f) else Color.Transparent,
                        )
                        .hoverable(interaction)
                        .clickable { onOpen(playlist.id) }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(WarmBrush),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.PlaylistAdd,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(Modifier.padding(start = 14.dp)) {
                            Text(playlist.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${playlist.songIds.size} tracks",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    MiniIcon(Icons.Filled.Delete, "Delete playlist") {
                        model.deletePlaylist(playlist.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackList(
    model: AppModel,
    tracks: List<Song>,
    currentId: String?,
    favorites: Set<String>,
) {
    if (tracks.isEmpty()) {
        EmptyState("Nothing here", "Scan a folder in Settings, or download something from search.")
        return
    }
    LazyColumn {
        itemsIndexed(tracks) { index, song ->
            TrackRow(
                song = song,
                onPlay = { model.player.playAll(tracks, index) },
                nowPlaying = currentId == song.id,
                isFavorite = favorites.contains(song.id),
                actions = {
                    FavouriteIcon(favorites.contains(song.id)) { model.toggleFavorite(song) }
                },
            )
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ---- Search -----------------------------------------------------------------------------

@Composable
fun SearchView(model: AppModel) {
    val search by model.search.collectAsState()

    Column(Modifier.fillMaxSize()) {
        PageHeader("Search", "Streams from YouTube; downloads keep the audio and artwork")

        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 28.dp, end = 28.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextEntry(
                value = search.query,
                onValueChange = model::onQueryChange,
                placeholder = "Songs, artists, albums",
                onSubmit = model::runSearch,
                leadingIcon = true,
                modifier = Modifier.weight(1f),
            )
            GradientButton("Search", onClick = model::runSearch)
        }

        Row(
            Modifier.padding(start = 28.dp, top = 16.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchFilter.entries.forEach { filter ->
                val active = search.filter == filter
                Box(
                    Modifier
                        .clip(CircleShape)
                        .then(if (active) Modifier.background(AccentBrush) else Modifier)
                        .border(1.dp, if (active) Color.Transparent else Hairline, CircleShape)
                        .clickable { model.onFilterChange(filter) }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                ) {
                    Text(
                        filter.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) Color(0xFF04222A) else TextMid,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }

        when {
            search.loading -> Box(
                Modifier
                    .fillMaxWidth()
                    .padding(60.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator(color = Cyan, strokeWidth = 2.dp) }

            search.error != null -> EmptyState("Search failed", search.error!!)

            search.results.isEmpty() && search.searched ->
                EmptyState("No results", "Nothing came back for that.")

            search.results.isEmpty() -> EmptyState(
                "Search the catalogue",
                "Results fetch to disk before playing, so replays are instant.",
            )

            else -> LazyColumn(Modifier.padding(top = 10.dp)) {
                itemsIndexed(search.results) { index, track ->
                    val interaction = remember { MutableInteractionSource() }
                    val hovered by interaction.collectIsHoveredAsState()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (hovered) Color.White.copy(alpha = 0.045f) else Color.Transparent,
                            )
                            .hoverable(interaction)
                            .clickable { model.playOnline(index) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Artwork(track.thumbnailUrl, 46.dp, 9.dp)
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp),
                        ) {
                            Text(
                                track.title,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        MiniIcon(Icons.Filled.Videocam, "Watch video") {
                            model.watchVideo(track.videoId, track.title)
                        }
                        MiniIcon(Icons.Filled.PlaylistAdd, "Add to queue") {
                            model.player.enqueue(track.toSong())
                        }
                        MiniIcon(Icons.Filled.Download, "Download", tint = Cyan) {
                            model.download(track)
                        }
                        Text(
                            formatDuration(track.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextLow,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

// ---- Downloads --------------------------------------------------------------------------

@Composable
fun DownloadsView(model: AppModel) {
    val downloads by model.downloads.collectAsState()
    val library by model.library.collectAsState()
    val saved = library.songs.filter { it.source == SourceType.DOWNLOADED }

    Column(Modifier.fillMaxSize()) {
        PageHeader("Downloads", "${saved.size} saved for offline play")

        if (downloads.isEmpty() && saved.isEmpty()) {
            EmptyState("Nothing downloaded yet", "Use the download button on a search result.")
            return@Column
        }

        LazyColumn(Modifier.padding(top = 10.dp)) {
            if (downloads.isNotEmpty()) {
                item { SectionLabel("This session") }
                items(downloads) { download ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 9.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    download.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    when (download.status) {
                                        DownloadStatus.RUNNING ->
                                            "${download.percent}%  ·  ${download.artist}"
                                        DownloadStatus.DONE -> "Saved  ·  ${download.artist}"
                                        DownloadStatus.FAILED -> download.error ?: "Failed"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when (download.status) {
                                        DownloadStatus.FAILED -> Coral
                                        DownloadStatus.DONE -> Cyan
                                        else -> TextMid
                                    },
                                )
                            }
                            MiniIcon(Icons.Filled.Close, "Dismiss") {
                                model.clearDownload(download.videoId)
                            }
                        }
                        if (download.status == DownloadStatus.RUNNING) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.07f)),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(
                                            (download.percent / 100f).coerceIn(0.001f, 1f),
                                        )
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(AccentBrush),
                                )
                            }
                        }
                    }
                }
            }

            if (saved.isNotEmpty()) {
                item { SectionLabel("Saved offline") }
                itemsIndexed(saved) { index, song ->
                    TrackRow(
                        song = song,
                        onPlay = { model.player.playAll(saved, index) },
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---- Settings ---------------------------------------------------------------------------

@Composable
fun SettingsView(model: AppModel) {
    val scanning by model.scanning.collectAsState()
    @Suppress("UNUSED_VARIABLE")
    val revision by model.settingsRevision.collectAsState()
    var folders by remember { mutableStateOf(NexusEnv.settings.musicFolders) }
    var cookie by remember { mutableStateOf(NexusEnv.settings.youtubeCookie.orEmpty()) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        PageHeader("Settings", "Folders, account and storage")

        SettingsCard("Music folders") {
            if (folders.isEmpty()) {
                Text("No folders yet.", style = MaterialTheme.typography.bodySmall)
            }
            folders.forEach { folder ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        folder,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextHigh,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    MiniIcon(Icons.Filled.Close, "Remove folder") {
                        folders = folders - folder
                        model.setMusicFolders(folders)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientButton("Add folder", onClick = {
                    pickFolder()?.let { chosen ->
                        if (chosen !in folders) {
                            folders = folders + chosen
                            model.setMusicFolders(folders)
                        }
                    }
                })
                GhostButton(
                    if (scanning) "Scanning…" else "Rescan",
                    onClick = model::rescan,
                    enabled = !scanning,
                )
            }
        }

        SettingsCard("YouTube account") {
            Text(
                "Search and playback work signed out. Paste a Cookie header to reach your own " +
                    "playlists and likes. Stored in plain text under your profile, on this " +
                    "machine only.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(12.dp))
            TextEntry(
                value = cookie,
                onValueChange = { cookie = it },
                placeholder = "Cookie header",
                onSubmit = { model.setCookie(cookie) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientButton("Save cookie", onClick = { model.setCookie(cookie) })
                GhostButton("Clear", onClick = {
                    cookie = ""
                    model.setCookie("")
                })
            }
        }

        SettingsCard("Equaliser") {
            val gains by model.eqGains.collectAsState()
            val eqOn by model.eqEnabled.collectAsState()

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (eqOn) "Active" else "Bypassed",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (eqOn) Cyan else TextMid,
                )
                GhostButton(
                    text = if (eqOn) "Turn off" else "Turn on",
                    onClick = { model.setEqEnabled(!eqOn) },
                )
            }
            Spacer(Modifier.height(16.dp))

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Equalizer.FREQUENCIES.forEachIndexed { index, frequency ->
                    EqBandSlider(
                        label = Equalizer.label(frequency),
                        gain = gains.getOrElse(index) { 0.0 },
                        minGain = Equalizer.MIN_GAIN,
                        maxGain = Equalizer.MAX_GAIN,
                        onChange = { model.setEqBand(index, it) },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Equalizer.presets.forEach { preset ->
                    val active = Equalizer.matchPreset(gains)?.name == preset.name
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .then(if (active) Modifier.background(AccentBrush) else Modifier)
                            .border(1.dp, if (active) Color.Transparent else Hairline, CircleShape)
                            .clickable { model.applyEqPreset(preset) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            preset.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) Color(0xFF04222A) else TextMid,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }

        SettingsCard("Cover art") {
            Text(
                "Tracks with no embedded artwork can be matched against the free iTunes " +
                    "catalogue. One request per track, so it is capped at 50 at a time.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(12.dp))
            GradientButton("Find missing cover art", onClick = model::findMissingArtwork)
        }

        SettingsCard("Audio quality") {
            Text(
                "The whole file must arrive before playback starts, so bitrate decides how " +
                    "long you wait. A three minute track is about 3 MB at 128 kbps and " +
                    "1.1 MB at 48 kbps.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioQuality.entries.forEach { quality ->
                    val active = NexusEnv.settings.quality == quality
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .then(if (active) Modifier.background(AccentBrush) else Modifier)
                            .border(1.dp, if (active) Color.Transparent else Hairline, CircleShape)
                            .clickable { model.setAudioQuality(quality) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            quality.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) Color(0xFF04222A) else TextMid,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
            if (NexusEnv.settings.measuredKbps > 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Measured speed: ${NexusEnv.settings.measuredKbps} kbit/s",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextLow,
                )
            }
        }

        SettingsCard("Storage") {
            listOf(
                "Library" to NexusEnv.libraryFile.toString(),
                "Downloads" to NexusEnv.downloadsDir.toString(),
                "Cache" to NexusEnv.cacheDir.toString(),
            ).forEach { (label, path) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.width(86.dp),
                    )
                    Text(path, style = MaterialTheme.typography.bodySmall, color = TextHigh)
                }
            }
        }

        SettingsCard("Playback") {
            Text(
                "This build decodes MP3, AAC/M4A, WAV and AIFF. FLAC, Ogg and WMA files are " +
                    "listed but greyed out rather than hidden, so you can see what is there.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(Modifier.height(30.dp))
    }
}

/** Swing's chooser is the pragmatic option: Compose Desktop has no native folder picker. */
private fun pickFolder(): String? {
    val chooser = JFileChooser().apply {
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        dialogTitle = "Choose a music folder"
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile?.absolutePath
    } else {
        null
    }
}
