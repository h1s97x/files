package com.zenkit.files.domain

import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ArchiveFormatsTest {
    private fun withTempDir(block: (File) -> Unit) {
        val dir = Files.createTempDirectory("zenkit-archive-test").toFile()
        try {
            block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun supportsZipAndSevenZNames() {
        assertTrue(ZipArchive.isSupportedName("a.zip"))
        assertTrue(ZipArchive.isSupportedName("A.ZIP"))
        assertTrue(ZipArchive.isSupportedName("b.7z"))
        assertFalse(ZipArchive.isSupportedName("c.rar"))
        assertFalse(ZipArchive.isSupportedName("d.tar.gz"))
        assertFalse(ZipArchive.isSupportedName("zip"))
    }

    @Test
    fun readsAndExtractsAesEncryptedZip() = withTempDir { dir ->
        val zip = File(dir, "aes.zip")
        ArchiveFixtures.encryptedZip(
            file = zip,
            entryName = "secret/note.txt",
            content = "aes-content",
            password = "secret",
            method = EncryptionMethod.AES,
        )
        val missing = assertFailsWith<ArchivePasswordException> { ZipArchive.list(zip.path) }
        assertFalse(missing.wrong)
        val wrongListing = ZipArchive.list(zip.path, password = "wrong")
        assertTrue(wrongListing.encrypted)

        val listing = ZipArchive.list(zip.path, password = "secret")
        assertTrue(listing.encrypted)
        assertEquals(ArchiveFormat.ZIP, listing.format)
        assertEquals(listOf("secret/note.txt"), listing.entries.map { it.name })
        assertEquals("aes-content".length.toLong(), listing.entries.single().size)

        val noPass = assertFailsWith<ArchivePasswordException> {
            ZipArchive.extract(zip.path, File(dir, "out-missing").path)
        }
        assertFalse(noPass.wrong)
        val wrong = assertFailsWith<ArchivePasswordException> {
            ZipArchive.extract(zip.path, File(dir, "out-wrong").path, password = "wrong")
        }
        assertTrue(wrong.wrong)
        assertFalse(File(dir, "out-wrong/secret/note.txt").exists())

        val dest = File(dir, "out")
        val progress = ArrayList<Pair<Int, Int>>()
        val summary = ZipArchive.extract(zip.path, dest.path, password = "secret") { done, total, _ ->
            progress += done to total
        }
        assertEquals(1, summary.extractedFiles)
        assertEquals(0, summary.failed)
        assertEquals(0, summary.skippedUnsafe)
        assertEquals("aes-content", File(dest, "secret/note.txt").readText())
        assertEquals(listOf(1 to 1), progress)
    }

    @Test
    fun readsAndExtractsZipCryptoEncryptedZip() = withTempDir { dir ->
        val zip = File(dir, "legacy.zip")
        ArchiveFixtures.encryptedZip(
            file = zip,
            entryName = "legacy.txt",
            content = "legacy-content",
            password = "pass123",
            method = EncryptionMethod.ZIP_STANDARD,
        )
        val listing = ZipArchive.list(zip.path, password = "pass123")
        assertTrue(listing.encrypted)
        assertEquals(listOf("legacy.txt"), listing.entries.map { it.name })

        val wrong = assertFailsWith<ArchivePasswordException> {
            ZipArchive.extract(zip.path, File(dir, "out-wrong").path, password = "bad")
        }
        assertTrue(wrong.wrong)
        val dest = File(dir, "out")
        val summary = ZipArchive.extract(zip.path, dest.path, password = "pass123")
        assertEquals(1, summary.extractedFiles)
        assertEquals("legacy-content", File(dest, "legacy.txt").readText())
    }

    @Test
    fun readsAndExtractsZip64Archive() = withTempDir { dir ->
        val zip = File(dir, "big.zip")
        ArchiveFixtures.zip64SingleFile(zip, "zip64/data.txt", "zip64-payload")
        val listing = ZipArchive.list(zip.path)
        assertEquals(ArchiveFormat.ZIP, listing.format)
        assertFalse(listing.encrypted)
        assertFalse(listing.truncated)
        val entry = listing.entries.single()
        assertEquals("zip64/data.txt", entry.name)
        assertEquals("zip64-payload".length.toLong(), entry.size)
        assertTrue(entry.isSafe)

        val dest = File(dir, "out")
        val summary = ZipArchive.extract(zip.path, dest.path)
        assertEquals(1, summary.extractedFiles)
        assertEquals(0, summary.failed)
        assertEquals("zip64-payload", File(dest, "zip64/data.txt").readText())
    }

    @Test
    fun listsAndExtractsSevenZArchive() = withTempDir { dir ->
        val archive = File(dir, "bundle.7z")
        ArchiveFixtures.sevenZ(
            archive,
            listOf(
                "docs/" to null,
                "docs/a.txt" to "alpha",
                "docs/sub/b.txt" to "beta",
            ),
        )
        val listing = ZipArchive.list(archive.path)
        assertEquals(ArchiveFormat.SEVEN_Z, listing.format)
        assertFalse(listing.encrypted)
        assertFalse(listing.truncated)
        assertEquals(listOf("docs/", "docs/a.txt", "docs/sub/b.txt"), listing.entries.map { it.name })
        val dirEntry = listing.entries.first()
        assertTrue(dirEntry.isDirectory)
        assertEquals("alpha".length.toLong(), listing.entries[1].size)
        assertTrue(listing.entries[1].modifiedTime > 0L)
        assertTrue(listing.entries.all { it.isSafe })

        val limited = ZipArchive.list(archive.path, limit = 2)
        assertEquals(2, limited.entries.size)
        assertTrue(limited.truncated)

        val dest = File(dir, "out")
        val progress = ArrayList<String>()
        val summary = ZipArchive.extract(archive.path, dest.path) { done, total, name ->
            progress += "$done/$total:$name"
        }
        assertEquals(2, summary.extractedFiles)
        assertEquals(1, summary.extractedDirs)
        assertEquals(0, summary.failed)
        assertEquals(0, summary.skippedUnsafe)
        assertEquals("alpha", File(dest, "docs/a.txt").readText())
        assertEquals("beta", File(dest, "docs/sub/b.txt").readText())
        assertEquals(
            listOf("1/3:docs/", "2/3:docs/a.txt", "3/3:docs/sub/b.txt"),
            progress,
        )
    }

    @Test
    fun blocksUnsafeSevenZEntriesAndReportsProgress() = withTempDir { dir ->
        val archive = File(dir, "evil.7z")
        ArchiveFixtures.sevenZ(
            archive,
            listOf(
                "../escape.txt" to "bad",
                "safe/ok.txt" to "ok",
            ),
        )
        val listing = ZipArchive.list(archive.path)
        assertFalse(listing.entries[0].isSafe)
        assertTrue(listing.entries[1].isSafe)

        val dest = File(dir, "dest")
        val progress = ArrayList<Pair<Int, Int>>()
        val summary = ZipArchive.extract(archive.path, dest.path) { done, total, _ ->
            progress += done to total
        }
        assertEquals(1, summary.extractedFiles)
        assertEquals(1, summary.skippedUnsafe)
        assertEquals(0, summary.failed)
        assertEquals("ok", File(dest, "safe/ok.txt").readText())
        assertFalse(File(dir, "escape.txt").exists())
        assertEquals(listOf(1 to 2, 2 to 2), progress)
    }

    @Test
    fun handlesEncryptedSevenZAndWrongPassword() = withTempDir { dir ->
        val archive = File(dir, "secret.7z")
        ArchiveFixtures.sevenZ(
            archive,
            listOf("note.txt" to "seven-content"),
            password = "pass123",
        )
        val listing = ZipArchive.list(archive.path)
        assertEquals(ArchiveFormat.SEVEN_Z, listing.format)
        assertEquals(listOf("note.txt"), listing.entries.map { it.name })

        val missing = assertFailsWith<ArchivePasswordException> {
            ZipArchive.extract(archive.path, File(dir, "out-missing").path)
        }
        assertFalse(missing.wrong)
        val wrong = assertFailsWith<ArchivePasswordException> {
            ZipArchive.extract(archive.path, File(dir, "out-wrong").path, password = "bad")
        }
        assertTrue(wrong.wrong)
        assertFalse(File(dir, "out-wrong/note.txt").exists())

        val dest = File(dir, "out")
        val summary = ZipArchive.extract(archive.path, dest.path, password = "pass123")
        assertEquals(1, summary.extractedFiles)
        assertEquals(0, summary.failed)
        assertEquals("seven-content", File(dest, "note.txt").readText())
    }

    @Test
    fun rejectsCorruptSevenZArchive() = withTempDir { dir ->
        val archive = File(dir, "broken.7z")
        archive.writeText("not a 7z archive")
        assertFailsWith<IOException> { ZipArchive.list(archive.path) }
        assertFailsWith<IOException> { ZipArchive.extract(archive.path, File(dir, "out").path) }
    }
}
