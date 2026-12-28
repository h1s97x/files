package com.zenkit.files.domain

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileManagerTest {

    private val root = "/sdcard"
    private val download = "$root/Download"
    private val docs = "$root/Documents"

    private fun base(): FakeFileSystem = FakeFileSystem()
        .dir(root)
        .dir(download)
        .file("$download/a.txt", size = 10)
        .file("$download/b.txt", size = 20)
        .dir(docs)

    private fun manager(fs: FakeFileSystem) = FileManager(fs)

    @Test
    fun pasteCopyCopiesAllItemsAndReportsProgress() = runBlocking {
        val fs = base()
        val progress = ArrayList<PasteProgress>()
        val result = manager(fs).paste(
            clipboard = ClipboardState(ClipboardMode.COPY, listOf("$download/a.txt", "$download/b.txt")),
            targetDir = docs,
            onProgress = { progress += it },
        )
        assertEquals(PasteResult(succeeded = 2, skipped = emptyList(), failures = emptyList(), cancelled = false), result)
        assertEquals(listOf("$download/a.txt" to "$docs/a.txt", "$download/b.txt" to "$docs/b.txt"), fs.copied)
        assertTrue(fs.moved.isEmpty())
        assertEquals(listOf("a.txt", "b.txt"), progress.map { it.itemName })
        assertTrue(progress.all { it.copy != null && it.itemCount == 2 })
        assertEquals(listOf(1, 2), progress.map { it.itemIndex })
    }

    @Test
    fun pasteCopyRenamesOnConflictAndSameDirectoryDuplicate() = runBlocking {
        val fs = base().file("$docs/a.txt", size = 1)
        val result = manager(fs).paste(
            clipboard = ClipboardState(ClipboardMode.COPY, listOf("$download/a.txt")),
            targetDir = docs,
        )
        assertEquals(1, result.succeeded)
        assertEquals(listOf("$download/a.txt" to "$docs/a (1).txt"), fs.copied)

        val sameDir = manager(fs).paste(
            clipboard = ClipboardState(ClipboardMode.COPY, listOf("$download/a.txt")),
            targetDir = download,
        )
        assertEquals(1, sameDir.succeeded)
        assertEquals("$download/a.txt" to "$download/a (1).txt", fs.copied.last())
    }

    @Test
    fun pasteCutMovesItemsWithoutCopyProgress() = runBlocking {
        val fs = base()
        val progress = ArrayList<PasteProgress>()
        val result = manager(fs).paste(
            clipboard = ClipboardState(ClipboardMode.CUT, listOf("$download/a.txt")),
            targetDir = docs,
            onProgress = { progress += it },
        )
        assertEquals(1, result.succeeded)
        assertTrue(result.failures.isEmpty())
        assertEquals(listOf("$download/a.txt" to "$docs/a.txt"), fs.moved)
        assertTrue(fs.copied.isEmpty())
        val p = progress.single()
        assertEquals("a.txt", p.itemName)
        assertNull(p.copy)
    }

    @Test
    fun pasteSkipsSameDirectoryCutAndFolderIntoItself() = runBlocking {
        val fs = base().dir("$download/photo")
        val result = manager(fs).paste(
            clipboard = ClipboardState(ClipboardMode.CUT, listOf("$download/a.txt")),
            targetDir = download,
        )
        assertEquals(0, result.succeeded)
        assertTrue(result.failures.isEmpty())
        assertEquals(SkipReason.SAME_DIRECTORY, result.skipped.single().reason)
        assertTrue(fs.moved.isEmpty())

        val self = manager(fs).paste(
            clipboard = ClipboardState(ClipboardMode.COPY, listOf("$download/photo")),
            targetDir = "$download/photo",
        )
        assertEquals(0, self.succeeded)
        assertEquals(SkipReason.INTO_ITSELF, self.skipped.single().reason)
        assertTrue(fs.copied.isEmpty())
    }

    @Test
    fun pasteIntoMissingTargetFailsEveryPath() = runBlocking {
        val fs = base()
        val result = manager(fs).paste(
            clipboard = ClipboardState(ClipboardMode.COPY, listOf("$download/a.txt", "$download/b.txt")),
            targetDir = "$root/不存在",
        )
        assertEquals(0, result.succeeded)
        assertEquals(2, result.failures.size)
        assertTrue(result.failures.all { it.kind == ErrorKind.NOT_FOUND })
        assertTrue(fs.copied.isEmpty())
    }

    @Test
    fun pasteContinuesAfterSingleItemFailure() = runBlocking {
        val fs = base()
        fs.failCopy["$download/a.txt"] = ErrorKind.NO_SPACE
        val result = manager(fs).paste(
            clipboard = ClipboardState(ClipboardMode.COPY, listOf("$download/a.txt", "$download/b.txt")),
            targetDir = docs,
        )
        assertEquals(1, result.succeeded)
        assertEquals(listOf(OpFailure("$download/a.txt", ErrorKind.NO_SPACE)), result.failures)
        assertEquals(listOf("$download/b.txt" to "$docs/b.txt"), fs.copied)
        assertFalse(result.cancelled)
    }

    @Test
    fun pasteCancelledMidwayStopsRemainingItems() = runBlocking {
        val fs = base()
        fs.copyCancelAfterChunks = 3
        var cancel = false
        val result = manager(fs).paste(
            clipboard = ClipboardState(ClipboardMode.COPY, listOf("$download/a.txt", "$download/b.txt")),
            targetDir = docs,
            onProgress = { cancel = true },
            isCancelled = { cancel },
        )
        assertTrue(result.cancelled)
        assertEquals(0, result.succeeded)
        assertEquals(listOf("$download/a.txt" to "$docs/a.txt"), fs.copied)
    }

    @Test
    fun pasteWhenAlreadyCancelledDoesNothing() = runBlocking {
        val fs = base()
        val result = manager(fs).paste(
            clipboard = ClipboardState(ClipboardMode.CUT, listOf("$download/a.txt")),
            targetDir = docs,
            isCancelled = { true },
        )
        assertTrue(result.cancelled)
        assertEquals(0, result.succeeded)
        assertTrue(fs.moved.isEmpty())
    }

    @Test
    fun deleteAllReportsPartialFailureAndProgress() = runBlocking {
        val fs = base()
        fs.failDelete["$download/b.txt"] = ErrorKind.PERMISSION_DENIED
        val progress = ArrayList<Pair<Int, Int>>()
        val result = manager(fs).deleteAll(
            paths = listOf("$download/a.txt", "$download/b.txt", "$download/不存在.txt"),
            onProgress = { done, total -> progress += done to total },
        )
        assertEquals(1, result.succeeded)
        assertEquals(
            listOf(
                OpFailure("$download/b.txt", ErrorKind.PERMISSION_DENIED),
                OpFailure("$download/不存在.txt", ErrorKind.NOT_FOUND),
            ),
            result.failures,
        )
        assertEquals(listOf(1 to 3, 2 to 3, 3 to 3), progress)
        assertTrue(fs.exists("$download/b.txt"))
        assertFalse(fs.exists("$download/a.txt"))
    }
}
