# Aether TV

A lightweight Android TV home-screen launcher prototype for the Hisense HiSmartTV A4.

## Target device
- Android 9 / API 28
- ARM 32-bit (`armeabi-v7a`)
- 1920x1080 TV display

## Current prototype features
- Home-screen activity (`HOME` + `LEANBACK_LAUNCHER` intent filters)
- Remote-friendly focusable navigation and app tiles
- Installed TV app discovery and launching
- Favourite app suggestions based on installed app names
- Recently opened apps launched through Aether
- Rotating gradient hero backgrounds
- Clock and date
- Current weather via Open-Meteo, with editable city (long-press the weather row)
- Media/discover section

## Build
Open this folder in Android Studio (JDK 17, Android Gradle Plugin 8.2.2, Android SDK 34), then build the `app` debug APK.

Or from a machine with Gradle and Android SDK configured:
```bash
gradle :app:assembleDebug
```

APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Install over ADB
```bash
adb connect 192.168.0.26:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
Then press HOME on the TV and select Aether TV. Choose "Always" only after testing it.

To launch directly:
```bash
adb shell monkey -p com.aethertv.launcher 1
```

To restore the Google TV launcher as the default, clear Aether's defaults in Android Settings > Apps > Aether TV > Open by default, or use the system's Home app selection if available.

## Important
This is an initial functional prototype, not a finished production launcher. It does not replace Hisense firmware or modify system packages. Keep the Google TV launcher installed as a fallback. Weather requires internet access. Streaming-service recommendations are not scraped; the Discover section is a neutral entry point and recent-app surface.
