package com.zenkit.files.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PastePlannerTest {

    private val root = "/storage/emulated/0"
    private val download = "$root/Download"
    private val docs = "$root/Documents"

    @Test
    fun copyRenamesWhenNameExists() {
        val plan = PastePlanner.plan(
            sources = listOf("$download/报告.pdf"),
            targetDir = docs,
            existingNames = listOf("报告.pdf", "报告 (1).pdf"),
            mode = ClipboardMode.COPY,
        )
        val item = plan.items.single()
        assertEquals("$docs/报告 (2).pdf", item.destination)
        assertEquals("报告 (2).pdf", item.destinationName)
        assertTrue(plan.skipped.isEmpty())
    }

    @Test
    fun copyIntoSameDirectoryCreatesDuplicate() {
        val plan = PastePlanner.plan(
            sources = listOf("$download/a.txt"),
            targetDir = download,
            existingNames = listOf("a.txt"),
            mode = ClipboardMode.COPY,
        )
        assertEquals("$download/a (1).txt", plan.items.single().destination)
    }

    @Test
    fun cutIntoSameDirectoryIsSkipped() {
        val plan = PastePlanner.plan(
            sources = listOf("$download/a.txt"),
            targetDir = download,
            existingNames = listOf("a.txt"),
            mode = ClipboardMode.CUT,
        )
        assertTrue(plan.items.isEmpty())
        assertEquals(SkipReason.SAME_DIRECTORY, plan.skipped.single().reason)
    }

    @Test
    fun folderIntoItselfOrDescendantIsSkipped() {
        val folder = "$root/DCIM"
        val self = PastePlanner.plan(listOf(folder), folder, emptyList(), ClipboardMode.COPY)
        assertEquals(SkipReason.INTO_ITSELF, self.skipped.single().reason)
        assertTrue(self.items.isEmpty())

        val nested = PastePlanner.plan(listOf(folder), "$folder/Camera", emptyList(), ClipboardMode.CUT)
        assertEquals(SkipReason.INTO_ITSELF, nested.skipped.single().reason)

        val sibling = PastePlanner.plan(listOf("$root/DCIM2"), "$root/DCIM", emptyList(), ClipboardMode.COPY)
        assertEquals(1, sibling.items.size)
    }

    @Test
    fun duplicateSourcesAreSkipped() {
        val plan = PastePlanner.plan(
            sources = listOf("$download/a.txt", "$download/./a.txt"),
            targetDir = docs,
            existingNames = emptyList(),
            mode = ClipboardMode.COPY,
        )
        assertEquals(1, plan.items.size)
        assertEquals(SkipReason.DUPLICATE, plan.skipped.single().reason)
    }

    @Test
    fun batchWithSameNamesGetsDistinctDestinations() {
        val plan = PastePlanner.plan(
            sources = listOf("/a/readme.md", "/b/readme.md"),
            targetDir = docs,
            existingNames = listOf("readme.md"),
            mode = ClipboardMode.COPY,
        )
        assertEquals(listOf("readme (1).md", "readme (2).md"), plan.items.map { it.destinationName })
    }

    @Test
    fun directoryNamesKeepDotsIntact() {
        val plan = PastePlanner.plan(
            sources = listOf("$download/v1.0"),
            targetDir = docs,
            existingNames = listOf("v1.0"),
            mode = ClipboardMode.CUT,
            isDirectory = { true },
        )
        assertEquals("v1.0 (1)", plan.items.single().destinationName)
    }

    @Test
    fun existingNamesComparedCaseInsensitively() {
        val plan = PastePlanner.plan(
            sources = listOf("$download/Photo.JPG"),
            targetDir = docs,
            existingNames = listOf("photo.jpg"),
            mode = ClipboardMode.COPY,
        )
        assertEquals("Photo (1).JPG", plan.items.single().destinationName)
    }
}
