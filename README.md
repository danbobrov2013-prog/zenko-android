# VELORA OS

VELORA OS is a Kotlin + Jetpack Compose Android launcher prototype. It replaces the Android Home screen after the user selects it as the default launcher; it does not replace Android itself.

## Current release: 0.6.0

- First-run flow for selecting VELORA as the default Android Home app.
- Redesigned home screen with a large clock card, cleaner spacing, a compact app dock and a custom VELORA mark.
- Installed-app catalog with search, real app icons and launching.
- Desktop favorites with drag-to-reorder editing.
- Persistent quick-note widget.
- Appearance presets and configurable 3–5 column desktop grid.
- VELORA in-launcher lock-screen experience with a swipe-up/click interaction.
- Adaptive launcher icon with a monochrome themed-icon layer.

## Important: lock-screen boundary

The VELORA lock screen is an in-app launcher screen. A regular third-party launcher cannot replace Android's secure system keyguard or handle the device PIN, password, fingerprint or face unlock. Android remains responsible for device security and the real lock screen.

## Build

Requirements: JDK 17, Android SDK 35 and Gradle 8.9.

```bash
gradle :app:assembleDebug
```

GitHub Actions builds a debug APK on pushes and pull requests to `main`, then uploads it as the `velora-os-v0.6.0-debug` artifact.

## Android application ID

`com.nexus.os`

The application ID is intentionally retained for upgrade compatibility with earlier prototype installs. It is an internal package identifier, not the displayed product name.
