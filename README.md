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
- Key-protected resumable chunk uploads with retry/resume support
- Automatic JPEG thumbnail extraction and thumbnail API
- HTTP byte-range support for efficient playback and seeking
- GitHub Actions workflow for building a debug APK

## Local endpoints

- Viewer: `http://127.0.0.1:8787/`
- Health: `http://127.0.0.1:8787/health`
- Video catalog: `GET http://127.0.0.1:8787/api/v1/videos`
- Video playback: `GET /api/v1/videos/{id}/file`
- Add metadata: `POST /api/v1/videos?title=...&description=...`

### Upload API (raw video body)

The device-local admin key is shown in the Android server dashboard. Keep it private. Both upload flows require this key. The direct raw-body endpoint accepts MP4, WebM, QuickTime and Matroska files up to 1 GiB. The web page uses resumable uploads in 4 MiB chunks, displays progress and retries failed chunks. Completed videos are stored in app-private storage and receive an automatically extracted JPEG poster when extraction succeeds. Playback supports HTTP byte ranges for seeking and partial delivery.

```bash
curl -X POST "http://127.0.0.1:8787/api/v1/uploads?title=Sample&description=Test" \
  -H "X-VideoHub-Key: YOUR_DEVICE_KEY" \
  -H "Content-Type: video/mp4" \
  --data-binary "@sample.mp4"
```

Accepted MIME types: MP4, WebM, QuickTime and Matroska. Uploads are stored in the app's private files directory and registered in SQLite. This first upload path is not resumable yet; resumable sessions, playback/streaming, thumbnail extraction and richer quota management remain upcoming work.

## Build

The GitHub Actions workflow runs `gradle assembleDebug` with JDK 17 and Gradle 8.11.1. Open the project in Android Studio with Android SDK 35 for local development.

## Public access

A public URL must only be displayed after a real tunnel starts and its URL passes a health check. Free tunnel URLs can rotate and have usage limits. The phone must remain powered, online and allowed to run the foreground service; a powered-off phone cannot host the site.

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/ROADMAP.md](docs/ROADMAP.md).
