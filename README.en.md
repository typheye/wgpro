<p align="center">
  <img src="assets/readme/wgpro.png" width="84" height="84" alt="WGPro">
</p>

<h1 align="center">WGPro</h1>

<p align="center">Discover apps and install watch faces from your phone. Manage files and chat from your wrist.</p>

<p align="center"><a href="README.md">简体中文</a> &nbsp;·&nbsp; <a href="README.zh-TW.md">繁體中文</a> &nbsp;·&nbsp; <strong>English</strong></p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/releases"><strong>Download releases</strong></a> &nbsp;·&nbsp;
  <a href="#source">Get the source</a> &nbsp;·&nbsp;
  <a href="https://github.com/typheye/wgpro/issues">Report an issue</a>
</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/tree/aosp-app"><img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-237A57?style=flat-square&amp;logo=android&amp;logoColor=white"></a>
  <a href="https://github.com/typheye/wgpro/tree/aosp-wear"><img alt="Wear OS" src="https://img.shields.io/badge/Wear_OS-APK-425AB2?style=flat-square"></a>
  <a href="https://github.com/typheye/wgpro/tree/vela-wear"><img alt="Vela RPK" src="https://img.shields.io/badge/Vela-RPK-F28725?style=flat-square"></a>
  <a href="https://github.com/typheye/wgpro/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/typheye/wgpro/total?style=flat-square&amp;color=3576C4"></a>
  <a href="https://www.gnu.org/licenses/gpl-3.0.html"><img alt="GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPL--3.0%2B-6366A7?style=flat-square"></a>
</p>

<h3 align="center"><a href="https://github.com/typheye/wgpro/tree/aosp-app">Android phones</a> · <a href="https://github.com/typheye/wgpro/tree/aosp-wear">Android watches and Wear OS</a></h3>

<table align="center">
  <tr>
    <td width="33%" align="center" valign="middle"><img src="assets/readme/phone-light.png" width="100%" alt="Android phones · Light"></td>
    <td width="34%" align="center" valign="middle">
      <img src="assets/readme/wear-settings.png" width="100%" alt="Wear OS · Settings"><br>
      <img src="assets/readme/wear-theme.png" width="100%" alt="Wear OS · Theme">
    </td>
    <td width="33%" align="center" valign="middle"><img src="assets/readme/phone-dark.png" width="100%" alt="Android phones · Dark"></td>
  </tr>
</table>

<p align="center">The light and dark phone launch screens flank the app settings and theme screens from the Wear OS emulator.</p>

<h3 align="center"><a href="https://github.com/typheye/wgpro/tree/vela-wear">Vela watches and bands</a></h3>

<p align="center">
  <img src="assets/readme/watch-s4-home.png" width="27%" alt="Xiaomi Watch S4">
  <img src="assets/readme/band9-home.png" width="15%" alt="Xiaomi Smart Band 9">
  <img src="assets/readme/band9pro-keyboard.png" width="22%" alt="Xiaomi Smart Band 9 Pro">
  <img src="assets/readme/redmi-watch5-home.png" width="28%" alt="REDMI Watch 5">
</p>

## Choose your app

WGPro has three clients. Find the device you want to install WGPro on, then look for its platform on the [Releases page](https://github.com/typheye/wgpro/releases).

| Install on | Download | Features |
| --- | --- | --- |
| [Android phone](https://github.com/typheye/wgpro/tree/aosp-app) | Phone APK · Android 7.0+ | Browse community resources, connect Xiaomi wearables, and install apps and watch faces |
| [Android watch or band](https://github.com/typheye/wgpro/tree/aosp-wear) | Wearable APK · Android 7.0+ | Manage files and apps, play media, and choose a layout for round or rectangular screens |
| [Wear OS watch](https://github.com/typheye/wgpro/tree/aosp-wear) | Wearable APK | Uses the same app as Android watches, with round-screen layouts and customizable themes |
| [Xiaomi or REDMI wearable running Vela](https://github.com/typheye/wgpro/tree/vela-wear) | RPK for your device codename | Browse files, chat, and use system tools on a watch or band |

> **Check the exact model.** The Xiaomi Watch S3 uses `n62`, while the S3 eSIM uses `n62lte`. Find your model in the [device profiles](https://github.com/typheye/wgpro/tree/vela-wear/profiles) and choose the RPK whose filename starts with that codename.

## Connect your first device

1. On your phone, open the wearables tab under Devices and tap **+**. Allow Bluetooth scanning and select your device.
2. For compatible Xiaomi Bluetooth devices, enter the device’s Auth Key when prompted. Wait until the card shows a connected status, then tap it and open the device information screen.
3. In the local installation section, select an app or watch face and wait for the wearable to confirm the result.

On Vela, standard and NFC editions of Xiaomi Smart Band use the phone as a network bridge. Pro bands and watches use their own network connection.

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

<p align="center">© 2025 wgpro contributors &nbsp;·&nbsp; <a href="https://www.gnu.org/licenses/gpl-3.0.html">GPL-3.0-or-later</a> &nbsp;·&nbsp; <a href="mailto:typheye@typheye.com">Typheye</a></p>
