# Publishing Kiseki to F-Droid

This repository is configured to meet F-Droid's FOSS inclusion and Fastlane metadata requirements.

## Folder Structure

- `LICENSE`: `GPL-3.0-only` license at repository root.
- `fastlane/metadata/android/en-US/`: Storefront text, icon (`512x512`), feature graphic (`1024x500`), release changelog (`changelogs/<versionCode>.txt`), and `phoneScreenshots/`.
- `fdroid/kiseki.imdarkshadow.app.yml`: Draft metadata recipe for submitting a merge request to [`fdroiddata`](https://gitlab.com/fdroid/fdroiddata).

## Build Configuration Notes

- `app/build.gradle`:
  - `applicationId`: `kiseki.imdarkshadow.app`
  - `dependenciesInfo.includeInApk = false` and `includeInBundle = false` (prevents AGP from embedding Google dependency metadata blobs).
  - Release builds omit hardcoded keystores so F-Droid can sign with its release key (or verify reproducible builds later).
  - All dependencies are FOSS from Maven Central / Google Maven (no Play Services, Firebase, or closed-source SDKs).

## Pre-Submission Checklist

1. **Stabilize the release commit** and bump `versionCode` / `versionName` in `app/build.gradle` + matching `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` when ready.
2. **Tag the release** cleanly on GitHub:
   ```sh
   git tag -a v0.1.0 -m "Release 0.1.0"
   git push origin v0.1.0
   ```
3. **Verify clean release build locally**:
   ```sh
   ./gradlew clean test assembleRelease lintDebug
   ```
4. **(Optional) Verify with `fdroidserver`**:
   If you install `fdroidserver`, run:
   ```sh
   fdroid lint kiseki.imdarkshadow.app
   fdroid build -v -l kiseki.imdarkshadow.app
   ```
5. **Submit to F-Droid**:
   Fork [`gitlab.com/fdroid/fdroiddata`](https://gitlab.com/fdroid/fdroiddata), copy `fdroid/kiseki.imdarkshadow.app.yml` to `metadata/kiseki.imdarkshadow.app.yml`, update the `commit:` field if needed, and open a Merge Request following F-Droid's RFP / inclusion policy.
