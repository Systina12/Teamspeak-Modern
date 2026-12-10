# TeamSpeak Modern

[English](README.md)

TeamSpeak Android 版的 LSPosed 现代化外观模块，提供 OLED 纯黑模式、Material 3 风格主题和界面优化。

## 功能

- 支持 **Light**、**Dark** 和 **OLED** 模式，也可以开启 **Follow system dark mode**。三种模式均可搭配 **Material 3**、**TeamSpeak Blue**、**Graphite** 等主题。Android 12 及以上的 Material 3 主题使用系统动态色。
- 主题覆盖书签、频道树、聊天、设置、菜单、弹窗和内置页面。在 TeamSpeak 的 **Settings** → **Appearance** 中切换。
- 在 TeamSpeak 的 **Settings** → **PTT and button sizes** 中切换 PTT 样式，并独立调整 **Bottom bar button size** 和 **Floating PTT size**。
- 在 **Settings** → **Audio processing** 中独立选择回声消除和降噪算法。回声消除可选 **SpeexDSP** 或 **WebRTC AEC3**，降噪可选 **TeamSpeak** 或 **WebRTC**，支持四档强度及 **Off**。

## 截图对比

截图由 Android 15 测试环境使用示例数据渲染。模块版使用 **Material 3**、**Dark**（非 OLED）和 **Minimal ring** PTT 样式。

| 界面 | 原版 TeamSpeak | TeamSpeak Modern |
| --- | --- | --- |
| 设置页 | <img src="screenshots/settings-original.webp" width="220" alt="原版设置页"> | <img src="screenshots/settings-material3.webp" width="220" alt="模块版设置页"> |
| 音频采样率弹窗 | <img src="screenshots/audio-sample-rate-original.webp" width="220" alt="原版音频采样率弹窗"> | <img src="screenshots/audio-sample-rate-material3.webp" width="220" alt="模块版音频采样率弹窗"> |
| **Audio processing** | 无 | <img src="screenshots/audio-processing-material3.webp" width="220" alt="模块版音频处理设置"> |
| 频道页 | <img src="screenshots/channel-original.webp" width="220" alt="原版频道页"> | <img src="screenshots/channel-material3.webp" width="220" alt="模块版频道页"> |
| 简体中文 | 未内置 | <img src="screenshots/settings-zh-CN.webp" width="220" alt="模块版简体中文设置页"> |

## 构建

安装 JDK 17 或 21、Android SDK Platform 35 和 Android SDK Build Tools 35.0.0。将 `ANDROID_HOME` 指向 SDK 目录，或用 Android Studio 打开项目并配置 SDK。

在仓库根目录运行以下命令。

```sh
./gradlew :app:assembleDebug
```

在 Windows 上使用批处理脚本。

```powershell
.\gradlew.bat :app:assembleDebug
```


## 安装

1. 在装有 LSPosed 的设备上安装模块 APK。
2. 在 LSPosed 管理器中启用 **TeamSpeak Modern**，作用域勾选 **TeamSpeak**。
3. 强行停止并重开 TeamSpeak。在 **Settings** 中找到 **Appearance** 和 **PTT and button sizes**。
