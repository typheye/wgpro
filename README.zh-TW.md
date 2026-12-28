<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh-dark.svg">
    <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh.svg" width="171" height="54" alt="腕管 Pro">
  </picture><br>
  <strong>Android 手機版</strong><br>
  <sub><a href="README.md">简体中文</a> &nbsp;|&nbsp; <strong>繁體中文</strong> &nbsp;|&nbsp; <a href="README.en.md">English</a></sub>
</p>

<p align="center">瀏覽社群應用和資源，管理下載，在手機上執行 Vela 模擬裝置。</p>

<p align="center"><sub>Android 7.0+ | com.typheye.wgpro | JDK 17</sub></p>

<p align="center"><a href="https://github.com/typheye/wgpro/tree/main">專案首頁</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/releases">下載發行版</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/issues">回報問題</a></p>

---

**從這裡開始**

| 想做什麼 | 開啟哪裡 |
| --- | --- |
| 查詢應用或資源 | 在社群搜尋名稱，進入詳情頁檢視版本與下載選項 |
| 新增小米穿戴裝置 | 先在小米運動健康中連線裝置，再到「裝置」頁新增 |
| 試用 Vela 應用 | 在「穿戴裝置」中建立模擬裝置，啟動後檢視執行狀態 |
| 連線遠端桌面 | 進入「其他裝置」新增主機，需要 ARM64 和 Android 8.0+ |

---

**建置除錯版**

準備 JDK 17 和 Android SDK Platform 36。在專案根目錄的 `local.properties` 中用 `sdk.dir` 指定本機 SDK 路徑。

[建置指令碼](app/build.gradle.kts) 在設定階段就會讀取根目錄的 `keystore.properties`。Debug 和 Release 都需要簽章材料。使用自己的本地金鑰庫，按以下格式填寫並替換所有佔位值。

```properties
release.store.file=/absolute/path/to/local.jks
release.store.password=YOUR_STORE_PASSWORD
release.key.alias=YOUR_KEY_ALIAS
release.key.password=YOUR_KEY_PASSWORD
```

請將金鑰庫和設定保留在本機。自簽章 APK 無法直接覆蓋簽章不同的已安裝版本。

```sh
sh gradlew :app:assembleDebug
sh gradlew :app:testDebugUnitTest
```

APK 位於 `app/build/outputs/apk/debug/app-debug.apk`。確認連線的是目標裝置後，可用 `sh gradlew :app:connectedDebugAndroidTest` 執行裝置測試。

<details>
<summary><strong>按功能查詢原始碼</strong></summary>

- [頁面與互動](app/src/main/java/com/typheye/wgpro/ui/) 包含社群、裝置和設定頁面。
- [下載管理](app/src/main/java/com/typheye/wgpro/core/download/) 負責下載任務、儲存和節點選擇。
- [XMS](app/src/main/java/com/typheye/wgpro/core/xms/) 負責與小米運動健康通訊。[Vela 模擬器](app/src/main/java/com/typheye/wgpro/core/emu/) 管理模擬例項。
- [FreeRDP 執行時](third_party/remote/README.md) 記錄遠端桌面的原生庫來源與檢查方法。

</details>

---

**參與專案**

請在 [Issues](https://github.com/typheye/wgpro/issues) 中附上裝置型號、系統和應用版本、復現步驟與預期結果。分享記錄或截圖前請遮蓋帳號、金鑰、裝置地址和登入QR Code。
