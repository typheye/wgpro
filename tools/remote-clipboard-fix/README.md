# 远程桌面粘贴变 `\uXXXX`：服务端修复

适用于本仓库远程桌面（RDP）客户端连接 **Linux / GNOME Remote Desktop** 的机器时，
粘贴中文、日文、俄文等非 ASCII 文本，对端收到字面量 `\u4f60\u597d` 的问题。

## 结论

问题不在 `aosp-app` 客户端，也不在 FreeRDP 的 Android JNI。根因在 RDP **服务端**：

- WinPR 3.32.2 起，剪贴板格式 `text/plain` 的语义改为「UTF 转义的 ASCII」，
  真正的 UTF-8 文本改为 `text/plain;charset=utf-8`
  （FreeRDP/FreeRDP#14112，上游认定为 intentional）。
- `gnome-remote-desktop` 直到 51.1 仍在剪贴板转换路径里固定查询 `text/plain`：
  - `convert_client_content_for_server()`：RDP 客户端 → 远端剪贴板（本问题方向）；
  - `cliprdr_client_format_data_request()`：远端剪贴板 → RDP 客户端。
- 于是远端把 UTF-16 文本转成 UTF-8 时，经过 `text/plain` 被转义成 `\uXXXX`。

上游修复为 GNOME MR !455，截至 2026-12-07：

- 未合并进 gnome-remote-desktop 51.1；
- Ubuntu 26.04 的 `gnome-remote-desktop 50.2-0ubuntu0.1` 不包含该补丁；
- Ubuntu 已确认该回归：<https://bugs.launchpad.net/bugs/2173975>（影响 24.04 与 26.04）。

同一台机器上的 WinPR 3.32.2 复现结果（即 GRD 的实际调用序列）：

```text
format_id=49154 data=\u4f60\u597d
hex=5c75346636305c753539376400
```

## 方案一：临时 shim（无需 root，立即生效，可撤销）

原理：通过 `LD_PRELOAD` 拦截 libwinpr3 的 `ClipboardGetFormatId()`，
把 `text/plain` 映射到 `text/plain;charset=utf-8`；老版本 WinPR 没有新格式名时
自动回退到原行为。

```bash
cd aosp-app/tools/remote-clipboard-fix
./apply-shim.sh      # 编译 shim、写入 systemd 用户覆盖、重启用户级服务
```

脚本会校验 shim 已加载到 `gnome-remote-desktop-daemon` 进程。
随后从手机 App 重新连接并粘贴中文验证；远端可用 `wl-paste` 检查。

撤销：

```bash
./revert-shim.sh
```

注意：

- 仅适用于**用户会话共享桌面**（`systemctl --user` 的
  `gnome-remote-desktop.service`，本机当前就是这种方式）。
- 如果使用系统级「Remote Login」（登录界面即 RDP，系统单元），
  要由 root 对 `/etc/systemd/system/gnome-remote-desktop.service` 做同样的
  `Environment=LD_PRELOAD=...` 覆盖。
- 这是进程内临时补丁，重启服务后需确认 shim 仍被加载；系统升级
  gnome-remote-desktop 后建议改用方案二并移除 shim。

## 方案二：正式回移 MR !455 并重编（长期方案）

需要 root 安装构建依赖。补丁见 `gnome-remote-desktop-mr455.patch`，
已核对可打在 50.2 上（4 行偏移）。

```bash
sudo apt build-dep gnome-remote-desktop
sudo apt install meson
apt-get source gnome-remote-desktop
cd gnome-remote-desktop-50.2
patch -p1 < /path/to/aosp-app/tools/remote-clipboard-fix/gnome-remote-desktop-mr455.patch
# 修改 debian/changelog，加一个本地版本号，避免被 apt 升级覆盖
dpkg-buildpackage -b -uc -us
sudo apt install ../gnome-remote-desktop_*.deb
systemctl --user restart gnome-remote-desktop
```

等 Ubuntu 或上游版本包含该修复后，升级并移除本地补丁即可。

## 方案三：降级 WinPR / FreeRDP（不推荐）

把 `libwinpr3-3`、`libfreerdp3-3`、`libfreerdp-server3-3` 降回 3.24.x
可绕过该语义变化，但 3.32.2 是安全更新，降级会重新暴露已修复漏洞，
且可能与其它软件包依赖冲突。仅在无法打补丁且能接受风险时使用。

## 客户端是否需要改

不需要。粘贴链路
`RdpSession.pasteViaClipboard` → `LibFreeRDP.sendClipboardData` →
JNI `freerdp_send_clipboard_data` → `text/plain`（UTF-8）
在客户端侧是正确的，服务端补丁上线后原样即可工作。

## 验证记录

本机环境：

- Ubuntu 26.04.1，`gnome-remote-desktop 50.2-0ubuntu0.1`
- `libwinpr3-3 / libfreerdp3-3 / libfreerdp-server3-3 3.32.2+dfsg-0ubuntu0.26.04.1`
- RDP 服务监听 `:3389`，用户级 `gnome-remote-desktop-daemon`，用户 `typheye`。

`cliprdr-convert-check.c` 直接复现 GRD 的转换调用：

```bash
gcc -O2 -Wall -o cliprdr-convert-check cliprdr-convert-check.c -l:libwinpr3.so.3
./cliprdr-convert-check                                                 # \u4f60\u597d
LD_PRELOAD=./grd-clipboard-utf8-shim.so ./cliprdr-convert-check         # 你好
```
