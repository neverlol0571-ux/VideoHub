# VideoHub roadmap

## Milestone 1 — Android host foundation
- [x] Kotlin + Jetpack Compose Android shell
- [x] User-started foreground server service
- [x] Ktor HTTP server and health endpoint
- [x] Responsive built-in landing page
- [x] Server dashboard, local/LAN addresses and logs
- [x] GitHub Actions debug APK workflow

## Milestone 2 — local media foundation
- [x] SQLite metadata catalogue and JSON listing
- [x] Key-protected direct upload (1 GiB per file)
- [x] Persistent resumable uploads with offset validation
- [x] Browser upload in 4 MiB chunks with retries and progress
- [x] Private media storage with generated filenames
- [x] JPEG thumbnail generation and thumbnail API
- [x] Authenticated custom poster upload (JPEG/PNG/WebP, 5 MiB)
- [x] Authenticated title, description and category editing
- [x] Catalogue search and category filters
- [x] Authenticated video deletion
- [x] HTTP byte-range playback support
- [x] Duration and display-dimension extraction
- [x] Automatic portrait Shorts classification
- [x] Shorts and long-video catalogue filters
- [ ] Adaptive renditions/transcoding evaluation

## Milestone 3 — public access
- [ ] Tunnel provider adapter and lifecycle supervision
- [ ] Parse URL, verify /health and display only live URLs
- [ ] Reconnect/backoff, access controls and rate limits
- [ ] Security review before public exposure

## Milestone 4 — platform features
- [x] Initial local creator channel profile and public read API
- [x] Associate uploaded videos with the owner channel
- [ ] Multiple creator channels and channel-specific video pages
- [x] Creator application form and owner approval/rejection queue (local application records only)
- [ ] Approved creator authentication and individual upload permissions
- [ ] Subscriptions, likes, comments and playlists
- [ ] Search, 3-day history and recommendations
- [ ] Creator analytics and moderation
- [ ] Notifications and scheduled publishing

## Reliability
- [ ] Backups and restore
- [ ] Storage/thermal monitoring and graceful shutdown
- [ ] Device testing and verified release build

The phone is the origin server. It must remain powered, online and allowed to run the foreground service for the site to be reachable.
