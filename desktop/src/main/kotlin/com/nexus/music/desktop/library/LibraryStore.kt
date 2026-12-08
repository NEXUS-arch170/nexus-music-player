package com.nexus.music.desktop.library

import com.nexus.music.core.model.Song
import com.nexus.music.desktop.NexusEnv
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.nio.file.Files

@Serializable
data class DesktopPlaylist(
    val id: String,
    val name: String,
    val songIds: List<String> = emptyList(),
)

@Serializable
data class LibrarySnapshot(
    val songs: List<Song> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val playlists: List<DesktopPlaylist> = emptyList(),
    val recentIds: List<String> = emptyList(),
)

/**
 * The desktop library lives in one JSON file. A database would buy indexing we do not
 * need at this size, and a readable file is far easier to inspect and back up.
 */
class LibraryStore {

    fun load(): LibrarySnapshot = runCatching {
        if (!Files.exists(NexusEnv.libraryFile)) return@runCatching LibrarySnapshot()
        NexusEnv.json.decodeFromString<LibrarySnapshot>(Files.readString(NexusEnv.libraryFile))
    }.getOrDefault(LibrarySnapshot())

    fun save(snapshot: LibrarySnapshot) {
        runCatching {
            val tmp = NexusEnv.libraryFile.resolveSibling("library.json.tmp")
            Files.writeString(tmp, NexusEnv.json.encodeToString(snapshot))
            Files.move(
                tmp,
                NexusEnv.libraryFile,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }
}
