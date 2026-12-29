package com.zenkit.files.domain

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ZipArchiveTest {
    private fun withTempDir(block: (File) -> Unit) {
        val dir = Files.createTempDirectory("zenkit-zip-test").toFile()
        try {
            block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun buildZip(file: File, entries: List<Pair<String, String?>>) {
        ZipOutputStream(FileOutputStream(file)).use { out ->
            entries.forEach { (name, content) ->
                out.putNextEntry(ZipEntry(name))
                if (content != null) {
                    out.write(content.toByteArray())
                }
                out.closeEntry()
            }
        }
    }

    @Test
    fun listsEntriesWithTruncation() = withTempDir { dir ->
        val zip = File(dir, "demo.zip")
        buildZip(
            zip,
            listOf(
                "docs/" to null,
                "docs/readme.txt" to "hello",
                "image.png" to "0123456789",
            ),
        )
        val listing = ZipArchive.list(zip.path)
        assertFalse(listing.truncated)
        assertEquals(listOf("docs/", "docs/readme.txt", "image.png"), listing.entries.map { it.name })
        assertTrue(listing.entries.first().isDirectory)
        assertEquals(5L, listing.entries[1].size)
        assertTrue(listing.entries.all { it.isSafe })

        val limited = ZipArchive.list(zip.path, limit = 2)
        assertEquals(2, limited.entries.size)
        assertTrue(limited.truncated)
    }

    @Test
    fun extractsNestedEntriesIntoDestination() = withTempDir { dir ->
        val zip = File(dir, "nested.zip")
        buildZip(
            zip,
            listOf(
                "docs/" to null,
                "docs/a.txt" to "alpha",
                "docs/sub/" to null,
                "docs/sub/b.txt" to "beta",
            ),
        )
        val dest = File(dir, "out")
        val summary = ZipArchive.extract(zip.path, dest.path)
        assertEquals(2, summary.extractedFiles)
        assertEquals(2, summary.extractedDirs)
        assertEquals(0, summary.skippedUnsafe)
        assertEquals(0, summary.failed)
        assertEquals("alpha", File(dest, "docs/a.txt").readText())
        assertEquals("beta", File(dest, "docs/sub/b.txt").readText())
    }

    @Test
    fun blocksZipSlipAndAbsolutePaths() = withTempDir { dir ->
        val zip = File(dir, "evil.zip")
        buildZip(
            zip,
            listOf(
                "../escape.txt" to "bad",
                "/abs.txt" to "bad",
                "C:\\win.txt" to "bad",
                "..\\back.txt" to "bad",
                "safe/ok.txt" to "ok",
            ),
        )
        val dest = File(dir, "dest")
        val summary = ZipArchive.extract(zip.path, dest.path)
        assertEquals(1, summary.extractedFiles)
        assertEquals(4, summary.skippedUnsafe)
        assertEquals(0, summary.failed)
        assertTrue(File(dest, "safe/ok.txt").exists())
        assertFalse(File(dir, "escape.txt").exists())
        assertFalse(File(dir, "back.txt").exists())

        val listing = ZipArchive.list(zip.path)
        assertEquals(4, listing.entries.count { !it.isSafe })
    }

    @Test
    fun rejectsCredibleEntryNamesAndCorruptArchive() = withTempDir { dir ->
        assertTrue(ZipArchive.isSafeEntryName("a/b.txt"))
        assertTrue(ZipArchive.isSafeEntryName("a..b/c.txt"))
        assertFalse(ZipArchive.isSafeEntryName(""))
        assertFalse(ZipArchive.isSafeEntryName("a/../../b.txt"))
        assertFalse(ZipArchive.isSafeEntryName("a/b\u0000c"))
        assertFalse(ZipArchive.isSafeEntryName("/etc/passwd"))
        assertFalse(ZipArchive.isSafeEntryName("D:/secret.txt"))

        val broken = File(dir, "broken.zip")
        broken.writeText("not a zip")
        assertFailsWith<IOException> { ZipArchive.list(broken.path) }
        assertFailsWith<IOException> { ZipArchive.extract(broken.path, File(dir, "out").path) }
    }

    @Test
    fun extractNormalizesBackslashesAndHandlesEmptyArchive() = withTempDir { dir ->
        val zip = File(dir, "win.zip")
        buildZip(zip, listOf("dir\\sub\\a.txt" to "ok"))
        val dest = File(dir, "nested/out")
        val summary = ZipArchive.extract(zip.path, dest.path)
        assertEquals(1, summary.extractedFiles)
        assertEquals(0, summary.skippedUnsafe)
        assertEquals(0, summary.failed)
        assertEquals("ok", File(dest, "dir/sub/a.txt").readText())

        val emptyZip = File(dir, "empty.zip")
        buildZip(emptyZip, emptyList())
        val emptyDest = File(dir, "empty-out")
        val empty = ZipArchive.extract(emptyZip.path, emptyDest.path)
        assertEquals(ExtractSummary(0, 0, 0, 0), empty)
        assertTrue(emptyDest.isDirectory)
    }
}
