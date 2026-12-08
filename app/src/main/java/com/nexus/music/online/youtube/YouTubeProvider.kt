package com.nexus.music.online.youtube

import com.nexus.music.online.MusicProvider
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hilt-managed binding for the shared [YouTubeSource].
 *
 * The extraction logic itself lives in :shared so the desktop app can use it too; this
 * class exists only to give Hilt a constructor it can see. Delegation keeps it to one line.
 */
@Singleton
class YouTubeProvider @Inject constructor() : MusicProvider by YouTubeSource()
