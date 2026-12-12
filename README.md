# TeamSpeak Modern

[简体中文](README.zh-CN.md)

An LSPosed module that modernizes the TeamSpeak Android app with OLED dark mode, Material 3 theming, and various UI enhancements.

## Features

- Choose Light, Dark, or OLED Black, or follow the system's dark mode. Pair any mode with Material 3, TeamSpeak Blue, or Graphite. Material 3 uses Android's dynamic colors on Android 12 and later.
- Apply the theme to bookmarks, the channel tree, chat, settings, menus, dialogs, and built-in pages. Change themes from **TeamSpeak → Settings → Appearance**.
- Open **TeamSpeak → Settings → PTT and button sizes** for the PTT style and two independent size controls.
- In **Settings** → **Audio processing**, choose **SpeexDSP** or **WebRTC AEC3** for echo cancellation. Independently choose **TeamSpeak** or **WebRTC** for noise suppression, with four strength levels and an **Off** option.

- Audio processing also supports playback denoising, WebRTC AGC2 for the microphone, and compression and soft limiting for the playback mix. Enable device profiles to remember different settings for speaker, earpiece, wired/USB and Bluetooth routes.
- Under **Call enhancements**, configure the active speaker overlay, notification controls, ping, jitter, voice packet loss and sound categories. Export or restore module settings and favorite channels as JSON here.
- In the connection menu, search for a channel or member, filter for occupied channels or locate your own channel. Tap a result to scroll without joining. Hold to star its channel on this server.
- Chat includes unread counts, previews and in-memory drafts during a connection. Hold a message to copy or quote it.

## Screenshots

Android 15 test renders with sample data. The module uses Material 3 Dark (non-OLED) and the Minimal ring PTT style.

| Screen | Original TeamSpeak | TeamSpeak Modern |
| --- | --- | --- |
| Settings | <img src="screenshots/settings-original.webp" width="220" alt="Original TeamSpeak settings"> | <img src="screenshots/settings-material3.webp" width="220" alt="TeamSpeak Modern settings"> |
| Audio sample rate | <img src="screenshots/audio-sample-rate-original.webp" width="220" alt="Original TeamSpeak audio sample rate"> | <img src="screenshots/audio-sample-rate-material3.webp" width="220" alt="TeamSpeak Modern audio sample rate"> |
| Audio processing | None | <img src="screenshots/audio-processing-material3.webp" width="220" alt="TeamSpeak Modern audio processing settings"> |
| Channel view | <img src="screenshots/channel-original.webp" width="220" alt="Original TeamSpeak channel view"> | <img src="screenshots/channel-material3.webp" width="220" alt="TeamSpeak Modern channel view"> |
| Simplified Chinese | Not built in | <img src="screenshots/settings-zh-CN.webp" width="220" alt="TeamSpeak Modern settings in Simplified Chinese"> |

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
