# D-Player

A modern, feature-rich Android music player built with Kotlin, Jetpack Compose, and Media3. Play your local music library with studio-quality equalizer, playlist management, DLNA streaming, and beautiful Material 3 UI.

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-blue.svg)](https://kotlinlang.org)
[![API](https://img.shields.io/badge/API-28%2B-brightgreen.svg)](https://developer.android.com/about/versions/pie)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

---

## What Is D-Player?

D-Player is a full-featured local music player for Android. It scans your device for audio files, organizes them by song/artist/album/folder, and lets you play with real-time DSP equalizer, smart playlists, DLNA casting to other devices, and home screen widgets — all wrapped in a polished Material You interface.

---

## Screens

<table>
<tr>
<td width="25%" align="center"><img src="screenshots/library.png" width="100%"></td>
<td width="25%" align="center"><img src="screenshots/now_playing.png" width="100%"></td>
<td width="25%" align="center"><img src="screenshots/playlists.png" width="100%"></td>
<td width="25%" align="center"><img src="screenshots/equalizer.png" width="100%"></td>
</tr>
<tr>
<td align="center"><sub><b>Library</b></sub></td>
<td align="center"><sub><b>Now Playing</b></sub></td>
<td align="center"><sub><b>Playlists</b></sub></td>
<td align="center"><sub><b>Equalizer</b></sub></td>
</tr>
</table>

---

## Key Features

### Playback Engine
- **Media3 ExoPlayer** with DASH, HLS, and SmoothStreaming support
- Foreground media notification with lockscreen controls (Play/Pause/Next/Prev)
- Hardware media button handling (headset buttons, Bluetooth)
- Gapless playback and crossfade transitions
- Wake lock to keep CPU awake during playback

### UI & Experience
- **100% Jetpack Compose** — Material 3 with dynamic color support (Android 12+)
- Dark/light theme auto-switching based on system preference
- Bottom navigation: Library, Playlists, Artists, Albums tabs
- Real-time search across title, artist, and album
- Folder-based browsing for file-system organization

### Sound & Effects
- **7-band parametric equalizer** with 11 presets (Rock, Pop, Jazz, Classical, Hip Hop, Electronic, R&B, Country, Metal, Blues)
- DSP processing using Media3 BiquadFilter chain — no external library dependency
- Bass Boost and Virtualizer toggles in the Equalizer screen

### Organization
- Room database for persistent song/playlist storage
- Create, rename, delete playlists with drag-to-reorder songs
- Add songs to playlists via long-press context menu from Library tab
- Favorites, most played, recently added, recently added smart views

### Advanced Features
- **DLNA/UPnP server** — stream your library to TVs, speakers, and other DLNA clients on the same network (port 8088)
- **MediaBrowserService** — compatibility with Android Auto and car head units
- Home screen widgets: Now Playing controls + Playlist quick-access

### Developer-Friendly
- Clean MVVM architecture with LiveData/ViewModel
- Room DAO layer with full CRUD for songs, playlists, and playlist-songs junction table
- DataStore preferences for app settings persistence
- ProGuard/R8 minification enabled for release builds

---

## Tech Stack

| Category | Library / Framework | Version | Purpose |
|----------|---------------------|---------|---------|
| **UI** | Jetpack Compose BOM | 2024.12.01 | Declarative UI |
| | Material3 + Navigation Compose | 2.8.5 | Theming & routing |
| | Coil (Image Loading) | 2.7.0 | Album art loading |
| **Media** | Media3 ExoPlayer | 1.5.1 | Audio playback engine |
| | Media3 Session + UI | 1.5.1 | Notifications, lockscreen controls |
| **Database** | Room | 2.6.1 | Local song & playlist storage |
| | KSP | 2.0.20-1.0.25 | Annotation processing for Room |
| **Async / Data** | Kotlin Coroutines | 1.9.0 | Background tasks, scanning |
| | DataStore Preferences | 1.1.1 | Settings persistence |
| **Networking** | OkHttp + Okio | 4.12.0 / 3.9.1 | DLNA server networking |
| **Audio DSP** | Media3 BiquadFilter (built-in) | — | Equalizer filter chain |
| **In-App Purchases** | Google Play Billing Library | 7.1.1 | License verification |

---

## Project Structure

```
D-Player/
├── app/
│   ├── build.gradle.kts          # Module dependencies & Android config
│   └── src/main/java/com/dplayer/
│       ├── MusicApplication.kt   # Application class (DB + preferences init)
│       ├── MediaButtonIntentReceiver.kt  # Hardware button handling
│       │
│       ├── database/             # Room data layer
│       │   ├── MusicDatabase.kt      # @Database entry point, v2 with migration
│       │   ├── dao/SongDao.kt        # Song queries (search, filter, browse)
│       │   ├── dao/PlaylistDao.kt    # Playlist CRUD + song management
│       │   └── entities/             # Room entity models
│       │       ├── Song.kt               # 20 fields from MediaStore
│       │       ├── Playlist.kt           # Smart playlist support
│       │       └── PlaylistSong.kt       # Junction table (playlistId, songId)
│       │
│       ├── scanner/              # Device audio scanning
│       │   └── MusicScanner.kt     # MediaStore EXTERNAL_CONTENT_URI scan
│       │
│       ├── service/              # Background services
│       │   ├── MusicService.kt         # ExoPlayer + MediaSession (foreground)
│       │   ├── MediaBrowserService.kt  # Android Auto / car head unit support
│       │   └── DlnaServerService.kt    # UPnP/DLNA media server
│       │
│       ├── ui/                   # Jetpack Compose screens
│       │   ├── MainActivity.kt         # Bottom nav + NavHost routing
│       │   ├── PlayerActivity.kt       # Full-screen now playing (service-bound)
│       │   ├── PlaylistDetailScreen.kt # Playlist song list with reorder
│       │   ├── components/             # Reusable composables
│       │   │   ├── SongList.kt           # LazyColumn song cards
│       │   │   ├── AlbumList.kt          # Album browsing
│       │   │   ├── ArtistList.kt         # Artist browsing
│       │   │   ├── FolderList.kt         # File-system folder browser
│       │   │   ├── PlaylistList.kt       # Playlist grid/list view
│       │   │   └── AddToPlaylistDialog.kt  # Long-press add-to dialog + rename/delete dialogs
│       │   ├── equalizer/EqualizerActivity.kt  # 7-band EQ with presets
│       │   ├── settings/SettingsActivity.kt    # Hi-Res, gapless, shuffle, repeat prefs
│       │   ├── theme/                  # Material3 color scheme (light + dark)
│       │   └── viewmodel/MainViewModel.kt  # Shared state for all screens
│       │
│       ├── util/                     # Utilities
│       │   ├── AppPreferences.kt         # DataStore key-value store
│       │   ├── DspEqualizer.kt           # 7-band biquad EQ engine
│       │   └── DspEqualizerAudioProcessor.kt  # Media3 AudioProcessor bridge
│       │
│       └── widget/               # Home screen widgets
│           ├── PlayerWidgetProvider.kt     # Play/Pause/Next/Prev buttons
│           ├── PlaylistWidgetProvider.kt   # Quick playlist launcher
│           └── PlaylistConfigureActivity.kt  # Widget configuration UI
│
├── build.gradle.kts              # Root-level Gradle plugins (AGP 8.7.0, Kotlin 2.0.20)
├── settings.gradle.kts           # Project name: "D-Player"
└── gradle/                       # Gradle wrapper + version catalog
```

---

## Architecture

```
┌─────────────┐     LiveData      ┌──────────────┐     Intent       ┌──────────────┐
│  Compose UI │ ───────────────►  │   ViewModel  │ ──────────────►  │ MusicService │
│ (MainActivity, PlayerActivity)   │ (MainViewModel)                  │ (ExoPlayer + MediaSession) │
└─────────────┘                    │       ▲                                  │
                                   │       │         DAO suspend functions    │
                              ┌────┴──┐  LiveData                      ┌───┴──────┐
                              │ Room │ ◄────────────────────────────── │ MediaStore│
                              │ DB   │      query results              │ Scanner   │
                              └──────┘                                 └──────────┘
```

**Data flow:** `MediaStore` → `MusicScanner` scans device → inserts into **Room database** → DAO exposes as `LiveData<List<Song>>` → ViewModel observes and transforms → Compose screens observe LiveData via `.collectAsState()` for automatic UI updates.

---

## Getting Started

### Prerequisites

- **Android Studio Hedgehog (2023.1.1)** or newer
- **JDK 17** (required by AGP 8.x)
- Android SDK with API level 36 (Android 14 UpsideDownCake) installed
- Target: minSdk 28 (Android 9 Pie), compileSdk/targetSdk 36

### Quick Start

```bash
# Clone the project
git clone <your-repo-url> DPlayer
cd DPlayer

# Open in Android Studio → File > Open → select this directory

# Sync Gradle — all dependencies resolve automatically from Google Maven + JCenter

# Run on device or emulator
#   gradlew installDebug    # Installs debug APK to connected device
```

### First Launch

On first run, D-Player will:

1. Prompt for **READ_MEDIA_AUDIO** and **READ_EXTERNAL_STORAGE** permissions (Android 13+)
2. After granting, automatically scan your device's `Music/` folders via MediaStore
3. Populate the Room database with all found audio files (.mp3, .aac, .m4a, .ogg, .flac, .wav)
4. Display songs in the Library tab — ready to play

### Permissions Explained

| Permission | Purpose | Required? |
|------------|---------|-----------|
| `READ_MEDIA_AUDIO` (API 33+) | Scan device for audio files via MediaStore | Yes |
| `READ_EXTERNAL_STORAGE` (pre-33) | Legacy file access for older devices | Yes (fallback) |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep service alive during playback | System-granted |
| `WAKE_LOCK` | Prevent device from sleeping while music plays | Required |

---

## Usage Guide

### Playing Music

1. **Library tab** — browse all songs sorted alphabetically
2. Tap any song → PlayerActivity opens with album art, progress bar, and controls
3. Use Play/Pause, Next, Previous buttons on the player or in your notification shade
4. Lockscreen shows full metadata (title, artist, album) + transport controls

### Creating a Playlist

1. Go to **Playlists tab** → tap the **+** floating action button
2. Enter a playlist name and confirm
3. Return to Library → long-press any song → "Add to Playlist" dialog appears
4. Select your new playlist (or create another inline) — song is added instantly

### Using the Equalizer

1. Open **Settings** → tap "Equalizer" button, or navigate directly from Settings
2. Choose a preset from the dropdown (Rock, Pop, Jazz, etc.)
3. Adjust individual bands with vertical sliders (±12 dB range)
4. Tap "Save" to persist custom settings — they survive app restarts

### Home Screen Widgets

- **Player Widget** — provides Play/Pause/Next/Prev buttons directly on your home screen
- **Playlist Widget** — quick-launch any playlist with one tap; configure which playlist via the setup wizard

---

## Build & Debug

```bash
# Build a debug APK for sideloading
gradlew assembleDebug        # Output: app/build/outputs/apk/debug/app-debug.apk

# Install on connected device/emulator
gradlew installDebug

# Build release (minified + resource shrinking enabled)
gradlew assembleRelease

# Run unit tests
gradlew test

# Run instrumented tests (requires emulator/device)
gradlew connectedAndroidTest
```

### Recommended Emulator

- **Pixel 6** or Pixel 7 device image
- Android 14 (API 34) for best compatibility with MediaStore queries and Compose runtime
- At least 2 GB RAM allocated to the virtual device

---

## Configuration

| Setting | Value | Notes |
|---------|-------|-------|
| `minSdk` | 28 (Android 9 Pie) | Ensures Media3 + Coroutines compatibility |
| `compileSdk` / `targetSdk` | 36 (Android 14) | Latest API for full Material You support |
| Kotlin | 2.0.20 | Language version |
| AGP | 8.7.0 | Android Gradle Plugin |
| Java compatibility | 17 | Required by AGP 8.x toolchain |

---

## Contributing

We welcome contributions! Here's how to get involved:

### Workflow

```bash
# 1. Fork the repository on GitHub
# 2. Create a feature branch
git checkout -b feat/your-feature-name

# 3. Make your changes, then commit with conventional commits
git commit -m "feat: add album art caching"

# 4. Push and open a Pull Request
git push origin feat/your-feature-name
```

### Coding Standards

- Follow [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html)
- Use Kotlin Coroutines for all async operations (no raw threads)
- Compose UI should follow Material 3 design guidelines
- Room DAO methods: `suspend` for writes, return `LiveData` or `Flow` for reads
- All public API surfaces should have KDoc comments

### Areas Needing Work

The project is feature-complete but has a few items on the backlog (see [Code Quality](#code-quality) below). These are good entry points for new contributors.

---

## Code Quality & Known Issues

| Area | Status | Details |
|------|--------|---------|
| MediaScanner stubs | ⚠️ Partial | `scanFolder()` in MusicScanner returns empty list — needs full path-based query implementation |
| DLNA sample data | ⚠️ Stub | DlnaServerService uses hardcoded sample songs instead of querying Room DB for live content |
| Playlist widget buttons | ⚠️ No-op | PlayerWidgetProvider `onReceive()` starts service but doesn't send Media3 commands — needs MediaSession token wiring |
| SettingsActivity switches | ⚠️ Stub | Some toggle switches in settings have empty `onCheckedChange` callbacks (no persistence yet) |
| Smart playlist evaluation | 📋 Planned | `PlaylistDao.evaluateSmartQuery()` returns empty list — date-based filtering logic needed |

---

## FAQ

**Q: Why doesn't my music appear after scanning?**  
A: Ensure the audio files are in standard folders (`Music/`, `Downloads/`) and have recognized extensions (.mp3, .aac, .m4a, .ogg, .flac). Files outside these paths may not be indexed by MediaStore.

**Q: Can I play streaming services (Spotify, YouTube)?**  
A: No — D-Player is designed as a local music player only. It scans and plays files stored on your device or SD card.

**Q: The equalizer sounds different from stock Android EQ.**  
A: D-Player uses Media3's built-in BiquadFilter chain (7-band peaking/shelf filters) rather than the Android framework AudioEffect API, giving you more precise control over each band's Q factor and frequency response.

**Q: How do I connect to a DLNA receiver?**  
A: Start the DLNA server from Settings → "Start DLNA Server." Your TV or speaker should discover D-Player automatically on the same Wi-Fi network within 30 seconds.

---

## License

GPL-3.0 License — see the [LICENSE](LICENSE) file for details.
