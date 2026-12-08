package com.nexus.music.auth

import com.nexus.music.auth.api.GoogleAuthRequest
import com.nexus.music.auth.api.LibrarySyncDto
import com.nexus.music.auth.api.NexusApi
import com.nexus.music.auth.api.SyncPlaylistDto
import com.nexus.music.auth.api.SyncSongDto
import com.nexus.music.core.db.NexusDatabase
import com.nexus.music.core.db.PlaylistEntity
import com.nexus.music.core.db.SongEntity
import com.nexus.music.core.model.SourceType
import com.nexus.music.core.prefs.SettingsStore
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pushes playlists and favourites to your microservices and pulls them back on another
 * device. Audio is never uploaded: only the metadata needed to rebuild a library.
 */
@Singleton
class SyncRepository @Inject constructor(
    private val api: NexusApi,
    private val db: NexusDatabase,
    private val settings: SettingsStore,
) {
    suspend fun exchangeGoogleToken(
        idToken: String,
        email: String?,
        displayName: String?,
    ): Result<SignedInAccount> = runCatching {
        val session = api.authenticateWithGoogle(GoogleAuthRequest(idToken = idToken))
        settings.setSession(
            token = session.token,
            email = session.email ?: email,
            name = session.displayName ?: displayName,
        )
        SignedInAccount(session.email ?: email, session.displayName ?: displayName)
    }

    suspend fun signOut() {
        runCatching { api.signOut() }
        settings.setSession(null, null, null)
    }

    suspend fun isSignedIn(): Boolean = !settings.sessionTokenOnce().isNullOrBlank()

    suspend fun push(): Result<Unit> = guarded {
        val songDao = db.songDao()
        val playlistDao = db.playlistDao()

        val favorites = songDao.observeFavorites().first()
        val playlists = playlistDao.allOnce().map { playlist ->
            SyncPlaylistDto(
                remoteId = playlist.remoteId,
                name = playlist.name,
                songIds = playlistDao.memberIds(playlist.id),
                updatedAt = playlist.updatedAt,
            )
        }

        val referenced = (favorites.map { it.id } + playlists.flatMap { it.songIds }).distinct()
        val songs = referenced.mapNotNull { id -> songDao.byId(id)?.toSyncDto() }

        api.pushLibrary(
            LibrarySyncDto(
                updatedAt = System.currentTimeMillis(),
                songs = songs,
                playlists = playlists,
                favoriteSongIds = favorites.map { it.id },
            ),
        )
        Unit
    }

    suspend fun pull(): Result<Unit> = guarded {
        val remote = api.pullLibrary()
        val songDao = db.songDao()
        val playlistDao = db.playlistDao()

        // Remote songs are metadata only; online ones stay streamable, downloads are re-fetched on demand.
        songDao.upsert(remote.songs.map { it.toEntity(remote.favoriteSongIds.contains(it.id)) })

        val existing = playlistDao.allOnce().associateBy { it.name }
        remote.playlists.forEach { incoming ->
            val id = existing[incoming.name]?.id
                ?: playlistDao.insert(
                    PlaylistEntity(name = incoming.name, remoteId = incoming.remoteId),
                )
            playlistDao.replaceMembers(id, incoming.songIds)
        }
        Unit
    }

    private suspend fun <T> guarded(block: suspend () -> T): Result<T> {
        if (!isSignedIn()) {
            return Result.failure(IllegalStateException("Sign in with Google first."))
        }
        return runCatching { block() }
    }

    private fun SongEntity.toSyncDto() = SyncSongDto(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        artworkUrl = artworkUri,
        source = source.name,
    )

    private fun SyncSongDto.toEntity(isFavorite: Boolean): SongEntity {
        val resolvedSource = runCatching { SourceType.valueOf(source) }.getOrDefault(SourceType.ONLINE)
        val videoId = id.removePrefix("yt:")
        return SongEntity(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            artworkUri = artworkUrl,
            playbackUri = if (id.startsWith("yt:")) {
                com.nexus.music.core.model.Song.ytPlaceholderUri(videoId)
            } else {
                ""
            },
            source = if (resolvedSource == SourceType.DOWNLOADED) SourceType.ONLINE else resolvedSource,
            hasVideo = id.startsWith("yt:"),
            isFavorite = isFavorite,
        )
    }
}
