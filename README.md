# VidMax BD

Native Android foundation for a video and music discovery, playback and authorized-download app.

## Project details
- Application ID: `bd.vidmax.app`
- Kotlin + Jetpack Compose + Material 3
- Minimum Android: API 23
- Compile/Target SDK: 35
- JDK: 17
- Gradle: 8.11.1

## Build
With Android SDK installed and Gradle 8.11.1 available:

```bash
gradle --no-daemon assembleDebug
```

APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## GitHub Actions
Push to `main` or `master`, or run the workflow manually. The debug APK is uploaded as an Actions artifact.

## Current scope
Phase 1 foundation only: app shell, theme, navigation and placeholder screens. Search, playback, source adapters and download functionality are planned for later phases.

Only integrate sources that permit the relevant search, playback and download operations. Do not bypass DRM or platform restrictions.
