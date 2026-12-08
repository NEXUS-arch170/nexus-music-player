package com.nexus.music.core.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.nexus.music.core.model.DownloadState
import com.nexus.music.core.model.SourceType

class Converters {
    @TypeConverter fun fromSource(value: SourceType): String = value.name
    @TypeConverter fun toSource(value: String): SourceType = SourceType.valueOf(value)
    @TypeConverter fun fromDownloadState(value: DownloadState): String = value.name
    @TypeConverter fun toDownloadState(value: String): DownloadState = DownloadState.valueOf(value)
}

@Database(
    entities = [SongEntity::class, PlaylistEntity::class, PlaylistSongEntity::class, DownloadEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class NexusDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun downloadDao(): DownloadDao
}
