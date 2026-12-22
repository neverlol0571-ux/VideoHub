# VideoHub

Local-first video platform foundation for Android (POCO X8). The phone hosts the web app and API; the Android app is the operator console and lifecycle manager.

## First milestone
- Kotlin + Jetpack Compose Android shell
- Foreground server service
- Ktor CIO HTTP server on port 8787
- Built-in responsive web landing page
- Dashboard: server status, local/LAN URLs and logs
- Public tunnel status is explicit; no fake or guessed URL is shown

## Networking
On-device: http://127.0.0.1:8787
Same Wi-Fi: http://PHONE_LAN_IP:8787

A public URL is only marked active after a tunnel process starts, provides a URL, and passes an HTTP health check. Free tunnel addresses may rotate and are not an uptime guarantee. A powered-off phone cannot serve the site.

## Build
Open in Android Studio with JDK 17 and Android SDK 35, then run ./gradlew assembleDebug.

See docs/ARCHITECTURE.md for roadmap, networking contract and security notes. This is a foundation, not yet a production video platform.
