package com.zenkit.files.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StorageAnalyzerTest {
    private fun file(path: String, size: Long, isDirectory: Boolean = false): FileEntry {
        val name = path.substringAfterLast('/')
        return FileEntry(path = path, name = name, isDirectory = isDirectory, size = size)
    }

    @Test
    fun aggregatesTypesLargeFilesAndFolderUsage() {
        val files = listOf(
            file("/storage/DCIM/a.jpg", 500),
            file("/storage/DCIM/b.png", 100),
            file("/storage/DCIM/sub", 0, isDirectory = true),
            file("/storage/Movies/c.mp4", 900),
            file("/storage/root.bin", 300),
            file("/storage/root.apk", 200),
        )
        val analysis = StorageAnalyzer.analyze("/storage", files)
        assertEquals(2000L, analysis.totalBytes)
        assertEquals(5, analysis.totalFiles)
        assertEquals(
            listOf(FileKind.VIDEO to 900L, FileKind.IMAGE to 600L, FileKind.OTHER to 300L, FileKind.APK to 200L),
            analysis.types.map { it.kind to it.totalBytes },
        )
        assertEquals(1, analysis.types.first().count)
        assertEquals(
            listOf("/storage/Movies/c.mp4", "/storage/DCIM/a.jpg", "/storage/root.bin", "/storage/root.apk", "/storage/DCIM/b.png"),
            analysis.largeFiles.map { it.path },
        )
        val top = analysis.folders.first()
        assertEquals("Movies", top.name)
        assertEquals("/storage/Movies", top.path)
        assertEquals(900L, top.totalBytes)
        assertFalse(top.isRoot)
        val dcim = analysis.folders.first { it.name == "DCIM" }
        assertEquals(600L, dcim.totalBytes)
        assertEquals(2, dcim.fileCount)
        val root = analysis.folders.first { it.isRoot }
        assertEquals("/storage", root.path)
        assertEquals(500L, root.totalBytes)
        assertEquals(2, root.fileCount)
    }

    @Test
    fun respectsLimitsAndCoercesNegativeSizes() {
        val files = (1..30).map { file("/storage/dir/f$it.bin", it.toLong()) } +
            file("/storage/neg.bin", -5)
        val analysis = StorageAnalyzer.analyze("/storage", files, largeLimit = 3, folderLimit = 1)
        assertEquals(3, analysis.largeFiles.size)
        assertEquals(listOf("/storage/dir/f30.bin", "/storage/dir/f29.bin", "/storage/dir/f28.bin"), analysis.largeFiles.map { it.path })
        assertEquals(listOf("dir"), analysis.folders.map { it.name })
        assertEquals(465L, analysis.totalBytes)
        val neg = StorageAnalyzer.analyze("/storage", listOf(file("/storage/neg.bin", -5)))
        assertEquals(0L, neg.totalBytes)
        assertEquals(0L, neg.types.first().totalBytes)

        val none = StorageAnalyzer.analyze("/storage", emptyList())
        assertEquals(0, none.totalFiles)
        assertTrue(none.types.isEmpty())
        assertTrue(none.folders.isEmpty())
        assertTrue(none.largeFiles.isEmpty())
        val banned = StorageAnalyzer.analyze("/storage", files, largeLimit = 0, folderLimit = 0)
        assertTrue(banned.largeFiles.isEmpty())
        assertTrue(banned.folders.isEmpty())
    }

    @Test
    fun filtersByKindAndBuildsListTargets() {
        val files = listOf(
            file("/storage/b.jpg", 10),
            file("/storage/dir", 0, isDirectory = true),
            file("/storage/a.jpg", 10),
            file("/storage/c.jpg", 99),
            file("/storage/x.mp4", 500),
        )
        val images = StorageAnalyzer.filterByKind(files, FileKind.IMAGE)
        assertEquals(listOf("/storage/c.jpg", "/storage/a.jpg", "/storage/b.jpg"), images.map { it.path })
        assertEquals(
            images.map { it.path },
            StorageAnalyzer.entriesFor("/storage", files, AnalysisListTarget.Kind(FileKind.IMAGE)).map { it.path },
        )
        assertEquals(
            listOf("/storage/x.mp4", "/storage/c.jpg"),
            StorageAnalyzer.entriesFor("/storage", files, AnalysisListTarget.Large).take(2).map { it.path },
        )
        assertTrue(StorageAnalyzer.largeFiles(files, limit = 0).isEmpty())
        val many = (1..250).map { file("/storage/f$it.bin", it.toLong()) }
        assertEquals(StorageAnalyzer.MAX_LARGE_FILES, StorageAnalyzer.largeFiles(many).size)
    }
}
