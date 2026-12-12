# TeamSpeak Modern

[English](README.md) · [下载 APK](https://github.com/Systina12/Teamspeak-Modern/releases/latest) · [截图对比](#截图对比)

TeamSpeak Modern 是为 Android 版 TeamSpeak 3.4.9 开发的 LSPosed 模块，提供简体中文界面、Material 3 主题、自定义按键发言（PTT）、麦克风与播放音频处理、频道搜索和聊天增强。

## 安装

1. 在已安装 TeamSpeak 和 LSPosed 的设备上安装[最新版模块 APK](https://github.com/Systina12/Teamspeak-Modern/releases/latest)。
2. 在 LSPosed 管理器中启用 **TeamSpeak Modern**，作用域勾选 **TeamSpeak**。
3. 强行停止并重新打开 TeamSpeak，进入设置页，顶部会显示四个模块入口。

在 **Settings → Language → 简体中文** 切换语言，TeamSpeak 和模块界面会一起切换。

## 功能

### TeamSpeak 设置

- **界面外观** — 提供七种主题，其中 Material 3 在 Android 12 及以上支持系统动态取色。可选亮色、深色、OLED 纯黑或跟随系统，还能调整强调色、圆角、界面紧凑度、聊天气泡和消息字号。
- **PTT 与按钮大小** — 独立调整底栏按钮和悬浮 PTT 的大小，预览五种按钮样式，设置悬浮静默透明度、位置锁定和按压振动。发言时显示绿色圆环，闭麦时显示红色斜线。
- **音频处理** — 回声消除可选 SpeexDSP 或 WebRTC AEC3，麦克风降噪可选 TeamSpeak 或 WebRTC。麦克风和播放降噪均可独立设置四档强度或关闭。支持麦克风 WebRTC AGC2 自动增益、播放动态范围压缩和软限幅，可按扬声器、听筒、有线或 USB、蓝牙分别记忆设置。
- **通话增强** — 在其他应用上方悬浮显示发言人，通过通知栏开关麦克风、静音或断开连接。可显示延迟、抖动和语音丢包率，单独开关 11 类事件提示音。在 **模块设置与频道收藏** 中可将模块设置、音频预设和频道收藏导出为 JSON，或从备份恢复。

### 连接服务器后

- **频道导航** — 在连接菜单中定位自己所在的频道、搜索频道或成员，也可以只看有人频道。点击结果仅滚动定位，不会加入频道。长按可收藏或取消收藏，收藏按服务器保存并置顶显示。
- **聊天** — 会话列表显示未读数和消息预览，长按消息可复制或引用回复。同一次连接中，各会话独立保留草稿。发送失败的消息会回到原会话，方便继续编辑。

## 截图对比

以下截图由 Android 15 测试环境使用示例数据渲染。模块版使用 TeamSpeak Modern 1.0.1、Material 3 深色主题和「极简圆环」PTT 样式。

| 界面 | 原版 TeamSpeak | TeamSpeak Modern |
| --- | --- | --- |
| 设置页 | <img src="screenshots/settings-original.webp" width="240" alt="原版设置页"> | <img src="screenshots/settings-zh-CN.webp" width="240" alt="简体中文设置页顶部的四个模块入口"> |
| 频道树 | <img src="screenshots/channel-original.webp" width="240" alt="原版频道树"> | <img src="screenshots/channel-zh-CN.webp" width="240" alt="频道树顶部的网络质量和底部的 PTT 发言绿环"> |
| 聊天列表 | <img src="screenshots/chats-original.webp" width="240" alt="原版聊天列表的新消息提示"> | <img src="screenshots/chats-zh-CN.webp" width="240" alt="聊天列表中的消息预览和未读数"> |
| 音频采样率 | <img src="screenshots/audio-sample-rate-original.webp" width="240" alt="原版音频设置弹窗"> | <img src="screenshots/audio-sample-rate-zh-CN.webp" width="240" alt="Material 3 播放和录音采样率设置"> |
| 简体中文 | 未内置 | [客户端和模块均支持简体中文](screenshots/settings-zh-CN.webp) |

### 模块功能

| PTT 与按钮大小 | 搜索频道和成员 |
| --- | --- |
| <img src="screenshots/ptt-zh-CN.webp" width="260" alt="PTT 预览、大小、透明度、振动和位置锁定"> | <img src="screenshots/navigation-zh-CN.webp" width="260" alt="收藏频道置顶和只看有人频道筛选"> |
| **音频处理** | **通话增强** |
| <img src="screenshots/audio-processing-zh-CN.webp" width="260" alt="设备预设、AGC2、回声消除、降噪及播放处理"> | <img src="screenshots/call-enhancements-zh-CN.webp" width="260" alt="通话控制、事件提示音和 JSON 备份选项"> |

## 构建

安装 JDK 17 或 21、Android SDK Platform 35、Build Tools 35.0.0 和 NDK 28.2.13676358。将 `ANDROID_HOME` 指向 SDK 目录，或在 Android Studio 中配置 SDK。构建 WebRTC 还需要 `python3`、`curl`、Meson 和 Ninja。

在仓库根目录运行以下命令。

```sh
./gradlew :app:assembleDebug
```

Windows 使用 `.\gradlew.bat :app:assembleDebug`。生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。
