# TODO — ZenKit Files

> 当前版本：**0.0.5**（versionCode 5）；单测 200 个全部通过（19 个测试类）；debug APK 12,843,683 字节（`app/build/outputs/apk/debug/app-debug.apk`）。
> 最近一次更新：2026-12-31。

## 已完成（工程化 · CI 与覆盖率门禁）

- [x] CI 流水线：`.cnb.yml` 在 `main` 推送（`build-and-test`）与 PR（`pr-build-and-test`）均运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`（JaCoCo 兼容 XML）与 `:app:koverVerifyDebug`；PR 流水线不执行 GitHub 同步。
- [x] 覆盖率门槛：`app/build.gradle.kts` 配置 Kover debug 变体 `rule("line-coverage") { minBound(30) }`；当前基线行 35.44%（3076 / 8680）、分支 37.09%、指令 31.03%、方法 47.89%、类 74.90%（19 个测试类 200 项单测）；已本地验证门槛触发失败与通过两种情况。
- [x] 文档同步：README 增加 CI / 覆盖率徽标与「测试、CI 与覆盖率」说明；CHANGELOG 记录到 Unreleased；`docs/ENGINEERING.md` 更新流水线、覆盖率门槛与最新基线；本次不改业务代码、不新增依赖、版本号保持 0.0.5。

## 已完成（0.0.5 本轮）

- [x] 压缩包单条目解压：`ZipArchive.extractEntry` 覆盖 ZIP / 7z / TAR / gz·bz2·xz，校验条目路径安全、目录与加密密码（区分未输入 / 错误），失败或取消删除目标文件；压缩包弹窗每个文件条目新增「解压」按钮，仅解压所选条目到目标目录（默认压缩包所在目录，重名自动生成唯一名称，弹窗保持打开并提示位置）；新增 2 个 `ArchiveFormatsTest` 与 1 个 ViewModel 用例。
- [x] 图片预览旋转与相邻切换：预览顶部「旋转」按 90° 循环旋转（0→1→2→3→0），旋转后缩放 / 位移复位；同目录多张图片时记录兄弟列表与序号，显示「上一张 / 下一张」与 `n / m` 序号，首尾循环切换，加载中禁用相邻按钮；新增 `PreviewSupport.nextRotation` 与 1 个 `PreviewTest`、1 个 ViewModel 用例。
- [x] 批量重命名：新增 `BatchRenamePlanner`（模板 `{name}` 原名、`{n}` 序号，文件自动保留扩展名；校验空模板、无占位符、非法名、超长、同目录冲突（大小写不敏感）与批内重名）；多选栏常驻重命名入口（单项打开普通重命名），`Overlay.BatchRename` 对话框实时清错、提交前读取目标目录现有名称二次校验，顺序执行并统计成功 / 失败，部分失败给出 `BatchRenamed` / `BatchRenamePartial` / `BatchRenameFailed` 提示；新增 5 个 `BatchRenameTest` 与 2 个 ViewModel 用例。
- [x] 构建与单测：`:app:testDebugUnitTest` 200 通过 / 0 失败（19 个测试类），`:app:assembleDebug` 成功，`:app:ktlintCheck` 0 告警；APK 12,843,683 字节；三项在 `--offline` 下通过。
- [x] 文档同步：README / CHANGELOG / TODO / `docs/DEVICE_VERIFICATION.md` 第 23、24、25 节 / `docs/ENGINEERING.md`；版本号 0.0.4 → 0.0.5（versionCode 4 → 5）。
- 说明：批量重命名无撤销，冲突（含改名为同批其他项原名）直接拒绝；预览相邻切换为按钮而非滑动手势；RAR、头部加密 7z 创建、字节级进度、SD 卡 / U 盘与 Compose UI 插桩测试仍按原有原因留待后续。

## 已完成（0.0.4 本轮）

- [x] 分卷归档浏览与解压：`ZipArchive` 新增 `ArchiveSource` 逻辑源（锚点 `.001` + 连续分卷列表）、`MultiPartInputStream` 顺序流（ZIP / TAR / 压缩流）与 `MultiVolumeChannel` 随机访问通道（7z）；支持编号分卷 `.001` 起（`.zip.001` / `.7z.001` / `.tar.gz.001` 等）与经典 ZIP 分卷 `.z01` + `.zip`（由 `.zNN` 定位同目录 `.zip`）；`FileClassifier` 将分卷识别为压缩包并在归档入口进入解压流程；ViewModel 解压文件夹名去掉分卷序号后缀；gzip 大小取末卷尾部；新增 `ArchiveFixtures.split` / `splitZipClassic` 夹具、4 个 `ArchiveFormatsTest` 与 1 个 ViewModel 用例。已知限制：编号分卷 ZIP 的末卷小于 22 字节时 zip4j 无法读取。
- [x] 压缩与解压取消：`ZipArchive` 新增 `ArchiveCancelException` 与 `isCancelled` 回调（位于 `onProgress` 之前，尾随 lambda 语义不变），覆盖 ZIP / 7z / TAR / 单文件压缩流的拷贝分块与条目循环，以及普通 ZIP / 加密 ZIP / 7z 写入循环；取消后删除未完成文件与 `.part` 临时产物；`FilesViewModel` 新增 `cancelOperation()` 与 `ExtractCancelled` / `CompressCancelled` 事件，进度对话框对非删除操作显示「取消」；新增 2 个 `ArchiveFormatsTest` 与 2 个 ViewModel 用例。
- [x] 预览图片手势缩放：`PreviewImageBody` 支持双指缩放（1x–5x）、拖拽平移并按容器边界钳制位移，双击在原始比例与 2.5x 间切换，切换图片自动复位。
- [x] 构建与单测：`:app:testDebugUnitTest` 188 通过 / 0 失败（18 个测试类），`:app:assembleDebug` 成功，`:app:ktlintCheck` 0 告警；APK 12,803,275 字节；三项在 `--offline` 下通过。
- [x] 文档同步：README / CHANGELOG / TODO / `docs/DEVICE_VERIFICATION.md` 第 20、21、22 节 / `docs/ENGINEERING.md`；版本号 0.0.3 → 0.0.4（versionCode 3 → 4）。
- 说明：RAR（UnRAR 许可非宽松）、头部加密 7z 创建（commons-compress 不支持）、字节级进度、SD 卡 / U 盘与 Compose UI 插桩测试仍受依赖 / 设备 / 离线缓存限制未落地。

## 已完成（0.0.3 本轮）

- [x] TAR / 压缩流浏览解压：`ZipArchive` 新增 TAR / tar.gz / tar.bz2 / tar.xz 与单文件 gz / bz2 / xz 的识别（扩展名 + 魔数嗅探 + gz/bz2/xz 内嵌 TAR 探测）、列表与解压；跳过符号 / 硬链接与越界条目；gzip 大小取 ISIZE 尾部、bz2 / xz 流式统计；复用 commons-compress 1.27.1 与 xz 1.10（无新增归档依赖）；分类与 MIME 补齐 tgz / tbz2 / tbz / txz；新增 `ArchiveFixtures` TAR / 压缩流夹具与 `ArchiveFormatsTest` 5 个用例（TAR 列表解压与截断、危险链接跳过、7 种压缩 TAR 变体、单文件压缩流、损坏包拒绝）。
- [x] 加密 ZIP / 7z 创建：`compress` 支持格式（ZIP / 7z）与可选密码；ZIP 密码走 zip4j AES-256（目录条目自动 STORE 不加密）、7z 走 commons-compress 内容加密；压缩对话框新增格式胶囊与密码输入（掩码），切换格式自动改后缀（修正 `.7z` 三字符截断）、提交时纠正错误后缀；新增 3 个 `ArchiveFormatsTest` 用例（加密 ZIP 含目录往返与错误密码、空密码不加密、7z 普通 / 加密创建）与 1 个 ViewModel 用例（格式切换后缀联动 + 加密 7z 往返）。
- [x] 图片 EXIF 方向纠正：新增 `ExifOrientation` 纯逻辑映射（8 种方向 → 旋转 + 镜像）与 `PreviewTest` 1 个用例；`AndroidPreviewLoader` 引入 androidx.exifinterface 1.3.6（Apache-2.0，已缓存离线解析）读取方向并按 Matrix 旋转 / 镜像、交换宽高。
- [x] 修复：损坏 gz / bz2 / xz 解压时头部错误被吞为 failed=1，改为抛出 IOException 与列表行为一致。
- [x] 构建与单测：`:app:testDebugUnitTest` 179 通过 / 0 失败（18 个测试类），`:app:assembleDebug` 成功，`:app:ktlintCheck` 0 告警；APK 12,786,059 字节；三项在 `--offline` 下通过。
- [x] 文档同步：README / CHANGELOG / TODO / `docs/DEVICE_VERIFICATION.md` 第 17、18、19 节 / `docs/ENGINEERING.md`；版本号 0.0.2 → 0.0.3（versionCode 2 → 3）。
- 说明：RAR 未落地（junrar / UnRAR 许可非宽松，无宽松许可纯 Java 实现）；分卷压缩包、压缩取消与字节级进度留待后续。

## 已完成（0.0.2 本轮）

- [x] 存储分析：新增 `StorageAnalyzer` 聚合（类型占用、顶层文件夹桶含根目录直属文件桶、大文件排行与截断上限）与 3 个 `StorageAnalyzerTest` 单测；新增 `StorageAnalysisScreen`（总览卡、Canvas 环形图、类型列表、文件夹占比条、大文件排行、扫描 / 空态 / 截断提示）与 `AnalysisListScreen`；点击类型 / 文件夹 / 大文件定位到列表或浏览页，删除走既有二次确认并移入回收站，删除后统计自动刷新；首页新增「存储分析」入口卡片；新增 1 个 ViewModel 用例。
- [x] 归档能力升级：依赖引入 zip4j 2.11.5（Apache-2.0）、commons-compress 1.27.1（Apache-2.0）、xz 1.10（Public Domain）；`ZipArchive` 支持 ZIP64、AES / ZipCrypto 加密 ZIP 的密码流程（未输入 / 密码错误区分、失败清理残留）、7z 列表与解压（含内容加密 7z 密码与不安全条目跳过），兼容无时间戳 7z 条目；压缩仍为未加密标准 ZIP；新增 `ArchiveFormatsTest` 8 个用例（含手写 ZIP64 夹具）、`ArchiveFixtures` 与 2 个 ViewModel 密码流程用例。
- [x] 构建与单测：`:app:testDebugUnitTest` 169 通过 / 0 失败（18 个测试类），`:app:assembleDebug` 成功，`:app:ktlintCheck` 0 告警；APK 12,715,404 字节；四项在 `--offline` 下通过（新增依赖预先缓存到 `F:/gradle`）。
- [x] 文档同步：README / CHANGELOG / TODO / `docs/DEVICE_VERIFICATION.md` 第 15、16 节 / `docs/ENGINEERING.md`；版本号 0.0.1 → 0.0.2（versionCode 1 → 2）。

## 已完成（0.2.1 本轮）

- [x] 无障碍语义：多选行 `selected`、排序面板 `selectableGroup` / 单选 `selected`、排序胶囊朗读文案、存储条与操作进度条进度语义、名称错误 `liveRegion`、卡片 / 面包屑 / 多选操作 / 取消按钮角色、搜索框描述（提交 `5cef576`）。
- [x] 同名目录刷新 / 变更后重载保留列表与搜索状态、失败保留旧列表并 Snackbar 提示（提交 `7845ee2`）。
- [x] 名称对话框修改输入时清除旧校验错误（提交 `0a4e41c`）。
- [x] 多选栏单选操作（重命名 / 详情）展开收起动画（提交 `006c732`）。
- [x] 浅色 `muted` / `danger` / `accentText` 与深色 `snackbarAction` 对比度修复（提交 `98f9b79`）。
- [x] 版本号 0.2.1（提交 `989b4c6`）。
- [x] 构建与单测：`:app:testDebugUnitTest` 68 通过 / 0 失败，`:app:assembleDebug` 成功。
- [x] 主模拟器 `CnbPocket_API36` 0.2.1 实测（深浅色见 README「验证结果」）：浅色首页、搜索空闲、分类页「合计大小」、详情对话框、多选单选 / 多选两态底栏、重命名对话框；深色首页（刷新后索引与分类统计）、搜索加载 / 空结果 / 结果态、排序面板与降序重排。

## 已完成（0.0.1 续作）

- [x] 第三方应用打开（FileProvider 只读 `content://` URI + MIME 映射）与点击 APK 触发系统安装（未授权时跳转「安装未知应用」设置页），详情对话框增加「打开 / 安装 / 查看压缩包」入口；`androidx.core` 1.18.0 适配 compileSdk 36；单测 71 通过、assembleDebug 成功。
- [x] 主题与字号设置：首页顶栏外观入口，主题（跟随系统 / 浅色 / 深色）与字号（小 / 标准 / 大 / 特大）本地持久化，`FilesTheme` 叠加字号缩放；新增 `AppearanceSettingsTest` 4 个单测，单测 75 通过、assembleDebug 成功。
- [x] 最近打开：打开成功文件自动记录并持久化，首页展示最近 5 条（最多存 8 条）可再次打开 / 清除，自动剔除失效路径；新增 `RecentFilesTest` 4 个单测，单测 79 通过、assembleDebug 成功。
- [x] 压缩包查看 / 解压：点击 ZIP 弹出条目列表，校验并跳过 Zip Slip / 绝对路径等不安全条目，可一键解压到当前目录并自动生成不重名文件夹；新增 `ZipArchiveTest` 4 个单测，单测 83 通过、assembleDebug 成功。
- [x] 回收站 / 撤销删除：删除移入应用私有回收站（保留 7 天、最多 200 条，启动清理过期项），Snackbar 提供「撤销」按批次恢复（重名自动改名）；新增 `TrashManagerTest` 6 个单测，单测 89 通过、assembleDebug 成功。
- [x] 回收站页面：首页已删除项入口卡片、回收站页（原路径 / 删除时间）、单项恢复 / 恢复全部 / 二次确认清空；补充 1 个单测，单测 90 通过、assembleDebug 成功。
- [x] ViewModel 状态机单测：抽出 `AppDependencies` 接口，引入 `kotlinx-coroutines-test` 1.11.0，新增 `FilesViewModelTest` 24 个用例，单测 126 通过、assembleDebug 成功（提交 `5e16be3` / `efb885d` / `0c5f523` / `79617d2` / `e7a6f52` / `08d901a` / `046d157`）。
- [x] 修复详情对话框点「查看压缩包 / 打开」后弹窗被立即关闭（提交 `c8c69d6`，单测 101 通过）。
- [x] 修复启动连续刷新授权时重复重启全盘扫描（提交 `2ecdf41`，单测 102 通过）。
- [x] 修复回收站批次目录探测异常中断整批删除（提交 `ec0ab59`，单测 103 通过，APK 11,371,813 字节）。
- [x] 修复剪切粘贴取消后剪贴板被误清空（提交 `0c5f523`）；补 11 个纯逻辑层边界单测（提交 `99a385b`），单测 115 通过，APK 11,373,642 字节。
- [x] 修复回收站恢复 / 清空重复触发与并发的互斥保护，单测 116 通过，APK 11,373,687 字节。
- [x] 补充重命名 / 分类页 / 详情 3 个 ViewModel 单测（提交 `79617d2`），单测 119 通过，APK 11,373,687 字节。
- [x] 修复取消复制粘贴后剪贴板保留已复制项导致重试重复复制（提交 `e7a6f52`），单测 120 通过，APK 11,373,840 字节。
- [x] 修复操作进行中确认删除被静默丢弃（确认框保持打开，提交 `08d901a`），单测 121 通过，APK 11,373,898 字节。
- [x] 补充打开结果 / 最近文件 / 浏览搜索排序 / 部分删除 / 空回收站 / 解压 5 个 ViewModel 单测（提交 `046d157`），单测 126 通过，APK 11,373,898 字节。
- [x] 内置文本 / 图片预览（提交 `33936aa`）：新增 `PreviewSupport` / `TextPreviewCodec` / `AndroidPreviewLoader` 与全屏预览弹窗，支持常见文本（UTF-8 / UTF-16 / GB18030，256 KB 截断、二进制拒绝）与图片（JPG / PNG / GIF / WebP / BMP，降采样至最长边 2048 px），支持「其他应用打开」与最近打开记录；新增 `PreviewTest` 8 个与 3 个 ViewModel 单测，单测 137 通过。
- [x] 重命名撤销（提交 `8eedc38`）：重命名成功 Snackbar 提供「撤销」，按原路径 / 新路径移回恢复原名与原位置（文件与文件夹）；冲突 / 缺失提示失败原因并与其它操作互斥；补充 3 个 ViewModel 单测，单测 140 通过，APK 14,021,287 字节。
- [x] 回收站内重命名并接入撤销（提交 `cb6a0ab`）：回收站条目新增「重命名」，校验名称与清单内重名冲突，仅更新清单原路径、不动回收站实体；撤销可把回收站条目恢复为原名称与原位置，条目缺失或与清单内条目重名时提示失败；补充 2 个 `TrashManagerTest` 与 3 个 ViewModel 单测，单测 145 通过，APK 14,021,287 字节。
- [x] 内置 ZIP 压缩与解压增强（提交 `5f13063`）：多选栏「压缩」支持自定义名称与目标目录、重名自动去重、递归打包与空目录、跳过自身 / `.part` 临时文件、先写临时文件再原子重命名；解压可选择目标目录；压缩 / 解压均显示逐项进度并按错误类型提示；补充 4 个 `ZipArchiveTest` 与 6 个 ViewModel 单测，单测 155 通过，APK 14,021,287 字节。

## 未在 0.2.1 最终构建上验证（待统一验收补测）

> 已整理为逐条验收步骤：见 [`docs/DEVICE_VERIFICATION.md`](docs/DEVICE_VERIFICATION.md)（含第三方打开 / APK 安装、ZIP、回收站、动效、TalkBack 等）。

模拟器为多会话共用，本轮实测期间多次被其它会话切走焦点，以下项未完成设备验证（代码已自查 / 有单测兜底）：

- [ ] 名称对话框校验错误展示与「输入时清除错误」的实际效果（本轮触发时焦点被切走）。
- [ ] 新建文件夹对话框、删除确认对话框、操作进度对话框（含取消）。
- [ ] 空目录空状态页。
- [ ] 权限引导页（0.2.1 的 `accentText` 改动）。
- [ ] 剪贴板条与 Snackbar（含深色浅底 Snackbar 操作文字新颜色 `snackbarAction`）。
- [ ] 深色模式下的详情 / 重命名 / 删除 / 新建对话框。
- [ ] 新建 / 重命名 / 删除 / 剪切 / 移动完整流程与触感反馈（`HapticFeedback`）。
- [ ] 大文件复制进度与取消清理。
- [ ] 动效实际观感：排序重排过渡、页面转场、错落入场、多选栏展开收起、底部条进出（仅核了起止静态状态）。
- [ ] 同目录刷新保留列表 / 刷新失败 Snackbar 路径。
- [ ] TalkBack 实际朗读效果（仅补语义，未用读屏实测）。

## 本轮（存储分析 / 归档能力升级）需真机验证

> 逐条步骤见 [`docs/DEVICE_VERIFICATION.md`](docs/DEVICE_VERIFICATION.md) 第 15、16 节。

- [ ] 存储分析：首页入口进入统计页展示总占用 / 类型环形图与列表 / 文件夹占比条 / 大文件排行；扫描中、空目录、截断提示正常。
- [ ] 存储分析定位与删除：点击类型列表项与大文件进入对应列表；「定位」跳到所在目录；文件夹桶（含根目录直属文件桶）进入对应目录；列表内删除需二次确认，取消不删除，确认后移入回收站且统计自动刷新。
- [ ] 存储分析深浅色与横竖屏：Canvas 环形图与占比条配色、长文件名截断、列表滚动正常。
- [ ] 加密 ZIP（AES 与 ZipCrypto）：点击后提示输入密码；留空提示需要密码；错误密码提示密码错误且不残留解压目录；正确密码可查看条目并解压，内容完整。
- [ ] 7z 归档与加密 7z：普通 7z 可查看条目并解压（含目录与嵌套路径）；内容加密 7z 未输入密码提示需要密码、错误密码提示密码错误、正确密码可解压；缺时间戳条目列表不崩溃（显示默认时间）。
- [ ] ZIP64 归档与异常路径：含 ZIP64 结构的较大 ZIP 可浏览与解压；损坏压缩包 / 非 ZIP 改名文件提示失败原因不崩溃；含 `../` 或绝对路径条目标记并跳过。
- [ ] 深色模式与横竖屏下密码输入弹窗、错误提示与解压进度状态正常。

## 本轮（回收站重命名 / ZIP 压缩解压）需真机验证

> 逐条步骤见 [`docs/DEVICE_VERIFICATION.md`](docs/DEVICE_VERIFICATION.md) 第 10、11 节。

- [ ] 回收站页重命名：单项重命名后列表与清单原路径更新（重启后仍保留）；同名 / 非法名称校验；撤销恢复原名；条目已被恢复或清除后点撤销提示失败且不崩溃。
- [ ] ZIP 压缩：多选栏「压缩」自定义名称与目标目录，目标目录选择器逐级进入 / 返回上级 / 返回键回到压缩弹窗；重名自动去重、非法名称提示、压缩产物列表刷新且原件保留。
- [ ] ZIP 压缩进度与失败：进度对话框逐项推进；压缩到源文件夹内不包含自身与 `.part`；目标已存在 / 源缺失 / 不可写时提示失败且无临时文件残留。
- [ ] ZIP 解压目标目录：默认当前目录唯一文件夹；选择目标目录后解压到指定目录；进度推进；危险条目跳过；失败清理残留并提示。
- [ ] 深色模式与横竖屏下压缩 / 解压 / 目录选择器对话框配色与状态正常。

## 本轮（内置预览 / 重命名撤销）需真机验证

> 逐条步骤见 [`docs/DEVICE_VERIFICATION.md`](docs/DEVICE_VERIFICATION.md) 第 13、14 节。

- [ ] 文本预览：UTF-8 / UTF-16 / GBK 编码显示、超过 256 KB 截断提示、二进制内容拒绝、长按选择复制。
- [ ] 图片预览：JPG / PNG / GIF / WebP / BMP、超过 2048 px 降采样、GIF 首帧、损坏图片解码失败提示、超大文件拒绝。
- [ ] 深色模式、横竖屏旋转、返回键关闭预览，以及「其他应用打开」与无可用应用提示；成功预览写入最近打开。
- [ ] 重命名撤销：浏览 / 分类 / 搜索页文件与文件夹撤销后恢复原名与原位置并刷新列表。
- [ ] 重命名撤销失败路径：原位置被同名占用的提示、改名后条目被移走或删除的提示，且不破坏现有文件。
- [ ] 提示条消失后无法撤销、操作进行中点击撤销、界面重建后的行为。

## 本轮（TAR / 压缩流 / 加密创建 / EXIF）需真机验证

> 逐条步骤见 [`docs/DEVICE_VERIFICATION.md`](docs/DEVICE_VERIFICATION.md) 第 17、18、19 节。

- [ ] TAR / tar.gz / tar.bz2 / tar.xz 浏览与解压：条目列表、目录结构还原、符号链接与越界条目跳过、损坏包提示。
- [ ] 单文件 gz / bz2 / xz：条目名去后缀、大小显示（bz2 / xz 大文件列表耗时）、解压内容完整。
- [ ] 加密 ZIP / 7z 创建：格式切换后缀联动、密码掩码输入、AES-256 ZIP 与内容加密 7z 的密码往返、留空不加密、失败无残留。
- [ ] EXIF 方向预览：方向 3 / 6 / 8 竖拍照片正确显示，镜像方向（如可准备）、无 EXIF 不受影响、超大图不 OOM。
- [ ] 深色模式与横竖屏下新增格式标注、格式胶囊、密码输入框布局正常。

## 本轮（分卷归档 / 取消操作 / 预览缩放）需真机验证

> 逐条步骤见 [`docs/DEVICE_VERIFICATION.md`](docs/DEVICE_VERIFICATION.md) 第 20、21、22 节。

- [ ] 编号分卷 ZIP / 7z / tar.gz 与单文件 gz：把全部 `.001`、`.002`… 放在同目录，点击 `.001` 可浏览条目并解压；缺卷或损坏卷给出失败提示且无残留。
- [ ] 经典 ZIP 分卷（`.z01` + `.zip`）：点击 `.z01` 或 `.zip` 均可浏览并解压，内容完整。
- [ ] 压缩 / 解压取消：进度对话框点「取消」后停止、清理未完成文件与 `.part`，分别提示「已取消压缩 / 已取消解压」；删除操作仍不显示取消按钮。
- [ ] 图片预览手势：双指缩放 1x–5x、放大后拖拽不越界、双击放大 / 复位、切换图片复位、横竖屏旋转后不越界；不干扰返回键关闭预览。

## 本轮（单条目解压 / 预览旋转切换 / 批量重命名）需真机验证

> 逐条步骤见 [`docs/DEVICE_VERIFICATION.md`](docs/DEVICE_VERIFICATION.md) 第 23、24、25 节。

- [ ] 压缩包单条目解压：在 ZIP / 7z / TAR / .gz 条目列表点单项「解压」→ 只解压该条目到目标目录（默认压缩包所在目录，重名生成唯一名称，弹窗保持打开并提示保存位置）；目录条目无不安全名称不显示按钮；加密包密码错误 / 未输入提示正确；取消后无残留文件。
- [ ] 图片预览旋转与相邻切换：点「旋转」按 90° 循环且缩放 / 位移复位；同目录多张图片显示 `n / m` 与「上一张 / 下一张」，首尾循环，加载中按钮禁用；文本预览不显示切换条；横竖屏与返回键正常。
- [ ] 批量重命名：多选 ≥2 项点「重命名」→ 弹出模板对话框（默认 `{name}_{n}`），预览说明与错误提示正确；确认后全部重命名且扩展名保留、列表刷新；空模板 / 无占位符 / 非法字符 / 超长 / 目标已存在 / 批内重名均有对应错误提示且不修改文件；部分失败提示成功与失败数量；单项选择仍走普通重命名。

## 已知限制

- 访问方式为 `MANAGE_EXTERNAL_STORAGE` 直接访问共享存储（非 SAF），上架需说明用途。
- 单测覆盖 `domain/`、`data/LocalFileSystem` 与 `FilesViewModel` 状态机（200 个，19 个测试类），无 Compose UI 自动化测试。
- 全盘索引为内存扫描：最多 30,000 个文件、搜索最多返回 200 条，超出截断提示；跳过隐藏目录与根目录 `Android`。
- 分类为扩展名启发式；下载分类包含 `Download` / `Downloads` 内所有文件（可能与安装包等重复计数）。
- 回收站仅保留 7 天 / 200 条（应用私有目录），卸载或清除数据即丢失；重命名撤销仅在 Snackbar 展示期间可用（浏览页原位置被占用或源条目丢失时失败；回收站内仅校验清单内重名，恢复时按新名称自动改名）；无跨存储（SD 卡 / U 盘）。
- 压缩包：支持 ZIP / ZIP64 与加密 ZIP（AES / ZipCrypto）、7z（含内容加密）、TAR / tar.gz / tar.bz2 / tar.xz 与单文件 gz / bz2 / xz 浏览解压；支持编号分卷（`.001` 起连续分卷）与经典 ZIP 分卷（`.z01` + `.zip`），编号分卷 ZIP 末卷小于 22 字节时无法读取；可创建 ZIP（可选 AES-256 密码）与 7z（可选内容加密密码）；不支持 RAR（无宽松许可纯 Java 实现）与头部加密 7z 创建（未用真实头部加密 7z 样本单测覆盖）；bz2 / xz 单文件包列表需完整解压统计大小；压缩 / 解压进度按条目数推进，取消在分块边界生效，无字节级进度。
- 存储分析基于全盘内存索引（最多 30,000 文件），统计不含文件夹本身大小，文件数为常规文件数，超出索引上限时统计不完整。

## 后续版本候选

- [ ] SD 卡 / U 盘跨存储操作（需真机实测与多存储卷权限，暂无法纯代码完成）
- [ ] Compose UI 测试（离线缓存缺少 Robolectric 的 `android-all` 运行时，已缓存的 `ui-test` 1.13.0 与项目 Compose 1.7.8 不匹配，暂无法离线跑通）
- [ ] 第三方应用打开 / APK 安装的真机实测（打开器结果分支已有 ViewModel 单测兜底）
- 压缩 / 解压字节级进度、RAR 支持（无宽松许可纯 Java 实现）、头部加密 7z 创建
- [ ] 图片预览左右滑动手势切换相邻图片（当前为「上一张 / 下一张」按钮）
