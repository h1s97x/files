package com.zenkit.files.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PathUtilsTest {

    @Test
    fun normalizeCollapsesSlashesAndResolvesDots() {
        assertEquals("/storage/emulated/0", PathUtils.normalize("/storage//emulated/0/"))
        assertEquals("/a/c/d", PathUtils.normalize("/a/b/../c/./d"))
        assertEquals("/a", PathUtils.normalize("/../a"))
        assertEquals("/", PathUtils.normalize("/"))
        assertEquals("C:/Users/y", PathUtils.normalize("C:\\Users\\x\\..\\y"))
        assertEquals("C:/", PathUtils.normalize("C:/"))
    }

    @Test
    fun joinHandlesRootsAndNesting() {
        assertEquals("/storage/emulated/0/Download", PathUtils.join("/storage/emulated/0", "Download"))
        assertEquals("/a", PathUtils.join("/", "a"))
        assertEquals("C:/a", PathUtils.join("C:/", "a"))
        assertEquals("/a/b/c", PathUtils.join("/a/", "b/c"))
        assertEquals("name", PathUtils.join("", "name"))
    }

    @Test
    fun parentWalksUpToRoots() {
        assertEquals("/storage/emulated", PathUtils.parent("/storage/emulated/0"))
        assertEquals("/", PathUtils.parent("/a"))
        assertNull(PathUtils.parent("/"))
        assertNull(PathUtils.parent("C:/"))
        assertEquals("C:/", PathUtils.parent("C:/a"))
        assertEquals("C:/a", PathUtils.parent("C:/a/b"))
        assertNull(PathUtils.parent("top"))
    }

    @Test
    fun nameOfReturnsLastSegment() {
        assertEquals("b.txt", PathUtils.nameOf("/a/b.txt"))
        assertEquals("a", PathUtils.nameOf("C:/a"))
        assertEquals("", PathUtils.nameOf("/"))
        assertEquals("", PathUtils.nameOf("C:/"))
    }

    @Test
    fun underOrSelfIsSegmentAware() {
        assertTrue(PathUtils.isUnderOrSelf("/a/b/c", "/a/b"))
        assertTrue(PathUtils.isUnderOrSelf("/a/b", "/a/b"))
        assertFalse(PathUtils.isUnderOrSelf("/a/bc", "/a/b"))
        assertTrue(PathUtils.isUnderOrSelf("/x/y", "/"))
        assertFalse(PathUtils.isUnderOrSelf("/a", "/a/b"))
    }

    @Test
    fun hiddenNamesOnlyDotPrefixed() {
        assertTrue(PathUtils.isHiddenName(".thumbnails"))
        assertTrue(PathUtils.isHiddenName(".nomedia"))
        assertFalse(PathUtils.isHiddenName("Download"))
        assertFalse(PathUtils.isHiddenName("a.b"))
        assertFalse(PathUtils.isHiddenName("."))
    }

    @Test
    fun validateNameTrimsAndRejectsBadInput() {
        val ok = PathUtils.validateName("  相册 2026  ")
        assertEquals("相册 2026", ok.cleanName)
        assertTrue(ok.isValid)

        assertEquals(NameError.BLANK, PathUtils.validateName("").error)
        assertEquals(NameError.BLANK, PathUtils.validateName("   ").error)
        assertEquals(NameError.RESERVED, PathUtils.validateName(".").error)
        assertEquals(NameError.RESERVED, PathUtils.validateName("..").error)
        assertEquals(NameError.INVALID_CHAR, PathUtils.validateName("a/b").error)
        assertEquals(NameError.INVALID_CHAR, PathUtils.validateName("a\u0000b").error)
        assertEquals(NameError.TOO_LONG, PathUtils.validateName("a".repeat(256)).error)

        assertTrue(PathUtils.validateName("a".repeat(255)).isValid)
        // 按码点计数：255 个 emoji 合法
        assertTrue(PathUtils.validateName("😀".repeat(255)).isValid)
    }

    @Test
    fun uniqueNameAppendsCounterBeforeExtension() {
        assertEquals("a.txt", PathUtils.uniqueName("a.txt", false, listOf("b.txt")))
        assertEquals("a (1).txt", PathUtils.uniqueName("a.txt", false, listOf("a.txt")))
        assertEquals("a (2).txt", PathUtils.uniqueName("a.txt", false, listOf("a.txt", "a (1).txt")))
        assertEquals("a.tar (1).gz", PathUtils.uniqueName("a.tar.gz", false, listOf("a.tar.gz")))
        assertEquals("v1.0 (1)", PathUtils.uniqueName("v1.0", true, listOf("v1.0")))
        assertEquals(".nomedia (1)", PathUtils.uniqueName(".nomedia", false, listOf(".nomedia")))
        assertEquals("A (1).TXT", PathUtils.uniqueName("A.TXT", false, listOf("a.txt")))
    }

    @Test
    fun breadcrumbsFromRootToCurrent() {
        val crumbs = PathUtils.breadcrumbs(
            root = "/storage/emulated/0",
            current = "/storage/emulated/0/Download/a",
            rootLabel = "内部存储",
        )
        assertEquals(listOf("内部存储", "Download", "a"), crumbs.map { it.name })
        assertEquals(
            listOf("/storage/emulated/0", "/storage/emulated/0/Download", "/storage/emulated/0/Download/a"),
            crumbs.map { it.path },
        )
    }

    @Test
    fun breadcrumbsHandleRootAndOutsidePaths() {
        val atRoot = PathUtils.breadcrumbs("/storage/emulated/0", "/storage/emulated/0", "内部存储")
        assertEquals(1, atRoot.size)
        assertEquals("内部存储", atRoot.single().name)

        val outside = PathUtils.breadcrumbs("/storage/emulated/0", "/sdcard/other", "内部存储")
        assertEquals(1, outside.size)
        assertEquals("/storage/emulated/0", outside.single().path)
    }

    @Test
    fun relativeToProducesDisplayPath() {
        assertEquals("Download/a.txt", PathUtils.relativeTo("/storage/emulated/0", "/storage/emulated/0/Download/a.txt"))
        assertEquals("", PathUtils.relativeTo("/storage/emulated/0", "/storage/emulated/0"))
        assertEquals("/elsewhere/x", PathUtils.relativeTo("/storage/emulated/0", "/elsewhere/x"))
    }

    @Test
    fun downloadDirIsUnderRoot() {
        assertEquals("/storage/emulated/0/Download", PathUtils.downloadDir("/storage/emulated/0"))
    }

    @Test
    fun normalizeRelativePathsAndEscapingJoins() {
        assertEquals("", PathUtils.normalize(""))
        assertEquals(".", PathUtils.normalize("./"))
        assertEquals("b", PathUtils.normalize("./a/../b/"))
        assertEquals("../b", PathUtils.normalize("a/../../b"))
        assertEquals("..", PathUtils.normalize(".."))
        assertEquals("/b", PathUtils.join("/a", "../b"))
    }

    @Test
    fun parentAndNameEdgeCases() {
        assertEquals("a", PathUtils.parent("a/b"))
        assertNull(PathUtils.parent("a"))
        assertNull(PathUtils.parent("."))
        assertEquals("b.txt", PathUtils.nameOf("C:\\a\\b.txt"))
        assertEquals("", PathUtils.nameOf("."))
        assertTrue(PathUtils.isRoot("/"))
        assertTrue(PathUtils.isRoot("C:/"))
    }
}
