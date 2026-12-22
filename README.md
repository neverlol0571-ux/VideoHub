# VideoHub

Local-first video platform for Android. The POCO phone is the host; the Android app manages the local server and embeds the viewer site.

## Current foundation

- Android app shell (Kotlin + Jetpack Compose)
- User-started foreground service
- Ktor CIO HTTP server on port 8787
- Embedded responsive landing page
- Dashboard with server state, local/LAN addresses and logs
- SQLite-backed video metadata catalog
- JSON API for listing and registering video metadata
- GitHub Actions workflow for building a debug APK

## Local endpoints

- Viewer: `http://127.0.0.1:8787/`
- Health: `http://127.0.0.1:8787/health`
- Video catalog: `GET http://127.0.0.1:8787/api/v1/videos`
- Add metadata: `POST /api/v1/videos?title=...&description=...`

The metadata endpoint does not upload media files yet. Resumable, quota-checked media upload and playback are the next media milestone.

## Build

The GitHub Actions workflow runs `gradle assembleDebug` with JDK 17 and Gradle 8.11.1. Open the project in Android Studio with Android SDK 35 for local development.

## Public access

A public URL must only be displayed after a real tunnel starts and its URL passes a health check. Free tunnel URLs can rotate and have usage limits. The phone must remain powered, online and allowed to run the foreground service; a powered-off phone cannot host the site.

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/ROADMAP.md](docs/ROADMAP.md).
