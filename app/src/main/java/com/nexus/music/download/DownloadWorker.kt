package com.nexus.music.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.nexus.music.R
import com.nexus.music.core.db.DownloadEntity
import com.nexus.music.core.db.NexusDatabase
import com.nexus.music.core.db.SongEntity
import com.nexus.music.core.model.DownloadState
import com.nexus.music.core.model.Song
import com.nexus.music.core.model.SourceType
import com.nexus.music.online.MusicProvider
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/**
 * Downloads one track: the audio stream, then its thumbnail, then writes a library row
 * so the track plays offline like any local file.
 */
@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val provider: MusicProvider,
    private val client: OkHttpClient,
    private val db: NexusDatabase,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val videoId = inputData.getString(KEY_VIDEO_ID) ?: return@withContext Result.failure()
        val title = inputData.getString(KEY_TITLE).orEmpty().ifBlank { videoId }
        val artist = inputData.getString(KEY_ARTIST).orEmpty().ifBlank { "Unknown artist" }
        val durationMs = inputData.getLong(KEY_DURATION, 0L)
        val thumbnailUrl = inputData.getString(KEY_THUMBNAIL)
        val songId = Song.ytId(videoId)
        val dao = db.downloadDao()

        setForeground(foregroundInfo(title, 0))
        dao.updateProgress(songId, DownloadState.RUNNING, 0)

        try {
            val stream = provider.resolveAudio(videoId)
            val musicDir = File(applicationContext.filesDir, "music").apply { mkdirs() }
            val audioFile = File(musicDir, "$videoId.${stream.fileExtension}")

            downloadTo(stream.url, audioFile) { percent ->
                dao.updateProgress(songId, DownloadState.RUNNING, percent)
                setForeground(foregroundInfo(title, percent))
            }

            val thumbPath = thumbnailUrl?.let { url ->
                val thumbDir = File(applicationContext.filesDir, "thumbs").apply { mkdirs() }
                val thumbFile = File(thumbDir, "$videoId.jpg")
                runCatching { downloadTo(url, thumbFile) {} }.map { thumbFile.absolutePath }.getOrNull()
            }

            db.songDao().upsert(
                SongEntity(
                    id = songId,
                    title = title,
                    artist = artist,
                    album = null,
                    durationMs = durationMs,
                    artworkUri = thumbPath?.let { "file://$it" } ?: thumbnailUrl,
                    playbackUri = audioFile.toURI().toString(),
                    source = SourceType.DOWNLOADED,
                    hasVideo = true,
                ),
            )

            dao.upsert(
                DownloadEntity(
                    songId = songId,
                    title = title,
                    artist = artist,
                    state = DownloadState.COMPLETED,
                    progress = 100,
                    localPath = audioFile.absolutePath,
                    thumbnailPath = thumbPath,
                ),
            )
            Result.success()
        } catch (e: Exception) {
            dao.upsert(
                DownloadEntity(
                    songId = songId,
                    title = title,
                    artist = artist,
                    state = DownloadState.FAILED,
                    error = e.message ?: e::class.simpleName,
                ),
            )
            Result.failure()
        }
    }

    private suspend fun downloadTo(
        url: String,
        target: File,
        onProgress: suspend (Int) -> Unit,
    ) {
        val response = client.newCall(Request.Builder().url(url).build()).execute()
        response.use {
            if (!it.isSuccessful) error("HTTP ${it.code} for $url")
            val body = it.body ?: error("Empty body for $url")
            val total = body.contentLength()
            val partial = File(target.absolutePath + ".part")

            body.byteStream().use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var written = 0L
                    var lastReported = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        written += read
                        if (total > 0) {
                            val percent = ((written * 100) / total).toInt()
                            if (percent != lastReported && percent % 5 == 0) {
                                lastReported = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) error("Could not finalise ${target.name}")
        }
    }

    private fun foregroundInfo(title: String, progress: Int): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("Downloading")
            .setContentText(title)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setProgress(100, progress, progress == 0)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_VIDEO_ID = "videoId"
        const val KEY_TITLE = "title"
        const val KEY_ARTIST = "artist"
        const val KEY_DURATION = "duration"
        const val KEY_THUMBNAIL = "thumbnail"

        private const val CHANNEL_ID = "nexus_downloads"
        private const val NOTIFICATION_ID = 4201
    }
}
