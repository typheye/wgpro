<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh-dark.svg">
    <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-zh.svg" width="171" height="54" alt="腕管 Pro">
  </picture><br>
  <strong>Vela 快应用</strong>
</p>

<p align="center">在小米和 REDMI 手表、手环上浏览文件、聊天和使用系统工具。</p>

<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/vela-rounded.webp" width="58%" alt="Vela 快应用界面示意">
</p>

<p align="center"><sub>17 款设备 | RPK | Node.js 18+</sub></p>

<p align="center"><a href="https://github.com/typheye/wgpro/tree/main">项目首页</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/releases">下载发行版</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/issues">反馈问题</a></p>

<a id="机型表"></a>

**按型号选择 RPK**

下载文件名以设备代号开头的安装包。例如，Xiaomi Smart Band 10 使用 `o66cn`，NFC 版使用 `o66nfc`。点击代号可查看完整配置。

| 设备型号 | 代号 | 屏幕 |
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

普通手环和 NFC 版通过手机的 Interconnect 桥接联网（`bridge`）。手环 Pro 与手表通过设备网络访问代理服务（`proxy`）。

**构建单台设备的安装包**

准备 Node.js 18+ 和 npm。在项目根目录的 `sign/release/` 放入配套的 `private.pem` 和 `certificate.pem`。配置检查与开发构建也会检查这两个文件。请勿提交私钥。

以 Xiaomi Smart Band 10 为例，其他设备请替换代号。

```sh
npm ci
npm run check
npm run build:device -- o66cn --build
```

打开 `dist/o66cn/build.json` 核对本次生成的 RPK 文件名与 SHA-256。开发构建关闭 JSC 和 Protobuf。需要验证发布行为时，运行 `npm run release:device -- o66cn`，检查报告中的 `buildMode` 和 `protobufEnabled`。

<details>
<summary><strong>发布构建与兼容性</strong></summary>

发布包开启 JSC。为避免异常重启，[q66cn](profiles/q66cn.json)、[p67cn](profiles/p67cn.json)、[p62](profiles/p62.json)、[p65](profiles/p65.json) 禁用 Protobuf，其他机型默认开启。

| 命令 | 用途 |
| --- | --- |
| `node scripts/build.js o66cn --check` | 只检查指定设备配置 |
| `npm start` | 按默认发布模式构建 Watch S5（p62） |
| `npm run build` / `npm run release` | 分别构建全部开发包或发布包 |
| `npm run lint` | 检查公共源码，覆盖层需另行验证 |

</details>

<details>
<summary><strong>修改布局、资源与联网策略</strong></summary>

[构建脚本](scripts/build.js) 先复制 [公共源码](src/)，再按设备配置覆盖文件、移除不支持的页面并裁剪资源。手环也使用 `watch` 工程类型，布局宽度取实际屏幕宽度。浏览器和音乐播放器仅保留在手表构建中。

- [普通手环与 NFC 版](variants/band/README.md) 共用药丸屏布局。[Band Pro](variants/band-pro/README.md) 直接从手表布局适配。
- 联网问题先检查 [请求封装](src/utils/fetch.js) 和对应设备的 `features.networkMode`。修改公共页面后检查覆盖层是否存在同名文件。
- 构建共用 `.work/` 与 `dist/`，请串行运行。全量结果见 `dist/build-index.json`。

</details>

---

**参与项目**

请在 [Issues](https://github.com/typheye/wgpro/issues) 中附上设备型号、系统和应用版本、复现步骤与预期结果。分享日志或截图前请遮盖账号、密钥、设备地址和登录二维码。

<p align="center"><sub>© 2025 wgpro 开发团队 &nbsp;|&nbsp; <a href="LICENSE">GPL-3.0-or-later</a> &nbsp;|&nbsp; <a href="mailto:typheye@typheye.com">Typheye</a></sub></p>
