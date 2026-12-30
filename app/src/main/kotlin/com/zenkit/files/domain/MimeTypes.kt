package com.zenkit.files.domain

/** 文件扩展名到 MIME 类型的映射，用于交给第三方应用打开。 */
object MimeTypes {
    const val APK = "application/vnd.android.package-archive"
    const val ZIP = "application/zip"
    const val UNKNOWN = "application/octet-stream"

    private val table = mapOf(
        // 图片
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "bmp" to "image/bmp",
        "heic" to "image/heic",
        "heif" to "image/heif",
        "avif" to "image/avif",
        "svg" to "image/svg+xml",
        "ico" to "image/x-icon",
        "tif" to "image/tiff",
        "tiff" to "image/tiff",
        // 视频
        "mp4" to "video/mp4",
        "m4v" to "video/mp4",
        "mkv" to "video/x-matroska",
        "webm" to "video/webm",
        "mov" to "video/quicktime",
        "avi" to "video/x-msvideo",
        "3gp" to "video/3gpp",
        "3g2" to "video/3gpp2",
        "ts" to "video/mp2t",
        "flv" to "video/x-flv",
        "mpg" to "video/mpeg",
        "mpeg" to "video/mpeg",
        "wmv" to "video/x-ms-wmv",
        // 音频
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "wav" to "audio/wav",
        "flac" to "audio/flac",
        "ogg" to "audio/ogg",
        "oga" to "audio/ogg",
        "opus" to "audio/ogg",
        "amr" to "audio/amr",
        "mid" to "audio/midi",
        "midi" to "audio/midi",
        "ape" to "audio/ape",
        "wma" to "audio/x-ms-wma",
        // 文档与文本
        "pdf" to "application/pdf",
        "txt" to "text/plain",
        "log" to "text/plain",
        "md" to "text/markdown",
        "markdown" to "text/markdown",
        "csv" to "text/csv",
        "json" to "application/json",
        "xml" to "application/xml",
        "html" to "text/html",
        "htm" to "text/html",
        "yaml" to "application/yaml",
        "yml" to "application/yaml",
        "rtf" to "application/rtf",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "epub" to "application/epub+zip",
        "mobi" to "application/x-mobipocket-ebook",
        "odt" to "application/vnd.oasis.opendocument.text",
        "ods" to "application/vnd.oasis.opendocument.spreadsheet",
        "odp" to "application/vnd.oasis.opendocument.presentation",
        // 压缩包
        "zip" to ZIP,
        "rar" to "application/vnd.rar",
        "7z" to "application/x-7z-compressed",
        "tar" to "application/x-tar",
        "gz" to "application/gzip",
        "tgz" to "application/gzip",
        "bz2" to "application/x-bzip2",
        "tbz2" to "application/x-bzip2",
        "tbz" to "application/x-bzip2",
        "xz" to "application/x-xz",
        "txz" to "application/x-xz",
        "iso" to "application/x-iso9660-image",
        // 安装包
        "apk" to APK,
        "xapk" to "application/xapk-package-archive",
        "apks" to "application/xapk-package-archive",
    )

    fun of(name: String): String {
        val ext = FileClassifier.extensionOf(name)
        if (ext.isEmpty()) return UNKNOWN
        return table[ext] ?: UNKNOWN
    }

    fun isZip(name: String): Boolean = FileClassifier.extensionOf(name) == "zip"

    fun isApk(name: String): Boolean = FileClassifier.extensionOf(name) in setOf("apk", "xapk", "apks")
}
