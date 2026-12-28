<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-en-dark.svg">
    <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-en.svg" width="171" height="54" alt="WG Pro">
  </picture><br>
  <strong>Android watches and Wear OS</strong><br>
  <sub><a href="README.md">简体中文</a> &nbsp;|&nbsp; <a href="README.zh-TW.md">繁體中文</a> &nbsp;|&nbsp; <strong>English</strong></sub>
</p>

<p align="center">Manage files and apps, play media, and read messages on your watch or band.</p>

<p align="center"><sub>Android 7.0+ | open.cn.awg.pro | JDK 17</sub></p>

<p align="center"><a href="https://github.com/typheye/wgpro/tree/main">Project home</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/releases">Releases</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/issues">Report an issue</a></p>

---

**First launch**

1. Check that your device can run Android APKs. For Xiaomi devices running Vela, choose an RPK from the [Vela device list](https://github.com/typheye/wgpro/tree/vela-wear#机型表).
2. Open WG Pro on the wearable and select its screen shape during setup. Check that the clock, title, and last list item are visible.
3. Open the file manager to view a file or send it to the installer. Access depends on system permissions. Scan the QR code when prompted to sign in.

---

**Build a debug APK**

Install JDK 17 and Android SDK Platform 35. Set `sdk.dir` in the root `local.properties` file to your local SDK path.

The [build script](app/build.gradle) loads [local AARs and JARs](app/libs). A fresh checkout can build a debug APK directly. If the repository root contains `keystore.properties`, both debug and release builds use it. Check the signing key before updating an existing installation.

```sh
sh gradlew :app:assembleDebug
sh gradlew :app:testDebugUnitTest
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Check that the intended device is connected before running `sh gradlew :app:connectedDebugAndroidTest`.

<details>
<summary><strong>Source directories and device tests</strong></summary>

Paths below are relative to the [Java source directory](app/src/main/java/open/cn/awg/pro/).

| Feature | Entry points | What to test |
| --- | --- | --- |
| Screen layout | `core/ScreenShape.java`, `core/BaseAwgActivity.java`, `ui/widget/` | First and last rows and clock on round and rectangular screens |
| Files and installation | `file/`, `installer/`, `core/AppPaths.java` | Permission denial, opening files, and restoring the scroll position |
| Images and media | `viewer/`, `media/`, `music/` | Open a local file, pause playback, and exit |
| Accounts and chat | `account/`, `chat/` | Cancel sign-in, go offline, and reconnect |

Check [layout resources](app/src/main/res/layout/) and [device tests](app/src/androidTest/) when editing a screen. For local files and legacy plugins, check how `core/AppRuntimeBridge.java` is called.

</details>

---

**Contribute**

When [reporting an issue](https://github.com/typheye/wgpro/issues), include your device model, OS and app versions, steps to reproduce, and expected behavior. Redact account details, keys, device addresses, and login QR codes before sharing logs or screenshots.
