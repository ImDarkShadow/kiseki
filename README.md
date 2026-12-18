# Kiseki (軌跡)

![Kiseki Feature Graphic](fastlane/metadata/android/en-US/images/featureGraphic.png)

[![License: GPL-3.0-only](https://img.shields.io/badge/License-GPL--3.0--only-blue.svg)](LICENSE)
[![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-green.svg)](app/build.gradle)
[![Kotlin & Jetpack Compose](https://img.shields.io/badge/Built%20with-Kotlin%20%26%20Compose-7F52FF.svg)](build.gradle)

**Kiseki (軌跡)** is an offline, encrypted personal journal and mood tracker for Android built natively with Kotlin and Jetpack Compose. Your entries, moods, tags, photos, and videos remain encrypted on your device with no accounts, analytics, cloud sync, or internet permission in release builds.

> **Status:** Active early development (pre-1.0, currently `0.1.0`). Keep regular `.kvault` backups of important entries before upgrading early versions.

---

## Screenshots

| Home | Editor | Storyline | Year in Pixels | Settings |
| :---: | :---: | :---: | :---: | :---: |
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01_home.png" width="180" alt="Home screen" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02_editor.png" width="180" alt="Markdown editor screen" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03_storyline.png" width="180" alt="Storyline timeline screen" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/04_pixels.png" width="180" alt="Year in Pixels mood grid" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/05_settings.png" width="180" alt="Settings screen" /> |

---

## Features

- **Offline Encrypted Vault:** SQLCipher (`AES-256`) SQLite database unlocked with a master password derived via Argon2id.
- **Encrypted Media Attachments:** Photos and videos attached from camera or gallery are encrypted at rest on disk before storage and decrypted only on demand in memory/cache.
- **Biometric Unlock & Auto-Lock:** Optional Strong biometric unlock (`BiometricPrompt`) backed by Android Keystore, plus configurable background lock timeout and manual vault lock.
- **Markdown Journal Editor:** Live inline formatting and preview mode for bold, italic, strikethrough, blockquotes, bullet lists, and horizontal rules, along with tags and per-entry mood assignment.
- **Mood Tracking & Year in Pixels:** Track daily moods across 5 levels (`Excellent`, `Good`, `Neutral`, `Bad`, `Awful`) and visualize entire years on high-performance Canvas grids (both Monthly and Continuous layouts) with day preview sheets.
- **Storyline & Day View:** Chronological memory feed grouped by year and month, plus day-by-day entry navigation.
- **Full-Text Search:** Instant offline SQLite FTS5 search across titles, bodies, and tags (supports English, Bengali, Hindi, and prefix matching) alongside tag filtering.
- **Export & Portable Backups:** Export and restore password-encrypted `.kvault` backup archives, or export entries to Markdown (`.md`) and JSON (`.json`).
- **Themes & Typography:** Light, Dark, and System Default themes with selectable Sans-Serif, Serif, and Monospace diary fonts.

---

## Security & Cryptography

Kiseki is designed for offline, on-device storage with zero network transmission in release builds:

| Component | Implementation |
| --- | --- |
| **Password KDF** | Argon2id v1.3 (`Bouncy Castle`), `64 MB` memory (`65536 KB`), `3` iterations, `4` threads, 32-byte salt, 256-bit key |
| **Database** | `SQLCipher` (`net.zetetic:sqlcipher-android`) encrypted SQLite with `FTS5` search index |
| **Media & Payloads** | Streaming `AES-256-CBC` + `HMAC-SHA256` (`MAGIC(4) \|\| IV(16) \|\| HMAC(32) \|\| ciphertext`) |
| **Biometric Key Wrap** | Android Keystore (`AES/GCM/NoPadding`) gated by `BIOMETRIC_STRONG` |
| **System Backups** | `android:allowBackup="false"` with explicit `backup_rules.xml` & `data_extraction_rules.xml` excluding vault data from cloud backup and device-to-device transfer |
| **Network** | `android:usesCleartextTraffic="false"` and no `INTERNET` permission in the merged release manifest |

---

## Permissions

- **`CAMERA`** *(optional, runtime)*: Used only when capturing photos directly inside the journal editor.
- **`USE_BIOMETRIC` / `USE_FINGERPRINT`** *(optional)*: Used only when enabling fingerprint / strong biometric vault unlock in Settings.

---

## Project Structure

```text
app/src/main/java/com/kiseki/app/
├── data/
│   ├── backup/        # .kvault encrypted archive export/import, Markdown & JSON export
│   ├── crypto/        # CryptoEngine (Argon2id, AES-CBC+HMAC), BiometricLockManager, SessionKeyHolder
│   ├── db/            # SQLCipher DatabaseManager, schema, FTS5 triggers & indexes
│   ├── repository/    # Journal, Mood, DailySummary, Media repositories
│   └── storage/       # Scoped vault/media filesystem storage & temp cache hygiene
├── domain/model/      # Models and cryptographic/mood constants
├── ui/
│   ├── components/    # Shared UI components, MoodSelector, MarkdownView, DecryptedMediaView
│   ├── navigation/    # Compose navigation & lock-state gating
│   ├── screens/       # Auth, Home, Storyline, YearInPixels, Search, DayView, Editor, Settings
│   ├── theme/         # Obsidian/Paper Material 3 color schemes & typography
│   └── viewmodel/     # VaultViewModel state management
└── util/              # MarkdownFormatter, DateUtils, StreakHelper, QuotesManager, TextUtils

fastlane/              # F-Droid / Fastlane storefront text, graphics, changelogs & screenshots
fdroid/                # Draft F-Droid build recipe & submission notes
```

---

## Building from Source

### Requirements

- **JDK 21**
- **Android SDK** (`compileSdk 36`, `minSdk 24`, `targetSdk 36`)
- **Gradle `8.14.2`** (included via `./gradlew`)

### Commands

```sh
# Clone the repository
git clone https://github.com/ImDarkShadow/kiseki.git
cd kiseki

# Run unit tests, debug APK build, and Android Lint
./gradlew test assembleDebug lintDebug

# Build unsigned release APK (used for F-Droid reproducible/source builds)
./gradlew assembleRelease
```

The unsigned release APK is output to `app/build/outputs/apk/release/app-release-unsigned.apk`. To install directly on a phone for testing, install `app/build/outputs/apk/debug/app-debug.apk` or sign the release APK with `apksigner`.

---

## F-Droid

- Storefront metadata, icon (`512×512`), feature graphic (`1024×500`), changelogs, and screenshots are maintained in [fastlane/metadata/android/en-US](fastlane/metadata/android/en-US).
- Build metadata recipe (`kiseki.imdarkshadow.app`) is tracked in [fdroid/kiseki.imdarkshadow.app.yml](fdroid/kiseki.imdarkshadow.app.yml) with notes in [fdroid/README.md](fdroid/README.md).
- Release APKs exclude Google Play Services dependency metadata blocks (`dependenciesInfo { includeInApk = false; includeInBundle = false }`).

---

## Contributing

Bug reports, security reviews, and pull requests are welcome at [github.com/ImDarkShadow/kiseki/issues](https://github.com/ImDarkShadow/kiseki/issues). Please ensure `./gradlew test lintDebug` passes before submitting changes.

---

## License

Licensed under the [GNU General Public License v3.0](LICENSE) (`GPL-3.0-only`).
