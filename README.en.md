<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-en-dark.svg">
    <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-en.svg" width="171" height="54" alt="WG Pro">
  </picture><br>
  <strong>Android phones</strong><br>
  <sub><a href="README.md">简体中文</a> &nbsp;|&nbsp; <a href="README.zh-TW.md">繁體中文</a> &nbsp;|&nbsp; <strong>English</strong></sub>
</p>

<p align="center">Browse community apps and resources, manage downloads, and run virtual Vela devices on your phone.</p>

<p align="center"><sub>Android 7.0+ | com.typheye.wgpro | JDK 17</sub></p>

<p align="center"><a href="https://github.com/typheye/wgpro/tree/main">Project home</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/releases">Releases</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/issues">Report an issue</a></p>

---

**Get started**

| Task | Where to start |
| --- | --- |
| Find an app or resource | Search the community by name and open the result to see versions and downloads. |
| Add a Xiaomi wearable | Connect it in Mi Fitness, then add it under Devices. |
| Try a Vela app | Create a virtual device under Wearables and start it to check its status. |
| Connect to a remote desktop | Add a host under Other devices. Requires ARM64 and Android 8.0 or later. |

---

**Build a debug APK**

Install JDK 17 and Android SDK Platform 36. Set `sdk.dir` in the root `local.properties` file to your local SDK path.

The [build script](app/build.gradle.kts) reads `keystore.properties` from the repository root during configuration. Both debug and release builds require signing credentials. Replace the placeholders below with the values for your own keystore.

```properties
release.store.file=/absolute/path/to/local.jks
release.store.password=YOUR_STORE_PASSWORD
release.key.alias=YOUR_KEY_ALIAS
release.key.password=YOUR_KEY_PASSWORD
```

Keep the keystore and credentials on your machine. An APK signed with a different key cannot update an existing installation.

```sh
sh gradlew :app:assembleDebug
sh gradlew :app:testDebugUnitTest
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Check that the intended device is connected before running `sh gradlew :app:connectedDebugAndroidTest`.

<details>
<summary><strong>Find code by feature</strong></summary>

- [User interface](app/src/main/java/com/typheye/wgpro/ui/) includes community, device, and settings screens.
- [Download manager](app/src/main/java/com/typheye/wgpro/core/download/) handles tasks, storage, and download server selection.
- [XMS](app/src/main/java/com/typheye/wgpro/core/xms/) communicates with Mi Fitness. The [Vela emulator](app/src/main/java/com/typheye/wgpro/core/emu/) manages virtual devices.
- The [FreeRDP runtime guide](third_party/remote/README.md) covers native library sources and verification.

</details>

---

**Contribute**

When [reporting an issue](https://github.com/typheye/wgpro/issues), include your device model, OS and app versions, steps to reproduce, and expected behavior. Redact account details, keys, device addresses, and login QR codes before sharing logs or screenshots.
