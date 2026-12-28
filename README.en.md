<p align="center">
  <img src="assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/readme/name-en-dark.svg">
    <img src="assets/readme/name-en.svg" width="171" height="54" alt="WG Pro">
  </picture><br>
  <sub><a href="README.md">简体中文</a> &nbsp;|&nbsp; <a href="README.zh-TW.md">繁體中文</a> &nbsp;|&nbsp; <strong>English</strong></sub></p>

<p align="center">Discover apps and install watch faces from your phone. Manage files and chat from your wrist.</p>

<p align="center">
  <a href="assets/readme/devices-lit.webp"><img src="assets/readme/devices-lit.webp" width="100%" alt="Android phones | Android / Wear OS | Vela"></a>
</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/tree/aosp-app"><img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-C6540A?style=flat-square&amp;labelColor=303640&amp;logo=android&amp;logoColor=white"></a>
  <a href="https://github.com/typheye/wgpro/tree/aosp-wear"><img alt="Wear OS" src="https://img.shields.io/badge/Wear_OS-APK-C6540A?style=flat-square&amp;labelColor=303640"></a>
  <a href="https://github.com/typheye/wgpro/tree/vela-wear"><img alt="Vela RPK" src="https://img.shields.io/badge/Vela-RPK-C6540A?style=flat-square&amp;labelColor=303640"></a>
  <a href="https://github.com/typheye/wgpro/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/typheye/wgpro/total?style=flat-square&amp;labelColor=303640&amp;color=C6540A"></a>
  <a href="LICENSE"><img alt="GNU GPL v3" src="https://img.shields.io/badge/License-GPL--3.0-C6540A?style=flat-square&amp;labelColor=303640"></a>
</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/releases"><img alt="Download releases" src="https://img.shields.io/badge/GitHub%20Releases-Download%20releases-C6540A?style=for-the-badge&amp;logo=github&amp;logoColor=white&amp;labelColor=303640"></a>
</p>

---

**Before you install**

Download packages from this repository’s [Releases](https://github.com/typheye/wgpro/releases). Check your device model and firmware version before installing an app or watch face. Standard, NFC, and eSIM editions may require different files.

Use the Auth Key only to connect your own device. Keep keys and login QR codes out of public issues, screenshots, and logs.

---

**Which package do I need?**

<table>
  <thead>
    <tr><th width="460" align="left">Install on</th><th width="540" align="left">Download</th></tr>
  </thead>
  <tbody>
    <tr><td><a href="https://github.com/typheye/wgpro/tree/aosp-app">Android phone</a></td><td>Phone APK (Android 7.0 or later)</td></tr>
    <tr><td><a href="https://github.com/typheye/wgpro/tree/aosp-wear">Android watch, band, or Wear OS watch</a></td><td>Wearable APK (Android 7.0 or later)</td></tr>
    <tr><td><a href="https://github.com/typheye/wgpro/tree/vela-wear">Xiaomi or REDMI device running Vela</a></td><td>RPK matching your device codename</td></tr>
  </tbody>
</table>

<details>
<summary><strong>How do I find my Vela codename?</strong></summary>

The Xiaomi Watch S3 uses `n62`, while the S3 eSIM uses `n62lte`. Find your exact model in the [device list](https://github.com/typheye/wgpro/tree/vela-wear#机型表) and download the RPK whose filename starts with that codename.

</details>

<details>
<summary><strong>How do I install an app or watch face from my phone?</strong></summary>

These steps apply to compatible Xiaomi devices and phone builds with local installation support.

1. On your phone, open the wearables tab under Devices and tap **+**. Allow Bluetooth scanning and select your device.
2. For compatible Xiaomi Bluetooth devices, enter the device’s Auth Key when prompted. Wait until the card shows a connected status, then tap it and open the device information screen.
3. In the local installation section, select an app or watch face and wait for the wearable to confirm the result.

</details>

<a id="source"></a>

<details>
<summary><strong>Build from source</strong></summary>

Choose a platform and check its branch for signing requirements and build steps.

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

**Contribute**

When [reporting an issue](https://github.com/typheye/wgpro/issues), include your device model, OS and app versions, steps to reproduce, and expected behavior. Redact account details, device addresses, keys, and login QR codes.

Target the relevant platform branch in your pull request and list the devices you tested.

---

**License**

Most of WG Pro is licensed under the [GNU GPL v3](LICENSE). The Android watch and Wear OS client is licensed under the [GNU AGPL v3](https://github.com/typheye/wgpro/blob/aosp-wear/LICENSE).
