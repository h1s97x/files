package com.zenkit.files.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecentFilesTest {
    private fun file(path: String) = FileEntry(
        path = path,
        name = PathUtils.nameOf(path),
        isDirectory = false,
    )

    @Test
    fun recordDedupesAndKeepsNewestFirst() {
        val first = file("/storage/emulated/0/a.txt")
        val second = file("/storage/emulated/0/b.pdf")
        val list = RecentFiles.record(RecentFiles.record(emptyList(), first, 100L), second, 200L)
        assertEquals(listOf(second.path, first.path), list.map { it.path })

        val reopened = RecentFiles.record(list, first, 300L)
        assertEquals(listOf(first.path, second.path), reopened.map { it.path })
        assertEquals(300L, reopened.first().openedAt)
    }

    @Test
    fun recordIgnoresDirectoriesAndCapsSize() {
        val dir = FileEntry("/storage/emulated/0/Download", "Download", isDirectory = true)
        assertTrue(RecentFiles.record(emptyList(), dir, 1L).isEmpty())

        var list = emptyList<RecentFile>()
        repeat(RecentFiles.MAX_ITEMS + 4) { index ->
            list = RecentFiles.record(list, file("/storage/emulated/0/f$index.txt"), index.toLong())
        }
        assertEquals(RecentFiles.MAX_ITEMS, list.size)
        assertEquals("/storage/emulated/0/f11.txt", list.first().path)
        assertTrue(list.none { it.name == "f0.txt" })
    }

    @Test
    fun removeAndPruneMissing() {
        val items = listOf(
            RecentFile("/storage/emulated/0/a.txt", "a.txt", 3L),
            RecentFile("/storage/emulated/0/gone.txt", "gone.txt", 2L),
            RecentFile("/storage/emulated/0/b.pdf", "b.pdf", 1L),
        )
        assertEquals(listOf("/storage/emulated/0/a.txt", "/storage/emulated/0/b.pdf"), RecentFiles.remove(items, "/storage/emulated/0/gone.txt").map { it.path })
        assertEquals(
            listOf("a.txt", "b.pdf"),
            RecentFiles.pruneExisting(items) { !it.endsWith("gone.txt") }.map { it.name },
        )
    }

    @Test
    fun encodeDecodeRoundTripAndIgnoresBadLines() {
        val items = listOf(
            RecentFile("/storage/emulated/0/文档/报告.pdf", "报告.pdf", 500L),
            RecentFile("/storage/emulated/0/a.txt", "a.txt", 300L),
        )
        assertEquals(items, RecentFiles.decode(RecentFiles.encode(items)))

        val raw = "bad-line\n10\trelative/path.txt\n200\t/storage/emulated/0/a.txt\n100\t/storage/emulated/0/b.txt"
        val decoded = RecentFiles.decode(raw)
        assertEquals(listOf("a.txt", "b.txt"), decoded.map { it.name })
        assertTrue(RecentFiles.decode(null).isEmpty())
        assertTrue(RecentFiles.decode("").isEmpty())
    }

    @Test
    fun decodeDeduplicatesAndSkipsInvalidLines() {
        val raw = listOf(
            "5\t/storage/a.txt",
            "9\t/storage/a.txt",
            "2\t/",
            "3\t",
            "x\t/storage/d.txt",
            "1\trelative.txt",
            "1\t/storage/b.txt",
        ).joinToString("\n")
        val decoded = RecentFiles.decode(raw)
        assertEquals(listOf("/storage/a.txt", "/storage/b.txt"), decoded.map { it.path })
        assertEquals(5L, decoded.first().openedAt)
        assertEquals(listOf("a.txt", "b.txt"), decoded.map { it.name })
    }

    @Test
    fun decodeCapsToNewestItems() {
        val raw = (0 until 12).joinToString("\n") { "${100 + it}\t/storage/f$it.txt" }
        val decoded = RecentFiles.decode(raw)
        assertEquals(RecentFiles.MAX_ITEMS, decoded.size)
        assertEquals("/storage/f11.txt", decoded.first().path)
        assertEquals("/storage/f4.txt", decoded.last().path)
        assertTrue(decoded.none { it.name == "f3.txt" })
        assertEquals("", RecentFiles.encode(emptyList()))
    }
}
