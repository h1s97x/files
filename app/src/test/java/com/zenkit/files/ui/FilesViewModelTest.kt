package com.zenkit.files.ui

import com.zenkit.files.data.AppDependencies
import com.zenkit.files.data.AppearanceStore
import com.zenkit.files.data.FileOpener
import com.zenkit.files.data.OpenResult
import com.zenkit.files.data.PreviewContent
import com.zenkit.files.data.PreviewLoadResult
import com.zenkit.files.data.PreviewLoader
import com.zenkit.files.data.RecentFilesStore
import com.zenkit.files.domain.AnalysisListTarget
import com.zenkit.files.domain.AppearanceSettings
import com.zenkit.files.domain.ArchiveFixtures
import com.zenkit.files.domain.ClipboardMode
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.FakeFileSystem
import com.zenkit.files.domain.FileEntry
import com.zenkit.files.domain.FileKind
import com.zenkit.files.domain.FileManager
import com.zenkit.files.domain.FileSystem
import com.zenkit.files.domain.FontScaleOption
import com.zenkit.files.domain.HomeCategory
import com.zenkit.files.domain.NameError
import com.zenkit.files.domain.PreviewError
import com.zenkit.files.domain.PreviewKind
import com.zenkit.files.domain.RecentFile
import com.zenkit.files.domain.SizeInfo
import com.zenkit.files.domain.SortField
import com.zenkit.files.domain.SortOrder
import com.zenkit.files.domain.SortSpec
import com.zenkit.files.domain.StorageScanner
import com.zenkit.files.domain.ThemeMode
import com.zenkit.files.domain.TrashItem
import com.zenkit.files.domain.TrashManager
import com.zenkit.files.domain.TrashManifestStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.lingala.zip4j.model.enums.EncryptionMethod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

@OptIn(ExperimentalCoroutinesApi::class)
class FilesViewModelTest {

    private class MemAppearanceStore : AppearanceStore {
        var saved: AppearanceSettings = AppearanceSettings.Default
        override fun load(): AppearanceSettings = saved
        override fun save(settings: AppearanceSettings) {
            saved = settings
        }
    }

    private class MemRecentStore : RecentFilesStore {
        var items: List<RecentFile> = emptyList()
        override fun load(): List<RecentFile> = items
        override fun save(items: List<RecentFile>) {
            this.items = items
        }
    }

    private class MemTrashStore : TrashManifestStore {
        var items: List<TrashItem> = emptyList()
        override fun load(): List<TrashItem> = items
        override fun save(items: List<TrashItem>) {
            this.items = items
        }
    }

    private class FakeOpener : FileOpener {
        var result: OpenResult = OpenResult.Opened
        override fun open(entry: FileEntry): OpenResult = result
        override fun installApk(entry: FileEntry): OpenResult = result
    }

    private class FakePreviewLoader : PreviewLoader {
        var handler: suspend (FileEntry) -> PreviewLoadResult = {
            PreviewLoadResult.Loaded(PreviewContent.Text("hello", "UTF-8", false))
        }
        val requests = ArrayList<FileEntry>()
        override suspend fun load(entry: FileEntry): PreviewLoadResult {
            requests += entry
            return handler(entry)
        }
    }

    private class SlowListFileSystem(private val delegate: FakeFileSystem) : FileSystem by delegate {
        var rootListCalls = 0
        override suspend fun list(directory: String): List<FileEntry> {
            if (directory == "/storage") {
                rootListCalls++
                kotlinx.coroutines.delay(100)
            }
            return delegate.list(directory)
        }
    }

    private class SlowMoveFileSystem(private val delegate: FakeFileSystem) : FileSystem by delegate {
        override suspend fun moveTo(source: String, destination: String) {
            if (source == "/storage/a.txt") kotlinx.coroutines.delay(100)
            delegate.moveTo(source, destination)
        }
    }

    private class SlowCopyFileSystem(private val delegate: FakeFileSystem) : FileSystem by delegate {
        override suspend fun copyTo(
            source: String,
            destination: String,
            onProgress: (com.zenkit.files.domain.CopyProgress) -> Unit,
            isCancelled: () -> Boolean,
        ) {
            if (source == "/storage/b.txt") kotlinx.coroutines.delay(100)
            delegate.copyTo(source, destination, onProgress, isCancelled)
        }
    }

    private class FakeDeps(
        fs: FakeFileSystem,
        slowList: Boolean = false,
        slowMove: Boolean = false,
        slowCopy: Boolean = false,
        root: String = "/storage",
    ) : AppDependencies {
        override val storageRoot: String = root
        override val fileSystem: FileSystem = when {
            slowMove -> SlowMoveFileSystem(fs)
            slowCopy -> SlowCopyFileSystem(fs)
            slowList -> SlowListFileSystem(fs)
            else -> fs
        }
        override val fileManager: FileManager = FileManager(fileSystem)
        override val scanner: StorageScanner = StorageScanner(fileSystem)
        override val opener: FakeOpener = FakeOpener()
        override val previewLoader: FakePreviewLoader = FakePreviewLoader()
        override val appearanceStore: MemAppearanceStore = MemAppearanceStore()
        override val recentFilesStore: MemRecentStore = MemRecentStore()
        override val trashManager: TrashManager = TrashManager(fileSystem, "/app/trash", MemTrashStore()) { 1000L }
        override fun hasAccess(): Boolean = true
    }

    private class Harness(val deps: FakeDeps, val fs: FakeFileSystem) {
        val events = ArrayList<UiEvent>()
        val vm = FilesViewModel(deps)
    }

    private fun defaultFs(): FakeFileSystem = FakeFileSystem()
        .dir("/storage")
        .dir("/app/trash")
        .dir("/storage/docs")
        .file("/storage/a.txt")
        .file("/storage/b.txt")

    private fun vmTest(
        fs: FakeFileSystem = defaultFs(),
        slowList: Boolean = false,
        slowMove: Boolean = false,
        slowCopy: Boolean = false,
        root: String = "/storage",
        block: suspend TestScope.(Harness) -> Unit,
    ) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = Harness(FakeDeps(fs, slowList, slowMove, slowCopy, root), fs)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                harness.vm.events.collect { harness.events += it }
            }
            block(harness)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun TestScope.awaitUntil(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            testScheduler.advanceUntilIdle()
            if (condition()) return
            if (System.currentTimeMillis() >= deadline) fail("等待状态超时")
            Thread.sleep(5)
        }
    }

    @Test
    fun navigationPushesAndPopsBackStack() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val s = h.vm.state.value
        assertEquals(Route.Browser("/storage"), s.route)
        assertEquals(2, s.backStack.size)
        assertEquals("/storage", s.browser.dir)
        assertEquals(listOf("a.txt", "b.txt", "docs"), s.browser.entries.map { it.name }.sorted())
        assertFalse(s.browser.loading)
        assertNull(s.browser.error)

        assertTrue(h.vm.back())
        advanceUntilIdle()
        assertEquals(Route.Home, h.vm.state.value.route)
        assertEquals(1, h.vm.state.value.backStack.size)
        assertFalse(h.vm.back())
    }

    @Test
    fun browserRefreshFailureKeepsListAndEmitsLoadFailed() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val before = h.vm.state.value.browser.entries.map { it.path }

        h.fs.unreadableDirs += "/storage"
        h.vm.refreshBrowser()
        advanceUntilIdle()
        val browser = h.vm.state.value.browser
        assertEquals(before, browser.entries.map { it.path })
        assertNull(browser.error)
        assertFalse(browser.loading)
        assertTrue(h.events.contains(UiEvent.LoadFailed(ErrorKind.PERMISSION_DENIED)))

        // 首次进入不可读目录时应显示错误页而不是保留旧列表
        h.fs.dir("/storage/locked")
        h.fs.unreadableDirs += "/storage/locked"
        h.vm.openDirectory("/storage/locked")
        advanceUntilIdle()
        assertEquals("/storage/locked", h.vm.state.value.browser.dir)
        assertEquals(ErrorKind.PERMISSION_DENIED, h.vm.state.value.browser.error)
        assertTrue(h.vm.state.value.browser.entries.isEmpty())
    }

    @Test
    fun selectionAndClipboardLifecycle() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()

        h.vm.selectAll()
        assertEquals(3, h.vm.state.value.selected.size)
        assertTrue(h.vm.state.value.selecting)
        h.vm.toggleSelect("/storage/a.txt")
        assertEquals(2, h.vm.state.value.selected.size)
        assertTrue(h.vm.state.value.selecting)

        h.vm.copySelection()
        val clipboard = assertNotNull(h.vm.state.value.clipboard)
        assertEquals(ClipboardMode.COPY, clipboard.mode)
        assertEquals(2, clipboard.paths.size)
        assertTrue(h.events.contains(UiEvent.ClipboardSet(ClipboardMode.COPY, 2)))
        assertFalse(h.vm.state.value.selecting)
        assertTrue(h.vm.state.value.selected.isEmpty())

        h.vm.clearClipboard()
        assertNull(h.vm.state.value.clipboard)
        assertTrue(h.events.contains(UiEvent.ClipboardCleared))
    }

    @Test
    fun newFolderValidatesClearsIssueAndCreates() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        h.vm.requestNewFolder()
        assertIs<Overlay.NewFolder>(h.vm.state.value.overlay)

        h.vm.submitName("bad/name")
        val invalid = assertIs<Overlay.NewFolder>(h.vm.state.value.overlay)
        assertEquals(NameIssue.Invalid(NameError.INVALID_CHAR), invalid.issue)
        h.vm.clearNameIssue()
        assertNull(assertIs<Overlay.NewFolder>(h.vm.state.value.overlay).issue)

        h.vm.submitName("  newdir  ")
        advanceUntilIdle()
        assertNull(h.vm.state.value.overlay)
        assertTrue(h.fs.exists("/storage/newdir"))
        assertTrue(h.events.contains(UiEvent.Created("newdir")))
        assertTrue(h.vm.state.value.browser.entries.any { it.name == "newdir" })
    }

    @Test
    fun deleteMovesToTrashAndUndoRestores() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val entry = assertNotNull(h.fs.entry("/storage/a.txt"))

        h.vm.requestDelete(entry)
        assertIs<Overlay.DeleteConfirm>(h.vm.state.value.overlay)
        h.vm.confirmDelete()
        awaitUntil { h.events.any { it is UiEvent.Deleted } }

        val deleted = h.events.filterIsInstance<UiEvent.Deleted>().single()
        assertEquals(1, deleted.count)
        val batchId = assertNotNull(deleted.batchId)
        assertFalse(h.fs.exists("/storage/a.txt"))
        assertNull(h.vm.state.value.overlay)
        assertNull(h.vm.state.value.operation)
        assertEquals(1, h.vm.state.value.trashCount)

        h.vm.undoDelete(batchId)
        awaitUntil { h.events.any { it is UiEvent.RestoreFinished } }
        assertEquals(UiEvent.RestoreFinished(1, 0, null), h.events.filterIsInstance<UiEvent.RestoreFinished>().single())
        assertTrue(h.fs.exists("/storage/a.txt"))
        awaitUntil { h.vm.state.value.trashCount == 0 }
        assertEquals(0, h.vm.state.value.trashCount)
    }

    @Test
    fun trashScreenLoadsRestoresAndClears() = vmTest(fs = defaultFs().file("/storage/c.txt")) { h ->
        advanceUntilIdle()
        h.deps.trashManager.moveToTrash(listOf("/storage/a.txt", "/storage/b.txt"))
        h.vm.refreshHome()
        advanceUntilIdle()
        assertEquals(2, h.vm.state.value.trashCount)

        h.vm.openTrash()
        awaitUntil {
            val s = h.vm.state.value
            s.route == Route.Trash && !s.trash.loading && s.trash.items.size == 2 && s.trash.error == null
        }
        val items = h.vm.state.value.trash.items
        assertEquals(setOf("/storage/a.txt", "/storage/b.txt"), items.map { it.originalPath }.toSet())

        h.vm.restoreTrashItem(items.first { it.originalPath == "/storage/a.txt" })
        awaitUntil { h.events.any { it is UiEvent.RestoreFinished } }
        assertEquals(UiEvent.RestoreFinished(1, 0, null), h.events.filterIsInstance<UiEvent.RestoreFinished>().single())
        assertTrue(h.fs.exists("/storage/a.txt"))
        awaitUntil { h.vm.state.value.trash.items.size == 1 }

        h.vm.restoreAllTrash()
        awaitUntil { h.events.count { it is UiEvent.RestoreFinished } == 2 }
        assertTrue(h.fs.exists("/storage/b.txt"))
        awaitUntil { h.vm.state.value.trash.items.isEmpty() && h.vm.state.value.trashCount == 0 }

        h.deps.trashManager.moveToTrash(listOf("/storage/a.txt", "/storage/b.txt"))
        h.vm.refreshTrash()
        awaitUntil { h.vm.state.value.trash.items.size == 2 && !h.vm.state.value.trash.loading }

        h.vm.requestClearTrash()
        assertEquals(Overlay.ClearTrashConfirm(2), h.vm.state.value.overlay)
        h.vm.confirmClearTrash()
        awaitUntil { h.events.any { it is UiEvent.TrashCleared } }
        assertEquals(UiEvent.TrashCleared(2), h.events.filterIsInstance<UiEvent.TrashCleared>().single())
        assertNull(h.vm.state.value.overlay)
        awaitUntil { h.vm.state.value.trash.items.isEmpty() && h.vm.state.value.trashCount == 0 }
        assertFalse(h.fs.exists("/storage/a.txt"))
        assertFalse(h.fs.exists("/storage/b.txt"))
        assertTrue(h.fs.exists("/storage/c.txt"))
    }

    @Test
    fun searchDebouncesAndReturnsResults() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openSearch()
        advanceUntilIdle()
        assertEquals(Route.Search, h.vm.state.value.route)

        h.vm.setSearchQuery("a")
        advanceTimeBy(249)
        assertFalse(h.vm.state.value.search.ran)
        assertTrue(h.vm.state.value.search.results.isEmpty())

        advanceTimeBy(2)
        advanceUntilIdle()
        val search = h.vm.state.value.search
        assertTrue(search.ran)
        assertFalse(search.searching)
        assertEquals(listOf("/storage/a.txt"), search.results.map { it.path })

        h.vm.setSearchQuery("")
        advanceUntilIdle()
        val cleared = h.vm.state.value.search
        assertFalse(cleared.ran)
        assertTrue(cleared.results.isEmpty())
    }

    @Test
    fun appearanceSettingsPersist() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openAppearance()
        assertEquals(Overlay.Appearance, h.vm.state.value.overlay)

        h.vm.setThemeMode(ThemeMode.DARK)
        h.vm.setFontScale(FontScaleOption.LARGE)
        assertEquals(ThemeMode.DARK, h.vm.appearance.value.themeMode)
        assertEquals(FontScaleOption.LARGE, h.vm.appearance.value.fontScale)
        assertEquals(AppearanceSettings(ThemeMode.DARK, FontScaleOption.LARGE), h.deps.appearanceStore.saved)

        h.vm.dismissOverlay()
        assertNull(h.vm.state.value.overlay)
    }

    @Test
    fun openArchiveMissingFileShowsNotFound() = vmTest { h ->
        advanceUntilIdle()
        val entry = FileEntry("/storage/not-there.zip", "not-there.zip", isDirectory = false)
        h.vm.openArchive(entry)
        val overlay = assertIs<Overlay.Archive>(h.vm.state.value.overlay)
        assertFalse(overlay.loading)
        assertEquals(ErrorKind.NOT_FOUND, overlay.error)
    }

    @Test
    fun concurrentRefreshAccessDoesNotRestartRunningScan() = vmTest(slowList = true) { h ->
        h.vm.refreshAccess()
        h.vm.refreshAccess()
        advanceUntilIdle()
        val state = h.vm.state.value
        assertTrue(state.hasAccess)
        assertTrue(state.home.indexReady)
        assertFalse(state.home.scanning)
        assertEquals(1, (h.deps.fileSystem as SlowListFileSystem).rootListCalls)
    }

    @Test
    fun openEntryFromDetailsKeepsArchiveOverlayAndOpensOtherFiles() = vmTest { h ->
        advanceUntilIdle()
        val zip = java.io.File.createTempFile("sample", ".zip")
        try {
            java.util.zip.ZipOutputStream(zip.outputStream()).use { out ->
                out.putNextEntry(java.util.zip.ZipEntry("docs/hello.txt"))
                out.write("hello".toByteArray())
                out.closeEntry()
            }
            val zipEntry = FileEntry(zip.absolutePath, zip.name, isDirectory = false, size = zip.length())
            h.vm.showDetails(zipEntry)
            assertIs<Overlay.Details>(h.vm.state.value.overlay)
            advanceUntilIdle()

            h.vm.openEntryFromDetails(zipEntry)
            awaitUntil {
                val overlay = h.vm.state.value.overlay
                overlay is Overlay.Archive && !overlay.loading && overlay.listing != null && overlay.error == null
            }
            val archive = assertIs<Overlay.Archive>(h.vm.state.value.overlay)
            assertEquals(listOf("docs/hello.txt"), archive.listing?.entries?.map { it.name })

            h.vm.dismissOverlay()
            assertNull(h.vm.state.value.overlay)

            h.fs.file("/storage/doc.pdf")
            val doc = FileEntry("/storage/doc.pdf", "doc.pdf", isDirectory = false, size = 1L)
            h.vm.showDetails(doc)
            advanceUntilIdle()
            h.vm.openEntryFromDetails(doc)
            advanceUntilIdle()
            assertNull(h.vm.state.value.overlay)
            assertEquals("/storage/doc.pdf", h.vm.state.value.recent.firstOrNull()?.path)
        } finally {
            zip.delete()
        }
    }

    @Test
    fun renameValidatesConflictAndSameName() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val entry = assertNotNull(h.fs.entry("/storage/b.txt"))

        h.vm.requestRename(entry)
        h.vm.submitName("bad/name")
        assertEquals(
            NameIssue.Invalid(NameError.INVALID_CHAR),
            assertIs<Overlay.Rename>(h.vm.state.value.overlay).issue,
        )
        h.vm.clearNameIssue()
        assertNull(assertIs<Overlay.Rename>(h.vm.state.value.overlay).issue)

        h.vm.submitName("b.txt")
        assertNull(h.vm.state.value.overlay)
        assertTrue(h.events.none { it is UiEvent.Renamed })

        h.vm.requestRename(entry)
        h.vm.submitName("a.txt")
        advanceUntilIdle()
        val conflict = assertIs<Overlay.Rename>(h.vm.state.value.overlay)
        assertEquals(NameIssue.Failed(ErrorKind.ALREADY_EXISTS), conflict.issue)

        h.vm.submitName("  c.txt  ")
        advanceUntilIdle()
        assertNull(h.vm.state.value.overlay)
        val renamed = h.events.filterIsInstance<UiEvent.Renamed>().single()
        assertEquals("c.txt", renamed.name)
        assertEquals(RenameUndo("/storage/b.txt", "/storage/c.txt"), renamed.undo)
        assertTrue(h.fs.exists("/storage/c.txt"))
        assertFalse(h.fs.exists("/storage/b.txt"))
    }

    @Test
    fun undoRenameRestoresOriginalNameAndRefreshesBrowser() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val entry = assertNotNull(h.fs.entry("/storage/b.txt"))
        h.vm.requestRename(entry)
        h.vm.submitName("renamed.txt")
        awaitUntil { h.events.any { it is UiEvent.Renamed } }
        val undo = assertNotNull(h.events.filterIsInstance<UiEvent.Renamed>().single().undo)
        assertEquals(RenameUndo("/storage/b.txt", "/storage/renamed.txt"), undo)
        assertTrue(h.fs.exists("/storage/renamed.txt"))

        h.vm.undoRename(undo)
        awaitUntil { h.events.any { it is UiEvent.RenameUndone } }
        assertEquals(UiEvent.RenameUndone("b.txt"), h.events.filterIsInstance<UiEvent.RenameUndone>().single())
        assertTrue(h.fs.exists("/storage/b.txt"))
        assertFalse(h.fs.exists("/storage/renamed.txt"))
        awaitUntil {
            val names = h.vm.state.value.browser.entries.map { it.name }
            "b.txt" in names && "renamed.txt" !in names
        }
    }

    @Test
    fun undoRenameRestoresRenamedFolder() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val folder = assertNotNull(h.fs.entry("/storage/docs"))
        h.vm.requestRename(folder)
        h.vm.submitName("papers")
        awaitUntil { h.events.any { it is UiEvent.Renamed } }
        val undo = assertNotNull(h.events.filterIsInstance<UiEvent.Renamed>().single().undo)
        assertTrue(h.fs.exists("/storage/papers"))

        h.vm.undoRename(undo)
        awaitUntil { h.events.any { it is UiEvent.RenameUndone } }
        val restored = assertNotNull(h.fs.entry("/storage/docs"))
        assertTrue(restored.isDirectory)
        assertFalse(h.fs.exists("/storage/papers"))
    }

    @Test
    fun undoRenameReportsConflictAndMissingSource() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val entry = assertNotNull(h.fs.entry("/storage/b.txt"))
        h.vm.requestRename(entry)
        h.vm.submitName("c.txt")
        awaitUntil { h.events.any { it is UiEvent.Renamed } }
        val undo = assertNotNull(h.events.filterIsInstance<UiEvent.Renamed>().single().undo)

        h.vm.undoRename(RenameUndo("/storage/b.txt", "/storage/b.txt"))
        advanceUntilIdle()
        assertTrue(h.events.none { it is UiEvent.RenameUndone || it is UiEvent.RenameUndoFailed })

        h.fs.file("/storage/b.txt")
        h.vm.undoRename(undo)
        awaitUntil { h.events.count { it is UiEvent.RenameUndoFailed } == 1 }
        assertEquals(
            UiEvent.RenameUndoFailed(ErrorKind.ALREADY_EXISTS),
            h.events.filterIsInstance<UiEvent.RenameUndoFailed>().single(),
        )
        assertTrue(h.fs.exists("/storage/c.txt"))
        assertTrue(h.fs.exists("/storage/b.txt"))

        h.fs.delete("/storage/c.txt")
        h.vm.undoRename(undo)
        awaitUntil { h.events.count { it is UiEvent.RenameUndoFailed } == 2 }
        assertEquals(
            UiEvent.RenameUndoFailed(ErrorKind.NOT_FOUND),
            h.events.filterIsInstance<UiEvent.RenameUndoFailed>().last(),
        )
        assertFalse(h.fs.exists("/storage/c.txt"))
    }

    @Test
    fun categoryScreenShowsFilteredEntriesAndRefreshes() = vmTest(fs = defaultFs().file("/storage/pic.jpg")) { h ->
        advanceUntilIdle()
        h.vm.refreshAccess()
        advanceUntilIdle()
        h.vm.openCategory(HomeCategory.IMAGES)
        awaitUntil {
            val s = h.vm.state.value
            s.route == Route.Category(HomeCategory.IMAGES) &&
                !s.category.loading && !s.category.scanning && s.category.indexReady &&
                s.category.entries.map { it.name } == listOf("pic.jpg")
        }

        h.fs.file("/storage/pic2.png")
        h.vm.refreshCategory()
        awaitUntil {
            h.vm.state.value.category.entries.map { it.name }.sorted() == listOf("pic.jpg", "pic2.png")
        }
        assertEquals(true, h.vm.state.value.category.indexReady)
    }

    @Test
    fun detailsComputesSizeAndReportsMissingFile() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val entry = assertNotNull(h.fs.entry("/storage/a.txt"))
        h.vm.showDetails(entry)
        awaitUntil {
            val overlay = h.vm.state.value.overlay
            overlay is Overlay.Details && !overlay.loading && overlay.size != null && overlay.error == null
        }
        assertEquals(SizeInfo(1L, 1, 0), assertIs<Overlay.Details>(h.vm.state.value.overlay).size)

        val missing = FileEntry("/storage/ghost.txt", "ghost.txt", isDirectory = false)
        h.vm.showDetails(missing)
        awaitUntil {
            val overlay = h.vm.state.value.overlay
            overlay is Overlay.Details && !overlay.loading && overlay.error == ErrorKind.NOT_FOUND
        }
        assertNull(assertIs<Overlay.Details>(h.vm.state.value.overlay).size)
    }

    @Test
    fun confirmDeleteWaitsWhileOperationRunning() = vmTest(slowCopy = true) { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val entry = assertNotNull(h.fs.entry("/storage/a.txt"))
        h.vm.requestDelete(entry)
        assertIs<Overlay.DeleteConfirm>(h.vm.state.value.overlay)

        h.vm.copyPaths(listOf("/storage/a.txt", "/storage/b.txt"), ClipboardMode.COPY)
        h.vm.paste("/storage/docs")
        runCurrent()
        h.vm.confirmDelete()
        // 粘贴进行中：确认框保持打开，文件不被删除
        assertIs<Overlay.DeleteConfirm>(h.vm.state.value.overlay)
        assertTrue(h.fs.exists("/storage/a.txt"))

        advanceUntilIdle()
        awaitUntil { h.events.any { it is UiEvent.PasteFinished } }
        assertTrue(h.fs.exists("/storage/a.txt"))

        h.vm.confirmDelete()
        awaitUntil { h.events.any { it is UiEvent.Deleted } }
        advanceUntilIdle()
        assertNull(h.vm.state.value.overlay)
        assertFalse(h.fs.exists("/storage/a.txt"))
    }

    @Test
    fun repeatedUndoDeleteAndRestoreRunOnce() = vmTest(fs = defaultFs().file("/storage/c.txt")) { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val entry = assertNotNull(h.fs.entry("/storage/a.txt"))
        h.vm.requestDelete(entry)
        h.vm.confirmDelete()
        awaitUntil { h.events.any { it is UiEvent.Deleted } }
        val batchId = assertNotNull(h.events.filterIsInstance<UiEvent.Deleted>().single().batchId)

        h.vm.undoDelete(batchId)
        h.vm.undoDelete(batchId)
        advanceUntilIdle()
        assertEquals(1, h.events.count { it is UiEvent.RestoreFinished })
        assertTrue(h.fs.exists("/storage/a.txt"))

        h.deps.trashManager.moveToTrash(listOf("/storage/a.txt", "/storage/b.txt"))
        h.vm.openTrash()
        awaitUntil { h.vm.state.value.route == Route.Trash && h.vm.state.value.trash.items.size == 2 && !h.vm.state.value.trash.loading }
        val item = h.vm.state.value.trash.items.first { it.originalPath == "/storage/a.txt" }
        h.vm.restoreTrashItem(item)
        h.vm.restoreTrashItem(item)
        advanceUntilIdle()
        assertEquals(2, h.events.count { it is UiEvent.RestoreFinished })
        assertTrue(h.fs.exists("/storage/a.txt"))
        awaitUntil { h.vm.state.value.trash.items.size == 1 && !h.vm.state.value.trash.loading }
        // 操作进行中时其他复合操作（恢复 / 清空）同样被拒绝
        h.vm.restoreAllTrash()
        h.vm.restoreAllTrash()
        advanceUntilIdle()
        assertEquals(3, h.events.count { it is UiEvent.RestoreFinished })
        assertTrue(h.fs.exists("/storage/b.txt"))
        awaitUntil { h.vm.state.value.trash.items.isEmpty() && !h.vm.state.value.trash.loading && h.vm.state.value.trashCount == 0 }
    }

    @Test
    fun cancelledCutPasteKeepsUnfinishedItemsInClipboard() = vmTest(slowMove = true) { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        h.vm.copyPaths(listOf("/storage/a.txt", "/storage/b.txt"), ClipboardMode.CUT)
        h.vm.openDirectory("/storage/docs")
        advanceUntilIdle()

        h.vm.paste("/storage/docs")
        runCurrent()
        h.vm.cancelOperation()
        advanceUntilIdle()
        awaitUntil { h.events.any { it is UiEvent.PasteFinished } }

        assertEquals(
            UiEvent.PasteFinished(
                mode = ClipboardMode.CUT,
                succeeded = 1,
                skipped = 0,
                failed = 0,
                firstError = null,
                cancelled = true,
            ),
            h.events.filterIsInstance<UiEvent.PasteFinished>().single(),
        )
        assertTrue(h.fs.exists("/storage/docs/a.txt"))
        assertFalse(h.fs.exists("/storage/a.txt"))
        assertTrue(h.fs.exists("/storage/b.txt"))
        assertEquals(ClipboardMode.CUT, h.vm.state.value.clipboard?.mode)
        assertEquals(listOf("/storage/b.txt"), h.vm.state.value.clipboard?.paths)
        assertNull(h.vm.state.value.operation)
    }

    @Test
    fun cancelledCopyPasteKeepsOnlyUnfinishedItemsInClipboard() = vmTest(slowCopy = true) { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        h.vm.copyPaths(listOf("/storage/a.txt", "/storage/b.txt"), ClipboardMode.COPY)
        h.vm.openDirectory("/storage/docs")
        advanceUntilIdle()

        h.vm.paste("/storage/docs")
        runCurrent()
        h.vm.cancelOperation()
        advanceUntilIdle()
        awaitUntil { h.events.any { it is UiEvent.PasteFinished } }

        assertEquals(
            UiEvent.PasteFinished(
                mode = ClipboardMode.COPY,
                succeeded = 1,
                skipped = 0,
                failed = 0,
                firstError = null,
                cancelled = true,
            ),
            h.events.filterIsInstance<UiEvent.PasteFinished>().single(),
        )
        assertTrue(h.fs.exists("/storage/docs/a.txt"))
        assertTrue(h.fs.exists("/storage/b.txt"))
        assertFalse(h.fs.exists("/storage/docs/b.txt"))
        assertEquals(ClipboardMode.COPY, h.vm.state.value.clipboard?.mode)
        assertEquals(listOf("/storage/b.txt"), h.vm.state.value.clipboard?.paths)
        assertNull(h.vm.state.value.operation)
    }

    @Test
    fun pasteCopiesAndClearsClipboardOnSuccess() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        h.vm.copyPaths(listOf("/storage/a.txt"), ClipboardMode.COPY)
        assertEquals(ClipboardMode.COPY, h.vm.state.value.clipboard?.mode)

        h.vm.openDirectory("/storage/docs")
        advanceUntilIdle()
        h.vm.paste("/storage/docs")
        awaitUntil { h.events.any { it is UiEvent.PasteFinished } }

        assertEquals(
            UiEvent.PasteFinished(
                mode = ClipboardMode.COPY,
                succeeded = 1,
                skipped = 0,
                failed = 0,
                firstError = null,
                cancelled = false,
            ),
            h.events.filterIsInstance<UiEvent.PasteFinished>().single(),
        )
        assertTrue(h.fs.exists("/storage/docs/a.txt"))
        assertNull(h.vm.state.value.clipboard)
        assertNull(h.vm.state.value.operation)
    }

    @Test
    fun openEntryHandlesOpenerResultsAndMissingRecent() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        h.fs.file("/storage/doc.pdf")
        val doc = assertNotNull(h.fs.entry("/storage/doc.pdf"))

        h.deps.opener.result = OpenResult.NoHandler
        h.vm.openEntry(doc)
        assertTrue(h.events.contains(UiEvent.NoHandler))
        assertTrue(h.vm.state.value.recent.isEmpty())

        h.deps.opener.result = OpenResult.Failed(ErrorKind.PERMISSION_DENIED)
        h.vm.openEntry(doc)
        assertTrue(h.events.contains(UiEvent.OpenFailed(ErrorKind.PERMISSION_DENIED)))

        h.deps.opener.result = OpenResult.Opened
        h.vm.openEntry(doc)
        assertEquals("/storage/doc.pdf", h.vm.state.value.recent.firstOrNull()?.path)
        assertEquals(listOf("/storage/doc.pdf"), h.deps.recentFilesStore.items.map { it.path })

        // APK 安装授权跳转同样记录最近打开
        h.fs.file("/storage/app.apk")
        h.deps.opener.result = OpenResult.InstallPermissionRequired
        h.vm.openEntry(assertNotNull(h.fs.entry("/storage/app.apk")))
        assertTrue(h.events.contains(UiEvent.InstallPermissionRequired))
        assertEquals("/storage/app.apk", h.vm.state.value.recent.firstOrNull()?.path)

        // 最近文件已失效时移除记录并提示 NOT_FOUND
        h.vm.openRecent(RecentFile("/storage/gone.txt", "gone.txt", 1L))
        assertTrue(h.events.contains(UiEvent.OpenFailed(ErrorKind.NOT_FOUND)))
        assertTrue(h.vm.state.value.recent.none { it.path == "/storage/gone.txt" })
        assertTrue(h.deps.recentFilesStore.items.none { it.path == "/storage/gone.txt" })

        h.vm.clearRecent()
        assertTrue(h.vm.state.value.recent.isEmpty())
        assertTrue(h.deps.recentFilesStore.items.isEmpty())
    }

    @Test
    fun browserSearchToggleAndSortState() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()

        h.vm.setBrowserQuery("a")
        h.vm.toggleBrowserSearch()
        assertTrue(h.vm.state.value.browser.searchMode)
        assertEquals("a", h.vm.state.value.browser.query)

        h.vm.toggleBrowserSearch()
        assertFalse(h.vm.state.value.browser.searchMode)
        assertEquals("", h.vm.state.value.browser.query)

        h.vm.setBrowserQuery("x")
        h.vm.clearBrowserQuery()
        assertEquals("", h.vm.state.value.browser.query)

        h.vm.setSort(SortSpec(SortField.TIME, SortOrder.DESC))
        assertEquals(SortSpec(SortField.TIME, SortOrder.DESC), h.vm.state.value.sort)
    }

    @Test
    fun deletePartialFailureEmitsPartialAndUndoRestoresMoved() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        h.fs.failMove["/storage/b.txt"] = ErrorKind.PERMISSION_DENIED
        h.vm.toggleSelect("/storage/a.txt")
        h.vm.toggleSelect("/storage/b.txt")
        h.vm.requestDeleteSelected()
        assertIs<Overlay.DeleteConfirm>(h.vm.state.value.overlay)

        h.vm.confirmDelete()
        awaitUntil { h.events.any { it is UiEvent.DeletePartial } }
        val partial = h.events.filterIsInstance<UiEvent.DeletePartial>().single()
        assertEquals(1, partial.succeeded)
        assertEquals(1, partial.failed)
        assertEquals(ErrorKind.PERMISSION_DENIED, partial.firstError)
        val batchId = assertNotNull(partial.batchId)
        advanceUntilIdle()
        assertFalse(h.fs.exists("/storage/a.txt"))
        assertTrue(h.fs.exists("/storage/b.txt"))
        assertFalse(h.vm.state.value.selecting)
        assertTrue(h.vm.state.value.selected.isEmpty())

        h.vm.undoDelete(batchId)
        awaitUntil { h.events.any { it is UiEvent.RestoreFinished } }
        advanceUntilIdle()
        assertTrue(h.fs.exists("/storage/a.txt"))
        assertEquals(0, h.vm.state.value.trashCount)
    }

    @Test
    fun clearTrashWithoutItemsIsIgnored() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openTrash()
        awaitUntil { h.vm.state.value.route == Route.Trash && !h.vm.state.value.trash.loading }
        assertTrue(h.vm.state.value.trash.items.isEmpty())
        h.vm.requestClearTrash()
        assertNull(h.vm.state.value.overlay)
        h.vm.confirmClearTrash()
        advanceUntilIdle()
        assertTrue(h.events.none { it is UiEvent.TrashCleared })
    }

    @Test
    fun openEntryPreviewsTextRecordsRecentAndHandlesFailure() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        val entry = assertNotNull(h.fs.entry("/storage/a.txt"))

        h.vm.openEntry(entry)
        awaitUntil {
            val overlay = h.vm.state.value.overlay
            overlay is Overlay.Preview && !overlay.loading && overlay.content != null && overlay.error == null
        }
        val overlay = assertIs<Overlay.Preview>(h.vm.state.value.overlay)
        assertEquals("/storage/a.txt", overlay.entry.path)
        assertEquals(PreviewKind.TEXT, overlay.kind)
        val content = assertIs<PreviewContent.Text>(overlay.content)
        assertEquals("hello", content.text)
        assertEquals("UTF-8", content.encoding)
        assertEquals(listOf("/storage/a.txt"), h.deps.previewLoader.requests.map { it.path })
        assertEquals("/storage/a.txt", h.vm.state.value.recent.firstOrNull()?.path)

        // 详情里的「预览」入口同样走内置预览
        h.vm.showDetails(entry)
        advanceUntilIdle()
        h.vm.openEntryFromDetails(entry)
        awaitUntil {
            val current = h.vm.state.value.overlay
            current is Overlay.Preview && !current.loading && current.content != null
        }
        h.vm.dismissOverlay()
        assertNull(h.vm.state.value.overlay)

        // 解码失败展示错误态，不新增最近记录
        h.deps.previewLoader.handler = { PreviewLoadResult.Failed(PreviewError.BINARY) }
        h.fs.file("/storage/bin.txt")
        h.vm.openEntry(assertNotNull(h.fs.entry("/storage/bin.txt")))
        awaitUntil {
            val current = h.vm.state.value.overlay
            current is Overlay.Preview && !current.loading && current.error != null
        }
        val failed = assertIs<Overlay.Preview>(h.vm.state.value.overlay)
        assertEquals(PreviewError.BINARY, failed.error)
        assertNull(failed.content)
        assertEquals("/storage/a.txt", h.vm.state.value.recent.firstOrNull()?.path)

        // 加载器抛异常时映射为 IO_ERROR
        h.deps.previewLoader.handler = { error("boom") }
        h.fs.file("/storage/err.txt")
        h.vm.openEntry(assertNotNull(h.fs.entry("/storage/err.txt")))
        awaitUntil {
            val current = h.vm.state.value.overlay
            current is Overlay.Preview && !current.loading && current.error == PreviewError.IO_ERROR
        }
        h.vm.dismissOverlay()
        assertNull(h.vm.state.value.overlay)
    }

    @Test
    fun openEntryPreviewsImageAndSupportsExternalFallback() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        h.fs.file("/storage/photo.png")
        h.deps.previewLoader.handler = {
            PreviewLoadResult.Loaded(PreviewContent.Image(bitmap = null, width = 10, height = 20))
        }
        h.vm.openEntry(assertNotNull(h.fs.entry("/storage/photo.png")))
        awaitUntil {
            val overlay = h.vm.state.value.overlay
            overlay is Overlay.Preview && !overlay.loading && overlay.content != null
        }
        val overlay = assertIs<Overlay.Preview>(h.vm.state.value.overlay)
        assertEquals(PreviewKind.IMAGE, overlay.kind)
        val image = assertIs<PreviewContent.Image>(overlay.content)
        assertEquals(10, image.width)
        assertEquals(20, image.height)

        h.deps.opener.result = OpenResult.NoHandler
        h.vm.openPreviewExternally()
        assertNull(h.vm.state.value.overlay)
        assertTrue(h.events.contains(UiEvent.NoHandler))
        assertEquals(listOf("/storage/photo.png"), h.deps.previewLoader.requests.map { it.path })
    }

    @Test
    fun previewMissingFileAndUnsupportedEntryAreHandled() = vmTest { h ->
        advanceUntilIdle()
        val missing = FileEntry("/storage/missing.txt", "missing.txt", isDirectory = false)
        h.vm.openPreview(missing)
        awaitUntil {
            val overlay = h.vm.state.value.overlay
            overlay is Overlay.Preview && !overlay.loading
        }
        val overlay = assertIs<Overlay.Preview>(h.vm.state.value.overlay)
        assertEquals(PreviewError.NOT_FOUND, overlay.error)
        assertTrue(h.deps.previewLoader.requests.isEmpty())
        h.vm.dismissOverlay()
        assertNull(h.vm.state.value.overlay)

        // 不可预览类型走系统打开，不产生预览弹窗
        h.fs.file("/storage/doc.pdf")
        h.deps.opener.result = OpenResult.Opened
        h.vm.openPreview(assertNotNull(h.fs.entry("/storage/doc.pdf")))
        assertNull(h.vm.state.value.overlay)
        assertEquals("/storage/doc.pdf", h.vm.state.value.recent.firstOrNull()?.path)
    }

    @Test
    fun extractArchiveCreatesUniqueFolderAndEmitsSummary() = vmTest { h ->
        advanceUntilIdle()
        val dir = java.nio.file.Files.createTempDirectory("zenkit-extract").toFile()
        try {
            val zip = java.io.File(dir, "bundle.zip")
            java.util.zip.ZipOutputStream(zip.outputStream()).use { out ->
                out.putNextEntry(java.util.zip.ZipEntry("a.txt"))
                out.write("hello".toByteArray())
                out.closeEntry()
            }
            java.io.File(dir, "bundle").mkdirs()
            h.vm.openArchive(FileEntry(zip.absolutePath, zip.name, isDirectory = false))
            awaitUntil {
                val overlay = h.vm.state.value.overlay
                overlay is Overlay.Archive && !overlay.loading && overlay.listing != null
            }
            h.vm.extractArchive()
            awaitUntil { h.events.any { it is UiEvent.Extracted } }
            val extracted = h.events.filterIsInstance<UiEvent.Extracted>().single()
            assertEquals("bundle (1)", extracted.folderName)
            assertEquals(1, extracted.summary.extractedFiles)
            assertTrue(java.io.File(dir, "bundle (1)/a.txt").exists())
            assertNull(h.vm.state.value.overlay)
            assertNull(h.vm.state.value.operation)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun extractArchiveStripsSplitPartSuffixForFolderName() = vmTest { h ->
        advanceUntilIdle()
        val dir = java.nio.file.Files.createTempDirectory("zenkit-extract-split").toFile()
        try {
            val zip = java.io.File(dir, "bundle.zip")
            java.util.zip.ZipOutputStream(zip.outputStream()).use { out ->
                out.putNextEntry(java.util.zip.ZipEntry("a.txt"))
                out.write("split-hello".toByteArray())
                out.closeEntry()
            }
            val bytes = zip.readBytes()
            zip.delete()
            val half = bytes.size / 2
            java.io.File(dir, "bundle.zip.001").writeBytes(bytes.copyOfRange(0, half))
            val part = java.io.File(dir, "bundle.zip.002").apply { writeBytes(bytes.copyOfRange(half, bytes.size)) }
            h.vm.openArchive(FileEntry(part.absolutePath, part.name, isDirectory = false))
            awaitUntil {
                val overlay = h.vm.state.value.overlay
                overlay is Overlay.Archive && !overlay.loading && overlay.listing != null
            }
            val overlay = assertIs<Overlay.Archive>(h.vm.state.value.overlay)
            assertEquals(com.zenkit.files.domain.ArchiveFormat.ZIP, overlay.listing?.format)
            h.vm.extractArchive()
            awaitUntil { h.events.any { it is UiEvent.Extracted } }
            val extracted = h.events.filterIsInstance<UiEvent.Extracted>().single()
            assertEquals("bundle", extracted.folderName)
            assertEquals(1, extracted.summary.extractedFiles)
            assertEquals("split-hello", java.io.File(dir, "bundle/a.txt").readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun cancelExtractArchiveDeletesFolderAndEmitsCancelled() = vmTest { h ->
        advanceUntilIdle()
        val dir = java.nio.file.Files.createTempDirectory("zenkit-extract-cancel").toFile()
        try {
            val payload = ByteArray(4 * 1024 * 1024)
            java.util.Random(11).nextBytes(payload)
            val payloadFile = java.io.File(dir, "big.bin").apply { writeBytes(payload) }
            val zip = java.io.File(dir, "bundle.zip")
            com.zenkit.files.domain.ZipArchive.compress(listOf(payloadFile.path), zip.path)
            payloadFile.delete()
            h.vm.openArchive(FileEntry(zip.absolutePath, zip.name, isDirectory = false))
            awaitUntil {
                val overlay = h.vm.state.value.overlay
                overlay is Overlay.Archive && !overlay.loading && overlay.listing != null
            }
            h.vm.extractArchive()
            runCurrent()
            h.vm.cancelOperation()
            awaitUntil { h.events.any { it is UiEvent.ExtractCancelled } }
            assertFalse(java.io.File(dir, "bundle").exists())
            assertNull(h.vm.state.value.operation)
            assertTrue(h.events.none { it is UiEvent.Extracted || it is UiEvent.ExtractFailed })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun cancelCompressEmitsCancelledAndDeletesTemp() {
        val dir = java.nio.file.Files.createTempDirectory("zenkit-compress-cancel").toFile()
        val root = com.zenkit.files.domain.PathUtils.normalize(dir.absolutePath)
        try {
            val bytes = ByteArray(4 * 1024 * 1024)
            java.util.Random(13).nextBytes(bytes)
            java.io.File(dir, "big.bin").writeBytes(bytes)
            val fake = FakeFileSystem().dir(root).file("$root/big.bin", size = bytes.size.toLong())
            vmTest(fs = fake, root = root) { h ->
                advanceUntilIdle()
                h.vm.openRoot()
                awaitUntil { !h.vm.state.value.browser.loading && h.vm.state.value.browser.entries.isNotEmpty() }
                h.vm.toggleSelect("$root/big.bin")
                h.vm.requestCompressSelected()
                h.vm.submitName("bundle")
                runCurrent()
                h.vm.cancelOperation()
                awaitUntil { h.events.any { it is UiEvent.CompressCancelled } }
                assertFalse(java.io.File(dir, "bundle.zip").exists())
                assertFalse(java.io.File(dir, "bundle.zip.part").exists())
                assertNull(h.vm.state.value.operation)
                assertTrue(h.events.none { it is UiEvent.Compressed || it is UiEvent.CompressFailed })
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun trashRenameUpdatesManifestAndUndoRestoresOriginalName() = vmTest { h ->
        advanceUntilIdle()
        h.deps.trashManager.moveToTrash(listOf("/storage/a.txt"))
        h.vm.openTrash()
        awaitUntil {
            val s = h.vm.state.value
            s.route == Route.Trash && !s.trash.loading && s.trash.items.size == 1
        }
        val item = h.vm.state.value.trash.items.single()
        assertEquals("/storage/a.txt", item.originalPath)

        h.vm.requestTrashRename(item)
        val overlay = assertIs<Overlay.TrashRename>(h.vm.state.value.overlay)
        assertEquals(item, overlay.item)
        h.vm.submitName("bad/name")
        assertEquals(
            NameIssue.Invalid(NameError.INVALID_CHAR),
            assertIs<Overlay.TrashRename>(h.vm.state.value.overlay).issue,
        )
        h.vm.clearNameIssue()
        assertNull(assertIs<Overlay.TrashRename>(h.vm.state.value.overlay).issue)

        h.vm.submitName("  renamed.txt  ")
        awaitUntil { h.events.any { it is UiEvent.Renamed } }
        val renamed = h.events.filterIsInstance<UiEvent.Renamed>().single()
        assertEquals("renamed.txt", renamed.name)
        assertEquals("/storage/a.txt", renamed.undo?.originalPath)
        assertEquals("/storage/renamed.txt", renamed.undo?.renamedPath)
        assertEquals(item.batchId, renamed.undo?.trashBatchId)
        assertEquals(item.id, renamed.undo?.trashItemId)
        assertNull(h.vm.state.value.overlay)
        awaitUntil {
            val trash = h.vm.state.value.trash
            !trash.loading && trash.items.singleOrNull()?.originalPath == "/storage/renamed.txt"
        }
        assertFalse(h.fs.exists("/storage/a.txt"))
        assertFalse(h.fs.exists("/storage/renamed.txt"))

        val undo = assertNotNull(renamed.undo)
        h.vm.undoRename(undo)
        awaitUntil { h.events.any { it is UiEvent.RenameUndone } }
        assertEquals(UiEvent.RenameUndone("a.txt"), h.events.filterIsInstance<UiEvent.RenameUndone>().single())
        awaitUntil {
            val trash = h.vm.state.value.trash
            !trash.loading && trash.items.singleOrNull()?.originalPath == "/storage/a.txt"
        }
        assertFalse(h.fs.exists("/storage/a.txt"))

        h.vm.restoreTrashItem(h.vm.state.value.trash.items.single())
        awaitUntil { h.events.any { it is UiEvent.RestoreFinished } }
        assertTrue(h.fs.exists("/storage/a.txt"))
        awaitUntil {
            val s = h.vm.state.value
            !s.trash.loading && s.trash.items.isEmpty() && s.trashCount == 0
        }
    }

    @Test
    fun trashRenameRejectsSameNameAndConflict() = vmTest { h ->
        advanceUntilIdle()
        h.deps.trashManager.moveToTrash(listOf("/storage/a.txt", "/storage/b.txt"))
        h.vm.openTrash()
        awaitUntil {
            val s = h.vm.state.value
            s.route == Route.Trash && !s.trash.loading && s.trash.items.size == 2
        }
        val item = h.vm.state.value.trash.items.first { it.originalPath == "/storage/b.txt" }

        h.vm.requestTrashRename(item)
        h.vm.submitName("b.txt")
        assertNull(h.vm.state.value.overlay)
        assertTrue(h.events.none { it is UiEvent.Renamed })

        h.vm.requestTrashRename(item)
        h.vm.submitName("a.txt")
        awaitUntil {
            val o = h.vm.state.value.overlay
            o is Overlay.TrashRename && o.issue != null
        }
        assertEquals(
            NameIssue.Failed(ErrorKind.ALREADY_EXISTS),
            assertIs<Overlay.TrashRename>(h.vm.state.value.overlay).issue,
        )
        assertTrue(h.events.none { it is UiEvent.Renamed })
    }

    @Test
    fun trashRenameUndoFailsWhenOriginalNameReoccupied() = vmTest { h ->
        advanceUntilIdle()
        h.deps.trashManager.moveToTrash(listOf("/storage/a.txt"))
        h.vm.openTrash()
        awaitUntil {
            val s = h.vm.state.value
            s.route == Route.Trash && !s.trash.loading && s.trash.items.size == 1
        }
        val item = h.vm.state.value.trash.items.single()
        h.vm.requestTrashRename(item)
        h.vm.submitName("renamed.txt")
        awaitUntil { h.events.any { it is UiEvent.Renamed } }
        val undo = assertNotNull(h.events.filterIsInstance<UiEvent.Renamed>().single().undo)

        h.deps.trashManager.moveToTrash(listOf("/storage/b.txt"))
        h.vm.refreshTrash()
        awaitUntil { h.vm.state.value.trash.items.size == 2 && !h.vm.state.value.trash.loading }
        val fresh = h.vm.state.value.trash.items.first { it.originalPath == "/storage/b.txt" }
        h.vm.requestTrashRename(fresh)
        h.vm.submitName("a.txt")
        awaitUntil { h.events.count { it is UiEvent.Renamed } == 2 }
        val second = h.events.filterIsInstance<UiEvent.Renamed>()[1]
        assertEquals("a.txt", second.name)

        h.vm.undoRename(undo)
        awaitUntil { h.events.any { it is UiEvent.RenameUndoFailed } }
        assertEquals(
            UiEvent.RenameUndoFailed(ErrorKind.ALREADY_EXISTS),
            h.events.filterIsInstance<UiEvent.RenameUndoFailed>().single(),
        )
        assertTrue(h.events.none { it is UiEvent.RenameUndone })
        awaitUntil {
            val s = h.vm.state.value
            !s.trash.loading && s.trash.items.map { it.originalPath }.toSet() ==
                setOf("/storage/renamed.txt", "/storage/a.txt")
        }
    }

    @Test
    fun compressSelectedCreatesZipAndClearsSelection() {
        val dir = java.nio.file.Files.createTempDirectory("zenkit-compress").toFile()
        val root = com.zenkit.files.domain.PathUtils.normalize(dir.absolutePath)
        val file = java.io.File(dir, "a.txt").apply { writeText("alpha") }
        val fake = FakeFileSystem().dir(root).file("$root/a.txt", size = 5)
        vmTest(fs = fake, root = root) { h ->
            advanceUntilIdle()
            h.vm.openRoot()
            awaitUntil { !h.vm.state.value.browser.loading && h.vm.state.value.browser.entries.isNotEmpty() }
            h.vm.toggleSelect("$root/a.txt")
            h.vm.requestCompressSelected()
            val overlay = assertIs<Overlay.Compress>(h.vm.state.value.overlay)
            assertEquals("a.zip", overlay.archiveName)
            assertEquals(root, overlay.targetDir)
            assertEquals(listOf("$root/a.txt"), overlay.entries.map { it.path })
            h.vm.submitName("bundle")
            awaitUntil { h.events.any { it is UiEvent.Compressed } }
            val event = h.events.filterIsInstance<UiEvent.Compressed>().single()
            assertEquals("$root/bundle.zip", event.archivePath)
            assertEquals(1, event.summary.files)
            assertEquals(0, event.summary.dirs)
            val zip = java.io.File(dir, "bundle.zip")
            assertTrue(zip.exists())
            assertEquals(listOf("a.txt"), com.zenkit.files.domain.ZipArchive.list(zip.path).entries.map { it.name })
            assertEquals("alpha", file.readText())
            assertNull(h.vm.state.value.overlay)
            assertNull(h.vm.state.value.operation)
            assertFalse(h.vm.state.value.selecting)
            assertTrue(h.vm.state.value.selected.isEmpty())
            awaitUntil { !h.vm.state.value.browser.loading }
        }
        dir.deleteRecursively()
    }

    @Test
    fun compressFormatSwitchRenamesSuffixAndEncryptedSevenZRoundTrips() {
        val dir = java.nio.file.Files.createTempDirectory("zenkit-compress-format").toFile()
        val root = com.zenkit.files.domain.PathUtils.normalize(dir.absolutePath)
        java.io.File(dir, "a.txt").writeText("alpha")
        val fake = FakeFileSystem().dir(root).file("$root/a.txt", size = 5)
        vmTest(fs = fake, root = root) { h ->
            advanceUntilIdle()
            h.vm.openRoot()
            awaitUntil { !h.vm.state.value.browser.loading && h.vm.state.value.browser.entries.isNotEmpty() }
            h.vm.toggleSelect("$root/a.txt")
            h.vm.requestCompressSelected()
            var overlay = assertIs<Overlay.Compress>(h.vm.state.value.overlay)
            assertEquals("a.zip", overlay.archiveName)
            assertEquals(com.zenkit.files.domain.CompressFormat.ZIP, overlay.format)
            assertEquals("", overlay.password)

            h.vm.updateCompressFormat(com.zenkit.files.domain.CompressFormat.SEVEN_Z)
            overlay = assertIs<Overlay.Compress>(h.vm.state.value.overlay)
            assertEquals("a.7z", overlay.archiveName)
            assertEquals(com.zenkit.files.domain.CompressFormat.SEVEN_Z, overlay.format)
            h.vm.updateCompressFormat(com.zenkit.files.domain.CompressFormat.ZIP)
            assertEquals("a.zip", assertIs<Overlay.Compress>(h.vm.state.value.overlay).archiveName)
            h.vm.updateCompressFormat(com.zenkit.files.domain.CompressFormat.SEVEN_Z)
            h.vm.updateCompressPassword("pw-123")
            assertEquals("pw-123", assertIs<Overlay.Compress>(h.vm.state.value.overlay).password)

            h.vm.submitName("bundle.zip")
            awaitUntil { h.events.any { it is UiEvent.Compressed } }
            val event = h.events.filterIsInstance<UiEvent.Compressed>().single()
            assertEquals("$root/bundle.7z", event.archivePath)
            val archive = java.io.File(dir, "bundle.7z")
            assertTrue(archive.exists())
            val listing = com.zenkit.files.domain.ZipArchive.list(archive.path)
            assertEquals(com.zenkit.files.domain.ArchiveFormat.SEVEN_Z, listing.format)
            val missing = assertFailsWith<com.zenkit.files.domain.ArchivePasswordException> {
                com.zenkit.files.domain.ZipArchive.extract(archive.path, java.io.File(dir, "out").path)
            }
            assertFalse(missing.wrong)
            val dest = java.io.File(dir, "out-ok")
            val summary = com.zenkit.files.domain.ZipArchive.extract(archive.path, dest.path, password = "pw-123")
            assertEquals(1, summary.extractedFiles)
            assertEquals("alpha", java.io.File(dest, "a.txt").readText())
            assertNull(h.vm.state.value.overlay)
            assertNull(h.vm.state.value.operation)
        }
        dir.deleteRecursively()
    }

    @Test
    fun compressPickerSelectsTargetAndKeepsEnteredName() {
        val dir = java.nio.file.Files.createTempDirectory("zenkit-compress-pick").toFile()
        val root = com.zenkit.files.domain.PathUtils.normalize(dir.absolutePath)
        val targetDir = java.io.File(dir, "out").apply { mkdirs() }
        java.io.File(dir, "a.txt").writeText("alpha")
        val fake = FakeFileSystem()
            .dir(root)
            .dir("$root/docs")
            .dir("$root/out")
            .file("$root/a.txt", size = 5)
        vmTest(fs = fake, root = root) { h ->
            advanceUntilIdle()
            h.vm.openRoot()
            awaitUntil { !h.vm.state.value.browser.loading && h.vm.state.value.browser.entries.isNotEmpty() }
            h.vm.toggleSelect("$root/a.txt")
            h.vm.requestCompressSelected()
            assertIs<Overlay.Compress>(h.vm.state.value.overlay)
            h.vm.updateCompressName("custom")
            h.vm.openCompressDestPicker()
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading
            }
            val picker = assertIs<Overlay.DirectoryPicker>(h.vm.state.value.overlay)
            assertEquals(root, picker.currentDir)
            assertFalse(picker.canGoUp)
            assertEquals(listOf("docs", "out"), picker.dirs.map { it.name })
            h.vm.pickerEnter("$root/out")
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading && o.currentDir == "$root/out"
            }
            assertTrue(assertIs<Overlay.DirectoryPicker>(h.vm.state.value.overlay).canGoUp)
            h.vm.confirmPickerDir()
            val updated = assertIs<Overlay.Compress>(h.vm.state.value.overlay)
            assertEquals("$root/out", updated.targetDir)
            assertEquals("custom", updated.archiveName)
            assertNull(updated.issue)
            h.vm.submitName("custom")
            awaitUntil { h.events.any { it is UiEvent.Compressed } }
            val event = h.events.filterIsInstance<UiEvent.Compressed>().single()
            assertEquals("$root/out/custom.zip", event.archivePath)
            assertTrue(java.io.File(targetDir, "custom.zip").exists())
            assertFalse(java.io.File(dir, "custom.zip").exists())
            assertNull(h.vm.state.value.operation)
        }
        dir.deleteRecursively()
    }

    @Test
    fun compressValidatesNameAndReportsTargetFailures() {
        val dir = java.nio.file.Files.createTempDirectory("zenkit-compress-fail").toFile()
        val root = com.zenkit.files.domain.PathUtils.normalize(dir.absolutePath)
        java.io.File(dir, "a.txt").writeText("alpha")
        java.io.File(dir, "taken.zip").writeText("keep")
        val fake = FakeFileSystem()
            .dir(root)
            .file("$root/a.txt", size = 5)
            .file("$root/missing.txt", size = 1)
        vmTest(fs = fake, root = root) { h ->
            advanceUntilIdle()
            h.vm.openRoot()
            awaitUntil { !h.vm.state.value.browser.loading }
            h.vm.toggleSelect("$root/a.txt")
            h.vm.requestCompressSelected()
            h.vm.submitName("bad/name")
            assertEquals(
                NameIssue.Invalid(com.zenkit.files.domain.NameError.INVALID_CHAR),
                assertIs<Overlay.Compress>(h.vm.state.value.overlay).issue,
            )
            h.vm.clearNameIssue()
            assertNull(assertIs<Overlay.Compress>(h.vm.state.value.overlay).issue)
            h.vm.submitName("   ")
            assertEquals(
                NameIssue.Invalid(com.zenkit.files.domain.NameError.BLANK),
                assertIs<Overlay.Compress>(h.vm.state.value.overlay).issue,
            )
            h.vm.submitName("taken.zip")
            awaitUntil { h.events.any { it is UiEvent.CompressFailed } }
            assertEquals(
                UiEvent.CompressFailed(ErrorKind.ALREADY_EXISTS),
                h.events.filterIsInstance<UiEvent.CompressFailed>().last(),
            )
            assertEquals("keep", java.io.File(dir, "taken.zip").readText())
            assertNull(h.vm.state.value.operation)

            h.vm.requestCompress(listOf(FileEntry("$root/missing.txt", "missing.txt", isDirectory = false)))
            assertIs<Overlay.Compress>(h.vm.state.value.overlay)
            h.vm.submitName("missing")
            awaitUntil { h.events.filterIsInstance<UiEvent.CompressFailed>().size == 2 }
            assertEquals(
                UiEvent.CompressFailed(ErrorKind.NOT_FOUND),
                h.events.filterIsInstance<UiEvent.CompressFailed>().last(),
            )
            assertFalse(java.io.File(dir, "missing.zip").exists())
            assertFalse(java.io.File(dir, "missing.zip.part").exists())
            assertNull(h.vm.state.value.operation)

            val noDir = com.zenkit.files.domain.PathUtils.join(root, "no-such-dir")
            h.vm.requestCompress(listOf(FileEntry("$noDir/orphan.txt", "orphan.txt", isDirectory = false)))
            assertEquals(noDir, assertIs<Overlay.Compress>(h.vm.state.value.overlay).targetDir)
            h.vm.submitName("x")
            awaitUntil { h.events.filterIsInstance<UiEvent.CompressFailed>().size == 3 }
            assertEquals(
                UiEvent.CompressFailed(ErrorKind.NOT_FOUND),
                h.events.filterIsInstance<UiEvent.CompressFailed>().last(),
            )
            assertFalse(java.io.File(dir, "no-such-dir").exists())
            assertNull(h.vm.state.value.operation)
        }
        dir.deleteRecursively()
    }

    @Test
    fun extractArchiveHonorsSelectedTargetDir() {
        val dir = java.nio.file.Files.createTempDirectory("zenkit-extract-target").toFile()
        val root = com.zenkit.files.domain.PathUtils.normalize(dir.absolutePath)
        val zip = java.io.File(dir, "bundle.zip")
        java.util.zip.ZipOutputStream(zip.outputStream()).use { out ->
            out.putNextEntry(java.util.zip.ZipEntry("a.txt"))
            out.write("hello".toByteArray())
            out.closeEntry()
        }
        java.io.File(dir, "dest").mkdirs()
        val fake = FakeFileSystem().dir(root).dir("$root/docs").dir("$root/dest")
        vmTest(fs = fake, root = root) { h ->
            advanceUntilIdle()
            h.vm.openArchive(FileEntry("$root/bundle.zip", "bundle.zip", isDirectory = false))
            awaitUntil {
                val overlay = h.vm.state.value.overlay
                overlay is Overlay.Archive && !overlay.loading && overlay.listing != null
            }
            h.vm.openArchiveDestPicker()
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading
            }
            h.vm.pickerEnter("$root/dest")
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading && o.currentDir == "$root/dest"
            }
            h.vm.confirmPickerDir()
            val archiveOverlay = assertIs<Overlay.Archive>(h.vm.state.value.overlay)
            assertEquals("$root/dest", archiveOverlay.destDir)
            h.vm.extractArchive()
            awaitUntil { h.events.any { it is UiEvent.Extracted } }
            val event = h.events.filterIsInstance<UiEvent.Extracted>().single()
            assertEquals("bundle", event.folderName)
            assertEquals("$root/dest/bundle", event.folderPath)
            assertEquals(1, event.summary.extractedFiles)
            assertTrue(java.io.File(dir, "dest/bundle/a.txt").exists())
            assertFalse(java.io.File(dir, "bundle").exists())
            assertNull(h.vm.state.value.overlay)
            assertNull(h.vm.state.value.operation)
        }
        dir.deleteRecursively()
    }

    @Test
    fun archivePickerNavigatesBackOnDismissAndShowsErrors() {
        val dir = java.nio.file.Files.createTempDirectory("zenkit-picker").toFile()
        val root = com.zenkit.files.domain.PathUtils.normalize(dir.absolutePath)
        java.io.File(dir, "a.txt").writeText("alpha")
        val locked = "$root/locked"
        val fake = FakeFileSystem()
            .dir(root)
            .dir("$root/docs")
            .dir(locked)
            .file("$root/a.txt", size = 5)
            .also { it.unreadableDirs += locked }
        vmTest(fs = fake, root = root) { h ->
            advanceUntilIdle()
            h.vm.openRoot()
            awaitUntil { !h.vm.state.value.browser.loading }
            h.vm.toggleSelect("$root/a.txt")
            h.vm.requestCompressSelected()
            h.vm.openCompressDestPicker()
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading
            }
            h.vm.pickerEnter(locked)
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading && o.currentDir == locked
            }
            val failed = assertIs<Overlay.DirectoryPicker>(h.vm.state.value.overlay)
            assertEquals(ErrorKind.PERMISSION_DENIED, failed.error)
            assertTrue(failed.dirs.isEmpty())
            h.vm.confirmPickerDir()
            assertIs<Overlay.DirectoryPicker>(h.vm.state.value.overlay)
            h.vm.dismissOverlay()
            val back = assertIs<Overlay.Compress>(h.vm.state.value.overlay)
            assertEquals(root, back.targetDir)
            h.vm.openCompressDestPicker()
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading
            }
            h.vm.pickerEnter("$root/docs")
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading && o.currentDir == "$root/docs"
            }
            h.vm.pickerUp()
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading && o.currentDir == root
            }
            h.vm.confirmPickerDir()
            assertEquals(root, assertIs<Overlay.Compress>(h.vm.state.value.overlay).targetDir)
            h.vm.dismissOverlay()
            assertNull(h.vm.state.value.overlay)
        }
        dir.deleteRecursively()
    }

    @Test
    fun extractArchiveFailsWhenArchiveDisappearsOrTargetMissing() {
        val dir = java.nio.file.Files.createTempDirectory("zenkit-extract-fail").toFile()
        val root = com.zenkit.files.domain.PathUtils.normalize(dir.absolutePath)
        val zip = java.io.File(dir, "gone.zip")
        java.util.zip.ZipOutputStream(zip.outputStream()).use { out ->
            out.putNextEntry(java.util.zip.ZipEntry("a.txt"))
            out.write("hi".toByteArray())
            out.closeEntry()
        }
        val fake = FakeFileSystem().dir(root).dir("$root/virtual-only")
        vmTest(fs = fake, root = root) { h ->
            advanceUntilIdle()
            h.vm.openArchive(FileEntry("$root/gone.zip", "gone.zip", isDirectory = false))
            awaitUntil {
                val overlay = h.vm.state.value.overlay
                overlay is Overlay.Archive && !overlay.loading && overlay.listing != null
            }
            h.vm.openArchiveDestPicker()
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading
            }
            h.vm.pickerEnter("$root/virtual-only")
            awaitUntil {
                val o = h.vm.state.value.overlay
                o is Overlay.DirectoryPicker && !o.loading && o.currentDir == "$root/virtual-only"
            }
            h.vm.confirmPickerDir()
            assertIs<Overlay.Archive>(h.vm.state.value.overlay)
            h.vm.extractArchive()
            awaitUntil { h.events.any { it is UiEvent.ExtractFailed } }
            assertEquals(
                UiEvent.ExtractFailed(ErrorKind.NOT_FOUND),
                h.events.filterIsInstance<UiEvent.ExtractFailed>().single(),
            )
            assertNull(h.vm.state.value.operation)
            assertNull(h.vm.state.value.overlay)
        }
        dir.deleteRecursively()
    }

    @Test
    fun storageAnalysisShowsTypesFoldersLargeFilesAndLocates() {
        val fs = FakeFileSystem()
            .dir("/storage")
            .dir("/app/trash")
            .dir("/storage/docs")
            .dir("/storage/media")
            .file("/storage/data.bin", size = 100)
            .file("/storage/archive.zip", size = 400)
            .file("/storage/docs/report.pdf", size = 300)
            .file("/storage/media/pic.png", size = 500)
            .file("/storage/media/clip.mp4", size = 700)
        vmTest(fs = fs) { h ->
            advanceUntilIdle()
            h.vm.openAnalysis()
            awaitUntil {
                val s = h.vm.state.value
                s.route == Route.Analysis && s.analysis.analysis != null &&
                    !s.analysis.loading && !s.analysis.scanning
            }
            val analysis = assertNotNull(h.vm.state.value.analysis.analysis)
            assertEquals(2000L, analysis.totalBytes)
            assertEquals(5, analysis.totalFiles)
            assertEquals(
                listOf(FileKind.VIDEO, FileKind.IMAGE, FileKind.ARCHIVE, FileKind.DOCUMENT, FileKind.OTHER),
                analysis.types.map { it.kind },
            )
            assertEquals(listOf("media", "", "docs"), analysis.folders.map { it.name })
            assertEquals(1200L, analysis.folders.first().totalBytes)
            val rootBucket = analysis.folders[1]
            assertTrue(rootBucket.isRoot)
            assertEquals(500L, rootBucket.totalBytes)
            assertEquals("clip.mp4", analysis.largeFiles.first().name)

            h.vm.openAnalysisKind(FileKind.DOCUMENT)
            awaitUntil {
                val s = h.vm.state.value
                s.route == Route.AnalysisList(AnalysisListTarget.Kind(FileKind.DOCUMENT)) && !s.analysis.loading
            }
            assertEquals(listOf("report.pdf"), h.vm.state.value.analysis.listEntries.map { it.name })
            val report = h.vm.state.value.analysis.listEntries.single()
            h.vm.locateAnalysisEntry(report)
            awaitUntil { h.vm.state.value.route == Route.Browser("/storage/docs") && !h.vm.state.value.browser.loading }
            assertTrue(h.vm.state.value.browser.entries.any { it.name == "report.pdf" })

            h.vm.openAnalysis()
            awaitUntil { h.vm.state.value.route == Route.Analysis && h.vm.state.value.analysis.analysis != null }
            h.vm.openAnalysisFolder("/storage/media", isRoot = false)
            awaitUntil { h.vm.state.value.route == Route.Browser("/storage/media") && !h.vm.state.value.browser.loading }
            assertTrue(h.vm.state.value.browser.entries.any { it.name == "pic.png" })

            h.vm.openLargeFiles()
            awaitUntil {
                val s = h.vm.state.value
                s.route == Route.AnalysisList(AnalysisListTarget.Large) && s.analysis.listEntries.size == 5
            }
            assertEquals(listOf("clip.mp4", "pic.png", "archive.zip", "report.pdf", "data.bin"), h.vm.state.value.analysis.listEntries.map { it.name })

            h.vm.openAnalysis()
            awaitUntil { h.vm.state.value.route == Route.Analysis && h.vm.state.value.analysis.analysis != null }
            h.vm.openAnalysisFolder("/storage", isRoot = true)
            awaitUntil { h.vm.state.value.route == Route.Browser("/storage") && !h.vm.state.value.browser.loading }

            h.vm.openAnalysis()
            awaitUntil { h.vm.state.value.route == Route.Analysis && h.vm.state.value.analysis.analysis != null }
            val clip = assertNotNull(h.fs.entry("/storage/media/clip.mp4"))
            h.vm.requestDelete(clip)
            val confirm = assertIs<Overlay.DeleteConfirm>(h.vm.state.value.overlay)
            assertEquals(listOf(clip), confirm.entries)
            h.vm.dismissOverlay()
            assertNull(h.vm.state.value.overlay)
            assertTrue(h.fs.exists("/storage/media/clip.mp4"))

            h.vm.requestDelete(clip)
            assertIs<Overlay.DeleteConfirm>(h.vm.state.value.overlay)
            h.vm.confirmDelete()
            awaitUntil { h.events.any { it is UiEvent.Deleted } }
            assertFalse(h.fs.exists("/storage/media/clip.mp4"))
            awaitUntil {
                val a = h.vm.state.value.analysis.analysis
                a != null && a.totalBytes == 1300L && a.largeFiles.none { it.name == "clip.mp4" }
            }
            assertEquals(4, h.vm.state.value.analysis.analysis?.totalFiles)
        }
    }

    @Test
    fun aesArchivePromptsForPasswordAndRetriesExtraction() {
        val dir = java.nio.file.Files.createTempDirectory("zenkit-aes-vm").toFile()
        val archive = java.io.File(dir, "aes.zip")
        try {
            ArchiveFixtures.encryptedZip(
                file = archive,
                entryName = "secret/note.txt",
                content = "aes-vm-content",
                password = "secret",
                method = EncryptionMethod.AES,
            )
            vmTest { h ->
                advanceUntilIdle()
                h.vm.openEntry(FileEntry(archive.absolutePath, archive.name, isDirectory = false))
                awaitUntil {
                    val o = h.vm.state.value.overlay
                    o is Overlay.Archive && !o.loading && o.passwordRequired && o.listing == null
                }
                assertNull(h.vm.state.value.overlay.let { (it as Overlay.Archive).listing })
                h.vm.unlockArchive()
                assertTrue(assertIs<Overlay.Archive>(h.vm.state.value.overlay).passwordRequired)

                h.vm.updateArchivePassword("wrong")
                val edited = assertIs<Overlay.Archive>(h.vm.state.value.overlay)
                assertFalse(edited.passwordRequired)
                assertFalse(edited.passwordWrong)
                h.vm.unlockArchive()
                awaitUntil {
                    val o = h.vm.state.value.overlay
                    o is Overlay.Archive && !o.loading && o.listing != null
                }
                val unlocked = assertIs<Overlay.Archive>(h.vm.state.value.overlay)
                assertFalse(unlocked.passwordWrong)
                assertTrue(assertNotNull(unlocked.listing).encrypted)

                h.vm.extractArchive()
                awaitUntil {
                    val o = h.vm.state.value.overlay
                    o is Overlay.Archive && !o.extracting && o.passwordWrong
                }
                val wrongOverlay = assertIs<Overlay.Archive>(h.vm.state.value.overlay)
                assertFalse(wrongOverlay.passwordRequired)
                assertNull(h.vm.state.value.operation)
                assertTrue(h.events.none { it is UiEvent.Extracted || it is UiEvent.ExtractFailed })
                assertFalse(java.io.File(dir, "aes").exists())

                h.vm.updateArchivePassword("secret")
                assertFalse(assertIs<Overlay.Archive>(h.vm.state.value.overlay).passwordWrong)
                h.vm.extractArchive()
                awaitUntil { h.events.any { it is UiEvent.Extracted } }
                assertEquals("aes-vm-content", java.io.File(dir, "aes/secret/note.txt").readText())
                assertNull(h.vm.state.value.overlay)
                assertNull(h.vm.state.value.operation)
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun encryptedSevenZRequestsPasswordAndRetriesAfterFailure() {
        val dir = java.nio.file.Files.createTempDirectory("zenkit-7z-vm").toFile()
        val archive = java.io.File(dir, "bundle.7z")
        try {
            ArchiveFixtures.sevenZ(
                archive,
                listOf("note.txt" to "seven-vm-content"),
                password = "pass123",
            )
            vmTest { h ->
                advanceUntilIdle()
                h.vm.openEntry(FileEntry(archive.absolutePath, archive.name, isDirectory = false))
                awaitUntil {
                    val o = h.vm.state.value.overlay
                    o is Overlay.Archive && !o.loading && o.listing != null
                }
                val opened = assertIs<Overlay.Archive>(h.vm.state.value.overlay)
                assertEquals(com.zenkit.files.domain.ArchiveFormat.SEVEN_Z, opened.listing?.format)
                assertEquals(listOf("note.txt"), opened.listing?.entries?.map { it.name })

                h.vm.extractArchive()
                awaitUntil {
                    val o = h.vm.state.value.overlay
                    o is Overlay.Archive && !o.extracting && o.passwordRequired
                }
                assertNull(h.vm.state.value.operation)
                assertTrue(h.events.none { it is UiEvent.Extracted || it is UiEvent.ExtractFailed })
                assertFalse(java.io.File(dir, "bundle").exists())

                h.vm.updateArchivePassword("bad")
                h.vm.extractArchive()
                awaitUntil {
                    val o = h.vm.state.value.overlay
                    o is Overlay.Archive && !o.extracting && o.passwordWrong
                }
                assertFalse(assertIs<Overlay.Archive>(h.vm.state.value.overlay).passwordRequired)
                assertFalse(java.io.File(dir, "bundle").exists())

                h.vm.updateArchivePassword("pass123")
                h.vm.extractArchive()
                awaitUntil { h.events.any { it is UiEvent.Extracted } }
                val extracted = h.events.filterIsInstance<UiEvent.Extracted>().single()
                assertEquals(1, extracted.summary.extractedFiles)
                assertEquals("seven-vm-content", java.io.File(dir, "bundle/note.txt").readText())
                assertNull(h.vm.state.value.overlay)
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun extractArchiveEntryExtractsOnlySingleEntryWithUniqueName() = vmTest { h ->
        advanceUntilIdle()
        val dir = java.nio.file.Files.createTempDirectory("zenkit-extract-entry").toFile()
        try {
            val zip = java.io.File(dir, "bundle.zip")
            java.util.zip.ZipOutputStream(zip.outputStream()).use { out ->
                out.putNextEntry(java.util.zip.ZipEntry("a.txt"))
                out.write("first".toByteArray())
                out.closeEntry()
                out.putNextEntry(java.util.zip.ZipEntry("b.txt"))
                out.write("second".toByteArray())
                out.closeEntry()
            }
            java.io.File(dir, "a.txt").writeText("existing")
            h.vm.openArchive(FileEntry(zip.absolutePath, zip.name, isDirectory = false))
            awaitUntil {
                val overlay = h.vm.state.value.overlay
                overlay is Overlay.Archive && !overlay.loading && overlay.listing != null
            }
            h.vm.extractArchiveEntry("a.txt")
            awaitUntil { h.events.any { it is UiEvent.ExtractedEntry } }
            val event = h.events.filterIsInstance<UiEvent.ExtractedEntry>().single()
            assertEquals("a (1).txt", event.name)
            assertEquals("first", java.io.File(dir, "a (1).txt").readText())
            assertEquals("existing", java.io.File(dir, "a.txt").readText())
            assertFalse(java.io.File(dir, "b.txt").exists())
            val overlay = assertIs<Overlay.Archive>(h.vm.state.value.overlay)
            assertFalse(overlay.extracting)
            assertNull(h.vm.state.value.operation)

            // 不存在的条目被忽略，不产生事件也不改变弹窗
            h.vm.extractArchiveEntry("missing.txt")
            advanceUntilIdle()
            assertEquals(1, h.events.count { it is UiEvent.ExtractedEntry })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun previewImageNavigatesSiblingsWithWrapAround() = vmTest { h ->
        advanceUntilIdle()
        h.fs.file("/storage/a.jpg")
        h.fs.file("/storage/b.jpg")
        h.fs.file("/storage/c.png")
        h.fs.file("/storage/note.txt")
        h.vm.openRoot()
        advanceUntilIdle()
        h.deps.previewLoader.handler = { entry ->
            if (entry.name.endsWith(".jpg") || entry.name.endsWith(".png")) {
                PreviewLoadResult.Loaded(PreviewContent.Image(bitmap = null, width = 10, height = 20))
            } else {
                PreviewLoadResult.Loaded(PreviewContent.Text("hi", "UTF-8", false))
            }
        }
        h.vm.openEntry(assertNotNull(h.fs.entry("/storage/a.jpg")))
        awaitUntil {
            val overlay = h.vm.state.value.overlay
            overlay is Overlay.Preview && !overlay.loading && overlay.content != null
        }
        var overlay = assertIs<Overlay.Preview>(h.vm.state.value.overlay)
        assertEquals(PreviewKind.IMAGE, overlay.kind)
        assertEquals(listOf("a.jpg", "b.jpg", "c.png"), overlay.siblings.map { it.name })
        assertEquals(0, overlay.index)

        h.vm.previewNext()
        awaitUntil {
            val o = h.vm.state.value.overlay
            o is Overlay.Preview && !o.loading && o.entry.name == "b.jpg"
        }
        overlay = assertIs<Overlay.Preview>(h.vm.state.value.overlay)
        assertEquals(1, overlay.index)
        assertEquals(listOf("a.jpg", "b.jpg", "c.png"), overlay.siblings.map { it.name })

        h.vm.previewPrevious()
        awaitUntil {
            val o = h.vm.state.value.overlay
            o is Overlay.Preview && !o.loading && o.entry.name == "a.jpg"
        }
        overlay = assertIs<Overlay.Preview>(h.vm.state.value.overlay)
        assertEquals(0, overlay.index)
        h.vm.previewPrevious()
        awaitUntil {
            val o = h.vm.state.value.overlay
            o is Overlay.Preview && !o.loading && o.entry.name == "c.png"
        }
        overlay = assertIs<Overlay.Preview>(h.vm.state.value.overlay)
        assertEquals(2, overlay.index)
        assertEquals(
            listOf("/storage/a.jpg", "/storage/b.jpg", "/storage/a.jpg", "/storage/c.png"),
            h.deps.previewLoader.requests.map { it.path },
        )

        h.vm.openPreview(assertNotNull(h.fs.entry("/storage/note.txt")))
        awaitUntil {
            val o = h.vm.state.value.overlay
            o is Overlay.Preview && !o.loading && o.entry.name == "note.txt"
        }
        val textOverlay = assertIs<Overlay.Preview>(h.vm.state.value.overlay)
        assertTrue(textOverlay.siblings.isEmpty())
        val requestsBefore = h.deps.previewLoader.requests.size
        h.vm.previewNext()
        advanceUntilIdle()
        assertEquals(requestsBefore, h.deps.previewLoader.requests.size)

        h.vm.dismissOverlay()
        assertNull(h.vm.state.value.overlay)
    }

    @Test
    fun batchRenameSelectedRenamesAllWithTemplate() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        h.vm.toggleSelect("/storage/a.txt")
        h.vm.toggleSelect("/storage/b.txt")
        h.vm.requestRenameSelected()
        val overlay = assertIs<Overlay.BatchRename>(h.vm.state.value.overlay)
        assertEquals(2, overlay.entries.size)
        assertEquals("{name}_{n}", overlay.template)
        h.vm.submitName("{name}_{n}")
        awaitUntil { h.events.any { it is UiEvent.BatchRenamed } }
        assertEquals(UiEvent.BatchRenamed(2), h.events.filterIsInstance<UiEvent.BatchRenamed>().single())
        assertTrue(h.fs.exists("/storage/a_1.txt"))
        assertTrue(h.fs.exists("/storage/b_2.txt"))
        assertFalse(h.fs.exists("/storage/a.txt"))
        assertFalse(h.fs.exists("/storage/b.txt"))
        assertNull(h.vm.state.value.overlay)
        assertFalse(h.vm.state.value.selecting)
        assertTrue(h.vm.state.value.selected.isEmpty())
        awaitUntil { h.vm.state.value.browser.entries.any { it.name == "a_1.txt" } }
    }

    @Test
    fun batchRenameValidatesTemplateAndConflicts() = vmTest { h ->
        advanceUntilIdle()
        h.vm.openRoot()
        advanceUntilIdle()
        h.vm.toggleSelect("/storage/a.txt")
        h.vm.toggleSelect("/storage/b.txt")
        h.vm.requestRenameSelected()
        h.vm.submitName("plain")
        assertEquals(
            com.zenkit.files.domain.BatchRenameError.NO_PLACEHOLDER,
            assertIs<Overlay.BatchRename>(h.vm.state.value.overlay).error,
        )
        h.vm.clearNameIssue()
        assertNull(assertIs<Overlay.BatchRename>(h.vm.state.value.overlay).error)
        h.vm.submitName("a/b_{n}")
        assertEquals(
            com.zenkit.files.domain.BatchRenameError.INVALID_NAME,
            assertIs<Overlay.BatchRename>(h.vm.state.value.overlay).error,
        )
        h.vm.submitName("   ")
        assertEquals(
            com.zenkit.files.domain.BatchRenameError.EMPTY_TEMPLATE,
            assertIs<Overlay.BatchRename>(h.vm.state.value.overlay).error,
        )

        h.fs.file("/storage/a_1.txt")
        h.vm.submitName("{name}_{n}")
        awaitUntil {
            val o = h.vm.state.value.overlay
            o is Overlay.BatchRename && o.error == com.zenkit.files.domain.BatchRenameError.CONFLICT
        }
        assertTrue(h.fs.exists("/storage/a.txt"))
        assertTrue(h.fs.exists("/storage/b.txt"))
        assertTrue(h.events.none { it is UiEvent.BatchRenamed })
        h.vm.dismissOverlay()
        assertNull(h.vm.state.value.overlay)
    }
}
