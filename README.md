# BDeck — Windows-style desktop launcher for Android

A Windows 11 style home screen for Android tablets, by **Bilhaqtech**.
Built with Kotlin and Jetpack Compose, tuned for the Tecno Megapad 11 (2000×1200, landscape).

## Features
- Works as the default home app: desktop, Start menu with all installed apps, taskbar with pinned apps
- Taskbar tray: Wi-Fi, volume and battery icons, hidden-icons flyout with recently running apps
- Notification center showing the phone's real notifications, and quick settings
- Windows 11 lock screen and power menu (no root needed)
- Desktop windows (This PC, Notepad, Calculator, Settings, Recycle Bin) with minimize/maximize/close
- English and Bahasa Indonesia

## Build
Requires JDK 17+ and the Android SDK (API 36).

```
./gradlew testDebugUnitTest   # unit + screenshot tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/
```

CI (GitHub Actions) builds a debug APK on every push; download it from the run's artifacts.

## First-run permissions
Some features need a one-time permission from Android settings: notification access, usage access
(hidden-icons flyout), accessibility (lock / power menu), display over other apps (lock screen) and
modify system settings (brightness). On Android 13+, a sideloaded APK must first allow
*App info › ⋮ › Allow restricted settings*.

## Browser sign-in (Google sync)

The browser syncs favorites, history, extensions and settings to a hidden app folder in the
user's Google Drive (`drive.appdata` scope only). Google only lets an app ask for this after the
app is registered once:

1. In Google Cloud Console create a project, enable the **Google Drive API**, and set up the
   **OAuth consent screen** (External; add your Google account as a test user while testing).
2. Create an **OAuth client ID** of type **Android**: package `com.bilhaqtech.win11launcher`,
   and the **SHA-1** of the key that signs the APK you install. Get it with
   `keytool -list -v -keystore <your.jks>` (or `./gradlew signingReport` for the debug key).
3. No client ID goes into the code: Google Play services matches the package name and SHA-1.

Without this registration, "Sign in with Google" shows an error and everything else keeps working.

## Licenses
The bundled web inspector (Eruda) is MIT licensed, see `app/src/main/assets/browser/NOTICE.txt`.
