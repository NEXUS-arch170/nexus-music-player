package com.nexus.music.online

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
private data class ITunesResult(
    val artworkUrl100: String? = null,
    val collectionName: String? = null,
    val artistName: String? = null,
)

@Serializable
private data class ITunesResponse(
    val resultCount: Int = 0,
    val results: List<ITunesResult> = emptyList(),
)

/**
 * Cover art for files whose tags carry none, from the public iTunes Search endpoint:
 * free, keyless, and it only ever sees an artist and album string.
 *
 * Returns null rather than throwing. Missing artwork is cosmetic and must not break a scan.
 */
class ArtworkLookup(private val client: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun find(artist: String, album: String?, title: String): String? =
        withContext(Dispatchers.IO) {
            // An album search is far more accurate than a track search when tags are sparse.
            val term = listOfNotNull(
                artist.takeIf { it.isNotBlank() && it != "Unknown artist" },
                album?.takeIf { it.isNotBlank() } ?: title.takeIf { it.isNotBlank() },
            ).joinToString(" ").trim()

            if (term.isBlank()) return@withContext null

            val entity = if (!album.isNullOrBlank()) "album" else "musicTrack"
            val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", term)
                .addQueryParameter("entity", entity)
                .addQueryParameter("limit", "1")
                .build()

            val body = runCatching {
                client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (response.isSuccessful) response.body?.string() else null
                }
            }.getOrNull() ?: return@withContext null

            val parsed = runCatching { json.decodeFromString<ITunesResponse>(body) }.getOrNull()
            val thumb = parsed?.results?.firstOrNull()?.artworkUrl100 ?: return@withContext null

            // The API hands back a 100px thumbnail; the same URL serves any size.
            thumb.replace("100x100bb", "600x600bb")
        }
}
