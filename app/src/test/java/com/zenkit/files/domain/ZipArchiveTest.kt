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

    @Test
    fun compressFilesAndDirsRoundTripsWithProgress() = withTempDir { dir ->
        val folder = File(dir, "folder").apply { mkdirs() }
        File(folder, "a.txt").writeText("alpha")
        File(folder, "empty").mkdirs()
        val sub = File(folder, "sub").apply { mkdirs() }
        File(sub, "b.txt").writeText("beta")
        val note = File(dir, "note.txt").apply { writeText("note") }
        val zip = File(dir, "out.zip")

        val progress = ArrayList<Triple<Int, Int, String>>()
        val summary = ZipArchive.compress(listOf(folder.path, note.path), zip.path) { done, total, name ->
            progress.add(Triple(done, total, name))
        }
        assertEquals(3, summary.files)
        assertEquals(3, summary.dirs)
        assertEquals(6, progress.size)
        assertEquals(1, progress.first().first)
        assertEquals(6, progress.last().first)
        assertEquals(6, progress.last().second)
        assertTrue(progress.zipWithNext().all { (a, b) -> b.first == a.first + 1 && a.second == b.second })
        assertEquals(
            listOf(
                "folder/",
                "folder/a.txt",
                "folder/empty/",
                "folder/sub/",
                "folder/sub/b.txt",
                "note.txt",
            ),
            ZipArchive.list(zip.path).entries.map { it.name },
        )

        val dest = File(dir, "roundtrip")
        val extracted = ZipArchive.extract(zip.path, dest.path)
        assertEquals(3, extracted.extractedFiles)
        assertEquals(3, extracted.extractedDirs)
        assertEquals("alpha", File(dest, "folder/a.txt").readText())
        assertEquals("beta", File(dest, "folder/sub/b.txt").readText())
        assertEquals("note", File(dest, "note.txt").readText())
        assertTrue(File(dest, "folder/empty").isDirectory)
    }

    @Test
    fun compressSkipsArchiveInsideSourceAndDisambiguatesRootNames() = withTempDir { dir ->
        val p1 = File(dir, "one").apply { mkdirs() }
        val p2 = File(dir, "two").apply { mkdirs() }
        File(p1, "same.txt").writeText("1")
        File(p2, "same.txt").writeText("2")
        val zip = File(dir, "dup.zip")
        val summary = ZipArchive.compress(listOf(File(p1, "same.txt").path, File(p2, "same.txt").path), zip.path)
        assertEquals(2, summary.files)
        assertEquals(listOf("same (1).txt", "same.txt"), ZipArchive.list(zip.path).entries.map { it.name }.sorted())

        val src = File(dir, "src").apply { mkdirs() }
        File(src, "a.txt").writeText("a")
        val inside = File(src, "inside.zip")
        val names = ArrayList<String>()
        val insideSummary = ZipArchive.compress(listOf(src.path), inside.path) { _, _, name -> names.add(name) }
        assertEquals(1, insideSummary.files)
        assertEquals(1, insideSummary.dirs)
        assertTrue(inside.exists())
        assertTrue(names.none { it.contains("inside.zip") || it.endsWith(".part") })
        assertFalse(File(src, "inside.zip.part").exists())
        assertEquals(listOf("src/", "src/a.txt"), ZipArchive.list(inside.path).entries.map { it.name })
    }

    @Test
    fun compressRejectsMissingSourcesAndExistingDestination() = withTempDir { dir ->
        val zip = File(dir, "out.zip")
        assertFailsWith<IOException> { ZipArchive.compress(emptyList(), zip.path) }
        assertFailsWith<IOException> { ZipArchive.compress(listOf(File(dir, "missing.txt").path), zip.path) }
        assertFalse(zip.exists())
        assertFalse(File(dir, "out.zip.part").exists())

        val source = File(dir, "a.txt").apply { writeText("a") }
        assertEquals(CompressSummary(files = 1, dirs = 0), ZipArchive.compress(listOf(source.path), zip.path))
        assertTrue(zip.exists())
        assertFailsWith<IOException> { ZipArchive.compress(listOf(source.path), zip.path) }
        assertEquals(listOf("a.txt"), ZipArchive.list(zip.path).entries.map { it.name })
        assertFalse(File(dir, "out.zip.part").exists())

        val locked = File(dir, "locked.zip").apply { writeText("keep") }
        assertFailsWith<IOException> { ZipArchive.compress(listOf(source.path), locked.path) }
        assertEquals("keep", locked.readText())
        assertFalse(File(dir, "locked.zip.part").exists())

        val missingDir = File(dir, "no-such-dir")
        assertFailsWith<IOException> { ZipArchive.compress(listOf(source.path), File(missingDir, "x.zip").path) }
        assertFalse(File(missingDir, "x.zip.part").exists())
    }

    @Test
    fun extractReportsProgressForSkippedAndFailedEntries() = withTempDir { dir ->
        val zip = File(dir, "entries.zip")
        buildZip(
            zip,
            listOf(
                "ok.txt" to "ok",
                "../evil.txt" to "bad",
                "sub/" to null,
            ),
        )
        val progress = ArrayList<Triple<Int, Int, String>>()
        val dest = File(dir, "out")
        val summary = ZipArchive.extract(zip.path, dest.path) { done, total, name ->
            progress.add(Triple(done, total, name))
        }
        assertEquals(1, summary.extractedFiles)
        assertEquals(1, summary.extractedDirs)
        assertEquals(1, summary.skippedUnsafe)
        assertEquals(listOf(1 to 3, 2 to 3, 3 to 3), progress.map { it.first to it.second })
        assertEquals(listOf("ok.txt", "../evil.txt", "sub/"), progress.map { it.third })
    }
}
