package com.zenkit.files.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MimeTypesTest {
    @Test
    fun mapsCommonExtensions() {
        assertEquals("image/jpeg", MimeTypes.of("photo.JPG"))
        assertEquals("image/png", MimeTypes.of("截图.png"))
        assertEquals("video/mp4", MimeTypes.of("clip.mp4"))
        assertEquals("audio/mpeg", MimeTypes.of("song.mp3"))
        assertEquals("application/pdf", MimeTypes.of("report.pdf"))
        assertEquals(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            MimeTypes.of("会议纪要.docx"),
        )
        assertEquals(MimeTypes.APK, MimeTypes.of("app-debug.apk"))
        assertEquals(MimeTypes.ZIP, MimeTypes.of("backup.zip"))
        assertEquals("application/gzip", MimeTypes.of("backup.tgz"))
        assertEquals("application/x-bzip2", MimeTypes.of("backup.tbz2"))
        assertEquals("application/x-xz", MimeTypes.of("backup.txz"))
    }

    @Test
    fun fallsBackToUnknown() {
        assertEquals(MimeTypes.UNKNOWN, MimeTypes.of("README"))
        assertEquals(MimeTypes.UNKNOWN, MimeTypes.of("file.unknown"))
        assertEquals(MimeTypes.UNKNOWN, MimeTypes.of(".hidden"))
    }

    @Test
    fun detectsZipAndApk() {
        assertTrue(MimeTypes.isZip("data.ZIP"))
        assertTrue(MimeTypes.isZip("a.b.zip"))
        assertFalse(MimeTypes.isZip("data.rar"))
        assertFalse(MimeTypes.isZip("zip"))
        assertTrue(MimeTypes.isApk("app.apk"))
        assertTrue(MimeTypes.isApk("bundle.xapk"))
        assertFalse(MimeTypes.isApk("app.zip"))
    }
}
