# VideoHub architecture

## Device-first model
The POCO X8 is the host. The Android app is the operator console and lifecycle owner. A foreground service owns a Ktor CIO HTTP server on port 8787.

```text
VideoHub Android app
  ├─ Compose operator dashboard
  ├─ Foreground ServerService
  │    └─ Ktor CIO :8787
  │         ├─ /       web UI from assets
  │         └─ /health health check
  └─ Public tunnel adapter (planned; verified state only)
       └─ public HTTPS URL
```

## Public URL contract
Never display a guessed or stale URL as online. Mark a URL active only after provider process start, URL extraction, successful HTTP health check against /health, and process liveness confirmation. Free tunnel URLs can rotate and have usage limits. A powered-off phone cannot serve content.

## Roadmap
1. Foundation: Android shell, foreground service, Ktor server, web landing page, dashboard and logs.
2. Tunnel lifecycle: provider adapter, process supervision, URL parsing, health verification, reconnect/backoff and visible URL state. Cloudflare Quick Tunnels are the first candidate, pending Android ARM64 binary support and current provider terms.
3. Media pipeline: resumable uploads, metadata, thumbnails, transcoding evaluation, storage quotas and cleanup.
4. Backend: SQLite metadata, channels, creator application/approval, publishing permissions, playlists, comments, likes and subscriptions.
5. Viewer: responsive navigation, long-form player, Shorts, search, 3-day history expiry and baseline recommendations.
6. Hardening: admin authentication, abuse prevention, backups, diagnostics and thermal safeguards.

## Security
- Never expose admin controls publicly without authentication.
- Validate upload names, MIME types and size on the server.
- Store uploads outside executable asset paths.
- Enforce disk-space and creator permission checks for every write.
- Public viewer routes must not expose filesystem paths or admin APIs.
- Keep secrets out of Git and logs.
