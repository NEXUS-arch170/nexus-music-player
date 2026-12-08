package com.nexus.music.online

import com.nexus.music.core.model.OnlineTrack
import com.nexus.music.core.model.ResolvedStream
import com.nexus.music.core.model.SearchFilter

/**
 * The online half of the library. Everything above this interface is backend-agnostic,
 * so a different source can be dropped in without touching the player, the database or the UI.
 */
interface MusicProvider {
    suspend fun search(query: String, filter: SearchFilter = SearchFilter.SONGS): List<OnlineTrack>

    /**
     * Best audio-only stream for a track.
     *
     * [preferExtensions] lets a caller whose decoder is fussy (JavaFX plays AAC and MP3
     * but not Opus/WebM) ask for containers it can actually handle. Empty means
     * "highest bitrate wins". If nothing matches, the preference is ignored rather
     * than failing.
     */
    suspend fun resolveAudio(
        videoId: String,
        preferExtensions: List<String> = emptyList(),
        maxBitrateKbps: Int = Int.MAX_VALUE,
    ): ResolvedStream

    /**
     * A single URL carrying both picture and sound.
     *
     * YouTube has retired muxed progressive delivery for most videos: they now ship 16+
     * video-only renditions plus separate audio. The HLS manifest is the only remaining
     * single-URL source that carries both, and both players understand it.
     */
    suspend fun resolveVideo(videoId: String): ResolvedStream

    suspend fun details(videoId: String): OnlineTrack
}

class ProviderException(message: String, cause: Throwable? = null) : Exception(message, cause)
