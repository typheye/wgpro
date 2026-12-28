<p align="center"><a href="README.md">简体中文</a> &nbsp;|&nbsp; <a href="README.zh-TW.md">繁體中文</a> &nbsp;|&nbsp; <strong>English</strong></p>

<p align="center">
  <img src="assets/readme/wgpro-2027.svg" width="96" height="96" alt="WG Pro">
</p>

<h1 align="center">WG Pro</h1>

<p align="center">Discover apps and install watch faces from your phone. Manage files and chat from your wrist.</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/tree/aosp-app"><img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-C6540A?style=flat-square&amp;labelColor=303640&amp;logo=android&amp;logoColor=white"></a>
  <a href="https://github.com/typheye/wgpro/tree/aosp-wear"><img alt="Wear OS" src="https://img.shields.io/badge/Wear_OS-APK-C6540A?style=flat-square&amp;labelColor=303640"></a>
  <a href="https://github.com/typheye/wgpro/tree/vela-wear"><img alt="Vela RPK" src="https://img.shields.io/badge/Vela-RPK-C6540A?style=flat-square&amp;labelColor=303640"></a>
  <a href="https://github.com/typheye/wgpro/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/typheye/wgpro/total?style=flat-square&amp;labelColor=303640&amp;color=C6540A"></a>
  <a href="https://www.gnu.org/licenses/gpl-3.0.html"><img alt="GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPL--3.0%2B-C6540A?style=flat-square&amp;labelColor=303640"></a>
</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/releases"><img alt="Download releases" src="https://img.shields.io/badge/GitHub%20Releases-Download%20releases-C6540A?style=for-the-badge&amp;logo=github&amp;logoColor=white&amp;labelColor=303640"></a>
</p>

<p align="center">
  <a href="#source">Get the source</a> &nbsp;|&nbsp;
  <a href="https://github.com/typheye/wgpro/issues">Report an issue</a>
</p>

---

<h3 align="center"><a href="https://github.com/typheye/wgpro/tree/aosp-app">Android phones</a></h3>

<p align="center">Browse community apps and watch faces, then install them on a connected Xiaomi wearable.</p>

<p align="center">
  <img src="assets/readme/phone-light.png" width="24%" alt="Light launch screen">
  <img src="assets/readme/phone-dark.png" width="24%" alt="Dark launch screen">
</p>

<h3 align="center"><a href="https://github.com/typheye/wgpro/tree/aosp-wear">Android watches and Wear OS</a></h3>

<p align="center">Open files, apps, and media tools from a grid that adapts to round and rectangular displays.</p>

<p align="center">
  <img src="assets/readme/watch-home.svg" width="30%" alt="Home grid">
  <img src="assets/readme/watch-launch.svg" width="30%" alt="Launch screen">
</p>

<p align="center">Home grid (Wear OS emulator) | Launch screen mockup</p>

<h3 align="center"><a href="https://github.com/typheye/wgpro/tree/vela-wear">Vela watches and bands</a></h3>

<p align="center">Choose the RPK for your model. Standard bands connect through your phone, while Pro bands and watches use their own network connection.</p>

<p align="center">
  <img src="assets/readme/watch-s4-home.png" width="27%" alt="Xiaomi Watch S4">
  <img src="assets/readme/band9-home.png" width="15%" alt="Xiaomi Smart Band 9">
  <img src="assets/readme/band9pro-keyboard.png" width="22%" alt="Xiaomi Smart Band 9 Pro">
  <img src="assets/readme/redmi-watch5-home.png" width="28%" alt="REDMI Watch 5">
</p>

## Choose your app

WG Pro has three clients. Find the device you want to install WG Pro on, then look for its platform on the [Releases page](https://github.com/typheye/wgpro/releases).

| Install on | Download | Features |
| --- | --- | --- |
| [Android phone](https://github.com/typheye/wgpro/tree/aosp-app) | Phone APK \| Android 7.0+ | Browse community resources, connect Xiaomi wearables, and install apps and watch faces |
| [Android watch or band](https://github.com/typheye/wgpro/tree/aosp-wear) | Wearable APK \| Android 7.0+ | Manage files and apps, play media, and choose a layout for round or rectangular screens |
| [Wear OS watch](https://github.com/typheye/wgpro/tree/aosp-wear) | Wearable APK | Uses the same app as Android watches, with round-screen layouts and customizable themes |
| [Xiaomi or REDMI wearable running Vela](https://github.com/typheye/wgpro/tree/vela-wear) | RPK for your device codename | Browse files, chat, and use system tools on a watch or band |

> **Check the exact model.** The Xiaomi Watch S3 uses `n62`, while the S3 eSIM uses `n62lte`. Find your model in the [device profiles](https://github.com/typheye/wgpro/tree/vela-wear/profiles) and choose the RPK whose filename starts with that codename.

## Connect your first device

1. On your phone, open the wearables tab under Devices and tap **+**. Allow Bluetooth scanning and select your device.
2. For compatible Xiaomi Bluetooth devices, enter the device’s Auth Key when prompted. Wait until the card shows a connected status, then tap it and open the device information screen.
3. In the local installation section, select an app or watch face and wait for the wearable to confirm the result.

<a id="source"></a>

## Get the source

Each client lives on a separate branch. Run one of the commands below, open the resulting directory, and follow its README to set up your environment.

```sh
git clone --single-branch -b aosp-app https://github.com/typheye/wgpro.git aosp-app
git clone --single-branch -b aosp-wear https://github.com/typheye/wgpro.git aosp-wear
git clone --single-branch -b vela-wear https://github.com/typheye/wgpro.git vela-wear
```

Both Android clients use JDK 17 and their own Gradle wrappers. The Vela client uses Node.js 18+ and builds a separate package for each device profile. Check the signing requirements on your branch before building.

## Contribute

When [reporting an issue](https://github.com/typheye/wgpro/issues), include your device model, OS and app versions, steps to reproduce, and expected behavior. Remove account details, device addresses, keys, and login QR codes from logs and screenshots. For code changes, target the relevant client branch and list the devices you tested.

---

<p align="center">© 2025 wgpro contributors &nbsp;|&nbsp; <a href="https://www.gnu.org/licenses/gpl-3.0.html">GPL-3.0-or-later</a> &nbsp;|&nbsp; <a href="mailto:typheye@typheye.com">Typheye</a></p>
