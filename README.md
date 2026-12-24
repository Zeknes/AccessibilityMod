# Accessibility Mod

面向 LSPosed 的辅助功能模块，适配 Android 15–17 的 Enhanced Confirmation Mode。

## 功能

- 对所有应用解除辅助功能的“受限设置”限制，不硬编码包名。
- 不自动开启任何服务，仍需用户手动授权。
- 应用被强制停止时，保留已授权的辅助功能服务及快捷方式。
- 强停后自动重新连接服务，并清理旧连接的崩溃状态。
- 重启（含软重启）后，保留已授权的辅助功能服务；ColorOS 在每次开机解锁后清理侧载应用的辅助功能授权，本模块跳过该清理。
- 用户主动关闭授权或卸载应用时，不恢复授权。

## 安装

1. 安装 `app/build/outputs/apk/debug/app-debug.apk`。
2. 在 KernelSU 中确认 Zygisk 与 LSPosed 已启用。
3. 在 LSPosed 的“模块”中启用 **Accessibility Mod**，作用域选择 **系统框架**（`system`）。
4. 在系统设置中手动开启目标应用的辅助功能。

本模块为纯 LSPosed 模块，没有桌面入口和界面，安装后无法直接打开。

## 构建

需要 Android SDK 37、Build Tools 37.0.0 和 JDK 17 或更新版本。

```bash
./gradlew assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

## 验证

```bash
adb shell settings get secure enabled_accessibility_services
adb shell am force-stop PACKAGE_NAME
adb shell settings get secure enabled_accessibility_services
adb shell dumpsys accessibility
```

强停前后的 `enabled_accessibility_services` 都应保留目标组件；强停后数秒内，`dumpsys accessibility` 应重新出现目标服务，且 `Binding services` 与 `Crashed services` 不再包含该组件。若服务起初未运行，先启动应用完成一次绑定。软重启后同样核对设置值与 `dumpsys accessibility` 中的 `Enabled services` 和 `Bound services`。LSPosed 日志标签为 `AccessibilityMod`（ColorOS 上会打印 `skipped ColorOS boot cleanup`）。

实现参考了 [OneUI-Mods/accessibility-keeper](https://github.com/OneUI-Mods/accessibility-keeper) 的强停保留与重新连接思路，并改为传统 LSPosed 模块入口及本机 Android 17 的 ECM Hook。
