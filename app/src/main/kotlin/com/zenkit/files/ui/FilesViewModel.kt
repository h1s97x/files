package com.zenkit.files.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.files.data.AppContainer
import com.zenkit.files.data.AppDependencies
import com.zenkit.files.data.OpenResult
import com.zenkit.files.data.PreviewContent
import com.zenkit.files.data.PreviewLoadResult
import com.zenkit.files.domain.AnalysisListTarget
import com.zenkit.files.domain.AppearanceSettings
import com.zenkit.files.domain.ArchiveCancelException
import com.zenkit.files.domain.ArchiveListing
import com.zenkit.files.domain.ArchivePasswordException
import com.zenkit.files.domain.BatchRenameError
import com.zenkit.files.domain.BatchRenamePlanner
import com.zenkit.files.domain.CategoryAnalyzer
import com.zenkit.files.domain.CategorySummary
import com.zenkit.files.domain.ClipboardMode
import com.zenkit.files.domain.ClipboardState
import com.zenkit.files.domain.CompressFormat
import com.zenkit.files.domain.CompressSummary
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.ExtractSummary
import com.zenkit.files.domain.FileClassifier
import com.zenkit.files.domain.FileEntry
import com.zenkit.files.domain.FileKind
import com.zenkit.files.domain.FileOpException
import com.zenkit.files.domain.FileSearch
import com.zenkit.files.domain.FileSorter
import com.zenkit.files.domain.FontScaleOption
import com.zenkit.files.domain.HomeCategory
import com.zenkit.files.domain.NameError
import com.zenkit.files.domain.PathCrumb
import com.zenkit.files.domain.PathUtils
import com.zenkit.files.domain.PreviewError
import com.zenkit.files.domain.PreviewKind
import com.zenkit.files.domain.PreviewSupport
import com.zenkit.files.domain.RecentFile
import com.zenkit.files.domain.RecentFiles
import com.zenkit.files.domain.SizeInfo
import com.zenkit.files.domain.SortSpec
import com.zenkit.files.domain.StorageAnalysis
import com.zenkit.files.domain.StorageAnalyzer
import com.zenkit.files.domain.StorageIndex
import com.zenkit.files.domain.StorageScanner
import com.zenkit.files.domain.StorageStats
import com.zenkit.files.domain.ThemeMode
import com.zenkit.files.domain.TrashItem
import com.zenkit.files.domain.ZipArchive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import kotlin.coroutines.coroutineContext

sealed interface Route {
    data object Home : Route
    data class Browser(val dir: String) : Route
    data class Category(val category: HomeCategory) : Route
    data object Analysis : Route
    data class AnalysisList(val target: AnalysisListTarget) : Route
    data object Search : Route
    data object Trash : Route
}

enum class OpKind { PASTE, DELETE, COMPRESS, EXTRACT }

sealed interface NameIssue {
    data class Invalid(val error: NameError) : NameIssue
    data class Failed(val kind: ErrorKind) : NameIssue
}

sealed interface Overlay {
    data class NewFolder(val issue: NameIssue? = null) : Overlay
    data class Rename(val entry: FileEntry, val issue: NameIssue? = null) : Overlay
    data class BatchRename(
        val entries: List<FileEntry>,
        val template: String = BatchRenamePlanner.DEFAULT_TEMPLATE,
        val error: BatchRenameError? = null,
    ) : Overlay
    data class DeleteConfirm(val entries: List<FileEntry>) : Overlay
    data class Details(
        val entry: FileEntry,
        val size: SizeInfo? = null,
        val loading: Boolean = false,
        val error: ErrorKind? = null,
    ) : Overlay

    data object Appearance : Overlay

    data class Archive(
        val entry: FileEntry,
        val listing: ArchiveListing? = null,
        val loading: Boolean = true,
        val error: ErrorKind? = null,
        val extracting: Boolean = false,
        val destDir: String? = null,
        val password: String? = null,
        val passwordRequired: Boolean = false,
        val passwordWrong: Boolean = false,
    ) : Overlay

    data class Compress(
        val entries: List<FileEntry>,
        val archiveName: String,
        val targetDir: String,
        val format: CompressFormat = CompressFormat.ZIP,
        val password: String = "",
        val issue: NameIssue? = null,
    ) : Overlay

    data class DirectoryPicker(
        val currentDir: String,
        val dirs: List<FileEntry> = emptyList(),
        val loading: Boolean = false,
        val error: ErrorKind? = null,
        val canGoUp: Boolean = false,
    ) : Overlay

    data class TrashRename(val item: TrashItem, val issue: NameIssue? = null) : Overlay

    data class ClearTrashConfirm(val count: Int) : Overlay

    data class Preview(
        val entry: FileEntry,
        val kind: PreviewKind,
        val content: PreviewContent? = null,
        val loading: Boolean = true,
        val error: PreviewError? = null,
        val siblings: List<FileEntry> = emptyList(),
        val index: Int = 0,
    ) : Overlay
}

/**
 * 重命名撤销所需路径：普通重命名撤销时把条目从新路径移回原路径；
 * 回收站内重命名（[trashBatchId] / [trashItemId] 非空）撤销时把清单中的原路径改回旧名称。
 */
data class RenameUndo(
    val originalPath: String,
    val renamedPath: String,
    val trashBatchId: String? = null,
    val trashItemId: String? = null,
)

sealed interface UiEvent {
    data class Created(val name: String) : UiEvent
    data class Renamed(val name: String, val undo: RenameUndo? = null) : UiEvent
    data class RenameUndone(val name: String) : UiEvent
    data class BatchRenamed(val count: Int) : UiEvent
    data class BatchRenamePartial(val succeeded: Int, val failed: ErrorKind) : UiEvent
    data class BatchRenameFailed(val kind: ErrorKind) : UiEvent
    data class RenameUndoFailed(val kind: ErrorKind) : UiEvent
    data class Deleted(val count: Int, val batchId: String? = null) : UiEvent
    data class DeletePartial(
        val succeeded: Int,
        val failed: Int,
        val firstError: ErrorKind,
        val batchId: String? = null,
    ) : UiEvent
    data class RestoreFinished(val restored: Int, val failed: Int, val firstError: ErrorKind?) : UiEvent
    data class PasteFinished(
        val mode: ClipboardMode,
        val succeeded: Int,
        val skipped: Int,
        val failed: Int,
        val firstError: ErrorKind?,
        val cancelled: Boolean,
    ) : UiEvent
    data class ClipboardSet(val mode: ClipboardMode, val count: Int) : UiEvent
    data object ClipboardCleared : UiEvent
    data class LoadFailed(val kind: ErrorKind) : UiEvent
    data class OpenFailed(val kind: ErrorKind) : UiEvent
    data object NoHandler : UiEvent
    data object InstallPermissionRequired : UiEvent
    data class Extracted(val folderName: String, val summary: ExtractSummary, val folderPath: String = "") : UiEvent
    data class ExtractedEntry(val name: String, val dir: String) : UiEvent
    data class ExtractFailed(val kind: ErrorKind) : UiEvent
    data object ExtractCancelled : UiEvent
    data class Compressed(val archivePath: String, val summary: CompressSummary) : UiEvent
    data class CompressFailed(val kind: ErrorKind) : UiEvent
    data object CompressCancelled : UiEvent
    data class TrashCleared(val count: Int) : UiEvent
}

data class HomeUiState(
    val stats: StorageStats? = null,
    val statsError: ErrorKind? = null,
    val summary: Map<HomeCategory, CategorySummary> = emptyMap(),
    val scanning: Boolean = false,
    val indexReady: Boolean = false,
    val truncated: Boolean = false,
    val fileCount: Int = 0,
)

data class BrowserUiState(
    val dir: String = "",
    val crumbs: List<PathCrumb> = emptyList(),
    val entries: List<FileEntry> = emptyList(),
    val totalCount: Int = 0,
    val loading: Boolean = false,
    val error: ErrorKind? = null,
    val query: String = "",
    val searchMode: Boolean = false,
)

data class CategoryUiState(
    val category: HomeCategory? = null,
    val entries: List<FileEntry> = emptyList(),
    val loading: Boolean = false,
    val indexReady: Boolean = false,
    val truncated: Boolean = false,
    val scanning: Boolean = false,
)

data class AnalysisUiState(
    val analysis: StorageAnalysis? = null,
    val target: AnalysisListTarget? = null,
    val listEntries: List<FileEntry> = emptyList(),
    val loading: Boolean = false,
    val indexReady: Boolean = false,
    val truncated: Boolean = false,
    val scanning: Boolean = false,
)

data class SearchUiState(
    val query: String = "",
    val results: List<FileEntry> = emptyList(),
    val searching: Boolean = false,
    val truncated: Boolean = false,
    val ran: Boolean = false,
    val error: ErrorKind? = null,
)

data class OperationUiState(
    val kind: OpKind,
    val pasteMode: ClipboardMode? = null,
    val itemIndex: Int = 0,
    val itemCount: Int = 1,
    val itemName: String = "",
    val fraction: Float = 0f,
    val bytesCopied: Long = 0L,
    val totalBytes: Long = 0L,
    val filesCopied: Int = 0,
    val filesTotal: Int = 0,
)

data class TrashUiState(
    val items: List<TrashItem> = emptyList(),
    val loading: Boolean = false,
    val error: ErrorKind? = null,
)

data class FilesUiState(
    val storageRoot: String = "",
    val hasAccess: Boolean = false,
    val route: Route = Route.Home,
    val backStack: List<Route> = listOf(Route.Home),
    val home: HomeUiState = HomeUiState(),
    val browser: BrowserUiState = BrowserUiState(),
    val category: CategoryUiState = CategoryUiState(),
    val analysis: AnalysisUiState = AnalysisUiState(),
    val search: SearchUiState = SearchUiState(),
    val trash: TrashUiState = TrashUiState(),
    val trashCount: Int = 0,
    val sort: SortSpec = SortSpec(),
    val clipboard: ClipboardState? = null,
    val selecting: Boolean = false,
    val selected: Set<String> = emptySet(),
    val overlay: Overlay? = null,
    val operation: OperationUiState? = null,
    val recent: List<RecentFile> = emptyList(),
) {
    val canGoBack: Boolean get() = backStack.size > 1
}

private val NUMBERED_PART_NAME_RE = Regex("^.+\\.\\d{3,}$")

class FilesViewModel(private val container: AppDependencies) : ViewModel() {

    private val _state = MutableStateFlow(
        FilesUiState(
            storageRoot = container.storageRoot,
            recent = RecentFiles.pruneExisting(container.recentFilesStore.load()) { File(it).exists() },
        ),
    )
    val state: StateFlow<FilesUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _appearance = MutableStateFlow(container.appearanceStore.load())
    val appearance: StateFlow<AppearanceSettings> = _appearance.asStateFlow()

    private var indexCache: StorageIndex? = null
    private var indexValid = false
    private var indexStale = false

    private var scanJob: Job? = null
    private var statsJob: Job? = null
    private var browserJob: Job? = null
    private var searchJob: Job? = null
    private var operationJob: Job? = null
    private var detailsJob: Job? = null
    private var archiveJob: Job? = null
    private var previewJob: Job? = null
    private var trashJob: Job? = null
    private var pickerJob: Job? = null
    private var pickerBack: Overlay? = null

    @Volatile
    private var cancelOperation = false

    init {
        // 启动时清理超过保留期的回收站条目，并同步回收站数量
        viewModelScope.launch {
            runCatching { container.trashManager.purgeExpired() }
            refreshTrashCount()
        }
    }

    // ---------- 权限与首页 ----------

    fun onResume() {
        refreshAccess()
    }

    fun refreshAccess() {
        val granted = container.hasAccess()
        val wasGranted = _state.value.hasAccess
        _state.update { it.copy(hasAccess = granted) }
        if (granted) {
            refreshStats()
            if (!wasGranted) {
                // 刚获得授权：重新扫描
                indexValid = false
                indexStale = true
            }
            ensureIndex()
        }
    }

    fun refreshStats() {
        if (!container.hasAccess()) return
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            try {
                val stats = container.fileSystem.storageStats(container.storageRoot)
                _state.update { it.copy(home = it.home.copy(stats = stats, statsError = null)) }
            } catch (e: FileOpException) {
                _state.update { it.copy(home = it.home.copy(statsError = e.kind)) }
            } catch (_: Exception) {
                _state.update { it.copy(home = it.home.copy(statsError = ErrorKind.IO_ERROR)) }
            }
        }
    }

    fun refreshHome() {
        pruneRecent()
        refreshStats()
        refreshTrashCount()
        ensureIndex(force = true)
    }

    private fun ensureIndex(force: Boolean = false) {
        if (!container.hasAccess()) return
        if (!force && scanJob?.isActive == true && !indexStale) {
            // 已有扫描在进行中（如启动时 onCreate 与 onResume 连续触发 refreshAccess），不重复启动
            return
        }
        if (!force && indexValid && !indexStale) {
            applyIndexToUi()
            return
        }
        scanJob?.cancel()
        _state.update { s ->
            s.copy(
                home = s.home.copy(scanning = true),
                category = if (s.route is Route.Category) {
                    s.category.copy(scanning = true, loading = s.category.entries.isEmpty())
                } else {
                    s.category
                },
                analysis = when (s.route) {
                    Route.Analysis -> s.analysis.copy(scanning = true, loading = s.analysis.analysis == null)
                    is Route.AnalysisList -> s.analysis.copy(scanning = true, loading = s.analysis.listEntries.isEmpty())
                    else -> s.analysis
                },
            )
        }
        scanJob = viewModelScope.launch {
            val result = container.scanner.index(
                root = container.storageRoot,
                maxFiles = StorageScanner.DEFAULT_MAX_FILES,
                isCancelled = { !isActive },
            )
            if (!isActive) return@launch
            indexCache = result
            indexValid = true
            indexStale = false
            applyIndexToUi()
        }
    }

    private fun applyIndexToUi() {
        val cache = indexCache ?: return
        val root = container.storageRoot
        val summary = CategoryAnalyzer.summarize(root, cache.files)
        _state.update { s ->
            val category = s.category
            val newCategory = if (s.route is Route.Category && category.category != null) {
                category.copy(
                    entries = CategoryAnalyzer.filter(root, cache.files, category.category),
                    loading = false,
                    indexReady = true,
                    truncated = cache.truncated,
                    scanning = false,
                )
            } else {
                category.copy(scanning = false)
            }
            val route = s.route
            val analysis = if (route == Route.Analysis || route is Route.AnalysisList) {
                val computed = StorageAnalyzer.analyze(root, cache.files)
                when (route) {
                    Route.Analysis -> s.analysis.copy(
                        analysis = computed,
                        target = null,
                        listEntries = emptyList(),
                        loading = false,
                        indexReady = true,
                        truncated = cache.truncated,
                        scanning = false,
                    )
                    is Route.AnalysisList -> s.analysis.copy(
                        analysis = computed,
                        target = route.target,
                        listEntries = StorageAnalyzer.entriesFor(root, cache.files, route.target),
                        loading = false,
                        indexReady = true,
                        truncated = cache.truncated,
                        scanning = false,
                    )
                }
            } else {
                s.analysis.copy(scanning = false)
            }
            s.copy(
                home = s.home.copy(
                    summary = summary,
                    scanning = false,
                    indexReady = true,
                    truncated = cache.truncated,
                    fileCount = cache.files.size,
                ),
                category = newCategory,
                analysis = analysis,
            )
        }
    }

    // ---------- 打开文件与安装 APK ----------

    /** 普通点击条目：目录进入浏览，安装包触发安装，其余文件交给第三方应用打开。 */
    fun openEntry(entry: FileEntry) {
        if (entry.isDirectory) {
            openDirectory(entry.path)
            return
        }
        if (FileClassifier.kindOf(entry) == FileKind.APK) {
            installApk(entry)
        } else if (ZipArchive.isSupportedName(entry.name)) {
            openArchive(entry)
        } else if (PreviewSupport.kindOf(entry.name) != null) {
            openPreview(entry)
        } else {
            openWith(entry)
        }
    }

    // ---------- 内置预览 ----------

    fun openPreview(entry: FileEntry) {
        val kind = PreviewSupport.kindOf(entry.name) ?: run {
            openWith(entry)
            return
        }
        val siblings = if (kind == PreviewKind.IMAGE) {
            val visible = currentVisibleEntries().filter {
                !it.isDirectory && PreviewSupport.kindOf(it.name) == PreviewKind.IMAGE
            }
            if (visible.any { it.path == entry.path }) visible else listOf(entry)
        } else {
            emptyList()
        }
        val index = siblings.indexOfFirst { it.path == entry.path }.coerceAtLeast(0)
        loadPreview(entry, kind, siblings, index)
    }

    private fun loadPreview(
        entry: FileEntry,
        kind: PreviewKind,
        siblings: List<FileEntry>,
        index: Int,
    ) {
        previewJob?.cancel()
        _state.update {
            it.copy(
                overlay = Overlay.Preview(
                    entry = entry,
                    kind = kind,
                    loading = true,
                    siblings = siblings,
                    index = index,
                ),
            )
        }
        previewJob = viewModelScope.launch {
            val result = try {
                val stat = container.fileSystem.stat(entry.path)
                when {
                    stat == null -> PreviewLoadResult.Failed(PreviewError.NOT_FOUND)
                    stat.isDirectory -> PreviewLoadResult.Failed(PreviewError.UNSUPPORTED)
                    else -> container.previewLoader.load(entry)
                }
            } catch (_: Exception) {
                PreviewLoadResult.Failed(PreviewError.IO_ERROR)
            }
            _state.update { s ->
                val overlay = s.overlay
                if (overlay !is Overlay.Preview || overlay.entry.path != entry.path) return@update s
                when (result) {
                    is PreviewLoadResult.Loaded -> s.copy(
                        overlay = overlay.copy(content = result.content, loading = false, error = null),
                    )
                    is PreviewLoadResult.Failed -> s.copy(
                        overlay = overlay.copy(loading = false, error = result.error),
                    )
                }
            }
            if (result is PreviewLoadResult.Loaded) recordRecent(entry)
        }
    }

    /** 图片预览切换到同目录相邻图片，[delta] 为 -1（上一张）或 1（下一张），首尾循环。 */
    fun previewAdjacent(delta: Int) {
        val overlay = _state.value.overlay as? Overlay.Preview ?: return
        if (overlay.siblings.size <= 1) return
        val size = overlay.siblings.size
        val nextIndex = ((overlay.index + delta) % size + size) % size
        val next = overlay.siblings[nextIndex]
        loadPreview(next, PreviewSupport.kindOf(next.name) ?: overlay.kind, overlay.siblings, nextIndex)
    }

    fun previewPrevious() = previewAdjacent(-1)

    fun previewNext() = previewAdjacent(1)

    /** 预览弹窗内的「用其他应用打开」：关闭预览后交给系统应用处理。 */
    fun openPreviewExternally() {
        val overlay = _state.value.overlay as? Overlay.Preview ?: return
        dismissOverlay()
        openWith(overlay.entry)
    }

    // ---------- 压缩包查看与解压 ----------

    /** 详情对话框中的「打开 / 安装 / 查看压缩包」入口：先关闭详情弹窗，再执行打开动作。 */
    fun openEntryFromDetails(entry: FileEntry) {
        dismissOverlay()
        openEntry(entry)
    }

    fun openArchive(entry: FileEntry) {
        archiveJob?.cancel()
        val exists = File(entry.path).exists()
        _state.update {
            it.copy(
                overlay = Overlay.Archive(
                    entry = entry,
                    loading = exists,
                    error = if (exists) null else ErrorKind.NOT_FOUND,
                ),
            )
        }
        if (!exists) return
        loadArchiveListing(entry, password = null, unlockAttempt = false)
    }

    private fun loadArchiveListing(entry: FileEntry, password: String?, unlockAttempt: Boolean) {
        archiveJob = viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { ZipArchive.list(entry.path, password = password) }
            }
            _state.update { s ->
                val overlay = s.overlay
                if (overlay !is Overlay.Archive || overlay.entry.path != entry.path) return@update s
                result.fold(
                    onSuccess = {
                        s.copy(
                            overlay = overlay.copy(
                                listing = it,
                                loading = false,
                                error = null,
                                password = password,
                                passwordRequired = false,
                                passwordWrong = false,
                            ),
                        )
                    },
                    onFailure = { error ->
                        if (error is ArchivePasswordException) {
                            s.copy(
                                overlay = overlay.copy(
                                    loading = false,
                                    error = null,
                                    passwordRequired = !error.wrong,
                                    passwordWrong = error.wrong,
                                ),
                            )
                        } else {
                            s.copy(
                                overlay = overlay.copy(
                                    loading = false,
                                    error = if (unlockAttempt) ErrorKind.IO_ERROR else archiveErrorKind(error),
                                ),
                            )
                        }
                    },
                )
            }
        }
    }

    /** 更新压缩包密码输入，并清除上一次的密码错误提示。 */
    fun updateArchivePassword(raw: String) {
        _state.update { s ->
            val overlay = s.overlay as? Overlay.Archive ?: return@update s
            if (overlay.password == raw && !overlay.passwordWrong && !overlay.passwordRequired) {
                s
            } else {
                s.copy(
                    overlay = overlay.copy(
                        password = raw,
                        passwordRequired = false,
                        passwordWrong = false,
                    ),
                )
            }
        }
    }

    /** 列表阶段就需要密码（如加密头部的 7z）时，用输入的密码重新读取列表。 */
    fun unlockArchive() {
        val overlay = _state.value.overlay as? Overlay.Archive ?: return
        if (overlay.loading || overlay.extracting) return
        if (archiveJob?.isActive == true) return
        val password = overlay.password?.takeIf { it.isNotEmpty() }
        if (password == null) {
            _state.update { s ->
                val o = s.overlay as? Overlay.Archive ?: return@update s
                s.copy(overlay = o.copy(passwordRequired = true, passwordWrong = false))
            }
            return
        }
        _state.update { s ->
            val o = s.overlay as? Overlay.Archive ?: return@update s
            s.copy(overlay = o.copy(loading = true, error = null, passwordWrong = false))
        }
        loadArchiveListing(overlay.entry, password = password, unlockAttempt = true)
    }

    fun extractArchive() {
        val overlay = _state.value.overlay as? Overlay.Archive ?: return
        if (overlay.loading || overlay.listing == null || overlay.extracting) return
        if (archiveJob?.isActive == true) return
        val entry = overlay.entry
        val targetDir = overlay.destDir?.takeIf { it.isNotBlank() } ?: PathUtils.parent(entry.path)
        cancelOperation = false
        archiveJob = viewModelScope.launch {
            _state.update { s ->
                val o = s.overlay
                if (o is Overlay.Archive && o.entry.path == entry.path) {
                    s.copy(
                        overlay = o.copy(extracting = true),
                        operation = OperationUiState(
                            kind = OpKind.EXTRACT,
                            itemIndex = 0,
                            itemCount = 1,
                            itemName = entry.name,
                            fraction = 0f,
                        ),
                    )
                } else {
                    s
                }
            }
            val archive = File(entry.path)
            val parent = targetDir?.let { File(it) }
            if (!archive.exists() || parent == null || !parent.isDirectory) {
                _state.update { s ->
                    s.copy(
                        operation = null,
                        overlay = if (s.overlay is Overlay.Archive) null else s.overlay,
                    )
                }
                _events.tryEmit(UiEvent.ExtractFailed(ErrorKind.NOT_FOUND))
                return@launch
            }
            val rawName = if (NUMBERED_PART_NAME_RE.matches(entry.name)) {
                entry.name.substringBeforeLast('.')
            } else {
                entry.name
            }
            val baseName = rawName.substringBeforeLast('.', rawName).ifBlank { rawName }
            val existing = parent.list()?.toList().orEmpty()
            val folderName = PathUtils.uniqueName(baseName, isDirectory = true, existing = existing)
            val dest = File(parent, folderName)
            var failureKind: ErrorKind? = null
            var passwordError: ArchivePasswordException? = null
            var cancelled = false
            val summary = try {
                withContext(Dispatchers.IO) {
                    ZipArchive.extract(
                        archivePath = entry.path,
                        destDir = dest.absolutePath,
                        password = overlay.password?.takeIf { it.isNotEmpty() },
                        isCancelled = { cancelOperation },
                    ) { done, total, name ->
                        updateArchiveProgress(done, total, name)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ArchiveCancelException) {
                cancelled = true
                null
            } catch (e: ArchivePasswordException) {
                passwordError = e
                null
            } catch (e: Exception) {
                failureKind = archiveErrorKind(e)
                null
            }
            if (summary == null) dest.deleteRecursively()
            if (passwordError != null) {
                val error = passwordError
                _state.update { s ->
                    val o = s.overlay
                    if (o is Overlay.Archive && o.entry.path == entry.path) {
                        s.copy(
                            operation = null,
                            overlay = o.copy(
                                extracting = false,
                                passwordRequired = !error.wrong,
                                passwordWrong = error.wrong,
                            ),
                        )
                    } else {
                        s.copy(operation = null, overlay = if (s.overlay is Overlay.Archive) null else s.overlay)
                    }
                }
                return@launch
            }
            _state.update { s ->
                s.copy(
                    operation = null,
                    overlay = if (s.overlay is Overlay.Archive) null else s.overlay,
                )
            }
            if (summary == null) {
                if (cancelled) {
                    _events.tryEmit(UiEvent.ExtractCancelled)
                } else {
                    _events.tryEmit(UiEvent.ExtractFailed(failureKind ?: ErrorKind.IO_ERROR))
                }
            } else {
                _events.tryEmit(UiEvent.Extracted(folderName, summary, PathUtils.normalize(dest.absolutePath)))
                afterMutation()
            }
        }
    }

    fun extractArchiveEntry(entryName: String) {
        val overlay = _state.value.overlay as? Overlay.Archive ?: return
        if (overlay.loading || overlay.listing == null || overlay.extracting) return
        if (archiveJob?.isActive == true) return
        val item = overlay.listing.entries.firstOrNull { it.name == entryName } ?: return
        if (item.isDirectory || !item.isSafe) return
        val entry = overlay.entry
        val targetDir = overlay.destDir?.takeIf { it.isNotBlank() } ?: PathUtils.parent(entry.path)
        val baseName = entryName.trimEnd('/').substringAfterLast('/').substringAfterLast('\\')
        if (baseName.isBlank()) return
        cancelOperation = false
        archiveJob = viewModelScope.launch {
            _state.update { s ->
                val o = s.overlay
                if (o is Overlay.Archive && o.entry.path == entry.path) {
                    s.copy(
                        overlay = o.copy(extracting = true),
                        operation = OperationUiState(
                            kind = OpKind.EXTRACT,
                            itemIndex = 0,
                            itemCount = 1,
                            itemName = baseName,
                            fraction = 0f,
                        ),
                    )
                } else {
                    s
                }
            }
            val parent = targetDir?.let { File(it) }
            if (!File(entry.path).exists() || parent == null || !parent.isDirectory) {
                _state.update { s ->
                    val o = s.overlay
                    if (o is Overlay.Archive && o.entry.path == entry.path) {
                        s.copy(operation = null, overlay = o.copy(extracting = false))
                    } else {
                        s.copy(operation = null)
                    }
                }
                _events.tryEmit(UiEvent.ExtractFailed(ErrorKind.NOT_FOUND))
                return@launch
            }
            val existing = parent.list()?.toList().orEmpty()
            val targetName = PathUtils.uniqueName(baseName, isDirectory = false, existing = existing)
            val dest = File(parent, targetName)
            var failureKind: ErrorKind? = null
            var passwordError: ArchivePasswordException? = null
            var cancelled = false
            val ok = try {
                withContext(Dispatchers.IO) {
                    ZipArchive.extractEntry(
                        archivePath = entry.path,
                        entryName = entryName,
                        destFile = dest.absolutePath,
                        password = overlay.password?.takeIf { it.isNotEmpty() },
                        isCancelled = { cancelOperation },
                    )
                }
                true
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ArchiveCancelException) {
                cancelled = true
                false
            } catch (e: ArchivePasswordException) {
                passwordError = e
                false
            } catch (e: Exception) {
                failureKind = archiveErrorKind(e)
                false
            }
            if (!ok) runCatching { dest.delete() }
            if (passwordError != null) {
                val error = passwordError
                _state.update { s ->
                    val o = s.overlay
                    if (o is Overlay.Archive && o.entry.path == entry.path) {
                        s.copy(
                            operation = null,
                            overlay = o.copy(
                                extracting = false,
                                passwordRequired = !error.wrong,
                                passwordWrong = error.wrong,
                            ),
                        )
                    } else {
                        s.copy(operation = null)
                    }
                }
                return@launch
            }
            _state.update { s ->
                val o = s.overlay
                if (o is Overlay.Archive && o.entry.path == entry.path) {
                    s.copy(operation = null, overlay = o.copy(extracting = false))
                } else {
                    s.copy(operation = null)
                }
            }
            if (!ok) {
                if (cancelled) {
                    _events.tryEmit(UiEvent.ExtractCancelled)
                } else {
                    _events.tryEmit(UiEvent.ExtractFailed(failureKind ?: ErrorKind.IO_ERROR))
                }
            } else {
                _events.tryEmit(UiEvent.ExtractedEntry(targetName, PathUtils.normalize(parent.absolutePath)))
                afterMutation()
            }
        }
    }

    // ---------- 目标目录选择与内置 ZIP 压缩 ----------

    fun openArchiveDestPicker() {
        val overlay = _state.value.overlay as? Overlay.Archive ?: return
        if (overlay.extracting) return
        val current = overlay.destDir?.takeIf { it.isNotBlank() }
            ?: PathUtils.parent(overlay.entry.path)
            ?: container.storageRoot
        pickerBack = overlay
        loadPicker(current)
    }

    fun openCompressDestPicker() {
        val overlay = _state.value.overlay as? Overlay.Compress ?: return
        pickerBack = overlay
        loadPicker(overlay.targetDir)
    }

    fun updateCompressName(rawName: String) {
        _state.update { s ->
            val overlay = s.overlay as? Overlay.Compress ?: return@update s
            s.copy(overlay = overlay.copy(archiveName = rawName, issue = null))
        }
    }

    fun updateCompressFormat(format: CompressFormat) {
        _state.update { s ->
            val overlay = s.overlay as? Overlay.Compress ?: return@update s
            if (overlay.format == format) return@update s
            val ext = if (format == CompressFormat.SEVEN_Z) ".7z" else ".zip"
            val name = overlay.archiveName
            val lower = name.lowercase()
            val renamed = when {
                lower.endsWith(ext) -> name
                lower.endsWith(".zip") -> name.dropLast(4) + ext
                lower.endsWith(".7z") -> name.dropLast(3) + ext
                name.isBlank() -> "archive$ext"
                else -> name + ext
            }
            s.copy(overlay = overlay.copy(format = format, archiveName = renamed, issue = null))
        }
    }

    fun updateCompressPassword(rawPassword: String) {
        _state.update { s ->
            val overlay = s.overlay as? Overlay.Compress ?: return@update s
            s.copy(overlay = overlay.copy(password = rawPassword, issue = null))
        }
    }

    private fun loadPicker(dir: String) {
        val root = PathUtils.normalize(container.storageRoot)
        val candidate = PathUtils.normalize(dir)
        val current = if (PathUtils.isUnderOrSelf(candidate, root)) candidate else root
        val parent = PathUtils.parent(current)
        val canGoUp = parent != null && PathUtils.isUnderOrSelf(parent, root)
        pickerJob?.cancel()
        _state.update {
            it.copy(
                overlay = Overlay.DirectoryPicker(
                    currentDir = current,
                    loading = true,
                    canGoUp = canGoUp,
                ),
            )
        }
        pickerJob = viewModelScope.launch {
            val result = runCatching { container.fileSystem.list(current) }
            _state.update { s ->
                val o = s.overlay
                if (o !is Overlay.DirectoryPicker || o.currentDir != current) return@update s
                result.fold(
                    onSuccess = { entries ->
                        val dirs = FileSorter.sort(entries.filter { it.isDirectory }, _state.value.sort)
                        s.copy(overlay = o.copy(dirs = dirs, loading = false, error = null))
                    },
                    onFailure = { error ->
                        val kind = if (error is FileOpException) error.kind else ErrorKind.IO_ERROR
                        s.copy(overlay = o.copy(dirs = emptyList(), loading = false, error = kind))
                    },
                )
            }
        }
    }

    fun pickerEnter(path: String) {
        val overlay = _state.value.overlay as? Overlay.DirectoryPicker ?: return
        if (overlay.loading) return
        val target = PathUtils.normalize(path)
        if (!PathUtils.isUnderOrSelf(target, container.storageRoot)) return
        loadPicker(target)
    }

    fun pickerUp() {
        val overlay = _state.value.overlay as? Overlay.DirectoryPicker ?: return
        if (overlay.loading || !overlay.canGoUp) return
        val parent = PathUtils.parent(overlay.currentDir) ?: return
        if (!PathUtils.isUnderOrSelf(parent, container.storageRoot)) return
        loadPicker(parent)
    }

    fun confirmPickerDir() {
        val overlay = _state.value.overlay as? Overlay.DirectoryPicker ?: return
        if (overlay.loading || overlay.error != null) return
        pickerJob?.cancel()
        val back = pickerBack
        pickerBack = null
        val updated: Overlay? = when (back) {
            is Overlay.Archive -> back.copy(destDir = overlay.currentDir)
            is Overlay.Compress -> back.copy(targetDir = overlay.currentDir, issue = null)
            else -> null
        }
        _state.update { it.copy(overlay = updated) }
    }

    fun requestCompressSelected() {
        val entries = selectedEntries()
        if (entries.isEmpty()) return
        requestCompress(entries)
    }

    fun requestCompress(entries: List<FileEntry>) {
        if (entries.isEmpty()) return
        if (_state.value.operation != null) return
        val firstParent = PathUtils.parent(entries.first().path)
        val sameParent = firstParent != null && entries.all { PathUtils.parent(it.path) == firstParent }
        val browserDir = (_state.value.route as? Route.Browser)?.dir
        val targetDir = when {
            sameParent -> firstParent
            browserDir != null -> browserDir
            else -> container.storageRoot
        }
        val base = if (entries.size == 1) {
            val only = entries.first()
            if (only.isDirectory) only.name else only.name.substringBeforeLast('.', only.name).ifBlank { only.name }
        } else {
            PathUtils.nameOf(targetDir).ifBlank { "archive" }
        }
        val existing = runCatching { File(targetDir).list()?.toList().orEmpty() }.getOrDefault(emptyList())
        val suggested = PathUtils.uniqueName("$base.zip", isDirectory = false, existing = existing)
        _state.update {
            it.copy(
                overlay = Overlay.Compress(
                    entries = entries,
                    archiveName = suggested,
                    targetDir = targetDir,
                ),
            )
        }
    }

    private fun submitCompress(overlay: Overlay.Compress, rawName: String) {
        if (_state.value.operation != null || operationJob?.isActive == true) return
        val trimmed = rawName.trim()
        val ext = if (overlay.format == CompressFormat.SEVEN_Z) ".7z" else ".zip"
        val lower = trimmed.lowercase()
        val candidate = when {
            trimmed.isEmpty() -> ""
            lower.endsWith(ext) -> trimmed
            lower.endsWith(".zip") -> trimmed.dropLast(4) + ext
            lower.endsWith(".7z") -> trimmed.dropLast(3) + ext
            else -> trimmed + ext
        }
        val check = PathUtils.validateName(candidate)
        if (check.error != null) {
            _state.update {
                if (it.overlay is Overlay.Compress) {
                    it.copy(overlay = overlay.copy(issue = NameIssue.Invalid(check.error)))
                } else {
                    it
                }
            }
            return
        }
        val targetDir = overlay.targetDir
        val archivePath = PathUtils.join(targetDir, check.cleanName)
        _state.update { s ->
            if (s.overlay is Overlay.Compress) {
                s.copy(overlay = null, selecting = false, selected = emptySet())
            } else {
                s
            }
        }
        cancelOperation = false
        operationJob = viewModelScope.launch {
            val target = File(targetDir)
            if (!target.isDirectory || overlay.entries.isEmpty()) {
                _events.tryEmit(UiEvent.CompressFailed(ErrorKind.NOT_FOUND))
                return@launch
            }
            if (File(archivePath).exists()) {
                _events.tryEmit(UiEvent.CompressFailed(ErrorKind.ALREADY_EXISTS))
                return@launch
            }
            _state.update { s ->
                s.copy(
                    operation = OperationUiState(
                        kind = OpKind.COMPRESS,
                        itemIndex = 0,
                        itemCount = overlay.entries.size.coerceAtLeast(1),
                        itemName = overlay.entries.first().name,
                        fraction = 0f,
                    ),
                )
            }
            var failureKind: ErrorKind? = null
            var cancelled = false
            val summary = try {
                withContext(Dispatchers.IO) {
                    ZipArchive.compress(
                        overlay.entries.map { it.path },
                        archivePath,
                        format = overlay.format,
                        password = overlay.password.takeIf { it.isNotEmpty() },
                        isCancelled = { cancelOperation },
                    ) { done, total, name ->
                        updateArchiveProgress(done, total, name)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ArchiveCancelException) {
                cancelled = true
                null
            } catch (e: Exception) {
                failureKind = archiveErrorKind(e)
                null
            } finally {
                _state.update { it.copy(operation = null) }
            }
            if (summary == null) {
                if (cancelled) {
                    _events.tryEmit(UiEvent.CompressCancelled)
                } else {
                    _events.tryEmit(UiEvent.CompressFailed(failureKind ?: ErrorKind.IO_ERROR))
                }
            } else {
                _events.tryEmit(UiEvent.Compressed(archivePath, summary))
                afterMutation()
            }
        }
    }

    private fun updateArchiveProgress(done: Int, total: Int, name: String) {
        _state.update { s ->
            val op = s.operation ?: return@update s
            if (op.kind != OpKind.EXTRACT && op.kind != OpKind.COMPRESS) return@update s
            s.copy(
                operation = op.copy(
                    itemIndex = done,
                    itemCount = total.coerceAtLeast(1),
                    itemName = name,
                    fraction = if (total > 0) done.toFloat() / total.toFloat() else 0f,
                ),
            )
        }
    }

    private fun archiveErrorKind(error: Throwable): ErrorKind = when (error) {
        is FileOpException -> error.kind
        is FileNotFoundException -> ErrorKind.NOT_FOUND
        is SecurityException -> ErrorKind.PERMISSION_DENIED
        else -> ErrorKind.IO_ERROR
    }

    private fun openWith(entry: FileEntry) {
        when (val result = container.opener.open(entry)) {
            OpenResult.Opened -> recordRecent(entry)
            OpenResult.NoHandler -> _events.tryEmit(UiEvent.NoHandler)
            OpenResult.InstallPermissionRequired -> _events.tryEmit(UiEvent.InstallPermissionRequired)
            is OpenResult.Failed -> _events.tryEmit(UiEvent.OpenFailed(result.kind))
        }
    }

    private fun installApk(entry: FileEntry) {
        when (val result = container.opener.installApk(entry)) {
            OpenResult.Opened -> recordRecent(entry)
            OpenResult.NoHandler -> _events.tryEmit(UiEvent.NoHandler)
            OpenResult.InstallPermissionRequired -> {
                recordRecent(entry)
                _events.tryEmit(UiEvent.InstallPermissionRequired)
            }
            is OpenResult.Failed -> _events.tryEmit(UiEvent.OpenFailed(result.kind))
        }
    }

    // ---------- 最近打开 ----------

    private fun recordRecent(entry: FileEntry) {
        if (entry.isDirectory) return
        val updated = RecentFiles.record(_state.value.recent, entry, System.currentTimeMillis())
        updateRecent(updated)
    }

    private fun pruneRecent() {
        if (_state.value.recent.isEmpty()) return
        val pruned = RecentFiles.pruneExisting(_state.value.recent) { File(it).exists() }
        if (pruned != _state.value.recent) updateRecent(pruned)
    }

    private fun updateRecent(items: List<RecentFile>) {
        _state.update { it.copy(recent = items) }
        container.recentFilesStore.save(items)
    }

    fun openRecent(file: RecentFile) {
        val handle = File(file.path)
        if (!handle.exists()) {
            updateRecent(RecentFiles.remove(_state.value.recent, file.path))
            _events.tryEmit(UiEvent.OpenFailed(ErrorKind.NOT_FOUND))
            return
        }
        openEntry(
            FileEntry(
                path = handle.path,
                name = handle.name,
                isDirectory = handle.isDirectory,
                size = if (handle.isDirectory) 0L else handle.length(),
                lastModified = handle.lastModified(),
            ),
        )
    }

    fun clearRecent() {
        if (_state.value.recent.isEmpty()) return
        updateRecent(emptyList())
    }

    // ---------- 回收站 ----------

    fun openTrash() = navigate(Route.Trash)

    fun refreshTrash() = loadTrash()

    private fun loadTrash() {
        trashJob?.cancel()
        _state.update { it.copy(trash = it.trash.copy(loading = true, error = null)) }
        trashJob = viewModelScope.launch {
            val items = runCatching {
                withContext(Dispatchers.IO) { container.trashManager.list() }
            }.getOrNull()
            _state.update { s ->
                if (s.route != Route.Trash) return@update s
                if (items == null) {
                    s.copy(trash = s.trash.copy(loading = false, error = ErrorKind.IO_ERROR))
                } else {
                    s.copy(
                        trash = TrashUiState(items = items, loading = false),
                        trashCount = items.size,
                    )
                }
            }
        }
    }

    private fun refreshTrashCount() {
        val count = runCatching { container.trashManager.list().size }.getOrNull() ?: return
        if (_state.value.trashCount != count) {
            _state.update { it.copy(trashCount = count) }
        }
    }

    fun restoreTrashItem(item: TrashItem) {
        if (operationJob?.isActive == true) return
        operationJob = viewModelScope.launch {
            val result = try {
                container.trashManager.restoreItem(item.batchId, item.id)
            } catch (_: Exception) {
                null
            }
            if (result == null) {
                _events.tryEmit(UiEvent.RestoreFinished(0, 1, ErrorKind.IO_ERROR))
                return@launch
            }
            _events.tryEmit(
                UiEvent.RestoreFinished(
                    restored = result.restored,
                    failed = result.failures.size,
                    firstError = result.failures.firstOrNull()?.kind,
                ),
            )
            afterMutation()
        }
    }

    fun restoreAllTrash() {
        if (operationJob?.isActive == true) return
        operationJob = viewModelScope.launch {
            val result = try {
                container.trashManager.restoreAll()
            } catch (_: Exception) {
                null
            }
            if (result == null) {
                _events.tryEmit(UiEvent.RestoreFinished(0, 1, ErrorKind.IO_ERROR))
                return@launch
            }
            _events.tryEmit(
                UiEvent.RestoreFinished(
                    restored = result.restored,
                    failed = result.failures.size,
                    firstError = result.failures.firstOrNull()?.kind,
                ),
            )
            afterMutation()
        }
    }

    fun requestTrashRename(item: TrashItem) {
        _state.update { it.copy(overlay = Overlay.TrashRename(item)) }
    }

    fun requestClearTrash() {
        val count = _state.value.trash.items.size
        if (count <= 0) return
        _state.update { it.copy(overlay = Overlay.ClearTrashConfirm(count)) }
    }

    fun confirmClearTrash() {
        val overlay = _state.value.overlay as? Overlay.ClearTrashConfirm ?: return
        if (operationJob?.isActive == true) return
        _state.update { s -> if (s.overlay is Overlay.ClearTrashConfirm) s.copy(overlay = null) else s }
        operationJob = viewModelScope.launch {
            val removed = runCatching { container.trashManager.clearAll() }.getOrDefault(0)
            _events.tryEmit(UiEvent.TrashCleared(removed))
            afterMutation()
        }
    }

    // ---------- 外观设置 ----------

    fun openAppearance() {
        _state.update { it.copy(overlay = Overlay.Appearance) }
    }

    fun setThemeMode(mode: ThemeMode) {
        updateAppearance(_appearance.value.copy(themeMode = mode))
    }

    fun setFontScale(option: FontScaleOption) {
        updateAppearance(_appearance.value.copy(fontScale = option))
    }

    private fun updateAppearance(settings: AppearanceSettings) {
        if (settings == _appearance.value) return
        _appearance.value = settings
        container.appearanceStore.save(settings)
    }

    // ---------- 导航 ----------

    fun openRoot() = navigate(Route.Browser(container.storageRoot))

    fun openCategory(category: HomeCategory) = navigate(Route.Category(category))

    fun openAnalysis() = navigate(Route.Analysis)

    fun openAnalysisKind(kind: FileKind) = navigate(Route.AnalysisList(AnalysisListTarget.Kind(kind)))

    fun openLargeFiles() = navigate(Route.AnalysisList(AnalysisListTarget.Large))

    fun openAnalysisFolder(path: String, isRoot: Boolean) {
        if (isRoot) openRoot() else openDirectory(path)
    }

    fun locateAnalysisEntry(entry: FileEntry) {
        if (entry.isDirectory) {
            openDirectory(entry.path)
        } else {
            val parent = PathUtils.parent(entry.path) ?: container.storageRoot
            openDirectory(parent)
        }
    }

    fun refreshAnalysis() {
        ensureIndex(force = true)
    }

    fun openSearch() = navigate(Route.Search)

    fun openDirectory(dir: String) = navigate(Route.Browser(PathUtils.normalize(dir)))

    private fun navigate(route: Route) {
        if (_state.value.route == route) return
        _state.update {
            it.copy(
                backStack = it.backStack + route,
                route = route,
                selecting = false,
                selected = emptySet(),
                overlay = null,
            )
        }
        activate(route)
    }

    /** 返回上一级；已在首页时返回 false。 */
    fun back(): Boolean {
        val stack = _state.value.backStack
        if (stack.size <= 1) return false
        val newStack = stack.dropLast(1)
        val route = newStack.last()
        _state.update {
            it.copy(
                backStack = newStack,
                route = route,
                selecting = false,
                selected = emptySet(),
                overlay = null,
            )
        }
        activate(route)
        return true
    }

    private fun activate(route: Route) {
        when (route) {
            Route.Home -> {
                refreshStats()
                ensureIndex()
            }
            is Route.Browser -> loadBrowser(route.dir)
            is Route.Category -> loadCategory(route.category)
            Route.Analysis -> loadAnalysis()
            is Route.AnalysisList -> loadAnalysisList(route.target)
            Route.Search -> resetSearch()
            Route.Trash -> loadTrash()
        }
    }

    // ---------- 浏览 ----------

    private fun loadBrowser(dir: String) {
        val normalized = PathUtils.normalize(dir)
        browserJob?.cancel()
        var keepListOnFailure = false
        _state.update { s ->
            val sameDir = s.route == Route.Browser(normalized) && s.browser.dir == normalized
            val browser = if (sameDir) {
                // 同一目录刷新或变更后重载：保留列表、搜索词与搜索态，避免闪白与滚动位置跳动
                keepListOnFailure = s.browser.entries.isNotEmpty()
                s.browser.copy(loading = true, error = null)
            } else {
                BrowserUiState(
                    dir = normalized,
                    crumbs = PathUtils.breadcrumbs(container.storageRoot, normalized, ROOT_LABEL),
                    loading = true,
                )
            }
            s.copy(browser = browser)
        }
        browserJob = viewModelScope.launch {
            try {
                val list = container.fileSystem.list(normalized)
                _state.update { s ->
                    if (s.route == Route.Browser(normalized)) {
                        s.copy(
                            browser = s.browser.copy(
                                entries = list,
                                totalCount = list.size,
                                loading = false,
                                error = null,
                            ),
                        )
                    } else {
                        s
                    }
                }
            } catch (e: FileOpException) {
                onBrowserFailure(normalized, e.kind, keepListOnFailure)
            } catch (_: Exception) {
                onBrowserFailure(normalized, ErrorKind.IO_ERROR, keepListOnFailure)
            }
        }
    }

    private fun onBrowserFailure(dir: String, kind: ErrorKind, keepList: Boolean) {
        var notify = false
        _state.update { s ->
            if (s.route != Route.Browser(dir)) {
                s
            } else if (keepList && s.browser.entries.isNotEmpty()) {
                // 已有可见列表时静默保留旧内容，用 Snackbar 提示刷新失败
                notify = true
                s.copy(browser = s.browser.copy(loading = false))
            } else {
                s.copy(browser = s.browser.copy(loading = false, error = kind))
            }
        }
        if (notify) _events.tryEmit(UiEvent.LoadFailed(kind))
    }

    fun refreshBrowser() {
        val route = _state.value.route
        if (route is Route.Browser) loadBrowser(route.dir)
    }

    fun setSort(spec: SortSpec) {
        _state.update { it.copy(sort = spec) }
    }

    fun toggleBrowserSearch() {
        _state.update { s ->
            val mode = !s.browser.searchMode
            s.copy(browser = s.browser.copy(searchMode = mode, query = if (mode) s.browser.query else ""))
        }
    }

    fun setBrowserQuery(query: String) {
        _state.update { it.copy(browser = it.browser.copy(query = query)) }
    }

    fun clearBrowserQuery() {
        _state.update { it.copy(browser = it.browser.copy(query = "")) }
    }

    // ---------- 分类 ----------

    private fun loadCategory(category: HomeCategory) {
        val cache = indexCache
        val fresh = indexValid && !indexStale && cache != null
        val root = container.storageRoot
        _state.update { s ->
            val entries = if (cache != null) CategoryAnalyzer.filter(root, cache.files, category) else emptyList()
            s.copy(
                category = CategoryUiState(
                    category = category,
                    entries = entries,
                    loading = !fresh,
                    indexReady = cache != null,
                    truncated = cache?.truncated ?: false,
                    scanning = !fresh,
                ),
            )
        }
        if (!fresh) ensureIndex()
    }

    fun refreshCategory() {
        ensureIndex(force = true)
    }

    // ---------- 存储分析 ----------

    private fun loadAnalysis() {
        val cache = indexCache
        val fresh = indexValid && !indexStale && cache != null
        val root = container.storageRoot
        _state.update { s ->
            s.copy(
                analysis = AnalysisUiState(
                    analysis = cache?.let { StorageAnalyzer.analyze(root, it.files) } ?: s.analysis.analysis,
                    target = null,
                    listEntries = emptyList(),
                    loading = cache == null,
                    indexReady = cache != null,
                    truncated = cache?.truncated ?: false,
                    scanning = !fresh,
                ),
            )
        }
        if (!fresh) ensureIndex()
    }

    private fun loadAnalysisList(target: AnalysisListTarget) {
        val cache = indexCache
        val fresh = indexValid && !indexStale && cache != null
        val root = container.storageRoot
        _state.update { s ->
            s.copy(
                analysis = AnalysisUiState(
                    analysis = cache?.let { StorageAnalyzer.analyze(root, it.files) } ?: s.analysis.analysis,
                    target = target,
                    listEntries = cache?.let { StorageAnalyzer.entriesFor(root, it.files, target) } ?: emptyList(),
                    loading = cache == null,
                    indexReady = cache != null,
                    truncated = cache?.truncated ?: false,
                    scanning = !fresh,
                ),
            )
        }
        if (!fresh) ensureIndex()
    }

    // ---------- 搜索 ----------

    private fun resetSearch() {
        searchJob?.cancel()
        _state.update { it.copy(search = SearchUiState()) }
    }

    fun setSearchQuery(query: String) {
        _state.update { it.copy(search = it.search.copy(query = query)) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _state.update { it.copy(search = it.search.copy(results = emptyList(), searching = false, truncated = false, ran = false, error = null)) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            runSearch(query)
        }
    }

    private suspend fun runSearch(query: String) {
        val self = coroutineContext[Job]
        _state.update { it.copy(search = it.search.copy(searching = true, error = null)) }
        try {
            val result = container.scanner.search(
                root = container.storageRoot,
                query = query,
                maxResults = StorageScanner.DEFAULT_MAX_RESULTS,
                isCancelled = { self?.isActive == false },
            )
            if (self?.isActive == false) return
            _state.update { s ->
                if (s.route == Route.Search && s.search.query == query) {
                    s.copy(
                        search = s.search.copy(
                            results = result.entries,
                            truncated = result.truncated,
                            searching = false,
                            ran = true,
                            error = null,
                        ),
                    )
                } else {
                    s
                }
            }
        } catch (e: FileOpException) {
            _state.update { s ->
                if (s.route == Route.Search) {
                    s.copy(search = s.search.copy(searching = false, ran = true, error = e.kind))
                } else {
                    s
                }
            }
        } catch (_: Exception) {
            _state.update { s ->
                if (s.route == Route.Search) {
                    s.copy(search = s.search.copy(searching = false, ran = true, error = ErrorKind.IO_ERROR))
                } else {
                    s
                }
            }
        }
    }

    // ---------- 多选 ----------

    private fun sortedEntries(entries: List<FileEntry>): List<FileEntry> =
        FileSorter.sort(entries, _state.value.sort)

    /** 当前页面按「排序 + 过滤」后实际展示的条目。 */
    private fun currentVisibleEntries(): List<FileEntry> {
        val s = _state.value
        return when (s.route) {
            is Route.Browser -> FileSearch.filter(sortedEntries(s.browser.entries), s.browser.query)
            is Route.Category -> sortedEntries(s.category.entries)
            Route.Search -> sortedEntries(s.search.results)
            Route.Home, Route.Trash, Route.Analysis, is Route.AnalysisList -> emptyList()
        }
    }

    private fun selectedEntries(): List<FileEntry> {
        val selected = _state.value.selected
        if (selected.isEmpty()) return emptyList()
        val s = _state.value
        val known = HashMap<String, FileEntry>()
        for (e in s.browser.entries) known[e.path] = e
        for (e in s.category.entries) known[e.path] = e
        for (e in s.search.results) known[e.path] = e
        return selected.mapNotNull { known[it] }
    }

    fun enterSelection(path: String) {
        _state.update { s -> s.copy(selecting = true, selected = s.selected + path) }
    }

    fun toggleSelect(path: String) {
        _state.update { s ->
            val next = if (path in s.selected) s.selected - path else s.selected + path
            s.copy(selected = next, selecting = next.isNotEmpty())
        }
    }

    fun selectAll() {
        val paths = currentVisibleEntries().map { it.path }.toSet()
        _state.update { it.copy(selecting = paths.isNotEmpty(), selected = paths) }
    }

    fun clearSelection() {
        _state.update { it.copy(selecting = false, selected = emptySet()) }
    }

    // ---------- 剪贴板与粘贴 ----------

    fun copySelection() = setClipboardFromSelection(ClipboardMode.COPY)

    fun cutSelection() = setClipboardFromSelection(ClipboardMode.CUT)

    private fun setClipboardFromSelection(mode: ClipboardMode) {
        val paths = selectedEntries().map { it.path }.ifEmpty { _state.value.selected.toList() }
        if (paths.isEmpty()) return
        copyPaths(paths, mode)
    }

    fun copyPaths(paths: List<String>, mode: ClipboardMode) {
        val normalized = paths.map { PathUtils.normalize(it) }.distinct()
        if (normalized.isEmpty()) return
        _state.update {
            it.copy(
                clipboard = ClipboardState(mode, normalized),
                selecting = false,
                selected = emptySet(),
            )
        }
        _events.tryEmit(UiEvent.ClipboardSet(mode, normalized.size))
    }

    fun clearClipboard() {
        _state.update { it.copy(clipboard = null) }
        _events.tryEmit(UiEvent.ClipboardCleared)
    }

    fun paste(targetDir: String) {
        val clip = _state.value.clipboard ?: return
        if (operationJob?.isActive == true) return
        cancelOperation = false
        operationJob = viewModelScope.launch {
            _state.update { s ->
                s.copy(
                    operation = OperationUiState(
                        kind = OpKind.PASTE,
                        pasteMode = clip.mode,
                        itemIndex = 1,
                        itemCount = clip.paths.size.coerceAtLeast(1),
                        itemName = PathUtils.nameOf(clip.paths.first()),
                        fraction = 0f,
                    ),
                    selecting = false,
                    selected = emptySet(),
                )
            }
            val result = try {
                container.fileManager.paste(
                    clipboard = clip,
                    targetDir = targetDir,
                    onProgress = { p -> updatePasteProgress(p) },
                    isCancelled = { cancelOperation },
                )
            } finally {
                _state.update { it.copy(operation = null) }
            }
            // 取消时只保留「失败项 + 尚未处理且源仍存在」的条目：已跳过项与已成功处理的条目不再保留。
            // 复制 / 剪切共用同一规则，避免重试时重复复制已完成的条目。
            val remainingWhenCancelled = if (result.cancelled) {
                val failed = result.failures.mapTo(HashSet()) { it.path }
                val skipped = result.skipped.mapTo(HashSet()) { it.source }
                var succeededLeft = result.succeeded
                clip.paths.filter { raw ->
                    val path = PathUtils.normalize(raw)
                    when {
                        path in failed -> true
                        path in skipped -> false
                        succeededLeft > 0 -> {
                            succeededLeft--
                            false
                        }
                        else -> runCatching {
                            container.fileSystem.stat(path) != null
                        }.getOrDefault(false)
                    }
                }
            } else {
                emptyList()
            }
            _state.update { s ->
                // 复制：全部成功则清空剪贴板，否则保留全部以便重试。
                // 剪切：只保留失败项（已移动/已跳过的无需再次剪切），全部成功则清空。
                val remaining = when {
                    result.cancelled -> remainingWhenCancelled
                    clip.mode == ClipboardMode.CUT -> result.failures.map { it.path }
                    result.failures.isNotEmpty() -> clip.paths
                    else -> emptyList()
                }
                s.copy(
                    clipboard = if (remaining.isEmpty()) null else ClipboardState(clip.mode, remaining),
                )
            }
            _events.tryEmit(
                UiEvent.PasteFinished(
                    mode = clip.mode,
                    succeeded = result.succeeded,
                    skipped = result.skipped.size,
                    failed = result.failures.size,
                    firstError = result.failures.firstOrNull()?.kind,
                    cancelled = result.cancelled,
                ),
            )
            afterMutation()
        }
    }

    private fun updatePasteProgress(p: com.zenkit.files.domain.PasteProgress) {
        val total = p.itemCount.coerceAtLeast(1)
        val copy = p.copy
        val inner = if (copy != null && copy.totalBytes > 0L) {
            (copy.bytesCopied.toFloat() / copy.totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val fraction = (((p.itemIndex - 1).coerceAtLeast(0) + inner) / total).coerceIn(0f, 1f)
        _state.update { s ->
            val op = s.operation ?: return@update s
            s.copy(
                operation = op.copy(
                    itemIndex = p.itemIndex,
                    itemCount = p.itemCount,
                    itemName = p.itemName,
                    fraction = fraction,
                    bytesCopied = copy?.bytesCopied ?: 0L,
                    totalBytes = copy?.totalBytes ?: 0L,
                    filesCopied = copy?.filesCopied ?: 0,
                    filesTotal = copy?.filesTotal ?: 0,
                ),
            )
        }
    }

    fun cancelOperation() {
        val kind = _state.value.operation?.kind ?: return
        if (kind != OpKind.DELETE) cancelOperation = true
    }

    // ---------- 新建 / 重命名 / 删除 ----------

    fun requestNewFolder() {
        if (_state.value.route !is Route.Browser) return
        _state.update { it.copy(overlay = Overlay.NewFolder()) }
    }

    fun requestRenameSelected() {
        val entries = selectedEntries()
        when {
            entries.isEmpty() -> return
            entries.size == 1 -> _state.update { it.copy(overlay = Overlay.Rename(entries.first())) }
            else -> _state.update { it.copy(overlay = Overlay.BatchRename(entries)) }
        }
    }

    fun requestRename(entry: FileEntry) {
        _state.update { it.copy(overlay = Overlay.Rename(entry)) }
    }

    fun requestDeleteSelected() {
        val entries = selectedEntries()
        if (entries.isEmpty()) return
        _state.update { it.copy(overlay = Overlay.DeleteConfirm(entries)) }
    }

    fun requestDelete(entry: FileEntry) {
        _state.update { it.copy(overlay = Overlay.DeleteConfirm(listOf(entry))) }
    }

    fun dismissOverlay() {
        val overlay = _state.value.overlay
        if (overlay is Overlay.Archive && overlay.extracting) return
        if (overlay is Overlay.DirectoryPicker) {
            pickerJob?.cancel()
            val back = pickerBack
            pickerBack = null
            _state.update { it.copy(overlay = back) }
            return
        }
        archiveJob?.cancel()
        detailsJob?.cancel()
        previewJob?.cancel()
        pickerJob?.cancel()
        pickerBack = null
        _state.update { it.copy(overlay = null) }
    }

    /** 用户修改输入内容后清除上一次的名称校验错误提示。 */
    fun clearNameIssue() {
        _state.update { s ->
            when (val overlay = s.overlay) {
                is Overlay.NewFolder -> if (overlay.issue != null) s.copy(overlay = overlay.copy(issue = null)) else s
                is Overlay.Rename -> if (overlay.issue != null) s.copy(overlay = overlay.copy(issue = null)) else s
                is Overlay.BatchRename -> if (overlay.error != null) s.copy(overlay = overlay.copy(error = null)) else s
                is Overlay.TrashRename -> if (overlay.issue != null) s.copy(overlay = overlay.copy(issue = null)) else s
                is Overlay.Compress -> if (overlay.issue != null) s.copy(overlay = overlay.copy(issue = null)) else s
                else -> s
            }
        }
    }

    fun submitName(rawName: String) {
        when (val overlay = _state.value.overlay) {
            is Overlay.NewFolder -> submitNewFolder(overlay, rawName)
            is Overlay.Rename -> submitRename(overlay, rawName)
            is Overlay.BatchRename -> submitBatchRename(overlay, rawName)
            is Overlay.TrashRename -> submitTrashRename(overlay, rawName)
            is Overlay.Compress -> submitCompress(overlay, rawName)
            else -> Unit
        }
    }

    private fun submitNewFolder(overlay: Overlay.NewFolder, rawName: String) {
        val dir = (_state.value.route as? Route.Browser)?.dir ?: return
        val check = PathUtils.validateName(rawName)
        if (check.error != null) {
            _state.update { if (it.overlay is Overlay.NewFolder) it.copy(overlay = overlay.copy(issue = NameIssue.Invalid(check.error))) else it }
            return
        }
        viewModelScope.launch {
            try {
                val entry = container.fileSystem.createDirectory(dir, check.cleanName)
                _state.update { if (it.overlay is Overlay.NewFolder) it.copy(overlay = null) else it }
                _events.tryEmit(UiEvent.Created(entry.name))
                afterMutation()
            } catch (e: FileOpException) {
                _state.update { if (it.overlay is Overlay.NewFolder) it.copy(overlay = overlay.copy(issue = NameIssue.Failed(e.kind))) else it }
            } catch (_: Exception) {
                _state.update { if (it.overlay is Overlay.NewFolder) it.copy(overlay = overlay.copy(issue = NameIssue.Failed(ErrorKind.IO_ERROR))) else it }
            }
        }
    }

    private fun submitRename(overlay: Overlay.Rename, rawName: String) {
        val check = PathUtils.validateName(rawName)
        if (check.error != null) {
            _state.update { if (it.overlay is Overlay.Rename) it.copy(overlay = overlay.copy(issue = NameIssue.Invalid(check.error))) else it }
            return
        }
        if (check.cleanName == overlay.entry.name) {
            _state.update { if (it.overlay is Overlay.Rename) it.copy(overlay = null) else it }
            return
        }
        viewModelScope.launch {
            try {
                val originalPath = PathUtils.normalize(overlay.entry.path)
                val renamed = container.fileSystem.rename(originalPath, check.cleanName)
                _state.update { s ->
                    if (s.overlay is Overlay.Rename) {
                        s.copy(overlay = null, selecting = false, selected = emptySet())
                    } else {
                        s
                    }
                }
                _events.tryEmit(
                    UiEvent.Renamed(
                        name = renamed.name,
                        undo = RenameUndo(
                            originalPath = originalPath,
                            renamedPath = PathUtils.normalize(renamed.path),
                        ),
                    ),
                )
                afterMutation()
            } catch (e: FileOpException) {
                _state.update { if (it.overlay is Overlay.Rename) it.copy(overlay = overlay.copy(issue = NameIssue.Failed(e.kind))) else it }
            } catch (_: Exception) {
                _state.update { if (it.overlay is Overlay.Rename) it.copy(overlay = overlay.copy(issue = NameIssue.Failed(ErrorKind.IO_ERROR))) else it }
            }
        }
    }

    private fun submitBatchRename(overlay: Overlay.BatchRename, rawTemplate: String) {
        val template = rawTemplate.trim()
        val pre = BatchRenamePlanner.plan(overlay.entries, template)
        if (pre.error != null) {
            setBatchRenameError(overlay, rawTemplate, pre.error)
            return
        }
        viewModelScope.launch {
            val dirs = overlay.entries
                .mapNotNull { PathUtils.parent(PathUtils.normalize(it.path)) }
                .distinct()
            val existingByDir = HashMap<String, Collection<String>>()
            for (dir in dirs) {
                existingByDir[dir] = try {
                    container.fileSystem.list(dir).map { it.name }
                } catch (_: Exception) {
                    emptyList()
                }
            }
            val plan = BatchRenamePlanner.plan(overlay.entries, template, existingByDir)
            if (plan.error != null) {
                setBatchRenameError(overlay, rawTemplate, plan.error)
                return@launch
            }
            val pending = plan.items.filter { it.newName != it.entry.name }
            if (pending.isEmpty()) {
                _state.update { s -> if (s.overlay is Overlay.BatchRename) s.copy(overlay = null) else s }
                return@launch
            }
            var done = 0
            var failureKind: ErrorKind? = null
            for (item in pending) {
                try {
                    container.fileSystem.rename(PathUtils.normalize(item.entry.path), item.newName)
                    done++
                } catch (e: FileOpException) {
                    failureKind = e.kind
                    break
                } catch (_: Exception) {
                    failureKind = ErrorKind.IO_ERROR
                    break
                }
            }
            val failed = failureKind
            if (failed == null) {
                _state.update { s ->
                    if (s.overlay is Overlay.BatchRename) {
                        s.copy(overlay = null, selecting = false, selected = emptySet())
                    } else {
                        s
                    }
                }
                _events.tryEmit(UiEvent.BatchRenamed(done))
            } else if (done > 0) {
                _state.update { s ->
                    if (s.overlay is Overlay.BatchRename) {
                        s.copy(overlay = null, selecting = false, selected = emptySet())
                    } else {
                        s
                    }
                }
                _events.tryEmit(UiEvent.BatchRenamePartial(done, failed))
            } else {
                _events.tryEmit(UiEvent.BatchRenameFailed(failed))
            }
            afterMutation()
        }
    }

    private fun setBatchRenameError(overlay: Overlay.BatchRename, rawTemplate: String, error: BatchRenameError) {
        _state.update { s ->
            if (s.overlay is Overlay.BatchRename) {
                s.copy(overlay = overlay.copy(template = rawTemplate, error = error))
            } else {
                s
            }
        }
    }

    private fun submitTrashRename(overlay: Overlay.TrashRename, rawName: String) {
        val check = PathUtils.validateName(rawName)
        if (check.error != null) {
            _state.update {
                if (it.overlay is Overlay.TrashRename) {
                    it.copy(overlay = overlay.copy(issue = NameIssue.Invalid(check.error)))
                } else {
                    it
                }
            }
            return
        }
        val item = overlay.item
        if (check.cleanName == PathUtils.nameOf(item.originalPath)) {
            _state.update { if (it.overlay is Overlay.TrashRename) it.copy(overlay = null) else it }
            return
        }
        if (operationJob?.isActive == true) return
        operationJob = viewModelScope.launch {
            val result = try {
                container.trashManager.rename(item.batchId, item.id, check.cleanName)
            } catch (_: Exception) {
                null
            }
            val renamed = result?.item
            if (renamed == null) {
                val kind = result?.error ?: ErrorKind.IO_ERROR
                _state.update {
                    if (it.overlay is Overlay.TrashRename) {
                        it.copy(overlay = overlay.copy(issue = NameIssue.Failed(kind)))
                    } else {
                        it
                    }
                }
                return@launch
            }
            _state.update { if (it.overlay is Overlay.TrashRename) it.copy(overlay = null) else it }
            _events.tryEmit(
                UiEvent.Renamed(
                    name = PathUtils.nameOf(renamed.originalPath),
                    undo = RenameUndo(
                        originalPath = PathUtils.normalize(item.originalPath),
                        renamedPath = PathUtils.normalize(renamed.originalPath),
                        trashBatchId = renamed.batchId,
                        trashItemId = renamed.id,
                    ),
                ),
            )
            afterMutation()
        }
    }

    fun confirmDelete() {
        val overlay = _state.value.overlay as? Overlay.DeleteConfirm ?: return
        // 已有操作（粘贴 / 恢复 / 清空等）进行中时不关闭确认框，待其结束后用户可再次确认。
        if (operationJob?.isActive == true) return
        _state.update { it.copy(overlay = null) }
        startDelete(overlay.entries)
    }

    private fun startDelete(entries: List<FileEntry>) {
        if (entries.isEmpty() || operationJob?.isActive == true) return
        val total = entries.size
        operationJob = viewModelScope.launch {
            _state.update { s ->
                s.copy(
                    operation = OperationUiState(
                        kind = OpKind.DELETE,
                        itemIndex = 0,
                        itemCount = total,
                        itemName = entries.first().name,
                        fraction = 0f,
                    ),
                )
            }
            val result = try {
                container.trashManager.moveToTrash(entries.map { it.path }) { done, _ ->
                    _state.update { s ->
                        val op = s.operation ?: return@update s
                        s.copy(
                            operation = op.copy(
                                itemIndex = done,
                                itemCount = total,
                                itemName = entries.getOrNull(done.coerceAtMost(total) - 1)?.name ?: "",
                                fraction = done.toFloat() / total.toFloat(),
                            ),
                        )
                    }
                }
            } finally {
                _state.update { it.copy(operation = null) }
            }
            _state.update { s -> s.copy(selecting = false, selected = emptySet()) }
            if (result.failures.isEmpty()) {
                _events.tryEmit(UiEvent.Deleted(result.moved, result.batchId))
            } else {
                _events.tryEmit(UiEvent.DeletePartial(result.moved, result.failures.size, result.failures.first().kind, result.batchId))
            }
            afterMutation()
        }
    }

    /** 撤销最近一次删除（从回收站恢复该批次条目）。 */
    fun undoDelete(batchId: String) {
        if (batchId.isBlank() || operationJob?.isActive == true) return
        operationJob = viewModelScope.launch {
            val result = try {
                container.trashManager.restoreBatch(batchId)
            } catch (_: Exception) {
                null
            }
            if (result == null) {
                _events.tryEmit(UiEvent.RestoreFinished(0, 1, ErrorKind.IO_ERROR))
                return@launch
            }
            _events.tryEmit(
                UiEvent.RestoreFinished(
                    restored = result.restored,
                    failed = result.failures.size,
                    firstError = result.failures.firstOrNull()?.kind,
                ),
            )
            afterMutation()
        }
    }

    /** 撤销最近一次重命名：把改名为新名称的条目移回原路径，恢复原名与原位置。 */
    fun undoRename(undo: RenameUndo) {
        if (operationJob?.isActive == true) return
        val originalPath = PathUtils.normalize(undo.originalPath)
        val renamedPath = PathUtils.normalize(undo.renamedPath)
        if (originalPath.isEmpty() || originalPath == renamedPath) return
        if (PathUtils.nameOf(originalPath).isEmpty()) return
        val trashBatchId = undo.trashBatchId
        val trashItemId = undo.trashItemId
        operationJob = viewModelScope.launch {
            if (trashBatchId != null && trashItemId != null) {
                val result = try {
                    container.trashManager.rename(trashBatchId, trashItemId, PathUtils.nameOf(originalPath))
                } catch (_: Exception) {
                    null
                }
                if (result?.item == null) {
                    _events.tryEmit(UiEvent.RenameUndoFailed(result?.error ?: ErrorKind.IO_ERROR))
                    return@launch
                }
                _events.tryEmit(UiEvent.RenameUndone(PathUtils.nameOf(originalPath)))
                afterMutation()
                return@launch
            }
            try {
                container.fileSystem.moveTo(renamedPath, originalPath)
            } catch (e: FileOpException) {
                _events.tryEmit(UiEvent.RenameUndoFailed(e.kind))
                return@launch
            } catch (_: Exception) {
                _events.tryEmit(UiEvent.RenameUndoFailed(ErrorKind.IO_ERROR))
                return@launch
            }
            _events.tryEmit(UiEvent.RenameUndone(PathUtils.nameOf(originalPath)))
            afterMutation()
        }
    }

    // ---------- 详情 ----------

    fun showDetailsSelected() {
        val entry = selectedEntries().singleOrNull() ?: return
        showDetails(entry)
    }

    fun showDetails(entry: FileEntry) {
        detailsJob?.cancel()
        _state.update { it.copy(overlay = Overlay.Details(entry = entry, loading = true)) }
        detailsJob = viewModelScope.launch {
            try {
                val info = container.fileSystem.measure(entry.path)
                _state.update { s ->
                    val o = s.overlay
                    if (o is Overlay.Details && o.entry.path == entry.path) {
                        s.copy(overlay = o.copy(size = info, loading = false, error = null))
                    } else {
                        s
                    }
                }
            } catch (e: FileOpException) {
                _state.update { s ->
                    val o = s.overlay
                    if (o is Overlay.Details && o.entry.path == entry.path) {
                        s.copy(overlay = o.copy(loading = false, error = e.kind))
                    } else {
                        s
                    }
                }
            } catch (_: Exception) {
                _state.update { s ->
                    val o = s.overlay
                    if (o is Overlay.Details && o.entry.path == entry.path) {
                        s.copy(overlay = o.copy(loading = false, error = ErrorKind.IO_ERROR))
                    } else {
                        s
                    }
                }
            }
        }
    }

    // ---------- 变更后刷新 ----------

    private fun afterMutation() {
        refreshStats()
        refreshTrashCount()
        indexStale = true
        val s = _state.value
        when (val route = s.route) {
            is Route.Browser -> {
                // 首页/分类的索引保持「过期」标记，等用户回到对应页面时再后台重扫
                loadBrowser(route.dir)
            }
            is Route.Category -> ensureIndex()
            Route.Search -> {
                val query = s.search.query
                if (query.isNotBlank()) {
                    searchJob?.cancel()
                    searchJob = viewModelScope.launch { runSearch(query) }
                }
            }
            Route.Home -> ensureIndex()
            Route.Analysis, is Route.AnalysisList -> ensureIndex()
            Route.Trash -> loadTrash()
        }
    }

    override fun onCleared() {
        cancelOperation = true
        super.onCleared()
    }

    companion object {
        const val ROOT_LABEL = "内部存储"
        const val SEARCH_DEBOUNCE_MS = 250L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { FilesViewModel(container) }
        }
    }
}
