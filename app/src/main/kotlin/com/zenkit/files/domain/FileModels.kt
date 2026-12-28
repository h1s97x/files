package com.zenkit.files.domain

enum class FileKind { FOLDER, IMAGE, VIDEO, AUDIO, DOCUMENT, ARCHIVE, APK, OTHER }

enum class HomeCategory { DOWNLOAD, IMAGES, VIDEOS, AUDIO, DOCUMENTS, APPS }

data class FileEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long = 0L,
    val lastModified: Long = 0L,
)

enum class SortField { NAME, SIZE, TIME, TYPE }

enum class SortOrder { ASC, DESC }

data class SortSpec(
    val field: SortField = SortField.NAME,
    val order: SortOrder = SortOrder.ASC,
)

data class StorageStats(
    val totalBytes: Long,
    val availableBytes: Long,
) {
    val usedBytes: Long get() = (totalBytes - availableBytes).coerceAtLeast(0L)

    val usedRatio: Float
        get() = if (totalBytes <= 0L) 0f
        else (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
}

enum class ClipboardMode { COPY, CUT }

data class ClipboardState(
    val mode: ClipboardMode,
    val paths: List<String>,
)

data class CopyProgress(
    val currentName: String,
    val bytesCopied: Long,
    val totalBytes: Long,
    val filesCopied: Int,
    val filesTotal: Int,
)

data class PasteProgress(
    val itemIndex: Int,
    val itemCount: Int,
    val itemName: String,
    val copy: CopyProgress?,
)

data class SizeInfo(
    val totalBytes: Long,
    val fileCount: Int,
    val folderCount: Int,
)

enum class ErrorKind {
    NOT_FOUND,
    PERMISSION_DENIED,
    ALREADY_EXISTS,
    INVALID_NAME,
    NAME_TOO_LONG,
    ILLEGAL_TARGET,
    NO_SPACE,
    CANCELLED,
    IO_ERROR,
}

class FileOpException(
    val kind: ErrorKind,
    val detail: String? = null,
) : Exception(detail ?: kind.name)

data class OpFailure(
    val path: String,
    val kind: ErrorKind,
)

data class BatchResult(
    val succeeded: Int,
    val failures: List<OpFailure>,
)

data class PasteResult(
    val succeeded: Int,
    val skipped: List<SkippedItem>,
    val failures: List<OpFailure>,
    val cancelled: Boolean,
)

data class CategorySummary(
    val count: Int,
    val totalBytes: Long,
)
