# VideoHub roadmap

## Milestone 1 — Android host foundation
- [x] Kotlin + Jetpack Compose Android shell
- [x] User-started foreground server service
- [x] Ktor HTTP server and health endpoint
- [x] Responsive built-in landing page
- [x] Server dashboard, local/LAN addresses and logs
- [x] GitHub Actions debug APK workflow

## Milestone 2 — local content foundation
- [x] SQLite metadata catalog
- [x] List video metadata through GET /api/v1/videos
- [x] Register metadata through POST /api/v1/videos
- [ ] Upload media files with strict size and MIME checks
- [ ] Resumable upload sessions and disk quota checks
- [ ] Thumbnail generation and playback pipeline

## Milestone 3 — public access
- [ ] Tunnel provider adapter and lifecycle supervision
- [ ] Parse URL, verify /health and display only live URLs
- [ ] Reconnect/backoff, access controls and rate limits

## Milestone 4 — platform features
- [ ] Viewer and adaptive playback
- [ ] Shorts and long-form video feeds
- [ ] Channels, creator application and approval
- [ ] Subscriptions, likes, comments and playlists
- [ ] Search, 3-day history and recommendations
- [ ] Creator analytics and moderation

## Reliability and security
- [ ] Authenticated admin endpoints before public exposure
- [ ] Backups and restore
- [ ] Thermal/storage monitoring and graceful shutdown
- [ ] Device testing and verified release build

The phone is the origin server. It must remain powered, online and allowed to run the foreground service for the public site to be reachable.
