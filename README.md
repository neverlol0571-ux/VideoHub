# VideoHub

Local-first video platform for Android. The Android app manages the on-device server and embeds the viewer site; uploaded media stays in the app's private storage.

## Current foundation

- Kotlin + Jetpack Compose Android app and foreground server service
- Ktor CIO HTTP server on port 8787
- Responsive web viewer, upload form, catalogue and playback cards
- SQLite video catalogue with duration, dimensions and automatic Shorts classification
- Key-protected direct and resumable uploads (up to 1 GiB per file)
- Generated JPEG posters and authenticated custom poster uploads
- Authenticated title/description editing, category assignment and video deletion
- Catalogue search across titles, descriptions and categories, plus category filters
- Local creator channel profile with editable name/description and stable handle
- Public creator application form and admin-key-protected approval/rejection queue
- Video-to-channel ownership field with migration for existing catalogue entries
- HTTP byte-range support for seeking and partial playback
- GitHub Actions debug APK workflow

## Local endpoints

- Viewer: `http://127.0.0.1:8787/`
- Health: `GET /health`
- Catalogue: `GET /api/v1/videos`
- Playback: `GET /api/v1/videos/{id}/file`
- Poster: `GET /api/v1/videos/{id}/thumbnail`

## Uploads and editing

The device-local admin key is shown in the Android dashboard; keep it private. The web uploader sends resumable 4 MiB chunks, tracks progress and retries failed requests. Accepted formats are MP4, WebM, QuickTime and Matroska. Files are stored under app-private storage with generated filenames. Video title, description and category can be edited in the web catalogue. Search covers titles, descriptions and categories; category filters are available alongside Shorts/long-video filters. Supported categories are Games, Technology, Learning, Entertainment, Music, Sport, News and Other (shown in Russian in the UI). Custom JPEG, PNG or WebP posters (up to 5 MiB) are converted to optimized JPEG files.

## Video metadata

After upload, Android attempts to read duration and display dimensions. Portrait videos with an aspect ratio of at least 1.2 and duration up to 180 seconds are classified as Shorts. This is an automatic feed classification heuristic, not a guarantee of eligibility on any external platform. If metadata extraction fails, the video remains in the regular feed.

## Build

GitHub Actions runs `gradle assembleDebug` with JDK 17 and Gradle 8.11.1. Open the project in Android Studio with Android SDK 35 for local development.

## Public access

A public URL must only be displayed after a real tunnel starts and its URL passes a health check. Free tunnel URLs can rotate and have usage limits. The phone must remain powered, online and allowed to run the foreground service; a powered-off phone cannot host the site.

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/ROADMAP.md](docs/ROADMAP.md).
