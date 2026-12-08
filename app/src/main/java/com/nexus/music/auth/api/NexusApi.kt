package com.nexus.music.auth.api

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

/**
 * Contract between Nexus and your microservices. Implement these four endpoints
 * on your side; nothing else in the app talks to your backend.
 */
interface NexusApi {

    /** Verifies the Google ID token server-side and returns your own session token. */
    @POST("auth/google")
    suspend fun authenticateWithGoogle(@Body body: GoogleAuthRequest): SessionDto

    @POST("auth/signout")
    suspend fun signOut(): AckDto

    @GET("sync/library")
    suspend fun pullLibrary(): LibrarySyncDto

    @PUT("sync/library")
    suspend fun pushLibrary(@Body body: LibrarySyncDto): AckDto
}

@Serializable
data class GoogleAuthRequest(
    val idToken: String,
    val clientPlatform: String = "android",
)

@Serializable
data class SessionDto(
    val token: String,
    val userId: String? = null,
    val email: String? = null,
    val displayName: String? = null,
)

@Serializable
data class AckDto(val ok: Boolean = true, val message: String? = null)

@Serializable
data class LibrarySyncDto(
    val updatedAt: Long,
    val songs: List<SyncSongDto> = emptyList(),
    val playlists: List<SyncPlaylistDto> = emptyList(),
    val favoriteSongIds: List<String> = emptyList(),
)

@Serializable
data class SyncSongDto(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Long = 0,
    val artworkUrl: String? = null,
    val source: String,
)

@Serializable
data class SyncPlaylistDto(
    val remoteId: String? = null,
    val name: String,
    val songIds: List<String> = emptyList(),
    val updatedAt: Long = 0,
)
