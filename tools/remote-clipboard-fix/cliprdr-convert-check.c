/*
 * cliprdr-convert-check — 复现并验证 gnome-remote-desktop 的剪贴板转换。
 *
 * 模拟 grd-clipboard-rdp.c 的 convert_client_content_for_server()：
 *   RDP 客户端（Android App）对 CF_UNICODETEXT 的请求返回 UTF-16LE 文本，
 *   GRD 再查询 "text/plain" 取出 UTF-8 文本写入本机剪贴板。
 *
 * 未修复时输出字面量 \u4f60\u597d；LD_PRELOAD 加载 shim 后输出「你好」。
 *
 * 构建（需要系统已安装 libwinpr3）：
 *   gcc -O2 -Wall -o cliprdr-convert-check cliprdr-convert-check.c \
 *       -l:libwinpr3.so.3
 *
 * 运行：
 *   ./cliprdr-convert-check
 *   LD_PRELOAD=./grd-clipboard-utf8-shim.so ./cliprdr-convert-check
 */

#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>

typedef struct wClipboard wClipboard;

extern wClipboard *ClipboardCreate(void);
extern void ClipboardDestroy(wClipboard *clipboard);
extern uint32_t ClipboardGetFormatId(wClipboard *clipboard,
                                     const char *format_name);
extern int ClipboardSetData(wClipboard *clipboard, uint32_t format_id,
                            const void *data, uint32_t size);
extern void *ClipboardGetData(wClipboard *clipboard, uint32_t format_id,
                              uint32_t *size);

#define CF_UNICODETEXT 13

int main(void)
{
    /* "你好" + NUL，UTF-16LE，即客户端响应 CF_UNICODETEXT 的内容 */
    static const uint16_t text[] = { 0x4f60, 0x597d, 0x0000 };
    wClipboard *clipboard;
    uint32_t format_id;
    uint32_t size = 0;
    unsigned char *data;

    clipboard = ClipboardCreate();
    if (!clipboard)
    {
        fputs("ClipboardCreate failed\n", stderr);
        return 1;
    }

    if (!ClipboardSetData(clipboard, CF_UNICODETEXT, text,
                          (uint32_t) sizeof(text)))
    {
        fputs("ClipboardSetData failed\n", stderr);
        ClipboardDestroy(clipboard);
        return 2;
    }

    format_id = ClipboardGetFormatId(clipboard, "text/plain");
    data = (unsigned char *) ClipboardGetData(clipboard, format_id, &size);

    printf("format_id=%u data=%s\n", format_id, data ? (char *) data : "(null)");

    if (data)
    {
        printf("hex=");
        for (uint32_t i = 0; i < size && i < 32; ++i)
            printf("%02x", data[i]);
        putchar('\n');
    }

    free(data);
    ClipboardDestroy(clipboard);
    return 0;
}
