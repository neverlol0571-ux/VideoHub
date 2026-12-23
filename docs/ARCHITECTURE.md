# VideoHub architecture

## Device-first model
The POCO X8 is the host. The Android app is the operator console and lifecycle owner. A foreground service owns a Ktor CIO HTTP server on port 8787.

```text
VideoHub Android app
  ├─ Compose operator dashboard
  ├─ Foreground ServerService
  │    └─ Ktor CIO :8787
  │         ├─ /                 web UI from assets
  │         ├─ /health           health check
  │         ├─ /api/v1/videos    SQLite metadata catalog + range-enabled media
  │         ├─ /api/v1/videos/{id}/thumbnail  JPEG poster
  │         └─ /api/v1/uploads   key-protected direct + resumable upload
  └─ Public tunnel adapter (planned; verified state only)
       └─ public HTTPS URL
```

## Public URL contract
Never display a guessed or stale URL as online. Mark a URL active only after provider process start, URL extraction, successful HTTP health check against /health, and process liveness confirmation. Free tunnel URLs can rotate and have usage limits. A powered-off phone cannot serve content.

## Roadmap
1. Foundation: Android shell, foreground service, Ktor server, web landing page, dashboard and logs.
2. Tunnel lifecycle: provider adapter, process supervision, URL parsing, health verification, reconnect/backoff and visible URL state. Cloudflare Quick Tunnels are the first candidate, pending Android ARM64 binary support and current provider terms.
3. Media pipeline: key-protected direct and resumable uploads (1 GiB per-file ceiling), chunk retries, metadata in SQLite, private app storage, JPEG thumbnails and HTTP byte-range playback. Next: media metadata (duration/dimensions), optional custom posters, and evaluation of adaptive transcoding without overloading the phone.
4. Backend: SQLite metadata, channels, creator application/approval, publishing permissions, playlists, comments, likes and subscriptions.
5. Viewer: responsive navigation, long-form player, Shorts, search, 3-day history expiry and baseline recommendations.
6. Hardening: admin authentication, abuse prevention, backups, diagnostics and thermal safeguards.

## Security
- Never expose admin controls publicly without authentication.
- Upload endpoint requires a device-generated 256-bit admin key; never share it publicly.
- Validate upload metadata, MIME types, declared size and available disk space on the server.
- Store uploaded media in app-private storage using generated filenames, not user-supplied paths.
- Store uploads outside executable asset paths.
- Enforce disk-space and creator permission checks for every write.
- Public viewer routes must not expose filesystem paths or admin APIs.
- Keep secrets out of Git and logs.
