package com.zenkit.files.domain

enum class BatchRenameError {
    EMPTY_TEMPLATE,
    NO_PLACEHOLDER,
    INVALID_NAME,
    TOO_LONG,
    DUPLICATE,
    CONFLICT,
}

data class BatchRenameItem(
    val entry: FileEntry,
    val newName: String,
)

data class BatchRenamePlan(
    val items: List<BatchRenameItem>,
    val error: BatchRenameError?,
) {
    val isValid: Boolean get() = error == null
}

/**
 * 多选批量重命名模板规划：
 * - `{name}` 替换为原名称（文件为不含扩展名的主体名，文件夹为完整名称）
 * - `{n}` 替换为从 1 开始的顺序序号
 * - 文件自动保留原扩展名；生成名称沿用 [PathUtils.validateName] 校验
 * - [existingByDir] 为各目录已存在的名称（包含所选条目自身原名）：同目录下与其他已存在名称冲突时返回 [BatchRenameError.CONFLICT]
 */
object BatchRenamePlanner {
    const val NAME_TOKEN = "{name}"
    const val INDEX_TOKEN = "{n}"
    const val DEFAULT_TEMPLATE = "{name}_{n}"

    fun plan(
        entries: List<FileEntry>,
        template: String,
        existingByDir: Map<String, Collection<String>> = emptyMap(),
    ): BatchRenamePlan {
        val trimmed = template.trim()
        if (trimmed.isEmpty()) return BatchRenamePlan(emptyList(), BatchRenameError.EMPTY_TEMPLATE)
        if (!trimmed.contains(NAME_TOKEN) && !trimmed.contains(INDEX_TOKEN)) {
            return BatchRenamePlan(emptyList(), BatchRenameError.NO_PLACEHOLDER)
        }
        val existingLower = existingByDir.mapValues { (_, names) -> names.mapTo(HashSet()) { it.lowercase() } }
        val plannedLower = HashMap<String, MutableSet<String>>()
        val items = ArrayList<BatchRenameItem>(entries.size)
        entries.forEachIndexed { index, entry ->
            val dir = PathUtils.parent(PathUtils.normalize(entry.path)).orEmpty()
            val original = entry.name
            val base: String
            val ext: String
            if (entry.isDirectory) {
                base = original
                ext = ""
            } else {
                val dot = original.lastIndexOf('.')
                if (dot > 0 && dot < original.length - 1) {
                    base = original.substring(0, dot)
                    ext = original.substring(dot)
                } else {
                    base = original
                    ext = ""
                }
            }
            val rendered = trimmed
                .replace(NAME_TOKEN, base)
                .replace(INDEX_TOKEN, (index + 1).toString()) + ext
            val check = PathUtils.validateName(rendered)
            if (check.error != null) {
                val error = if (check.error == NameError.TOO_LONG) {
                    BatchRenameError.TOO_LONG
                } else {
                    BatchRenameError.INVALID_NAME
                }
                return BatchRenamePlan(emptyList(), error)
            }
            val newName = check.cleanName
            val lower = newName.lowercase()
            val ownLower = original.lowercase()
            if (lower != ownLower && lower in existingLower[dir].orEmpty()) {
                return BatchRenamePlan(emptyList(), BatchRenameError.CONFLICT)
            }
            val dirSet = plannedLower.getOrPut(dir) { HashSet() }
            if (lower in dirSet) {
                return BatchRenamePlan(emptyList(), BatchRenameError.DUPLICATE)
            }
            dirSet.add(lower)
            items += BatchRenameItem(entry, newName)
        }
        return BatchRenamePlan(items, null)
    }
}
