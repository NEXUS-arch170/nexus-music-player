package com.nexus.music.auth

import com.nexus.music.core.prefs.SettingsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/** Attaches the backend session token, when there is one. */
@Singleton
class AuthInterceptor @Inject constructor(
    private val settings: SettingsStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = runBlocking { settings.sessionTokenOnce() }
        val request = if (token.isNullOrBlank()) {
            chain.request()
        } else {
            chain.request().newBuilder().addHeader("Authorization", "Bearer $token").build()
        }
        return chain.proceed(request)
    }
}

/**
 * Lets the backend URL be changed in Settings without a rebuild: Retrofit keeps its
 * compile-time base URL and this swaps the scheme, host and port on the way out.
 * Only the origin is overridden, so the override needs no path.
 */
@Singleton
class BaseUrlInterceptor @Inject constructor(
    private val settings: SettingsStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val override = runBlocking { settings.apiBaseUrlOverride.first() }
        if (override.isNullOrBlank()) return chain.proceed(request)

        val newBase = override.toHttpUrlOrNull() ?: return chain.proceed(request)
        val rebuilt = request.url.newBuilder()
            .scheme(newBase.scheme)
            .host(newBase.host)
            .port(newBase.port)
            .build()
        return chain.proceed(request.newBuilder().url(rebuilt).build())
    }
}
