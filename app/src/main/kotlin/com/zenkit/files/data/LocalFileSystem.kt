package com.zenkit.files.data

import com.zenkit.files.domain.CopyProgress
import com.zenkit.files.domain.ErrorKind
import com.zenkit.files.domain.FileEntry
import com.zenkit.files.domain.FileOpException
import com.zenkit.files.domain.FileSystem
import com.zenkit.files.domain.NameError
import com.zenkit.files.domain.PathUtils
import com.zenkit.files.domain.SizeInfo
import com.zenkit.files.domain.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.NoSuchFileException

class LocalFileSystem(
    private val preferAtomicMove: Boolean = true,
) : FileSystem {

    override suspend fun list(directory: String): List<FileEntry> = withContext(Dispatchers.IO) {
        val dir = File(PathUtils.normalize(directory))
        if (!dir.exists()) throw FileOpException(ErrorKind.NOT_FOUND)
        if (!dir.isDirectory) throw FileOpException(ErrorKind.ILLEGAL_TARGET)
        val children = dir.listFiles() ?: throw FileOpException(ErrorKind.PERMISSION_DENIED)
        children.map { entryOf(it) }
    }

    override suspend fun stat(path: String): FileEntry? = withContext(Dispatchers.IO) {
        val file = File(PathUtils.normalize(path))
        if (file.exists()) entryOf(file) else null
    }

    override suspend fun createDirectory(parent: String, name: String): FileEntry = withContext(Dispatchers.IO) {
        val clean = requireValidName(name)
        val parentDir = File(PathUtils.normalize(parent))
        if (!parentDir.exists()) throw FileOpException(ErrorKind.NOT_FOUND)
        if (!parentDir.isDirectory) throw FileOpException(ErrorKind.ILLEGAL_TARGET)
        val target = File(parentDir, clean)
        if (target.exists()) throw FileOpException(ErrorKind.ALREADY_EXISTS)
        if (!target.mkdir()) throw FileOpException(ErrorKind.IO_ERROR, "无法创建目录")
        entryOf(target)
    }

    override suspend fun rename(path: String, newName: String): FileEntry = withContext(Dispatchers.IO) {
        val clean = requireValidName(newName)
        val source = File(PathUtils.normalize(path))
        if (!source.exists()) throw FileOpException(ErrorKind.NOT_FOUND)
        if (PathUtils.parent(PathUtils.normalize(source.path)) == null) throw FileOpException(ErrorKind.ILLEGAL_TARGET)
        // 按清理后的名称构造目标，避免 " name " 这类首尾空格差异
        val parentPath = File(source.absolutePath).parent ?: throw FileOpException(ErrorKind.ILLEGAL_TARGET)
        val target = File(parentPath, clean)
        if (PathUtils.normalize(target.path) == PathUtils.normalize(source.path)) return@withContext entryOf(source)
        if (target.exists()) throw FileOpException(ErrorKind.ALREADY_EXISTS)
        if (!source.renameTo(target)) throw FileOpException(ErrorKind.IO_ERROR, "重命名失败")
        entryOf(target)
    }

    override suspend fun delete(path: String): Unit = withContext(Dispatchers.IO) {
        val file = File(PathUtils.normalize(path))
        if (!file.exists()) throw FileOpException(ErrorKind.NOT_FOUND)
        if (PathUtils.parent(PathUtils.normalize(file.path)) == null) throw FileOpException(ErrorKind.ILLEGAL_TARGET)
        deleteRecursive(file)
    }

    override suspend fun copyTo(
        source: String,
        destination: String,
        onProgress: (CopyProgress) -> Unit,
        isCancelled: () -> Boolean,
    ): Unit = withContext(Dispatchers.IO) {
        val src = File(PathUtils.normalize(source))
        val dst = File(PathUtils.normalize(destination))
        if (!src.exists()) throw FileOpException(ErrorKind.NOT_FOUND)
        if (dst.exists()) throw FileOpException(ErrorKind.ALREADY_EXISTS)
        val dstParent = dst.parentFile
        if (dstParent == null || !dstParent.exists() || !dstParent.isDirectory) {
            throw FileOpException(ErrorKind.NOT_FOUND, "目标文件夹不存在")
        }
        val measure = Measure()
        try {
            measureInto(src, measure)
        } catch (e: IOException) {
            throw mapError(e)
        }
        val counter = CopyCounter(measure.bytes, measure.files)
        try {
            copyRecursive(src, dst, counter, onProgress, isCancelled)
        } catch (e: FileOpException) {
            deleteQuietly(dst)
            throw e
        } catch (e: IOException) {
            deleteQuietly(dst)
            throw mapError(e)
        } catch (e: SecurityException) {
            deleteQuietly(dst)
            throw FileOpException(ErrorKind.PERMISSION_DENIED, e.message)
        }
    }

    override suspend fun moveTo(source: String, destination: String): Unit = withContext(Dispatchers.IO) {
        val src = File(PathUtils.normalize(source))
        val dst = File(PathUtils.normalize(destination))
        if (!src.exists()) throw FileOpException(ErrorKind.NOT_FOUND)
        if (PathUtils.parent(PathUtils.normalize(src.path)) == null) throw FileOpException(ErrorKind.ILLEGAL_TARGET)
        if (dst.exists()) throw FileOpException(ErrorKind.ALREADY_EXISTS)
        val dstParent = dst.parentFile
        if (dstParent == null || !dstParent.exists() || !dstParent.isDirectory) {
            throw FileOpException(ErrorKind.NOT_FOUND, "目标文件夹不存在")
        }
        if (preferAtomicMove) {
            try {
                if (src.renameTo(dst)) return@withContext
            } catch (_: SecurityException) {
            }
        }
        val measure = Measure()
        try {
            measureInto(src, measure)
        } catch (e: IOException) {
            throw mapError(e)
        }
        val counter = CopyCounter(measure.bytes, measure.files)
        try {
            copyRecursive(src, dst, counter, {}, { false })
        } catch (e: FileOpException) {
            deleteQuietly(dst)
            throw e
        } catch (e: IOException) {
            deleteQuietly(dst)
            throw mapError(e)
        }
        try {
            deleteRecursive(src)
        } catch (e: FileOpException) {
            throw FileOpException(e.kind, "已复制到目标位置，但未能删除源：${e.detail.orEmpty()}")
        }
    }

    override suspend fun measure(path: String): SizeInfo = withContext(Dispatchers.IO) {
        val file = File(PathUtils.normalize(path))
        if (!file.exists()) throw FileOpException(ErrorKind.NOT_FOUND)
        if (file.isFile) {
            return@withContext SizeInfo(file.length().coerceAtLeast(0L), 1, 0)
        }
        val measure = Measure()
        try {
            measureInto(file, measure)
        } catch (e: IOException) {
            throw mapError(e)
        } catch (e: SecurityException) {
            throw FileOpException(ErrorKind.PERMISSION_DENIED, e.message)
        }
        SizeInfo(measure.bytes, measure.files, (measure.folders - 1).coerceAtLeast(0))
    }

    override suspend fun storageStats(path: String): StorageStats = withContext(Dispatchers.IO) {
        val file = File(PathUtils.normalize(path))
        val total = file.totalSpace
        if (total <= 0L) throw FileOpException(ErrorKind.IO_ERROR, "无法读取存储空间")
        StorageStats(totalBytes = total, availableBytes = file.usableSpace.coerceAtLeast(0L))
    }

    private fun requireValidName(name: String): String {
        val check = PathUtils.validateName(name)
        return when (check.error) {
            null -> check.cleanName
            NameError.TOO_LONG -> throw FileOpException(ErrorKind.NAME_TOO_LONG)
            else -> throw FileOpException(ErrorKind.INVALID_NAME)
        }
    }

    private fun entryOf(file: File): FileEntry {
        val isDirectory = file.isDirectory
        return FileEntry(
            path = PathUtils.normalize(file.path),
            name = file.name,
            isDirectory = isDirectory,
            size = if (isDirectory) 0L else file.length().coerceAtLeast(0L),
            lastModified = file.lastModified(),
        )
    }

    private fun measureInto(file: File, measure: Measure) {
        if (file.isDirectory) {
            measure.folders++
            val children = file.listFiles() ?: throw FileOpException(ErrorKind.PERMISSION_DENIED, file.path)
            for (child in children) measureInto(child, measure)
        } else {
            measure.files++
            measure.bytes += file.length().coerceAtLeast(0L)
        }
    }

    private fun copyRecursive(
        src: File,
        dst: File,
        counter: CopyCounter,
        onProgress: (CopyProgress) -> Unit,
        isCancelled: () -> Boolean,
    ) {
        if (isCancelled()) throw FileOpException(ErrorKind.CANCELLED)
        if (src.isDirectory) {
            if (!dst.mkdirs() && !dst.isDirectory) {
                throw FileOpException(ErrorKind.IO_ERROR, "无法创建目录 ${dst.path}")
            }
            val children = src.listFiles() ?: throw FileOpException(ErrorKind.PERMISSION_DENIED, src.path)
            for (child in children) {
                copyRecursive(child, File(dst, child.name), counter, onProgress, isCancelled)
            }
            dst.setLastModified(src.lastModified())
            return
        }
        var lastReportNanos = 0L
        var lastFiles = -1
        FileInputStream(src).use { input ->
            FileOutputStream(dst).use { output ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    if (isCancelled()) throw FileOpException(ErrorKind.CANCELLED)
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    counter.bytes += read
                    val now = System.nanoTime()
                    if (now - lastReportNanos >= REPORT_INTERVAL_NANOS || counter.files != lastFiles) {
                        lastReportNanos = now
                        lastFiles = counter.files
                        onProgress(
                            CopyProgress(
                                currentName = src.name,
                                bytesCopied = counter.bytes,
                                totalBytes = counter.totalBytes,
                                filesCopied = counter.files,
                                filesTotal = counter.totalFiles,
                            ),
                        )
                    }
                }
            }
        }
        counter.files++
        dst.setLastModified(src.lastModified())
        onProgress(
            CopyProgress(
                currentName = src.name,
                bytesCopied = counter.bytes,
                totalBytes = counter.totalBytes,
                filesCopied = counter.files,
                filesTotal = counter.totalFiles,
            ),
        )
    }

    private fun deleteRecursive(file: File) {
        if (file.isDirectory) {
            val children = file.listFiles() ?: throw FileOpException(ErrorKind.PERMISSION_DENIED, file.path)
            for (child in children) deleteRecursive(child)
        }
        if (!file.delete()) {
            file.setWritable(true)
            if (!file.delete()) throw FileOpException(ErrorKind.PERMISSION_DENIED, file.path)
        }
    }

    private fun deleteQuietly(file: File) {
        try {
            if (file.exists()) deleteRecursive(file)
        } catch (_: Exception) {
        }
    }

    private fun mapError(e: IOException): FileOpException = when (e) {
        is AccessDeniedException -> FileOpException(ErrorKind.PERMISSION_DENIED, e.message)
        is NoSuchFileException -> FileOpException(ErrorKind.NOT_FOUND, e.message)
        else -> {
            val message = e.message.orEmpty()
            when {
                message.contains("No space left", ignoreCase = true) ||
                    message.contains("ENOSPC", ignoreCase = true) -> FileOpException(ErrorKind.NO_SPACE, message)
                message.contains("Permission denied", ignoreCase = true) ||
                    message.contains("EACCES", ignoreCase = true) -> FileOpException(ErrorKind.PERMISSION_DENIED, message)
                else -> FileOpException(ErrorKind.IO_ERROR, message)
            }
        }
    }

    private class Measure {
        var bytes = 0L
        var files = 0
        var folders = 0
    }

    private class CopyCounter(
        val totalBytes: Long,
        val totalFiles: Int,
    ) {
        var bytes = 0L
        var files = 0
    }

    companion object {
        private const val BUFFER_SIZE = 128 * 1024
        private const val REPORT_INTERVAL_NANOS = 80_000_000L
    }
}
