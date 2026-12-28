<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh-dark.svg">
    <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh.svg" width="171" height="54" alt="腕管 Pro">
  </picture><br>
  <strong>Android 手表与 Wear OS</strong>
</p>

<p align="center">在手表或手环上管理文件和应用、播放媒体、查看消息。</p>

<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/wear-rounded.webp" width="58%" alt="Android 手表与 Wear OS界面示意">
</p>

<p align="center"><sub>Android 7.0+ | open.cn.awg.pro | JDK 17</sub></p>

<p align="center"><a href="https://github.com/typheye/wgpro/tree/main">项目首页</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/releases">下载发行版</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/issues">反馈问题</a></p>

**首次使用**

1. 确认设备允许运行 Android APK。小米 Vela 设备请前往 [Vela 机型表](https://github.com/typheye/wgpro/tree/vela-wear#机型表) 选择 RPK。
2. 在穿戴设备上打开腕管 Pro，按实际屏幕形状完成引导。检查顶部时间、标题和底部列表项是否完整可见。
3. 打开文件管理，选择文件查看内容或交给安装器。文件访问和安装能力取决于设备系统授予的权限。使用账户功能时按页面提示扫码登录。

**构建调试版**

准备 JDK 17 和 Android SDK Platform 35。在项目根目录的 `local.properties` 中用 `sdk.dir` 指定本机 SDK 路径。

[构建脚本](app/build.gradle) 会加载 [本地 AAR 和 JAR](app/libs)。全新检出可直接构建 Debug。根目录已有 `keystore.properties` 时，Debug 和 Release 都会读取其中的签名配置。覆盖安装前请检查签名是否一致。

```sh
sh gradlew :app:assembleDebug
sh gradlew :app:testDebugUnitTest
```

APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。确认连接的是目标设备后，可用 `sh gradlew :app:connectedDebugAndroidTest` 运行设备测试。

<details>
<summary><strong>源码目录与设备测试</strong></summary>

以下路径相对于 [Java 源码目录](app/src/main/java/open/cn/awg/pro/)。

| 功能 | 主要入口 | 建议验证 |
| --- | --- | --- |
| 屏幕适配 | `core/ScreenShape.java`、`core/BaseAwgActivity.java`、`ui/widget/` | 圆屏与方屏的首行、末行和时间栏 |
| 文件与安装 | `file/`、`installer/`、`core/AppPaths.java` | 拒绝权限、打开文件、返回原列表位置 |
| 图片与音视频 | `viewer/`、`media/`、`music/` | 打开本地文件、暂停和退出 |
| 账户与聊天 | `account/`、`chat/` | 登录取消、离线和恢复联网 |

修改页面时同时检查 [布局资源](app/src/main/res/layout/) 和 [设备测试](app/src/androidTest/)。涉及本地文件或旧插件时，先核对 `core/AppRuntimeBridge.java` 的调用约定。

</details>

---

**参与项目**

请在 [Issues](https://github.com/typheye/wgpro/issues) 中附上设备型号、系统和应用版本、复现步骤与预期结果。分享日志或截图前请遮盖账号、密钥、设备地址和登录二维码。

<p align="center"><sub>© 2025 wgpro 开发团队 &nbsp;|&nbsp; <a href="LICENSE">GPL-3.0-or-later</a> &nbsp;|&nbsp; <a href="mailto:typheye@typheye.com">Typheye</a></sub></p>
