<p align="center">
  <img src="assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/readme/name-zh-dark.svg">
    <img src="assets/readme/name-zh.svg" width="171" height="54" alt="腕管 Pro">
  </picture><br>
  <sub><strong>简体中文</strong> &nbsp;|&nbsp; <a href="README.zh-TW.md">繁體中文</a> &nbsp;|&nbsp; <a href="README.en.md">English</a></sub></p>

<p align="center">在手机上发现应用、安装表盘，在腕上管理文件、收发消息。</p>

<p align="center">
  <a href="assets/readme/devices-lit.webp"><img src="assets/readme/devices-lit.webp" width="100%" alt="Android 手机 | Android 手表 / Wear OS | Vela"></a>
</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/tree/aosp-app"><img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-C6540A?style=flat-square&amp;labelColor=303640&amp;logo=android&amp;logoColor=white"></a>
  <a href="https://github.com/typheye/wgpro/tree/aosp-wear"><img alt="Wear OS" src="https://img.shields.io/badge/Wear_OS-APK-C6540A?style=flat-square&amp;labelColor=303640"></a>
  <a href="https://github.com/typheye/wgpro/tree/vela-wear"><img alt="Vela RPK" src="https://img.shields.io/badge/Vela-RPK-C6540A?style=flat-square&amp;labelColor=303640"></a>
  <a href="https://github.com/typheye/wgpro/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/typheye/wgpro/total?style=flat-square&amp;labelColor=303640&amp;color=C6540A"></a>
  <a href="LICENSE"><img alt="GNU GPL v3" src="https://img.shields.io/badge/License-GPL--3.0-C6540A?style=flat-square&amp;labelColor=303640"></a>
</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/releases"><img alt="下载发行版" src="https://img.shields.io/badge/GitHub%20Releases-%E4%B8%8B%E8%BD%BD%E5%8F%91%E8%A1%8C%E7%89%88-C6540A?style=for-the-badge&amp;logo=github&amp;logoColor=white&amp;labelColor=303640"></a>
</p>

---

**使用前必读**

请从本仓库的 [Releases](https://github.com/typheye/wgpro/releases) 下载安装包。安装应用或表盘前，先核对设备型号和固件版本。同系列的标准版、NFC 版和 eSIM 版可能需要不同的文件。

设备 Auth Key 仅用于连接自己的设备。请勿在 Issues、截图或日志中公开密钥和登录二维码。

---

**选哪个安装包？**

<table>
  <thead>
    <tr><th width="460" align="left">安装设备</th><th width="540" align="left">下载文件</th></tr>
  </thead>
  <tbody>
    <tr><td><a href="https://github.com/typheye/wgpro/tree/aosp-app">Android 手机</a></td><td>手机端 APK（Android 7.0 及以上）</td></tr>
    <tr><td><a href="https://github.com/typheye/wgpro/tree/aosp-wear">Android 手表、手环或 Wear OS</a></td><td>穿戴端 APK（Android 7.0 及以上）</td></tr>
    <tr><td><a href="https://github.com/typheye/wgpro/tree/vela-wear">小米或 REDMI 的 Vela 设备</a></td><td>与设备代号匹配的 RPK</td></tr>
  </tbody>
</table>

<details>
<summary><strong>如何确认 Vela 设备代号？</strong></summary>

Xiaomi Watch S3 用 `n62`，S3 eSIM 用 `n62lte`。在[机型表](https://github.com/typheye/wgpro/tree/vela-wear#机型表)中找到完整型号，再下载文件名以对应代号开头的 RPK。

</details>

<details>
<summary><strong>如何从手机安装应用或表盘？</strong></summary>

适用于提供「本地安装」的手机版本和兼容的小米设备。

1. 在手机端打开「设备 → 穿戴设备 → +」，允许蓝牙扫描，选择自己的设备。
2. 添加兼容的小米蓝牙设备时，按提示输入设备的 Auth Key。等卡片显示「已连接」，点按卡片，选择「查看设备信息」。
3. 在「本地安装」中选择应用或表盘，等待设备确认安装结果。

</details>

<a id="source"></a>

<details>
<summary><strong>从源码构建</strong></summary>

选择目标平台，进入对应分支查看签名要求和构建步骤。

[`aosp-app`](https://github.com/typheye/wgpro/tree/aosp-app) | JDK 17 + Android SDK 36

```sh
git clone --single-branch -b aosp-app https://github.com/typheye/wgpro.git aosp-app
```

[`aosp-wear`](https://github.com/typheye/wgpro/tree/aosp-wear) | JDK 17 + Android SDK 35

```sh
git clone --single-branch -b aosp-wear https://github.com/typheye/wgpro.git aosp-wear
```

[`vela-wear`](https://github.com/typheye/wgpro/tree/vela-wear) | Node.js 18+ / npm

```sh
git clone --single-branch -b vela-wear https://github.com/typheye/wgpro.git vela-wear
```

</details>

---

**参与项目**

[反馈问题](https://github.com/typheye/wgpro/issues)时请附上设备型号、系统和应用版本、复现步骤及预期结果。请遮盖日志和截图中的账号、设备地址、密钥和登录二维码。

提交代码时，请将改动发往对应平台的分支，并说明在哪些设备上验证过。

---

**开源协议**

腕管 Pro 主要采用 [GNU GPL v3](LICENSE)。Android 手表和 Wear OS 客户端采用 [GNU AGPL v3](https://github.com/typheye/wgpro/blob/aosp-wear/LICENSE)。
