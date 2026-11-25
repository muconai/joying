# 聚映 Joying — 二次开发技术说明（相对 TVBoxOSC 原版）

> 适用版本：`0.1.31` → `0.1.73`
> 基线：`takagen99/TVBoxOSC` @ `258a5fe`
> 文档更新：2026-11-25
> 许可：上游为 **AGPL-3.0**，本项目作为衍生作品继续遵循同一许可，发布时必须一并提供源码。

---

**Abstract (EN)**  
Joying is a mobile-first fork of TVBoxOSC. It converts the original TV/remote-control UI into a portrait phone app: portrait-only home/search/settings/detail screens, a rewritten phone detail page (cover → title → actions → intro → episode strip), a rebuilt single-row player control bar with a collapsible "more" drawer, multi-subscription source management, one-tap zip backup/restore, and a play-state-aware screen-keeper. See the sections below for file-level details.

---

## 目录

1. [项目定位](#1-项目定位)
2. [差异总览（数据口径）](#2-差异总览数据口径)
3. [工程级改造](#3-工程级改造)
4. [设计系统与资源约定](#4-设计系统与资源约定)
5. [界面重构（逐页）](#5-界面重构逐页)
6. [播放器与播放控制条](#6-播放器与播放控制条)
7. [屏幕常亮与沉浸式](#7-屏幕常亮与沉浸式)
8. [订阅源与配置管理](#8-订阅源与配置管理)
9. [数据、缓存与备份](#9-数据缓存与备份)
10. [稳定性与可观测性](#10-稳定性与可观测性)
11. [关键代码位置速查](#11-关键代码位置速查)
12. [版本演进时间线](#12-版本演进时间线)
13. [构建与打包](#13-构建与打包)
14. [开源前必做的清理](#14-开源前必做的清理)
15. [未完成项 / Roadmap](#15-未完成项--roadmap)

---

## 1. 项目定位

上游 TVBoxOSC 是一个为 **电视横屏 + 遥控器焦点** 设计的播放器外壳：横屏 Activity、DPAD 焦点导航、底栏多排按钮常显、数据源弹窗三列小方块勾选、没有移动端专辑页概念。

聚映把它改造成 **竖屏手机影视 App**，核心不是"加功能"，而是三件事：

| 维度 | 原版 | 聚映 |
| --- | --- | --- |
| 屏幕方向 | 全部 `sensorLandscape` | 首页/搜索/设置/专辑页 `portrait`，播放页 `sensorLandscape` |
| 交互模型 | DPAD 焦点 + 遥控器按键 | 触摸为主，控件热区按 dp 重排，去焦点态 |
| 专辑页 | 横屏分栏（封面 + 选集），信息密度低 | 竖屏流式单列：封面 → 标题 → 三按钮 → 简介卡 → 选集横带 |
| 播放控制 | 单行 + 多排工具条常显 | 单行主条 + 「更多」抽屉收纳次级功能 |
| 数据源 | 单条配置地址 + 地址历史 | 多订阅源整组管理（点播/直播/EPG/代理），单条启用 |
| 备份 | 无 | 一键 zip 备份/恢复（昵称、头像、Room 库、全部设置、订阅源） |
| 崩溃与日志 | 弹窗提示 / logcat | 落盘 `crash_last.txt` + 应用内「运行日志」页 |

---

## 2. 差异总览（数据口径）

以 `git diff 258a5fe..HEAD` 统计：

- 提交次数：**44**
- 变更文件：**247**
- 代码行：**+15,509 / −2,861**
- 新增 Java 类：**45**
- 新增布局：**29**（其中 `jy_` 前缀专用布局 16 个）
- 新增 `jy_` 前缀 drawable：**81**

改动最集中的文件（按新增行数）：

| 文件 | +/− | 说明 |
| --- | --- | --- |
| `ui/activity/HomeActivity.java` | +858 / −36 | 竖屏首页、底栏、空态、我的页显隐 |
| `ui/activity/DetailActivity.java` | +823 / −47 | 竖屏专辑页 + 横屏复用播放器 |
| `res/layout/fragment_model_jy.xml` | 新增 892 | 竖屏设置页 |
| `res/layout/activity_detail_phone.xml` | 新增 589 | 竖屏专辑页 |
| `res/layout/player_vod_control_view.xml` | +562 / −1077 | 控制条整体重写 |
| `util/BackupManager.java` | 新增 391 | 配置备份/恢复 |
| `res/layout/fragment_user_jy.xml` | 新增 360 | 个人中心 |
| `util/JoyingLog.java` | 新增 338 | 运行日志 |
| `res/layout/dialog_api.xml` | +328 / −219 | 数据源选择弹窗 |
| `player/controller/VodController.java` | +88 / −2 | 控件方向差异化、锁、抽屉 |

---

## 3. 工程级改造

| 项 | 原版 | 聚映 |
| --- | --- | --- |
| `applicationId` | `com.github.tvbox.osc.tk` | `com.joying.com` |
| 应用名 | TVBox | 聚映 |
| 图标 | `@drawable/app_icon` | `@mipmap/ic_launcher`（自适应图标） |
| Java 级别 | 1.8 | **17**（`sourceCompatibility` / `jvmTarget` 同步上调） |
| 启动 | 直接进首页 | `SplashTheme`（`windowBackground = splash_bg`） |
| 版本号 | 时间戳拼接 | 语义化 `0.x.y-debug`，逐版递增 |
| 新增 Activity | — | `SubSourceActivity`、`HistoryFavActivity`、`EditProfileActivity`、`CropAvatarActivity`、`RestoreActivity`、`JoyingLogActivity`（均 `portrait`） |

`AndroidManifest.xml` 的关键改动：除 `PlayActivity` / `LivePlayActivity` 保留 `sensorLandscape` 外，其余页面统一 `portrait`；`HomeActivity` 挂 `SplashTheme`；`DetailActivity` 保留 `supportsPictureInPicture` 与 `singleTask`，横竖屏切换靠 `configChanges` 原地复用，不重建 Activity。

---

## 4. 设计系统与资源约定

### 4.1 命名约定

- 资源：`jy_` 前缀（颜色、drawable、布局）→ 与上游资源隔离，升级上游时易于 diff。
- 代码：`Joying*` = 全局能力（Ui / Log / Cache），`Jy*` = 单一职责工具（`JyScreenKeeper`、`JyNameMatch`、`JyTagFlowLayout`…）。
- 提交信息：`0.x.y: 一句话说明（分号列点）`，便于直接生成本文档的版本表。

### 4.2 色板（`values/colors.xml`）

| Token | 值 | 用途 |
| --- | --- | --- |
| `jy_brand` | `#FF5A2C` | 主色：播放按钮、选中描边、进度条、锁定橙点 |
| `jy_bg_bottom` | `#FBF5EE` | 页面底色（暖米） |
| `jy_bg_top` | `#4B2F23` | 顶栏/深色区块 |
| `jy_text` | `#2E2119` | 主文字（深棕，非纯黑） |
| `jy_text_sub` | `#8C7466` | 次要文字 |
| `jy_text_50` | `#8C2E2119` | 55% 透明主文字 |
| `jy_chip_bg` / `jy_chip_text` | `#FFFFFF` / `#6B5748` | 胶囊、标签 |
| `jy_divider` | `#EFE3D7` | 分隔线 |
| `jy_overlay` | `#5226140A` | 封面底部窄遮罩 |

### 4.3 复用样式（`values/styles.xml` 新增）

- `SplashTheme`：启动页背景，避免白屏。
- `JySettingRow`：48dp 行高、14dp 左右内边距、`selectableItemBackground`，设置页统一行。
- `JySettingDivider`：1dp 分隔线，左缩进 14dp。

---

## 5. 界面重构（逐页）

### 5.1 首页与底栏

- 底栏从「首页 / 搜索 / 我的」压缩为 **首页 / 我的**（`0.1.57`），搜索入口收敛为首页顶部搜索框（`searchBox` → `SearchActivity`），减少与遥控器三键布局的耦合。
- 海报卡改为圆角卡片 + 底部窄遮罩（`item_jy_vod.xml`），不再整块渐变。
- 空态：不透明底 + 隐藏分页，修复"返回首页时个人中心透叠"（`0.1.61`）。
- 点「我的」主动刷新页面显隐（`0.1.62`），无源时点「我的」现场构建个人中心（`0.1.60`）。

### 5.2 专辑页（`DetailActivity` + `activity_detail_phone.xml`）

竖屏专属布局，逐版收敛出的结构：

1. **封面**：满屏宽、直角铺满，底部仅一条窄遮罩承载集数/来源角标。
2. **返回条**：移出封面，避免和封面点击层抢触摸（`0.1.38`、`0.1.41`）。
3. **标题与来源**：标题在封面下方，来源独立成行。
4. **三按钮行**：`继续播放 / 搜索片源 / 收藏`，等宽圆角；「继续播放」显示"上次看到第 N 集"。
5. **简介卡**：默认两行折叠，`展开全部 ∨`；点击展开为全文。
6. **选集横带**：横向卡片 160×90dp（封面 90dp、标题 14sp、带高 140dp，`0.1.68`）；支持 `正序/倒序`（`jyToggleSort()`），当前集**居中 + 橙色描边框**且仍可自由滑动（`0.1.66`）。
7. **全部面板**：`jyAllPanel` 分层弹出，5 行大封面，顶部对齐播放区下沿，不遮挡播放区（`0.1.67`）。
8. **播放线路**：34dp 胶囊行，手机端走触摸回调而非电视焦点回调（`0.1.64`）。
9. **播放区高度**：竖屏按视频原始比例撑满屏宽（`jyApplyCoverHeight()`）；横屏返回竖屏时按屏幕短边重算，修上下黑边（`0.1.67`）。

横竖屏切换：`jyEnterLandscape()` / `jyExitLandscape()` **原地复用同一个播放器实例**（`0.1.38`），并在 `onConfigurationChanged` 与退出后 500ms / 1200ms 二次重算布局，规避 `LayoutParams` 强转崩溃（`0.1.39`）。

### 5.3 搜索页（`SearchActivity`）

- 结果从列表改为 **三列海报网格**（`item_search_grid.xml`），播放源角标压在封面左下角（`0.1.44`）。
- 排序不再依赖源站顺序：`JyNameMatch` 把「主标题 + 季/期号」拆成两个维度加权打分，兼容 `❤️快影｜4K❤️ 现在就出发第四季` 这类装饰前缀（`0.1.42`）。
- 结果**只追加不整表重排**，修封面持续白闪；`ImgUtil` 同图短路不重设占位图（`0.1.47`）。
- 搜索历史标签：自研 `JyTagFlowLayout`（30dp 高 / 6dp 圆角 / 13sp / 9dp 间距、自动换行），替换尺寸失控的原 `FlowLayout`（`0.1.45`）；右侧垃圾桶一键清空。
- 搜索历史字号单位错误修正（`42sp → 13sp`，`0.1.43`）。
- 「搜索片源」弹窗（`QuickSearchDialog` + `dialog_quick_search.xml`）：自适应高度 + 关闭入口 + 加载态 + 累积渲染，数字不再从中途跳回 0。

### 5.4 历史 / 收藏（`HistoryFavActivity`，`0.1.48`–`0.1.52`）

- 列表行：封面 + 观看进度条 + 时间 + 来源名 + 「继续播放」。
- 收藏用三列留缝网格。
- 长按/勾选进入多选删除；选择态把页签替换为「已选 N 项」，避免遮挡列表。
- 二级筛选面板支持滑动与点空白自动收起。

### 5.5 个人中心（`fragment_user_jy.xml`）

- 头像 + 昵称 + 三个统计块（收藏数 / 历史数 / 源数，点击直达 `HistoryFavActivity` 与订阅源页）。
- 头像编辑：`EditProfileActivity` → `CropAvatarActivity` + 自研 `AvatarCropView`（拖拽/缩放裁剪）+ `AvatarUtil`（落盘与压缩）。
- 编辑资料页同时承载「保存配置 / 恢复配置」入口；恢复页 `RestoreActivity` 只做恢复，避免两处重复。

### 5.6 设置页（`fragment_model_jy.xml`）

分组行式布局（`JySettingRow` + `JySettingDivider`），相对原版做了减法：

- 隐藏「播放器设置」入口（`0.1.54`）
- 隐藏手机端「推送列表」入口（`0.1.55`）
- 「配置地址」改为跳转 `SubSourceActivity` 多源管理，并隐藏地址历史按钮（`0.1.56`）
- 「运行日志」从我的页下移到设置页末尾（`0.1.57`）

### 5.7 弹窗体系

| 弹窗 | 关键改造 |
| --- | --- |
| `SelectDialog`（选择数据源） | 三列小方块 → 单列列表行；手机端窗口宽强制 `屏宽 − 48dp`；选中行浅橙底 + 橙描边 + 橙粗字，仅选中行右侧显勾；底部「取消/确认」`weight=1` 等宽 + `singleLine`；已选项自动居中 |
| `SearchCheckboxDialog`（搜索源勾选） | 整块底色 + 描边 + 实心勾选块，全选态与计数联动（`0.1.63`） |
| `JyConfirmDialog` | 固定宽度，避免被内容压窄 |
| `TipDialog` | 文本自适应，替代原版固定宽提示 |
| `SubSourceDialog` | 新增订阅源的备注名/地址录入 |

> 数据源弹窗踩过的坑：固定按钮宽度（104dp + 148dp + 间隔）在窄屏内容区溢出被裁切；改为权重等宽后解决。

---

## 6. 播放器与播放控制条

### 6.1 布局重写（`player_vod_control_view.xml`，+562/−1077）

- 底栏 `bottom_container` 背景改为透明，`paddingBottom=2dp`，整排贴画面下沿。
- 主控制条 `vod_control_bar` 高 56dp，从左到右：暂停/播放（34dp 热区、26dp 图标）→ 下一集（同尺寸，无下一集时隐藏）→ 进度条（weight=1）→ 时间（仅横屏）→ 更多 → 旋转。
- 时间组 `jyTimeGroup` 竖屏 `GONE`，倍速块从控制条移入「更多」抽屉（`play_speed`）。
- 「更多」抽屉 `jyUtilityScroll` + `jyUtilityRow`：手机端由 `jyMoreBtn` 切换，TV 端常显、按钮隐藏。
- 锁按钮 `tv_lock`：22dp、无背景、`center|left`、`visibility=invisible`。

### 6.2 方向差异化（`VodController`）

- `setPortraitUi(boolean)`：竖屏隐藏时间组；**横屏把锁左边距设为 56dp、竖屏 12dp**（横屏前置摄像头孔位落在屏幕左侧居中，右移 44dp 避开）。
- `setNextVisible(boolean)`：由 `PlayFragment.refreshNextBtnVisible()` 依据"当前集 + 1 < 总集数"决定显隐。

### 6.3 锁状态视觉

- 锁定：`jy_ic_lock_on.xml` —— 白色锁轮廓 + 实心橙点 `#FF5A2C`，点径 2.06 略大于锁体孔径 2.0，使圆点盖住白色描边、不出现白圈。
- 未锁：保持上游 `icon_unlock`，不加底、不改形。
- 尺寸策略：只缩放，不改样式（这是硬口径 —— 用户明确要求"原图标没有外圈就不要加"）。

### 6.4 抽屉状态复位

`jyUtilityScroll` 位于 `bottom_container` 内，显隐本就跟随控件；此前**展开状态会被记住**，控件再出现时抽屉仍开着。现在在三条控件隐藏路径（`case 1003` 超时/锁定隐藏、返回键进预览态及其余分支）里把抽屉置回 `GONE`，实现"控件隐藏即收回"。

### 6.5 `PlayFragment`

- `refreshNextBtnVisible()`：按当前线路集数判断下一集按钮。
- `applyOrientationUi()`：把方向下发到 `VodController.setPortraitUi()`。
- 进入专辑页不自动播放（`0.1.33`），点击「继续播放 / 选集」才起播；小窗 + 旋转进横屏全屏。

### 6.6 播放内核层（`xyz.doikki.videoplayer`）

- `BaseVideoView`：7 处接入 `JyScreenKeeper`；新增 `jyBufferingTimeout`（30s 无首帧回调按失败处理，避免永久转圈）。
- `PlayService`：后台音频仅申请 `PARTIAL_WAKE_LOCK`（不阻止息屏），前台通知回到 `DetailActivity`。

---

## 7. 屏幕常亮与沉浸式

### 7.1 `JyScreenKeeper`

规则（`PAUSE_GRACE_MS = 15000`）：

1. 浏览页面（首页/搜索/设置/个人中心/详情未起播）**一律不常亮**；
2. 真正在播（含首帧渲染、缓冲恢复）才 `FLAG_KEEP_SCREEN_ON`；
3. 暂停后保持 15 秒再释放，15 秒内恢复播放则取消计时；
4. 离开页面 / 切后台 / 出错 / 播完 / 缓冲超时立即释放。

接入点：`BaseActivity.onResume → sync()`、`onStop → releaseNow()`；对 `AppManager.currentActivity()` 施加标志。

### 7.2 沉浸式与"顶部白条"

`JoyingUi` 统一处理状态栏高度避让与浅色状态栏图标；`jyApplyImmersive(true)` 追加窗口级 `FLAG_FULLSCREEN` + 状态栏/导航栏透明，退出时 clear 并恢复浅色状态栏。`DetailActivity` / `PlayActivity` 在 `onResume`、`onWindowFocusChanged` 重进沉浸（350ms 补一次），修复"锁屏解锁后横屏全屏顶部白条"（`0.1.69`）。

---

## 8. 订阅源与配置管理

原版只有一个 `API_URL` + 地址历史列表；聚映升级为**订阅源实体**：

```java
// bean/SubSource.java
String name;   // 备注名
String api;    // 点播源
String live;   // 直播源
String epg;    // EPG
String proxy;  // socks 代理
long   last;   // 最近使用时间
```

- `SubSourceStore`：`Hawk` 持久化列表，**只有一条启用**；首次升级时把旧的 `API_URL / LIVE_URL / EPG_URL / PROXY_SERVER` 自动迁移成第一条。
- `SubSourceActivity`：当前启用源置顶 + 其余列表；点击即切换并重载；支持备注名、整组编辑、删除。
- `SubSourceDialog` / `dialog_sub_source.xml` / `item_sub_source.xml`：录入与编辑。
- `ApiConfig` 新增内置兜底配置 `assets/jy_default_source.json`（首次启动/配置为空时导入），并新增从文件导入 → 直达恢复页。

> 开源注意：兜底配置里含有具体源站与 spider 地址，**发布前需替换为空模板**（见第 14 节）。

`JoyingCache` 提供分级清理：`clearRuntimeCache()` 仅清图片/接口缓存（保留已下载配置与 csp 内核）；`clearSourceCache()` 连配置与解析器一起清，用于"首次导入源"或"首页一直转圈"的自救入口。

---

## 9. 数据、缓存与备份

### 9.1 数据层

- 沿用 Room（`RoomDataManger` / `VodRecordDao` / `VodCollectDao`），新增备份用的 `AppDataManager.backup(File)` 与恢复入口。

### 9.2 备份包结构（`BackupManager`）

固定覆盖同一份 `files/jy_backup/jy_config.zip`（只保留最新），另有"保存到文件"走系统文件选择器：

```
jy_config.zip
├── db             Room 数据库快照（历史 + 收藏）
├── jy_avatar.jpg  头像
├── hawk.json      全部设置项 + 订阅源列表（Hawk2 + crypto.KEY_256）
└── meta.json      摘要（时间、版本、条目数）
```

恢复流程：`RestoreActivity` 列出本机备份 / 从文件选择 zip → `RestoreConfirmDialog` 二次确认 → 解包回写并重启生效。

---

## 10. 稳定性与可观测性

| 机制 | 说明 |
| --- | --- |
| `CrashHandler` | 未捕获异常写 `files/crash_last.txt`，下次启动在首页提示；**不再弹系统对话框**（`0.1.32`） |
| `JoyingLog` | 三重兜底：私有 `files/joying_run.log` → 外部专属目录 → 进程内环形缓冲（300 条）；单文件 512KB 滚动；任一路径失败都会在日志页显式提示"为什么日志是空的" |
| `JoyingLogActivity` | 应用内查看/复制/清除运行日志；正式版可 `setEnabled(false)` 关闭 |
| 兜底页 | 详情拉不到数据 → 可返回/重试的兜底页，不再白字空页困住用户（`0.1.59`） |
| 判空 | 设置页 / 数据源取名判空防崩；`tvPlayUrl` 类型强转（Object→String）加类型判断，修进入专辑闪回主页（`0.1.34`） |
| 图片 | `ImgUtil` 同 URL 短路，不重复设占位图，减少白闪（`0.1.47`） |

---

## 11. 关键代码位置速查

| 功能 | 入口 |
| --- | --- |
| 竖屏首页 / 底栏 | `ui/activity/HomeActivity.java`、`res/layout/activity_home.xml` |
| 竖屏专辑页 | `ui/activity/DetailActivity.java`、`res/layout/activity_detail_phone.xml` |
| 横屏播放页 | `ui/activity/PlayActivity.java`、`ui/fragment/PlayFragment.java` |
| 控制条 | `res/layout/player_vod_control_view.xml`、`player/controller/VodController.java` |
| 播放组件基类 | `xyz/doikki/videoplayer/controller/BaseVideoController.java`、`player/BaseVideoView.java` |
| 屏幕常亮 | `util/JyScreenKeeper.java` |
| 沉浸 / 状态栏 | `util/JoyingUi.java` |
| 订阅源 | `bean/SubSource.java`、`util/SubSourceStore.java`、`ui/activity/SubSourceActivity.java` |
| 备份恢复 | `util/BackupManager.java`、`ui/activity/RestoreActivity.java` |
| 日志 / 崩溃 | `util/JoyingLog.java`、`util/CrashHandler.java`、`ui/activity/JoyingLogActivity.java` |
| 片名匹配 | `util/JyNameMatch.java` |
| 缓存清理 | `util/JoyingCache.java` |
| 设计令牌 | `res/values/colors.xml`、`res/values/styles.xml` |

---

## 12. 版本演进时间线

| 版本 | 主要内容 |
| --- | --- |
| 0.1.31 | 数据源短名修复；播放器单行控件（更多/旋转常显）；选集横带 / 全部方阵 |
| 0.1.32 | 修复播放控件 NPE、启动 `ImgUtil` 空指针；崩溃只写日志 |
| 0.1.33 | 手机专辑页卡片式布局；进入不自动播放；小窗 + 旋转进横屏 |
| 0.1.34 | 修复 `tvPlayUrl` 强转崩溃（进入专辑闪回主页） |
| 0.1.35 | 大海报 + 简介卡 + 选集胶囊；搜索片源弹窗自适应 |
| 0.1.36 | 封面只留底部窄遮罩；简介默认全文；单季隐藏分季行 |
| 0.1.37 | 专辑页流式布局；继续播放；删分享；长集名缩写 |
| 0.1.38 | 返回条移出封面；来源独立成行；横竖屏复用同一播放器 |
| 0.1.39 | 修横竖屏切换崩溃；封面直角铺满；搜索弹窗加载态 |
| 0.1.40 | 横屏按整屏高度铺满，去底部白条；小窗隐藏双返回箭头 |
| 0.1.41 | 播放中只保留控件内返回 |
| 0.1.42 | 搜索改累积 + 防抖渲染；主标题 + 季期号打分匹配 |
| 0.1.43 | 修未播放时返回误触播放；搜索历史字号单位修正 |
| 0.1.44 | 搜索结果三列海报网格 + 源标角标；历史标签按 B 站密度 |
| 0.1.45 | 自研 `JyTagFlowLayout` 替换 FlowLayout |
| 0.1.46 | 其他片源结果行补缩略图，缺图用专辑封面兜底 |
| 0.1.47 | 结果只追加不重排，修封面白闪 |
| 0.1.48 | 历史记录改列表行（封面 + 进度 + 时间 + 源） |
| 0.1.49 | 播放器设置弹窗重排（固定宽度 + 左分类右设置） |
| 0.1.50 | 历史 / 收藏页落地（列表行 + 三列留缝） |
| 0.1.51 | 历史 / 收藏多选删除 |
| 0.1.52 | 选择态页签改为「已选 N 项」 |
| 0.1.53 | 二级筛选面板滑动 / 点空白自动收起 |
| 0.1.54 | 设置页隐藏播放器设置入口 |
| 0.1.55 | 手机端隐藏推送列表入口 |
| 0.1.56 | 配置地址升级为多订阅源管理 |
| 0.1.57 | 底栏只留首页 / 我的；运行日志移到设置页 |
| 0.1.58 | 无订阅源也能进个人中心；取名判空防崩 |
| 0.1.59 | 详情兜底页（可返回 / 重试） |
| 0.1.60 | 无源时现场构建个人中心；配置文件导入直达恢复页 |
| 0.1.61 | 空态改不透明底；修个人中心透叠 |
| 0.1.62 | 点「我的」主动刷新，修二次进入无反应 |
| 0.1.63 | 搜索源勾选样式重做（整块底色 + 实心勾） |
| 0.1.64 | 播放线路支持点击切换（触摸回调） |
| 0.1.65 | 专辑页三按钮 / 简介折叠 / 选集横滑 / 全部面板 |
| 0.1.66 | 选集正序倒序 + 当前集居中橙框；竖屏播放区按比例铺满 |
| 0.1.67 | 选集卡片 128×72；横屏返回竖屏按短边重算 |
| 0.1.68 | 选集横带放大到 160×90dp |
| 0.1.69 | 屏幕常亮按播放状态控制；锁屏解锁后修顶部白条 |
| 0.1.70 | 数据源弹窗两列单行、勾选左置、按钮并排、关闭入口 |
| 0.1.71 | 数据源弹窗单列列表行；控制条透明重排；锁 32dp 去底 |
| 0.1.72 | 弹窗窗口拉宽 + 等宽按钮；控制条再下移；锁 22dp + 锁定橙点 |
| 0.1.73 | 横屏锁右移 56dp 避开前置摄像头；控件隐藏时抽屉自动收回 |

---

## 13. 构建与打包

环境：JDK 17、Android SDK 34、Gradle Wrapper（`--no-daemon` 单任务串行）。

```bash
# 语义编译自检（约 2–3 分钟）
./gradlew :app:compileArm64GenericNormalDebugJavaWithJavac

# 打包 arm64 debug（产物：app/build/outputs/apk/arm64GenericNormal/debug/TVBox_debug-arm64-generic-java.apk）
./gradlew :app:assembleArm64GenericNormalDebug
```

flavor 维度：`abi`（armeabi / arm64 / …）× `brand`（generic …）× `mode`（normal / …）。本项目日常出 **arm64 + generic + normal**。

---

## 14. 开源前必做的清理

1. **移除内置源配置**：`app/src/main/assets/jy_default_source.json` 含具体源站与 spider 地址（95 sites / 4 parses / 2 lives），公开仓库应替换为空模板（`sites: []`），由用户自行导入。
2. **清理本地隐私数据**：`docs/` 下的运行日志、`build-*.log`、`Joying-*.apk` 一律不要入库；补 `.gitignore`。
3. **保留上游署名与许可**：`LICENSE`（AGPL-3.0）保持原样；README 注明"基于 takagen99/TVBoxOSC 二次开发"，并说明 AGPL 的源码提供义务。
4. **移除运营痕迹**：CDN 链接、私有域名、内测包地址不要出现在文档或代码里。
5. **合规声明**：应用本身不提供内容，所有片源由用户自行配置；仓库不附带任何可用的第三方内容接口。
6. **可选**：把 `JoyingLog.setEnabled(false)` 设为 release 默认，避免正式包持续写日志。

---

## 15. 未完成项 / Roadmap

| 项 | 说明 | 状态 |
| --- | --- | --- |
| 横屏锁按钮放大 20% | 竖屏 22dp 合适；横屏改 26dp（22×1.2 取整），在 `setPortraitUi()` 里按方向设宽高 | 待实施 |
| 抽屉展开动画 | 目前为直接显隐，可加 150ms 高度过渡 | 待评估 |
| 播放器手势 | 亮度/音量/长按倍速目前沿用上游，未按手机习惯重做 | 待评估 |
| 平板 / 折叠屏 | 现按 `屏宽 < 480dp` 判定单列，未做平板分栏 | 未开始 |
</content>
