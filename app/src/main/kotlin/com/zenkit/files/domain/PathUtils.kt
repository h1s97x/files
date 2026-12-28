package com.zenkit.files.domain

data class PathCrumb(
    val name: String,
    val path: String,
)

enum class NameError { BLANK, RESERVED, INVALID_CHAR, TOO_LONG }

data class NameCheck(
    val cleanName: String,
    val error: NameError?,
) {
    val isValid: Boolean get() = error == null
}

object PathUtils {
    const val MAX_NAME_LENGTH = 255

    fun normalize(path: String): String {
        val unified = path.replace('\\', '/')
        if (unified.isEmpty()) return ""
        val prefix: String
        val rest: String
        when {
            unified.startsWith("/") -> {
                prefix = "/"
                rest = unified
            }
            unified.length >= 2 && unified[1] == ':' && unified[0].isLetter() -> {
                prefix = unified.substring(0, 2)
                rest = unified.substring(2)
            }
            else -> {
                prefix = ""
                rest = unified
            }
        }
        val segments = ArrayList<String>()
        for (part in rest.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> when {
                    segments.isNotEmpty() && segments.last() != ".." -> segments.removeAt(segments.size - 1)
                    prefix.isEmpty() -> segments.add("..")
                }
                else -> segments.add(part)
            }
        }
        val body = segments.joinToString("/")
        return when {
            prefix == "/" -> "/$body"
            prefix.isEmpty() -> body.ifEmpty { "." }
            body.isEmpty() -> "$prefix/"
            else -> "$prefix/$body"
        }
    }

    fun join(base: String, name: String): String {
        if (base.isEmpty()) return normalize(name)
        return normalize(base.trimEnd('/') + "/" + name)
    }

    fun parent(path: String): String? {
        val normalized = normalize(path)
        if (normalized.isEmpty() || normalized == "/" || normalized == "." || normalized == "..") return null
        if (normalized.length == 3 && normalized[1] == ':' && normalized[2] == '/') return null
        val slash = normalized.lastIndexOf('/')
        if (slash < 0) return null
        if (slash == 0) return "/"
        val head = normalized.substring(0, slash)
        return if (head.length == 2 && head[1] == ':') "$head/" else head
    }

    fun nameOf(path: String): String {
        val normalized = normalize(path)
        if (normalized == "/" || normalized == "." || normalized == "..") return ""
        if (normalized.length == 3 && normalized[1] == ':' && normalized[2] == '/') return ""
        val slash = normalized.lastIndexOf('/')
        return if (slash < 0) normalized else normalized.substring(slash + 1)
    }

    fun isRoot(path: String): Boolean = parent(path) == null

    fun isUnderOrSelf(path: String, ancestor: String): Boolean {
        val p = normalize(path)
        val a = normalize(ancestor)
        if (p == a) return true
        val prefix = if (a.endsWith("/")) a else "$a/"
        return p.startsWith(prefix)
    }

    fun isHiddenName(name: String): Boolean = name.startsWith(".") && name != "." && name != ".."

    fun downloadDir(root: String): String = join(root, "Download")

    fun validateName(name: String): NameCheck {
        val clean = name.trim()
        val error = when {
            clean.isEmpty() -> NameError.BLANK
            clean == "." || clean == ".." -> NameError.RESERVED
            clean.any { it == '/' || it == '\u0000' } -> NameError.INVALID_CHAR
            clean.codePointCount(0, clean.length) > MAX_NAME_LENGTH -> NameError.TOO_LONG
            else -> null
        }
        return NameCheck(clean, error)
    }

    /**
     * 在已有名称中为 [name] 找一个不冲突的名字：`报告.pdf` -> `报告 (1).pdf`，目录不拆扩展名。
     * 比较忽略大小写，与共享存储的实际行为保持一致。
     */
    fun uniqueName(name: String, isDirectory: Boolean, existing: Collection<String>): String {
        val taken = existing.mapTo(HashSet()) { it.lowercase() }
        if (name.lowercase() !in taken) return name
        val dot = name.lastIndexOf('.')
        val hasExt = !isDirectory && dot > 0 && dot < name.length - 1
        val base = if (hasExt) name.substring(0, dot) else name
        val ext = if (hasExt) name.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = "$base ($index)$ext"
            if (candidate.lowercase() !in taken) return candidate
            index++
        }
    }

    fun breadcrumbs(root: String, current: String, rootLabel: String): List<PathCrumb> {
        val r = normalize(root)
        val c = normalize(current)
        if (!isUnderOrSelf(c, r)) return listOf(PathCrumb(rootLabel, r))
        val crumbs = ArrayList<PathCrumb>()
        crumbs.add(PathCrumb(rootLabel, r))
        val relative = c.removePrefix(r).trim('/')
        if (relative.isEmpty()) return crumbs
        var acc = r
        for (segment in relative.split('/')) {
            if (segment.isEmpty()) continue
            acc = join(acc, segment)
            crumbs.add(PathCrumb(segment, acc))
        }
        return crumbs
    }

    /** 相对 [base] 的展示路径，根目录返回空串。 */
    fun relativeTo(base: String, path: String): String {
        val b = normalize(base)
        val p = normalize(path)
        if (!isUnderOrSelf(p, b)) return p
        return p.removePrefix(b).trim('/')
    }
}
