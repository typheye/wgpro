<p align="center">
  <img src="assets/readme/wgpro-2027.svg" width="96" height="96" alt="WG Pro">
</p>

<p align="center"><strong>WG Pro</strong></p>

<p align="center">Discover apps and install watch faces from your phone. Manage files and chat from your wrist.</p>

<p align="center"><sub><a href="README.md">简体中文</a> &nbsp;|&nbsp; <a href="README.zh-TW.md">繁體中文</a> &nbsp;|&nbsp; <strong>English</strong></sub></p>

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

<p align="center"><strong>Android phones</strong></p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/tree/aosp-app"><img src="assets/readme/phone-rounded.webp" width="100%" alt="Android phones | Light launch screen | Dark launch screen"></a>
</p>

<p align="center"><sub>Light launch screen | Dark launch screen</sub></p>

<p align="center"><strong>Android watches and Wear OS</strong></p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/tree/aosp-wear"><img src="assets/readme/wear-rounded.webp" width="100%" alt="Android watches and Wear OS | Launch screen | Home grid (illustrative mockups)"></a>
</p>

<p align="center"><sub>Launch screen | Home grid (illustrative mockups)</sub></p>

<p align="center"><strong>Vela watches and bands</strong></p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/tree/vela-wear"><img src="assets/readme/vela-rounded.webp" width="100%" alt="Vela watches and bands | Xiaomi Smart Band 9, Xiaomi Smart Band 9 Pro, REDMI Watch 5, Xiaomi Watch S4"></a>
</p>

<p align="center"><sub>Xiaomi Smart Band 9 | Xiaomi Smart Band 9 Pro | REDMI Watch 5 | Xiaomi Watch S4</sub></p>

---

**Choose your app**

WG Pro has three clients. Find the device you want to install WG Pro on, then look for its platform on the [Releases page](https://github.com/typheye/wgpro/releases).

| Install on | Download | Features |
| --- | --- | --- |
| [Android phone](https://github.com/typheye/wgpro/tree/aosp-app) | Phone APK \| Android 7.0+ | Browse community resources, connect Xiaomi wearables, and install apps and watch faces |
| [Android watch or band](https://github.com/typheye/wgpro/tree/aosp-wear) | Wearable APK \| Android 7.0+ | Manage files and apps, play media, and choose a layout for round or rectangular screens |
| [Wear OS watch](https://github.com/typheye/wgpro/tree/aosp-wear) | Wearable APK | Uses the same app as Android watches, with round-screen layouts and customizable themes |
| [Xiaomi or REDMI wearable running Vela](https://github.com/typheye/wgpro/tree/vela-wear) | RPK for your device codename | Browse files, chat, and use system tools on a watch or band |

> **Check the exact model.** The Xiaomi Watch S3 uses `n62`, while the S3 eSIM uses `n62lte`. Find your model in the [device profiles](https://github.com/typheye/wgpro/tree/vela-wear/profiles) and choose the RPK whose filename starts with that codename.

---

**Connect your first device**

1. On your phone, open the wearables tab under Devices and tap **+**. Allow Bluetooth scanning and select your device.
2. For compatible Xiaomi Bluetooth devices, enter the device’s Auth Key when prompted. Wait until the card shows a connected status, then tap it and open the device information screen.
3. In the local installation section, select an app or watch face and wait for the wearable to confirm the result.

---

<a id="source"></a>

**Get the source**

Each client lives on a separate branch. Run one of the commands below, open the resulting directory, and follow its README to set up your environment.

```sh
git clone --single-branch -b aosp-app https://github.com/typheye/wgpro.git aosp-app
git clone --single-branch -b aosp-wear https://github.com/typheye/wgpro.git aosp-wear
git clone --single-branch -b vela-wear https://github.com/typheye/wgpro.git vela-wear
```

Both Android clients use JDK 17 and their own Gradle wrappers. The Vela client uses Node.js 18+ and builds a separate package for each device profile. Check the signing requirements on your branch before building.

---

**Contribute**

When [reporting an issue](https://github.com/typheye/wgpro/issues), include your device model, OS and app versions, steps to reproduce, and expected behavior. Remove account details, device addresses, keys, and login QR codes from logs and screenshots. For code changes, target the relevant client branch and list the devices you tested.

---

<p align="center">© 2025 wgpro contributors &nbsp;|&nbsp; <a href="https://www.gnu.org/licenses/gpl-3.0.html">GPL-3.0-or-later</a> &nbsp;|&nbsp; <a href="mailto:typheye@typheye.com">Typheye</a></p>
