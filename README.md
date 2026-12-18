# Kiseki (軌跡)

An offline-first, encrypted personal journal and mood tracker built natively for Android with Kotlin and Jetpack Compose.

> **Status:** Early active development (pre-1.0). Features are working locally while ongoing UI and stability refinements continue.

## Features

- **Encrypted Vault**: Local SQLCipher (`AES-256`) database keyed via Argon2id (`Bouncy Castle`).
- **Encrypted Media Attachments**: Photos and videos stored encrypted on disk with `AES-256-CBC` and `HMAC-SHA256` authentication.
- **Optional Biometric Lock**: Fingerprint / device credential unlock plus configurable background auto-lock timeout.
- **Markdown Editor**: Live inline styling and preview for bold, italic, strikethrough, blockquotes, and bullet lists.
- **Mood & Year in Pixels**: Daily mood tracking with continuous and monthly pixel grid visualizations and streak stats.
- **Storyline & Archive**: Chronological timeline view, per-day memory browser, and SQLite FTS5 full-text and tag search.
- **Zero Network Access**: No analytics, telemetry, cloud sync, or internet permission.
- **Portable Backups**: Export and import encrypted `.kvault` vault archives.

## Building from Source

### Requirements

- JDK 21
- Android SDK (API 36)

### Commands

```sh
# Run unit tests and debug APK build
./gradlew test assembleDebug

# Build unsigned release APK (used for F-Droid)
./gradlew assembleRelease
```

## F-Droid Structure

- `fastlane/metadata/android/en-US/`: Storefront descriptions, changelogs, icon, feature graphic, and screenshots.
- `fdroid/kiseki.imdarkshadow.app.yml`: Draft F-Droid metadata recipe (`kiseki.imdarkshadow.app`). See [fdroid/README.md](fdroid/README.md) for pre-submission steps.

## License

Licensed under the [GNU General Public License v3.0](LICENSE) (`GPL-3.0-only`).
