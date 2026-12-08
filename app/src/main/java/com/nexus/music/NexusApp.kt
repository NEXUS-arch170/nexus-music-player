package com.nexus.music

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.nexus.music.core.prefs.SettingsStore
import com.nexus.music.online.youtube.NexusDownloader
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject

@HiltAndroidApp
class NexusApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var okHttpClient: OkHttpClient

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cookie = AtomicReference<String?>(null)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()

        // Kept in a plain reference so the extractor's blocking HTTP path never has to
        // reach into DataStore from an arbitrary thread.
        scope.launch { settings.youtubeCookie.collectLatest(cookie::set) }

        NewPipe.init(
            NexusDownloader(okHttpClient) { cookie.get() },
            Localization("en", "US"),
            ContentCountry("US"),
        )
    }
}
