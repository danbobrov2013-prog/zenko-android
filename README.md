# VELORA OS

VELORA OS is a Kotlin + Jetpack Compose Android launcher prototype. It replaces the Android Home screen after the user selects it as the default launcher; it does not replace Android itself.

## Current release: 0.8.0

- First-run flow for selecting VELORA as the default Android Home app.
- Redesigned home screen with a large clock card, custom VELORA mark and compact dock.
- Installed-app catalog with search, real app icons, launching and shortcut to Android's app-info page.
- Desktop favorites with drag-to-reorder editing.
- Multiple desktop pages with swipe navigation and persistent page selection.
- Native Android AppWidgetHost integration for user-selected app widgets.
- Persistent quick note widget, appearance presets and configurable desktop grid.
- Expanded quick-settings panel with Android display and sound settings shortcuts.
- VELORA in-launcher lock-screen preview.
- Notification center powered by Android NotificationListenerService, showing currently active notifications after the user explicitly enables notification access in Android Settings. Notifications remain in app memory and are not stored as a history.

## Notification access and privacy

Android requires the user to manually enable notification access for a notification-listener service. VELORA does not enable that access silently. The notification center displays currently active notifications, can open their content intents, and can dismiss notifications. It does not send notification content to a server or persist a notification history. The user can revoke access at any time from Android Settings.

## Important system boundaries

The VELORA lock screen is an in-app launcher screen. A regular third-party launcher cannot replace Android's secure system keyguard or handle device PIN/password/biometrics. Android remains responsible for device security and protected system controls. Wi-Fi, Bluetooth and mode tiles are UI previews; display and sound shortcuts open Android settings.

## Build

Requirements: JDK 17, Android SDK 35 and Gradle 8.9.

```bash
gradle :app:assembleDebug
```

GitHub Actions builds a debug APK on pushes and pull requests to `main`, then uploads `velora-os-v0.8.0-debug`.

## Android application ID

`com.nexus.os`

The application ID is intentionally retained for upgrade compatibility with earlier prototype installs. It is an internal package identifier, not the displayed product name.
