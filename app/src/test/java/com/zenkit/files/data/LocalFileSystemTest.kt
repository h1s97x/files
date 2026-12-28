package com.zenkit.files.data

import com.zenkit.files.domain.CopyProgress
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.FileOpException
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalFileSystemTest {

    private lateinit var base: File
    private val fs = LocalFileSystem()

    @BeforeTest
    fun setUp() {
        base = Files.createTempDirectory("zenkit-files-fs-").toFile()
    }

    @AfterTest
    fun tearDown() {
        base.deleteRecursively()
    }

    private fun path(vararg parts: String): String = parts.fold(base.absolutePath) { acc, part -> "$acc/$part" }

    private fun write(relative: String, content: String): File {
        val file = File(File(base, relative).path)
        file.parentFile?.mkdirs()
        file.writeText(content)
        return file
    }

    private suspend fun expectKind(kind: ErrorKind, block: suspend () -> Unit) {
        val e = assertFailsWith<FileOpException> { block() }
        assertEquals(kind, e.kind)
    }

    @Test
    fun listAndStatReflectFileSystem() = runBlocking {
        write("a.txt", "hello")
        File(base, "sub").mkdirs()

        val entries = fs.list(base.absolutePath)
        assertEquals(setOf("a.txt", "sub"), entries.map { it.name }.toSet())
        val a = entries.first { it.name == "a.txt" }
        assertEquals(5L, a.size)
        assertFalse(a.isDirectory)
        assertTrue(entries.first { it.name == "sub" }.isDirectory)

        assertNotNull(fs.stat(File(base, "a.txt").absolutePath))
        assertNull(fs.stat(File(base, "missing.txt").absolutePath))
        expectKind(ErrorKind.NOT_FOUND) { fs.list(File(base, "missing").absolutePath) }
        expectKind(ErrorKind.ILLEGAL_TARGET) { fs.list(File(base, "a.txt").absolutePath) }
    }

    @Test
    fun createDirectoryValidatesNamesAndDuplicates() = runBlocking {
        val created = fs.createDirectory(base.absolutePath, "  新文件夹  ")
        assertEquals("新文件夹", created.name)
        assertTrue(File(base, "新文件夹").isDirectory)

        expectKind(ErrorKind.ALREADY_EXISTS) { fs.createDirectory(base.absolutePath, "新文件夹") }
        expectKind(ErrorKind.INVALID_NAME) { fs.createDirectory(base.absolutePath, "   ") }
        expectKind(ErrorKind.INVALID_NAME) { fs.createDirectory(base.absolutePath, "a/b") }
        expectKind(ErrorKind.INVALID_NAME) { fs.createDirectory(base.absolutePath, "..") }
        expectKind(ErrorKind.NAME_TOO_LONG) { fs.createDirectory(base.absolutePath, "长".repeat(256)) }
        expectKind(ErrorKind.NOT_FOUND) { fs.createDirectory(File(base, "nope").absolutePath, "x") }
    }

    @Test
    fun renameMovesEntryInPlaceAndRejectsConflicts() = runBlocking {
        write("old.txt", "data")
        write("taken.txt", "other")

        val renamed = fs.rename(File(base, "old.txt").absolutePath, " new.txt ")
        assertEquals("new.txt", renamed.name)
        assertTrue(File(base, "new.txt").exists())
        assertFalse(File(base, "old.txt").exists())

        // 同名重命名是幂等的
        val same = fs.rename(File(base, "new.txt").absolutePath, "new.txt")
        assertEquals(renamed.path, same.path)

        expectKind(ErrorKind.ALREADY_EXISTS) { fs.rename(File(base, "new.txt").absolutePath, "taken.txt") }
        expectKind(ErrorKind.INVALID_NAME) { fs.rename(File(base, "new.txt").absolutePath, " ") }
        expectKind(ErrorKind.NOT_FOUND) { fs.rename(File(base, "ghost.txt").absolutePath, "x.txt") }
    }

    @Test
    fun deleteRemovesFilesAndDirectoriesRecursively() = runBlocking {
        write("dir/nested/deep.txt", "x")
        write("single.txt", "y")

        fs.delete(File(base, "dir").absolutePath)
        assertFalse(File(base, "dir").exists())

        fs.delete(File(base, "single.txt").absolutePath)
        assertFalse(File(base, "single.txt").exists())

        expectKind(ErrorKind.NOT_FOUND) { fs.delete(File(base, "single.txt").absolutePath) }
    }

    @Test
    fun copyFilePreservesContentAndTimestampAndReportsProgress() = runBlocking {
        val src = write("src/photo.bin", "A".repeat(300_000))
        val fixedTime = (System.currentTimeMillis() / 1000 * 1000) - 500_000
        assertTrue(src.setLastModified(fixedTime))
        val progress = ArrayList<CopyProgress>()
        File(base, "dst").mkdirs()
        fs.copyTo(src.absolutePath, path("dst", "photo (1).bin"), onProgress = { progress += it })

        val dst = File(base, "dst/photo (1).bin")
        assertTrue(dst.exists())
        assertContentEquals(src.readBytes(), dst.readBytes())
        assertEquals(fixedTime, dst.lastModified())
        assertTrue(progress.isNotEmpty())
        val last = progress.last()
        assertEquals("photo.bin", last.currentName)
        assertEquals(300_000L, last.bytesCopied)
        assertEquals(300_000L, last.totalBytes)
        assertEquals(1, last.filesCopied)
        assertEquals(1, last.filesTotal)
        // 源文件保持不动
        assertTrue(src.exists())
    }

    @Test
    fun copyDirectoryCopiesTreeAndTotals() = runBlocking {
        write("tree/a.txt", "12345")
        write("tree/sub/b.txt", "1234567890")
        val progress = ArrayList<CopyProgress>()
        fs.copyTo(File(base, "tree").absolutePath, path("tree-copy"), onProgress = { progress += it })

        assertEquals("12345", File(base, "tree-copy/a.txt").readText())
        assertEquals("1234567890", File(base, "tree-copy/sub/b.txt").readText())
        val last = progress.last()
        assertEquals(15L, last.bytesCopied)
        assertEquals(15L, last.totalBytes)
        assertEquals(2, last.filesCopied)
        assertEquals(2, last.filesTotal)
    }

    @Test
    fun copyRejectsExistingDestinationMissingSourceAndMissingParent() = runBlocking {
        write("a.txt", "a")
        write("b.txt", "b")
        expectKind(ErrorKind.ALREADY_EXISTS) { fs.copyTo(File(base, "a.txt").absolutePath, File(base, "b.txt").absolutePath) }
        expectKind(ErrorKind.NOT_FOUND) { fs.copyTo(File(base, "ghost.txt").absolutePath, path("x.txt")) }
        expectKind(ErrorKind.NOT_FOUND) { fs.copyTo(File(base, "a.txt").absolutePath, path("no-such-dir", "x.txt")) }
    }

    @Test
    fun copyCancelledMidwayCleansUpPartialDestination() = runBlocking {
        write("big.bin", "Z".repeat(1024 * 1024))
        write("tree/inner/file.bin", "Z".repeat(512 * 1024))
        var cancel = false
        var calls = 0
        val e = assertFailsWith<FileOpException> {
            fs.copyTo(
                source = File(base, "big.bin").absolutePath,
                destination = path("big-copy.bin"),
                onProgress = { calls++; cancel = true },
                isCancelled = { cancel },
            )
        }
        assertEquals(ErrorKind.CANCELLED, e.kind)
        assertTrue(calls >= 1, "取消前至少应上报一次进度")
        assertFalse(File(base, "big-copy.bin").exists(), "取消后不应残留半成品文件")

        val dirError = assertFailsWith<FileOpException> {
            fs.copyTo(
                source = File(base, "tree").absolutePath,
                destination = path("tree-copy"),
                onProgress = { calls++; cancel = true },
                isCancelled = { cancel },
            )
        }
        assertEquals(ErrorKind.CANCELLED, dirError.kind)
        assertFalse(File(base, "tree-copy").exists(), "取消后不应残留半成品目录")
    }

    @Test
    fun moveToRenamesAtomically() = runBlocking {
        write("move/from.txt", "payload")
        fs.moveTo(File(base, "move/from.txt").absolutePath, path("move/to.txt"))
        assertFalse(File(base, "move/from.txt").exists())
        assertEquals("payload", File(base, "move/to.txt").readText())

        write("move/conflict.txt", "x")
        expectKind(ErrorKind.ALREADY_EXISTS) { fs.moveTo(File(base, "move/to.txt").absolutePath, File(base, "move/conflict.txt").absolutePath) }
        expectKind(ErrorKind.NOT_FOUND) { fs.moveTo(File(base, "ghost.txt").absolutePath, path("move/x.txt")) }
        expectKind(ErrorKind.NOT_FOUND) { fs.moveTo(File(base, "move/to.txt").absolutePath, path("missing-dir", "x.txt")) }
    }

    @Test
    fun moveWithoutAtomicRenameFallsBackToCopyThenDelete() = runBlocking {
        val fallback = LocalFileSystem(preferAtomicMove = false)
        write("src-dir/one.txt", "1")
        write("src-dir/nested/two.txt", "2")
        fallback.moveTo(File(base, "src-dir").absolutePath, path("dst-dir"))
        assertFalse(File(base, "src-dir").exists())
        assertEquals("1", File(base, "dst-dir/one.txt").readText())
        assertEquals("2", File(base, "dst-dir/nested/two.txt").readText())
    }

    @Test
    fun measureCountsBytesFilesAndFolders() = runBlocking {
        val single = write("m/single.txt", "1234")
        val info = fs.measure(single.absolutePath)
        assertEquals(4L, info.totalBytes)
        assertEquals(1, info.fileCount)
        assertEquals(0, info.folderCount)

        write("m/dir/a.txt", "123")
        write("m/dir/sub/b.txt", "12345")
        val dirInfo = fs.measure(File(base, "m/dir").absolutePath)
        assertEquals(8L, dirInfo.totalBytes)
        assertEquals(2, dirInfo.fileCount)
        assertEquals(1, dirInfo.folderCount)

        expectKind(ErrorKind.NOT_FOUND) { fs.measure(File(base, "m/ghost").absolutePath) }
    }

    @Test
    fun storageStatsReturnsPositiveTotals() = runBlocking {
        val stats = fs.storageStats(base.absolutePath)
        assertTrue(stats.totalBytes > 0L)
        assertTrue(stats.availableBytes in 0L..stats.totalBytes)
        assertTrue(stats.usedRatio in 0f..1f)
    }
}
