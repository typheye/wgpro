/*
 * grd-clipboard-utf8-shim — 临时修复 gnome-remote-desktop 在 WinPR >= 3.32.2
 * 上把 UTF-8 文本当成 "text/plain"（转义 ASCII）处理的问题。
 *
 * 背景：
 *   WinPR 3.32.2 起，"text/plain" 的语义改为 UTF 转义的 ASCII 文本，
 *   真正的 UTF-8 文本改用 "text/plain;charset=utf-8"。
 *   gnome-remote-desktop <= 51.1 仍在 clipboard 转换路径里固定查询
 *   "text/plain"，于是中文/日文/俄文等非 ASCII 文本在远端被写成字面量
 *   \uXXXX 转义串。上游修复为 GNOME MR !455，尚未合并进发行版。
 *
 * 做法：
 *   拦截 libwinpr3 的 ClipboardGetFormatId()，把 "text/plain" 映射到
 *   "text/plain;charset=utf-8"（该格式在 3.32.2+ 中始终存在）。
 *   老版本 WinPR 找不到新格式名时自动回退到原来的 "text/plain"。
 *
 * 构建：
 *   gcc -shared -fPIC -O2 -Wall -o grd-clipboard-utf8-shim.so \
 *       grd-clipboard-utf8-shim.c -ldl
 *
 * 仅作为临时手段；长期方案是打上 gnome-remote-desktop MR !455 后重新构建。
 */

#define _GNU_SOURCE

#include <dlfcn.h>
#include <stdint.h>
#include <string.h>

typedef uint32_t (*ClipboardGetFormatIdFn)(void *clipboard,
                                           const char *format_name);

uint32_t ClipboardGetFormatId(void *clipboard, const char *format_name)
{
    static ClipboardGetFormatIdFn real_clipboard_get_format_id;
    static uint32_t utf8_text_format_id;

    if (!real_clipboard_get_format_id)
    {
        real_clipboard_get_format_id = (ClipboardGetFormatIdFn) dlsym(
            RTLD_NEXT, "ClipboardGetFormatId");

        if (!real_clipboard_get_format_id)
            return 0;
    }

    if (format_name && strcmp(format_name, "text/plain") == 0)
    {
        if (!utf8_text_format_id)
            utf8_text_format_id = real_clipboard_get_format_id(
                clipboard, "text/plain;charset=utf-8");

        if (utf8_text_format_id)
            return utf8_text_format_id;
    }

    return real_clipboard_get_format_id(clipboard, format_name);
}
