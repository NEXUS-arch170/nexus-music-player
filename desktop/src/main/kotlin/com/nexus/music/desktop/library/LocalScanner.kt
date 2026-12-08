package com.nexus.music.desktop.library

import com.nexus.music.core.model.Song
import com.nexus.music.core.model.SourceType
import com.nexus.music.desktop.NexusEnv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.io.path.extension
import kotlin.io.path.nameWithoutExtension

/** Walks the user's music folders and reads real tags, not just filenames. */
object LocalScanner {

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "aac", "mp4", "wav", "aif", "aiff", "flac", "ogg", "opus", "wma",
    )

    init {
        // jaudiotagger is extremely chatty on anything slightly unusual.
        Logger.getLogger("org.jaudiotagger").level = Level.SEVERE
    }

    suspend fun scan(folders: List<Path>): List<Song> = withContext(Dispatchers.IO) {
        val found = mutableListOf<Song>()
        folders.filter { Files.isDirectory(it) }.forEach { root ->
            Files.walk(root).use { stream ->
                stream.filter { Files.isRegularFile(it) }
                    .filter { it.extension.lowercase() in AUDIO_EXTENSIONS }
                    .forEach { path -> readSong(path)?.let(found::add) }
            }
        }
        found.sortedBy { it.title.lowercase() }
    }

    private fun readSong(path: Path): Song? {
        val id = "local:" + sha1(path.toAbsolutePath().toString())
        var title = path.nameWithoutExtension
        var artist = "Unknown artist"
        var album: String? = null
        var durationMs = 0L
        var artworkPath: String? = null

        runCatching {
            val audioFile = AudioFileIO.read(path.toFile())
            durationMs = audioFile.audioHeader.trackLength * 1000L
            audioFile.tag?.let { tag ->
                tag.getFirst(FieldKey.TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
                tag.getFirst(FieldKey.ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
                tag.getFirst(FieldKey.ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
                artworkPath = extractArtwork(tag.firstArtwork?.binaryData, id)
            }
        }

        return Song(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            artworkUri = artworkPath,
            playbackUri = path.toAbsolutePath().toString(),
            source = SourceType.LOCAL,
            hasVideo = false,
        )
    }

    /** Embedded covers are written out once so the UI can load them by path. */
    private fun extractArtwork(data: ByteArray?, id: String): String? {
        if (data == null || data.isEmpty()) return null
        return runCatching {
            val target = NexusEnv.artworkDir.resolve(id.removePrefix("local:") + ".img")
            if (!Files.exists(target)) Files.write(target, data)
            target.toAbsolutePath().toString()
        }.getOrNull()
    }

    private fun sha1(value: String): String =
        MessageDigest.getInstance("SHA-1")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(16)
}
