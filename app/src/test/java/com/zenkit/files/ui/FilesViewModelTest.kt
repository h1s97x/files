package com.zenkit.files.ui

import com.zenkit.files.data.AppDependencies
import com.zenkit.files.data.AppearanceStore
import com.zenkit.files.data.FileOpener
import com.zenkit.files.data.OpenResult
import com.zenkit.files.data.RecentFilesStore
import com.zenkit.files.domain.AppearanceSettings
import com.zenkit.files.domain.ClipboardMode
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.FakeFileSystem
import com.zenkit.files.domain.FileEntry
import com.zenkit.files.domain.FileManager
import com.zenkit.files.domain.FileSystem
import com.zenkit.files.domain.FontScaleOption
import com.zenkit.files.domain.HomeCategory
import com.zenkit.files.domain.NameError
import com.zenkit.files.domain.RecentFile
import com.zenkit.files.domain.SizeInfo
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
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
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
    ) : AppDependencies {
        override val storageRoot: String = "/storage"
        override val fileSystem: FileSystem = when {
            slowMove -> SlowMoveFileSystem(fs)
            slowCopy -> SlowCopyFileSystem(fs)
            slowList -> SlowListFileSystem(fs)
            else -> fs
        }
        override val fileManager: FileManager = FileManager(fileSystem)
        override val scanner: StorageScanner = StorageScanner(fileSystem)
        override val opener: FakeOpener = FakeOpener()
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
        block: suspend TestScope.(Harness) -> Unit,
    ) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = Harness(FakeDeps(fs, slowList, slowMove, slowCopy), fs)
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

            val doc = FileEntry("/storage/a.txt", "a.txt", isDirectory = false, size = 1L)
            h.vm.showDetails(doc)
            advanceUntilIdle()
            h.vm.openEntryFromDetails(doc)
            advanceUntilIdle()
            assertNull(h.vm.state.value.overlay)
            assertEquals("/storage/a.txt", h.vm.state.value.recent.firstOrNull()?.path)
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
        assertEquals(UiEvent.Renamed("c.txt"), h.events.filterIsInstance<UiEvent.Renamed>().single())
        assertTrue(h.fs.exists("/storage/c.txt"))
        assertFalse(h.fs.exists("/storage/b.txt"))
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
}
