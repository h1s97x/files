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
    fun supportsArchiveNames() {
        assertTrue(ZipArchive.isSupportedName("a.zip"))
        assertTrue(ZipArchive.isSupportedName("A.ZIP"))
        assertTrue(ZipArchive.isSupportedName("b.7z"))
        assertTrue(ZipArchive.isSupportedName("c.tar"))
        assertTrue(ZipArchive.isSupportedName("c.tar.gz"))
        assertTrue(ZipArchive.isSupportedName("c.tgz"))
        assertTrue(ZipArchive.isSupportedName("c.tar.bz2"))
        assertTrue(ZipArchive.isSupportedName("c.tbz2"))
        assertTrue(ZipArchive.isSupportedName("c.tbz"))
        assertTrue(ZipArchive.isSupportedName("c.tar.xz"))
        assertTrue(ZipArchive.isSupportedName("c.txz"))
        assertTrue(ZipArchive.isSupportedName("c.gz"))
        assertTrue(ZipArchive.isSupportedName("c.bz2"))
        assertTrue(ZipArchive.isSupportedName("c.xz"))
        assertTrue(ZipArchive.isSupportedName("c.zip.001"))
        assertTrue(ZipArchive.isSupportedName("c.tar.gz.001"))
        assertTrue(ZipArchive.isSupportedName("c.7z.001"))
        assertTrue(ZipArchive.isSupportedName("c.z01"))
        assertTrue(ZipArchive.isSupportedName("c.Z02"))
        assertFalse(ZipArchive.isSupportedName("c.rar"))
        assertFalse(ZipArchive.isSupportedName("c.rar.001"))
        assertFalse(ZipArchive.isSupportedName("c.001"))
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
    fun listsAndExtractsTarArchive() = withTempDir { dir ->
        val archive = File(dir, "bundle.tar")
        ArchiveFixtures.tar(
            archive,
            listOf(
                "docs/" to null,
                "docs/a.txt" to "alpha",
                "docs/sub/b.txt" to "beta",
            ),
        )
        val listing = ZipArchive.list(archive.path)
        assertEquals(ArchiveFormat.TAR, listing.format)
        assertFalse(listing.encrypted)
        assertFalse(listing.truncated)
        assertEquals(listOf("docs/", "docs/a.txt", "docs/sub/b.txt"), listing.entries.map { it.name })
        assertTrue(listing.entries.first().isDirectory)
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
    fun blocksUnsafeTarEntriesAndSymlinks() = withTempDir { dir ->
        val archive = File(dir, "evil.tar")
        ArchiveFixtures.tar(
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

        val linkArchive = File(dir, "link.tar")
        ArchiveFixtures.tarWithSymlink(linkArchive, "link.txt", "../../etc/passwd", "ok.txt", "fine")
        val linkListing = ZipArchive.list(linkArchive.path)
        assertFalse(linkListing.entries[0].isSafe)
        assertTrue(linkListing.entries[1].isSafe)
        val linkDest = File(dir, "link-out")
        val linkSummary = ZipArchive.extract(linkArchive.path, linkDest.path)
        assertEquals(1, linkSummary.extractedFiles)
        assertEquals(1, linkSummary.skippedUnsafe)
        assertFalse(File(linkDest, "link.txt").exists())
        assertEquals("fine", File(linkDest, "ok.txt").readText())
    }

    @Test
    fun listsAndExtractsCompressedTarArchives() = withTempDir { dir ->
        val cases = listOf(
            Triple("bundle.tar.gz", TarFixtureCompression.GZIP, ArchiveFormat.TAR_GZ),
            Triple("bundle.tgz", TarFixtureCompression.GZIP, ArchiveFormat.TAR_GZ),
            Triple("bundle.tar.bz2", TarFixtureCompression.BZIP2, ArchiveFormat.TAR_BZ2),
            Triple("bundle.tbz2", TarFixtureCompression.BZIP2, ArchiveFormat.TAR_BZ2),
            Triple("bundle.tbz", TarFixtureCompression.BZIP2, ArchiveFormat.TAR_BZ2),
            Triple("bundle.tar.xz", TarFixtureCompression.XZ, ArchiveFormat.TAR_XZ),
            Triple("bundle.txz", TarFixtureCompression.XZ, ArchiveFormat.TAR_XZ),
        )
        for ((name, compression, format) in cases) {
            val archive = File(dir, name)
            ArchiveFixtures.tar(
                archive,
                listOf("docs/" to null, "docs/a.txt" to "alpha"),
                compression,
            )
            val listing = ZipArchive.list(archive.path)
            assertEquals(format, listing.format)
            assertEquals(listOf("docs/", "docs/a.txt"), listing.entries.map { it.name })
            val dest = File(dir, "$name.out")
            val summary = ZipArchive.extract(archive.path, dest.path)
            assertEquals(1, summary.extractedFiles)
            assertEquals(1, summary.extractedDirs)
            assertEquals(0, summary.failed)
            assertEquals("alpha", File(dest, "docs/a.txt").readText())
        }
    }

    @Test
    fun listsAndExtractsSingleFileCompressedArchives() = withTempDir { dir ->
        val content = "single-payload-数据"
        val gz = File(dir, "note.txt.gz")
        ArchiveFixtures.gzip(gz, content)
        val bz = File(dir, "note.txt.bz2")
        ArchiveFixtures.bzip2(bz, content)
        val xz = File(dir, "note.txt.xz")
        ArchiveFixtures.xz(xz, content)
        val cases = listOf(gz to ArchiveFormat.GZIP, bz to ArchiveFormat.BZIP2, xz to ArchiveFormat.XZ)
        for ((archive, format) in cases) {
            val listing = ZipArchive.list(archive.path)
            assertEquals(format, listing.format)
            assertFalse(listing.encrypted)
            val entry = listing.entries.single()
            assertEquals("note.txt", entry.name)
            assertEquals(content.toByteArray().size.toLong(), entry.size)
            assertTrue(entry.isSafe)

            val dest = File(dir, "${archive.name}.out")
            val progress = ArrayList<String>()
            val summary = ZipArchive.extract(archive.path, dest.path) { done, total, name ->
                progress += "$done/$total:$name"
            }
            assertEquals(1, summary.extractedFiles)
            assertEquals(0, summary.failed)
            assertEquals(content, File(dest, "note.txt").readText())
            assertEquals(listOf("1/1:note.txt"), progress)
        }
    }

    @Test
    fun rejectsCorruptTarAndCompressedArchives() = withTempDir { dir ->
        listOf("broken.tar.gz", "broken.gz", "broken.bz2", "broken.xz").forEach { name ->
            val archive = File(dir, name)
            archive.writeText("not an archive")
            assertFailsWith<IOException> { ZipArchive.list(archive.path) }
            assertFailsWith<IOException> { ZipArchive.extract(archive.path, File(dir, "$name.out").path) }
        }
    }

    @Test
    fun createsEncryptedZipWithDirectories() = withTempDir { dir ->
        val folder = File(dir, "data").apply { mkdirs() }
        File(folder, "a.txt").writeText("alpha")
        File(folder, "sub").mkdirs()
        File(folder, "sub/b.txt").writeText("beta")
        val encrypted = File(dir, "secret.zip")
        val progress = ArrayList<Pair<Int, Int>>()
        val summary = ZipArchive.compress(listOf(folder.path), encrypted.path, password = "pw-123") { done, total, _ ->
            progress += done to total
        }
        assertEquals(2, summary.files)
        assertEquals(2, summary.dirs)
        assertFalse(File(dir, "secret.zip.part").exists())
        assertEquals(listOf(1 to 4, 2 to 4, 3 to 4, 4 to 4), progress)

        val missing = assertFailsWith<ArchivePasswordException> { ZipArchive.list(encrypted.path) }
        assertFalse(missing.wrong)
        val listing = ZipArchive.list(encrypted.path, password = "pw-123")
        assertTrue(listing.encrypted)
        assertEquals(ArchiveFormat.ZIP, listing.format)
        assertEquals(
            listOf("data/", "data/a.txt", "data/sub/", "data/sub/b.txt"),
            listing.entries.map { it.name },
        )

        val dest = File(dir, "out")
        val extracted = ZipArchive.extract(encrypted.path, dest.path, password = "pw-123")
        assertEquals(2, extracted.extractedFiles)
        assertEquals(2, extracted.extractedDirs)
        assertEquals(0, extracted.failed)
        assertEquals("alpha", File(dest, "data/a.txt").readText())
        assertEquals("beta", File(dest, "data/sub/b.txt").readText())

        val wrong = assertFailsWith<ArchivePasswordException> {
            ZipArchive.extract(encrypted.path, File(dir, "bad").path, password = "nope")
        }
        assertTrue(wrong.wrong)
        assertFalse(File(dir, "bad/data/a.txt").exists())
    }

    @Test
    fun compressWithBlankPasswordStaysUnencrypted() = withTempDir { dir ->
        val source = File(dir, "a.txt").apply { writeText("alpha") }
        val archive = File(dir, "plain.zip")
        ZipArchive.compress(listOf(source.path), archive.path, password = "")
        val listing = ZipArchive.list(archive.path)
        assertFalse(listing.encrypted)
        val dest = File(dir, "out")
        val summary = ZipArchive.extract(archive.path, dest.path)
        assertEquals(1, summary.extractedFiles)
        assertEquals("alpha", File(dest, "a.txt").readText())
    }

    @Test
    fun createsPlainAndEncryptedSevenZArchives() = withTempDir { dir ->
        val folder = File(dir, "data").apply { mkdirs() }
        File(folder, "a.txt").writeText("alpha")
        File(folder, "sub").mkdirs()
        File(folder, "sub/b.txt").writeText("beta")

        val plain = File(dir, "plain.7z")
        val summary = ZipArchive.compress(listOf(folder.path), plain.path, format = CompressFormat.SEVEN_Z)
        assertEquals(2, summary.files)
        assertEquals(2, summary.dirs)
        val listing = ZipArchive.list(plain.path)
        assertEquals(ArchiveFormat.SEVEN_Z, listing.format)
        val dest = File(dir, "plain-out")
        val extracted = ZipArchive.extract(plain.path, dest.path)
        assertEquals(2, extracted.extractedFiles)
        assertEquals(2, extracted.extractedDirs)
        assertEquals("alpha", File(dest, "data/a.txt").readText())
        assertEquals("beta", File(dest, "data/sub/b.txt").readText())

        val encrypted = File(dir, "secret.7z")
        ZipArchive.compress(listOf(folder.path), encrypted.path, format = CompressFormat.SEVEN_Z, password = "pw-123")
        val encListing = ZipArchive.list(encrypted.path)
        assertEquals(ArchiveFormat.SEVEN_Z, encListing.format)
        assertEquals(
            listOf("data/", "data/a.txt", "data/sub/", "data/sub/b.txt"),
            encListing.entries.map { it.name },
        )
        val missing = assertFailsWith<ArchivePasswordException> {
            ZipArchive.extract(encrypted.path, File(dir, "enc-missing").path)
        }
        assertFalse(missing.wrong)
        val wrong = assertFailsWith<ArchivePasswordException> {
            ZipArchive.extract(encrypted.path, File(dir, "enc-wrong").path, password = "bad")
        }
        assertTrue(wrong.wrong)
        val encDest = File(dir, "enc-out")
        val encExtracted = ZipArchive.extract(encrypted.path, encDest.path, password = "pw-123")
        assertEquals(2, encExtracted.extractedFiles)
        assertEquals("beta", File(encDest, "data/sub/b.txt").readText())
    }

    @Test
    fun rejectsCorruptSevenZArchive() = withTempDir { dir ->
        val archive = File(dir, "broken.7z")
        archive.writeText("not a 7z archive")
        assertFailsWith<IOException> { ZipArchive.list(archive.path) }
        assertFailsWith<IOException> { ZipArchive.extract(archive.path, File(dir, "out").path) }
    }

    @Test
    fun listsAndExtractsNumberedSplitZip() = withTempDir { dir ->
        val payload = (0 until 400).joinToString("") { "line-$it-abcdefghijklmnopqrstuvwxyz0123456789\n" }
        val source = File(dir, "big.txt").apply { writeText(payload) }
        val full = File(dir, "full.zip")
        ZipArchive.compress(listOf(source.path), full.path)
        val parts = ArchiveFixtures.split(full, 100)
        assertTrue(parts.size > 2)
        assertEquals("full.zip.001", parts.first().name)
        assertFalse(full.exists())

        val listing = ZipArchive.list(parts.first().path)
        assertEquals(ArchiveFormat.ZIP, listing.format)
        assertEquals(listOf("big.txt"), listing.entries.map { it.name })
        assertEquals(payload.length.toLong(), listing.entries.single().size)

        // 从任意后续分卷打开也定位到 .001 锚点读取完整分卷集合。
        val fromSecond = ZipArchive.list(parts[1].path)
        assertEquals(listOf("big.txt"), fromSecond.entries.map { it.name })

        val dest = File(dir, "out")
        val summary = ZipArchive.extract(parts[1].path, dest.path)
        assertEquals(1, summary.extractedFiles)
        assertEquals(0, summary.failed)
        assertEquals(payload, File(dest, "big.txt").readText())
    }

    @Test
    fun listsAndExtractsNumberedSplitSevenZ() = withTempDir { dir ->
        val big = (0 until 300).joinToString("\n") { "seven-line-$it-0123456789" }
        val archive = File(dir, "bundle.7z")
        ArchiveFixtures.sevenZ(archive, listOf("a.txt" to "alpha", "sub/b.txt" to big))
        val parts = ArchiveFixtures.split(archive, 256)
        assertTrue(parts.size > 2)

        val listing = ZipArchive.list(parts.first().path)
        assertEquals(ArchiveFormat.SEVEN_Z, listing.format)
        assertEquals(listOf("a.txt", "sub/b.txt"), listing.entries.map { it.name })

        val dest = File(dir, "out")
        val progress = ArrayList<Pair<Int, Int>>()
        val summary = ZipArchive.extract(parts[1].path, dest.path) { done, total, _ ->
            progress += done to total
        }
        assertEquals(2, summary.extractedFiles)
        assertEquals(0, summary.failed)
        assertEquals("alpha", File(dest, "a.txt").readText())
        assertEquals(big, File(dest, "sub/b.txt").readText())
        assertEquals(listOf(1 to 2, 2 to 2), progress)
    }

    @Test
    fun listsAndExtractsSplitTarGzAndGzipStreams() = withTempDir { dir ->
        val tarGz = File(dir, "pack.tar.gz")
        ArchiveFixtures.tar(tarGz, listOf("a.txt" to "alpha", "b.txt" to "beta"), TarFixtureCompression.GZIP)
        val tarParts = ArchiveFixtures.split(tarGz, 32)
        assertTrue(tarParts.size > 1)
        val tarListing = ZipArchive.list(tarParts.first().path)
        assertEquals(ArchiveFormat.TAR_GZ, tarListing.format)
        assertEquals(listOf("a.txt", "b.txt"), tarListing.entries.map { it.name })
        val tarDest = File(dir, "tar-out")
        val tarSummary = ZipArchive.extract(tarParts.first().path, tarDest.path)
        assertEquals(2, tarSummary.extractedFiles)
        assertEquals("alpha", File(tarDest, "a.txt").readText())
        assertEquals("beta", File(tarDest, "b.txt").readText())

        val gz = File(dir, "note.txt.gz")
        ArchiveFixtures.gzip(gz, "hello-split-gzip")
        ArchiveFixtures.split(gz, 8)
        val gzPart = File(dir, "note.txt.gz.001")
        assertTrue(File(dir, "note.txt.gz.002").isFile)
        val gzListing = ZipArchive.list(gzPart.path)
        assertEquals(ArchiveFormat.GZIP, gzListing.format)
        assertEquals(listOf("note.txt"), gzListing.entries.map { it.name })
        assertEquals("hello-split-gzip".length.toLong(), gzListing.entries.single().size)
        val gzDest = File(dir, "gz-out")
        val gzSummary = ZipArchive.extract(gzPart.path, gzDest.path)
        assertEquals(1, gzSummary.extractedFiles)
        assertEquals("hello-split-gzip", File(gzDest, "note.txt").readText())
    }

    @Test
    fun listsAndExtractsClassicSplitZip() = withTempDir { dir ->
        val sb = StringBuilder(160_000)
        var seed = 12_345
        while (sb.length < 160_000) {
            seed = (seed * 1_103_515_245 + 12_345) and 0x7fffffff
            sb.append(('a'.code + seed % 26).toChar())
        }
        val content = sb.toString()
        val main = ArchiveFixtures.splitZipClassic(File(dir, "classic.zip"), "data.bin", content.toByteArray())
        val z01 = File(dir, "classic.z01")
        assertTrue(main.isFile)
        assertTrue(z01.isFile)
        assertTrue(File(dir, "classic.z02").isFile)
        assertFalse(File(dir, "data.bin").exists())

        for (entryPath in listOf(z01.path, main.path)) {
            val listing = ZipArchive.list(entryPath)
            assertEquals(ArchiveFormat.ZIP, listing.format)
            assertEquals(listOf("data.bin"), listing.entries.map { it.name })
            assertEquals(content.length.toLong(), listing.entries.single().size)
        }
        val dest = File(dir, "out")
        val summary = ZipArchive.extract(z01.path, dest.path)
        assertEquals(1, summary.extractedFiles)
        assertEquals(0, summary.failed)
        assertEquals(content, File(dest, "data.bin").readText())
    }

    @Test
    fun cancelsExtractionMidCopyAndRemovesPartialFile() = withTempDir { dir ->
        val payload = ByteArray(200 * 1024)
        java.util.Random(7).nextBytes(payload)
        val source = File(dir, "big.bin").apply { writeBytes(payload) }
        val archive = File(dir, "big.zip")
        ZipArchive.compress(listOf(source.path), archive.path)
        val dest = File(dir, "out")
        var checks = 0
        assertFailsWith<ArchiveCancelException> {
            ZipArchive.extract(archive.path, dest.path, isCancelled = { ++checks > 2 })
        }
        assertFalse(File(dest, "big.bin").exists())
    }

    @Test
    fun cancelsCompressionAndRemovesTempFile() = withTempDir { dir ->
        val payload = ByteArray(200 * 1024)
        java.util.Random(9).nextBytes(payload)
        val source = File(dir, "big.bin").apply { writeBytes(payload) }
        val target = File(dir, "out.zip")
        var checks = 0
        assertFailsWith<ArchiveCancelException> {
            ZipArchive.compress(listOf(source.path), target.path, isCancelled = { ++checks > 2 })
        }
        assertFalse(target.exists())
        assertFalse(File(dir, "out.zip.part").exists())
    }

    @Test
    fun extractsSingleEntryFromZipSevenZTarAndCompressedArchives() = withTempDir { dir ->
        val payload = "single-entry-内容"
        val zip = File(dir, "two.zip")
        java.util.zip.ZipOutputStream(zip.outputStream()).use { out ->
            out.putNextEntry(java.util.zip.ZipEntry("a.txt"))
            out.write("first".toByteArray())
            out.closeEntry()
            out.putNextEntry(java.util.zip.ZipEntry("sub/b.txt"))
            out.write(payload.toByteArray())
            out.closeEntry()
        }
        val zipDest = File(dir, "zip-out/only.txt")
        ZipArchive.extractEntry(zip.path, "sub/b.txt", zipDest.path)
        assertEquals(payload, zipDest.readText())
        assertFalse(File(dir, "zip-out/a.txt").exists())
        assertFalse(File(dir, "zip-out/sub/b.txt").exists())
        assertFailsWith<java.io.FileNotFoundException> {
            ZipArchive.extractEntry(zip.path, "missing.txt", File(dir, "zip-out/miss.txt").path)
        }
        assertFalse(File(dir, "zip-out/miss.txt").exists())
        assertFailsWith<IOException> {
            ZipArchive.extractEntry(zip.path, "../evil.txt", File(dir, "zip-out/evil.txt").path)
        }

        val tar = File(dir, "bundle.tar")
        ArchiveFixtures.tar(tar, listOf("a.txt" to "first", "sub/b.txt" to payload))
        val tarDest = File(dir, "tar-out/b.txt")
        ZipArchive.extractEntry(tar.path, "sub/b.txt", tarDest.path)
        assertEquals(payload, tarDest.readText())
        assertFalse(File(dir, "tar-out/a.txt").exists())

        val seven = File(dir, "bundle.7z")
        ArchiveFixtures.sevenZ(seven, listOf("a.txt" to "first", "sub/b.txt" to payload))
        val sevenDest = File(dir, "seven-out/b.txt")
        ZipArchive.extractEntry(seven.path, "sub/b.txt", sevenDest.path)
        assertEquals(payload, sevenDest.readText())
        assertFalse(File(dir, "seven-out/a.txt").exists())

        val gz = File(dir, "note.txt.gz")
        ArchiveFixtures.gzip(gz, payload)
        val gzDest = File(dir, "gz-out/note.txt")
        ZipArchive.extractEntry(gz.path, "note.txt", gzDest.path)
        assertEquals(payload, gzDest.readText())
        assertFailsWith<java.io.FileNotFoundException> {
            ZipArchive.extractEntry(gz.path, "other.txt", File(dir, "gz-out/other.txt").path)
        }
    }

    @Test
    fun extractSingleEntryFromEncryptedZipRequiresPassword() = withTempDir { dir ->
        val zip = File(dir, "aes.zip")
        ArchiveFixtures.encryptedZip(
            file = zip,
            entryName = "secret/note.txt",
            content = "aes-single",
            password = "secret",
            method = EncryptionMethod.AES,
        )
        val missing = assertFailsWith<ArchivePasswordException> {
            ZipArchive.extractEntry(zip.path, "secret/note.txt", File(dir, "out1/note.txt").path)
        }
        assertFalse(missing.wrong)
        val wrong = assertFailsWith<ArchivePasswordException> {
            ZipArchive.extractEntry(zip.path, "secret/note.txt", File(dir, "out2/note.txt").path, password = "bad")
        }
        assertTrue(wrong.wrong)
        assertFalse(File(dir, "out2/note.txt").exists())
        val okDest = File(dir, "out3/note.txt")
        ZipArchive.extractEntry(zip.path, "secret/note.txt", okDest.path, password = "secret")
        assertEquals("aes-single", okDest.readText())
    }
}
