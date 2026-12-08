package com.nexus.music.online.youtube

import com.nexus.music.core.model.OnlineTrack
import com.nexus.music.core.model.ResolvedStream
import com.nexus.music.core.model.SearchFilter
import com.nexus.music.online.MusicProvider
import com.nexus.music.online.ProviderException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.VideoStream

/**
 * Online source backed by the NewPipe extractor library. Pure JVM: used by both the
 * Android app and the desktop app.
 *
 * Note on scope: the extractor issues anonymous requests, so without a pasted account cookie
 * this sees public catalogue only, not the user's private library.
 */
class YouTubeSource : MusicProvider {

    private val service get() = ServiceList.YouTube

    override suspend fun search(query: String, filter: SearchFilter): List<OnlineTrack> =
        withContext(Dispatchers.IO) {
            runCatching {
                val extractor = service.getSearchExtractor(
                    query,
                    listOf(filter.newPipeContentFilter),
                    "",
                )
                extractor.fetchPage()
                extractor.initialPage.items
                    .filterIsInstance<StreamInfoItem>()
                    .mapNotNull { it.toOnlineTrack() }
            }.getOrElse { throw ProviderException("Search failed: ${it.message}", it) }
        }

    override suspend fun details(videoId: String): OnlineTrack = withContext(Dispatchers.IO) {
        val info = streamInfo(videoId)
        OnlineTrack(
            videoId = videoId,
            title = info.name.orEmpty(),
            artist = info.uploaderName.orEmpty(),
            durationMs = info.duration * 1000L,
            thumbnailUrl = info.thumbnails.bestUrl(),
            isVideo = info.videoStreams.isNotEmpty(),
        )
    }

    override suspend fun resolveAudio(
        videoId: String,
        preferExtensions: List<String>,
        maxBitrateKbps: Int,
    ): ResolvedStream = withContext(Dispatchers.IO) {
        val info = streamInfo(videoId)
        val playable = info.audioStreams.filter { !it.content.isNullOrBlank() }
        val candidates = if (preferExtensions.isEmpty()) {
            playable
        } else {
            playable.filter { it.format?.suffix in preferExtensions }.ifEmpty { playable }
        }
        // On a slow link the bitrate decides how long the user stares at a spinner:
        // a 3 minute track is ~3 MB at 128 kbps but ~1.1 MB at 48 kbps.
        val withinBudget = candidates.filter { it.averageBitrate <= maxBitrateKbps }
        val stream: AudioStream = withinBudget.maxByOrNull { it.averageBitrate }
            ?: candidates.minByOrNull { it.averageBitrate }
            ?: throw ProviderException("No audio stream available for $videoId")

        ResolvedStream(
            url = stream.content,
            mimeType = stream.format?.mimeType,
            fileExtension = stream.format?.suffix ?: "m4a",
            isVideo = false,
            bitrateKbps = stream.averageBitrate,
        )
    }

    override suspend fun resolveVideo(videoId: String): ResolvedStream = withContext(Dispatchers.IO) {
        val info = streamInfo(videoId)

        // Fast path, still present on a minority of videos.
        val muxed: VideoStream? = info.videoStreams
            .filter { !it.content.isNullOrBlank() }
            .maxByOrNull { it.resolution.filter(Char::isDigit).toIntOrNull() ?: 0 }

        if (muxed != null) {
            return@withContext ResolvedStream(
                url = muxed.content,
                mimeType = muxed.format?.mimeType,
                fileExtension = muxed.format?.suffix ?: "mp4",
                isVideo = true,
            )
        }

        // Otherwise picture and sound arrive as separate renditions. Rather than merge
        // them, use the HLS manifest: one URL, both tracks, and it adapts to bandwidth.
        val hls = info.hlsUrl
        if (!hls.isNullOrBlank()) {
            return@withContext ResolvedStream(
                url = hls,
                mimeType = "application/x-mpegURL",
                fileExtension = "m3u8",
                isVideo = true,
            )
        }

        throw ProviderException("No playable video stream for $videoId")
    }

    private fun streamInfo(videoId: String): StreamInfo =
        runCatching { StreamInfo.getInfo(service, watchUrl(videoId)) }
            .getOrElse { throw ProviderException("Could not resolve $videoId: ${it.message}", it) }

    private fun StreamInfoItem.toOnlineTrack(): OnlineTrack? {
        val id = extractVideoId(url) ?: return null
        return OnlineTrack(
            videoId = id,
            title = name.orEmpty(),
            artist = uploaderName.orEmpty(),
            durationMs = duration * 1000L,
            thumbnailUrl = thumbnails.bestUrl(),
            isVideo = false,
        )
    }

    private fun List<Image>.bestUrl(): String? =
        filter { it.url.isNotBlank() }
            .maxByOrNull { if (it.width > 0) it.width else 0 }
            ?.url

    companion object {
        fun watchUrl(videoId: String) = "https://www.youtube.com/watch?v=$videoId"

        private val ID_REGEX = Regex("""(?:v=|/shorts/|youtu\.be/|/embed/)([A-Za-z0-9_-]{11})""")

        fun extractVideoId(url: String?): String? {
            if (url.isNullOrBlank()) return null
            return ID_REGEX.find(url)?.groupValues?.getOrNull(1)
        }
    }
}
