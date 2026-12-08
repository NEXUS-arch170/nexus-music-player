package com.nexus.music.core.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.nexus.music.core.model.DownloadState
import com.nexus.music.core.model.SourceType
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Upsert
    suspend fun upsert(songs: List<SongEntity>)

    @Upsert
    suspend fun upsert(song: SongEntity)

    @Query("SELECT * FROM songs WHERE source IN (:sources) ORDER BY title COLLATE NOCASE ASC")
    fun observeBySource(sources: List<SourceType>): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun byId(id: String): SongEntity?

    @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE title LIKE '%' || :q || '%' OR artist LIKE '%' || :q || '%' ORDER BY title COLLATE NOCASE ASC")
    fun searchLocal(q: String): Flow<List<SongEntity>>

    @Query("UPDATE songs SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAt = :at WHERE id = :id")
    suspend fun markPlayed(id: String, at: Long = System.currentTimeMillis())

    /** Removes local-library rows that no longer exist on disk. */
    @Query("DELETE FROM songs WHERE source = 'LOCAL' AND id NOT IN (:keepIds)")
    suspend fun pruneLocal(keepIds: List<String>)

    @Query("SELECT COUNT(*) FROM songs WHERE source = 'LOCAL'")
    fun countLocal(): Flow<Int>
}

data class PlaylistCount(val playlistId: Long, val trackCount: Int)

@Dao
interface PlaylistDao {

    @Query("SELECT playlistId AS playlistId, COUNT(*) AS trackCount FROM playlist_songs GROUP BY playlistId")
    fun observeCounts(): Flow<List<PlaylistCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :id")
    suspend fun clearMembers(id: Long)

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists")
    suspend fun allOnce(): List<PlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addMember(member: PlaylistSongEntity)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeMember(playlistId: Long, songId: String)

    @Query("SELECT COUNT(*) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun memberCount(playlistId: Long): Int

    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN playlist_songs ps ON ps.songId = s.id
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.position ASC
        """
    )
    fun observeMembers(playlistId: Long): Flow<List<SongEntity>>

    @Query(
        """
        SELECT ps.songId FROM playlist_songs ps
        WHERE ps.playlistId = :playlistId ORDER BY ps.position ASC
        """
    )
    suspend fun memberIds(playlistId: Long): List<String>

    @Transaction
    suspend fun replaceMembers(playlistId: Long, songIds: List<String>) {
        clearMembers(playlistId)
        songIds.forEachIndexed { index, songId ->
            addMember(PlaylistSongEntity(playlistId, songId, index))
        }
    }
}

@Dao
interface DownloadDao {
    @Upsert
    suspend fun upsert(download: DownloadEntity)

    @Query("SELECT * FROM downloads ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE songId = :songId")
    suspend fun byId(songId: String): DownloadEntity?

    @Query("UPDATE downloads SET state = :state, progress = :progress, updatedAt = :at WHERE songId = :songId")
    suspend fun updateProgress(
        songId: String,
        state: DownloadState,
        progress: Int,
        at: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM downloads WHERE songId = :songId")
    suspend fun delete(songId: String)
}
