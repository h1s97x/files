package com.zenkit.files.domain

/** 最近通过本应用打开过的文件（不包含文件夹）。 */
data class RecentFile(
    val path: String,
    val name: String,
    val openedAt: Long,
)

object RecentFiles {
    const val MAX_ITEMS = 8

    /** 记录一次文件打开：同路径去重并置顶，最多保留 [MAX_ITEMS] 条。 */
    fun record(current: List<RecentFile>, entry: FileEntry, now: Long): List<RecentFile> {
        if (entry.isDirectory) return current
        val rest = current.filterNot { it.path == entry.path }
        return (listOf(RecentFile(entry.path, entry.name, now)) + rest).take(MAX_ITEMS)
    }

    fun remove(current: List<RecentFile>, path: String): List<RecentFile> =
        current.filterNot { it.path == path }

    fun pruneExisting(current: List<RecentFile>, exists: (String) -> Boolean): List<RecentFile> =
        current.filter { exists(it.path) }

    /** 每行一条「打开时间\t路径」，便于纯文本持久化。 */
    fun encode(items: List<RecentFile>): String =
        items.joinToString("\n") { "${it.openedAt}\t${it.path}" }

    /** 解析失败或格式不合法的行会被忽略；结果按时间倒序去重并截断。 */
    fun decode(raw: String?): List<RecentFile> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence()
            .mapNotNull { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0 || tab == line.lastIndex) return@mapNotNull null
                val openedAt = line.substring(0, tab).toLongOrNull() ?: return@mapNotNull null
                val path = line.substring(tab + 1)
                if (!path.startsWith("/")) return@mapNotNull null
                val name = PathUtils.nameOf(path)
                if (name.isEmpty()) return@mapNotNull null
                RecentFile(path = path, name = name, openedAt = openedAt)
            }
            .distinctBy { it.path }
            .sortedByDescending { it.openedAt }
            .take(MAX_ITEMS)
            .toList()
    }
}
