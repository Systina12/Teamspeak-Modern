# TeamSpeak Modern

[简体中文](README.zh-CN.md)

An LSPosed module that modernizes the TeamSpeak Android app with OLED dark mode, Material 3 theming, and various UI enhancements. Version 0.5.0 targets **TeamSpeak 3.4.9 (build 333)**, package `com.teamspeak.ts3client`.

## Features

- Choose Light, Dark, or OLED Black, or follow the system's dark mode. Pair any mode with Material 3, TeamSpeak Blue, or Graphite. Material 3 uses Android's dynamic colors on Android 12 and later.
- Apply the theme to bookmarks, the channel tree, chat, settings, menus, dialogs, and built-in pages. Change themes from **TeamSpeak → Settings → Appearance**.
- Open **TeamSpeak → Settings → PTT and button sizes** for the PTT style and two independent size controls.

| Control | Range | What it changes |
| --- | --- | --- |
| Bottom bar button size | 75%–135% | Shortcut buttons on the channel and bookmarks screens |
| Floating PTT size | 60%–150% | The channel screen's floating Push-to-Talk button and the cross-app PTT overlay |

Both size controls default to 100%. Choose the current PTT style, a round microphone, or a pill with a PTT label. Press and hold the preview to see the pressed state. On narrow layouts, the in-app PTT button moves above the toolbar if the controls would overlap.

## Build

Install JDK 17 or 21, Android SDK Platform 35, and Android SDK Build Tools 35.0.0. Point `ANDROID_HOME` at your SDK, or open the project in Android Studio to configure it there.

Run the build from the repository root.

```sh
./gradlew :app:assembleDebug
```

Use the Gradle wrapper batch script on Windows.

```powershell
.\gradlew.bat :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Install

1. Install the module APK on a device with LSPosed.
2. In LSPosed Manager, enable **TeamSpeak Modern** and select **TeamSpeak** in the module's scope.
3. Force-stop TeamSpeak, then reopen it. Open its settings to find **Appearance** and **PTT and button sizes**.

To update an installed module in place, use an APK signed with the same key.
