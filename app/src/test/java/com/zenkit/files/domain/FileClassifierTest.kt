package com.zenkit.files.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FileClassifierTest {

    private val root = "/storage/emulated/0"

    private fun file(path: String, size: Long = 1L) = FileEntry(
        path = path,
        name = PathUtils.nameOf(path),
        isDirectory = false,
        size = size,
        lastModified = 0L,
    )

    @Test
    fun extensionParsingIgnoresLeadingDotAndTrailingDot() {
        assertEquals("jpg", FileClassifier.extensionOf("IMG_001.JPG"))
        assertEquals("gz", FileClassifier.extensionOf("archive.tar.gz"))
        assertEquals("", FileClassifier.extensionOf(".nomedia"))
        assertEquals("", FileClassifier.extensionOf("note."))
        assertEquals("", FileClassifier.extensionOf("README"))
    }

    @Test
    fun kindsCoverCommonExtensions() {
        assertEquals(FileKind.IMAGE, FileClassifier.kindOf("a.png", false))
        assertEquals(FileKind.IMAGE, FileClassifier.kindOf("a.HEIC", false))
        assertEquals(FileKind.VIDEO, FileClassifier.kindOf("clip.mp4", false))
        assertEquals(FileKind.VIDEO, FileClassifier.kindOf("clip.rmvb", false))
        assertEquals(FileKind.AUDIO, FileClassifier.kindOf("song.flac", false))
        assertEquals(FileKind.AUDIO, FileClassifier.kindOf("voice.amr", false))
        assertEquals(FileKind.DOCUMENT, FileClassifier.kindOf("报告.docx", false))
        assertEquals(FileKind.DOCUMENT, FileClassifier.kindOf("readme.md", false))
        assertEquals(FileKind.ARCHIVE, FileClassifier.kindOf("pack.zip", false))
        assertEquals(FileKind.ARCHIVE, FileClassifier.kindOf("pack.tar.gz", false))
        assertEquals(FileKind.ARCHIVE, FileClassifier.kindOf("pack.tbz2", false))
        assertEquals(FileKind.ARCHIVE, FileClassifier.kindOf("pack.txz", false))
        assertEquals(FileKind.ARCHIVE, FileClassifier.kindOf("pack.zip.001", false))
        assertEquals(FileKind.ARCHIVE, FileClassifier.kindOf("pack.tar.gz.001", false))
        assertEquals(FileKind.ARCHIVE, FileClassifier.kindOf("pack.7z.002", false))
        assertEquals(FileKind.ARCHIVE, FileClassifier.kindOf("pack.z01", false))
        assertEquals(FileKind.ARCHIVE, FileClassifier.kindOf("pack.Z02", false))
        assertEquals(FileKind.OTHER, FileClassifier.kindOf("video.001", false))
        assertEquals(FileKind.OTHER, FileClassifier.kindOf("notes.z01.bin", false))
        assertEquals(FileKind.APK, FileClassifier.kindOf("app.apk", false))
        assertEquals(FileKind.APK, FileClassifier.kindOf("bundle.apks", false))
        assertEquals(FileKind.OTHER, FileClassifier.kindOf("data.bin", false))
        assertEquals(FileKind.OTHER, FileClassifier.kindOf("noext", false))
        assertEquals(FileKind.FOLDER, FileClassifier.kindOf("Documents", true))
        assertEquals(FileKind.FOLDER, FileClassifier.kindOf("Documents.zip", true))
    }

    @Test
    fun categoryMatchesByTypeAcrossStorage() {
        val photo = file("$root/DCIM/Camera/IMG_1.jpg")
        val video = file("$root/Movies/a.mp4")
        val song = file("$root/Music/a.mp3")
        val doc = file("$root/Documents/a.pdf")
        val apk = file("$root/Download/应用.apk")

        assertTrue(FileClassifier.matchesCategory(photo, HomeCategory.IMAGES, root))
        assertTrue(FileClassifier.matchesCategory(video, HomeCategory.VIDEOS, root))
        assertTrue(FileClassifier.matchesCategory(song, HomeCategory.AUDIO, root))
        assertTrue(FileClassifier.matchesCategory(doc, HomeCategory.DOCUMENTS, root))
        assertFalse(FileClassifier.matchesCategory(photo, HomeCategory.DOCUMENTS, root))
        // 下载目录里的安装包同时属于「下载」和「安装包」
        assertTrue(FileClassifier.matchesCategory(apk, HomeCategory.DOWNLOAD, root))
        assertTrue(FileClassifier.matchesCategory(apk, HomeCategory.APPS, root))
    }

    @Test
    fun downloadCategoryMatchesNestedFilesUnderDownload() {
        assertTrue(FileClassifier.matchesCategory(file("$root/Download/a.bin"), HomeCategory.DOWNLOAD, root))
        assertTrue(FileClassifier.matchesCategory(file("$root/Download/sub/b.bin"), HomeCategory.DOWNLOAD, root))
        assertFalse(FileClassifier.matchesCategory(file("$root/Downloads/a.bin"), HomeCategory.DOWNLOAD, root))
        assertFalse(FileClassifier.matchesCategory(file("$root/DCIM/a.bin"), HomeCategory.DOWNLOAD, root))
    }

    @Test
    fun directoriesNeverMatchFileCategories() {
        val folder = FileEntry("$root/Download/相册", "相册", true, 0L, 0L)
        for (category in HomeCategory.entries) {
            assertFalse(FileClassifier.matchesCategory(folder, category, root), "category=$category")
        }
    }
}
