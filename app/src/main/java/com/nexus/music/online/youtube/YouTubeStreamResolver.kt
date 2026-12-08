package com.nexus.music.online.youtube

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import com.nexus.music.online.MusicProvider
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Queue items for online tracks hold the stable placeholder "nexus-yt://<videoId>"
 * (or "nexus-ytv://" for video) instead of a real stream URL, because real URLs expire
 * within hours. This resolver swaps in a fresh URL at the moment bytes are actually
 * requested, so a saved queue or a long pause never goes stale.
 *
 * Blocking here is intentional: resolution runs on ExoPlayer's loading thread.
 */
@UnstableApi
@Singleton
class YouTubeStreamResolver @Inject constructor(
    private val provider: MusicProvider,
) : ResolvingDataSource.Resolver {

    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        val scheme = dataSpec.uri.scheme ?: return dataSpec
        if (scheme != SCHEME_AUDIO && scheme != SCHEME_VIDEO) return dataSpec

        val videoId = dataSpec.uri.host ?: return dataSpec
        val resolved = runBlocking {
            if (scheme == SCHEME_VIDEO) provider.resolveVideo(videoId) else provider.resolveAudio(videoId)
        }
        return dataSpec.withUri(Uri.parse(resolved.url))
    }

    companion object {
        const val SCHEME_AUDIO = "nexus-yt"
        const val SCHEME_VIDEO = "nexus-ytv"
        fun audioUri(videoId: String) = "$SCHEME_AUDIO://$videoId"
        fun videoUri(videoId: String) = "$SCHEME_VIDEO://$videoId"
    }
}
