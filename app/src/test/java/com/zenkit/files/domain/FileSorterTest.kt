package com.zenkit.files.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class FileSorterTest {

    private fun dir(name: String, time: Long = 0L) = FileEntry("/r/$name", name, true, 0L, time)
    private fun file(name: String, size: Long = 0L, time: Long = 0L) = FileEntry("/r/$name", name, false, size, time)

    private val entries = listOf(
        file("B.txt", size = 30, time = 100),
        dir("zFolder", time = 50),
        file("a.jpg", size = 10, time = 300),
        file("C.mp4", size = 20, time = 200),
        dir("aFolder", time = 400),
        file("d.zip", size = 40, time = 150),
    )

    @Test
    fun nameAscendingPutsFoldersFirstCaseInsensitive() {
        val sorted = FileSorter.sort(entries, SortSpec(SortField.NAME, SortOrder.ASC))
        assertEquals(listOf("aFolder", "zFolder", "a.jpg", "B.txt", "C.mp4", "d.zip"), sorted.map { it.name })
    }

    @Test
    fun nameDescendingKeepsFoldersFirst() {
        val sorted = FileSorter.sort(entries, SortSpec(SortField.NAME, SortOrder.DESC))
        assertEquals(listOf("zFolder", "aFolder", "d.zip", "C.mp4", "B.txt", "a.jpg"), sorted.map { it.name })
    }

    @Test
    fun sizeSortsFilesWhileFoldersStayOnTop() {
        val asc = FileSorter.sort(entries, SortSpec(SortField.SIZE, SortOrder.ASC))
        assertEquals(listOf("aFolder", "zFolder", "a.jpg", "C.mp4", "B.txt", "d.zip"), asc.map { it.name })
        val desc = FileSorter.sort(entries, SortSpec(SortField.SIZE, SortOrder.DESC))
        assertEquals(listOf("zFolder", "aFolder", "d.zip", "B.txt", "C.mp4", "a.jpg"), desc.map { it.name })
    }

    @Test
    fun timeSortsByLastModified() {
        val desc = FileSorter.sort(entries, SortSpec(SortField.TIME, SortOrder.DESC))
        assertEquals(listOf("aFolder", "zFolder", "a.jpg", "C.mp4", "d.zip", "B.txt"), desc.map { it.name })
        val asc = FileSorter.sort(entries, SortSpec(SortField.TIME, SortOrder.ASC))
        assertEquals(listOf("zFolder", "aFolder", "B.txt", "d.zip", "C.mp4", "a.jpg"), asc.map { it.name })
    }

    @Test
    fun typeSortGroupsByKindThenName() {
        val asc = FileSorter.sort(entries, SortSpec(SortField.TYPE, SortOrder.ASC))
        assertEquals(listOf("aFolder", "zFolder", "a.jpg", "C.mp4", "B.txt", "d.zip"), asc.map { it.name })
    }

    @Test
    fun tiesFallBackToNameForStableOrder() {
        val same = listOf(
            file("b.bin", size = 1, time = 10),
            file("a.bin", size = 1, time = 10),
            file("c.bin", size = 1, time = 10),
        )
        val bySize = FileSorter.sort(same, SortSpec(SortField.SIZE, SortOrder.ASC))
        assertEquals(listOf("a.bin", "b.bin", "c.bin"), bySize.map { it.name })
        val byTimeDesc = FileSorter.sort(same, SortSpec(SortField.TIME, SortOrder.DESC))
        assertEquals(listOf("c.bin", "b.bin", "a.bin"), byTimeDesc.map { it.name })
    }
}
