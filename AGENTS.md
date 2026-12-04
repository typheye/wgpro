# AGENTS.md — 腕管Pro Android 手机端

本文件适用于 `aosp-app/` 全目录。面向接手本工程的开发者和智能体；工作语言以中文为主。
内容依据相邻 `../_guide/` 与当前工程核对，核对日期：2026-11-16。

## 1. 工程边界与资料优先级

- 当前目录是独立 Git 仓库；`/home/typheye/Code/wgpro/` 是工作区集合，不能在父目录执行本工程的 Git 操作。
- `aosp-app` 是 Android 手机客户端；`../aosp-wear/` 是 Android 穿戴端；`../vela-wear/` 是 Vela 设备端统一维护主线。不要混用三端包名、构建命令和 UI 规范。
- 先读 [客户端基础规范](../_guide/app-ui-spec.md)、[最新变更](../_guide/changes-2026-11.md)、[文档索引](../_guide/README.md)，再按任务读专题。
- `_guide` 是历史记录与维护资料的集合，不是所有内容都代表当前状态。当前任务要求优先；实现事实需核对当前代码及较新的修订。遇到冲突先查证，不恢复已废弃方案。
- 已知旧资料偏差：不再只有手机端有 Git；生产机已迁移首尔；`Points.java` 已接入真实积分；模拟设备页已实现；预测性返回实验已整体移除；实验 BES QEMU 与旧 adb 原生库已从正式包移除。

## 2. 环境、构建与产物

| 项目 | 当前入口 / 基线 |
|---|---|
| 应用标识 / namespace | `com.typheye.wgpro` |
| 主要代码 | `app/src/main/java/com/typheye/wgpro/`，以 Java + XML View 为主 |
| 资源 / Manifest | `app/src/main/res/`、`app/src/main/AndroidManifest.xml` |
| 构建配置 | `app/build.gradle.kts`、`build.gradle.kts`、`settings.gradle.kts` |
| 工具链 | JDK 17；AGP 8.9.1；工程 Wrapper Gradle 8.11.1 |
| SDK | `minSdk=24`、`targetSdk=36`、`compileSdk=36` |
| 版本信息 | 以 `app/build.gradle.kts` 为准，不从旧交接或 Manifest 推断 |
| 本机 Android SDK | `/home/typheye/Android/Sdk`，通过 `local.properties` 配置 |

```bash
cd /home/typheye/Code/wgpro/aosp-app
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 sh gradlew :app:assembleDebug --console=plain
```

- Debug APK：`app/build/outputs/apk/debug/app-debug.apk`。
- 按需单元测试：`JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 sh gradlew :app:testDebugUnitTest --console=plain`。
- 按需静态检查：`JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 sh gradlew :app:lintDebug --console=plain`。
- 仪器测试在 `app/src/androidTest/`，通过 `:app:connectedDebugAndroidTest` 运行；先确认连接的是本任务目标设备。
- `keystore.properties` 在配置阶段直接加载，debug/release 都使用现有签名配置。缺失时说明环境缺项；不要自动换成临时签名或把密码写入文档。
- 修改 SQLite schema/version 后必须同时重建当前要安装的 debug 或 release APK；不能用旧包覆盖已升级的本地数据库，否则会触发 `Can't downgrade database from version N to M`。发布产物与 `app/build/outputs` 的版本必须一致。
- 常规增量构建不需要先 `clean`。不要清空全局 Gradle 缓存或修改 Wrapper URL 来掩盖依赖问题。
- Android Studio 同步/源码包重复下载问题见 [Gradle 环境指南](../_guide/android-studio-gradle-setup.md)。Wrapper 镜像与 Kotlin DSL 源码包下载是两条链路。

## 3. 修改入口

以下代码路径均相对于 `app/src/main/java/com/typheye/wgpro/`。

| 任务 | 先查这里 |
|---|---|
| 首页、发现、设备、我的 | `ui/main/`、`ui/main/mainFragments/` |
| 社区、搜索、应用/资源/用户详情、会话列表 | `ui/function/community/`；二级页公共基类 `BaseSectionActivity` |
| 设置、引导、内置浏览器 | `ui/function/`、`ui/oobe/`；按实际类名搜索 |
| 提示、弹窗、加载、积分、下载动作 | `ui/widget/`，优先复用现有组件 |
| 系统栏、页面留白、转场、毛玻璃 | `utils/SystemBars.java`、`AppUtils.java`、`AppBarBlur.java`、`BarBlurController.java` |
| 账户 / 网页登录 / 积分 API | `utils/tAccUtils.java`、`utils/tPointsUtils.java`、`ui/widget/Points.java` |
| 下载与节点测速 | `core/download/` |
| 动态统计的共享状态 | `core/state/ContentStatsStore.java` |
| 核心后台任务 / 推送 | `core/CoreService.java`、`PushService.java`、`AccountEngine.java`、`DeviceEngine.java`、`core/push/` |
| 真实穿戴设备通信 | `core/xms/`，通过 `DeviceEngine` 和设备数据库联动 |
| Vela 模拟设备 | `core/emu/`、`ui/function/device/` |

先用 `rg` 定位调用方、布局和资源引用，再修改公共入口。不要为一个页面另造全局组件或复制一套账户/下载状态。

- **Typheye Car / tCar 不属于 wgpro**：车机相关组件与逻辑已从本应用整体移除，独立维护在 `/home/typheye/Code/tcar/`（原 Android 工程包名 `com.typheye.tcarkit`）。禁止再把 `com.typheye.tcar` 包、车机 WiFi/登录/遥测/控制面板逻辑、`192.168.66.1`、`tcar:<SSID>` 设备记录或车机专用资源引入 wgpro。
- “其他设备”标签页承载远程桌面（`class='rdp'`）等 `type='other'` 设备；右上角 + 在该页提供“扫描其他设备”和“远程桌面”。
  扫描页由 `AddDeviceActivity.MODE_OTHER` + `OtherDeviceScanFragment` 承载：**保留首次进入自动扫描、下拉刷新、空态的完整交互，但恒无扫描结果**（原扫描源是 tCar 车机，已迁出）。
  该页禁止接回 tcar 常量/调用，也不要把空态文案改成“暂未开放”之类；只在确有通用发现能力时才接入真实结果。
- 设备库 `class` 列与 `VERSION=3` 仍服务 `CLASS_RDP`，不得因移除车机而删列或降版本。`DeviceDatabase.onOpen` 每次幂等清理历史遗留的 `class='tcar'` / `id LIKE 'tcar:%'` 行；`tApplication.onCreate` 删除遗留的 `tcar_auth` / `tcar_settings` 偏好，备份规则已排除这两个文件。这类清理不升 DB 版本，避免旧包触发 `Can't downgrade database`。
- `networkSecurityConfig` 指向通用的 `@xml/network_security_config`（保留 `base-config` 明文兼容，供内置浏览器加载 `http://` 网页），不再含车机 IP 白名单。

## 4. UI 必守约定

### 4.1 提示、弹窗与耗时操作

- 禁止新增 `Toast`；轻提示用 `WGProHint.show`，错误用 `showError`，说明用 `showInfo`。
- 底部交互统一使用 `WGProAlertDialogBuilder`：标题、说明/内容、整宽按钮。禁止无标题底部弹窗；不要用 `WGProBottomSheet.showMessage` 或散落的原生小按钮样式替代。
- 等待/进度弹窗必须有可用的「取消」出口。是否允许点遮罩或返回关闭按现有流程处理，不能把取消按钮也禁掉。
- 用户触发的耗时任务复用 `WGProProgressRunner`；保留最短加载和结果切换语义。连续流程用现有 `dismissForReplacement()`，避免结果提示被防重入冷却拦截。
- 长内容放进中段滚动区；标题、底部按钮固定，导航栏 inset 计入底部留白。不能通过裁切整个弹窗把按钮挤出屏幕。

### 4.2 颜色、卡片、图标与空态

- 动态取色默认开启；同一视觉元素的图标和文字使用同一种颜色来源，不混搭固定品牌色与 `?attr/colorPrimary`。
- 新颜色抽成语义资源，同时维护 `values/` 与 `values-night/`。遵循现有主题开关，不硬编码系统栏图标为白色。
- 使用现有 Vector/图片图标，禁止用 Emoji 充当图标或设备外形。
- 列表卡片遵循现有 12dp 圆角、零 elevation/描边样式；详情数据条必须是整行一个圆角矩形，内部等分，不能每格独立圆角。
- 圆角背景与点击水波纹用同一 `RippleDrawable` 和同半径 mask；避免方形 foreground 水波纹溢出。
- 不用负 margin 修补间距。操作入口走长按卡片，不新增卡片右上角三竖点菜单。
- **禁止修改 `app/src/main/res/layout/view_stream_empty.xml`**。通过 include/inflate 复用并设置标题/说明，不当卡片背景；空态上留白等于页面左右留白，避免与父容器 padding 重复叠加。
- `view_stream_empty` **只能表示“没有数据/没有可添加结果”**。禁止用它显示“正在加载/正在扫描”、连接状态、成功结果、失败结果、权限不足或 WLAN 未开启；这些状态分别使用加载控件、提示或错误弹窗。
- 首次加载结束并确认无结果后才能显示空态。用户后续主动下拉刷新时必须保留现有空态文本，只显示刷新指示器；刷新结束后再重新判断是否仍为空，不能因开始刷新而清空空态。
- 首次进入页面后，只要最终没有任何可显示内容，就必须出现通用空态作为视觉兜底；权限拒绝、WLAN 未开启、扫描/网络/接口异常等都可以同时弹错误提示，但不得留下整页空白。已有卡片或消息时不能用空态覆盖内容。
- 空态和列表应处于同一滚动内容体系，避免兄弟空态被应用栏覆盖或被列表挤到底部。
- 页面包含 `WGProRefreshLayout` 时，必须注册实际的刷新动作；下拉应触发与页面菜单/按钮相同的重新加载或扫描流程，并在成功、失败、超时和暂停后可靠收起刷新指示器。
- 用户可见时间统一使用 `utils/TimeLabels.shortTime(...)`：按当前时间显示“刚刚 / N 分钟前 / 今天 HH:mm / 昨天 HH:mm / M月d日 HH:mm / yyyy年M月d日 HH:mm”。列表和详情不得直接展示原始 `created_at`、`last_seen_at` 等完整时间戳。
- 短时间仅用于渲染，数据库、缓存与接口继续保存原始时间，消息、系统通知和历史记录不得因展示格式化而丢失或截断。
- 私聊与系统消息的时间行统一为 12sp、上下各 8dp，并保持同样的居中样式，不能各自维护不同内边距。

### 4.3 系统栏、滚动与页面

- 系统栏入口是 `SystemBars`，二级页复用 `BaseSectionActivity`。业务页不要重新设置一套 `setDecorFitsSystemWindows`、导航栏颜色或 insets 监听器。
- 使用 `systemBars()` 与 `displayCutout()`；不把 `mandatorySystemGestures()` 当底部高度，不硬编码 ROM 的系统栏尺寸。
- 记录原始 padding 后叠加 inset，防止重复调用累加。底部安全区加在真正滚动内容上，按现有规则跳过 `ViewPager2`，不要给 Pager 本体补 padding。
- **Activity 转场的根基是主题里的 `android:windowAnimationStyle`**：`Base.Theme.WGProAndroid` 必须保留 `@style/ActivityAnimation`。删掉它（或用 `SDK >= 34 → return` 之类的方式跳过设置），Android 14+ 会退回系统默认的右侧滑入硬切，全应用所有页面一起变味——`5a3a228` 就是这么把转场弄坏的。`configureActivityTransitions()` **不得**按 SDK 版本提前返回。
- 首屏（SplashActivity）退场是**交叉淡出**：主界面从 `0.0` 淡入（`anim/splash_fade_in.xml`），Splash 用 `anim/preview_hold.xml` 在原地按住不动，两者叠加才是"淡出"。
  - 转场动画由**被打开的页面**决定：`MainActivity` 的 `Theme.WGProAndroid.Main` 指定 `ActivityAnimation.SplashEnter`，并在 `onCreate` 调 `AppUtils.applyEnterFade(this)` 双保险。`overrideActivityTransition` 只对本 Activity 自己被打开/关闭生效，在 Splash 那边调用等于没写。
  - 只给 Splash 加淡出永远看不到效果：新页面窗口不透明且盖在它上面，Splash 淡成什么样都被挡住。
  - 不要用 `fade_in.xml`（`0.90 → 1.0`）当首屏进入动画，肉眼等于没有动画；也不要给 Splash 用 `fade_out.xml`（只到 `0.96`）。
- 应用栏高度在首帧就必须是最终值：`page_tabs` 由 `primePageTabs(...)` 在 `onCreate` 预置，`bindPageTabs` 在 Fragment 视图未就绪时保留既有标签行，不得退回 `GONE`。否则应用栏会在首帧后突然长高一行（46dp），下方内容下移，看起来像导航栏「下沉一段」。
- 同向嵌套 Pager 使用 `NestedScrollableHost`，不要用内部列表临时触摸监听替代。
- 毛玻璃快照源使用有不透明底色的不滚动容器，不能直接用滚动 View，否则滚动后快照错位/消失。
- 两列瀑布流 footer 必须 full-span；资源封面 4:3，标题 1 行、简介 2 行；详情页截图区域沿用固定 5 格和现有预览流程。
- 不恢复预测性返回设置、事件探针或自绘跟手返回动画。返回行为遵循当前 AndroidX 回调与页面既有语义。

## 5. 账户、网页、消息与动态状态

- 账户操作复用 `tAccUtils` / `AccountEngine`。V1 cookie 与 V2 `session_id + session_token` 分开存储、分开调用，不能互相冒充。
- V2 请求通过公共鉴权封装发送 Bearer 与 `X-Typheye-Session-Id`，`uid` 表示当前鉴权用户；查询别人使用 `target_uid`。
- session token、根 cookie 不进入 URL、日志、二维码、截图名或可导出的明文配置。网络失败不等于退出；仅明确失效/撤销响应按协议清理会话。
- 登录、退出、撤销当前会话、切换账户后同步账户快照、页面、推送与账号隔离缓存，不能等待用户切页才刷新。
- 发动态、发资源、举报、创作中心、社区身份统一从 `CommunityWeb` 进入网页，不重建已下线的原生发布/举报页面。
- WebView 使用既有一次性票据换取 `TypheyeWebSession` 的桥接；不向页面注入 V2 token 或根 cookie。legacy Cookie 写入是异步的，必须等回调与 flush 完成后首次加载。
- 消息同步维持 WS 优先、HTTP 补齐/回退和按用户去重，不让实时与轮询重复发通知。通知/会话预览来自真实消息，不用用户简介代替；删除与已读状态按现有数据库语义保留。
- `ContentStatsStore` 是下载数、星标数、当前用户星标状态的统一状态源。正文可缓存，动态字段通过 `appstats` / `resource_stats2` 批量校正（每批最多 50），不能随着正文缓存长期冻结。
- 保留账号隔离、请求令牌防旧响应覆盖和 `personalized=false` 的未知状态语义；只更新受影响行，避免重建整页造成闪图。应用统计键优先使用目录 `id`。
- `Points` 已接真实接口，通过 `tPointsUtils` 刷新；服务端决定余额、赠送与价格，客户端仅展示/缓存。不要按旧指南恢复占位数据或在客户端自行扣款。
- 网络与耗时 IO 放后台；更新 View 前回主线程并检查 Activity/Fragment 生命周期，及时解绑订阅和监听。

## 6. 下载与资源访问

- 复用现有 `DownloadManager`、节点测速和「获取 → 进度 → 操作」链路。仅在用户即将下载时测速，不在列表加载/滚动时测速。
- 使用 API 返回的签名 URL 和镜像地址，不手拼存储路径、不持久化已过期的下载票。测速 Range 直接使用接口给出的完整值，并限制采样字节数。
- 付费内容保持签名下载与服务端权益校验，不能用免费镜像或代理绕过。旧 `action=download` 已只读，不能叠加旧计数与新签名下载造成重复计数。
- 最终文件必须为 `files/downloads/<内容 SHA-256>`，64 位哈希且无后缀；续传临时文件同样用哈希。MIME 从任务记录取得，不从文件名猜。
- 取消下载等于移除记录和已下文件；失败项不残留。已完成列表右侧只有「打开」，来源可定位时进详情，否则使用记录的 MIME 打开。
- `res` 对外统一走 `api.php`；不恢复已封禁的 `/depends/`、直接 `/storage/`、旧头像 `/src/pericon/` 或上传 `/src/up.php`。头像上传沿用现代 `account_avatar` / `account_avatar2`。
- 上海 `dl3` 已下线，保留现有旧节点/旧任务过滤兜底，不根据早期下载节点文档重新启用。

## 7. Vela 模拟设备专项

先读 [多机型契约](../_guide/vela-multi-device-goal.md) 与 [问题交接](../_guide/模拟设备问题交接.md)。这些是手机端内运行 Vela 客机的规则，不是 Android AVD 验证许可。

- 正式路径为按需下载的 Vela 运行时；不要恢复已移除的实验 `libqemu-system-arm.so` 或 `libwgpro_adb.so`。
- 模拟设备实例键是完整设备 ID，不能用机型代替；AVD 名经 `avdNameOf()` 转义，运行目录按设备隔离。数据库 `model` 可能是显示名，机型从 ID 解析。
- 当前 `MAX_INSTANCES=1`；切换实例沿用取消/继续确认、停旧起新。退出回调不能撤掉新实例的通知，状态必须同时更新进程、数据库、列表和通知。
- 新机型由包内 `config.json`、对应镜像、皮肤和启动参数描述；不硬编码包外机型参数。启动重写配置前保留原皮肤，缺皮肤时不画外壳，不回退成 S4。
- 安装走 `VelaAdbClient` / `VelaInstall`，客机命令为 `pm install`。adb 端口是控制台端口 +1，优先 IPv6 回环，等待端口及 gRPC ready 后再操作。
- 帧宽高从实际帧格式读取，不猜正方形；保留首启重连、黑帧与启动完成的区分、熄屏提示与唤醒。
- 设备选择器显示项与设备列表下标一一对应。清理孤儿运行目录必须用 `DeviceDatabase.all()`，不能用 `all(null)`，避免误删所有实例。
- 引擎相关功能在受支持的 ARM64 手机真机验证，x86_64 Android 模拟器不具备验证条件。
- 修改 exec stub 时运行 `bash tools/build-exec-stub.sh`；保持所有 `PT_LOAD` 为 16KB 对齐、无 `PT_INTERP`。不要破坏用于执行的 nativeLibraryDir 解包配置。
- BES 真固件研究仅按专题任务处理，历史实验见 `mock-device-engine*.md`，不能据此把实验二进制带回正式包。

## 8. 验证与交付

1. 开始前在本仓库运行 `git status --short`，保留用户已有改动；先检查影响面，再做局部修改。
2. 代码/资源变化至少完成 `:app:assembleDebug`。下载、状态和认证逻辑按影响范围运行相关现有测试；删除资源后必须编译验证间接引用。
3. 手机端按项目约定使用用户真机，不以 Android 模拟器替代。先运行 `adb devices -l` 并确认目标；不要沿用旧交接里的固定 serial。
4. 有设备时自行安装并验证目标页面/真实链路：

   ```bash
   adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
   adb -s <serial> shell uiautomator dump /sdcard/ui.xml
   adb -s <serial> shell cat /sdcard/ui.xml
   adb -s <serial> exec-out screencap -p > /tmp/wgpro-app-check.png
   ```

5. UI 验证关注明暗主题、动态取色、边距、圆角、水波纹、返回、空态、加载/失败与长文本；Insets 变更加查旋转限制下的多窗口/键盘场景。
6. 无连接设备、权限不足或网络不可用时，继续完成能做的构建/静态检查，并明确未验证项；不要声称已真机通过，也不要擅自清空用户数据。
7. 纯文档修改核对路径、命令、事实与差异即可，不要求装机。交付说明改动、已执行检查、未覆盖项；有 APK 时给出绝对路径与重点回归入口。
8. 不擅自提交、推送、发版或修改线上服务；具体任务已授权的操作按任务范围继续。涉及实际发布时再读取 `../_guide/skills/publish-github/SKILL.md` 与发布约定。

## 9. 专题资料与线上排查

| 专题 | 相邻 `_guide` 中的资料 |
|---|---|
| UI 总体 / 发现页 | `app-ui-spec.md`、`function-upgrade0.md`、`function-upgrade1.md` |
| 系统栏 / 毛玻璃 | `update-android6.md`、`bar-fix.md`、`gaosi-mix.md` |
| 搜索与详情 / 更新与引导 | `changes-2026-10.md`、`search.md`、`update-android7.md`、`update-android8.md` |
| 账户、会话、WebView | `v2api_guide.md`、`v2api_guide2.md`、`v2api_guide3.md`、`v2otherapi_guide*.md`、`session-remark-webview-guide.md` |
| 社区网页 / 删除一致性 | `community-web-migration.md`、`resource-deletion-consistency.md` |
| 下载 / 积分 / API | `download-node-probe.md`、`points-notes.md`、`server-api-reference.md`（同文件后续增补也要读） |
| 后台与实时消息 | `update-android5.md`、`update_android5.md`（文件不同，勿混淆）、`realtime-gateway-ops.md` |
| 历史行为与迁移 | `update_android.md`、`update_android2.md`、`update-android3.md`、`update-android4.md`、`changes-2026-09.md` |
| 内测 / 发布与迁移 | `wgpro-beta-pages.md`、`changes-2026-11.md`、`server-migration-seoul-20261111.md` |

- 截至核对日期，生产站已在 `43.133.236.52:2233`，站点根 `/www/wwwroot/TYPHEYE_CN/`。旧 `38.95.75.160` 是迁移源，旧 SSH 包装脚本可能仍指向它；实际维护前核对目标。
- 仅在任务涉及线上修改时执行部署：先备份，修改后做 PHP 语法/接口检查与属主核对。历史 PHP OPcache 有约 30 秒重验延迟，须核对现网配置。
- 客户端正文缓存与动态统计分开排查。清数据库仅限明确允许的数据/测试环境；先考虑等待 TTL、定向失效或日志取证。
- 运维细节按需读 `server-backup-ops.md`、`server-php84-upgrade.md`、`server-php-dependency-audit.md`、`server-databases.md`、`server-access-recovery.md`、`console-notes.md`、`pay-notes.md`。不要把历史 SQL/部署脚本当成待执行任务。
- 不将签名文件、`keystore.properties`、服务器密码、SSH 私钥、PAT、会话 token 或二维码凭据写入代码、提交或交付文档。
