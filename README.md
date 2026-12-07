# CameraX

Android camera app (Kotlin, CameraX, Jetpack Compose) with a glassmorphism UI, optimized for low-end devices.

## Current features
- Fullscreen live preview, tap to focus, pinch to zoom
- Photo capture (saved to Pictures/CameraX)
- Video recording with audio (saved to Movies/CameraX), FHD with automatic fallback
- Front/rear switch, flash / torch
- Glass-style rounded controls

## Build
Push to `main` (or run the workflow manually). GitHub Actions builds a signed release APK
and publishes it under **Releases** with tag `v1.0.<run number>`.

Local build: JDK 17, Android SDK 34, Gradle 8.7 -> `gradle :app:assembleRelease`.

## Signing
CI reads `KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` from repository secrets. No secrets are stored in the repo.
