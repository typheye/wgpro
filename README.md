<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh-dark.svg">
    <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh.svg" width="171" height="54" alt="腕管 Pro">
  </picture><br>
  <strong>Android 手机端</strong>
</p>

<p align="center">浏览社区应用和资源，管理下载，在手机上运行 Vela 模拟设备。</p>

<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/phone-rounded.webp" width="58%" alt="Android 手机端界面示意">
</p>

<p align="center"><sub>Android 7.0+ | com.typheye.wgpro | JDK 17</sub></p>

<p align="center"><a href="https://github.com/typheye/wgpro/tree/main">项目首页</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/releases">下载发行版</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/issues">反馈问题</a></p>

**从这里开始**

| 想做什么 | 打开哪里 |
| --- | --- |
| 查找应用或资源 | 在社区搜索名称，进入详情页查看版本与下载选项 |
| 添加小米穿戴设备 | 先在小米运动健康中连接设备，再到「设备」页添加 |
| 试用 Vela 应用 | 在「穿戴设备」中创建模拟设备，启动后查看运行状态 |
| 连接远程桌面 | 进入「其他设备」添加主机，需要 ARM64 和 Android 8.0+ |

**构建调试版**

准备 JDK 17 和 Android SDK Platform 36。在项目根目录的 `local.properties` 中用 `sdk.dir` 指定本机 SDK 路径。

[构建脚本](app/build.gradle.kts) 在配置阶段就会读取根目录的 `keystore.properties`。Debug 和 Release 都需要签名材料。使用自己的本地密钥库，按以下格式填写并替换所有占位值。

```properties
release.store.file=/absolute/path/to/local.jks
release.store.password=YOUR_STORE_PASSWORD
release.key.alias=YOUR_KEY_ALIAS
release.key.password=YOUR_KEY_PASSWORD
```

请将密钥库和配置保留在本机。自签名 APK 无法直接覆盖签名不同的已安装版本。

```sh
sh gradlew :app:assembleDebug
sh gradlew :app:testDebugUnitTest
```

APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。确认连接的是目标设备后，可用 `sh gradlew :app:connectedDebugAndroidTest` 运行设备测试。

<details>
<summary><strong>按功能查找源码</strong></summary>

- [页面与交互](app/src/main/java/com/typheye/wgpro/ui/) 包含社区、设备和设置页面。
- [下载管理](app/src/main/java/com/typheye/wgpro/core/download/) 负责下载任务、存储和节点选择。
- [XMS](app/src/main/java/com/typheye/wgpro/core/xms/) 负责与小米运动健康通信。[Vela 模拟器](app/src/main/java/com/typheye/wgpro/core/emu/) 管理模拟实例。
- [FreeRDP 运行时](third_party/remote/README.md) 记录远程桌面的原生库来源与检查方法。

</details>

---

**参与项目**

请在 [Issues](https://github.com/typheye/wgpro/issues) 中附上设备型号、系统和应用版本、复现步骤与预期结果。分享日志或截图前请遮盖账号、密钥、设备地址和登录二维码。

<p align="center"><sub>© 2025 wgpro 开发团队 &nbsp;|&nbsp; <a href="LICENSE">GPL-3.0-or-later</a> &nbsp;|&nbsp; <a href="mailto:typheye@typheye.com">Typheye</a></sub></p>
