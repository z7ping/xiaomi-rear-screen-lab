# 像素世界 Android · 免 Root

## 安装与使用

1. 按[免 Root 配置教程](../../../docs/rootless-setup.md)启动 Shizuku，配置 MRSS，先验证系统计算器可投放。
2. 从 [Releases](https://github.com/z7ping/xiaomi-rear-screen-lab/releases) 下载已公开的 `Pixel-World.apk`。开发测试包可从 [Actions](https://github.com/z7ping/xiaomi-rear-screen-lab/actions/workflows/pixel-world-android.yml) 的成功签名构建中下载 `pixel-world-debug`，解压后安装 `app-debug.apk`。尚无成功签名构建时请勿安装未验证的包。
3. 打开像素世界，点击天气城市设置，搜索并选择城市。
4. 保持应用在主屏前台，下拉控制中心，点击 MRSS 的「切换至背屏」，翻转手机。
5. 返回主屏使用 MRSS 通知或退出背屏应用。

已有同签名版本可覆盖升级；不同签名的 APK 无法覆盖安装。

## 功能

- 田园小屋随昼夜、四季及天气变化，居民在不同时段浇水、钓鱼或休息。
- 主屏预览、城市选择、主题设置；长按背屏场景打开设置。
- 原生 Java Canvas 绘制；主题只负责绘制，天气、时间及生命周期由应用统一管理。
- 不读取定位权限，天气来自 [Open-Meteo](https://open-meteo.com/)；仅发送搜索词和所选城市坐标。可见、亮屏时约每 30 分钟刷新，失败后重试，离线使用缓存。
- 默认由 MRSS 负责背屏常亮，应用辅助常亮默认关闭。普通 APK 投放不等于系统壁纸或 AOD，无法保证所有系统版本锁屏后常驻。

## 常见问题

| 现象 | 建议 |
| --- | --- |
| 无法切换至背屏 | 先用计算器验证 Shizuku / MRSS，检查快捷开关与授权。 |
| 重复锁屏后恢复原生界面 | 先尝试关闭 MRSS 充电动画、接近传感器自动返回，必要时对照「锁屏时允许背屏显示」选项。一次只修改一个设置。 |
| 显示不全 | 使用 MRSS 默认旋转和 DPI，记录背屏尺寸、截图。 |
| 天气获取失败 | 检查 Open-Meteo 网络连通性，尝试城市拼音。 |
| 手机重启后无法投放 | 重新启动 Shizuku 和 MRSS，再投放。 |
| 签名冲突 | 使用同一签名的 APK，勿为升级重新生成签名密钥。 |

### 故障诊断

复现后先采集，再重新投屏。在主屏点击「故障诊断」，或背屏长按进入诊断菜单。可选 Shizuku 权限仅用于主动采集固定、只读系统诊断命令；报告本地保存，不自动上传。返回主屏后可使用「保存上次采集报告」导出文件。日志可能包含其他应用名称和系统信息，请先脱敏，再分享必要片段。

### 真机验收

- 安装及覆盖升级、天气城市切换、投放与返回主屏。
- 连续锁屏 → 解锁 → 锁屏；主屏切换应用、背屏遮盖及旋转。
- 长时间静置、退出后常亮释放及耗电。
- 网络断开恢复、手机重启后重新投放。

小米 17 Pro / MRSS V3.3.2 已有投放和重复锁屏复测通过记录；当前 Beta 发行 APK 与其他设备仍需验证。

## 开发

JDK 17、Gradle 8.9、Android SDK 35。在本目录执行：

```sh
gradle :app:assembleDebug
mkdir -p build/state-tests
javac -d build/state-tests app/src/main/java/com/z7ping/pixelworld/WorldState.java tests/WorldStateTest.java
java -cp build/state-tests com.z7ping.pixelworld.WorldStateTest
```

调试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。本地默认使用本机调试签名，仅用于开发，不与正式签名包混用。

## 维护者构建与发行

- Push / PR 自动运行无签名凭据的验证构建，不分发 APK。
- 在 [Actions](https://github.com/z7ping/xiaomi-rear-screen-lab/actions/workflows/pixel-world-android.yml) 手动运行 main 分支的签名构建，生成可供测试的固定签名 APK；勾选 `prepare_release` 可额外生成 Release 草稿及 SHA256SUMS.txt。
- 首次配置新仓库需要在 [Actions Secrets](https://github.com/z7ping/xiaomi-rear-screen-lab/settings/secrets/actions) 恢复原有 `PIXEL_WORLD_SIGNING_BUNDLE`，或原有 `PIXEL_WORLD_KEYSTORE_B64` 与 `PIXEL_WORLD_KEYSTORE_PASSWORD`（两种格式只选其一）。不得重新生成密钥用于覆盖升级。
- 签名构建验证证书指纹；待覆盖升级及真机回归通过后，维护者手动公开 Release 草稿。密钥和密码绝不提交 Git 或分享给其他人。

[MIT](../../../LICENSE) · [第三方许可](../NOTICE.md)
