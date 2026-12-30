package com.zenkit.files.domain

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

enum class PreviewKind { TEXT, IMAGE }

enum class PreviewError {
    NOT_FOUND,
    PERMISSION_DENIED,
    TOO_LARGE,
    UNSUPPORTED,
    BINARY,
    DECODE_FAILED,
    IO_ERROR,
}

data class TextPreview(
    val text: String,
    val encoding: String,
    val truncated: Boolean,
)

sealed interface TextDecodeResult {
    data class Success(val preview: TextPreview) : TextDecodeResult
    data class Failure(val error: PreviewError) : TextDecodeResult
}

/** 内置预览支持的文件类型与限制。 */
object PreviewSupport {
    const val MAX_TEXT_BYTES = 256 * 1024
    const val MAX_IMAGE_BYTES = 64L * 1024 * 1024
    const val MAX_IMAGE_PIXELS = 64_000_000L
    const val MAX_IMAGE_DIMENSION = 2048

    private val textExtensions = hashSetOf(
        "txt", "log", "md", "markdown", "json", "xml", "html", "htm", "yaml", "yml",
        "csv", "tsv", "ini", "conf", "cfg", "properties", "js", "ts", "kt", "kts",
        "java", "py", "c", "h", "cpp", "hpp", "cs", "go", "rs", "sh", "bat", "cmd",
        "gradle", "sql", "toml", "env", "srt", "lrc",
    )
    private val imageExtensions = hashSetOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
    private val extensionlessTextNames = hashSetOf(
        "readme", "license", "notice", "makefile", "dockerfile", "changelog",
    )

    fun kindOf(name: String): PreviewKind? {
        val ext = FileClassifier.extensionOf(name)
        if (ext.isNotEmpty()) {
            return when (ext) {
                in textExtensions -> PreviewKind.TEXT
                in imageExtensions -> PreviewKind.IMAGE
                else -> null
            }
        }
        val baseName = name.substringAfterLast('/').substringAfterLast('\\').lowercase()
        return if (baseName in extensionlessTextNames) PreviewKind.TEXT else null
    }

    fun isPreviewable(name: String): Boolean = kindOf(name) != null

    /** 图片预览旋转角度按 90° 递增循环：0 → 1 → 2 → 3 → 0。 */
    fun nextRotation(current: Int): Int = (current + 1) and 3

    /** 计算 BitmapFactory 的 2 的幂降采样倍数，使解码后的宽高不超过 [maxDimension]。 */
    fun calculateSampleSize(
        width: Int,
        height: Int,
        maxDimension: Int = MAX_IMAGE_DIMENSION,
    ): Int {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
        var sample = 1
        while (width / sample > maxDimension || height / sample > maxDimension) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }
}

/** EXIF 方向标签对应的显示变换：先顺时针旋转 [degrees]，再按需水平镜像。 */
data class ExifTransform(
    val degrees: Int,
    val flipHorizontal: Boolean,
)

/** EXIF 方向（1..8）到显示变换的纯逻辑映射，未知值按正常方向处理。 */
object ExifOrientation {
    fun transformOf(tag: Int): ExifTransform = when (tag) {
        2 -> ExifTransform(degrees = 0, flipHorizontal = true)
        3 -> ExifTransform(degrees = 180, flipHorizontal = false)
        4 -> ExifTransform(degrees = 180, flipHorizontal = true)
        5 -> ExifTransform(degrees = 90, flipHorizontal = true)
        6 -> ExifTransform(degrees = 90, flipHorizontal = false)
        7 -> ExifTransform(degrees = 270, flipHorizontal = true)
        8 -> ExifTransform(degrees = 270, flipHorizontal = false)
        else -> ExifTransform(degrees = 0, flipHorizontal = false)
    }

    fun swapsDimensions(tag: Int): Boolean = transformOf(tag).degrees % 180 != 0
}

/**
 * 纯逻辑文本预览解码：按 BOM 识别 UTF-8 / UTF-16，无 BOM 时优先严格 UTF-8，
 * 失败后回退 GB18030（兼容 GBK）；含 NUL 或过多控制字符视为二进制拒绝预览。
 */
object TextPreviewCodec {
    private data class Bom(val charsetName: String, val label: String, val length: Int)

    private val UTF8_BOM = Bom("UTF-8", "UTF-8", 3)
    private val UTF16_LE_BOM = Bom("UTF-16LE", "UTF-16 LE", 2)
    private val UTF16_BE_BOM = Bom("UTF-16BE", "UTF-16 BE", 2)

    fun decode(bytes: ByteArray, truncated: Boolean = false): TextDecodeResult {
        if (bytes.isEmpty()) {
            return TextDecodeResult.Success(TextPreview("", "UTF-8", truncated))
        }
        val bom = detectBom(bytes)
        if (bom != null) {
            val charset = Charset.forName(bom.charsetName)
            val text = strictDecode(bytes, bom.length, truncated, charset)
                ?: return TextDecodeResult.Failure(PreviewError.DECODE_FAILED)
            if (hasTooManyControls(text)) {
                return TextDecodeResult.Failure(PreviewError.BINARY)
            }
            return TextDecodeResult.Success(TextPreview(text, bom.label, truncated))
        }
        if (bytes.any { it == 0.toByte() }) {
            return TextDecodeResult.Failure(PreviewError.BINARY)
        }
        if (hasTooManyControlBytes(bytes)) {
            return TextDecodeResult.Failure(PreviewError.BINARY)
        }
        val utf8 = strictDecode(bytes, 0, truncated, Charsets.UTF_8)
        if (utf8 != null) {
            return TextDecodeResult.Success(TextPreview(utf8, "UTF-8", truncated))
        }
        val gbCharset = runCatching { Charset.forName("GB18030") }.getOrNull()
            ?: return TextDecodeResult.Failure(PreviewError.DECODE_FAILED)
        val gb = strictDecode(bytes, 0, truncated, gbCharset)
        if (gb != null) {
            return TextDecodeResult.Success(TextPreview(gb, "GB18030", truncated))
        }
        // 少量非法字节时用替换字符兜底，但控制字符比例过高仍按二进制处理
        val fallback = String(bytes, gbCharset)
        if (fallback.isEmpty() || hasTooManyControls(fallback)) {
            return TextDecodeResult.Failure(PreviewError.DECODE_FAILED)
        }
        return TextDecodeResult.Success(TextPreview(fallback, "GB18030", truncated))
    }

    private fun detectBom(bytes: ByteArray): Bom? = when {
        bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte() -> UTF8_BOM
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> UTF16_LE_BOM
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> UTF16_BE_BOM
        else -> null
    }

    private fun strictDecode(
        bytes: ByteArray,
        offset: Int,
        truncated: Boolean,
        charset: Charset,
    ): String? {
        val maxDrop = if (truncated) minOf(3, bytes.size - offset - 1) else 0
        for (drop in 0..maxDrop.coerceAtLeast(0)) {
            val length = bytes.size - offset - drop
            if (length <= 0) return ""
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            try {
                return decoder.decode(ByteBuffer.wrap(bytes, offset, length)).toString()
            } catch (_: CharacterCodingException) {
            }
        }
        return null
    }

    private fun hasTooManyControlBytes(bytes: ByteArray): Boolean {
        var controls = 0
        for (b in bytes) {
            val value = b.toInt() and 0xFF
            if (value < 0x20 && value != 0x09 && value != 0x0A && value != 0x0D && value != 0x0C) {
                controls++
            }
        }
        return controls > (bytes.size / 20).coerceAtLeast(1)
    }

    private fun hasTooManyControls(text: String): Boolean {
        var controls = 0
        for (ch in text) {
            val code = ch.code
            if ((code < 0x20 && code != 0x09 && code != 0x0A && code != 0x0D && code != 0x0C) || code == 0x7F) {
                controls++
            }
        }
        return controls > (text.length / 20).coerceAtLeast(1)
    }
}
