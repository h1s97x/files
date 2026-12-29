package com.zenkit.files.domain

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StorageScannerTest {

    private val root = "/sdcard"

    private fun tree(): FakeFileSystem = FakeFileSystem()
        .dir(root)
        .dir("$root/Download")
        .file("$root/Download/a.apk", size = 10)
        .dir("$root/Download/sub")
        .file("$root/Download/sub/b.zip", size = 5)
        .dir("$root/DCIM")
        .file("$root/DCIM/IMG_1.jpg", size = 100)
        .file("$root/DCIM/.thumb", size = 1)
        .dir("$root/.hiddenDir")
        .file("$root/.hiddenDir/secret.txt", size = 2)
        .dir("$root/Android")
        .dir("$root/Android/data")
        .file("$root/Android/data/x.bin", size = 3)
        .dir("$root/Android2")
        .file("$root/Android2/y.bin", size = 4)
        .dir("$root/locked")
        .file("$root/locked/z.bin", size = 6)
        .dir("$root/Music")
        .file("$root/Music/song.mp3", size = 20)
        .dir("$root/Documents")
        .file("$root/Documents/report.pdf", size = 30)
        .dir("$root/Movies")
        .file("$root/Movies/v.mp4", size = 40)
        .also { it.unreadableDirs += "$root/locked" }

    @Test
    fun indexCollectsVisibleFilesAndSkipsHiddenAndroidAndUnreadable() = runBlocking {
        val fs = tree()
        val scanner = StorageScanner(fs)
        val index = scanner.index(root)

        assertFalse(index.truncated)
        val names = index.files.map { it.name }.sorted()
        assertEquals(
            listOf("IMG_1.jpg", "a.apk", "b.zip", "report.pdf", "song.mp3", "v.mp4", "y.bin"),
            names,
        )
        assertFalse(fs.listCalls.any { it.contains(".hiddenDir") || it.contains("DCIM/.thumb") || it.contains("Android/") })
        assertTrue(fs.listCalls.contains("$root/locked"), "不可读目录应被尝试并跳过")
        assertTrue(index.files.all { !it.isDirectory })
    }

    @Test
    fun indexStopsAtMaxFilesAndMarksTruncated() = runBlocking {
        val fs = tree()
        val scanner = StorageScanner(fs)
        val index = scanner.index(root, maxFiles = 3)
        assertEquals(3, index.files.size)
        assertTrue(index.truncated)
    }

    @Test
    fun indexRespectsCancellation() = runBlocking {
        val fs = tree()
        val scanner = StorageScanner(fs)
        val index = scanner.index(root, isCancelled = { true })
        assertTrue(index.files.isEmpty())
        assertTrue(index.truncated)
    }

    @Test
    fun searchMatchesNamesAndRespectsMaxResults() = runBlocking {
        val fs = tree()
        val scanner = StorageScanner(fs)
        val all = scanner.search(root, "img")
        assertEquals(listOf("IMG_1.jpg"), all.entries.map { it.name })
        assertFalse(all.truncated)

        val dot = scanner.search(root, "b")
        // 目录名命中也会返回（例如 Download/sub），便于直接打开定位；locked 不可读，其中的 z.bin 不会被搜到
        assertEquals(listOf("b.zip", "sub", "y.bin"), dot.entries.map { it.name }.sorted())

        val limited = scanner.search(root, "b", maxResults = 2)
        assertEquals(2, limited.entries.size)
        assertTrue(limited.truncated)
    }

    @Test
    fun searchWithBlankQueryReturnsNothingAndDoesNotWalk() = runBlocking {
        val fs = tree()
        val scanner = StorageScanner(fs)
        val result = scanner.search(root, "   ")
        assertTrue(result.entries.isEmpty())
        assertFalse(result.truncated)
        assertTrue(fs.listCalls.isEmpty())
    }

    @Test
    fun summarizeCountsCategoriesAndDoubleCountsDownloadedApk() = runBlocking {
        val fs = tree()
        val scanner = StorageScanner(fs)
        val files = scanner.index(root).files
        val summary = CategoryAnalyzer.summarize(root, files)

        assertEquals(setOf(HomeCategory.DOWNLOAD, HomeCategory.IMAGES, HomeCategory.VIDEOS, HomeCategory.AUDIO, HomeCategory.DOCUMENTS, HomeCategory.APPS), summary.keys)
        assertEquals(CategorySummary(count = 2, totalBytes = 15), summary[HomeCategory.DOWNLOAD])
        assertEquals(CategorySummary(count = 1, totalBytes = 100), summary[HomeCategory.IMAGES])
        assertEquals(CategorySummary(count = 1, totalBytes = 40), summary[HomeCategory.VIDEOS])
        assertEquals(CategorySummary(count = 1, totalBytes = 20), summary[HomeCategory.AUDIO])
        assertEquals(CategorySummary(count = 1, totalBytes = 30), summary[HomeCategory.DOCUMENTS])
        assertEquals(CategorySummary(count = 1, totalBytes = 10), summary[HomeCategory.APPS])
    }

    @Test
    fun indexMissingRootAndZeroLimitAreHandled() = runBlocking {
        val missing = StorageScanner(FakeFileSystem()).index("/not-there")
        assertTrue(missing.files.isEmpty())
        assertFalse(missing.truncated)

        val zero = StorageScanner(tree()).index(root, maxFiles = 0)
        assertTrue(zero.files.isEmpty())
        assertTrue(zero.truncated)
    }

    @Test
    fun searchOnEmptyTreeAndCancellation() = runBlocking {
        val emptyFs = FakeFileSystem().dir(root)
        val scanner = StorageScanner(emptyFs)
        val empty = scanner.search(root, "a")
        assertTrue(empty.entries.isEmpty())
        assertFalse(empty.truncated)

        val callsAfterEmpty = emptyFs.listCalls.size
        val cancelled = scanner.search(root, "a", isCancelled = { true })
        assertTrue(cancelled.entries.isEmpty())
        assertTrue(cancelled.truncated)
        assertEquals(callsAfterEmpty, emptyFs.listCalls.size)
    }

    @Test
    fun filterReturnsCategoryMembers() = runBlocking {
        val fs = tree()
        val scanner = StorageScanner(fs)
        val files = scanner.index(root).files
        val apks = CategoryAnalyzer.filter(root, files, HomeCategory.APPS)
        assertEquals(listOf("$root/Download/a.apk"), apks.map { it.path })
        val docs = CategoryAnalyzer.filter(root, files, HomeCategory.DOCUMENTS)
        assertEquals(listOf("$root/Documents/report.pdf"), docs.map { it.path })
    }
}
