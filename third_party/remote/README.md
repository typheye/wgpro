# 远程桌面 FreeRDP 运行时

2026-11-17 从 `otodone/aosp-app` 的 `139321c` 迁入；业务代码位于
`app/src/main/java/com/typheye/remote/`。Java JNI 桥保留
`com.freerdp.freerdpcore` 原包名，因为 native 注册依赖该名称。

- FreeRDP 3.31.1-dev0，源构建版本头记录 revision `b2a1214`。
- ARM64 / API 26，NDK 29.0.13113456、CMake 3.31.6。
- OpenSSL 4.0.1、OpenH264 2.6.0、uriparser 1.0.2、cJSON 1.7.19。
- `native-manifest.json` 记录本次实际迁入的 10 个二进制文件哈希，不沿用源工程中不完整的清单。
- `jni/` 保存源工程实际使用的 JNI 源码，包含 cliprdr 完成回调与显示布局通道等修改；
  `android-cmake/`、`DepVersions.cmake`、`patches/` 保存其依赖构建配置。
- 许可证随应用打包到 `assets/remote-licenses/`；Java 桥文件继续保留 MPL 2.0 版权头。
- 原有 `useLegacyPackaging=true` 保持不变，避免影响 Vela 可执行文件。

## 检查与重建

日常 Android 构建直接使用当前原生库，不执行外部下载或 native 重建。

```bash
python3 tools/check-remote-native.py
```

检查哈希、ELF LOAD 段至少 16 KiB 对齐、DT_NEEDED 依赖闭包，以及已有 debug APK 的库条目。
这不等于已在 16 KiB 真机或 API 26 真机验证加载成功。

需要重建时，准备 FreeRDP 对应版本的独立源码目录，并在 `external/` 准备上述四个依赖的源码。
本地迁移时使用的完整准备目录为相邻 `otodone/aosp-app/third_party/FreeRDP`，没有将其 297 MiB
源码、依赖和生成文件复制到本仓库。该目录没有 Git 元数据，单凭版本头不能证明与上游
revision 完全一致，因此这里保存 JNI 和 Android 构建快照；不得宣称已独立验证完整可复现构建。

```bash
FREERDP_SOURCE_DIR=/path/to/prepared/FreeRDP bash tools/build-remote-freerdp.sh
```

脚本会将仓库中的 JNI/Android CMake 快照覆盖到提供的**独立源码目录**后构建，
输出只在本项目 `build/remote-freerdp/`，不会清理全局缓存。重建后需重新记录原生库哈希、
执行 Android 构建及 ARM64 真机会话测试。本次迁移没有重新编译这些原生库。

## 宿主适配

- 腕管 Pro `minSdk=24` 保持原值；远程桌面入口限制 API 26+ / ARM64，缺失 native 时显示失败态。
- 远程主机资料使用独立 Keystore 加密 prefs；加密失败不回退明文，备份及设备迁移排除该文件。
- 去除原桥 `/cert:ignore`；未知证书由用户确认后按主机 ID 保存指纹，变化时再次确认。
  验证线程等待有界，退出、弹窗取消或离开前台会拒绝本次请求并唤醒等待。
- `BookmarkBase` 的 Parcel 布尔读写改为整数，避免依赖 API 29。
- 退出时释放会话，按源工程当前行为关闭自动重连，键盘出现不重建连接。
- 设置页复用 `SettingsActivity` 的 Fragment 容器和 `AppUtils.applyFragmentTransition()` 四组动画。

## 本次迁移验证（2026-11-17）

- Debug APK 构建通过；20 项 JVM 单元测试通过；Android 多点触控测试源码编译通过。
- 10 个原生库的哈希、16 KiB LOAD 对齐、依赖闭包和 APK 打包条目检查通过；APK 内含 7 个许可证/说明文件。
- 全工程 Lint 未通过：85 项错误、534 项警告，迁入的 remote 包、FreeRDP Java 桥和新增资源没有 Lint 错误。
  首项错误位于既有 `AppUtils.java:144`，minSdk 24 下调用 API 25 的 `ShortcutManager`。
- `adb devices -l` 无连接设备，尚未验证真机界面、实际 RDP 连接、旋转/键盘及证书交互；仪器测试未执行。
- 本次没有重新构建 FreeRDP 原生库，没有提交、推送或发布。

## 界面统一修订（2026-11-17）

- 添加/编辑连接资料改为 `AddDeviceActivity.MODE_REMOTE` 挂载 `RemoteHostEditorFragment`，移除独立编辑 Activity；复用应用栏毛玻璃、状态栏/导航栏和滚动安全区。
- 设备卡片仅显示连接/断开时间，点击复用 `sheet_device_detail`，提供进入会话、编辑设备信息、更多操作；长按与更多操作统一为设备管理（备注/移除）。
- 远程设置补充通用标题与配套矢量图标。会话使用 `WGProTheme` 从 Activity 主题读取完整 Compose 调色板，覆盖次级色和各层容器色；远端桌面画面和 letterbox 不受影响。
- Activity 创建即挂载准备状态，凭据读取完成后以状态更新进入会话，避免等待解密期间没有内容视图。
- 修订后 Debug 构建、20 项 JVM 测试、Android 测试源码编译及原生库检查通过；Lint 仍有 85 项全工程错误，remote 包及主题桥接代码没有 Lint 错误。
- 本机无 ADB 设备，尚未现场验证明暗/动态主题、系统栏、键盘和入场转场的实际效果。

## 返回前台的沉浸窗口修复（2026-11-17）

- 会话窗口沉浸状态由 `RemoteSessionActivity` 管理，在创建、恢复前台、重新获得焦点及配置变化时通过 `SystemBars` 重新应用 edge-to-edge、挖孔模式与隐藏系统栏，并请求刷新 insets。
- 移除 Compose 组合销毁时显示系统栏的副作用，避免返回前台/页面重建时窗口状态交错，形成横屏侧边空白。
- Debug 构建、20 项 JVM 测试、Android 测试源码编译通过；ADB 当前无连接设备，未实测切后台返回、弹窗关闭和横屏旋转。


## OtoDone 外观与编辑宿主修订（2026-11-18）

- 会话重新采用 OtoDoneTheme 的动态取色偏好、静态明暗回退色及黑色画布/连接遮罩；连接失败只保留原版「重试」按钮。
- `AddDeviceActivity` 的远程编辑模式不再设置整窗 `FLAG_SECURE`，保留登录密码对话框自身的安全标记，避免宿主毛玻璃快照受安全窗口标志影响。
- AddDeviceActivity 恢复前台时按当前明暗配置状态栏及导航栏图标，修正浅色模式反色。
- Debug 构建、20 项 JVM 单元测试、Android 测试源码编译及原生库检查通过；无真机连接，模糊与系统栏外观仍待设备回归。

## 服务端剪贴板 UTF-8 问题（2026-12-07）

对端为 Linux / GNOME Remote Desktop 且 WinPR >= 3.32.2 时，客户端粘贴中文等
非 ASCII 文本会以字面量 `\uXXXX` 落到远端剪贴板。根因是服务端仍把
`text/plain` 当作 UTF-8（3.32.2 起该格式改为转义 ASCII，UTF-8 改用
`text/plain;charset=utf-8`），客户端发送链路本身没有问题。

服务端临时 shim、上游 MR !455 补丁和验证工具见
[`tools/remote-clipboard-fix/`](../../tools/remote-clipboard-fix/README.md)。

## 设置行点击反馈颜色（2026-12-07）

设置首页「远程桌面」以及远程设置页、会话菜单里的行，按下时曾出现灰黑色遮罩，
而其他设置行是主题浅蓝高亮。根因在 `app/src/main/res/drawable/bg_remote_row.xml`：

- 该 drawable 写的是 `android:color="?attr/colorControlHighlight"`，没有 `android:` 前缀，
  取到的是 AppCompat/Material 的 `colorControlHighlight` 默认值（浅色下 `ripple_material_light`
  `#1F000000`，即灰黑遮罩）。
- 应用主题只覆盖了框架属性
  `<item name="android:colorControlHighlight">?attr/colorPrimaryContainer</item>`；
  普通设置行使用的 `?attr/selectableItemBackground`（框架 `item_background_material`）
  读的正是这个框架属性，所以是浅蓝。

修复方式：把 ripple 颜色改为 `?android:attr/colorControlHighlight`，与普通设置行同源；
mask 圆角同时从 12dp 收到 8dp，与 `Widget.WGPro.Card` 的 `cardCornerRadius` 对齐。
`fragment_settings_md3.xml`（`remote_row_settings`）、`fragment_remote_settings.xml`（7 行）
和 `remote_session_menu.xml`（2 行）共用这一个 drawable，无需逐行改背景。

后续新增远程设置行直接复用 `@drawable/bg_remote_row`，不要再自写 ripple 颜色，也不要把
背景换成 `?attr/selectableItemBackground` 的方形 foreground 水波纹。

验证：`:app:assembleDebug` 通过。改动时本机无 ADB 设备（`AAQO6HCIKZFAWOIF` 未连接），
真机按下列入口按压比色尚未执行：设置首页远程桌面行 vs 快捷菜单行、远程设置页任一行。
