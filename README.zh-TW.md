<p align="center"><a href="README.md">简体中文</a> &nbsp;|&nbsp; <strong>繁體中文</strong> &nbsp;|&nbsp; <a href="README.en.md">English</a></p>

<p align="center">
  <img src="assets/readme/wgpro-2027.svg" width="96" height="96" alt="腕管 Pro">
</p>

<h1 align="center">腕管 Pro</h1>

<p align="center">用手機探索應用程式、安裝錶面，在手腕上管理檔案、收發訊息。</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/tree/aosp-app"><img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-C6540A?style=flat-square&amp;labelColor=303640&amp;logo=android&amp;logoColor=white"></a>
  <a href="https://github.com/typheye/wgpro/tree/aosp-wear"><img alt="Wear OS" src="https://img.shields.io/badge/Wear_OS-APK-C6540A?style=flat-square&amp;labelColor=303640"></a>
  <a href="https://github.com/typheye/wgpro/tree/vela-wear"><img alt="Vela RPK" src="https://img.shields.io/badge/Vela-RPK-C6540A?style=flat-square&amp;labelColor=303640"></a>
  <a href="https://github.com/typheye/wgpro/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/typheye/wgpro/total?style=flat-square&amp;labelColor=303640&amp;color=C6540A"></a>
  <a href="https://www.gnu.org/licenses/gpl-3.0.html"><img alt="GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPL--3.0%2B-C6540A?style=flat-square&amp;labelColor=303640"></a>
</p>

<p align="center">
  <a href="https://github.com/typheye/wgpro/releases"><img alt="下載發行版" src="https://img.shields.io/badge/GitHub%20Releases-%E4%B8%8B%E8%BC%89%E7%99%BC%E8%A1%8C%E7%89%88-C6540A?style=for-the-badge&amp;logo=github&amp;logoColor=white&amp;labelColor=303640"></a>
</p>

<p align="center">
  <a href="#source">取得原始碼</a> &nbsp;|&nbsp;
  <a href="https://github.com/typheye/wgpro/issues">回報問題</a>
</p>

---

<h3 align="center"><a href="https://github.com/typheye/wgpro/tree/aosp-app">Android 手機</a></h3>

<p align="center">在社群探索應用程式與錶面，連接小米穿戴裝置後直接安裝。</p>

<p align="center">
  <img src="assets/readme/phone-light.png" width="24%" alt="淺色啟動畫面">
  <img src="assets/readme/phone-dark.png" width="24%" alt="深色啟動畫面">
</p>

<h3 align="center"><a href="https://github.com/typheye/wgpro/tree/aosp-wear">Android 手錶與 Wear OS</a></h3>

<p align="center">從九宮格開啟檔案、應用程式和影音工具，圓形與方形螢幕都有對應版面。</p>

<p align="center">
  <img src="assets/readme/watch-home.svg" width="30%" alt="九宮格首頁">
  <img src="assets/readme/watch-launch.svg" width="30%" alt="啟動畫面">
</p>

<p align="center">九宮格首頁（Wear OS 模擬器） | 啟動畫面示意圖</p>

<h3 align="center"><a href="https://github.com/typheye/wgpro/tree/vela-wear">Vela 手錶與手環</a></h3>

<p align="center">依裝置型號選擇 RPK。一般手環透過手機連線，Pro 版和手錶使用裝置本身的網路。</p>

<p align="center">
  <img src="assets/readme/watch-s4-home.png" width="27%" alt="Xiaomi Watch S4">
  <img src="assets/readme/band9-home.png" width="15%" alt="Xiaomi Smart Band 9">
  <img src="assets/readme/band9pro-keyboard.png" width="22%" alt="Xiaomi Smart Band 9 Pro">
  <img src="assets/readme/redmi-watch5-home.png" width="28%" alt="REDMI Watch 5">
</p>

## 選擇適合你的版本

腕管 Pro 提供三種用戶端。先確認要安裝在哪一台裝置上，再到 [Releases](https://github.com/typheye/wgpro/releases) 選擇對應平台的發行版。

| 安裝裝置 | 下載檔案 | 主要功能 |
| --- | --- | --- |
| [Android 手機](https://github.com/typheye/wgpro/tree/aosp-app) | 手機版 APK \| Android 7.0+ | 瀏覽社群資源、連接小米穿戴裝置、安裝應用程式與錶面 |
| [Android 手錶或手環](https://github.com/typheye/wgpro/tree/aosp-wear) | 穿戴版 APK \| Android 7.0+ | 管理檔案與應用程式、播放影音，依圓形或方形螢幕調整版面 |
| [Wear OS 手錶](https://github.com/typheye/wgpro/tree/aosp-wear) | 穿戴版 APK | 與 Android 手錶共用用戶端，支援圓形螢幕與個人化主題 |
| [小米或 REDMI 的 Vela 裝置](https://github.com/typheye/wgpro/tree/vela-wear) | 符合裝置代號的 RPK | 瀏覽檔案、聊天、使用系統工具，介面適用於手錶和手環 |

> **相同系列也要確認版本。** Xiaomi Watch S3 的代號是 `n62`，S3 eSIM 則是 `n62lte`。請先查看 [裝置設定檔](https://github.com/typheye/wgpro/tree/vela-wear/profiles) 確認型號，再依檔名前綴選擇 RPK。

## 首次連線

1. 在手機上開啟裝置頁面，切換到穿戴裝置分頁，點選「+」。允許藍牙掃描後，選取自己的裝置。
2. 新增相容的小米藍牙裝置時，依提示輸入裝置的 Auth Key。等卡片顯示已連線後，點選卡片查看裝置資訊。
3. 在本機安裝區選擇應用程式或錶面，等待裝置確認安裝結果。

<a id="source"></a>

## 取得原始碼

各用戶端由獨立分支維護。請選擇下列其中一行指令，進入對應目錄後，依分支的 README 設定開發環境。

```sh
git clone --single-branch -b aosp-app https://github.com/typheye/wgpro.git aosp-app
git clone --single-branch -b aosp-wear https://github.com/typheye/wgpro.git aosp-wear
git clone --single-branch -b vela-wear https://github.com/typheye/wgpro.git vela-wear
```

兩個 Android 用戶端都使用 JDK 17 和各自的 Gradle Wrapper。Vela 版使用 Node.js 18+，依裝置設定檔建置。編譯前請確認所選分支的簽章需求。

## 參與專案

[回報問題](https://github.com/typheye/wgpro/issues) 時，請附上裝置型號、系統版本、用戶端版本、重現步驟與預期結果。分享記錄或螢幕截圖前，請遮住帳號、裝置位址、金鑰和登入 QR Code。提交程式碼時，請選擇對應的用戶端分支並註明測試過的裝置。

---

<p align="center">© 2025 wgpro 開發團隊 &nbsp;|&nbsp; <a href="https://www.gnu.org/licenses/gpl-3.0.html">GPL-3.0-or-later</a> &nbsp;|&nbsp; <a href="mailto:typheye@typheye.com">Typheye</a></p>
