<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh-dark.svg">
    <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh.svg" width="171" height="54" alt="腕管 Pro">
  </picture><br>
  <strong>Android 手錶與 Wear OS</strong><br>
  <sub><a href="README.md">简体中文</a> &nbsp;|&nbsp; <strong>繁體中文</strong> &nbsp;|&nbsp; <a href="README.en.md">English</a></sub>
</p>

<p align="center">在手錶或手環上管理檔案和應用、播放媒體、檢視訊息。</p>

<p align="center"><sub>Android 7.0+ | open.cn.awg.pro | JDK 17</sub></p>

<p align="center"><a href="https://github.com/typheye/wgpro/tree/main">專案首頁</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/releases">下載發行版</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/issues">回報問題</a></p>

---

**首次使用**

1. 確認裝置允許執行 Android APK。小米 Vela 裝置請前往 [Vela 機型表](https://github.com/typheye/wgpro/tree/vela-wear#机型表) 選擇 RPK。
2. 在穿戴裝置上開啟腕管 Pro，按實際螢幕形狀完成引導。檢查頂部時間、標題和底部列表項是否完整可見。
3. 開啟檔案管理，選擇檔案檢視內容或交給安裝器。檔案訪問和安裝能力取決於裝置系統授予的許可權。使用帳號功能時按頁面提示掃碼登入。

---

**建置除錯版**

準備 JDK 17 和 Android SDK Platform 35。在專案根目錄的 `local.properties` 中用 `sdk.dir` 指定本機 SDK 路徑。

[建置指令碼](app/build.gradle) 會載入 [本地 AAR 和 JAR](app/libs)。全新檢出可直接建置 Debug。根目錄已有 `keystore.properties` 時，Debug 和 Release 都會讀取其中的簽章設定。覆蓋安裝前請檢查簽章是否一致。

```sh
sh gradlew :app:assembleDebug
sh gradlew :app:testDebugUnitTest
```

APK 位於 `app/build/outputs/apk/debug/app-debug.apk`。確認連線的是目標裝置後，可用 `sh gradlew :app:connectedDebugAndroidTest` 執行裝置測試。

<details>
<summary><strong>原始碼目錄與裝置測試</strong></summary>

以下路徑相對於 [Java 原始碼目錄](app/src/main/java/open/cn/awg/pro/)。

| 功能 | 主要入口 | 建議驗證 |
| --- | --- | --- |
| 螢幕適配 | `core/ScreenShape.java`、`core/BaseAwgActivity.java`、`ui/widget/` | 圓屏與方屏的首行、末行和時間欄 |
| 檔案與安裝 | `file/`、`installer/`、`core/AppPaths.java` | 拒絕許可權、開啟檔案、返回原列表位置 |
| 圖片與音影片 | `viewer/`、`media/`、`music/` | 開啟本地檔案、暫停和退出 |
| 帳號與聊天 | `account/`、`chat/` | 登入取消、離線和恢復聯網 |

修改頁面時同時檢查 [佈局資源](app/src/main/res/layout/) 和 [裝置測試](app/src/androidTest/)。涉及本地檔案或舊外掛時，先核對 `core/AppRuntimeBridge.java` 的呼叫約定。

</details>

---

**參與專案**

請在 [Issues](https://github.com/typheye/wgpro/issues) 中附上裝置型號、系統和應用版本、復現步驟與預期結果。分享記錄或截圖前請遮蓋帳號、金鑰、裝置地址和登入QR Code。
