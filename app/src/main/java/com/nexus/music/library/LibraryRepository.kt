package com.nexus.music.library

import com.nexus.music.core.db.NexusDatabase
import com.nexus.music.core.db.PlaylistEntity
import com.nexus.music.core.db.SongEntity
import com.nexus.music.core.model.Album
import com.nexus.music.core.model.Playlist
import com.nexus.music.core.model.Song
import com.nexus.music.core.model.SourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Single read/write point for everything playable offline, plus playlists and favourites. */
@Singleton
class LibraryRepository @Inject constructor(
    private val db: NexusDatabase,
    private val scanner: MediaStoreScanner,
) {
    private val songDao get() = db.songDao()
    private val playlistDao get() = db.playlistDao()

    private val offlineSources = listOf(SourceType.LOCAL, SourceType.DOWNLOADED)

    val offlineSongs: Flow<List<Song>> =
        songDao.observeBySource(offlineSources).map { it.map(SongEntity::toSong) }

    val localSongs: Flow<List<Song>> =
        songDao.observeBySource(listOf(SourceType.LOCAL)).map { it.map(SongEntity::toSong) }

    val downloadedSongs: Flow<List<Song>> =
        songDao.observeBySource(listOf(SourceType.DOWNLOADED)).map { it.map(SongEntity::toSong) }

    val favorites: Flow<List<Song>> =
        songDao.observeFavorites().map { it.map(SongEntity::toSong) }

    val recentlyPlayed: Flow<List<Song>> =
        songDao.observeRecent(20).map { it.map(SongEntity::toSong) }

    val albums: Flow<List<Album>> = offlineSongs.map { songs ->
        songs.filter { !it.album.isNullOrBlank() }
            .groupBy { it.album!! to it.artist }
            .map { (key, tracks) ->
                Album(
                    id = "${key.first}|${key.second}",
                    name = key.first,
                    artist = key.second,
                    artworkUri = tracks.firstNotNullOfOrNull { it.artworkUri },
                    trackCount = tracks.size,
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val playlists: Flow<List<Playlist>> =
        combine(playlistDao.observeAll(), playlistDao.observeCounts()) { entities, counts ->
            val byId = counts.associate { it.playlistId to it.trackCount }
            entities.map { Playlist(it.id, it.name, byId[it.id] ?: 0, null) }
        }

    fun playlistSongs(playlistId: Long): Flow<List<Song>> =
        playlistDao.observeMembers(playlistId).map { it.map(SongEntity::toSong) }

    fun searchOffline(query: String): Flow<List<Song>> =
        songDao.searchLocal(query).map { it.map(SongEntity::toSong) }

    fun albumSongs(albumId: String): Flow<List<Song>> = offlineSongs.map { songs ->
        val (name, artist) = albumId.split("|", limit = 2).let {
            it.getOrElse(0) { "" } to it.getOrElse(1) { "" }
        }
        songs.filter { it.album == name && it.artist == artist }
    }

    /** Re-reads MediaStore and reconciles it with the cached library. */
    suspend fun rescanLocal(): Int {
        val scanned = scanner.scan()
        // An empty result means no permission or no media, never "delete the library".
        if (scanned.isEmpty()) return 0
        songDao.upsert(scanned)
        songDao.pruneLocal(scanned.map { it.id })
        return scanned.size
    }

    suspend fun remember(song: Song) = songDao.upsert(SongEntity.from(song))

    suspend fun toggleFavorite(song: Song) {
        val existing = songDao.byId(song.id)
        if (existing == null) {
            songDao.upsert(SongEntity.from(song).copy(isFavorite = true))
        } else {
            songDao.setFavorite(song.id, !existing.isFavorite)
        }
    }

    suspend fun isFavorite(songId: String): Boolean = songDao.byId(songId)?.isFavorite == true

    suspend fun createPlaylist(name: String): Long =
        playlistDao.insert(PlaylistEntity(name = name))

    suspend fun deletePlaylist(id: Long) {
        playlistDao.clearMembers(id)
        playlistDao.delete(id)
    }

    suspend fun addToPlaylist(playlistId: Long, song: Song) {
        remember(song)
        val position = playlistDao.memberCount(playlistId)
        playlistDao.addMember(
            com.nexus.music.core.db.PlaylistSongEntity(playlistId, song.id, position),
        )
    }

    suspend fun removeFromPlaylist(playlistId: Long, songId: String) =
        playlistDao.removeMember(playlistId, songId)
}
