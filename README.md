# VELORA OS

VELORA OS is an Android launcher-shell prototype with a customizable dark interface. The repository name remains `zenko-android`; the Android app is branded **VELORA OS**.

## Current prototype
- Kotlin + Jetpack Compose Android launcher.
- First-run flow for choosing VELORA as the Android default Home app.
- Home screen with live clock and localized date.
- Installed-app catalog with actual launcher icons, search and launching.
- Favorites on the desktop, with drag-to-reorder editing.
- Persistent quick note widget.
- Appearance presets: Midnight, Aurora, Violet and Graphite.
- Configurable desktop icon grid with 3, 4 or 5 columns.
- Quick-settings preview, lock-screen-inspired screen and launcher settings.

VELORA is an app-level launcher running on Android. It does not replace Android's operating system, kernel, security model or system lock screen. Android controls the default-launcher confirmation and system settings.

## Build
Requirements: JDK 17, Android SDK 35 and Gradle 8.9.

```bash
gradle :app:assembleDebug
```

GitHub Actions builds the debug APK on pushes and pull requests to `main`, then uploads it as the `velora-os-debug` artifact.

## Android application ID
`com.nexus.os`

The application ID is intentionally retained for upgrade compatibility with earlier prototype installs. It is an internal package identifier, not the displayed product name.

## Roadmap
1. Launcher foundation and first-run Home selection.
2. App catalog, desktop favorites and customization.
3. Real widgets and page management.
4. More Android-native system integrations within public API limits.
5. Multitasking and VELORA AI integration.

See [LICENSE](LICENSE).
