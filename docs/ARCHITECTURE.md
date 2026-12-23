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
         ├─ /api/v1/channels          creator channel directory
         ├─ /api/v1/channels/{id}     public channel profile
         ├─ PUT /api/v1/channels/me   authenticated owner profile update
  │         ├─ /api/v1/videos/{id}/file  byte-range media playback
  │         ├─ /api/v1/videos/{id}/thumbnail
  │         ├─ PUT /api/v1/videos/{id}   authenticated metadata editing
  │         ├─ POST /api/v1/videos/{id}/thumbnail authenticated poster update
  │         └─ /api/v1/uploads           authenticated direct/resumable upload
  └─ Public tunnel adapter (planned; verified state only)
       └─ public HTTPS URL
```

## Media metadata and classification

On upload completion, Android's MediaMetadataRetriever attempts to extract duration, encoded dimensions and rotation. Rotation is applied to the stored display dimensions. A portrait video (height/width >= 1.2) with duration <= 180 seconds is marked as a Short. Missing or unsupported metadata is stored as zero/false and does not prevent the media file from being saved.

## Categories and catalogue search

SQLite schema version 7 stores video categories, channel ownership, the local creator-channel profile and creator applications. Existing records migrate to the default owner channel without deleting media. Existing records migrate to the default category without deleting media. Upload sessions persist the selected category and apply it when the upload is finalized. The catalogue API returns category metadata; the web UI filters by category and searches title, description and category text.

## Editing and posters

The catalogue update endpoint validates title (1–100 characters) and description (up to 10,000 characters) and requires the device admin key. Custom poster uploads accept JPEG, PNG and WebP up to 5 MiB, decode and resize the image, then store a JPEG in app-private thumbnail storage. The existing poster route serves the generated or custom poster.

## Creator channel foundation

The initial channel directory is local to the device and creates the owner channel with the stable handle `@minerealstudio`. The profile name and description can be updated through the admin-key-protected owner endpoint. Newly uploaded videos are assigned to this channel; older catalogue entries are attached during the migration/default-channel initialization. Public read endpoints expose channel metadata, but multi-creator identity, applications, approval, subscriptions and channel-specific public pages are not implemented yet.

## Playback

Ktor's PartialContent plugin is installed globally. The media route serves the private file and preserves its MIME type; byte-range requests allow clients to seek and fetch portions of a video. This does not yet create transcoded renditions or adaptive HLS/DASH streams.

## Public URL contract

Never display a guessed or stale URL as online. Mark a URL active only after provider process start, URL extraction, successful HTTP health check against /health, and process liveness confirmation. Free tunnel URLs can rotate and have usage limits. A powered-off phone cannot serve content.

## Security

- Upload, edit, poster update and delete operations require a device-generated 256-bit admin key.
- Validate upload metadata, MIME types, declared size and available disk space.
- Store uploaded media in app-private storage using generated filenames.
- Never expose admin controls publicly without authentication and rate limiting.
- Keep secrets out of Git and logs.
