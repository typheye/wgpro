#!/usr/bin/env bash
# 撤销临时剪贴板修复。
set -euo pipefail

lib_dir="${XDG_DATA_HOME:-$HOME/.local/share}/remote-clipboard-fix"
unit_dir="${XDG_CONFIG_HOME:-$HOME/.config}/systemd/user/gnome-remote-desktop.service.d"
unit_conf="$unit_dir/10-clipboard-utf8-shim.conf"

rm -f "$unit_conf"
rmdir "$unit_dir" 2>/dev/null || true
rm -f "$lib_dir/grd-clipboard-utf8-shim.so"
rmdir "$lib_dir" 2>/dev/null || true

if systemctl --user cat gnome-remote-desktop >/dev/null 2>&1; then
    systemctl --user daemon-reload
    systemctl --user restart gnome-remote-desktop
fi

echo "已撤销临时剪贴板修复。"
