# AGENTS.md — 腕管Pro Android 穿戴端

本文件适用于 `aosp-wear/` 全目录。工作语言以中文为主；内容依据 `../_guide/` 和当前代码核对，核对日期：2026-11-16。

## 1. 工程定位与必读资料

- 这是 Android 穿戴端，包名 / namespace 为 `open.cn.awg.pro`。不是手机端 `com.typheye.wgpro`，也不是 Vela RPK 工程。
- 当前目录有独立 `.git`；父目录 `/home/typheye/Code/wgpro/` 不是统一 Git 仓库。修改、diff、提交均在本仓库核对。
- 先读 [交接](../_guide/aosp-wear/handoff.md)、[验证报告](../_guide/aosp-wear/verification.md)、[应用栏方案](../_guide/aosp-wear/watch-appbar-adaptation.md)，再按功能读 [总索引](../_guide/README.md)。
- `migration-inventory.md` 的「只迁了 12 页」以及方案第七节的早期待办已过时。2026-10-17 报告记载 69 页应用栏几何通过；这是历史结果，不是本次修改的验收结果。
- 旧交接的版本号、设备 serial、未提交文件数和行号不能当当前事实；版本以 `app/build.gradle` 为准，行为以当前实现和较新修订交叉核对。
- 手机端基础规范可作风格参考，但不能直接覆盖本端明确的应用栏、屏幕几何、夜间模式和 Native 运行时约定。

## 2. 环境、构建与目录

| 项目 | 当前基线 |
|---|---|
| 工具链 | JDK 17、AGP 8.5.2、工程 Wrapper Gradle 8.7 |
| SDK | `minSdk=24`、`targetSdk=28`、`compileSdk=35` |
| 编程方式 | Java + XML View，含旧生成页面及 Native 兼容封装 |
| 构建配置 | `app/build.gradle`、`build.gradle`、`settings.gradle` |
| Java 根目录 | `app/src/main/java/open/cn/awg/pro/` |
| 资源 / Manifest | `app/src/main/res/`、`app/src/main/AndroidManifest.xml` |
| 第三方本地依赖 | `app/libs/`；由 Gradle 收集 AAR/JAR |
| SDK 路径 | 本机 `/home/typheye/Android/Sdk`，通过 `local.properties` 配置 |

```bash
cd /home/typheye/Code/wgpro/aosp-wear
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :app:assembleDebug --console=plain
```

Debug APK：`app/build/outputs/apk/debug/app-debug.apk`。

- 按影响面运行 `:app:testDebugUnitTest`、`:app:lintDebug`；设备测试通过 `:app:connectedDebugAndroidTest`，均使用同一 JDK 17 和本工程 Wrapper。
- 单元测试在 `app/src/test/`；仪器测试在 `app/src/androidTest/`，含布局、Native 封装、列表位置、图片依赖、归档与 Shizuku 等测试。
- 签名由现有 `keystore.properties` 条件配置；保持升级兼容，缺签名材料时说明限制，不静默改用另一套发布签名。
- 不顺手升级 targetSdk、SDK/AGP 或本地依赖；旧插件、文件访问和系统能力受这些配置影响。
- `packaging.jniLibs` 与 `packaging.resources` 保持独立块，不能压成 Groovy 链式一行。不要重复引入已由 `xyz.doikki.videoplayer.ijk.aar` 包含的播放器类。
- Gradle/Android Studio 环境问题见 [环境指南](../_guide/android-studio-gradle-setup.md)，不靠删全局缓存解决。

## 3. 代码入口与兼容边界

以下路径相对于 Java 根目录。

| 任务 | 入口 |
|---|---|
| 页面公共行为 / 安全区 | `core/BaseAwgActivity.java`、`core/ScreenShape.java` |
| 屏幕形状、引导完成状态 | `core/AppPrefs.java`、引导 `OnboardingSetupActivity` |
| 毛玻璃与时间 | `ui/widget/BlurBarView.java`、`WatchTimeText.java`、`utils/FastBlur.java` |
| 旧运行时与文件路径 | `core/AppRuntimeBridge.java`、`AppPaths.java`、`NativeActions/NativeFiles/NativeHttp/NativeViewValues` 等 |
| 账户与扫码登录 | `account/`，先查 `TypheyeServiceBridge`、`TypheyeLoginActivity` |
| 聊天 / 插件 | `chat/`、`plugin/`，留意旧设置和桥接依赖 |
| 文件、安装、媒体、浏览器 | `file/`、`installer/`、`media/`、`music/`、`browser/`、`viewer/` |
| 设置 / 商店 / 工具 | `settings/`、`store/`、`tools/` |
| 样板布局 | `res/layout/settings.xml`、`main_activity.xml`（完整路径在 `app/src/main/` 下） |

- 用 `rg` 查布局 ID 和调用链；旧生成页面中的 `__layoutIsLoaded`、`wtab`、`e1` 等不是可以随意删除的冗余。
- 优先通过现有 Native 封装和 `AppPaths` 修改功能，不另造平行的文件根目录、状态源或运行时。
- 不在 Activity 字段初始化阶段构造需要 applicationContext 的 `AppRuntimeBridge(this)`；在 `onCreate` 等 context 已可用的阶段初始化。
- 网络、定位反编码、解压与文件操作放后台；回主线程更新并检查页面是否已退出。不要恢复主线程 `Geocoder.getFromLocation()`，它曾引发 ANR 并影响后续页面绘制。

## 4. 带时间应用栏：保持现有几何契约

### 4.1 布局与接线

- 每页 `app_bar` 为顶部 58dp 容器，在内容之后声明，使其覆盖在滚动内容之上。
- 统一保留 `blur_bar`、`watch_time`、`title_bar`、`appbar_action_left/right` 等既有 ID；基类按这些 ID 接线。
- `title_bar` 必须是 `TextView`，不能改成容器或依赖 compound drawable 承载 Action；已有代码强制转型并读取标题。
- 时间靠顶，标题行在其下，标题居中、单行跑马灯；按现有样板保留时间 6dp 顶距、34dp 标题行与 `-3dp` 行间位置。这里的既定负 margin 是本端应用栏方案，不扩散到其他布局。
- 内容从顶部布局，保留 `paddingTop=48dp`、`clipToPadding=false`；毛玻璃覆盖内容，不用 `layout_below=title_bar` 把整个内容推到栏下。
- 新迁移页的 `__layoutIsLoaded` 必须接入 `applyStandardScreenMode(rootId, contentRootId, R.id.title_bar)`，否则内容和按钮缺少安全区。
- 使用 `BaseAwgActivity` 的公共接线，避免重复设置栏点击/返回。标题为「菜单」的页面沿用其菜单态退出逻辑，不能误 finish；主页有自己的点击/返回语义，需单独核对。
- 不恢复旧 `NativeViewValues.padding(wtab, ...)` 给标题补上下 padding 的代码；它会使标题与按钮错位。其他 View（例如 `Title2`）上的 padding 不能误删。

### 4.2 安全区与毛玻璃

- `ScreenShape` 当前参数：内容圆屏内缩 14dp、Action 22dp、标题间隙 4dp、额外边距 8dp。
- 圆屏按「按钮圆完整落入屏幕圆」计算边缘，方屏左右 8dp；不要用固定像素替代几何计算。
- 手选屏幕形状优先于系统 `Configuration.isScreenRound()`；保留自动、圆屏、方屏、鸿蒙、其他各分支。
- `applyContentInsets()` 必须保留内容根原有顶部 padding。`text_viewer/image_viewer/text_editor/chat_room/x5_browser/chat_gpt/deep_seek` 等页面把顶部留白放在内容根，清零会导致正文被栏压住。
- `BlurBarView` 使用降采样、Java 模糊、渐隐遮罩与压暗；保留低版本兼容和刷新限帧，不直接换成仅新 Android 支持的 `RenderEffect`。
- 毛玻璃源要指向实际内容；主页是九宫格 `v7lb1`，不能按旧方案再绑定已经删除的 `xdbj5` 信息流。

## 5. 主页、设置与偏好存储

- 主页保留九宫格，返回键走退出确认；公告/推荐/广告/音乐/视频信息流、服务端 `homeshow` 下载和旧 `show(0/1/2)` 状态机已删除，不恢复。
- 指定启动沿用当前入口，不再增加「新版主页」选项。
- 设置与相关子页保留 MD3 卡片、MaterialSwitch/MaterialRadioButton、紧凑文字层级和长摘要跑马灯；不要恢复已移除的设置项长按「详细信息」。
- 不照搬手机屏幕字号和间距；检查圆屏、窄屏、长文案与开关下置排版，复用相邻设置页样式。
- 新屏幕形状与引导状态写入 `AppPrefs` 的 `wgpro_prefs.xml`：`screen_shape`、`device_setup_done`、`onboarding_done`。
- 历史 `settings/a3.inf` 仍有旧读取点与过渡镜像。迁移时先查全量读写者（含 chat/plugin/runtime bridge），迁完并回归前不能只删引导镜像；也不要把新状态继续写回散落 `.inf`。
- 旧报告列出的 10 个无新版应用栏页面是排查线索，实际迁移范围按当前任务决定，不因为读到旧待办就擅自批量重构。

## 6. 账户、API 与敏感数据

- 三站接口概览见 [API 汇总](../_guide/server-api-reference.md)，账户见 `../_guide/v2api_guide*.md`，社区见 `../_guide/v2otherapi_guide*.md`。同一文档后面的增补可能修正前面结论。
- 本端旧登录、cookie/WebView 与新接口并存，按当前 `TypheyeServiceBridge` 和页面实际协议处理；不能把手机端的 V2 默认策略直接套到所有穿戴功能。
- 采用 V2 的请求使用独立 `session_id + session_token` 和规定请求头；legacy cookie 不是 V2 token。临时网络失败不直接清空账户。
- 扫码登录保留 JSON 安全解析、`login_url` 兜底、轮询超时/重试以及空 cookie/uid 不落盘的保护；成功、拒绝、超时或离开页面后停止轮询。
- 用户 UID 按可能超过 32 位处理，不截断为 int。不能因模拟响应缺参就绕过真实鉴权。
- 头像使用 `res/api.php?action=file&path=club/pericon/<uid>`；legacy 上传使用 `account_avatar` 的 Bearer cookie 与 multipart `avatar`，V2 使用 `account_avatar2`。不恢复 `/src/up.php` 或直接 `/src/pericon/`。
- `res` 的 `/depends/` 和直接 `/storage/` 不作为客户端公开入口；使用 API 返回的现代代理/签名 URL。
- 不在日志、截图名、提交或文档中保存 cookie、token、登录二维码内容、签名密码、SSH 私钥或 PAT。

## 7. 验证与交付

1. 修改前检查本仓库 `git status --short`，保留用户已有改动；代码/资源改动至少运行 `:app:assembleDebug`。
2. 按影响范围选择已有单元/仪器测试。不要把「布局能编译」表述成设备功能通过；依赖硬件的 X5/定位/Shizuku/安装等功能单独说明条件。
3. 先 `adb devices -l` 确认目标；历史 `emulator-5554` 是圆屏 Wear AVD，`emulator-5556` 曾是 Vela/NuttX，两者不是可互换目标，serial 也不保证稳定。
4. 本端既有报告使用 Wear AVD 验证，可用于布局回归；手机端的真机要求不自动禁止本端 AVD。方屏/鸿蒙兼容性仍须对应真机验证，不能把强制方屏结果当真机验收。

   ```bash
   adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
   adb -s <serial> shell uiautomator dump /sdcard/wgpro-wear-ui.xml
   adb -s <serial> shell cat /sdcard/wgpro-wear-ui.xml
   adb -s <serial> exec-out screencap -p > /tmp/wgpro-wear-check.png
   ```

5. 应用栏复核：58dp 高、时间 HH:MM、标题非空且水平居中、标题与 Action 垂直中心对齐、按钮完整落在安全区；滚动时检查毛玻璃刷新和首行遮挡。旧 454×454/320dpi 的 227/70/89px 是该密度参考值，不能写死到代码。
6. 非导出页面优先从应用内导航或仪器测试进入，不因 `am start` 被拒就永久改为 exported。确需临时调试时单独备份，只做目标修改，验证后还原本次修改并重新构建；不能覆盖用户并行修改或把全量导出带入交付 APK。
7. 若更改了屏幕形状/尺寸、appops、常亮等测试设置，结束后恢复。不要擅自清除账户、文件或应用数据。
8. 无目标设备时完成可行的编译/静态检查并明确缺少的回归。纯文档修改只核对路径、命令和事实，不要求装机。
9. 交付说明具体修改、实际检查与未覆盖项；有 APK 时给出绝对路径和重点页面。除非任务已授权，不擅自提交、推送、发布或修改线上。

## 8. 服务端资料的使用边界

- 生产站已由旧香港节点迁到 `43.133.236.52:2233`，站点根仍为 `/www/wwwroot/TYPHEYE_CN/`，见 [首尔迁移记录](../_guide/server-migration-seoul-20261111.md)。旧连接脚本与文档地址先核对，不盲用。
- 线上变更仅在任务涉及且已授权时执行；先备份，做语法/接口与权限检查，并考虑 PHP OPcache 和客户端缓存。历史部署脚本、SQL 和待办不是执行授权。
- 具体运维参考 `server-backup-ops.md`、`server-php84-upgrade.md`、`server-databases.md`、`server-access-recovery.md`；实时、积分、支付和内测按 `realtime-gateway-ops.md`、`points-notes.md`、`pay-notes.md`、`wgpro-beta-pages.md` 查证。
