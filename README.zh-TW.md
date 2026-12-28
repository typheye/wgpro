<p align="center">
  <img src="assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/readme/name-zh-dark.svg">
    <img src="assets/readme/name-zh.svg" width="171" height="54" alt="腕管 Pro">
  </picture><br>
  <sub><a href="README.md">简体中文</a> &nbsp;|&nbsp; <strong>繁體中文</strong> &nbsp;|&nbsp; <a href="README.en.md">English</a></sub></p>

<p align="center">用手機探索應用程式、安裝錶面，在手腕上管理檔案、收發訊息。</p>

<p align="center">
  <a href="assets/readme/devices-lit.webp"><img src="assets/readme/devices-lit.webp" width="100%" alt="Android 手機 | Android 手錶 / Wear OS | Vela"></a>
</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/tree/aosp-app"><img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-C6540A?style=flat-square&amp;labelColor=303640&amp;logo=android&amp;logoColor=white"></a>
  <a href="https://github.com/typheye/wgpro/tree/aosp-wear"><img alt="Wear OS" src="https://img.shields.io/badge/Wear_OS-APK-C6540A?style=flat-square&amp;labelColor=303640"></a>
  <a href="https://github.com/typheye/wgpro/tree/vela-wear"><img alt="Vela RPK" src="https://img.shields.io/badge/Vela-RPK-C6540A?style=flat-square&amp;labelColor=303640"></a>
  <a href="https://github.com/typheye/wgpro/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/typheye/wgpro/total?style=flat-square&amp;labelColor=303640&amp;color=C6540A"></a>
  <a href="LICENSE"><img alt="GNU GPL v3" src="https://img.shields.io/badge/License-GPL--3.0-C6540A?style=flat-square&amp;labelColor=303640"></a>
</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/releases"><img alt="下載發行版" src="https://img.shields.io/badge/GitHub%20Releases-%E4%B8%8B%E8%BC%89%E7%99%BC%E8%A1%8C%E7%89%88-C6540A?style=for-the-badge&amp;logo=github&amp;logoColor=white&amp;labelColor=303640"></a>
</p>

---

**使用前必讀**

請從本專案的 [Releases](https://github.com/typheye/wgpro/releases) 下載安裝檔。安裝應用程式或錶面前，請先確認裝置型號和韌體版本。同系列的標準版、NFC 版和 eSIM 版可能需要不同的檔案。

裝置 Auth Key 僅用於連接自己的裝置。請勿在 Issues、截圖或記錄中公開金鑰和登入 QR Code。

---

**該下載哪個安裝檔？**

<table>
  <thead>
    <tr><th width="460" align="left">安裝裝置</th><th width="540" align="left">下載檔案</th></tr>
  </thead>
  <tbody>
    <tr><td><a href="https://github.com/typheye/wgpro/tree/aosp-app">Android 手機</a></td><td>手機版 APK（Android 7.0 以上）</td></tr>
    <tr><td><a href="https://github.com/typheye/wgpro/tree/aosp-wear">Android 手錶、手環或 Wear OS</a></td><td>穿戴版 APK（Android 7.0 以上）</td></tr>
    <tr><td><a href="https://github.com/typheye/wgpro/tree/vela-wear">小米或 REDMI 的 Vela 裝置</a></td><td>符合裝置代號的 RPK</td></tr>
  </tbody>
</table>

<details>
<summary><strong>如何確認 Vela 裝置代號？</strong></summary>

Xiaomi Watch S3 使用 `n62`，S3 eSIM 使用 `n62lte`。請在[機型表](https://github.com/typheye/wgpro/tree/vela-wear#机型表)找到完整型號，再下載檔名以對應代號開頭的 RPK。

</details>

<details>
<summary><strong>如何用手機安裝應用程式或錶面？</strong></summary>

適用於提供本機安裝功能的手機版與相容的小米裝置。

1. 在手機上開啟裝置頁面，切換到穿戴裝置分頁，點選「+」。允許藍牙掃描後，選取自己的裝置。
2. 新增相容的小米藍牙裝置時，依提示輸入裝置的 Auth Key。等卡片顯示已連線後，點選卡片查看裝置資訊。
3. 在本機安裝區選擇應用程式或錶面，等待裝置確認安裝結果。

</details>

<a id="source"></a>

<details>
<summary><strong>從原始碼建置</strong></summary>

選擇目標平台，到對應分支查看簽章需求和建置步驟。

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

**參與專案**

[回報問題](https://github.com/typheye/wgpro/issues)時，請附上裝置型號、系統和應用程式版本、重現步驟與預期結果。請遮住記錄和截圖中的帳號、裝置位址、金鑰與登入 QR Code。

提交程式碼時，請選擇對應平台的分支並註明測試過的裝置。

---

**開源授權**

腕管 Pro 主要採用 [GNU GPL v3](LICENSE)。Android 手錶與 Wear OS 用戶端採用 [GNU AGPL v3](https://github.com/typheye/wgpro/blob/aosp-wear/LICENSE)。
