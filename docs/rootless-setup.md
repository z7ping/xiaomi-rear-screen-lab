# 小米 17 Pro / Pro Max 背屏应用免 Root 使用教程

本教程面向普通 Android APK 背屏投放，不需要 Root、解锁 Bootloader或修改系统壁纸文件。通过 Shizuku 提供 ADB 级权限，由 MiRearScreenSwitcher（下文简称 MRSS）负责移动应用到背屏。

小米 17 Pro 已实际验证计算器可切换至背屏；其他设备、系统版本和具体应用的兼容性仍需分别测试。系统菜单名称可能随 HyperOS 版本变化，可在设置中搜索对应选项。

## 1. 下载并安装基础工具

| 工具 | 用途 | 下载 |
| --- | --- | --- |
| Shizuku | 启动免 Root 的 ADB 权限服务 | [官方 Releases](https://github.com/RikkaApps/Shizuku/releases/latest) |
| MRSS | 将当前应用投放至背屏、返回主屏、常亮等 | [官方 Releases](https://github.com/AntiOblivionis/MiRearScreenSwitcher/releases/latest)；[上游说明](https://github.com/AntiOblivionis/MiRearScreenSwitcher) |

进入 Releases，展开 Assets，下载 APK，而非 Source code ZIP。若 MRSS 的 GitHub Releases 未提供 APK，使用上游 README 指定的下载入口。安装时若系统提示不允许安装未知来源应用，只对实际使用的浏览器或文件管理器临时允许，完成后可关闭。不要关闭系统安全防护或安装来历不明的修改版。

## 2. 打开开发者选项

1. 连接可信 Wi-Fi。
2. 打开系统设置 → 我的设备/关于手机，连续点击 OS 版本号（通常七次），直至提示已进入开发者模式。
3. 返回设置 → 更多设置 → 开发者选项。
4. 打开 USB 调试；若 ADB 权限受限，再打开独立的 USB 调试（安全设置）。
5. 进入无线调试，打开开关；若询问是否允许当前网络上的无线调试，仅在可信网络上确认。

## 3. 配对并启动 Shizuku（不需要电脑）

1. 打开 Shizuku，找到“通过无线调试启动”，点击“配对”。
2. 允许 Shizuku 发送通知，保持其配对服务运行。
3. 返回系统设置 → 开发者选项 → 无线调试 → 使用配对码配对设备。
4. 屏幕出现六位配对码后，保持此页面，不要返回或关闭弹窗。
5. 下拉通知栏，在 Shizuku 的配对通知中输入当前六位数字并发送。
6. 配对成功后返回 Shizuku，点击“启动”。
7. 验收：Shizuku 首页明确显示服务正在运行。仅显示配对成功不等于已经启动。

首次配对通常只需一次；手机重启后需重新启动 Shizuku，只有配对失效才需要重新配对。

### 无线配对失败怎么办？

| 现象 | 处理 |
| --- | --- |
| 一直搜索配对服务 | 确认可信 Wi-Fi、无线调试开启；在 Shizuku 应用信息中允许后台运行、通知，并将省电限制调整为无约束（名称可能因系统而异）。 |
| 点击输入配对码立即失败 | 小米系统设置中搜索“通知样式”，改为 Android 原生样式，不使用经典样式；重新生成配对码。 |
| 输入数字后失败 | 保留配对码弹窗，使用最新数字；关闭并重新开启无线调试，再从 Shizuku 发起配对。 |
| 配对成功但启动失败 | 重开无线调试，在 Shizuku 点击启动；检查 USB 调试及安全设置。 |
| 服务随机停止 | 检查后台限制和开发者选项；避免手机管家关闭开发者选项，按需要重新启动服务。 |

来源：[Shizuku 官方中文手册](https://shizuku.rikka.app/zh-hans/guide/setup/)。

### 备用：使用电脑 USB 启动（仍然免 Root）

1. 下载并解压 Google 官方 [SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools)。
2. 手机开启 USB 调试，使用支持数据传输的 USB 线连接电脑。
3. 在解压目录打开终端；Windows PowerShell 执行：

   ```powershell
   .\adb.exe devices
   ```

4. 在手机上确认可信电脑的调试授权，再执行一次，确认设备状态为 `device`（而非 `unauthorized`）。
5. 使用 Shizuku 应用内提供的启动命令。官方手册对 v11.2.0+ 给出的示例（PowerShell）：

   ```powershell
   .\adb.exe shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh
   ```

   Linux/macOS 在同目录使用 `./adb` 替代 ` .\adb.exe`。如果应用内显示的命令不同，以该版本应用内命令为准。
6. 返回手机 Shizuku 确认正在运行，再进行下一节。手机重启后重新启动服务。

## 4. 配置 MRSS

1. 保证 Shizuku 正在运行。
2. 打开 MRSS，授予其 Shizuku 权限。只授权可信应用。正常投放不需要像素世界自身的 Shizuku 权限；主动采集故障诊断时可单独授权。
3. 确认 MRSS 显示“一切就绪”或等效状态。
4. 下拉控制中心 → 编辑快捷开关，找到“切换至背屏”并添加。
5. 可选：添加“获取背屏截图”“背屏录制”；仅在确有需要时授予其对应权限。

## 5. 先用计算器验证整个免 Root 环境

1. 打开系统计算器，使其成为主屏前台应用。
2. 下拉控制中心，点击“切换至背屏”。
3. 翻转手机，确认背屏显示计算器。
4. 在背屏输入一个简单算式，观察能否正常交互。
5. 返回主屏时，点击 MRSS 提供的“点击将应用切换回主屏”通知；也可在背屏退出应用。

计算器能显示即验证了应用投放能力；触控、长期常亮及其它应用仍需单独验证。若失败，先检查 Shizuku 状态和 MRSS 授权，不要直接归因于待安装的业务 APK。

## 6. 安装实验室应用

环境跑通后，以后安装新的背屏应用不需要重新配置整套工具。下载并安装相应 APK，在主屏启动后使用上述快捷开关投放。

- [Pixel World 像素世界：下载、城市配置、天气和背屏操作](../apps/pixel-world/android/README.md)

## 7. 日常使用与恢复

- 常亮：按需要在 MRSS 中打开背屏常亮；会增加耗电。关闭后遵循系统息屏策略。
- 显示不全：先使用默认旋转与 DPI；如需调整，通过 MRSS 的显示设置逐项测试，记录原值；无改善时恢复默认。上游建议背屏 DPI 260–350，这不是像素世界的已验证配置。
- 息屏或锁屏后消失：普通 APK 投放不等于系统 AOD/壁纸，不保证锁屏后常驻。若重复锁屏后恢复原生背屏，先尝试关闭 MRSS 充电动画，必要时对照像素世界的「锁屏时允许背屏显示」选项；复现后先导出诊断，再重新投屏。
- 重启手机：打开 Shizuku 重新启动，确认 MRSS 可用，再投放应用。
- 停止使用：将应用返回主屏或退出，关闭 MRSS 常亮；可在 Shizuku 中撤销 MRSS 授权/停止服务。永久不再使用时可关闭无线调试、USB 调试（含安全设置），撤销不需要的调试授权，卸载相关应用。
- 排查时请记录手机型号、HyperOS 版本、Shizuku 和 MRSS 版本、失败步骤、截图。不要公开配对码、设备序列号或私人通知内容。

## 来源与边界

- [Shizuku 官方用户手册](https://shizuku.rikka.app/zh-hans/guide/setup/)
- [MiRearScreenSwitcher 上游使用说明](https://github.com/AntiOblivionis/MiRearScreenSwitcher)
- [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools)

Shizuku / MRSS 的系统权限与运行能力由其上游实现及设备系统决定。本项目仅提供普通 APK，不承诺系统级常驻或所有 HyperOS 版本兼容。
