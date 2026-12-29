package com.zenkit.files.domain

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipFile

data class ZipEntryInfo(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val compressedSize: Long,
    val modifiedTime: Long,
    val isSafe: Boolean,
)

data class ArchiveListing(
    val entries: List<ZipEntryInfo>,
    val truncated: Boolean,
)

data class ExtractSummary(
    val extractedFiles: Int,
    val extractedDirs: Int,
    val skippedUnsafe: Int,
    val failed: Int,
)

/** 纯代码实现的 ZIP 压缩包读取与解压，解压时阻止路径穿越（zip slip）。 */
object ZipArchive {
    const val MAX_ENTRIES = 2000
    private const val BUFFER_SIZE = 16 * 1024

    fun list(archivePath: String, limit: Int = MAX_ENTRIES): ArchiveListing {
        val entries = ArrayList<ZipEntryInfo>()
        var truncated = false
        ZipFile(File(archivePath)).use { zip ->
            val iterator = zip.entries()
            while (iterator.hasMoreElements()) {
                if (entries.size >= limit) {
                    truncated = true
                    break
                }
                val entry = iterator.nextElement()
                entries.add(
                    ZipEntryInfo(
                        name = entry.name,
                        isDirectory = entry.isDirectory,
                        size = entry.size.coerceAtLeast(0L),
                        compressedSize = entry.compressedSize.coerceAtLeast(0L),
                        modifiedTime = entry.time,
                        isSafe = isSafeEntryName(entry.name),
                    ),
                )
            }
        }
        return ArchiveListing(entries = entries, truncated = truncated)
    }

    /** 拒绝绝对路径、盘符路径与包含 `..` 分段的条目名。 */
    fun isSafeEntryName(name: String): Boolean {
        if (name.isEmpty() || name.indexOf('\u0000') >= 0) return false
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith("/")) return false
        if (normalized.length >= 2 && normalized[1] == ':' && normalized[0].isLetter()) return false
        val segments = normalized.split('/')
        return segments.none { it == ".." }
    }

    /**
     * 将压缩包解压到 [destDir]（不存在时自动创建）。
     * 不安全条目会被跳过并计入 [ExtractSummary.skippedUnsafe]；单个条目写入失败计入 `failed`。
     * 压缩包本身无法打开时抛出 [IOException]。
     */
    fun extract(archivePath: String, destDir: String): ExtractSummary {
        val destRoot = File(destDir).canonicalFile
        if (!destRoot.exists() && !destRoot.mkdirs()) {
            throw IOException("无法创建解压目录：${destRoot.path}")
        }
        val rootPrefix = destRoot.path + File.separator
        var files = 0
        var dirs = 0
        var skipped = 0
        var failed = 0
        val buffer = ByteArray(BUFFER_SIZE)
        ZipFile(File(archivePath)).use { zip ->
            val iterator = zip.entries()
            while (iterator.hasMoreElements()) {
                val entry = iterator.nextElement()
                if (!isSafeEntryName(entry.name)) {
                    skipped++
                    continue
                }
                val normalized = entry.name.replace('\\', '/')
                val target = try {
                    File(destRoot, normalized).canonicalFile
                } catch (_: IOException) {
                    failed++
                    continue
                }
                if (target != destRoot && !target.path.startsWith(rootPrefix)) {
                    skipped++
                    continue
                }
                try {
                    if (entry.isDirectory) {
                        if (!target.exists() && !target.mkdirs()) throw IOException("mkdir failed")
                        dirs++
                    } else {
                        val parent = target.parentFile
                        if (parent != null && !parent.exists() && !parent.mkdirs()) {
                            throw IOException("mkdir failed")
                        }
                        zip.getInputStream(entry).use { input ->
                            FileOutputStream(target).use { output ->
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    output.write(buffer, 0, read)
                                }
                            }
                        }
                        files++
                    }
                } catch (_: IOException) {
                    failed++
                } catch (_: SecurityException) {
                    failed++
                }
            }
        }
        return ExtractSummary(
            extractedFiles = files,
            extractedDirs = dirs,
            skippedUnsafe = skipped,
            failed = failed,
        )
    }
}
