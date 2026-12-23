# VideoHub architecture

## Device-first model

The Android phone is the origin host. The Compose app operates a foreground service that owns the Ktor CIO HTTP server on port 8787.

```text
VideoHub Android app
  ├─ Compose operator dashboard
  ├─ Foreground ServerService
  │    └─ Ktor CIO :8787
  │         ├─ /                         embedded web UI
  │         ├─ /health                   health check
  │         ├─ /api/v1/videos            SQLite catalogue
  │         ├─ /api/v1/videos/{id}/file  byte-range media playback
  │         ├─ /api/v1/videos/{id}/thumbnail
  │         └─ /api/v1/uploads           authenticated direct/resumable upload
  └─ Public tunnel adapter (planned; verified state only)
       └─ public HTTPS URL
```

## Media metadata and classification

On upload completion, Android's MediaMetadataRetriever attempts to extract duration, encoded dimensions and rotation. Rotation is applied to the stored display dimensions. A portrait video (height/width >= 1.2) with duration <= 180 seconds is marked as a Short. Missing or unsupported metadata is stored as zero/false and does not prevent the media file from being saved.

## Playback

Ktor's PartialContent plugin is installed globally. The media route serves the private file and preserves its MIME type; byte-range requests allow clients to seek and fetch portions of a video. This does not yet create transcoded renditions or adaptive HLS/DASH streams.

## Public URL contract

Never display a guessed or stale URL as online. Mark a URL active only after provider process start, URL extraction, successful HTTP health check against /health, and process liveness confirmation. Free tunnel URLs can rotate and have usage limits. A powered-off phone cannot serve content.

## Security

- Upload and delete operations require a device-generated 256-bit admin key.
- Validate upload metadata, MIME types, declared size and available disk space.
- Store uploaded media in app-private storage using generated filenames.
- Never expose admin controls publicly without authentication and rate limiting.
- Keep secrets out of Git and logs.
