# BDeck

A desktop launcher for Android tablets and phones: a full desktop with windows, a taskbar or Dock,
and built-in apps, in a Windows-style or a Mac-style look of your choice.

Developed by **Ihsan Bilhaq** ([Bilhaqtech](https://github.com/ihsanbil)).
Built with Kotlin and Jetpack Compose. Tuned for the Tecno Megapad 11, responsive down to phones.

## Features
- **Two desktop styles**, switchable in Settings › Personalization:
  - Windows style: Start menu, taskbar, Action Center, snap layouts, virtual desktops
  - Mac style: menu bar, Dock, Launchpad, Spotlight, Control Center
- **Real app windows**: Android apps open in resizable windows with their own title bar
  (freeform mode, Shizuku recommended)
- **Built-in apps**: File Explorer (with SMB network shares), Portal browser, BDeck Store,
  Terminal, Notepad, Calculator, Task Manager, Settings, Remote Desktop (VNC), Phone Link
- **System settings inside BDeck**: Wi-Fi, Bluetooth, display, sound, per-app notifications,
  storage, without leaving the launcher
- Lock screen, notification center, clipboard history, keyboard shortcuts, external displays
- English and Bahasa Indonesia; no root required

## Build
Requires JDK 21 and the Android SDK (API 36).

```
./gradlew testDebugUnitTest   # unit and screenshot tests
./gradlew assembleRelease     # app/build/outputs/apk/release/
```

Publishing a GitHub Release builds the signed APK and attaches it, with the notes from
`release-notes/<tag>.md` when present.

## First run
A setup guide on first launch asks for the permissions BDeck needs (notification access, usage
access, accessibility, display over other apps, modify system settings, and optionally Shizuku)
and explains each step. On Android 13+, a sideloaded APK must first allow
*App info › ⋮ › Allow restricted settings*.

## Browser sync (optional)
Portal can sync favorites, history and settings to a hidden app folder in the user's Google Drive
(`drive.appdata` scope). This needs a one-time **OAuth client ID of type Android** in Google Cloud
Console for package `com.bilhaqtech.win11launcher` and the SHA-1 of the signing key. No client ID
or secret is stored in the code. Without it, sign-in shows an error and everything else works.

## Privacy
BDeck stores everything on the device. Tokens and passwords the user enters (BDeck Store, Remote
Desktop) are encrypted with the Android Keystore and never leave the device except to the service
they belong to.

## License
Copyright (c) 2025-2026 Ihsan Bilhaq (Bilhaqtech). All rights reserved. See [LICENSE](LICENSE).
