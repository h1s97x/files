# ZenKit Files 执行计划

## P0 — 仓库与技术路线

- [x] 明确 Android 原生技术路线（Kotlin + Jetpack Compose + Material 3）
- [x] 对齐兄弟仓结构：单模块 `app/` + 纯 Kotlin `domain/` + `data/` + `ui/`
- [x] `settings.gradle.kts` 通过 `-PzenkitCommonPath` 以 composite build 接入 `zenkit-common`（不修改共享库）
- [x] 本地 `git init`，分支 `main`，配置 CNB 私有仓库 `origin`（先不 push，等用户确认）

## P1 — Domain 层（纯 Kotlin，可 JVM 单测）

- [x] `FileModels`：FileKind / HomeCategory / FileEntry / SortSpec / StorageStats / ClipboardState / 进度与结果模型 / ErrorKind
- [x] `PathUtils`：规范化、拼接、父目录、名称校验（空 / 保留名 / 非法字符 / 超长）、重名去重、面包屑、相对路径
- [x] `FileClassifier`：扩展名 → 类型、分类归属（下载 / 图片 / 视频 / 音频 / 文档 / 安装包）
- [x] `FileSorter`：名称 / 大小 / 时间 / 类型，文件夹置顶、稳定排序
- [x] `FileSearch`：目录内多关键词筛选
- [x] `FileFormat`：大小（1024 进制、一位小数）与时间（今天 / 昨天 / 日期 / 完整时间）
- [x] `PastePlanner`：跳过自身 / 同目录剪切 / 重复项、冲突改名
- [x] `StorageScanner`：全盘索引（跳过隐藏与 Android、数量上限、可取消）、全盘搜索、分类汇总与过滤
- [x] `FileManager`：批量粘贴与删除（进度、取消、部分失败汇总）

## P2 — Data 层

- [x] `LocalFileSystem`：`java.io.File` + `Dispatchers.IO`，分块流式复制、原子移动与降级、取消清理、递归统计、存储容量
- [x] `StorageAccess`：授权检查、所有文件访问权限页 / 应用详情页跳转、存储根路径
- [x] `AppContainer` 组装

## P3 — UI 层

- [x] `FilesTheme`：浅 / 深色 `FilesPalette`、`FilesShapes`、`kindTone`、`FilesTypography`
- [x] `FilesIcons`：Canvas 绘制图标集；`FilesUi`：FileRow、KindBadge、StorageBar、SelectionBar、ClipboardBar、对话框、底部面板、通用按钮与搜索框
- [x] `FilesViewModel`：单一 `StateFlow`，授权 / 路由 / 排序 / 多选 / 剪贴板 / 操作进度 / 浮层 / Snackbar 事件 / 防抖搜索 / 可取消扫描
- [x] 首页：存储概览卡片、六分类网格、扫描状态、隐私页脚
- [x] 目录浏览页：面包屑、排序、目录内筛选、更多菜单、多选、剪贴板条、空状态与重试
- [x] 分类页：扫描态、列表、截断提示、排序、多选
- [x] 全局搜索页：输入框、结果汇总、排序、多选
- [x] 权限说明页：用途说明、不联网声明、去开启 / 应用设置 / 重新检查
- [x] `FilesApp`：路由分发、对话框浮层、返回键分级处理、事件 → Snackbar
- [x] `MainActivity`：edge-to-edge、权限申请 launcher、onResume 刷新授权

## P4 — 资源与图标

- [x] `strings.xml` 全中文文案、`themes.xml`
- [x] 占位图标 `drawable/ic_launcher_placeholder.xml`（已移除）
- [x] 接入 ZenKit v1 统一图标（`mipmap-anydpi-v26/ic_launcher.xml` / `ic_launcher_round.xml` + `mipmap-xxxhdpi` 前景 / 背景 PNG + mdpi–xxxhdpi 传统兜底 PNG）

## P5 — 测试与交付

- [x] `domain` 与 `LocalFileSystem` JVM 单测 68 个全部通过
- [x] `assembleDebug` 构建成功
- [x] 中文文档：README.md、CHANGELOG.md、docs/EXECUTION_PLAN.md、docs/DECISION.md
- [x] 本地 git 提交（不 push，等用户确认）
- [ ] 模拟器 / 真机核验（授权引导、六分类扫描、目录浏览与面包屑、新建 / 重命名 / 删除、复制剪切粘贴、大文件取消、深色模式）— 已部分完成（见 P6 / P7 与 TODO.md「未验证」清单）

## P6 — 0.2 视觉升级（ColorOS 17 风格，不扩功能）

- [x] 语义色板 / 字体层级 / 圆角体系重做（`FilesTheme.kt`）：浅深色主色、tonal 背景、描边与类型配色，同步 Material 3 ColorScheme
- [x] 动效与反馈基础（`FilesMotion.kt`）：页面基底晕染、按压回弹 + 触感、错落入场
- [x] 页面转场：授权态淡入淡出；路由按返回栈深度前进 / 后退位移 + 淡入淡出
- [x] 组件重做（`FilesUi.kt`）：文件行卡片、类型徽标、存储 / 操作进度条、汇总条 + 排序胶囊、多选栏、剪贴板条、排序面板、对话框、Snackbar、搜索框、胶囊按钮
- [x] 首页：渐变存储卡片、三列分类卡片、隐私页脚
- [x] 目录浏览：圆形顶栏按钮、胶囊面包屑、汇总条、目录内搜索行进出动画、`animateItem()` 重排、底部条进出动画
- [x] 分类页：顶栏合计大小副标题、扫描态、截断提示、列表重排
- [x] 搜索页：重心搜索框、空 / 加载 / 无结果 / 结果四态、底部条
- [x] 权限引导页：主视觉徽标、说明卡片、编号步骤、按钮组
- [x] 主模拟器（`CnbPocket_API36`）实测：0.2 升级过程构建 / 升级前构建上核过浅色首页、权限引导页、空目录、搜索空闲与结果、排序面板、分类页（升级前）、多选栏（升级前）；深色首页、权限引导页、详情对话框、分类页、多选栏
- [x] 0.2.0 最终版构建（APK 10,938,218 字节）复核：深色首页（扫描中 / 完成）、目录浏览根目录（副标题「根目录 · 全部文件夹」）、Download 子目录、多选态（顶栏「已选 1 项」、底部 5 按钮无重复计数、选中行高亮）、剪贴板条与 Snackbar；浅色 Download 子目录与剪贴板条、点击「粘贴到此」粘贴（冲突改名生成「会议纪要 (1).docx」，7 → 8 项）
- [ ] 主模拟器补测（0.2.0 同目录刷新保留列表、名称错误清除、多选栏展开动画、对比度修复移至 P7 跟踪）：空目录、名称输入 / 删除确认 / 详情 / 操作进度对话框、排序切换重排与页面转场观感、新建 / 重命名 / 删除 / 剪切 / 移动流程与触感反馈、大文件复制取消

## P7 — 0.2.1 体验与无障碍打磨（不扩功能）

- [x] 无障碍语义：多选行 `selected`、排序面板 `selectableGroup` / 单选 `selected`、排序胶囊朗读文案与 `Role.RadioButton`、存储条 / 操作进度条进度语义、名称错误 `liveRegion`、卡片 / 面包屑 / 多选操作 / 取消按钮角色、搜索框描述（`5cef576`）
- [x] 名称输入 200 字符起显示 `已输入/255` 计数，上限与 `PathUtils.MAX_NAME_LENGTH` 统一（`5cef576`）
- [x] 同目录刷新 / 变更后重载保留列表与搜索状态；已有列表时刷新失败保留旧内容并经 Snackbar 提示「刷新失败：原因」（`7845ee2`）
- [x] 名称对话框修改输入时清除旧校验错误（`0a4e41c`）
- [x] 多选栏单选操作（重命名 / 详情）淡入 + 水平展开 / 收起动画（`006c732`）
- [x] 对比度修复：浅色 `muted` `#676C74`、`danger` `#C4363B`、新增 `accentText`（浅 `#C2410C` / 深 `#FF9A45`）与 `snackbarAction`（浅 `#F9831F` / 深 `#B83C0C`，深色浅底 Snackbar 操作文字对比度 1.75 → 4.7）；对话框 / 进度百分比 / 目录内搜索取消 / 权限页重新检查改用 `accentText`（`98f9b79`）
- [x] 版本号 0.2.1 / versionCode 3（`989b4c6`），新增 `TODO.md` 并同步 README / CHANGELOG / 执行计划
- [x] `:app:testDebugUnitTest` 68 通过 / 0 失败，`:app:assembleDebug` 成功（APK 10,955,862 字节，SHA-256 `6b55274c74ee9efa78323a177697c3e56b4022fd3b550de809895c9b67dc113b`）
- [x] 主模拟器 0.2.1 实测：浅色首页、搜索空闲、分类页「文档」（合计 173.4 KB / 6 项）、详情对话框、多选单选与多选两态底栏、重命名对话框；深色首页（刷新后索引与分类统计）、搜索加载 / 空结果 / 结果态、排序面板与「降序」重排
- [ ] 主模拟器补测（多会话共用焦点被切换，见 TODO.md「未验证」）：名称对话框校验错误展示与输入清除、新建文件夹 / 删除确认 / 操作进度（含取消）对话框、空目录空状态、权限引导页、剪贴板条与 Snackbar、深色各对话框、新建 / 重命名 / 删除 / 剪切 / 移动完整流程与触感反馈、大文件复制取消、动效实际观感、同目录刷新与失败 Snackbar 路径、TalkBack 实际朗读

## 后续版本候选

- [ ] 文件预览与第三方应用打开（FileProvider）
- [ ] 压缩包查看 / 解压、APK 安装
- [ ] 回收站 / 撤销删除
- [ ] 最近文件、SD 卡 / U 盘跨存储操作
- [ ] 主题与字号设置
