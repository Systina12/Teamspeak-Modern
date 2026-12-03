# TeamSpeak Modern

[English](README.md)

TeamSpeak Android 版的 LSPosed 现代化外观模块，提供 OLED 纯黑模式、Material 3 风格主题和界面优化。

## 功能

- 支持亮色、深色、OLED 纯黑，也可以跟随系统深色模式。三种模式均可搭配 Material 3、TeamSpeak 蓝和石墨主题。Android 12 及以上的 Material 3 主题使用系统动态色。
- 主题覆盖书签、频道树、聊天、设置、菜单、弹窗和内置页面。在 **TeamSpeak → 设置 → 界面外观** 中切换。
- 在 **TeamSpeak → 设置 → PTT 与按钮大小** 中切换 PTT 样式，并独立调整两组按钮的大小。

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
3. 强行停止并重开 TeamSpeak。在设置中找到 **界面外观** 和 **PTT 与按钮大小**。
