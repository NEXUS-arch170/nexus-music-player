package com.nexus.music.desktop.media

import com.nexus.music.core.model.OnlineTrack
import com.nexus.music.core.model.Song
import com.nexus.music.core.model.SourceType
import com.nexus.music.desktop.NexusEnv
import com.nexus.music.desktop.localPath
import com.nexus.music.online.MusicProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Online tracks are fetched to disk before playing rather than streamed.
 *
 * JavaFX's MediaPlayer is unreliable against expiring, header-sensitive CDN URLs, and
 * fetching first makes replay instant. The cost is a wait before the first note.
 */
class StreamCache(
    private val provider: MusicProvider,
    private val client: OkHttpClient = NexusEnv.client,
) {
    /** Containers JavaFX can actually decode. */
    private val preferred = listOf("m4a", "mp3")

    suspend fun playableFile(
        song: Song,
        onProgress: (percent: Int, totalBytes: Long) -> Unit = { _, _ -> },
    ): Path {
        song.localPath()?.let { if (Files.exists(it)) return it }

        val videoId = song.videoId ?: error("No local file and no video id for ${song.title}")
        cachedFile(videoId)?.let { return it }

        val stream = provider.resolveAudio(videoId, preferred, NexusEnv.settings.maxAudioKbps)
        val target = NexusEnv.cacheDir.resolve("$videoId.${stream.fileExtension}")
        httpDownload(stream.url, target, onProgress)
        return target
    }

    /** Permanent copy plus its thumbnail, so the track survives a cache clear. */
    suspend fun download(
        track: OnlineTrack,
        onProgress: (percent: Int, totalBytes: Long) -> Unit,
    ): Song {
        val stream = provider.resolveAudio(track.videoId, preferred, NexusEnv.settings.maxAudioKbps)
        val target = NexusEnv.downloadsDir.resolve("${track.videoId}.${stream.fileExtension}")
        httpDownload(stream.url, target, onProgress)

        val thumbnail = track.thumbnailUrl?.let { url ->
            val thumbTarget = NexusEnv.artworkDir.resolve("${track.videoId}.img")
            runCatching { httpDownload(url, thumbTarget) { _, _ -> } }
                .map { thumbTarget.toAbsolutePath().toString() }
                .getOrNull()
        }

        return Song(
            id = Song.ytId(track.videoId),
            title = track.title,
            artist = track.artist,
            album = null,
            durationMs = track.durationMs,
            artworkUri = thumbnail ?: track.thumbnailUrl,
            playbackUri = target.toAbsolutePath().toString(),
            source = SourceType.DOWNLOADED,
            hasVideo = true,
        )
    }

    private fun cachedFile(videoId: String): Path? =
        Files.list(NexusEnv.cacheDir).use { stream ->
            stream.filter { it.fileName.toString().substringBeforeLast('.') == videoId }
                .findFirst()
                .orElse(null)
        }

    private suspend fun httpDownload(
        url: String,
        target: Path,
        onProgress: (percent: Int, totalBytes: Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val partial = target.resolveSibling(target.fileName.toString() + ".part")
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code} fetching $url")
            val body = response.body ?: error("Empty response for $url")
            val total = body.contentLength()

            body.byteStream().use { input ->
                Files.newOutputStream(partial).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var written = 0L
                    var reported = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        written += read
                        if (total > 0) {
                            val percent = ((written * 100) / total).toInt()
                            if (percent != reported && percent % 2 == 0) {
                                reported = percent
                                onProgress(percent, total)
                            }
                        }
                    }
                }
            }
        }
        Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING)
        // Feeds the Auto quality tier, so the next track is sized to the real link speed.
        NexusEnv.recordThroughput(
            Files.size(target),
            System.currentTimeMillis() - startedAt,
        )
        onProgress(100, Files.size(target))
    }
}
