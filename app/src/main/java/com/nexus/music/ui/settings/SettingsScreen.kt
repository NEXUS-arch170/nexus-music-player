package com.nexus.music.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nexus.music.BuildConfig
import com.nexus.music.auth.GoogleAuthManager
import com.nexus.music.auth.SyncRepository
import com.nexus.music.core.prefs.SettingsStore
import com.nexus.music.library.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val googleAuth: GoogleAuthManager,
    private val sync: SyncRepository,
    private val library: LibraryRepository,
) : ViewModel() {

    val accountEmail: StateFlow<String?> =
        settings.accountEmail.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val accountName: StateFlow<String?> =
        settings.accountName.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val youtubeCookie: StateFlow<String?> =
        settings.youtubeCookie.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val apiBaseUrl: StateFlow<String?> =
        settings.apiBaseUrlOverride.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val downloadWifiOnly: StateFlow<Boolean> =
        settings.downloadWifiOnly.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val googleConfigured: Boolean get() = googleAuth.isConfigured

    fun signIn(activityContext: Context) = viewModelScope.launch {
        val outcome = googleAuth.signIn(activityContext)
        _message.value = outcome.fold(
            onSuccess = { "Signed in as ${it.email ?: "your account"}" },
            onFailure = { "Sign-in failed: ${it.message}" },
        )
    }.let { }

    fun signOut() = viewModelScope.launch {
        googleAuth.signOut()
        _message.value = "Signed out"
    }.let { }

    fun push() = viewModelScope.launch {
        _message.value = sync.push().fold(
            onSuccess = { "Library pushed to your backend" },
            onFailure = { "Push failed: ${it.message}" },
        )
    }.let { }

    fun pull() = viewModelScope.launch {
        _message.value = sync.pull().fold(
            onSuccess = { "Library pulled from your backend" },
            onFailure = { "Pull failed: ${it.message}" },
        )
    }.let { }

    fun saveCookie(cookie: String) = viewModelScope.launch {
        settings.setYoutubeCookie(cookie)
        _message.value = if (cookie.isBlank()) "Cookie cleared" else "Cookie saved"
    }.let { }

    fun saveApiBaseUrl(url: String) = viewModelScope.launch {
        settings.setApiBaseUrl(url)
        _message.value = if (url.isBlank()) "Using build-time URL" else "Backend URL set"
    }.let { }

    fun setWifiOnly(value: Boolean) = viewModelScope.launch {
        settings.setDownloadWifiOnly(value)
    }.let { }

    fun rescan() = viewModelScope.launch {
        val count = runCatching { library.rescanLocal() }.getOrDefault(0)
        _message.value = "$count local tracks"
    }.let { }
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val email by viewModel.accountEmail.collectAsStateWithLifecycle()
    val name by viewModel.accountName.collectAsStateWithLifecycle()
    val cookie by viewModel.youtubeCookie.collectAsStateWithLifecycle()
    val apiUrl by viewModel.apiBaseUrl.collectAsStateWithLifecycle()
    val wifiOnly by viewModel.downloadWifiOnly.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    var cookieField by remember(cookie) { mutableStateOf(cookie.orEmpty()) }
    var urlField by remember(apiUrl) { mutableStateOf(apiUrl.orEmpty()) }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = 24.dp),
        )

        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        Text("Google account", style = MaterialTheme.typography.titleMedium)
        if (email == null) {
            Text(
                if (viewModel.googleConfigured) {
                    "Sign in to sync playlists and favourites with your microservices."
                } else {
                    "Set nexus.googleWebClientId in gradle.properties to enable sign-in."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { viewModel.signIn(context) },
                enabled = viewModel.googleConfigured,
            ) { Text("Sign in with Google") }
        } else {
            Text("${name ?: "Signed in"} · $email", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = viewModel::push) { Text("Push library") }
                Button(onClick = viewModel::pull) { Text("Pull library") }
            }
            OutlinedButton(onClick = viewModel::signOut) { Text("Sign out") }
        }

        HorizontalDivider()

        Text("Backend", style = MaterialTheme.typography.titleMedium)
        Text(
            "Built against ${BuildConfig.API_BASE_URL}. Override the origin here without rebuilding.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = urlField,
            onValueChange = { urlField = it },
            label = { Text("https://host:port") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { viewModel.saveApiBaseUrl(urlField) }) { Text("Save backend URL") }

        HorizontalDivider()

        Text("YouTube account", style = MaterialTheme.typography.titleMedium)
        Text(
            "Search and playback work signed out. Paste your YouTube Cookie header here to reach " +
                "your own playlists and likes; it is stored on this device only.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = cookieField,
            onValueChange = { cookieField = it },
            label = { Text("Cookie header") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.saveCookie(cookieField) }) { Text("Save cookie") }
            OutlinedButton(onClick = {
                cookieField = ""
                viewModel.saveCookie("")
            }) { Text("Clear") }
        }

        HorizontalDivider()

        Text("Playback and downloads", style = MaterialTheme.typography.titleMedium)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Download on Wi-Fi only", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = wifiOnly, onCheckedChange = viewModel::setWifiOnly)
        }
        OutlinedButton(onClick = viewModel::rescan) { Text("Rescan local library") }

        Text(
            "Nexus " + BuildConfig.VERSION_NAME,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 24.dp),
        )
    }
}
