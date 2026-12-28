<p align="center">
  <img src="assets/readme/wgpro.png" width="84" height="84" alt="WGPro">
</p>

<h1 align="center">腕管 Pro · WGPro</h1>

<p align="center">在手机上发现应用、安装表盘，在腕上管理文件、收发消息。</p>

<p align="center"><strong>简体中文</strong> &nbsp;·&nbsp; <a href="README.zh-TW.md">繁體中文</a> &nbsp;·&nbsp; <a href="README.en.md">English</a></p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/releases"><strong>下载发行版</strong></a> &nbsp;·&nbsp;
  <a href="#source">获取源码</a> &nbsp;·&nbsp;
  <a href="https://github.com/typheye/wgpro/issues">反馈问题</a>
</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/tree/aosp-app"><img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-237A57?style=flat-square&amp;logo=android&amp;logoColor=white"></a>
  <a href="https://github.com/typheye/wgpro/tree/aosp-wear"><img alt="Wear OS" src="https://img.shields.io/badge/Wear_OS-APK-425AB2?style=flat-square"></a>
  <a href="https://github.com/typheye/wgpro/tree/vela-wear"><img alt="Vela RPK" src="https://img.shields.io/badge/Vela-RPK-F28725?style=flat-square"></a>
  <a href="https://github.com/typheye/wgpro/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/typheye/wgpro/total?style=flat-square&amp;color=3576C4"></a>
  <a href="https://www.gnu.org/licenses/gpl-3.0.html"><img alt="GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPL--3.0%2B-6366A7?style=flat-square"></a>
</p>

<h3 align="center"><a href="https://github.com/typheye/wgpro/tree/aosp-app">Android 手机</a> · <a href="https://github.com/typheye/wgpro/tree/aosp-wear">Android 手表与 Wear OS</a></h3>

<table align="center">
  <tr>
    <td width="33%" align="center" valign="middle"><img src="assets/readme/phone-light.png" width="100%" alt="Android 手机 · Light"></td>
    <td width="34%" align="center" valign="middle">
      <img src="assets/readme/wear-settings.png" width="100%" alt="Wear OS · Settings"><br>
      <img src="assets/readme/wear-theme.png" width="100%" alt="Wear OS · Theme">
    </td>
    <td width="33%" align="center" valign="middle"><img src="assets/readme/phone-dark.png" width="100%" alt="Android 手机 · Dark"></td>
  </tr>
</table>

<p align="center">两侧为手机端浅色与深色启动页，中间为 Wear OS 模拟器中的应用设置和个性主题。</p>

<h3 align="center"><a href="https://github.com/typheye/wgpro/tree/vela-wear">Vela 手表与手环</a></h3>

<p align="center">
  <img src="assets/readme/watch-s4-home.png" width="27%" alt="Xiaomi Watch S4">
  <img src="assets/readme/band9-home.png" width="15%" alt="Xiaomi Smart Band 9">
  <img src="assets/readme/band9pro-keyboard.png" width="22%" alt="Xiaomi Smart Band 9 Pro">
  <img src="assets/readme/redmi-watch5-home.png" width="28%" alt="REDMI Watch 5">
</p>

## 选择适合你的版本

腕管 Pro 提供三个客户端。先看应用要装在哪台设备上，再到 [Releases](https://github.com/typheye/wgpro/releases) 选择对应平台的发行版。

| 安装到 | 下载什么 | 可以做什么 |
| --- | --- | --- |
| [Android 手机](https://github.com/typheye/wgpro/tree/aosp-app) | 手机端 APK · Android 7.0+ | 浏览社区资源，连接小米穿戴设备，安装应用与表盘 |
| [Android 手表或手环](https://github.com/typheye/wgpro/tree/aosp-wear) | 穿戴端 APK · Android 7.0+ | 管理文件和应用、播放媒体，按圆屏或方屏调整布局 |
| [Wear OS 手表](https://github.com/typheye/wgpro/tree/aosp-wear) | 穿戴端 APK | 与 Android 手表共用客户端，支持圆屏布局和个性主题 |
| [小米或 REDMI 的 Vela 设备](https://github.com/typheye/wgpro/tree/vela-wear) | 与设备代号匹配的 RPK | 浏览文件、聊天、使用系统工具，界面适配手表和手环 |

> **同款设备也要核对版本。** Xiaomi Watch S3 对应 `n62`，S3 eSIM 对应 `n62lte`。可在 [设备配置表](https://github.com/typheye/wgpro/tree/vela-wear/profiles) 核对型号，再按文件名前缀选择 RPK。

## 第一次连接

1. 在手机端打开「设备 → 穿戴设备 → +」，允许蓝牙扫描，选择自己的设备。
2. 添加兼容的小米蓝牙设备时，按提示输入设备的 Auth Key。等卡片显示「已连接」，点按卡片，选择「查看设备信息」。
3. 在「本地安装」中选择应用或表盘，等待设备确认安装结果。

使用 Vela 客户端时，普通小米手环和 NFC 版通过手机桥接联网，手环 Pro 和手表使用设备自身的网络。

<a id="source"></a>

## 获取源码

每个客户端独立维护在一个分支中。选择下面一条命令，进入对应目录后按分支 README 配置开发环境。

```sh
git clone --single-branch -b aosp-app https://github.com/typheye/wgpro.git aosp-app
git clone --single-branch -b aosp-wear https://github.com/typheye/wgpro.git aosp-wear
git clone --single-branch -b vela-wear https://github.com/typheye/wgpro.git vela-wear
```

两个 Android 客户端使用 JDK 17 和各自的 Gradle Wrapper。Vela 客户端使用 Node.js 18+，按设备配置构建。编译前请查看所选分支的签名要求。

## 参与项目

[提交问题](https://github.com/typheye/wgpro/issues) 时，请附上设备型号、系统版本、客户端版本、复现步骤和预期结果。分享日志或截图前请遮盖账号、设备地址、密钥和登录二维码。提交代码时请选择对应客户端分支，并说明验证过的设备。

---

<p align="center">© 2025 wgpro 开发团队 &nbsp;·&nbsp; <a href="https://www.gnu.org/licenses/gpl-3.0.html">GPL-3.0-or-later</a> &nbsp;·&nbsp; <a href="mailto:typheye@typheye.com">Typheye</a></p>
