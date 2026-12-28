<p align="center">
  <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/icon-round.svg" width="54" height="54" alt="">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-en-dark.svg">
    <img src="https://raw.githubusercontent.com/typheye/wgpro/main/assets/readme/name-en.svg" width="171" height="54" alt="WG Pro">
  </picture><br>
  <strong>Vela quick apps</strong><br>
  <sub><a href="README.md">简体中文</a> &nbsp;|&nbsp; <a href="README.zh-TW.md">繁體中文</a> &nbsp;|&nbsp; <strong>English</strong></sub>
</p>

<p align="center">Browse files, chat, and use system tools on Xiaomi and REDMI watches and bands.</p>

<p align="center"><sub>17 devices | RPK | Node.js 18+</sub></p>

<p align="center"><a href="https://github.com/typheye/wgpro/tree/main">Project home</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/releases">Releases</a> &nbsp;|&nbsp; <a href="https://github.com/typheye/wgpro/issues">Report an issue</a></p>

---

<a id="机型表"></a>

**Choose an RPK for your model**

Download the package whose filename starts with your device codename. Xiaomi Smart Band 10 uses `o66cn`, while the NFC edition uses `o66nfc`. Select a codename to see its full profile.

| Model | Codename | Display |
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

Standard and NFC bands use the phone’s Interconnect bridge (`bridge`). Pro bands and watches reach the proxy over their own network connection (`proxy`).

---

**Build for one device**

Install Node.js 18+ and npm. Place a matching `private.pem` and `certificate.pem` in `sign/release/` at the repository root. Configuration checks and development builds also require these files. Keep the private key out of Git.

This example targets Xiaomi Smart Band 10. Replace the codename for other models.

```sh
npm ci
npm run check
npm run build:device -- o66cn --build
```

Check the RPK filename and SHA-256 in `dist/o66cn/build.json`. Development builds disable JSC and Protobuf. To test a release, run `npm run release:device -- o66cn` and check `buildMode` and `protobufEnabled` in the report.

<details>
<summary><strong>Release builds and compatibility</strong></summary>

Release builds enable JSC. To prevent unexpected restarts, Protobuf is disabled for [q66cn](profiles/q66cn.json), [p67cn](profiles/p67cn.json), [p62](profiles/p62.json), and [p65](profiles/p65.json). Other devices enable it by default.

| Command | Purpose |
| --- | --- |
| `node scripts/build.js o66cn --check` | Validate one profile |
| `npm start` | Build a release for Watch S5 (p62) |
| `npm run build` / `npm run release` | Build all development or release packages |
| `npm run lint` | Check shared code. Validate overlays separately. |

</details>

<details>
<summary><strong>Layouts, assets, and networking</strong></summary>

The [build script](scripts/build.js) copies the [shared source](src/), applies profile overlays, removes unsupported pages, and trims assets. Bands also use the `watch` project type. Layout width matches the physical display. Only watch builds include the browser and music player.

- [Standard and NFC bands](variants/band/README.md) share a pill-shaped layout. [Band Pro](variants/band-pro/README.md) adapts the watch layout directly.
- For network issues, check the [request wrapper](src/utils/fetch.js) and the profile’s `features.networkMode`. After editing a shared page, check whether an overlay replaces the same file.
- Run builds sequentially because they share `.work/` and `dist/`. See `dist/build-index.json` for all results.

</details>

---

**Contribute**

When [reporting an issue](https://github.com/typheye/wgpro/issues), include your device model, OS and app versions, steps to reproduce, and expected behavior. Redact account details, keys, device addresses, and login QR codes before sharing logs or screenshots.
