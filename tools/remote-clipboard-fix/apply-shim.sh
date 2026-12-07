#!/usr/bin/env bash
# 在用户会话中为 gnome-remote-desktop 加载临时剪贴板修复，无需 root。
#
# 适用：gnome-remote-desktop <= 51.1 + WinPR/libwinpr3 >= 3.32.2，
#       且使用「用户会话共享桌面」（systemctl --user 的
#       gnome-remote-desktop.service）而不是系统级 Remote Login。
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
lib_dir="${XDG_DATA_HOME:-$HOME/.local/share}/remote-clipboard-fix"
lib_path="$lib_dir/grd-clipboard-utf8-shim.so"
unit_dir="${XDG_CONFIG_HOME:-$HOME/.config}/systemd/user/gnome-remote-desktop.service.d"
unit_conf="$unit_dir/10-clipboard-utf8-shim.conf"

if ! command -v gcc >/dev/null 2>&1; then
    echo "缺少 gcc，无法编译 shim" >&2
    exit 1
fi

if ! systemctl --user cat gnome-remote-desktop >/dev/null 2>&1; then
    echo "未找到用户级 gnome-remote-desktop.service。" >&2
    echo "如果使用系统级 Remote Login，需要用 root 对系统单元做同样的配置。" >&2
    exit 1
fi

mkdir -p "$lib_dir" "$unit_dir"
gcc -shared -fPIC -O2 -Wall -o "$lib_path" \
    "$here/grd-clipboard-utf8-shim.c" -ldl

cat > "$unit_conf" <<EOF
[Service]
Environment=LD_PRELOAD=$lib_path
EOF

systemctl --user daemon-reload
systemctl --user restart gnome-remote-desktop

sleep 1
pid="$(systemctl --user show -p MainPID --value gnome-remote-desktop 2>/dev/null || true)"
if [[ -z "$pid" || "$pid" == "0" ]]; then
    pid="$(pgrep -n -f '^/usr/libexec/gnome-remote-desktop-daemon' || true)"
fi
if [[ -z "$pid" || "$pid" == "0" ]]; then
    echo "服务重启后未找到 gnome-remote-desktop-daemon 进程" >&2
    exit 1
fi

if ! grep -q 'grd-clipboard-utf8-shim\.so' "/proc/$pid/maps"; then
    echo "shim 未加载到进程 $pid，请检查 $unit_conf" >&2
    exit 1
fi

echo "已加载临时剪贴板修复：pid=$pid"
echo "shim:  $lib_path"
echo "配置:  $unit_conf"
echo "撤销：$here/revert-shim.sh"
