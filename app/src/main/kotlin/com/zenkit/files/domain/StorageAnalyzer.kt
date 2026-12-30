package com.zenkit.files.domain

data class TypeUsage(
    val kind: FileKind,
    val count: Int,
    val totalBytes: Long,
)

data class FolderUsage(
    val path: String,
    val name: String,
    val totalBytes: Long,
    val fileCount: Int,
    val isRoot: Boolean,
)

data class StorageAnalysis(
    val totalBytes: Long,
    val totalFiles: Int,
    val types: List<TypeUsage>,
    val largeFiles: List<FileEntry>,
    val folders: List<FolderUsage>,
)

object StorageAnalyzer {
    const val LARGE_RANK = 20
    const val FOLDER_RANK = 8
    const val MAX_LARGE_FILES = 200

    fun analyze(
        root: String,
        files: List<FileEntry>,
        largeLimit: Int = LARGE_RANK,
        folderLimit: Int = FOLDER_RANK,
    ): StorageAnalysis {
        val normalizedRoot = PathUtils.normalize(root)
        val regularFiles = files.filter { !it.isDirectory }
        var totalBytes = 0L
        val typeCounts = LinkedHashMap<FileKind, Pair<Int, Long>>()
        val folderTotals = LinkedHashMap<String, Pair<String, Pair<Long, Int>>>()
        regularFiles.forEach { file ->
            val size = file.size.coerceAtLeast(0L)
            totalBytes += size
            val kind = FileClassifier.kindOf(file)
            val current = typeCounts[kind] ?: (0 to 0L)
            typeCounts[kind] = (current.first + 1) to (current.second + size)

            val relative = PathUtils.relativeTo(normalizedRoot, file.path)
            val underRoot = PathUtils.isUnderOrSelf(file.path, normalizedRoot)
            val slash = relative.indexOf('/')
            val topName = if (underRoot && slash > 0) relative.substring(0, slash) else ""
            val folderPath = if (topName.isEmpty()) normalizedRoot else PathUtils.join(normalizedRoot, topName)
            val folder = folderTotals[folderPath] ?: (topName to (0L to 0))
            folderTotals[folderPath] = topName to ((folder.second.first + size) to (folder.second.second + 1))
        }
        val types = typeCounts.map { (kind, value) -> TypeUsage(kind, value.first, value.second) }
            .sortedWith(
                compareByDescending<TypeUsage> { it.totalBytes }
                    .thenByDescending { it.count }
                    .thenBy { it.kind.ordinal },
            )
        val folders = folderTotals.map { (path, value) ->
            FolderUsage(
                path = path,
                name = value.first,
                totalBytes = value.second.first,
                fileCount = value.second.second,
                isRoot = value.first.isEmpty(),
            )
        }.sortedWith(
            compareByDescending<FolderUsage> { it.totalBytes }
                .thenByDescending { it.fileCount }
                .thenBy { it.name },
        ).take(folderLimit.coerceAtLeast(0))
        return StorageAnalysis(
            totalBytes = totalBytes,
            totalFiles = regularFiles.size,
            types = types,
            largeFiles = largeFiles(regularFiles, largeLimit),
            folders = folders,
        )
    }

    fun filterByKind(files: List<FileEntry>, kind: FileKind): List<FileEntry> =
        files.filter { !it.isDirectory && FileClassifier.kindOf(it) == kind }
            .sortedWith(fileOrder)

    fun largeFiles(files: List<FileEntry>, limit: Int = MAX_LARGE_FILES): List<FileEntry> =
        files.asSequence()
            .filter { !it.isDirectory }
            .sortedWith(fileOrder)
            .take(limit.coerceAtLeast(0))
            .toList()

    fun entriesFor(root: String, files: List<FileEntry>, target: AnalysisListTarget): List<FileEntry> =
        when (target) {
            is AnalysisListTarget.Kind -> filterByKind(files, target.kind)
            AnalysisListTarget.Large -> largeFiles(files, MAX_LARGE_FILES)
        }

    private val fileOrder: Comparator<FileEntry> =
        compareByDescending<FileEntry> { it.size.coerceAtLeast(0L) }
            .thenBy { it.name }
            .thenBy { it.path }
}

sealed interface AnalysisListTarget {
    data class Kind(val kind: FileKind) : AnalysisListTarget

    data object Large : AnalysisListTarget
}
