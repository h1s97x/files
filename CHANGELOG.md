# Changelog

All notable changes to Files will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

### Added

- CI 与覆盖率门槛：`.cnb.yml` 在 `main` 推送与 PR 均运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`（JaCoCo 兼容 XML）与 `:app:koverVerifyDebug`；`app/build.gradle.kts` 启用 Kover debug 变体行覆盖率门槛 `minBound(30)`（当前基线 35.44%）；README 增加 CI / 覆盖率徽标与说明，`docs/ENGINEERING.md` 与 `TODO.md` 同步流水线与基线；本次仅工程化与文档调整，未改业务代码、未新增依赖、版本号保持 0.0.5。

## [0.0.5] - 2026-12-31

### Added

- 压缩包单条目解压：压缩包弹窗每个文件条目新增「解压」按钮，仅解压所选条目到目标目录（默认压缩包所在目录，重名自动生成唯一名称，弹窗保持打开）；`ZipArchive.extractEntry` 覆盖 ZIP / 7z / TAR / gz·bz2·xz，校验路径安全、加密密码与取消清理；新增 2 个 `ArchiveFormatsTest` 与 1 个 ViewModel 用例。
- 图片预览旋转与相邻切换：图片预览顶部新增「旋转」按钮按 90° 循环旋转（旋转后复位缩放）；同目录多张图片时显示「上一张 / 下一张」与序号，首尾循环切换；新增 1 个 `PreviewTest` 与 1 个 ViewModel 用例。
- 批量重命名：多选栏常驻重命名入口，支持 `{name}` 原名与 `{n}` 序号模板、文件自动保留扩展名，校验非法名、超长与同目录冲突，提示部分失败；新增 5 个 `BatchRenameTest` 与 2 个 ViewModel 用例。
- 单测总数 200 个（19 个测试类）全部通过；`:app:assembleDebug` 与 `:app:ktlintCheck` 通过（离线）。

## [0.0.4] - 2026-12-31

### Added

- 分卷归档浏览与解压：支持编号分卷（`.zip.001` / `.7z.001` / `.tar.gz.001` 等 `.001` 起连续分卷）与经典 ZIP 分卷（`.z01` + `.zip`）的识别、列表与解压；分类与归档入口识别分卷后缀，解压生成的文件夹名去掉分卷序号后缀；新增 4 个 `ArchiveFormatsTest` 用例（编号分卷 ZIP / 7z / tar.gz 与单文件 gz、经典 ZIP 分卷）与 1 个 ViewModel 用例。
- 压缩与解压取消操作：进度对话框对压缩 / 解压 / 粘贴等非删除操作显示「取消」，取消后中止分块拷贝与条目循环、删除未完成文件与 `.part` 临时产物，并分别提示「已取消解压 / 已取消压缩」；新增 2 个 `ArchiveFormatsTest` 与 2 个 ViewModel 用例。
- 预览图片手势缩放：图片预览支持双指缩放（1x–5x）与拖拽平移，位移按容器边界钳制；双击在原始比例与 2.5x 之间切换，切换图片自动复位。
- 单测总数 188 个（18 个测试类）全部通过；`:app:assembleDebug` 与 `:app:ktlintCheck` 通过（离线）。

### Notes

- 仍不支持 RAR（无宽松许可纯 Java 实现）、头部加密 7z 创建与字节级进度；编号分卷 ZIP 的末卷小于 22 字节时 zip4j 无法读取（已知限制）。

## [0.0.3] - 2026-12-31

### Added

- TAR / 压缩流浏览与解压：支持 TAR、tar.gz / tgz、tar.bz2 / tbz2 / tbz、tar.xz / txz 与单文件 gz / bz2 / xz 的识别（扩展名 + 魔数嗅探 + 内嵌 TAR 探测）、条目列表与解压；跳过符号链接 / 硬链接 / 设备文件与 `../` 越界条目；gzip 解压大小取 ISIZE 尾部，bz2 / xz 流式统计（大文件列表较慢）；复用 commons-compress 1.27.1 与 xz 1.10，无新增归档依赖；分类与 MIME 补齐 tgz / tbz2 / tbz / txz；新增 TAR / 压缩流夹具与 5 个 `ArchiveFormatsTest` 用例。
- 加密 ZIP / 7z 创建：多选「压缩」可选 ZIP 或 7z 格式并选填密码（ZIP 使用 zip4j AES-256，7z 使用内容加密，留空不加密）；压缩对话框新增格式胶囊与掩码密码输入，切换格式自动联动名称后缀，提交时纠正错误后缀；沿用 `.part` 临时文件 + 原子重命名与失败清理；新增 3 个 `ArchiveFormatsTest` 用例与 1 个 ViewModel 用例。
- 图片预览 EXIF 方向纠正：新增 `ExifOrientation` 纯逻辑映射（8 种方向 → 旋转 + 水平镜像），预览解码后按 Matrix 纠正并交换宽高；引入 androidx.exifinterface 1.3.6（Apache-2.0）；新增 1 个 `PreviewTest` 用例。
- 单测总数 179 个（18 个测试类）全部通过；`:app:assembleDebug` 与 `:app:ktlintCheck` 通过（离线）。

### Fixed

- 修复损坏 gz / bz2 / xz 解压时头部错误被吞为「失败 1 项」的问题，改为与列表一致抛出打开失败原因。
- 修复压缩格式切换时 `.7z` 后缀按 4 字符截断导致名称丢失的问题（`.7z` 为 3 字符）。

### Notes

- RAR 浏览 / 解压未落地：junrar / UnRAR 许可非宽松，暂无宽松许可的纯 Java 实现；分卷压缩包、压缩中途取消与字节级进度、头部加密 7z 创建留待后续版本。

## [0.0.2] - 2026-12-31

### Added

- 存储分析：首页新增「存储分析」入口，展示存储总占用与文件数、按文件类型（图片 / 视频 / 音频 / 文档 / 压缩包 / 安装包 / 其他）统计占用并绘制 Compose Canvas 环形图与占比列表、按顶层文件夹统计占用条形图、大文件排行；点击类型 / 大文件进入列表、点击文件夹或「定位」进入目录浏览；列表内删除沿用二次确认并移入回收站，删除后返回统计自动刷新；新增 `StorageAnalyzer` 领域聚合与 `StorageAnalyzerTest` 3 个用例、`StorageAnalysisScreen` / `AnalysisListScreen` 界面与 1 个 ViewModel 用例。
- 归档能力升级：ZIP 浏览 / 解压迁移到 zip4j（支持 ZIP64、AES 与传统 ZipCrypto 加密 ZIP，加密包提示输入密码并区分未输入与错误密码）；新增 7z 归档浏览与解压（commons-compress + xz），支持加密 7z 内容密码与跳过不安全条目；新增 `ArchiveFixtures` 夹具与 `ArchiveFormatsTest` 8 个用例（AES / ZipCrypto / 手写 ZIP64 / 7z 列表与解压、危险条目、加密 7z 与错误密码、损坏包）及 2 个 ViewModel 用例（AES ZIP 与加密 7z 的密码重试与失败清理）。
- 回收站内重命名与撤销：回收站条目新增「重命名」，校验空名 / 非法字符 / 清单内重名冲突，仅更新回收站清单中的原路径、保留实体文件；重命名成功 Snackbar 提供「撤销」，把回收站条目恢复为原名称与原位置，条目缺失或与清单内其他条目重名时提示失败原因。
- 内置 ZIP 压缩：浏览 / 分类 / 搜索页多选栏新增「压缩」，可自定义压缩包名称与目标目录（目录选择器支持逐级进入、返回上级与加载 / 无权限提示），重名自动生成唯一名称；递归打包文件与空目录，跳过目标与 `.part` 临时文件，先写临时文件再原子重命名，失败清理残留。
- ZIP 解压增强：支持选择目标目录（默认当前目录并创建唯一文件夹）；压缩与解压均显示逐项进度（已处理 / 总数 / 当前条目），失败按错误类型提示且解压失败清理未完成目录。
- 回收站重命名与 ZIP 压缩解压单测：新增 2 个 `TrashManagerTest`、3 个回收站重命名 ViewModel 用例、4 个 `ZipArchiveTest`（压缩往返与进度、跳过自身与根名去重、缺失 / 已存在目标拒绝、跳过条目进度）与 6 个 ZIP ViewModel 用例（多选压缩、目录选择器与名称保留、名称校验与目标失败、解压目标目录、选择器返回与错误、压缩包 / 目标缺失）；单测总数 155 个（16 个测试类）。
- 内置文本 / 图片预览：点击常见文本（TXT / Markdown / 日志 / 代码 / JSON / XML / CSV 等）或图片（JPG / PNG / GIF / WebP / BMP）直接在应用内全屏预览，不依赖第三方应用；文本自动识别 UTF-8（含 BOM）/ UTF-16 LE / UTF-16 BE / GB18030（兼容 GBK），上限 256 KB 并提示截断，二进制或含过多控制字符时给出提示；图片限制 64 MB、6400 万像素并按最长边 2048 px 降采样解码，GIF 显示首帧；预览页可一键改用「其他应用打开」；详情对话框入口显示为「预览」；成功预览写入「最近打开」。
- 重命名撤销：重命名成功后 Snackbar 提供「撤销」，把条目从新路径移回原路径，恢复原名称与位置（文件与文件夹均支持）；原位置已被占用或改名后的条目已不存在时提示失败原因，撤销与删除 / 粘贴 / 恢复等操作互斥，避免重复触发。
- 预览与重命名撤销单测：新增 `PreviewTest` 8 个用例（类型识别、采样倍数、UTF-8 / UTF-16 BOM、GB18030 回退、二进制拒绝、截断尾部处理）、3 个预览 ViewModel 用例（文本预览与最近记录、图片预览与其他应用打开、缺失 / 不支持类型）以及重命名撤销 3 个 ViewModel 用例（文件恢复与列表刷新、文件夹恢复、冲突 / 缺失 / 相同路径保护）；单测总数 140 个（16 个测试类）。
- 第三方应用打开与 APK 安装：点击文件时通过 `FileProvider`（`${applicationId}.fileprovider`）以只读 `content://` URI 交给系统已安装应用打开，按扩展名映射 MIME 类型（`MimeTypes`），无可用应用 / 权限失败时给出 Snackbar 提示；详情对话框新增「打开 / 安装 / 查看压缩包」按钮。
- 点击 APK 触发系统安装流程：未授予「安装未知应用」时跳转到系统授权页并提示授权后重试；清单新增 `REQUEST_INSTALL_PACKAGES` 权限声明。
- 外观设置：首页顶栏新增外观入口，可选择主题（跟随系统 / 浅色 / 深色）与字号（小 / 标准 / 大 / 特大），设置通过 `SharedPreferences` 持久化并在启动时恢复；`FilesTheme` 支持叠加字号缩放。
- `androidx.core` 使用 1.18.0（兼容 compileSdk 36）。
- 最近打开：打开成功的文件自动记录（去重置顶，最多 8 条，SharedPreferences 持久化），首页展示最近 5 条可点击再次打开，支持一键清除；启动与首页刷新时自动剔除已不存在的文件。
- 压缩包查看与解压：点击 ZIP 文件弹出内容列表（目录 / 大小 / 最多 2000 条截断提示，不安全路径高亮标记），可一键解压到当前目录并自动生成不重名文件夹；拒绝 `../`、绝对路径、盘符等 Zip Slip 条目；完成后提示成功 / 跳过 / 失败数量。
- 回收站与撤销删除：删除改为移入应用私有回收站目录（清单 `SharedPreferences` 持久化，保留 7 天、最多 200 条，超期启动时自动清理）；删除完成 Snackbar 提供「撤销」按批次恢复到原路径，原位置已有同名项时自动生成不重名名称。
- 回收站页面：首页存在已删除项时显示入口卡片，可进入回收站查看原路径与删除时间，支持单项恢复、恢复全部与二次确认清空。
- ViewModel 状态机单测：新增 `AppDependencies` 接口（`AppContainer` 实现）隔离 Android 依赖，引入 `kotlinx-coroutines-test` 1.11.0，新增 `FilesViewModelTest` 24 个用例覆盖导航栈、刷新失败保留列表、多选与剪贴板、新建校验、删除 / 撤销、回收站恢复与清空、搜索防抖、外观持久化、缺少压缩包、并发授权刷新不重复扫描、详情对话框打开压缩包、粘贴复制、取消剪切粘贴、重复恢复 / 撤销互斥、重命名校验与冲突、分类页过滤与刷新、详情统计与缺失文件、取消复制粘贴、操作进行中确认删除、打开器结果与最近文件清理、浏览搜索与排序状态、批量部分删除失败与撤销、空回收站清空忽略、压缩包解压成功摘要。
- 纯逻辑层边界单测：为 `RecentFiles`（去重 / 非法行 / 截断）、`TrashManager`（空删除 / 未知或丢失条目恢复 / 清空失败保留 / 恢复失败保留）、`StorageScanner`（缺失根目录 / 零上限 / 空树与取消）、`ZipArchive`（损坏包解压 / 反斜杠归一化 / 空包）、`PathUtils`（相对路径归一化 / 越界 join / 父级边界）补充 11 个用例。单测总数 126 个。

### Fixed

- 修复详情对话框点击「查看压缩包 / 打开」后，压缩包内容弹窗被紧接着的关闭弹窗逻辑立即关掉的问题（新增 `openEntryFromDetails`，先关详情再执行打开动作）。
- 启动时 `onCreate` 与 `onResume` 连续触发授权刷新时，不再重复重启正在进行的全盘扫描。
- 回收站批次目录探测异常时按「不存在」处理，不再中断整批删除。
- 剪切粘贴中途取消时保留失败项与尚未处理且源文件仍存在的条目，不再误清空剪贴板。
- 复制粘贴中途取消时剪贴板同样只保留失败项与尚未处理且源文件仍存在的条目，已复制 / 已跳过项不再保留，避免重试时重复复制。
- 操作进行中（粘贴 / 恢复 / 清空等）点击删除确认不再静默丢弃：确认框保持打开，操作结束后可再次确认删除。
- 回收站单项恢复、恢复全部、撤销删除与清空操作纳入统一操作互斥，重复触发或与删除 / 粘贴并发时不再重复执行。

### Docs

- 新增 `docs/DEVICE_VERIFICATION.md`：真机 / 模拟器验收步骤（名称对话框、对话框与进度取消、空态权限页、剪贴板与 Snackbar、完整流程触感、动效、刷新错误、TalkBack、第三方打开 / APK 安装、ZIP（含压缩与目标目录）、回收站（含重命名与撤销）、启动扫描、内置文本 / 图片预览、重命名撤销）。

## [0.0.1] - 2026-12-29

### 变更

- 套件统一发布：版本号统一为 `0.0.1`（`VERSION_NAME=0.0.1`，`VERSION_CODE=1`），与 ZenKit 其余 App 对齐。
- 包名 / `applicationId` 未改动，功能与代码逻辑无变更。

## [0.2.1] - 2026-12-29

### Added

- 无障碍语义补全：多选态文件行暴露 `selected` 状态，排序面板字段 / 顺序组使用 `selectableGroup`，排序胶囊补充 `Role.RadioButton` 与 `selected`，排序胶囊按钮朗读「排序方式：字段 · 顺序」；存储条提供已用百分比朗读与 `progressBarRangeInfo`，操作进度条提供进度语义；首页存储卡片 / 分类卡片、多选操作、面包屑、目录内搜索「取消」声明按钮角色；搜索框补充提示文案描述；名称输入错误提示使用 `liveRegion` 礼貌播报。
- 名称输入框在输入 200 字符起显示 `已输入/255` 计数，输入上限与 `PathUtils.MAX_NAME_LENGTH`（255）统一。
- 同目录刷新失败且已有可见列表时，通过 Snackbar 提示「刷新失败：原因」（`UiEvent.LoadFailed` / `event_load_failed`）。
- 语义色 `accentText`（浅色 `#C2410C` / 深色 `#FF9A45`）与 `snackbarAction`（浅色 `#F9831F` / 深色 `#B83C0C`）。

### Fixed

- 同目录刷新或文件变更后重载时保留已有条目、搜索词与目录内搜索模式，不再闪回加载态与跳回顶部；已有列表时刷新失败保留旧内容，不再整页替换为错误页。
- 名称对话框（新建 / 重命名）提交校验报错后，修改输入内容立即清除旧错误提示。
- 深色模式浅底 Snackbar 操作文字对比度由约 1.75 提升至约 4.7。

### Changed

- 浅色 `muted` 由 `#8A8D93` 加深至 `#676C74`（对比度约 3.0 → 4.8），浅色 `danger` 由 `#E5484D` 加深至 `#C4363B`（约 3.6 → 4.9）；名称弹窗确定、详情关闭、操作进度百分比、目录内搜索取消、权限页「重新检查」改用 `accentText`。
- 多选栏中「重命名」「详情」操作随单选 / 多选状态淡入 + 水平展开 / 收起过渡。
- 版本号升至 0.2.1（versionCode 3）；新增 TODO.md 并同步 README / 执行计划验证结论。

## [0.2.0] - 2026-12-28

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
