# CameraX

Android camera app (Kotlin, CameraX, Jetpack Compose) with a glassmorphism UI, tuned for low-end devices (2 GB RAM).

## Features
Photo, Portrait / HDR (device camera extensions, only if supported), Night (hardware extension if available, otherwise
single-frame software enhancement), Pro (EV, manual ISO/shutter/focus, white balance when the camera supports them),
Video (720p/1080p/4K and 60 FPS when supported, stabilization when supported), Time-lapse (interval photos),
pinch / preset / slider zoom, tap focus, timer, grid, sensor horizon level + horizon lock for photos,
live filters + color grading (preview and photos), .cube LUT import (photos), AI beauty with live multi-face tracking
(ML Kit, photos), Gallery with delete, Low / Balanced / High performance modes, light / dark theme.

## Build
Push to `main` (or run the workflow manually). GitHub Actions builds a signed release APK and publishes it under
**Releases** as `v1.0.<run number>`. Local: JDK 17, Android SDK 34, Gradle 8.7 -> `gradle :app:assembleRelease`.

Signing uses repository secrets `KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`. No secrets are stored in the repo.
