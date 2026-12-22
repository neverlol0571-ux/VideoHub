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
- [x] Key-protected raw video upload endpoint (up to 1 GiB per file)
- [x] Private app storage with generated filenames and SQLite file metadata
- [x] Persistent resumable upload sessions with server-side offset validation and 8 MiB chunk cap
- [x] Basic file playback route and embedded HTML5 video cards
- [x] Embedded upload form and catalogue refresh
- [x] Resumable browser upload in 4 MiB chunks with retry and progress reporting
- [x] Automatic JPEG thumbnail generation and thumbnail API route\n- [ ] Adaptive playback and streaming hardening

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
- [x] Authenticate metadata creation and video deletion endpoints
- [ ] Rate limiting and hardened public-access security review
- [ ] Backups and restore
- [ ] Thermal/storage monitoring and graceful shutdown
- [ ] Device testing and verified release build

The phone is the origin server. It must remain powered, online and allowed to run the foreground service for the public site to be reachable.
