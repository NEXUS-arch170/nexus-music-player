package com.nexus.music.di

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.room.Room
import androidx.work.WorkManager
import com.nexus.music.BuildConfig
import com.nexus.music.auth.AuthInterceptor
import com.nexus.music.auth.BaseUrlInterceptor
import com.nexus.music.auth.api.NexusApi
import com.nexus.music.core.db.NexusDatabase
import com.nexus.music.core.db.SongDao
import com.nexus.music.online.MusicProvider
import com.nexus.music.online.youtube.YouTubeProvider
import com.nexus.music.online.youtube.YouTubeStreamResolver
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): NexusDatabase =
        Room.databaseBuilder(context, NexusDatabase::class.java, "nexus.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    @Singleton
    fun songDao(database: NexusDatabase): SongDao = database.songDao()

    @Provides
    @Singleton
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun okHttpClient(
        authInterceptor: AuthInterceptor,
        baseUrlInterceptor: BaseUrlInterceptor,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .addInterceptor(baseUrlInterceptor)
        .addInterceptor(authInterceptor)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC),
                )
            }
        }
        .build()

    @Provides
    @Singleton
    fun retrofit(client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun nexusApi(retrofit: Retrofit): NexusApi = retrofit.create(NexusApi::class.java)

    @Provides
    @Singleton
    fun workManager(@ApplicationContext context: Context): WorkManager =
        WorkManager.getInstance(context)

    /**
     * The player's byte source: local content/file URIs go straight through, http(s) goes
     * over OkHttp, and our "nexus-yt://" placeholders are resolved to a fresh stream URL first.
     */
    @Provides
    @Singleton
    @UnstableApi
    fun dataSourceFactory(
        @ApplicationContext context: Context,
        client: OkHttpClient,
        resolver: YouTubeStreamResolver,
    ): DataSource.Factory {
        val http = OkHttpDataSource.Factory(client)
        val base = DefaultDataSource.Factory(context, http)
        return ResolvingDataSource.Factory(base, resolver)
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface BindingsModule {
    @Binds
    @Singleton
    fun musicProvider(impl: YouTubeProvider): MusicProvider
}
