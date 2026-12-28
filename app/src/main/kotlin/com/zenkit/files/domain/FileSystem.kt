package com.zenkit.files.domain

interface FileSystem {
    suspend fun list(directory: String): List<FileEntry>

    suspend fun stat(path: String): FileEntry?

    suspend fun createDirectory(parent: String, name: String): FileEntry

    suspend fun rename(path: String, newName: String): FileEntry

    suspend fun delete(path: String)

    /** 把 [source] 复制到精确路径 [destination]（该路径必须不存在）。取消或失败时清理半成品并抛出 [FileOpException]。 */
    suspend fun copyTo(
        source: String,
        destination: String,
        onProgress: (CopyProgress) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    )

    /** 把 [source] 移动到精确路径 [destination]（优先原子重命名，失败则复制后删除源）。 */
    suspend fun moveTo(source: String, destination: String)

    suspend fun measure(path: String): SizeInfo

    suspend fun storageStats(path: String): StorageStats
}
