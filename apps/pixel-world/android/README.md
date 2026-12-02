# 像素世界 Android · 免 Root

## 安装与使用

1. 按[免 Root 配置教程](../../../docs/rootless-setup.md)启动 Shizuku，配置 MRSS，先验证系统计算器可投放。
2. 从 [Releases](https://github.com/z7ping/xiaomi-rear-screen-lab/releases) 下载已公开的 `Pixel-World.apk`。维护者登录 GitHub 后可在 [Releases](https://github.com/z7ping/xiaomi-rear-screen-lab/releases) 的 `Pixel World … · Test build` 草稿中直接下载 `Pixel-World.apk`，无需解压；成功构建的 Actions Summary 也提供草稿入口。尚无成功签名构建时请勿安装未验证的包。
3. 打开像素世界，点击天气城市设置，搜索并选择城市。
4. 点击像素世界「投放到背屏」打开独立场景准备页，再下拉控制中心点击 MRSS 的「切换至背屏」。不要直接把主屏设置页投到背屏。
5. 打开桌面像素世界图标可独立进入设置；结束投屏使用 MRSS 通知，返回后的场景准备页按返回键退出。

已有同签名版本可覆盖升级；不同签名的 APK 无法覆盖安装。

## 功能

- 田园小屋随昼夜、四季及天气变化，居民在不同时段浇水、钓鱼或休息。
- 主屏预览、城市选择、主题设置；背屏独立 Activity / task，仅显示场景；设置和诊断在主屏。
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

复现后先采集，再重新投屏。在主屏点击「故障诊断」。可选 Shizuku 权限仅用于主动采集固定、只读系统诊断命令；报告本地保存，不自动上传。返回主屏后可使用「保存上次采集报告」导出文件。日志可能包含其他应用名称和系统信息，请先脱敏，再分享必要片段。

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

- 官方仓库 main 分支提交 Android 工程或构建工作流变更时，自动运行测试、生成并校验固定签名 APK，自动更新独立的 `pixel-world-test` Release 草稿，直接下载 `Pixel-World.apk`（附 SHA256SUMS.txt）。测试草稿不公开、不覆盖正式发行；Actions 内部传输 artifact 仍是 ZIP，无需下载它。
- PR / Fork 仅执行无正式签名凭据的验证构建，不分发 APK。
- 仍可在 [Actions](https://github.com/z7ping/xiaomi-rear-screen-lab/actions/workflows/pixel-world-android.yml) 手动运行 main 分支的签名构建；仅手动勾选 `prepare_release` 才额外生成 Release 草稿及 SHA256SUMS.txt。
- 首次配置新仓库需要在 [Actions Secrets](https://github.com/z7ping/xiaomi-rear-screen-lab/settings/secrets/actions) 恢复原有 `PIXEL_WORLD_SIGNING_BUNDLE`，或原有 `PIXEL_WORLD_KEYSTORE_B64` 与 `PIXEL_WORLD_KEYSTORE_PASSWORD`（两种格式只选其一）。不得重新生成密钥用于覆盖升级。
- 签名构建验证证书指纹；待覆盖升级及真机回归通过后，维护者手动公开 Release 草稿。密钥和密码绝不提交 Git 或分享给其他人。

[MIT](../../../LICENSE) · [第三方许可](../NOTICE.md)

### 0.3.0-beta.2 背屏兼容性

根据 2026-12-02 真机日志，锁屏时系统 SubScreenLauncher 抢占任务，随后 MRSS 结束监控；根因尚不能归结为单一配置。参考 MRSS V3.3.2 及 [Magic Rear](https://github.com/896kb/ai-usage-companion) 的公开 Manifest 设计，应用和专用背屏 Activity 声明 `miui.rear.policy=1`，主屏/背屏采用不同 Activity 和 taskAffinity。同进程共享天气缓存及设置，不增加跨进程服务、自动抢占或权限；MRSS 不变。使用快捷开关而非 MRSS 按包名的 URI，避免同包双任务查找歧义。日志增加 Activity 名及 taskId。新入口打开场景准备页，仅确认 display=1 时启用背屏全屏和锁屏可见；返回主屏恢复准备页。验证独立任务投放、主屏设置同步、锁屏静置、返回、故障导出。

### 0.3.0-beta.3 主屏预览

- 首页不再使用整页 ScrollView；预览按可用空间等比例适配，投屏、诊断、城市与主题入口保留，低频兼容设置移至「背屏设置」弹窗。
- 预览支持独立切换昼夜、天气、季节，选择「恢复实时」恢复三个维度。仅改变本次主屏预览，不写入共享设置或真实天气缓存，不改变实际背屏。主题注册仍只有田园小屋，不显示未实现的主题。
- 真机验收：正常字号及系统大字、短屏、预览按钮、恢复实时、城市与主题切换、常亮及锁屏设置、投屏和诊断。原始会话原型未完整取回，不能声明逐像素还原。
