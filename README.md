# TeamSpeak Modern

[简体中文](README.zh-CN.md) · [Download APK](https://github.com/Systina12/Teamspeak-Modern/releases/latest) · [Screenshots](#screenshots)

TeamSpeak Modern is an LSPosed module for TeamSpeak 3.4.9 on Android. It adds Material 3 themes, customizable push-to-talk (PTT) controls, microphone and playback processing, and tools for finding channels and catching up on chat.

## Install

1. Install the [latest module APK](https://github.com/Systina12/Teamspeak-Modern/releases/latest) on a device with TeamSpeak and LSPosed.
2. Enable **TeamSpeak Modern** in LSPosed Manager and select **TeamSpeak** in its scope.
3. Force-stop TeamSpeak, reopen it and go to **Settings**. The four module entries appear at the top.

To use Simplified Chinese, select **Settings → Language → 简体中文**. The module follows TeamSpeak’s language selection.

## Features

### In TeamSpeak settings

- **Appearance** — Choose from seven themes, including Material 3 with dynamic colors on Android 12+. Use Light, Dark or OLED Black, or follow the system. Adjust the accent color, corner radius, interface density, chat bubbles and message text size.
- **PTT and button sizes** — Size the bottom bar buttons and floating PTT independently. Preview five styles, adjust idle opacity, lock the overlay position and enable haptic feedback. A green ring shows when you’re speaking and a red slash marks a muted microphone.
- **Audio processing** — Choose SpeexDSP or WebRTC AEC3 for echo cancellation and TeamSpeak or WebRTC for microphone noise suppression. Set microphone and playback noise suppression independently, with four levels and an Off option for each. Enable WebRTC AGC2 for the microphone, compression and soft limiting for playback, and separate profiles for speaker, earpiece, wired/USB and Bluetooth audio.
- **Call enhancements** — Show active speakers over other apps and display ping, jitter and voice packet loss. Use the notification to mute your microphone, deafen or disconnect. Toggle 11 types of event sounds individually. Under **Module settings and favorites**, export or restore settings, audio profiles and favorite channels as JSON.

### While connected

- **Channel navigation** — Use the connection menu to locate your channel, search for channels or members, or show only occupied channels. Tap a result to scroll to it without joining. Long-press to add or remove a favorite. Favorites appear first and are saved per server.
- **Chat** — See unread counts and message previews in the chat list. Long-press a message to copy or quote it. Each conversation keeps its own draft during the connection. Failed messages return to the original conversation for editing.

## Screenshots

Android 15 test renders with sample data. TeamSpeak Modern 1.0.1 uses the Material 3 theme in Dark mode and the Minimal ring PTT style in these examples.

| Screen | Original TeamSpeak | TeamSpeak Modern |
| --- | --- | --- |
| Settings | <img src="screenshots/settings-original.webp" width="240" alt="Original TeamSpeak settings"> | <img src="screenshots/settings-material3.webp" width="240" alt="Settings with all four module entries"> |
| Channel tree | <img src="screenshots/channel-original.webp" width="240" alt="Original channel tree"> | <img src="screenshots/channel-material3.webp" width="240" alt="Channel tree with connection quality and a green PTT speaking indicator"> |
| Chat list | <img src="screenshots/chats-original.webp" width="240" alt="Original chat list with new message labels"> | <img src="screenshots/chats-material3.webp" width="240" alt="Chat list with message previews and unread counts"> |
| Audio sample rate | <img src="screenshots/audio-sample-rate-original.webp" width="240" alt="Original audio settings dialog"> | <img src="screenshots/audio-sample-rate-material3.webp" width="240" alt="Playback and recording frequency selectors in Material 3"> |
| Simplified Chinese | Not built in | <img src="screenshots/settings-zh-CN.webp" width="240" alt="TeamSpeak and module settings in Simplified Chinese"> |

### Module controls

| PTT and button sizes | Channel and member search |
| --- | --- |
| <img src="screenshots/ptt-material3.webp" width="260" alt="PTT preview, size, opacity, haptics and position lock"> | <img src="screenshots/navigation-material3.webp" width="260" alt="Channel search with favorites first and an occupied channels filter"> |
| **Audio processing** | **Call enhancements** |
| <img src="screenshots/audio-processing-material3.webp" width="260" alt="Device profiles, AGC2, echo cancellation, noise suppression and playback controls"> | <img src="screenshots/call-enhancements-material3.webp" width="260" alt="Call controls, event sounds and JSON backup options"> |

## Build

Install JDK 17 or 21, Android SDK Platform 35, Build Tools 35.0.0 and NDK 28.2.13676358. Set `ANDROID_HOME` to your SDK directory or configure it in Android Studio. The WebRTC build uses `python3`, `curl`, Meson and Ninja.

From the repository root, run the Gradle wrapper.

```sh
./gradlew :app:assembleDebug
```

On Windows, use `.\gradlew.bat :app:assembleDebug`. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
