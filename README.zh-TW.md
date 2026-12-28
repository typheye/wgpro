<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh-dark.svg">
    <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh.svg" width="171" height="54" alt="腕管 Pro">
  </picture><br>
  <strong>Vela 快應用程式</strong><br>
  <sub><a href="README.md">简体中文</a> &nbsp;|&nbsp; <strong>繁體中文</strong> &nbsp;|&nbsp; <a href="README.en.md">English</a></sub>
</p>

<p align="center">在小米和 REDMI 手錶、手環上瀏覽檔案、聊天和使用系統工具。</p>

<p align="center"><sub>17 款裝置 | RPK | Node.js 18+</sub></p>

<p align="center"><a href="https://github.com/typheye/wgpro/tree/main">專案首頁</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/releases">下載發行版</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/issues">回報問題</a></p>

---

<a id="机型表"></a>

**按型號選擇 RPK**

下載檔名以裝置代號開頭的安裝包。例如，Xiaomi Smart Band 10 使用 `o66cn`，NFC 版使用 `o66nfc`。點選代號可檢視完整設定。

| 裝置型號 | 代號 | 螢幕 |
| --- | --- | --- |
| Xiaomi Smart Band 9 | [n66cn](profiles/n66cn.json) | 192×490 |
| Xiaomi Smart Band 9 NFC | [n66nfc](profiles/n66nfc.json) | 192×490 |
| Xiaomi Smart Band 10 | [o66cn](profiles/o66cn.json) | 212×520 |
| Xiaomi Smart Band 10 NFC | [o66nfc](profiles/o66nfc.json) | 212×520 |
| Xiaomi Smart Band 11 | [q66cn](profiles/q66cn.json) | 212×520 |
| Xiaomi Smart Band 9 Pro | [n67cn](profiles/n67cn.json) | 336×480 |
| Xiaomi Smart Band 10 Pro | [p67cn](profiles/p67cn.json) | 336×480 |
| Xiaomi Watch S3 | [n62](profiles/n62.json) | 466×466 |
| Xiaomi Watch S3 eSIM | [n62lte](profiles/n62lte.json) | 466×466 |
| Xiaomi Watch S4 Sport | [n62s](profiles/n62s.json) | 466×466 |
| Xiaomi Watch S4 | [o62](profiles/o62.json) | 466×466 |
| Xiaomi Watch S4 eSIM | [o62lte](profiles/o62lte.json) | 466×466 |
| Xiaomi Watch S4 41mm | [o63](profiles/o63.json) | 466×466 |
| REDMI Watch 5 | [o65](profiles/o65.json) | 432×514 |
| REDMI Watch 5 eSIM | [o65m](profiles/o65m.json) | 432×514 |
| Xiaomi Watch S5 | [p62](profiles/p62.json) | 480×480 |
| REDMI Watch 6 | [p65](profiles/p65.json) | 432×514 |

普通手環和 NFC 版透過手機的 Interconnect 橋接聯網（`bridge`）。手環 Pro 與手錶透過裝置網路訪問代理服務（`proxy`）。

---

**建置單臺裝置的安裝包**

準備 Node.js 18+ 和 npm。在專案根目錄的 `sign/release/` 放入配套的 `private.pem` 和 `certificate.pem`。設定檢查與開發建置也會檢查這兩個檔案。請勿提交私鑰。

以 Xiaomi Smart Band 10 為例，其他裝置請替換代號。

```sh
npm ci
npm run check
npm run build:device -- o66cn --build
```

開啟 `dist/o66cn/build.json` 核對本次生成的 RPK 檔名與 SHA-256。開發建置關閉 JSC 和 Protobuf。需要驗證發行行為時，執行 `npm run release:device -- o66cn`，檢查報告中的 `buildMode` 和 `protobufEnabled`。

<details>
<summary><strong>發行建置與相容性</strong></summary>

發行包開啟 JSC。為避免異常重啟，[q66cn](profiles/q66cn.json)、[p67cn](profiles/p67cn.json)、[p62](profiles/p62.json)、[p65](profiles/p65.json) 禁用 Protobuf，其他機型預設開啟。

| 命令 | 用途 |
| --- | --- |
| `node scripts/build.js o66cn --check` | 只檢查指定裝置設定 |
| `npm start` | 按預設發行模式建置 Watch S5（p62） |
| `npm run build` / `npm run release` | 分別建置全部開發包或發行包 |
| `npm run lint` | 檢查公共原始碼，覆蓋層需另行驗證 |

</details>

<details>
<summary><strong>修改佈局、資源與聯網策略</strong></summary>

[建置指令碼](scripts/build.js) 先複製 [公共原始碼](src/)，再按裝置設定覆蓋檔案、移除不支援的頁面並裁剪資源。手環也使用 `watch` 工程型別，佈局寬度取實際螢幕寬度。瀏覽器和音樂播放器僅保留在手錶建置中。

- [普通手環與 NFC 版](variants/band/README.md) 共用藥丸屏佈局。[Band Pro](variants/band-pro/README.md) 直接從手錶佈局適配。
- 聯網問題先檢查 [請求封裝](src/utils/fetch.js) 和對應裝置的 `features.networkMode`。修改公共頁面後檢查覆蓋層是否存在同名檔案。
- 建置共用 `.work/` 與 `dist/`，請序列執行。全量結果見 `dist/build-index.json`。

</details>

---

**參與專案**

請在 [Issues](https://github.com/typheye/wgpro/issues) 中附上裝置型號、系統和應用版本、復現步驟與預期結果。分享記錄或截圖前請遮蓋帳號、金鑰、裝置地址和登入QR Code。
