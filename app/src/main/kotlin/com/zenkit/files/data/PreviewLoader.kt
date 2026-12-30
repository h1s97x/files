package com.zenkit.files.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.zenkit.files.domain.ExifOrientation
import com.zenkit.files.domain.FileEntry
import com.zenkit.files.domain.PreviewError
import com.zenkit.files.domain.PreviewKind
import com.zenkit.files.domain.PreviewSupport
import com.zenkit.files.domain.TextDecodeResult
import com.zenkit.files.domain.TextPreviewCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException

/** 预览内容：文本或已解码的位图（位图为空仅出现在测试替身中）。 */
sealed interface PreviewContent {
    data class Text(
        val text: String,
        val encoding: String,
        val truncated: Boolean,
    ) : PreviewContent

    data class Image(
        val bitmap: Bitmap?,
        val width: Int,
        val height: Int,
    ) : PreviewContent
}

sealed interface PreviewLoadResult {
    data class Loaded(val content: PreviewContent) : PreviewLoadResult
    data class Failed(val error: PreviewError) : PreviewLoadResult
}

interface PreviewLoader {
    suspend fun load(entry: FileEntry): PreviewLoadResult
}

/** 本地文件预览读取：文本按上限截断解码，图片按像素与尺寸限制降采样解码。 */
class AndroidPreviewLoader : PreviewLoader {
    override suspend fun load(entry: FileEntry): PreviewLoadResult = withContext(Dispatchers.IO) {
        val kind = PreviewSupport.kindOf(entry.name)
            ?: return@withContext PreviewLoadResult.Failed(PreviewError.UNSUPPORTED)
        val file = File(entry.path)
        when {
            !file.exists() -> return@withContext PreviewLoadResult.Failed(PreviewError.NOT_FOUND)
            !file.isFile -> return@withContext PreviewLoadResult.Failed(PreviewError.UNSUPPORTED)
        }
        try {
            when (kind) {
                PreviewKind.TEXT -> loadText(file)
                PreviewKind.IMAGE -> loadImage(file)
            }
        } catch (_: SecurityException) {
            PreviewLoadResult.Failed(PreviewError.PERMISSION_DENIED)
        } catch (_: IOException) {
            PreviewLoadResult.Failed(PreviewError.IO_ERROR)
        } catch (_: Exception) {
            PreviewLoadResult.Failed(PreviewError.IO_ERROR)
        }
    }

    private fun loadText(file: File): PreviewLoadResult {
        val limit = PreviewSupport.MAX_TEXT_BYTES
        var truncated = false
        val bytes = FileInputStream(file).use { input ->
            val buffer = ByteArray(limit + 1)
            var total = 0
            while (total < buffer.size) {
                val read = input.read(buffer, total, buffer.size - total)
                if (read < 0) break
                total += read
            }
            if (total > limit) {
                truncated = true
                buffer.copyOf(limit)
            } else {
                buffer.copyOf(total)
            }
        }
        return when (val result = TextPreviewCodec.decode(bytes, truncated)) {
            is TextDecodeResult.Success -> PreviewLoadResult.Loaded(
                PreviewContent.Text(
                    text = result.preview.text,
                    encoding = result.preview.encoding,
                    truncated = result.preview.truncated,
                ),
            )
            is TextDecodeResult.Failure -> PreviewLoadResult.Failed(result.error)
        }
    }

    private fun loadImage(file: File): PreviewLoadResult {
        if (file.length() > PreviewSupport.MAX_IMAGE_BYTES) {
            return PreviewLoadResult.Failed(PreviewError.TOO_LARGE)
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            BitmapFactory.decodeFile(file.absolutePath, bounds)
        } catch (_: OutOfMemoryError) {
            return PreviewLoadResult.Failed(PreviewError.TOO_LARGE)
        }
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) {
            return PreviewLoadResult.Failed(PreviewError.DECODE_FAILED)
        }
        val pixels = width.toLong() * height.toLong()
        if (pixels > PreviewSupport.MAX_IMAGE_PIXELS) {
            return PreviewLoadResult.Failed(PreviewError.TOO_LARGE)
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = PreviewSupport.calculateSampleSize(width, height)
        }
        var bitmap = try {
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (_: OutOfMemoryError) {
            return PreviewLoadResult.Failed(PreviewError.TOO_LARGE)
        } ?: return PreviewLoadResult.Failed(PreviewError.DECODE_FAILED)
        val orientation = readExifOrientation(file)
        val transform = ExifOrientation.transformOf(orientation)
        if (transform.degrees != 0 || transform.flipHorizontal) {
            val matrix = Matrix().apply {
                if (transform.degrees != 0) postRotate(transform.degrees.toFloat())
                if (transform.flipHorizontal) postScale(-1f, 1f)
            }
            val transformed = try {
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            } catch (_: OutOfMemoryError) {
                return PreviewLoadResult.Failed(PreviewError.TOO_LARGE)
            }
            if (transformed != bitmap) bitmap.recycle()
            bitmap = transformed
        }
        val swap = ExifOrientation.swapsDimensions(orientation)
        return PreviewLoadResult.Loaded(
            PreviewContent.Image(
                bitmap = bitmap,
                width = if (swap) height else width,
                height = if (swap) width else height,
            ),
        )
    }

    private fun readExifOrientation(file: File): Int = runCatching {
        ExifInterface(file.absolutePath)
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
}
