package com.nexus.music.core.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nexus.music.core.model.DownloadState
import com.nexus.music.core.model.Song
import com.nexus.music.core.model.SourceType

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String?,
    val durationMs: Long,
    val artworkUri: String?,
    val playbackUri: String,
    val source: SourceType,
    val hasVideo: Boolean = false,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
) {
    fun toSong() = Song(id, title, artist, album, durationMs, artworkUri, playbackUri, source, hasVideo)

    companion object {
        fun from(song: Song) = SongEntity(
            id = song.id,
            title = song.title,
            artist = song.artist,
            album = song.album,
            durationMs = song.durationMs,
            artworkUri = song.artworkUri,
            playbackUri = song.playbackUri,
            source = song.source,
            hasVideo = song.hasVideo,
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** Set when this playlist came from, or has been pushed to, the backend. */
    val remoteId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    indices = [Index("songId")],
)
data class PlaylistSongEntity(
    val playlistId: Long,
    val songId: String,
    val position: Int,
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val songId: String,
    val title: String,
    val artist: String,
    val state: DownloadState,
    val progress: Int = 0,
    val localPath: String? = null,
    val thumbnailPath: String? = null,
    val error: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)
