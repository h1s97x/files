package com.zenkit.files.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BatchRenameTest {
    private fun file(path: String) = FileEntry(path, PathUtils.nameOf(path), isDirectory = false)
    private fun dir(path: String) = FileEntry(path, PathUtils.nameOf(path), isDirectory = true)

    @Test
    fun appliesTemplateToFilesAndDirectories() {
        val entries = listOf(
            file("/storage/photo.jpg"),
            file("/storage/report.tar.gz"),
            dir("/storage/docs"),
        )
        val plan = BatchRenamePlanner.plan(entries, "{name}_{n}")
        assertTrue(plan.isValid)
        assertEquals(
            listOf("photo_1.jpg", "report.tar_2.gz", "docs_3"),
            plan.items.map { it.newName },
        )
    }

    @Test
    fun supportsIndexOnlyTemplateAndTrimsWhitespace() {
        val entries = listOf(
            file("/storage/a.txt"),
            dir("/storage/album"),
            file("/storage/noext"),
        )
        val plan = BatchRenamePlanner.plan(entries, "  {n}  ")
        assertTrue(plan.isValid)
        assertEquals(listOf("1.txt", "2", "3"), plan.items.map { it.newName })
    }

    @Test
    fun detectsConflictPerDirectoryAndAllowsUnchangedNames() {
        val entries = listOf(file("/storage/a.txt"), file("/other/a.txt"))
        val unchanged = BatchRenamePlanner.plan(
            entries,
            "{name}",
            mapOf("/storage" to listOf("a.txt"), "/other" to listOf("a.txt")),
        )
        assertTrue(unchanged.isValid)
        assertEquals(listOf("a.txt", "a.txt"), unchanged.items.map { it.newName })

        val conflict = BatchRenamePlanner.plan(
            listOf(file("/storage/a.txt")),
            "{name}_{n}",
            mapOf("/storage" to listOf("a.txt", "A_1.TXT")),
        )
        assertFalse(conflict.isValid)
        assertEquals(BatchRenameError.CONFLICT, conflict.error)
        assertTrue(conflict.items.isEmpty())
    }

    @Test
    fun reportsTemplateAndNameErrors() {
        val entry = file("/storage/a.txt")
        assertEquals(BatchRenameError.EMPTY_TEMPLATE, BatchRenamePlanner.plan(listOf(entry), "   ").error)
        assertEquals(BatchRenameError.NO_PLACEHOLDER, BatchRenamePlanner.plan(listOf(entry), "prefix").error)
        assertEquals(BatchRenameError.INVALID_NAME, BatchRenamePlanner.plan(listOf(entry), "a/b_{n}").error)
        val longTemplate = "x".repeat(252) + "{n}"
        assertEquals(BatchRenameError.TOO_LONG, BatchRenamePlanner.plan(listOf(entry), longTemplate).error)
        assertNull(BatchRenamePlanner.plan(listOf(entry), "{name}").error)
    }

    @Test
    fun rejectsDuplicateNamesWithinBatch() {
        val entry = file("/storage/a.txt")
        val plan = BatchRenamePlanner.plan(listOf(entry, entry), "{name}")
        assertFalse(plan.isValid)
        assertEquals(BatchRenameError.DUPLICATE, plan.error)
    }
}
