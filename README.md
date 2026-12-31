# VELORA OS

VELORA OS is a Kotlin + Jetpack Compose Android launcher prototype. It replaces the Android Home screen after the user selects it as the default launcher; it does not replace Android itself.

## Current release: 0.7.0

- First-run flow for selecting VELORA as the default Android Home app.
- Redesigned home screen with a large clock card, cleaner spacing, custom VELORA mark and compact dock.
- Installed-app catalog with real app icons, search and launching.
- Desktop favorites with drag-to-reorder editing.
- Multiple desktop pages with swipe navigation and persistent page selection.
- Native Android AppWidgetHost integration: the user can open the system widget picker, add provider widgets, complete provider configuration, display widgets on the home screen and remove them.
- Persistent quick note widget.
- Appearance presets and configurable 3–5 column desktop grid.
- Expanded quick-settings panel with links to Android display and sound settings.
- VELORA in-launcher lock-screen experience.

## Android widgets

VELORA uses Android's AppWidgetHost and AppWidgetManager APIs. Adding a widget opens the system picker; the user chooses a provider and grants the system's requested binding/configuration steps. Widget IDs are saved locally and the host starts/stops listening with the activity lifecycle.

## Important system boundaries

The VELORA lock screen is an in-app launcher screen. A regular third-party launcher cannot replace Android's secure system keyguard or handle the device PIN, password, fingerprint or face unlock. Android remains responsible for device security and real system controls. The quick-setting tiles labelled as previews do not directly toggle protected system radios; display and sound shortcuts open Android settings.

## Build

Requirements: JDK 17, Android SDK 35 and Gradle 8.9.

```bash
gradle :app:assembleDebug
```

GitHub Actions builds a debug APK on pushes and pull requests to `main`, then uploads it as the `velora-os-v0.7.0-debug` artifact.

## Android application ID

`com.nexus.os`

The application ID is intentionally retained for upgrade compatibility with earlier prototype installs. It is an internal package identifier, not the displayed product name.
