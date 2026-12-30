package com.zenkit.files.domain

import java.nio.charset.Charset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PreviewTest {
    @Test
    fun classifiesTextAndImageExtensions() {
        assertEquals(PreviewKind.TEXT, PreviewSupport.kindOf("notes.txt"))
        assertEquals(PreviewKind.TEXT, PreviewSupport.kindOf("config.JSON"))
        assertEquals(PreviewKind.TEXT, PreviewSupport.kindOf("readme.md"))
        assertEquals(PreviewKind.TEXT, PreviewSupport.kindOf("src/app.kt"))
        assertEquals(PreviewKind.TEXT, PreviewSupport.kindOf("LICENSE"))
        assertEquals(PreviewKind.IMAGE, PreviewSupport.kindOf("photo.JPG"))
        assertEquals(PreviewKind.IMAGE, PreviewSupport.kindOf("pic.png"))
        assertEquals(PreviewKind.IMAGE, PreviewSupport.kindOf("anim.gif"))
        assertEquals(PreviewKind.IMAGE, PreviewSupport.kindOf("shot.webp"))
        assertEquals(PreviewKind.IMAGE, PreviewSupport.kindOf("old.bmp"))
        assertTrue(PreviewSupport.isPreviewable("a.txt"))
        assertFalse(PreviewSupport.isPreviewable("video.mp4"))
    }

    @Test
    fun rejectsUnsupportedKinds() {
        assertNull(PreviewSupport.kindOf("video.mp4"))
        assertNull(PreviewSupport.kindOf("app.apk"))
        assertNull(PreviewSupport.kindOf("archive.zip"))
        assertNull(PreviewSupport.kindOf("doc.pdf"))
        assertNull(PreviewSupport.kindOf("vector.svg"))
        assertNull(PreviewSupport.kindOf("unknown"))
        assertNull(PreviewSupport.kindOf(".txt"))
    }

    @Test
    fun calculatesSampleSizeWithinBounds() {
        assertEquals(1, PreviewSupport.calculateSampleSize(0, 100))
        assertEquals(1, PreviewSupport.calculateSampleSize(100, 100))
        assertEquals(1, PreviewSupport.calculateSampleSize(2048, 2048))
        assertEquals(2, PreviewSupport.calculateSampleSize(2049, 100))
        assertEquals(2, PreviewSupport.calculateSampleSize(4000, 3000))
        assertEquals(4, PreviewSupport.calculateSampleSize(5000, 5000))
        assertEquals(1, PreviewSupport.calculateSampleSize(100, 100, maxDimension = 0))
    }

    @Test
    fun mapsExifOrientationToTransform() {
        assertEquals(ExifTransform(0, false), ExifOrientation.transformOf(1))
        assertEquals(ExifTransform(0, true), ExifOrientation.transformOf(2))
        assertEquals(ExifTransform(180, false), ExifOrientation.transformOf(3))
        assertEquals(ExifTransform(180, true), ExifOrientation.transformOf(4))
        assertEquals(ExifTransform(90, true), ExifOrientation.transformOf(5))
        assertEquals(ExifTransform(90, false), ExifOrientation.transformOf(6))
        assertEquals(ExifTransform(270, true), ExifOrientation.transformOf(7))
        assertEquals(ExifTransform(270, false), ExifOrientation.transformOf(8))
        assertEquals(ExifTransform(0, false), ExifOrientation.transformOf(0))
        assertEquals(ExifTransform(0, false), ExifOrientation.transformOf(99))
        assertFalse(ExifOrientation.swapsDimensions(1))
        assertFalse(ExifOrientation.swapsDimensions(3))
        assertTrue(ExifOrientation.swapsDimensions(6))
        assertTrue(ExifOrientation.swapsDimensions(8))
    }

    @Test
    fun decodesUtf8AndBomVariants() {
        val plain = assertIs<TextDecodeResult.Success>(
            TextPreviewCodec.decode("hello 世界\nline2".toByteArray(Charsets.UTF_8)),
        ).preview
        assertEquals("hello 世界\nline2", plain.text)
        assertEquals("UTF-8", plain.encoding)
        assertFalse(plain.truncated)

        val bomBytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "中文".toByteArray()
        val withBom = assertIs<TextDecodeResult.Success>(TextPreviewCodec.decode(bomBytes)).preview
        assertEquals("中文", withBom.text)
        assertEquals("UTF-8", withBom.encoding)

        val empty = assertIs<TextDecodeResult.Success>(TextPreviewCodec.decode(ByteArray(0))).preview
        assertEquals("", empty.text)
        assertEquals("UTF-8", empty.encoding)
    }

    @Test
    fun decodesUtf16BomVariants() {
        val le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "hi 你好".toByteArray(Charset.forName("UTF-16LE"))
        val lePreview = assertIs<TextDecodeResult.Success>(TextPreviewCodec.decode(le)).preview
        assertEquals("hi 你好", lePreview.text)
        assertEquals("UTF-16 LE", lePreview.encoding)

        val be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + "hi 你好".toByteArray(Charset.forName("UTF-16BE"))
        val bePreview = assertIs<TextDecodeResult.Success>(TextPreviewCodec.decode(be)).preview
        assertEquals("hi 你好", bePreview.text)
        assertEquals("UTF-16 BE", bePreview.encoding)
    }

    @Test
    fun fallsBackToGb18030() {
        val bytes = "中文测试".toByteArray(Charset.forName("GBK"))
        val preview = assertIs<TextDecodeResult.Success>(TextPreviewCodec.decode(bytes)).preview
        assertEquals("中文测试", preview.text)
        assertEquals("GB18030", preview.encoding)
    }

    @Test
    fun rejectsBinaryAndControlBytes() {
        assertEquals(
            PreviewError.BINARY,
            assertIs<TextDecodeResult.Failure>(TextPreviewCodec.decode(byteArrayOf(0x41, 0x00, 0x42))).error,
        )
        assertEquals(
            PreviewError.BINARY,
            assertIs<TextDecodeResult.Failure>(
                TextPreviewCodec.decode(byteArrayOf(0x41, 0x01, 0x02, 0x03, 0x42)),
            ).error,
        )
        assertEquals(
            PreviewError.BINARY,
            assertIs<TextDecodeResult.Failure>(
                TextPreviewCodec.decode(byteArrayOf(0x41, 0x01, 0x02, 0x03, 0x04, 0x42)),
            ).error,
        )
    }

    @Test
    fun handlesTruncatedUtf8WithoutCorruptTail() {
        val full = "你好世界".toByteArray(Charsets.UTF_8)
        val cut = full.copyOf(4)
        val preview = assertIs<TextDecodeResult.Success>(TextPreviewCodec.decode(cut, truncated = true)).preview
        assertEquals("你", preview.text)
        assertEquals("UTF-8", preview.encoding)
        assertTrue(preview.truncated)
    }

    @Test
    fun nextRotationCyclesQuarterTurns() {
        assertEquals(1, PreviewSupport.nextRotation(0))
        assertEquals(2, PreviewSupport.nextRotation(1))
        assertEquals(3, PreviewSupport.nextRotation(2))
        assertEquals(0, PreviewSupport.nextRotation(3))
    }
}
