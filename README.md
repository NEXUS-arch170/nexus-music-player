# Nexus

An offline-first music player for **Android and Windows** that can also search, stream,
download and play music video from YouTube, and sync playlists and favourites to your
own backend.

```
:shared    pure Kotlin: model, MusicProvider, NewPipe extraction  (both apps)
:app       Android - Compose, Media3/ExoPlayer, Room, Hilt
:desktop   Windows - Compose Desktop, JavaFX media, JSON library
```

The Android APK cannot run on Windows: Windows Subsystem for Android was Windows 11 only
and Microsoft ended support for it in March 2025. The desktop app is a real second target,
not a repackaged APK. It shares everything that is pure Kotlin and replaces what is not:
Media3 and Room are Android-only, so desktop uses JavaFX and a JSON file instead.

## Stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.0.21 |
| UI | Jetpack Compose, Material 3 |
| Playback | Media3 / ExoPlayer 1.5.1 behind a `MediaSessionService` |
| Local library | Room 2.6.1 over `MediaStore` |
| Downloads | WorkManager foreground worker |
| Online source | NewPipe extractor 0.24.3 |
| Auth | Credential Manager (Sign in with Google) |
| Backend | Retrofit + OkHttp + kotlinx.serialization |
| DI | Hilt |

minSdk 26, targetSdk 35, AGP 8.7.3, Gradle 8.9.

## Build

**This build needs JDK 17-21.** Gradle 8.9 and AGP 8.7.3 do not run on JDK 25, which
current Android Studio bundles, so the JDK has to be chosen explicitly:

- **Android Studio** - Settings, Build Tools, Gradle, Gradle JDK: pick a 17-21 runtime.
- **Terminal** - set `JAVA_HOME`. The `gradlew` script needs a JVM before it can read any
  Gradle setting, so `org.gradle.java.home` alone is not enough.

```bash
export JAVA_HOME=/path/to/jdk-21          # bash / Git Bash
$env:JAVA_HOME = "C:\path\to\jdk-21"      # PowerShell
```

Keep the project out of a synced folder. Gradle writes thousands of short-lived files and
sync clients hold them open, so deletes fail mid-build on a different task each time. The
root `build.gradle.kts` redirects output to `~/NexusBuild/` if it detects a OneDrive path,
but staying outside one is the real fix.

```bash
./gradlew :app:assembleDebug           # Android APK
./gradlew :app:installDebug            # to an attached device or emulator
./gradlew :desktop:run                 # run the Windows app from source
./gradlew :desktop:createDistributable # self-contained Nexus.exe + bundled JRE
./gradlew :desktop:packageMsi          # .msi installer -- needs WiX Toolset 3.x
```

`packageMsi` shells out to the WiX Toolset, which is not bundled with the JDK. Without it,
`createDistributable` gives you the same application as a folder you can copy anywhere.

## Configuration

Both values live in `gradle.properties` and reach the app as `BuildConfig` fields.

```properties
nexus.apiBaseUrl=https://your-gateway.example.com/
nexus.googleWebClientId=<OAuth 2.0 *Web application* client ID>
```

The Google client ID must be the **Web** client ID from Google Cloud Console, not the
Android one — that is what Credential Manager mints an ID token against, and what your
backend verifies. The backend origin can also be changed at runtime in Settings without a
rebuild, which is handy while your services move around.

## Architecture

### :desktop

```
NexusEnv             paths under %LOCALAPPDATA%\Nexus, settings, OkHttp, NewPipe init
audio/AudioEngine    one JavaFX MediaPlayer; knows nothing about queues
audio/PlaybackController   queue, shuffle, repeat; turns a Song into an openable file
media/StreamCache    fetches online audio to disk before playing
library/LocalScanner folder walk with real tag and cover-art reading (jaudiotagger)
library/LibraryStore the whole library as one readable JSON file
video/VideoWindow    music video in its own JavaFX window
ui/                  Compose Desktop: sidebar, player bar, five views
```

Three constraints shaped it:

- **JavaFX decodes MP3, AAC/M4A, WAV and AIFF only.** FLAC, Ogg and WMA files are still
  scanned and listed, greyed out and labelled, rather than silently hidden from you.
- **It also cannot decode Opus/WebM**, which is often YouTube's highest-bitrate audio. So
  `MusicProvider.resolveAudio` takes a container preference; desktop asks for m4a/mp3 while
  Android passes nothing and still gets the best available stream.
- **JavaFX is unreliable against expiring CDN URLs**, so online tracks are fetched to disk
  before playback. That costs a wait before the first note and makes every replay instant.

### :app

```
core/model      Song, OnlineTrack, ResolvedStream — the shared vocabulary
core/db         Room: songs, playlists, downloads
core/prefs      DataStore: session token, YouTube cookie, toggles
library/        MediaStore scanner + LibraryRepository (the offline library)
online/         MusicProvider interface; youtube/ is the only implementation
player/         PlaybackService (MediaSessionService) + PlayerConnection
download/       DownloadRepository + DownloadWorker
auth/           Google sign-in, interceptors, SyncRepository
ui/             Compose screens, one package per screen
di/             Hilt modules
```

Two decisions worth knowing about:

**Online tracks hold a placeholder URI.** A queue item for an online track is
`nexus-yt://<videoId>`, never a real stream URL, because real URLs expire within hours.
`YouTubeStreamResolver` (a Media3 `ResolvingDataSource.Resolver`) swaps in a fresh URL at the
moment bytes are requested, so a queue that sat paused overnight still plays.

**Everything online goes through `MusicProvider`.** The player, database and UI never
reference YouTube. Swapping the backend for the official Data API, or adding a second source,
means writing one class and changing one Hilt binding.

## Backend contract

Nexus talks to exactly four endpoints. Audio is never uploaded — only the metadata needed to
rebuild a library on another device.

| Method | Path | Body → Response |
|---|---|---|
| POST | `auth/google` | `{idToken, clientPlatform}` → `{token, userId, email, displayName}` |
| POST | `auth/signout` | — → `{ok, message}` |
| GET | `sync/library` | — → `{updatedAt, songs[], playlists[], favoriteSongIds[]}` |
| PUT | `sync/library` | same shape → `{ok, message}` |

Every request after sign-in carries `Authorization: Bearer <token>`. Your service should
verify the Google ID token against Google's public keys and issue its own session token;
the app deliberately does not treat the Google token as a session.

DTOs are in `auth/api/NexusApi.kt`.

## What works, and what does not

Working:

- Offline library scanned from `MediaStore`, with playlists and favourites
- Background playback, lockscreen and notification controls, Bluetooth and headset keys
- Online search with song/video/album/playlist filters
- Streaming playback of online tracks, resolved lazily
- Music video playback on its own player
- Downloads of audio plus thumbnail, which then appear in the offline library
- Google sign-in and two-way library sync with your backend

Deliberate limits:

- **Video uses muxed streams only.** YouTube serves its best quality as separate video and
  audio tracks that need merging. Nexus picks the best single stream that already contains
  both, so video tops out around 720p. Merging the two is a `MergingMediaSource` away if you
  want 1080p+.
- **No stream cache.** Online playback re-downloads on replay. A Media3 `SimpleCache` would
  fix it.
- **Your private YouTube library needs a cookie.** The extractor makes anonymous requests, so
  it cannot see your own playlists or likes until you paste a Cookie header into Settings.
  Public search and playback need nothing.
- **Downloaded files are app-private** (`filesDir/music`), so other players cannot see them
  and uninstalling removes them. Writing to shared storage via `MediaStore` is a small change.
- **Downloads carry no tags.** The file is the raw stream; title and artist live in Room, not
  in the file's metadata.
- **No tests yet.** The repositories and the provider are the parts worth covering first.

## Legal note

Nexus reads YouTube through the NewPipe extractor. Downloading audio from YouTube is against
YouTube's Terms of Service, and this build is therefore not distributable on Google Play —
it is a sideload. The offline player, the local library, the sync layer and the whole UI are
independent of that choice: `MusicProvider` is one class, and pointing it at the official
YouTube Data API or another licensed source makes the app Play-compatible.

## Licence

Nexus is licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE).

That is not an arbitrary choice: Nexus links
[NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor), which is GPL-3.0, so
any distributed work built on it inherits those terms.

| Component | Licence |
|---|---|
| NewPipeExtractor | GPL-3.0 |
| AndroidX, Media3, Compose Multiplatform | Apache-2.0 |
| OkHttp, Retrofit, kotlinx | Apache-2.0 |
| jaudiotagger | LGPL-2.1 |
| JavaFX / OpenJFX | GPL-2.0 with Classpath Exception |

Lyrics come from [LRCLIB](https://lrclib.net) and cover art from the public iTunes Search
API. Neither is bundled; both are fetched at runtime.

### On YouTube

Nexus reads YouTube through NewPipeExtractor, which is against YouTube's Terms of Service.
This build is therefore not distributable on Google Play and is a sideload. The offline
player, local library, sync layer and the whole UI are independent of that choice:
`MusicProvider` is a single interface, and pointing it at the official YouTube Data API or
another licensed source makes the app Play-compatible.
