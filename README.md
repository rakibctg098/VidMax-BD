# VidMax BD

Native Android app for media discovery and **authorized downloads**.

## Project details
- Application ID: `bd.vidmax.app`
- Kotlin + Jetpack Compose + Material 3
- Minimum Android: API 23
- Compile/Target SDK: 35
- JDK: 17
- Gradle: 8.11.1
- Current app version: 1.5.0 (versionCode 5)

## Build
With Android SDK installed and Gradle 8.11.1 available:

```bash
gradle --no-daemon assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

## GitHub Actions
Push to `main` or `master`, or run the Android Debug APK workflow manually. The workflow uploads the debug APK as an Actions artifact.

## Current capabilities
- Search Apple iTunes music, public Internet Archive records, and a user-configured HTTPS media catalog.
- Downloads are enabled only when a source explicitly sets `downloadable: true` and supplies a valid HTTPS `downloadUrl`.
- New authorized direct-file downloads use WorkManager with a foreground notification, progress reporting, pause/resume, HTTP Range resume when supported by the server, and retry on transient I/O errors.
- Existing Android DownloadManager history is retained as legacy entries.
- Completed files are stored in the app-specific Downloads/VidMaxBD folder and opened through Android FileProvider.

## Current download limits
- This integration step handles direct HTTPS file URLs. HLS `.m3u8` playlists, encrypted streams, DRM-protected media, arbitrary webpage extraction, and separate audio/video stream merging are not enabled.
- Pause/resume depends on the server supporting HTTP byte ranges. If a server ignores a Range request, the worker restarts that file from the beginning to avoid corrupt output.
- Download access is not inferred from search results: a source must explicitly authorize the download.

## QuickTube review and licensing
QuickTube was reviewed as an architectural reference. Its repository declares GNU GPL-3.0. No QuickTube source files have been copied into VidMax BD in this integration step. Direct reuse or modification of its GPL-covered code in a distributed app would require GPL compliance and appropriate source-code/license notices.

Only integrate sources that permit the relevant search, playback and download operations. Do not bypass DRM or platform restrictions.
