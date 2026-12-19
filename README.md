# BDeck

A desktop launcher for Android tablets and phones. BDeck turns the home screen into a full desktop
with resizable windows, a taskbar or a Dock, and its own built-in apps, in a Windows-style or a
Mac-style look.

Made by **Ihsan Bilhaq** ([Bilhaqtech](https://github.com/ihsanbil)) with Kotlin and Jetpack Compose.
Tuned for the Tecno Megapad 11 and responsive down to phones. English and Bahasa Indonesia.

## Features

### Desktop
- **Two styles**, switchable in Settings › Personalization
  - Windows style: Start menu, taskbar, Action Center, snap layouts, Task View and virtual desktops
  - Mac style: menu bar, Dock, Launchpad, Spotlight and Control Center
- **Android apps in windows**: each app gets a title bar with minimize, maximize and close, and
  remembers its size and place (freeform mode; Shizuku recommended)
- Desktop icons on a grid, right-click menus, widgets board, jump lists, keyboard shortcuts
- Lock screen with PIN, notification center with quick reply, clipboard history, Night Light,
  focus assist, a second screen on an external monitor

### Built-in apps
- **File Explorer**: tabs, multi-select, Open with, ZIP compress and extract, USB drives,
  network shares (SMB), installs APKs with BDeck's own installer
- **Portal**: a full browser with tabs, profiles, Incognito, reading mode and Google sign-in
- **BDeck Store**: installs and updates apps from GitHub releases
- **Terminal**: an Android shell, with a menu to run Gemini CLI or opencode in Termux
- **Settings**: Wi-Fi, Bluetooth, display, sound, per-app notifications and storage, all without
  leaving BDeck
- Notepad, Calculator, Task Manager, Snipping, Remote Desktop (VNC) and Phone Link (KDE Connect)

## Requirements
- Android 7.0 or newer (API 24); built and tested for Android 16 (API 36)
- No root. [Shizuku](https://shizuku.rikka.app/) is optional and unlocks silent installs, real
  force stop, CPU usage and the window tools

## Install
Download the APK from the latest successful **Build Android APK** run under the repository's
**Actions** tab, or from **Releases** once a release is published, and open it on the tablet.

On Android 13 and newer, a sideloaded APK first needs *App info › ⋮ › Allow restricted settings*
before BDeck can turn on accessibility and notification access.

## First run
A setup wizard asks for each permission BDeck needs, with a short tutorial for each, then gives a
tour of the desktop:
- notification access, usage access and accessibility (window title bars and the taskbar)
- display over other apps and modify system settings
- optionally Shizuku

## Build
Requires JDK 21 and the Android SDK (API 36).

```
./gradlew testDebugUnitTest   # unit and screenshot tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/
./gradlew assembleRelease     # app/build/outputs/apk/release/
```

Every push runs the tests and builds both APKs on GitHub Actions. Publishing a GitHub Release
builds the release APK from its tag and attaches it, with the notes from `release-notes/<tag>.md`
when that file exists.

## Project layout
- `app/src/main/java/com/bilhaqtech/win11launcher/`: the desktop, window captions, taskbar,
  Settings, Store and the other built-in apps
- `app/src/main/java/.../browser/`: Portal
- `app/src/main/java/.../terminal/`: Terminal
- `app/src/test/`: Robolectric unit and screenshot tests
- `release-notes/`: notes shown on GitHub releases

## Browser sync (optional)
Portal can sync favorites, history and settings to a hidden app folder in the user's Google Drive
(`drive.appdata` scope). This needs a one-time **OAuth client ID of type Android** in Google Cloud
Console for package `com.bilhaqtech.win11launcher` and the SHA-1 of the signing key. No client ID or
secret is stored in the code. Without it, sign-in shows an error and everything else works.

## Privacy
BDeck keeps everything on the device. Tokens and passwords the user enters (BDeck Store, Remote
Desktop, network shares) are encrypted with the Android Keystore and only go to the service they
belong to.

## License
Copyright (c) 2025-2026 Ihsan Bilhaq (Bilhaqtech). All rights reserved. See [LICENSE](LICENSE).
