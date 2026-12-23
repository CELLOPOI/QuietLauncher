# QuietLauncher

QuietLauncher 是一款离线 Android 桌面，基于 [Lawnchair 16](https://github.com/LawnchairLauncher/lawnchair/tree/bb26b7190ea40cc663a8e8f404b4d64bc2fa44fc) 和 AOSP Launcher3 独立开发。主屏从空白开始，新安装的应用默认只进抽屉。上滑就能浏览全部应用，点搜索框时才会弹出键盘。

**0.1.1** · Android 15 及以上 · 包名 `app.quietlauncher` · 无需 Root

## 日常使用

- **布置主屏**　长按空白处添加小组件或打开设置。默认网格为 5 列 × 7 行，开启「次网格定位」后，图标和小组件可以停在半格位置。
- **整理抽屉**　可选垂直网格、列表或水平分页。用标签页和文件夹分组，隐藏的应用可以单独设置是否参与搜索。
- **搜索应用**　支持名称、拼音、首字母和自定义别名。例如，输入 `计算器`、`jisuanqi` 或 `jsq` 都可以查找计算器。清空搜索后回到原来的浏览位置。
- **更换图标**　可以选用已安装的图标包，也可以只替换一个应用的图标。图标包需另行安装。

桌面需要读取已安装的应用来生成抽屉和搜索索引。搜索在设备上完成，应用本身不申请联网权限。小组件由各自的应用提供。系统负责底边手势和最近任务。

## 试用与限制

安装后可直接打开 QuietLauncher 试用。要让 Home 键回到这个桌面，进入「QuietLauncher 设置 → 默认桌面」选择它。也可以随时在系统设置中切回原桌面。

当前以 Android 16 手机竖屏为主，横屏、大字体和不同厂商的小组件仍需更多测试。暂不支持导入其他桌面的布局或导出备份。

## 从源码构建

在 Windows 上准备 Git、PowerShell 7、JDK 21、Android SDK Platform 37.2 和 Build Tools 37.0.0。设置好 `JAVA_HOME` 和 `ANDROID_HOME`，然后运行以下命令。

```powershell
git clone https://github.com/CELLOPOI/QuietLauncher.git
Set-Location QuietLauncher
.\tools\build.ps1
```

首次构建需要联网。脚本从固定版本的 Lawnchair 获取编译所需的 10 个 JAR，按 [SHA-256 清单](tools/prebuilts.sha256) 校验，然后调用 Gradle Wrapper 构建 Debug 版本、运行单元测试并检查 APK 签名和权限。构建结束时会输出 APK 路径。要用 Android Studio，先运行 `.\tools\prepare.ps1`，再打开 `launcher/`。

- 加 `-Mirrors` 可使用阿里云和华为云的 Maven 镜像。依赖缓存齐全后可在相同命令上加 `-Offline`。
- 加 `-Release` 可启用 R8 压缩和资源裁剪。未提供 `launcher/keystore.properties` 时使用本机调试证书。对外分发前请配置自己的长期签名，覆盖安装需要保持证书一致。

[quiet/](quiet/) 包含本地搜索、桌面布局、图标适配、Compose 设置和测试。[launcher/](launcher/) 包含 Android 工程、上游源码和集成改动。两者需要放在同一级目录。

## 来源与许可

这是独立维护的二次开发项目。感谢 [Lawnchair](https://github.com/LawnchairLauncher/lawnchair)、[SystemUI 库](https://github.com/LawnchairLauncher/platform_frameworks_libs_systemui/tree/bc16c1f989b304dac8f1c9b93f388e90309b888b) 和 [AOSP Launcher3](https://android.googlesource.com/platform/packages/apps/Launcher3/) 的贡献者。

QuietLauncher 的原创代码、文档和修改部分采用 [MIT + NO CLAUDE（MITNC-1.0）](LICENSE)。这份许可排除 Anthropic 及条款定义的相关方，属于源码可用许可，不符合 [OSI 开源定义第 5 条](https://opensource.org/osd)。独立开发者可按第 2(c) 条为自己的项目选择工具。

上游代码保留 [Apache 2.0](launcher/LICENSE.txt) 等原有许可。第三方组件和字体分别遵循各自的许可。具体范围、上游版本和署名见 [NOTICE](NOTICE)。
