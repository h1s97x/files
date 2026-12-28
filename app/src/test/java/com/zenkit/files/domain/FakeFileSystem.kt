package com.zenkit.files.domain

import kotlin.test.assertTrue

/** 内存版 [FileSystem]，用于扫描器与 FileManager 的纯逻辑测试。 */
class FakeFileSystem : FileSystem {
    private val entries = LinkedHashMap<String, FileEntry>()

    val listCalls = ArrayList<String>()
    val copied = ArrayList<Pair<String, String>>()
    val moved = ArrayList<Pair<String, String>>()
    val deleted = ArrayList<String>()

    val unreadableDirs = HashSet<String>()
    val failCopy = HashMap<String, ErrorKind>()
    val failMove = HashMap<String, ErrorKind>()
    val failDelete = HashMap<String, ErrorKind>()

    /** 非空时 copyTo 在该次调用抛出的异常类别。 */
    var copyCancelAfterChunks: Int? = null

    fun dir(path: String, lastModified: Long = 0L): FakeFileSystem {
        val p = PathUtils.normalize(path)
        entries[p] = FileEntry(p, PathUtils.nameOf(p), true, 0L, lastModified)
        return this
    }

    fun file(path: String, size: Long = 1L, lastModified: Long = 0L): FakeFileSystem {
        val p = PathUtils.normalize(path)
        entries[p] = FileEntry(p, PathUtils.nameOf(p), false, size, lastModified)
        return this
    }

    fun exists(path: String): Boolean = PathUtils.normalize(path) in entries

    fun entry(path: String): FileEntry? = entries[PathUtils.normalize(path)]

    override suspend fun list(directory: String): List<FileEntry> {
        val dir = PathUtils.normalize(directory)
        listCalls += dir
        if (dir in unreadableDirs) throw FileOpException(ErrorKind.PERMISSION_DENIED)
        val meta = entries[dir] ?: throw FileOpException(ErrorKind.NOT_FOUND)
        if (!meta.isDirectory) throw FileOpException(ErrorKind.ILLEGAL_TARGET)
        return entries.values.filter { PathUtils.parent(it.path) == dir }
    }

    override suspend fun stat(path: String): FileEntry? = entries[PathUtils.normalize(path)]

    override suspend fun createDirectory(parent: String, name: String): FileEntry {
        val clean = PathUtils.validateName(name).cleanName
        return dir(PathUtils.join(parent, clean)).entry(PathUtils.join(parent, clean))!!
    }

    override suspend fun rename(path: String, newName: String): FileEntry {
        val p = PathUtils.normalize(path)
        val old = entries[p] ?: throw FileOpException(ErrorKind.NOT_FOUND)
        val clean = PathUtils.validateName(newName).cleanName
        val target = PathUtils.join(PathUtils.parent(p) ?: throw FileOpException(ErrorKind.ILLEGAL_TARGET), clean)
        if (target == p) return old
        if (target in entries) throw FileOpException(ErrorKind.ALREADY_EXISTS)
        entries.remove(p)
        val updated = old.copy(path = target, name = clean)
        entries[target] = updated
        return updated
    }

    override suspend fun delete(path: String) {
        val p = PathUtils.normalize(path)
        if (p !in entries) throw FileOpException(ErrorKind.NOT_FOUND)
        failDelete[p]?.let { throw FileOpException(it) }
        deleted += p
        val removed = entries.keys.filter { it == p || PathUtils.isUnderOrSelf(it, p) }
        entries.keys.removeAll(removed.toSet())
    }

    override suspend fun copyTo(
        source: String,
        destination: String,
        onProgress: (CopyProgress) -> Unit,
        isCancelled: () -> Boolean,
    ) {
        val src = PathUtils.normalize(source)
        val dst = PathUtils.normalize(destination)
        val meta = entries[src] ?: throw FileOpException(ErrorKind.NOT_FOUND)
        if (dst in entries) throw FileOpException(ErrorKind.ALREADY_EXISTS)
        failCopy[src]?.let { throw FileOpException(it) }
        if (isCancelled()) throw FileOpException(ErrorKind.CANCELLED)
        copied += src to dst
        val chunks = copyCancelAfterChunks
        if (chunks != null) {
            // 模拟复制到一半被取消
            repeat(chunks) { i ->
                if (isCancelled()) throw FileOpException(ErrorKind.CANCELLED)
                onProgress(CopyProgress(meta.name, (i + 1).toLong(), meta.size.coerceAtLeast(1L), 0, 1))
            }
            throw FileOpException(ErrorKind.CANCELLED)
        }
        entries[dst] = meta.copy(path = dst, name = PathUtils.nameOf(dst))
        onProgress(CopyProgress(meta.name, meta.size, meta.size, 1, 1))
    }

    override suspend fun moveTo(source: String, destination: String) {
        val src = PathUtils.normalize(source)
        val dst = PathUtils.normalize(destination)
        val meta = entries[src] ?: throw FileOpException(ErrorKind.NOT_FOUND)
        if (dst in entries) throw FileOpException(ErrorKind.ALREADY_EXISTS)
        failMove[src]?.let { throw FileOpException(it) }
        moved += src to dst
        entries.remove(src)
        entries[dst] = meta.copy(path = dst, name = PathUtils.nameOf(dst))
    }

    override suspend fun measure(path: String): SizeInfo {
        val p = PathUtils.normalize(path)
        val meta = entries[p] ?: throw FileOpException(ErrorKind.NOT_FOUND)
        return SizeInfo(meta.size, if (meta.isDirectory) 0 else 1, if (meta.isDirectory) 1 else 0)
    }

    override suspend fun storageStats(path: String): StorageStats = StorageStats(1000, 400)

    fun assertNoDuplicates() {
        val keys = entries.keys.toList()
        assertTrue(keys.size == keys.toSet().size, "entries 存在重复路径: $keys")
    }
}
