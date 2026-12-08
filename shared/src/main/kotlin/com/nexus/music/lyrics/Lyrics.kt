package com.nexus.music.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

data class LyricLine(val timeMs: Long, val text: String)

data class Lyrics(
    val lines: List<LyricLine>,
    val synced: Boolean,
) {
    val isEmpty: Boolean get() = lines.isEmpty()

    /** Index of the line that should be lit at [positionMs], or -1 before the first one. */
    fun activeIndexAt(positionMs: Long): Int {
        if (!synced) return -1
        var index = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) index = i else break
        }
        return index
    }
}

@Serializable
private data class LrcLibResponse(
    val id: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val duration: Double? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
)

/**
 * Lyrics from LRCLIB, a free community database. No key, no account, no quota.
 *
 * Tries the exact-match endpoint first, which needs artist, title and duration to agree,
 * then falls back to a fuzzy search. Returns null rather than throwing: missing lyrics
 * are completely normal and must never interrupt playback.
 */
class LrcLibClient(
    private val client: OkHttpClient,
    private val userAgent: String = "Nexus/1.0 (offline-first music player)",
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetch(
        artist: String,
        title: String,
        durationMs: Long,
        album: String? = null,
    ): Lyrics? = withContext(Dispatchers.IO) {
        if (artist.isBlank() || title.isBlank()) return@withContext null

        exactMatch(artist, title, durationMs, album)?.let { return@withContext it }
        searchMatch(artist, title)
    }

    private fun exactMatch(
        artist: String,
        title: String,
        durationMs: Long,
        album: String?,
    ): Lyrics? {
        val url = "$BASE/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("artist_name", artist)
            .addQueryParameter("track_name", title)
            .apply {
                if (!album.isNullOrBlank()) addQueryParameter("album_name", album)
                if (durationMs > 0) addQueryParameter("duration", (durationMs / 1000).toString())
            }
            .build()
        return request(url.toString())?.let(::toLyrics)
    }

    private fun searchMatch(artist: String, title: String): Lyrics? {
        val url = "$BASE/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .build()

        val body = rawBody(url.toString()) ?: return null
        val results = runCatching {
            json.decodeFromString<List<LrcLibResponse>>(body)
        }.getOrNull().orEmpty()

        // Prefer a result that actually carries timings.
        val best = results.firstOrNull { !it.syncedLyrics.isNullOrBlank() } ?: results.firstOrNull()
        return best?.let(::toLyrics)
    }

    private fun request(url: String): LrcLibResponse? {
        val body = rawBody(url) ?: return null
        return runCatching { json.decodeFromString<LrcLibResponse>(body) }.getOrNull()
    }

    private fun rawBody(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.string()
        }
    }.getOrNull()

    private fun toLyrics(response: LrcLibResponse): Lyrics? {
        response.syncedLyrics?.takeIf { it.isNotBlank() }?.let { lrc ->
            val parsed = parseLrc(lrc)
            if (parsed.isNotEmpty()) return Lyrics(parsed, synced = true)
        }
        response.plainLyrics?.takeIf { it.isNotBlank() }?.let { plain ->
            val lines = plain.lineSequence()
                .map(String::trim)
                .filter { it.isNotEmpty() }
                .map { LyricLine(0L, it) }
                .toList()
            if (lines.isNotEmpty()) return Lyrics(lines, synced = false)
        }
        return null
    }

    companion object {
        private const val BASE = "https://lrclib.net"

        private val TIMESTAMP = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

        /**
         * LRC is one or more timestamps followed by text. A line may carry several
         * timestamps when the same words repeat, so each is emitted separately.
         */
        fun parseLrc(content: String): List<LyricLine> {
            val out = mutableListOf<LyricLine>()
            content.lineSequence().forEach { raw ->
                val stamps = TIMESTAMP.findAll(raw).toList()
                if (stamps.isEmpty()) return@forEach
                val text = raw.substring(stamps.last().range.last + 1).trim()
                stamps.forEach { match ->
                    val minutes = match.groupValues[1].toLongOrNull() ?: 0
                    val seconds = match.groupValues[2].toLongOrNull() ?: 0
                    val fraction = match.groupValues[3]
                    val millis = when (fraction.length) {
                        0 -> 0L
                        1 -> fraction.toLong() * 100
                        2 -> fraction.toLong() * 10
                        else -> fraction.take(3).toLong()
                    }
                    out += LyricLine(minutes * 60_000 + seconds * 1_000 + millis, text)
                }
            }
            // Instrumental breaks arrive as empty text; keep them so the view can hold a gap.
            return out.sortedBy { it.timeMs }
        }
    }
}
