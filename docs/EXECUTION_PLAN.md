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
- [ ] 模拟器 / 真机核验（授权引导、六分类扫描、目录浏览与面包屑、新建 / 重命名 / 删除、复制剪切粘贴、大文件取消、深色模式）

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
- [ ] 主模拟器补测（模拟器被多会话共用、频繁抢焦点，未能在本轮完成）：最终版构建上的权限引导页、搜索页、分类页「合计大小」副标题、排序面板、空目录、名称输入 / 删除确认 / 详情 / 操作进度对话框；排序切换重排、页面转场、错落入场、底部条进出等动效的实际观感；新建 / 重命名 / 删除 / 剪切 / 移动流程与触感反馈；大文件复制取消

## 后续版本候选

- [ ] 文件预览与第三方应用打开（FileProvider）
- [ ] 压缩包查看 / 解压、APK 安装
- [ ] 回收站 / 撤销删除
- [ ] 最近文件、SD 卡 / U 盘跨存储操作
- [ ] 主题与字号设置
