package com.nexus.music.player

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.nexus.music.core.model.Song
import com.nexus.music.core.model.SourceType

const val EXTRA_HAS_VIDEO = "nexus.hasVideo"
const val EXTRA_SOURCE = "nexus.source"

fun Song.toMediaItem(): MediaItem {
    val extras = Bundle().apply {
        putBoolean(EXTRA_HAS_VIDEO, hasVideo)
        putString(EXTRA_SOURCE, source.name)
    }
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(artworkUri?.let(Uri::parse))
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setExtras(extras)
        .build()

    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(playbackUri)
        .setMediaMetadata(metadata)
        .build()
}

/** The slice of a queue item the UI actually renders. */
data class NowPlaying(
    val mediaId: String,
    val title: String,
    val artist: String,
    val artworkUri: String?,
    val hasVideo: Boolean,
    val source: SourceType,
) {
    val videoId: String? get() = mediaId.removePrefix("yt:").takeIf { mediaId.startsWith("yt:") }
}

fun MediaItem.toNowPlaying(): NowPlaying {
    val extras = mediaMetadata.extras
    return NowPlaying(
        mediaId = mediaId,
        title = mediaMetadata.title?.toString().orEmpty(),
        artist = mediaMetadata.artist?.toString().orEmpty(),
        artworkUri = mediaMetadata.artworkUri?.toString(),
        hasVideo = extras?.getBoolean(EXTRA_HAS_VIDEO) ?: false,
        source = runCatching {
            SourceType.valueOf(extras?.getString(EXTRA_SOURCE) ?: SourceType.LOCAL.name)
        }.getOrDefault(SourceType.LOCAL),
    )
}
