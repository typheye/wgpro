# 腕管 Pro · WGPro

用 Android 手机管理穿戴设备，或直接在手表、手环上浏览文件、使用工具和收发消息。腕管 Pro 按运行平台分支维护。

[Android 手机](https://github.com/typheye/wgpro/tree/aosp-app) · [Android 穿戴](https://github.com/typheye/wgpro/tree/aosp-wear) · [Vela 快应用](https://github.com/typheye/wgpro/tree/vela-wear) · [问题反馈](https://github.com/typheye/wgpro/issues)

## 我的设备该选哪个版本？

| 我想做什么 | 进入分支 | 安装包 |
| --- | --- | --- |
| 在手机上查找资源、连接小米设备、安装应用或表盘 | [Android 手机端](https://github.com/typheye/wgpro/tree/aosp-app) | 手机 APK，Android 7.0 起 |
| 在运行 Android 的手表或手环上管理文件、应用和媒体 | [Android 穿戴端](https://github.com/typheye/wgpro/tree/aosp-wear) | 穿戴 APK，Android 7.0 起 |
| 在 Xiaomi 或 REDMI 的 Vela 设备上使用腕管 Pro | [Vela 机型表](https://github.com/typheye/wgpro/tree/vela-wear) | 按设备代号选择 RPK |

**先看设备系统，再看型号。** 例如，Xiaomi Watch S3 和 S3 eSIM 的屏幕尺寸相同，分别对应 `n62` 和 `n62lte`。普通小米手环及 NFC 版通过手机联网，Pro 版和手表使用设备网络。

## 从源码开始

`main` 用于项目导航。下面以手机端为例，克隆后按该分支的 README 准备 SDK 和签名材料。

```sh
git clone --branch aosp-app --single-branch https://github.com/typheye/wgpro.git aosp-app
cd aosp-app
```

开发穿戴端时，将命令中的两个 `aosp-app` 换成 `aosp-wear` 或 `vela-wear`。Android 两端各自使用 Gradle Wrapper，Vela 各机型共用一套源码和 npm 构建脚本。

## 参与项目

反馈时请附上设备型号、系统版本、腕管 Pro 版本和复现步骤。提交改动时请注明目标分支和已验证的设备。截图与日志请遮盖账户、设备地址、密钥和登录二维码。

© 2025 wgpro 开发团队 · [GNU GPL v3.0 或更高版本](https://www.gnu.org/licenses/gpl-3.0.html) · [联系 Typheye](mailto:typheye@typheye.com)
