# Windows 11 Desktop — Android launcher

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

## Licenses
The bundled web inspector (Eruda) is MIT licensed, see `app/src/main/assets/browser/NOTICE.txt`.
