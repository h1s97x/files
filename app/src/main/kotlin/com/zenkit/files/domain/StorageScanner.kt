package com.zenkit.files.domain

data class StorageIndex(
    val files: List<FileEntry>,
    val truncated: Boolean,
)

data class SearchResult(
    val entries: List<FileEntry>,
    val truncated: Boolean,
)

class StorageScanner(private val fs: FileSystem) {

    /** 遍历 [root]，收集所有普通文件（跳过隐藏项与根目录下的 Android 目录），最多 [maxFiles] 条。 */
    suspend fun index(
        root: String,
        maxFiles: Int = DEFAULT_MAX_FILES,
        isCancelled: () -> Boolean = { false },
    ): StorageIndex {
        val files = ArrayList<FileEntry>()
        var truncated = false
        val completed = walk(root, isCancelled) { entry ->
            if (!entry.isDirectory) {
                if (files.size >= maxFiles) {
                    truncated = true
                    false
                } else {
                    files += entry
                    true
                }
            } else {
                true
            }
        }
        return StorageIndex(files, truncated || !completed)
    }

    suspend fun search(
        root: String,
        query: String,
        maxResults: Int = DEFAULT_MAX_RESULTS,
        isCancelled: () -> Boolean = { false },
    ): SearchResult {
        if (FileSearch.tokens(query).isEmpty()) return SearchResult(emptyList(), false)
        val results = ArrayList<FileEntry>()
        var truncated = false
        val completed = walk(root, isCancelled) { entry ->
            if (FileSearch.matches(entry.name, query)) {
                if (results.size >= maxResults) {
                    truncated = true
                    false
                } else {
                    results += entry
                    true
                }
            } else {
                true
            }
        }
        return SearchResult(results, truncated || !completed)
    }

    /** 深度优先遍历；访问器返回 false 时提前结束并返回 false。目录读取失败时跳过该目录。 */
    private suspend fun walk(
        root: String,
        isCancelled: () -> Boolean,
        visitor: (FileEntry) -> Boolean,
    ): Boolean {
        val rootPath = PathUtils.normalize(root)
        val stack = ArrayDeque<String>()
        stack.addLast(rootPath)
        val visited = HashSet<String>()
        while (stack.isNotEmpty()) {
            if (isCancelled()) return false
            val dir = stack.removeLast()
            if (!visited.add(dir.lowercase())) continue
            val children = try {
                fs.list(dir)
            } catch (_: FileOpException) {
                continue
            } catch (_: Exception) {
                continue
            }
            for (child in children.sortedBy { it.name }) {
                if (PathUtils.isHiddenName(child.name)) continue
                if (dir == rootPath && child.isDirectory && child.name.equals("Android", ignoreCase = true)) {
                    continue
                }
                if (!visitor(child)) return false
                if (child.isDirectory) stack.addLast(child.path)
            }
        }
        return true
    }

    companion object {
        const val DEFAULT_MAX_FILES = 30_000
        const val DEFAULT_MAX_RESULTS = 200
    }
}

object CategoryAnalyzer {
    fun summarize(root: String, files: List<FileEntry>): Map<HomeCategory, CategorySummary> {
        val counts = IntArray(HomeCategory.entries.size)
        val sizes = LongArray(HomeCategory.entries.size)
        val categories = HomeCategory.entries
        for (file in files) {
            for ((index, category) in categories.withIndex()) {
                if (FileClassifier.matchesCategory(file, category, root)) {
                    counts[index]++
                    sizes[index] += file.size.coerceAtLeast(0L)
                }
            }
        }
        val result = LinkedHashMap<HomeCategory, CategorySummary>()
        for ((index, category) in categories.withIndex()) {
            result[category] = CategorySummary(counts[index], sizes[index])
        }
        return result
    }

    fun filter(root: String, files: List<FileEntry>, category: HomeCategory): List<FileEntry> =
        files.filter { FileClassifier.matchesCategory(it, category, root) }
}
