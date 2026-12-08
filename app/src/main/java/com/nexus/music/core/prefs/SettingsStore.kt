package com.nexus.music.core.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "nexus_settings")

/** User settings and session state. Nothing here is a secret worth encrypting except the tokens. */
@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private object Keys {
        val SESSION_TOKEN = stringPreferencesKey("session_token")
        val ACCOUNT_EMAIL = stringPreferencesKey("account_email")
        val ACCOUNT_NAME = stringPreferencesKey("account_name")
        val YOUTUBE_COOKIE = stringPreferencesKey("youtube_cookie")
        val API_BASE_URL = stringPreferencesKey("api_base_url")
        val PREFER_VIDEO = booleanPreferencesKey("prefer_video")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
    }

    val sessionToken: Flow<String?> = context.dataStore.data.map { it[Keys.SESSION_TOKEN] }
    val accountEmail: Flow<String?> = context.dataStore.data.map { it[Keys.ACCOUNT_EMAIL] }
    val accountName: Flow<String?> = context.dataStore.data.map { it[Keys.ACCOUNT_NAME] }
    val youtubeCookie: Flow<String?> = context.dataStore.data.map { it[Keys.YOUTUBE_COOKIE] }
    val apiBaseUrlOverride: Flow<String?> = context.dataStore.data.map { it[Keys.API_BASE_URL] }
    val preferVideo: Flow<Boolean> = context.dataStore.data.map { it[Keys.PREFER_VIDEO] ?: false }
    val downloadWifiOnly: Flow<Boolean> = context.dataStore.data.map { it[Keys.DOWNLOAD_WIFI_ONLY] ?: true }

    suspend fun sessionTokenOnce(): String? = sessionToken.first()
    suspend fun youtubeCookieOnce(): String? = youtubeCookie.first()

    suspend fun setSession(token: String?, email: String?, name: String?) {
        context.dataStore.edit { prefs ->
            if (token == null) prefs.remove(Keys.SESSION_TOKEN) else prefs[Keys.SESSION_TOKEN] = token
            if (email == null) prefs.remove(Keys.ACCOUNT_EMAIL) else prefs[Keys.ACCOUNT_EMAIL] = email
            if (name == null) prefs.remove(Keys.ACCOUNT_NAME) else prefs[Keys.ACCOUNT_NAME] = name
        }
    }

    suspend fun setYoutubeCookie(cookie: String?) = context.dataStore.edit { prefs ->
        if (cookie.isNullOrBlank()) prefs.remove(Keys.YOUTUBE_COOKIE) else prefs[Keys.YOUTUBE_COOKIE] = cookie.trim()
    }

    suspend fun setApiBaseUrl(url: String?) = context.dataStore.edit { prefs ->
        if (url.isNullOrBlank()) prefs.remove(Keys.API_BASE_URL) else prefs[Keys.API_BASE_URL] = url.trim()
    }

    suspend fun setPreferVideo(value: Boolean) = context.dataStore.edit { it[Keys.PREFER_VIDEO] = value }

    suspend fun setDownloadWifiOnly(value: Boolean) = context.dataStore.edit { it[Keys.DOWNLOAD_WIFI_ONLY] = value }
}
