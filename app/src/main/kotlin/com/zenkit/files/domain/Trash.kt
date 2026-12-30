package com.zenkit.files.domain

import java.util.Base64

/** 回收站中的一条记录：原路径、存放位置（批次 + 编号）与删除时间。 */
data class TrashItem(
    val id: String,
    val batchId: String,
    val originalPath: String,
    val isDirectory: Boolean,
    val deletedAt: Long,
)

data class TrashDeleteResult(
    val batchId: String?,
    val movedIds: List<String>,
    val failures: List<OpFailure>,
) {
    val moved: Int get() = movedIds.size
}

data class TrashRestoreResult(
    val restored: Int,
    val failures: List<OpFailure>,
)

/** 回收站内重命名的结果：[item] 为更新后的条目，失败时 [error] 为原因。 */
data class TrashRenameResult(
    val item: TrashItem?,
    val error: ErrorKind?,
)

interface TrashManifestStore {
    fun load(): List<TrashItem>
    fun save(items: List<TrashItem>)
}

/** 回收站清单的纯文本编解码：每行一条 `删除时间\t批次\t类型\t编号\t原路径`，批次 / 编号 / 路径为 Base64。 */
object TrashCodec {
    private val encoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder: Base64.Decoder = Base64.getUrlDecoder()

    fun encode(items: List<TrashItem>): String =
        items.joinToString("\n") { item ->
            listOf(
                item.deletedAt.toString(),
                encoder.encodeToString(item.batchId.toByteArray()),
                if (item.isDirectory) "1" else "0",
                encoder.encodeToString(item.id.toByteArray()),
                encoder.encodeToString(item.originalPath.toByteArray()),
            ).joinToString("\t")
        }

    fun decode(raw: String?): List<TrashItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size != 5) return@mapNotNull null
            val deletedAt = parts[0].toLongOrNull() ?: return@mapNotNull null
            val batchId = decodePart(parts[1]) ?: return@mapNotNull null
            val isDirectory = when (parts[2]) {
                "1" -> true
                "0" -> false
                else -> return@mapNotNull null
            }
            val id = decodePart(parts[3]) ?: return@mapNotNull null
            val originalPath = decodePart(parts[4]) ?: return@mapNotNull null
            if (batchId.isEmpty() || id.isEmpty() || originalPath.isEmpty()) return@mapNotNull null
            TrashItem(id, batchId, originalPath, isDirectory, deletedAt)
        }.distinctBy { it.batchId to it.id }.toList()
    }

    private fun decodePart(text: String): String? = try {
        String(decoder.decode(text))
    } catch (_: IllegalArgumentException) {
        null
    }
}

/**
 * 回收站管理：删除时把条目移入应用私有回收站目录（同存储卷优先原子移动），
 * 支持按批次撤销恢复（原位置已有同名项时自动改名）、超过保留期自动清理。
 */
class TrashManager(
    private val fs: FileSystem,
    trashDir: String,
    private val store: TrashManifestStore,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val root = PathUtils.normalize(trashDir)

    fun list(): List<TrashItem> = store.load().sortedByDescending { it.deletedAt }

    fun storedPath(item: TrashItem): String =
        PathUtils.join(PathUtils.join(root, BATCH_PREFIX + item.batchId), item.id)

    private fun batchDir(batchId: String): String = PathUtils.join(root, BATCH_PREFIX + batchId)

    suspend fun moveToTrash(
        paths: List<String>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): TrashDeleteResult {
        val total = paths.size
        if (total == 0) return TrashDeleteResult(null, emptyList(), emptyList())
        val rootReady = ensureRoot()
        val existing = store.load()
        val batchId = if (rootReady) nextBatchId(existing) else null
        val failures = ArrayList<OpFailure>()
        val movedIds = ArrayList<String>()
        val added = ArrayList<TrashItem>()
        val batch = batchId?.let { batchDir(it) }
        var batchCreated = false
        for ((index, raw) in paths.withIndex()) {
            val path = PathUtils.normalize(raw)
            try {
                if (!rootReady || batchId == null || batch == null) {
                    throw FileOpException(ErrorKind.IO_ERROR)
                }
                val stat = fs.stat(path) ?: throw FileOpException(ErrorKind.NOT_FOUND)
                if (!batchCreated) {
                    fs.createDirectory(root, BATCH_PREFIX + batchId)
                    batchCreated = true
                }
                val id = ITEM_PREFIX + index
                fs.moveTo(path, PathUtils.join(batch, id))
                added.add(
                    TrashItem(
                        id = id,
                        batchId = batchId,
                        originalPath = path,
                        isDirectory = stat.isDirectory,
                        deletedAt = now(),
                    ),
                )
                movedIds.add(id)
            } catch (e: FileOpException) {
                failures.add(OpFailure(path, e.kind))
            } catch (_: Exception) {
                failures.add(OpFailure(path, ErrorKind.IO_ERROR))
            }
            onProgress(index + 1, total)
        }
        if (movedIds.isEmpty()) {
            if (batchCreated && batch != null) runCatching { fs.delete(batch) }
            return TrashDeleteResult(null, emptyList(), failures)
        }
        val kept = trimToLimit(existing + added)
        store.save(kept)
        cleanupEmptyBatches(kept)
        return TrashDeleteResult(batchId, movedIds, failures)
    }

    /** 撤销某一批删除：把仍在回收站中的条目移回原路径；原路径已有同名项时自动生成不重名名称。 */
    suspend fun restoreBatch(batchId: String): TrashRestoreResult =
        restoreItems(store.load().filter { it.batchId == batchId })

    /** 恢复单个条目。 */
    suspend fun restoreItem(batchId: String, id: String): TrashRestoreResult {
        val item = store.load().firstOrNull { it.batchId == batchId && it.id == id }
            ?: return TrashRestoreResult(0, listOf(OpFailure("", ErrorKind.NOT_FOUND)))
        return restoreItems(listOf(item))
    }

    /** 恢复回收站中的全部条目。 */
    suspend fun restoreAll(): TrashRestoreResult = restoreItems(store.load())

    /**
     * 回收站内重命名：只更新清单中的原路径名称（暂存文件仍保存在私有目录），
     * 恢复时按新名称还原。同目录其他待恢复条目重名时返回 [ErrorKind.ALREADY_EXISTS]。
     */
    suspend fun rename(batchId: String, id: String, newName: String): TrashRenameResult {
        val check = PathUtils.validateName(newName)
        if (check.error != null) return TrashRenameResult(null, ErrorKind.ILLEGAL_TARGET)
        val all = store.load()
        val index = all.indexOfFirst { it.batchId == batchId && it.id == id }
        if (index < 0) return TrashRenameResult(null, ErrorKind.NOT_FOUND)
        val current = all[index]
        val parent = PathUtils.parent(current.originalPath)
            ?: return TrashRenameResult(null, ErrorKind.ILLEGAL_TARGET)
        val newPath = PathUtils.join(parent, check.cleanName)
        if (newPath == PathUtils.normalize(current.originalPath)) return TrashRenameResult(current, null)
        val conflict = all.any { other ->
            (other.batchId != current.batchId || other.id != current.id) &&
                other.originalPath.equals(newPath, ignoreCase = true)
        }
        if (conflict) return TrashRenameResult(null, ErrorKind.ALREADY_EXISTS)
        val updated = current.copy(originalPath = newPath)
        val next = all.toMutableList()
        next[index] = updated
        store.save(next)
        return TrashRenameResult(updated, null)
    }

    private suspend fun restoreItems(items: List<TrashItem>): TrashRestoreResult {
        if (items.isEmpty()) return TrashRestoreResult(0, emptyList())
        val keys = items.mapTo(HashSet()) { it.batchId to it.id }
        val remaining = store.load().filterNot { (it.batchId to it.id) in keys }.toMutableList()
        val failures = ArrayList<OpFailure>()
        var restored = 0
        for (item in items) {
            val stored = storedPath(item)
            val exists = try {
                fs.stat(stored) != null
            } catch (_: Exception) {
                false
            }
            if (!exists) {
                // 回收站里已不存在（被清理或外部删除）：丢弃清单项并提示失败
                failures.add(OpFailure(item.originalPath, ErrorKind.NOT_FOUND))
                continue
            }
            try {
                val parent = PathUtils.parent(item.originalPath) ?: throw FileOpException(ErrorKind.ILLEGAL_TARGET)
                val name = PathUtils.nameOf(item.originalPath)
                if (name.isEmpty()) throw FileOpException(ErrorKind.ILLEGAL_TARGET)
                val existing = fs.list(parent)
                val targetName = PathUtils.uniqueName(name, item.isDirectory, existing.map { it.name })
                val target = PathUtils.join(parent, targetName)
                fs.moveTo(stored, target)
                restored++
            } catch (e: FileOpException) {
                failures.add(OpFailure(item.originalPath, e.kind))
                remaining.add(item)
            } catch (_: Exception) {
                failures.add(OpFailure(item.originalPath, ErrorKind.IO_ERROR))
                remaining.add(item)
            }
        }
        store.save(remaining)
        cleanupEmptyBatches(remaining)
        return TrashRestoreResult(restored, failures)
    }

    /** 清空回收站（彻底删除所有暂存条目），返回清除条数；删除失败的条目保留在清单中。 */
    suspend fun clearAll(): Int {
        val all = store.load()
        if (all.isEmpty()) return 0
        val kept = ArrayList<TrashItem>()
        var removed = 0
        for (item in all) {
            val stored = storedPath(item)
            val exists = try {
                fs.stat(stored) != null
            } catch (_: Exception) {
                false
            }
            if (!exists) {
                removed++
                continue
            }
            try {
                fs.delete(stored)
                removed++
            } catch (_: Exception) {
                kept.add(item)
            }
        }
        store.save(kept)
        cleanupEmptyBatches(kept)
        return removed
    }

    /** 清理超过保留期的回收站条目，返回移除条数。 */
    suspend fun purgeExpired(retentionMs: Long = RETENTION_MS): Int {
        val all = store.load()
        if (all.isEmpty()) return 0
        val cutoff = now() - retentionMs
        val expired = all.filter { it.deletedAt <= cutoff }
        if (expired.isEmpty()) return 0
        val kept = all.filter { it.deletedAt > cutoff }.toMutableList()
        var purged = 0
        for (item in expired) {
            val stored = storedPath(item)
            val exists = try {
                fs.stat(stored) != null
            } catch (_: Exception) {
                false
            }
            if (!exists) {
                purged++
                continue
            }
            try {
                fs.delete(stored)
                purged++
            } catch (_: Exception) {
                kept.add(item)
            }
        }
        store.save(kept)
        cleanupEmptyBatches(kept)
        return purged
    }

    private suspend fun ensureRoot(): Boolean = try {
        if (fs.stat(root) == null) {
            val parent = PathUtils.parent(root)
            val name = PathUtils.nameOf(root)
            if (parent != null && name.isNotEmpty()) fs.createDirectory(parent, name)
        }
        fs.stat(root) != null
    } catch (_: Exception) {
        false
    }

    private suspend fun nextBatchId(existing: List<TrashItem>): String {
        val base = now().toString()
        var candidate = base
        var suffix = 1
        while (existing.any { it.batchId == candidate } || batchDirExists(candidate)) {
            candidate = "${base}_${suffix++}"
        }
        return candidate
    }

    /** 探测批次目录是否已存在；探测失败按「不存在」处理，避免异常中断整批删除。 */
    private suspend fun batchDirExists(batchId: String): Boolean = try {
        fs.stat(batchDir(batchId)) != null
    } catch (_: Exception) {
        false
    }

    /** 超过 [MAX_ENTRIES] 时优先清理最旧的条目；删除失败的保留在清单中。 */
    private suspend fun trimToLimit(items: List<TrashItem>): List<TrashItem> {
        if (items.size <= MAX_ENTRIES) return items
        val kept = ArrayList<TrashItem>()
        for (item in items.sortedByDescending { it.deletedAt }) {
            if (kept.size < MAX_ENTRIES) {
                kept.add(item)
                continue
            }
            try {
                fs.delete(storedPath(item))
            } catch (_: Exception) {
                kept.add(item)
            }
        }
        return kept
    }

    private suspend fun cleanupEmptyBatches(remaining: List<TrashItem>) {
        val active = remaining.map { BATCH_PREFIX + it.batchId }.toSet()
        try {
            val dirs = fs.list(root)
            for (dir in dirs) {
                if (!dir.isDirectory || dir.name in active) continue
                try {
                    if (fs.list(dir.path).isEmpty()) fs.delete(dir.path)
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        const val RETENTION_MS = 7L * 24 * 60 * 60 * 1000
        const val MAX_ENTRIES = 200
        private const val BATCH_PREFIX = "b_"
        private const val ITEM_PREFIX = "item_"
    }
}
