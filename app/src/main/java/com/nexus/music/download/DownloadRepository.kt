package com.nexus.music.download

import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.nexus.music.core.db.DownloadEntity
import com.nexus.music.core.db.NexusDatabase
import com.nexus.music.core.model.DownloadState
import com.nexus.music.core.model.OnlineTrack
import com.nexus.music.core.prefs.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadRepository @Inject constructor(
    private val workManager: WorkManager,
    private val db: NexusDatabase,
    private val settings: SettingsStore,
) {
    private val downloadDao get() = db.downloadDao()

    val downloads: Flow<List<DownloadEntity>> = downloadDao.observeAll()

    suspend fun enqueue(track: OnlineTrack) {
        downloadDao.upsert(
            DownloadEntity(
                songId = com.nexus.music.core.model.Song.ytId(track.videoId),
                title = track.title,
                artist = track.artist,
                state = DownloadState.QUEUED,
            ),
        )

        val wifiOnly = settings.downloadWifiOnly.first()
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(
                workDataOf(
                    DownloadWorker.KEY_VIDEO_ID to track.videoId,
                    DownloadWorker.KEY_TITLE to track.title,
                    DownloadWorker.KEY_ARTIST to track.artist,
                    DownloadWorker.KEY_DURATION to track.durationMs,
                    DownloadWorker.KEY_THUMBNAIL to track.thumbnailUrl,
                ),
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                    .build(),
            )
            .addTag(TAG_DOWNLOAD)
            .build()

        workManager.enqueueUniqueWork(
            "download-${track.videoId}",
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    suspend fun cancel(videoId: String) {
        workManager.cancelUniqueWork("download-$videoId")
        downloadDao.delete(com.nexus.music.core.model.Song.ytId(videoId))
    }

    /** Removes the download record, its files, and the library row that pointed at them. */
    suspend fun delete(songId: String) {
        val record = downloadDao.byId(songId)
        record?.localPath?.let { File(it).delete() }
        record?.thumbnailPath?.let { File(it).delete() }
        downloadDao.delete(songId)
    }

    companion object {
        const val TAG_DOWNLOAD = "nexus-download"
    }
}
