# Cathode

<p align="center">
  <img src="fastlane/metadata/android/images/icon.png" width="128" height="128" alt="Cathode Logo" />
</p>

<p align="center">
  <strong>Decentralized, privacy-focused PeerTube client for Android with built-in Tor routing and warm vacuum-tube aesthetics</strong>
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-orange.svg" alt="License: GPLv3"></a>
  <img src="https://img.shields.io/badge/Android-10%2B%20(minSdk%2024)-brightgreen.svg" alt="Android 10+ (minSdk 24)">
  <img src="https://img.shields.io/badge/PeerTube-Fediverse-blue.svg" alt="PeerTube Fediverse">
  <img src="https://img.shields.io/badge/Tor-Protected-purple.svg" alt="Tor Protected">
  <img src="https://img.shields.io/badge/100%25-Free%20%26%20Open%20Source-success.svg" alt="FOSS">
</p>

---

## 💡 About

**Cathode** is a lightweight, privacy-first, and visually expressive Android client for the decentralized **PeerTube** video network (Fediverse). Built from the ground up with zero proprietary dependencies, it contains no Google Play Services, no Firebase, no ads, and no telemetry.

### ✨ Key Features

* 🧅 **Built-in Tor & Leak Protection**: Integrated native Tor stack powered by Guardian Project's `tor-android` and `jtorctl`.
  * Waits for real Tor circuit establishment (`CIRCUIT_ESTABLISHED`) and dynamically binds the active SOCKS port.
  * Routes API calls, image loading (Coil 3), and video streaming (Media3/OkHttp) through the Tor-aware `OkHttpClient`.
  * Blocks local DNS resolution for `.onion`/`.i2p` hosts and all external hostnames while Tor is enabled (`TorSafeDns`) to prevent ISP DNS leaks.
  * Unconditionally routes `.onion` and `.i2p` addresses over SOCKS and includes a built-in Tor exit-IP verification check in Settings.
* 🌐 **Decentralized Fediverse Support**:
  * Connect to any HTTPS PeerTube instance (or HTTP `.onion` / `.i2p` instance; cleartext HTTP on clearnet is blocked via `network_security_config.xml`).
  * Automatic feed and Coil image/disk cache invalidation when switching instances.
  * Explore trending videos, search across instances, browse channels, post/reply/delete comments, rate videos, manage multi-page account subscriptions, local/synced playlists (including *Watch Later*), and local watch history with playback-position resume.
* 🔐 **Local Security & Backup Hygiene**:
  * Account OAuth tokens persisted in Jetpack DataStore are encrypted at rest with 256-bit AES-GCM hardware-backed keys via `AndroidKeyStore`.
  * Sensitive DataStore preferences, Room databases, shared preferences, and Tor state are excluded from Android cloud backups and device transfers.
* 🎨 **Cathode Design System**:
  * Deep graphite palette (`#111114`) paired with warm vacuum-tube glow accents (`#FF8533`), supporting Dark, Light, and System themes.
  * Glassmorphic cards, custom animated bottom navigation bar (`AnimatedNavigationBar`), wave progress scrubbers (`CathodeWaveProgressBar`), and equalizer audio visualizers (`EqualizerVisualizerBar`).
  * In-app localization for **English** (`en`) and **Russian** (`ru`).
* 🎧 **Full Media3 Player Experience**:
  * Hardware-accelerated playback with AndroidX Media3 (`ExoPlayer`) supporting HLS, DASH, and progressive streams.
  * Background audio playback via `PlaybackService` (`MediaSessionService`), Picture-in-Picture (PiP) mode, and playback queue controls.
* 🛡️ **100% Free & Open Source (F-Droid Ready)**: Strict GPLv3 licensing with F-Droid metadata included in [fastlane](fastlane/metadata/android) and [metadata](metadata/dev.taureg.cathode.yml).

---

## 🛠 Tech Stack

* **Language & Build**: Kotlin `2.4.21`, Android Gradle Plugin `9.5.3`, Gradle `9.9.3`, KSP `2.3.14`, custom Gradle convention plugins (`build-logic`)
* **UI & Navigation**: Jetpack Compose (`2026.09.00` BOM), Material 3, Appyx (`1.7.1`) model-driven navigation, Coil 3 (`3.6.3`)
* **Architecture & State**: 16-module clean architecture, Orbit MVI (`12.0.1`), Jetpack AppState Transform (`1.0.0-alpha02`) in `:feature:playlists`, Arrow (`2.3.0` — Core, FX Coroutines, Resilience, Optics), Kotlin Coroutines (`1.11.0`)
* **Dependency Injection**: Dagger Hilt (`2.60.1`)
* **Networking & Serialization**: Ktor (`3.6.1`), Ktorfit (`2.7.5`), OkHttp (`5.5.1`), `kotlinx.serialization` (`1.13.0`)
* **Persistence & Paging**: AndroidX Room (`2.8.5`, schema v13) + Paging 3 (`3.5.3`), Jetpack DataStore Preferences (`1.3.0`)
* **Media Playback**: AndroidX Media3 (`1.11.1` — ExoPlayer, HLS, DASH, Session, UI, OkHttp DataSource)
* **Privacy & Tor**: `info.guardianproject:tor-android` (`0.4.9.17`), `info.guardianproject:jtorctl` (`0.4.5.7`), Timber (`5.0.1`)
* **Testing**: JUnit 4, MockK, Kotest Assertions, Turbine, Orbit Test, Robolectric, Roborazzi

---

## 📦 Project Structure

```text
Cathode/
├── app/                     # Application entry point, DI setup, PlaybackService, PiP & Appyx RootNode
├── tor/                     # TorService lifecycle management, ProxySelector & readiness checks
├── core/
│   ├── common/              # Shared constants, error mapping, URL utilities, dispatcher qualifiers
│   ├── database/            # Room entities, DAOs, migrations & exported schemas
│   ├── designsystem/        # Theme, typography, reusable Compose components & localized strings (en/ru)
│   ├── domain/              # Pure domain models, repository interfaces & use cases (+ testFixtures)
│   ├── network/             # Ktorfit/Ktor PeerTube API, Paging/RemoteMediators, TorSafeDns & interceptors
│   └── settings/            # DataStore settings repository & AndroidKeyStore AES-GCM TokenCipher
├── feature/
│   ├── initialization/      # Cold-start bootstrap & instance routing
│   ├── setup/               # PeerTube instance selection & Tor connection onboarding
│   ├── videolist/           # Home trending feed
│   ├── search/              # Video search & filters
│   ├── videodetails/        # ExoPlayer view, PiP, comments, ratings, queue & related videos
│   ├── playlists/           # Playlists, Watch Later & Watch History (with AppState Transform)
│   ├── channel/             # Channel details & Subscriptions feed
│   └── settings/            # App preferences, OAuth login, Tor IP check & theme/language controls
└── build-logic/             # Gradle convention plugins for library, compose, feature & Hilt modules
```

---

## 🚀 Building from Source

### Requirements

* **JDK 21** (OpenJDK 21 recommended for compiling Android modules; Gradle's toolchain resolver also provisions **JDK 25** to run `:tor` unit tests because `tor-android` bytecode targets Java 24)
* **Android SDK** (`compileSdk = 37`, `compileSdkMinor = 2`, `targetSdk = 37`, `minSdk = 24` — full compatibility with Android 10+)
* Linux, macOS, or Windows

### Commands

```bash
# Clone the repository
git clone https://github.com/mittwerk/Cathode.git
cd Cathode

# Build the debug APK
./gradlew assembleDebug

# Run all unit tests across all modules
./gradlew testDebugUnitTest

# Run Android Lint checks across all modules
./gradlew lintDebug

# Build the R8-minified release APK (signed if keystore is configured, otherwise unsigned)
./gradlew assembleRelease
```

Generated APKs are placed at:
* `app/build/outputs/apk/debug/app-debug.apk`
* `app/build/outputs/apk/release/app-release.apk` (or `app-release-unsigned.apk` when no signing config is provided)

### Release Signing (Optional)

Copy [`keystore.properties.example`](keystore.properties.example) to `keystore.properties` (git-ignored) and fill in your keystore path, alias, and passwords, or pass them via environment variables (`KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). If omitted, `assembleRelease` produces an unsigned APK.

---

## 📜 License

Cathode is free software licensed under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`). See [LICENSE](LICENSE) for the full license text.
