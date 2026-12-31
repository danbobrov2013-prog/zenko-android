# NEXUS OS

NEXUS OS is an Android launcher-shell prototype with a dark, futuristic interface. The repository name remains `zenko-android`; the Android application is branded **NEXUS OS**.

## Current prototype
- Native Android app built with Kotlin and Jetpack Compose.
- Home screen with live clock and localized date.
- App search and a grid of common Android actions.
- Quick dock and shortcut to Android Settings.
- Dark visual theme with blue-violet accents.

This is an app-level prototype, not a replacement Android operating system or custom kernel. It runs on top of Android installed on the device.

## Build
Requirements: JDK 17, Android SDK 35 and Gradle 8.9.

```bash
gradle :app:assembleDebug
```

GitHub Actions builds the debug APK on pushes and pull requests to `main`, then uploads it as the `nexus-os-debug` artifact.

## Package
`com.nexus.os`

## Roadmap
1. Home screen and app-shell foundation.
2. Lock-screen-inspired welcome screen and transitions.
3. File manager.
4. Quick settings / control center.
5. Multitasking experience within Android app limitations.
6. NEXUS AI integration.

See [LICENSE](LICENSE).
