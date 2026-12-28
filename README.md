# ZenKit 文件管理（ZenKit Files）

面向国内使用习惯的 Android 原生文件管理应用，对标 OPPO ColorOS 17 系统「文件管理」，全简体中文界面，纯本地、不联网，无账号、无云同步、无 AI、无广告、无统计，是 ZenKit 中文化工具套件的一员。

> 当前状态：**v0.2.0（视觉升级）可构建**（debug APK 可产出，68 个 JVM 单元测试全部通过，已接入 ZenKit v1 统一图标；主模拟器上完成了部分界面实测，未验清单见下文「验证结果」）。

## 功能

### 首页

- **存储空间概览卡片**：显示内部存储总量、已用量、已用百分比与可用空间（`StorageBar` 进度条），点击直接进入内部存储根目录。
- **分类入口**（六宫格卡片）：下载、图片、视频、音频、文档、安装包；每张卡片显示文件数量与总大小（后台扫描完成后更新，扫描中显示「正在统计…」）。
- **扫描状态行**：显示「正在统计…」「已统计 N 个文件」「仅统计前 N 个文件」。
- **隐私说明页脚**：说明本应用不联网、不申请网络权限，并显示版本号。
- 顶栏提供全局搜索与刷新统计按钮。

### 浏览

- **目录列表**：每行显示类型徽标（文件夹 / 图片 / 视频 / 音频 / 文档 / 压缩包 / 安装包 / 其他）、名称、大小、修改时间（今天 / 昨天 / `M月D日 HH:mm` / `YYYY年M月D日`）。
- **面包屑导航**：从「内部存储」开始逐级展示，可横向滚动并自动定位到末级，点击任意上级直接跳转。
- **排序**：按名称、大小、时间、类型，支持升序 / 降序；文件夹始终排在文件前面；排序面板为底部弹出 `ModalBottomSheet`。
- **目录内筛选**：顶栏搜索图标切换为输入框，对当前目录即时过滤（多关键词空格分隔，忽略大小写）。
- **更多菜单**：新建文件夹、排序方式、全选、刷新。
- **全局搜索页**：250ms 防抖后遍历共享存储（跳过隐藏目录、根目录下的 `Android` 与不可读目录，最多索引 30,000 个文件、最多返回 200 条结果）；结果按当前位置显示父目录路径，命中上限时给出截断提示；支持取消（离开搜索页即停止）。

### 文件操作

- **新建文件夹**：中文命名校验（空名、保留名、非法字符 `/`、超长 255 字节）。
- **重命名**：校验规则同上，同名幂等，冲突时提示「已存在同名文件或文件夹」。
- **删除**（二次确认）：单文件、文件夹（递归）或多选批量；部分失败时逐项提示剩余项与首个错误原因（权限不足 / 不存在 / 输入输出错误等）。
- **复制 / 剪切 / 粘贴**：底部剪贴板条显示「已复制 N 项 / 已剪切 N 项」与粘贴、取消按钮；同名冲突自动生成 `名称 (1).扩展名`（同目录复制同理）。
- **移动**：优先原子 `renameTo`，跨分区或失败时降级为「复制后删除源」。
- **粘贴异常处理**：
  - 剪切到原目录、把文件夹复制 / 移动到其自身内部会被跳过并提示原因；
  - 单个条目失败不影响其余条目，结束后汇总「成功 N 项，失败 M 项（原因）」；
  - 目标目录不存在时逐项报告；
  - 复制大文件按 128KB 块流式拷贝并回报进度（当前文件、字节数、整体项数），操作对话框显示进度并可取消；
  - 取消时清理半成品文件 / 目录，不残留损坏数据；复制保留源文件修改时间。
- **详情**：路径、类型、大小（单个文件为字节数；文件夹递归统计文件数与文件夹数）、修改时间（完整格式 `YYYY年M月D日 HH:mm:ss`）。
- **多选批量操作**：长按任意条目进入多选，顶栏显示「已选 N 项」与全选 / 取消全选，底栏提供复制、剪切、重命名（仅单选）、详情、删除。

### 分类页

- 六个分类页统一复用：下载（`Download` 与 `Downloads` 目录内文件）、图片、视频、音频、文档、安装包。
- 扫描中显示加载态；空分类显示中文空状态；超过 30,000 个文件时顶部提示截断。
- 每行副标题显示文件所在父目录；点击文件夹进入目录，点击文件查看详情，长按多选；支持排序切换与刷新。

### 权限与访问方式

- 采用**共享存储直接访问**（`java.io.File`），不使用 SAF 存储访问框架（原因见 [docs/DECISION.md](docs/DECISION.md)）。
- Android 11（API 30）及以上申请「所有文件访问权限」（`MANAGE_EXTERNAL_STORAGE`），引导用户在系统设置中开启；Android 8.0–10（API 26–29）申请传统的读写外部存储运行时权限。
- 权限说明页逐条解释：为什么需要、用于做什么、**明确不申请网络权限**；提供「去开启 / 重新检查 / 打开应用设置」入口。

### 视觉与动效（0.2 视觉升级）

对标 ColorOS 17 的视觉语言，本轮只做表现层升级，不新增功能：

- **色板与 tonal 背景**：浅色 / 深色各一套语义色板（页面底色、顶部暖色晕染、面板 / 抬升面、描边 `hairline`、暖橙主色与强调渐变、危险色、八组深浅自适应的类型配色 `kindTone`）；每个页面以 `FilesBackdrop` 顶部品牌暖色晕染过渡到页面底色，状态栏与导航栏透明。
- **圆角与间距体系**：`FilesShapes` 定义胶囊、面板（28dp）、卡片（24dp）、控件（18dp）、行（20dp）、徽标（15dp）、底部面板（顶部 28dp）等圆角；页面统一 16–20dp 外边距与 3 列等宽分类卡片。
- **字体层级**：`FilesTypography` / Material 3 Typography 重定义大标题（30sp Bold 收紧字距）、标题、列表标题 / 副标题、辅助文字（`labelSmall`）与按钮文字，重要信息用正文色、次要信息用 `muted`。
- **组件**：圆形描边顶栏图标按钮、渐变类型徽标、圆角卡片文件行（类型徽标 + 名称 + `大小 · 时间` / `文件夹 · 时间` + 文件夹箭头）、胶囊面包屑、列表汇总条 + 排序胶囊、抬升圆角多选栏与剪贴板条（渐变「粘贴到此 / 移动到此处」按钮）、自绘把手排序面板、重新设计的对话框（名称输入、删除确认、详情、操作进度条）与胶囊 Snackbar。
- **页面**：首页（渐变存储卡片 + 三列分类卡片 + 隐私页脚）、目录浏览、分类（顶栏显示合计大小，行副标题显示所在位置）、全局搜索（空闲 / 加载 / 无结果 / 结果四态）、权限引导（三层圆形主视觉徽标 + 用途说明卡片 + 编号步骤 + 按钮组）、空状态与扫描态。
- **动效与反馈**：
  - 页面转场：授权态切换淡入淡出；首页 / 浏览 / 分类 / 搜索按返回栈深度做前进 / 后退方向的水平位移 + 淡入淡出；
  - 列表入场：首页卡片与各列表按序号错落淡入上移（`staggeredEntrance`）；
  - 列表重排：切换排序时通过 `Modifier.animateItem()` 平滑移动到新位置；
  - 选中 / 多选：勾选框颜色与对勾弹入动画、文件行选中底色 / 描边渐变、文件夹箭头淡出、勾选框水平展开；
  - 底部操作条与目录内搜索行带滑入滑出 + 淡入淡出动画；
  - 按压与触感：卡片 / 按钮按下轻微回弹（`spring`），点击与长按带系统触感反馈（长按进入多选有 `LongPress` 反馈）。

### 首批明确未做（放后续版本）

- 内置文件预览（图片 / 视频 / 音频 / 文本 / PDF 查看器）与第三方应用打开。
- 压缩包查看与解压、安装 APK、回收站 / 撤销删除。
- 最近文件、私密保险箱、FTP / SMB / 局域网传输、网盘（与「纯本地不联网」定位一致，不做网盘）。
- 收藏 / 标签 / 文件属性校验（MD5）、分屏与平板双栏布局。
- 主题切换与字号设置（跟随系统浅 / 深色）。

## 国内使用习惯与中文化

- 默认资源即简体中文，全部文案集中在 `res/values/strings.xml`，无英文兜底文案。
- 大小格式采用国内常见写法：`B` / `KB` / `MB` / `GB` / `TB`，保留一位小数（1024 进制）。
- 时间一律 24 小时制；相对日期按本地日历日判断：`今天 HH:mm` / `昨天 HH:mm` / `M月D日 HH:mm`（同年）/ `YYYY年M月D日`（更早）；详情中显示完整时间 `YYYY年M月D日 HH:mm:ss`。
- 内部存储根目录显示为「内部存储」，面包屑与位置副标题均为中文。
- 安装包分类直接显示 `.apk` 文件中文名称与大小，不做英文缩写。
- 空状态、错误提示、操作结果（Snackbar）全部中文且给出下一步（如「重试」「新建文件夹」）。

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin，app 模块不单独 apply `kotlin-android`）+ Gradle 9.8.2，JVM 17
- minSdk 26 / targetSdk 36 / compileSdk 36
- ViewModel：`lifecycle-viewmodel-compose` 2.10.0 + `lifecycle-runtime-compose`（`collectAsStateWithLifecycle`）；状态为单一 `StateFlow<FilesUiState>`
- 共享设计系统：`com.zenkit:common` 0.1.0（本仓库不修改，通过 `-PzenkitCommonPath=F:/code/h1s97x/zenkit-common` 以 composite build 引用；复用 `ZenKitTheme`、`ZenKitColors`、`ZenKitShapes`，本仓库定义 `FilesPalette` / `FilesShapes` 与 Canvas 图标集）
- 依赖原则：除 Compose / AndroidX / `zenkit-common` 外不引入额外三方库；不引入 Room / DataStore / 导航库（路由为 `FilesViewModel` 内 sealed `Route`）；测试只用 `kotlin("test-junit")`
- 无 GMS、Firebase、广告或统计 SDK；**未声明 `INTERNET` 权限**
- 图标：接入 ZenKit v1 统一图标（`res/mipmap-anydpi-v26/ic_launcher.xml` / `ic_launcher_round.xml` 引用 `mipmap-xxxhdpi/ic_launcher_foreground.png` + `ic_launcher_background.png` 自适应层，另有 mdpi–xxxhdpi 传统兜底 `ic_launcher.png` / `ic_launcher_round.png`）

## 权限与隐私

- `AndroidManifest.xml` 声明的权限只有存储访问：
  - `MANAGE_EXTERNAL_STORAGE`（API 30+，所有文件访问权限）
  - `READ_EXTERNAL_STORAGE`（`maxSdkVersion="32"`）/ `WRITE_EXTERNAL_STORAGE`（`maxSdkVersion="29"`），用于 API 26–29 的运行时授权；`requestLegacyExternalStorage="true"`
- **没有 `INTERNET` 权限**，应用不存在任何网络代码；`allowBackup="false"`，不参与系统备份。
- 不申请位置、相机、通讯录、短信、电话、通知等与文件管理无关的权限。
- 无账号、无云同步、无崩溃上报、无埋点；所有文件操作都在本机共享存储内直接完成。
- 权限用途在应用内权限说明页逐条展示，用户拒绝或未开启时不展示任何文件数据，只显示说明页。

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/files/
  MainActivity.kt          单 Activity，edge-to-edge，权限申请与系统设置跳转，onResume 刷新授权状态
  FilesApplication.kt      持有 AppContainer
  domain/                  纯 Kotlin 业务逻辑（不依赖 Android，JVM 可测）
    FileModels.kt          FileKind / HomeCategory / FileEntry / SortSpec / StorageStats / ClipboardState / CopyProgress / PasteProgress / ErrorKind 等模型
    PathUtils.kt           路径规范化、拼接、父目录、名称校验（空 / 保留名 / 非法字符 / 超长）、重名去重、面包屑、相对路径
    FileClassifier.kt      扩展名 → FileKind、分类归类规则（下载 / 图片 / 视频 / 音频 / 文档 / 安装包）
    FileSorter.kt          名称 / 大小 / 时间 / 类型排序，文件夹置顶、同级按名称稳定排序
    FileSearch.kt          目录内多关键词筛选
    FileFormat.kt          FileSizeFormat（B/KB/MB/GB/TB）、FileTimeFormat（今天 / 昨天 / 日期、完整时间）
    FileSystem.kt          文件系统抽象接口（list / stat / createDirectory / rename / delete / copyTo / moveTo / measure / storageStats）
    PastePlanner.kt        粘贴计划：跳过自身 / 同目录剪切 / 重复项，冲突时生成 (1)/(2) 新名称
    StorageScanner.kt      全盘索引（跳过隐藏与 Android、限制数量、可取消）、全盘搜索、分类汇总与过滤
    FileManager.kt         批量粘贴（复制 / 剪切，进度、取消、部分失败汇总）与批量删除
  data/                    Android / java.io 实现
    LocalFileSystem.kt     java.io.File + Dispatchers.IO 实现 FileSystem：分块流式复制、原子移动与降级、取消清理、递归统计与存储容量
    StorageAccess.kt       授权检查、跳转所有文件访问权限页 / 应用详情页、存储根路径
    AppContainer.kt        组装 LocalFileSystem / StorageScanner / FileManager
  ui/
    FilesViewModel.kt      单一 StateFlow：授权、路由（首页 / 浏览 / 分类 / 搜索）、排序、多选、剪贴板、操作进度、弹窗浮层、Snackbar 事件、防抖搜索
    FilesApp.kt            按授权状态与路由分发页面，承载对话框浮层、返回键处理、事件 → Snackbar
    HomeScreen.kt          首页：存储卡片、分类网格、扫描状态、隐私页脚
    BrowserScreen.kt       目录浏览：面包屑、排序、目录内筛选、多选、剪贴板条、空状态
    CategoryScreen.kt      分类页：扫描态、列表、截断提示
    SearchScreen.kt        全局搜索页：输入框、结果汇总、排序、多选
    PermissionScreen.kt    权限说明与授权引导页
    components/            FilesIcons（Canvas 图标）、FilesUi（FileRow、KindBadge、StorageBar、ListMetaBar、SelectionBar、ClipboardBar、各类对话框与底部面板、通用按钮与搜索框）、FilesMotion（FilesBackdrop、按压回弹 + 触感、错落入场）
    theme/FilesTheme.kt    浅 / 深色 FilesPalette、FilesShapes、kindTone、FilesTypography、FilesTheme
app/src/main/res/
  values/strings.xml       全部中文文案
  values/themes.xml        无 ActionBar 的启动主题
  mipmap-anydpi-v26/       自适应图标（ic_launcher / ic_launcher_round）
  mipmap-*/                传统兜底图标（mdpi–xxxhdpi）+ xxxhdpi 自适应前景 / 背景层
app/src/test/java/com/zenkit/files/
  domain/FileManagerTest.kt        9 个用例：复制 / 剪切粘贴、冲突改名、同目录与自身跳过、目标不存在、部分失败、取消、批量删除
  domain/StorageScannerTest.kt     7 个用例：索引跳过隐藏 / Android / 不可读、截断、取消、搜索与结果上限、分类汇总与过滤
  domain/FileSorterTest.kt         6 个用例：名称 / 大小 / 时间 / 类型排序、文件夹置顶、并列稳定
  domain/FileSearchTest.kt         4 个用例：多关键词、大小写、空白查询、过滤
  domain/PastePlannerTest.kt       8 个用例：跳过原因、重名冲突、目录自身、重复项去重
  domain/PathUtilsTest.kt          12 个用例：规范化、拼接、父目录、校验、去重、面包屑、相对路径
  domain/FileClassifierTest.kt     5 个用例：各类型识别与分类归属
  domain/FileFormatTest.kt         5 个用例：大小与时间格式化
  domain/FakeFileSystem.kt         测试用内存文件系统（支持失败注入与分块取消）
  data/LocalFileSystemTest.kt      12 个用例：真实临时目录上的列表 / 统计 / 新建 / 重命名 / 删除 / 复制（保留内容与时间戳、目录树、取消清理）/ 移动（原子与降级）/ 统计 / 存储容量
```

## 构建与测试

环境要求：JDK 17、Android SDK（compileSdk 36）。需搭配本地 `zenkit-common` 源码，且本机 C 盘空间紧张时建议把 Gradle 缓存放到 F 盘：

```bash
# 单元测试
GRADLE_USER_HOME=F:/gradle ./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain

# 构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
GRADLE_USER_HOME=F:/gradle ./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain
```

## 验证结果

- `:app:testDebugUnitTest`：**68 个测试全部通过**（9 个测试类，0 失败 0 错误，BUILD SUCCESSFUL）。
- `:app:assembleDebug`：**构建成功**，APK 10,938,218 字节（约 10.4 MB，`versionName 0.2.0` / `versionCode 2`，`app/build/outputs/apk/debug/app-debug.apk`）。
- 主模拟器 `CnbPocket_API36`（1080×2400，API 36，与其它会话共用）实测：
  - **0.2.0 最终版构建（APK 10,938,218 字节，对应提交 `298e84e`）复核**：
    - 深色：首页（扫描中 / 扫描完成，含「版本 0.2.0」页脚）、目录浏览根目录（副标题「根目录 · 全部文件夹」、39 项、汇总条 + 排序胶囊、文件夹行与箭头圆点）、Download 子目录（位置副标题「内部存储/Download」、胶囊面包屑、7 项、文档类型徽标行）、多选态（顶栏「已选 1 项」+ 取消 / 全选按钮、选中行高亮、底部 5 个操作按钮且无重复计数）、复制后的剪贴板条（「已复制 1 项，可粘贴到当前文件夹」+「粘贴到此」+ 清除）与 Snackbar「已复制 1 项到剪贴板」。
    - 浅色：Download 子目录 + 剪贴板条（奶白底色、白色圆角卡片、暖橙主按钮）；点击「粘贴到此」完成粘贴：冲突自动改名生成「会议纪要 (1).docx」，条目 7 → 8 项，剪贴板条消失。
  - **0.2 升级过程构建 / 升级前构建**上另已核过：浅色权限引导页、首页、空目录空状态、搜索空闲与搜索结果、排序面板、分类页（升级前）、多选栏（升级前）；深色权限引导页、首页、分类页、多选栏、详情对话框。这些界面在最终版构建上未逐一重拍。
- **未在模拟器验证的项**（待统一验收时补齐；开启授权可用 `adb shell appops set com.zenkit.files MANAGE_EXTERNAL_STORAGE allow`）：最终版构建上的权限引导页、搜索页、分类页「合计大小」副标题、排序面板、空目录空状态、名称输入 / 删除确认 / 详情 / 操作进度对话框；排序切换重排、页面转场、错落入场、底部条进出等动效的实际观感；新建 / 重命名 / 删除 / 剪切 / 移动流程与触感反馈；大文件复制取消。共用模拟器当时被多个会话频繁抢占焦点，部分操作需重试多次才生效。

## 已知限制与降级项

- **访问方式**：采用 `MANAGE_EXTERNAL_STORAGE`（所有文件访问权限）直接访问共享存储，而非 SAF；上架 Google Play 需说明用途（国内渠道 / 侧载不受影响）。
- **未在设备上完整验证**：见上文「未在模拟器验证的项」；`domain/` 与 `LocalFileSystem` 有 68 个 JVM 单测兜底，界面层以主模拟器上已完成的浅 / 深色页面走查为准。
- **未做 ViewModel / 界面自动化测试**：单测只覆盖 `domain/` 与 `data/LocalFileSystem`（真实临时目录）。
- **全盘扫描为内存索引**：最多扫描 30,000 个文件、搜索最多返回 200 条；超出时截断并提示，不做分页或持久化索引；根目录下的 `Android` 目录与隐藏目录（`.` 开头）不参与统计与搜索，但可在目录浏览中直接进入。
- **分类规则为扩展名启发式**：下载分类取 `Download` / `Downloads` 目录内文件（含其中的安装包与压缩包，会与安装包分类重复计数）；不含 `Telegram`、`WeiXin` 等第三方应用私有目录的特判。
- **文件操作**：不支持跨存储（SD 卡 / U 盘）选择目标；不存在系统回收站，删除即永久删除（有二次确认）；重命名不提供撤销。
- **体积统计**：文件夹大小在列表行中不显示（仅显示「文件夹 · 修改时间」），详情中递归统计（符号链接按不跟随处理）。
- **符号链接与权限**：`LocalFileSystem` 基于 `java.io.File`，不解析符号链接；只读目录 / 文件会映射为 `PERMISSION_DENIED` 并在操作结果中提示。
- **未添加 CI**：仓库暂无 `.cnb.yml`。

## 对共享库 zenkit-common 的建议（本次未修改）

本次只复用 `ZenKitTheme`、`ZenKitColors`、`ZenKitShapes`，以下内容先在文件管理本地实现，建议在出现第二个同类工具复用时再下沉：

- 语义色板：`surfaceAlt`、`accentSoft` / `onAccentSoft`、`danger`、`hairline`、类型徽标的多组 `KindTone` 浅 / 深取值。
- 字体层级：页面大标题、列表标题、列表副标题、辅助说明、胶囊按钮文字的统一样式。
- 通用组件：Canvas 图标集、`HeaderIconButton`、`AccentPillButton`、`SortChip`、`SearchField`、`EmptyState`、`KindBadge`、底部操作栏 / 剪贴板条、`ModalBottomSheet` 排序面板、破坏性确认 `AlertDialog`、名称输入 `AlertDialog`、操作进度对话框。
- 纯 Kotlin 工具：`FileSizeFormat`（1024 进制、一位小数）、`FileTimeFormat`（今天 / 昨天 / 日期、完整时间）、`PathUtils.validateName`（空 / 保留名 / 非法字符 / 长度校验）。
