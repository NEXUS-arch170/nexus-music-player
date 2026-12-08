package com.nexus.music.desktop

import com.nexus.music.core.model.OnlineTrack
import com.nexus.music.core.model.SearchFilter
import com.nexus.music.core.model.Song
import com.nexus.music.desktop.audio.AudioEngine
import com.nexus.music.desktop.audio.PlaybackController
import com.nexus.music.desktop.library.DesktopPlaylist
import com.nexus.music.desktop.library.LibrarySnapshot
import com.nexus.music.desktop.library.LibraryStore
import com.nexus.music.desktop.library.LocalScanner
import com.nexus.music.desktop.media.StreamCache
import com.nexus.music.desktop.audio.EqPreset
import com.nexus.music.desktop.audio.Equalizer
import com.nexus.music.desktop.video.VideoWindow
import com.nexus.music.lyrics.LrcLibClient
import com.nexus.music.lyrics.Lyrics
import com.nexus.music.online.ArtworkLookup
import com.nexus.music.online.MusicProvider
import com.nexus.music.online.youtube.YouTubeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.file.Path
import java.util.UUID

enum class DownloadStatus { RUNNING, DONE, FAILED }

data class DesktopDownload(
    val videoId: String,
    val title: String,
    val artist: String,
    val percent: Int = 0,
    val totalBytes: Long = 0,
    val status: DownloadStatus = DownloadStatus.RUNNING,
    val error: String? = null,
)

data class AlbumGroup(
    val id: String,
    val name: String,
    val artist: String,
    val artwork: String?,
    val songs: List<Song>,
)

data class ArtistGroup(
    val name: String,
    val artwork: String?,
    val songs: List<Song>,
)

data class SearchState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.SONGS,
    val results: List<OnlineTrack> = emptyList(),
    val loading: Boolean = false,
    val searched: Boolean = false,
    val error: String? = null,
)

/** Single owner of desktop application state. Plain class, no DI framework needed here. */
class AppModel(private val scope: CoroutineScope) {

    val provider: MusicProvider = YouTubeSource()
    private val cache = StreamCache(provider)
    private val engine = AudioEngine()
    private val store = LibraryStore()

    val player = PlaybackController(engine, cache, scope)

    private val _library = MutableStateFlow(LibrarySnapshot())
    val library: StateFlow<LibrarySnapshot> = _library.asStateFlow()

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private val _downloads = MutableStateFlow<List<DesktopDownload>>(emptyList())
    val downloads: StateFlow<List<DesktopDownload>> = _downloads.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private val lyricsClient = LrcLibClient(NexusEnv.client)
    private val artworkLookup = ArtworkLookup(NexusEnv.client)

    private val _lyrics = MutableStateFlow<Lyrics?>(null)
    val lyrics: StateFlow<Lyrics?> = _lyrics.asStateFlow()

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading.asStateFlow()

    private val _eqGains = MutableStateFlow(NexusEnv.settings.eqGains)
    val eqGains: StateFlow<List<Double>> = _eqGains.asStateFlow()

    private val _eqEnabled = MutableStateFlow(NexusEnv.settings.eqEnabled)
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    /** Bumped whenever settings change, so screens reading NexusEnv.settings redraw. */
    private val _settingsRevision = MutableStateFlow(0)
    val settingsRevision: StateFlow<Int> = _settingsRevision.asStateFlow()

    fun bootstrap() {
        _library.value = store.load()
        player.setVolume(NexusEnv.settings.volume)
        player.onTrackStarted = { song -> recordPlay(song) }
        if (_library.value.songs.none { it.source == com.nexus.music.core.model.SourceType.LOCAL }) {
            rescan()
        }

        // Lyrics follow whatever is playing. Failure here is silent and harmless.
        scope.launch {
            player.state
                .map { it.current }
                .distinctUntilChanged { a, b -> a?.id == b?.id }
                .collect { song -> onTrackChanged(song) }
        }
    }

    private suspend fun onTrackChanged(song: Song?) {
        _lyrics.value = null
        if (song == null) return

        _lyricsLoading.value = true
        _lyrics.value = runCatching {
            lyricsClient.fetch(song.artist, song.title, song.durationMs, song.album)
        }.getOrNull()
        _lyricsLoading.value = false

        if (song.artworkUri.isNullOrBlank()) findArtwork(song)
    }

    fun shutdown() {
        persist()
        engine.stop()
    }

    // ---- library -------------------------------------------------------------------

    val songs: List<Song> get() = _library.value.songs

    fun rescan() {
        if (_scanning.value) return
        scope.launch {
            _scanning.value = true
            val folders = NexusEnv.settings.musicFolders.map(Path::of)
            val scanned = runCatching { LocalScanner.scan(folders) }.getOrDefault(emptyList())
            _library.update { snapshot ->
                // Keep downloads and anything online; replace only the scanned local set.
                val kept = snapshot.songs.filter { it.source != com.nexus.music.core.model.SourceType.LOCAL }
                snapshot.copy(songs = (kept + scanned).distinctBy { it.id })
            }
            _scanning.value = false
            _status.value = "${scanned.size} local tracks"
            persist()
        }
    }

    fun remember(song: Song) {
        _library.update { snapshot ->
            if (snapshot.songs.any { it.id == song.id }) {
                snapshot
            } else {
                snapshot.copy(songs = snapshot.songs + song)
            }
        }
    }

    fun toggleFavorite(song: Song) {
        remember(song)
        _library.update { snapshot ->
            val favorites = snapshot.favorites.toMutableSet()
            if (!favorites.add(song.id)) favorites.remove(song.id)
            snapshot.copy(favorites = favorites)
        }
        persist()
    }

    fun isFavorite(songId: String): Boolean = _library.value.favorites.contains(songId)

    fun createPlaylist(name: String): String {
        val id = UUID.randomUUID().toString()
        _library.update {
            it.copy(playlists = it.playlists + DesktopPlaylist(id, name.trim()))
        }
        persist()
        return id
    }

    fun deletePlaylist(id: String) {
        _library.update { it.copy(playlists = it.playlists.filterNot { p -> p.id == id }) }
        persist()
    }

    fun addToPlaylist(playlistId: String, song: Song) {
        remember(song)
        _library.update { snapshot ->
            snapshot.copy(
                playlists = snapshot.playlists.map { playlist ->
                    if (playlist.id != playlistId || playlist.songIds.contains(song.id)) {
                        playlist
                    } else {
                        playlist.copy(songIds = playlist.songIds + song.id)
                    }
                },
            )
        }
        persist()
    }

    fun removeFromPlaylist(playlistId: String, songId: String) {
        _library.update { snapshot ->
            snapshot.copy(
                playlists = snapshot.playlists.map { playlist ->
                    if (playlist.id != playlistId) {
                        playlist
                    } else {
                        playlist.copy(songIds = playlist.songIds - songId)
                    }
                },
            )
        }
        persist()
    }

    fun playlistSongs(playlistId: String): List<Song> {
        val playlist = _library.value.playlists.firstOrNull { it.id == playlistId } ?: return emptyList()
        val byId = _library.value.songs.associateBy { it.id }
        return playlist.songIds.mapNotNull(byId::get)
    }

    fun favoriteSongs(): List<Song> =
        _library.value.songs.filter { _library.value.favorites.contains(it.id) }

    fun recentSongs(): List<Song> {
        val byId = _library.value.songs.associateBy { it.id }
        return _library.value.recentIds.mapNotNull(byId::get)
    }

    private fun recordPlay(song: Song) {
        remember(song)
        _library.update { snapshot ->
            snapshot.copy(recentIds = (listOf(song.id) + snapshot.recentIds).distinct().take(30))
        }
        persist()
    }

    private fun persist() = store.save(_library.value)

    // ---- search and downloads -------------------------------------------------------

    fun onQueryChange(query: String) = _search.update { it.copy(query = query) }

    fun onFilterChange(filter: SearchFilter) {
        _search.update { it.copy(filter = filter) }
        if (_search.value.query.isNotBlank()) runSearch()
    }

    fun runSearch() {
        val current = _search.value
        if (current.query.isBlank() || current.loading) return
        scope.launch {
            _search.update { it.copy(loading = true, error = null) }
            runCatching { provider.search(current.query.trim(), current.filter) }
                .onSuccess { results ->
                    _search.update {
                        it.copy(loading = false, results = results, searched = true, error = null)
                    }
                }
                .onFailure { failure ->
                    _search.update {
                        it.copy(
                            loading = false,
                            results = emptyList(),
                            searched = true,
                            error = failure.message ?: "Search failed",
                        )
                    }
                }
        }
    }

    fun playOnline(index: Int) {
        val results = _search.value.results
        if (index !in results.indices) return
        val queue = results.map(OnlineTrack::toSong)
        queue.forEach(::remember)
        player.playAll(queue, index)
    }

    fun download(track: OnlineTrack) {
        if (_downloads.value.any { it.videoId == track.videoId && it.status == DownloadStatus.RUNNING }) return
        _downloads.update { it + DesktopDownload(track.videoId, track.title, track.artist) }

        scope.launch {
            runCatching {
                cache.download(track) { percent, total ->
                    updateDownload(track.videoId) { it.copy(percent = percent, totalBytes = total) }
                }
            }.onSuccess { song ->
                _library.update { snapshot ->
                    snapshot.copy(songs = snapshot.songs.filterNot { it.id == song.id } + song)
                }
                persist()
                updateDownload(track.videoId) { it.copy(status = DownloadStatus.DONE, percent = 100) }
            }.onFailure { failure ->
                updateDownload(track.videoId) {
                    it.copy(status = DownloadStatus.FAILED, error = failure.message ?: "Download failed")
                }
            }
        }
    }

    fun clearDownload(videoId: String) {
        _downloads.update { list -> list.filterNot { it.videoId == videoId } }
    }

    private fun updateDownload(videoId: String, block: (DesktopDownload) -> DesktopDownload) {
        _downloads.update { list ->
            list.map { if (it.videoId == videoId) block(it) else it }
        }
    }

    fun watchVideo(videoId: String, title: String) {
        scope.launch {
            _status.value = "Resolving video…"
            runCatching { provider.resolveVideo(videoId) }
                .onSuccess { stream ->
                    _status.value = null
                    VideoWindow.open(title, stream.url)
                }
                .onFailure { _status.value = "Video failed: ${it.message}" }
        }
    }

    // ---- settings -------------------------------------------------------------------

    fun setMusicFolders(folders: List<String>) {
        NexusEnv.updateSettings { it.copy(musicFolders = folders) }
        rescan()
    }

    fun setCookie(cookie: String) {
        NexusEnv.updateSettings { it.copy(youtubeCookie = cookie.ifBlank { null }) }
        _settingsRevision.value++
        _status.value = if (cookie.isBlank()) "Cookie cleared" else "Cookie saved"
    }

    fun setVolume(value: Double) {
        player.setVolume(value)
        NexusEnv.updateSettings { it.copy(volume = value) }
    }

    // ---- grouping ------------------------------------------------------------------

    fun albums(): List<AlbumGroup> = _library.value.songs
        .filter { it.source != com.nexus.music.core.model.SourceType.ONLINE }
        .filter { !it.album.isNullOrBlank() }
        .groupBy { (it.album ?: "") to it.artist }
        .map { (key, songs) ->
            AlbumGroup(
                id = key.first + "|" + key.second,
                name = key.first,
                artist = key.second,
                artwork = songs.firstNotNullOfOrNull { it.artworkUri },
                songs = songs,
            )
        }
        .sortedBy { it.name.lowercase() }

    fun artists(): List<ArtistGroup> = _library.value.songs
        .filter { it.source != com.nexus.music.core.model.SourceType.ONLINE }
        .groupBy { it.artist }
        .map { (name, songs) ->
            ArtistGroup(name, songs.firstNotNullOfOrNull { it.artworkUri }, songs)
        }
        .sortedBy { it.name.lowercase() }

    // ---- artwork -------------------------------------------------------------------

    private suspend fun findArtwork(song: Song): Boolean {
        val url = runCatching {
            artworkLookup.find(song.artist, song.album, song.title)
        }.getOrNull() ?: return false

        _library.update { snapshot ->
            snapshot.copy(
                songs = snapshot.songs.map {
                    if (it.id == song.id) it.copy(artworkUri = url) else it
                },
            )
        }
        persist()
        return true
    }

    /** Capped, because on a slow link this is one request per track. */
    fun findMissingArtwork() {
        scope.launch {
            val missing = _library.value.songs.filter {
                it.artworkUri.isNullOrBlank() &&
                    it.source != com.nexus.music.core.model.SourceType.ONLINE
            }
            if (missing.isEmpty()) {
                _status.value = "Every track already has cover art"
                return@launch
            }
            val batch = missing.take(50)
            var found = 0
            batch.forEachIndexed { index, song ->
                _status.value = "Looking up cover art ${index + 1} of ${batch.size}…"
                if (findArtwork(song)) found++
            }
            _status.value = "Found art for $found of ${batch.size} tracks"
        }
    }

    // ---- equaliser -----------------------------------------------------------------

    fun setEqEnabled(enabled: Boolean) {
        _eqEnabled.value = enabled
        NexusEnv.updateSettings { it.copy(eqEnabled = enabled) }
        engine.applyEqualizer(_eqGains.value, enabled)
        _settingsRevision.value++
    }

    fun setEqBand(index: Int, gain: Double) {
        val updated = _eqGains.value.toMutableList()
        if (index !in updated.indices) return
        updated[index] = gain.coerceIn(Equalizer.MIN_GAIN, Equalizer.MAX_GAIN)
        _eqGains.value = updated
        NexusEnv.updateSettings { it.copy(eqGains = updated) }
        engine.applyEqualizer(updated, _eqEnabled.value)
    }

    fun applyEqPreset(preset: EqPreset) {
        _eqGains.value = preset.gains
        NexusEnv.updateSettings { it.copy(eqGains = preset.gains, eqEnabled = true) }
        _eqEnabled.value = true
        engine.applyEqualizer(preset.gains, true)
        _status.value = "Equaliser: ${preset.name}"
        _settingsRevision.value++
    }

    fun setAudioQuality(quality: AudioQuality) {
        NexusEnv.updateSettings { it.copy(audioQuality = quality.name) }
        _settingsRevision.value++
        _status.value = when (quality) {
            AudioQuality.HIGH -> "Best available quality — larger downloads"
            AudioQuality.DATA_SAVER -> "Capped at 64 kbps — roughly a third of the data"
            AudioQuality.AUTO -> "Choosing quality from your measured speed"
        }
    }

    fun clearStatus() { _status.value = null }
}
