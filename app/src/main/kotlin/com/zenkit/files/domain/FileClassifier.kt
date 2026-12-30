package com.zenkit.files.domain

object FileClassifier {
    private val imageExt = hashSetOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif", "svg",
        "ico", "tif", "tiff", "raw", "dng",
    )
    private val videoExt = hashSetOf(
        "mp4", "mkv", "avi", "mov", "3gp", "3g2", "webm", "flv", "ts", "m4v",
        "mpg", "mpeg", "rmvb", "rm", "wmv", "vob",
    )
    private val audioExt = hashSetOf(
        "mp3", "flac", "wav", "aac", "ogg", "oga", "m4a", "amr", "mid", "midi",
        "wma", "opus", "ape", "aiff",
    )
    private val documentExt = hashSetOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "markdown",
        "csv", "rtf", "epub", "mobi", "odt", "ods", "odp", "wps", "et", "dps", "ofd",
        "log", "json", "xml", "html", "htm", "yaml", "yml", "ini", "conf", "properties",
    )
    private val archiveExt = hashSetOf(
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "tbz2", "tbz", "txz", "iso",
    )
    private val apkExt = hashSetOf("apk", "apks", "xapk")
    private val zipSplitPartRe = Regex("^.+\\.z\\d{2}$", RegexOption.IGNORE_CASE)
    private val numberedPartRe = Regex("^.+\\.\\d{3,}$")

    fun extensionOf(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.length - 1) return ""
        return name.substring(dot + 1).lowercase()
    }

    /** 分卷归档的后续分卷：`name.zip.002` 这类编号分卷，或传统 ZIP 的 `.z01` / `.z02`。 */
    private fun isArchivePartName(name: String): Boolean {
        if (zipSplitPartRe.matches(name)) return true
        if (numberedPartRe.matches(name)) {
            return extensionOf(name.substringBeforeLast('.')) in archiveExt
        }
        return false
    }

    fun kindOf(name: String, isDirectory: Boolean): FileKind {
        if (isDirectory) return FileKind.FOLDER
        return when (extensionOf(name)) {
            in imageExt -> FileKind.IMAGE
            in videoExt -> FileKind.VIDEO
            in audioExt -> FileKind.AUDIO
            in documentExt -> FileKind.DOCUMENT
            in archiveExt -> FileKind.ARCHIVE
            in apkExt -> FileKind.APK
            else -> if (isArchivePartName(name)) FileKind.ARCHIVE else FileKind.OTHER
        }
    }

    fun kindOf(entry: FileEntry): FileKind = kindOf(entry.name, entry.isDirectory)

    fun matchesCategory(entry: FileEntry, category: HomeCategory, root: String): Boolean {
        if (entry.isDirectory) return false
        return when (category) {
            HomeCategory.DOWNLOAD -> PathUtils.isUnderOrSelf(entry.path, PathUtils.downloadDir(root))
            HomeCategory.IMAGES -> kindOf(entry) == FileKind.IMAGE
            HomeCategory.VIDEOS -> kindOf(entry) == FileKind.VIDEO
            HomeCategory.AUDIO -> kindOf(entry) == FileKind.AUDIO
            HomeCategory.DOCUMENTS -> kindOf(entry) == FileKind.DOCUMENT
            HomeCategory.APPS -> kindOf(entry) == FileKind.APK
        }
    }
}
