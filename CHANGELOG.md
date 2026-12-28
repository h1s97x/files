# Changelog

All notable changes to ZenKit Files will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased] — 视觉升级（ColorOS 17 风格）

### Changed

- 重写浅 / 深色语义色板 `FilesPalette`：统一暖橙主色（浅色 `#F9831F` / 深色 `#FF9A45`）、页面底色与青色面板分层、卡片描边 `hairline`、八组深浅自适应的类型配色 `kindTone`；字形层级重新定义（大标题 30sp Bold 收紧字距、列表标题 / 副标题、辅助文字透明度分档），并由 `FilesTheme` 同步给 Material 3 `lightColorScheme` / `darkColorScheme`。
- 统一页面基底：所有页面改用 `FilesBackdrop`（顶部品牌暖色晕染 → 页面底色的纵向渐变）+ 透明 `Scaffold`，状态栏与导航栏透明，浅深色一致。
- 首页：存储概览卡片改为大圆角渐变面板（图标徽标、可点箭头、渐变进度条、已用比例胶囊 + 可用空间），分类卡片改为三列等宽大圆角卡片（渐变徽标 + 名称 + `labelSmall` 数量 / 大小），隐私说明页脚改为独立面板。
- 目录浏览 / 分类 / 搜索：顶栏图标按钮改为圆形描边按钮；面包屑改为胶囊样式并自动滚动到末级；列表上方新增汇总条 `ListMetaBar`（「N 项」/「找到 N 项」/「合计大小」+ 排序胶囊 `SortChip`）；文件行改为圆角卡片（类型渐变徽标、名称、`大小 · 时间` 或 `文件夹 · 时间`、文件夹右侧箭头圆点），选中态底色 / 描边平滑过渡；分类页顶栏副标题显示当前分类合计大小，文件行副标题显示所在位置。
- 多选与剪贴板：多选顶栏与普通顶栏通过 `AnimatedContent` 淡入淡出切换；底部多选栏改为抬升圆角面板（5 个 / 4 个等距操作，删除使用危险色，去掉与顶栏重复的「已选 N 项」）；剪贴板条改为圆角面板（左侧圆形图标 + 文案 + 渐变胶囊「粘贴到此 / 移动到此处」+ 清除按钮）。
- 排序面板：隐藏系统拖拽条改为自绘把手，字段与顺序两组胶囊单选（选中态颜色动画）。
- 权限引导页：重新设计为居中主视觉徽标（三层圆形 + 盾牌图标）、两张说明卡片（用途说明含「无网络权限」提示条、编号步骤）、全宽主按钮 + 次按钮 + 文字按钮「已授权，重新检查」。
- 空状态、扫描态、加载态、对话框（名称输入、删除确认、详情、操作进度）与 Snackbar 全面换用新色板、圆角与进度条样式。
- 文档与版本号更新。

### Added

- `ui/components/FilesMotion.kt`：`FilesBackdrop` 页面基底；`pressClickable` / `pressCombinedClickable` 按压回弹（`spring` 缩放）+ 触感反馈（点击用 `TextHandleMove`，长按用 `LongPress`，行内多选切换带轻震动）；`staggeredEntrance` 列表 / 卡片按序错落入场。
- 页面转场：授权态切换淡入淡出；首页 / 浏览 / 分类 / 搜索按返回栈深度做前进 / 后退方向的水平位移 + 淡入淡出转场（`AnimatedContent`）。
- 列表动效：目录浏览、分类、搜索结果使用 `Modifier.animateItem()`，切换排序时条目平滑重排；底部操作条（多选栏 / 剪贴板条）与目录内搜索行带滑入滑出 + 淡入淡出动画；多选进入 / 退出时文件行勾选框水平展开、文件夹箭头淡出。
- 若干新文案：`sort_field_label`、`sort_order_label`、`category_total_size`、`browser_root_subtitle`。

## [0.1.0] - 2026-12-28

### Added

- Android-native file manager MVP (Kotlin 2.4.21, Jetpack Compose, Material 3, AGP 9.4.1, Gradle 9.8.2, minSdk 26 / targetSdk 36), package `com.zenkit.files`.
- Home screen: storage overview card (used / total / percent / available) and six category entries (下载 / 图片 / 视频 / 音频 / 文档 / 安装包) with count and size summaries, background scan status, privacy footer with version.
- Directory browser: file rows with kind badge, size and modified time, breadcrumb navigation with auto-scroll, sort sheet (name / size / time / type, asc / desc, folders first), in-directory filter, overflow menu (new folder / sort / select all / refresh).
- Global search screen with 250 ms debounce, full shared-storage walk (skips hidden dirs, root `Android`, unreadable dirs; capped at 30,000 files / 200 results), location subtitle, cancellation on leaving.
- Category screens for the six home categories with scanning state, empty state and truncation banner.
- File operations: new folder, rename, delete with confirmation, copy / cut / paste with clipboard bar, details dialog, multi-select batch copy / cut / rename / details / delete.
- Paste safety and error handling: skip same-directory cut and paste-into-itself, auto-rename conflicts to `name (1).ext`, continue after single-item failures and summarize results, streamed 128 KB chunk copy with progress and cancellation (partial destination cleaned up), atomic move with copy-then-delete fallback, preserved last-modified time.
- Access via shared storage: `MANAGE_EXTERNAL_STORAGE` on API 30+ with settings deep link, runtime read / write permission on API 26–29; no `INTERNET` permission. Chinese permission explanation screen with request / settings / recheck actions.
- Pure-Kotlin `domain` layer (`PathUtils`, `FileClassifier`, `FileSorter`, `FileSearch`, `FileFormat`, `PastePlanner`, `StorageScanner`, `FileManager`) and `data` layer (`LocalFileSystem`, `StorageAccess`, `AppContainer`).
- 68 JVM unit tests (domain + LocalFileSystem on real temp directories), all passing.
- Docs: Chinese README, execution plan, decision record (shared storage vs SAF), changelog.
- Unified ZenKit v1 launcher icon: adaptive foreground / background PNG layers in `mipmap-xxxhdpi`, `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`, legacy `ic_launcher` / `ic_launcher_round` PNGs for mdpi–xxxhdpi, manifest `android:icon` / `android:roundIcon`; placeholder vector removed.
