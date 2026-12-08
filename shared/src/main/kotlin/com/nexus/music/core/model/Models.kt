package com.nexus.music.core.model

import kotlinx.serialization.Serializable

/** Where a track's bytes come from. */
enum class SourceType { LOCAL, DOWNLOADED, ONLINE }

/**
 * One playable track, whatever its origin.
 *
 * [id] is stable and globally unique: "local:<mediaStoreId>" or "yt:<videoId>".
 * [playbackUri] is what the player is handed. For ONLINE tracks this is the
 * placeholder "nexus-yt://<videoId>", resolved to a real stream at playback
 * time by YouTubeStreamResolver, so queue items never hold an expiring URL.
 */
@Serializable
data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
    val playbackUri: String,
    val source: SourceType,
    val hasVideo: Boolean = false,
) {
    val isOnline: Boolean get() = source == SourceType.ONLINE
    val videoId: String? get() = id.removePrefix("yt:").takeIf { id.startsWith("yt:") }

    companion object {
        fun localId(mediaStoreId: Long) = "local:$mediaStoreId"
        fun ytId(videoId: String) = "yt:$videoId"
        fun ytPlaceholderUri(videoId: String) = "nexus-yt://$videoId"
    }
}

data class Album(
    val id: String,
    val name: String,
    val artist: String,
    val artworkUri: String?,
    val trackCount: Int,
)

@Serializable
data class Playlist(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val artworkUri: String?,
)

/** A search hit from an online provider, before it is resolved to a stream. */
@Serializable
data class OnlineTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val thumbnailUrl: String?,
    val isVideo: Boolean,
) {
    fun toSong() = Song(
        id = Song.ytId(videoId),
        title = title,
        artist = artist,
        durationMs = durationMs,
        artworkUri = thumbnailUrl,
        playbackUri = Song.ytPlaceholderUri(videoId),
        source = SourceType.ONLINE,
        hasVideo = true,
    )
}

/** A concrete, directly playable stream URL with its container metadata. */
data class ResolvedStream(
    val url: String,
    val mimeType: String?,
    val fileExtension: String,
    val isVideo: Boolean,
    val bitrateKbps: Int = 0,
)

enum class SearchFilter(val newPipeContentFilter: String, val label: String) {
    SONGS("music_songs", "Songs"),
    VIDEOS("music_videos", "Videos"),
    ALBUMS("music_albums", "Albums"),
    PLAYLISTS("music_playlists", "Playlists"),
}

enum class DownloadState { QUEUED, RUNNING, COMPLETED, FAILED }
