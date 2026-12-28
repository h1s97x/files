# ZenKit Files 技术决策

状态：2026-12-28 定稿（MVP）
关联：[README](../README.md)、[执行计划](EXECUTION_PLAN.md)

## 1. 访问方式：共享存储直接访问 vs SAF

### 决策

采用**共享存储直接访问**（`java.io.File` + `MANAGE_EXTERNAL_STORAGE`，API 26–29 用传统运行时读写权限），不使用 SAF（`ACTION_OPEN_DOCUMENT_TREE` / `DocumentFile`）。

### 备选方案对比

| 方案 | 优点 | 缺点 | 结论 |
|---|---|---|---|
| A. SAF 目录授权（`ACTION_OPEN_DOCUMENT_TREE`） | 无需敏感权限；符合 Google Play 政策；可跨云盘 / U 盘 | 用户必须手动选中「内部存储」根目录并信任；`DocumentFile` 逐级查询慢，无法高效递归统计与全盘搜索；不支持直接展示真实路径与 `lastModified` 的完整能力；重命名 / 移动 / 删除在部分厂商 ROM 上行为不一致；与 ColorOS 系统文件管理体验差距大 | 不采用 |
| B. 共享存储 + `MANAGE_EXTERNAL_STORAGE` | 与 ColorOS 系统文件管理体验一致：进入即用、真实路径、清晰面包屑、快速递归统计与全盘搜索、可靠复制 / 移动 / 删除 | 需要用户在系统设置中开启「所有文件访问权限」；Google Play 上架需提交声明；API 26–29 仍需传统运行时权限 | **采用** |
| C. MediaStore + SAF 混合 | 图片 / 视频 / 音频 / 下载类可直接读，无需敏感权限 | 文档与安装包覆盖不全（非媒体文件受限）；分类与目录浏览的数据来源割裂，路径模型不统一 | 不采用 |

### 理由

- 本应用定位是对标 OPPO ColorOS 17 系统「文件管理」的国产化替代，核心体验是「打开即是内部存储」，按真实目录结构浏览、操作，并支持全盘按名称搜索与分类统计。
- 纯本地、不联网、不上架 Google Play 为主场景（CNB 私有仓、国内渠道 / 侧载），方案 A 的合规优势不足以抵消体验与实现复杂度上的巨大差距。
- `domain` 层通过 `FileSystem` 接口与 Android 解耦，若未来需要接入 SAF 或跨存储，只需新增实现类，不必改动 `FileManager` / `StorageScanner` / UI 状态模型。

### 权限清单与用途

| 权限 | 适用版本 | 用途 |
|---|---|---|
| `MANAGE_EXTERNAL_STORAGE` | API 30+ | 浏览、搜索、统计、复制 / 移动 / 删除内部存储全部文件 |
| `READ_EXTERNAL_STORAGE`（`maxSdkVersion=32`） | API 26–29 | 读取存储（API 30–32 由所有文件访问权限覆盖，保留声明用于兼容旧系统） |
| `WRITE_EXTERNAL_STORAGE`（`maxSdkVersion=29`） | API 26–29 | 写入 / 修改 / 删除存储 |

**明确不申请**：`INTERNET`（应用无网络代码）、位置、相机、通讯录、通知等无关权限。`allowBackup="false"`。

### 已知风险

- 上架 Google Play 需要为 `MANAGE_EXTERNAL_STORAGE` 提交用途说明与演示视频；若不通过，可退化为方案 A（`FileSystem` 接口已隔离）。
- 部分厂商 ROM 的「所有文件访问权限」设置页入口名称略有不同，因此说明页同时提供「打开应用详情页」兜底。

## 2. 文件操作的异常处理与数据安全

- **复制**：128KB 块流式读写，逐块回报 `CopyProgress` 并检查取消；取消或失败时删除半成品目标文件 / 目录（`ErrorKind.CANCELLED`），不覆盖已存在的源文件；复制完成保留源文件 `lastModified`。
- **移动**：先尝试 `File.renameTo`（同分区原子完成）；失败时降级为「复制到目标 + 删除源」，任一步失败保留源文件不丢数据。
- **粘贴规划**（`PastePlanner`）：先校验后执行 —— 跳过将文件夹粘贴到自身或子目录、剪切到原目录；重名时按 `名称 (1).扩展名` 递增改名；同一批次内重复目标名也会再改名，避免互相覆盖。
- **部分失败**：批量粘贴 / 删除逐项执行，单项失败记录 `OpFailure(path, ErrorKind)` 并继续其余项；结束后 UI 汇总「成功 N 项，失败 M 项（首个错误原因）」且剪贴板保留以便重试。
- **删除**：必须先经过二次确认对话框；删除文件夹为递归删除（`java.io.File.deleteRecursively` 语义），不可恢复，不做系统回收站。
- **安全边界**：`FilesViewModel` 的所有入口路径均来自当前浏览目录或用户选择条目；`LocalFileSystem.rename` / `createDirectory` 通过 `PathUtils.validateName` 拒绝空名、`.`、`..`、含 `/` 或 `\0` 的名称，防止目录穿越。

## 3. 状态管理与路由

- 单 Activity + 单一 `FilesViewModel`，持有 `StateFlow<FilesUiState>`；不引入 `navigation-compose`，路由为 sealed `Route`（Home / Browser(dir) / Category / Search），返回栈为 `List<Route>`。
- 弹窗与浮层统一建模为 `Overlay`（NewFolder / Rename / DeleteConfirm / Details），由 `FilesApp` 渲染，便于返回键分级处理：操作进行中不响应返回 → 关闭浮层 → 退出多选 → 页面返回栈。
- 操作结果通过 `events: SharedFlow<UiEvent>` 转为 Snackbar，ViewModel 不持有 Android `Context` 文案；中文文案映射集中在 `FilesApp.kt` 的 `UiEvent.message`。

## 4. 全盘扫描策略

- 分类与搜索以前台协程在 `Dispatchers.IO` 上遍历，`isCancelled` 回调在遍历每层目录与每个结果时检查；离开搜索页或重新触发时取消上一个 Job，结果不再回写旧查询。
- 上限：索引 30,000 个文件，搜索结果 200 条；超出时 UI 明确提示截断，避免低端机 OOM 与长时间扫描。
- 跳过：隐藏目录 / 文件（`.` 开头）、内部存储根目录下的 `Android` 目录、不可读目录；`Android2` 之类的同级目录不受影响。

## 5. 未在本次解决 / 待实测项

- 模拟器 / 真机界面与授权流程实测（本机模拟器被其他会话占用）。
- 真实大文件（>2GB，FAT32 / exFAT 限制）与取消清理行为的设备验证。
- 跨存储（SD 卡）操作与 SAF 后备实现。
- 本地 `git` 提交后等待用户确认再 push 至 CNB。
