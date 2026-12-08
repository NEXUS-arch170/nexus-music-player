package com.nexus.music.desktop

import com.nexus.music.core.model.Song
import com.nexus.music.online.youtube.NexusDownloader
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

enum class AudioQuality(val label: String, val maxKbps: Int) {
    /** Picks for you from the measured speed of the last download. */
    AUTO("Auto", -1),
    DATA_SAVER("Data saver", 64),
    HIGH("High", Int.MAX_VALUE),
}

@Serializable
data class DesktopSettings(
    val musicFolders: List<String> = emptyList(),
    val youtubeCookie: String? = null,
    val volume: Double = 0.8,
    val audioQuality: String = AudioQuality.AUTO.name,
    /** Rolling estimate of download speed, in kbit/s. Zero until something is fetched. */
    val measuredKbps: Int = 0,
    val eqEnabled: Boolean = false,
    val eqGains: List<Double> = List(10) { 0.0 },
) {
    val quality: AudioQuality
        get() = runCatching { AudioQuality.valueOf(audioQuality) }.getOrDefault(AudioQuality.AUTO)

    /**
     * On a slow link the bitrate is the difference between a 40 second wait and a 107
     * second one, because the whole file must land before JavaFX will open it.
     */
    val maxAudioKbps: Int
        get() = when (quality) {
            AudioQuality.HIGH -> Int.MAX_VALUE
            AudioQuality.DATA_SAVER -> AudioQuality.DATA_SAVER.maxKbps
            AudioQuality.AUTO -> when {
                measuredKbps <= 0 -> Int.MAX_VALUE        // nothing measured yet
                measuredKbps < 700 -> 64                  // slower than ~0.7 Mbit/s
                else -> Int.MAX_VALUE
            }
        }
}

/** Process-wide paths, settings and HTTP client for the desktop build. */
object NexusEnv {

    val dataDir: Path = Path.of(
        System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"),
        "Nexus",
    )
    val cacheDir: Path = dataDir.resolve("cache")
    val downloadsDir: Path = dataDir.resolve("downloads")
    val artworkDir: Path = dataDir.resolve("artwork")
    private val settingsFile: Path = dataDir.resolve("settings.json")
    val libraryFile: Path = dataDir.resolve("library.json")

    val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            // Thumbnails are small but numerous, and on a slow link the round trip costs
            // far more than the bytes. Caching them means a revisited screen is free.
            .cache(Cache(cacheDir.resolve("http").toFile(), 150L * 1024 * 1024))
            .build()
    }

    /** Folded into a rolling average so one unlucky transfer does not swing the estimate. */
    fun recordThroughput(bytes: Long, millis: Long) {
        if (bytes < 64_000 || millis <= 0) return
        val kbps = ((bytes * 8.0) / millis).toInt()
        val previous = settings.measuredKbps
        val blended = if (previous <= 0) kbps else ((previous * 2 + kbps) / 3)
        updateSettings { it.copy(measuredKbps = blended) }
    }

    @Volatile
    var settings: DesktopSettings = DesktopSettings()
        private set

    fun bootstrap() {
        listOf(dataDir, cacheDir, downloadsDir, artworkDir).forEach(Files::createDirectories)
        settings = runCatching {
            if (Files.exists(settingsFile)) {
                json.decodeFromString<DesktopSettings>(Files.readString(settingsFile))
            } else {
                DesktopSettings(musicFolders = listOf(defaultMusicFolder().toString()))
            }
        }.getOrDefault(DesktopSettings())

        // The extractor reads the cookie lazily, so changing it in Settings takes effect
        // on the next request without a restart.
        NewPipe.init(
            NexusDownloader(client) { settings.youtubeCookie },
            Localization("en", "US"),
            ContentCountry("US"),
        )
    }

    fun updateSettings(block: (DesktopSettings) -> DesktopSettings) {
        settings = block(settings)
        runCatching { Files.writeString(settingsFile, json.encodeToString(settings)) }
    }

    fun defaultMusicFolder(): Path = Path.of(System.getProperty("user.home"), "Music")
}

/** JavaFX decodes MP3, AAC/M4A, WAV and AIFF. Anything else has to be flagged, not hidden. */
private val PLAYABLE_EXTENSIONS = setOf("mp3", "m4a", "aac", "mp4", "wav", "aif", "aiff")

fun Song.localPath(): Path? = runCatching {
    when {
        playbackUri.isBlank() -> null
        playbackUri.startsWith("file:") -> Path.of(URI(playbackUri))
        playbackUri.startsWith("nexus-yt") -> null
        else -> Path.of(playbackUri)
    }
}.getOrNull()

fun Song.isDesktopPlayable(): Boolean {
    if (isOnline) return true
    val name = localPath()?.fileName?.toString() ?: return false
    return name.substringAfterLast('.', "").lowercase() in PLAYABLE_EXTENSIONS
}
