package com.zenkit.files.domain

import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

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

data class CompressSummary(
    val files: Int,
    val dirs: Int,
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
     * [onProgress] 在每个条目处理完成后回调（`done` 从 1 递增到 `total`，包含跳过或失败的条目）。
     */
    fun extract(
        archivePath: String,
        destDir: String,
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
    ): ExtractSummary {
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
            val entries = ArrayList<ZipEntry>()
            val iterator = zip.entries()
            while (iterator.hasMoreElements()) {
                entries.add(iterator.nextElement())
            }
            val total = entries.size
            for (index in entries.indices) {
                val entry = entries[index]
                if (!isSafeEntryName(entry.name)) {
                    skipped++
                    onProgress(index + 1, total, entry.name)
                    continue
                }
                val normalized = entry.name.replace('\\', '/')
                val target = try {
                    File(destRoot, normalized).canonicalFile
                } catch (_: IOException) {
                    failed++
                    onProgress(index + 1, total, entry.name)
                    continue
                }
                if (target != destRoot && !target.path.startsWith(rootPrefix)) {
                    skipped++
                    onProgress(index + 1, total, entry.name)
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
                onProgress(index + 1, total, entry.name)
            }
        }
        return ExtractSummary(
            extractedFiles = files,
            extractedDirs = dirs,
            skippedUnsafe = skipped,
            failed = failed,
        )
    }

    /**
     * 将 [sources]（文件或文件夹，递归）压缩为 ZIP 写入 [archivePath]。
     * 先写入同目录的 `.part` 临时文件，全部成功后再改名，失败时清理临时文件并抛出异常。
     * 目标压缩包位于源目录内时不会被压缩进自身；多个同名源条目自动追加 ` (1)` 等后缀。
     */
    fun compress(
        sources: List<String>,
        archivePath: String,
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
    ): CompressSummary {
        if (sources.isEmpty()) throw IOException("没有可压缩的条目")
        val dest = File(archivePath).absoluteFile
        val parent = dest.parentFile ?: throw IOException("压缩包目标路径无效：$archivePath")
        if (!parent.exists() || !parent.isDirectory) throw IOException("目标目录不存在：${parent.path}")
        if (dest.exists()) throw IOException("目标文件已存在：${dest.path}")
        val temp = File(dest.path + ".part")
        if (temp.exists()) temp.delete()
        val roots = sources.map { File(it) }.distinctBy { it.absolutePath }
        roots.forEach { if (!it.exists()) throw FileNotFoundException("源条目不存在：${it.path}") }
        val skippedPaths = setOf(dest.canonicalFile.path, temp.canonicalFile.path)
        val planned = ArrayList<PlannedEntry>()
        val visitedDirs = HashSet<String>()
        val rootNames = ArrayList<String>()

        fun addTree(file: File, entryName: String) {
            val canonical = try {
                file.canonicalFile
            } catch (_: IOException) {
                file.absoluteFile
            }
            if (canonical.path in skippedPaths) return
            if (file.isDirectory) {
                if (!visitedDirs.add(canonical.path)) return
                val dirName = if (entryName.endsWith("/")) entryName else "$entryName/"
                planned.add(PlannedEntry(dirName, file, isDirectory = true))
                val children = file.listFiles().orEmpty().sortedBy { it.name }
                for (child in children) {
                    addTree(child, dirName + safeSegment(child.name))
                }
            } else {
                planned.add(PlannedEntry(entryName, file, isDirectory = false))
            }
        }

        for (src in roots) {
            val canonical = try {
                src.canonicalFile
            } catch (_: IOException) {
                src.absoluteFile
            }
            if (canonical.path in skippedPaths) continue
            val rootName = PathUtils.uniqueName(src.name, isDirectory = src.isDirectory, existing = rootNames)
            rootNames.add(rootName)
            addTree(src, rootName)
        }
        if (planned.isEmpty()) throw IOException("没有可压缩的条目")

        var files = 0
        var dirs = 0
        val buffer = ByteArray(BUFFER_SIZE)
        try {
            ZipOutputStream(FileOutputStream(temp)).use { out ->
                val total = planned.size
                for (index in planned.indices) {
                    val item = planned[index]
                    val entry = ZipEntry(item.name)
                    val modified = item.file.lastModified()
                    if (modified > 0L) entry.time = modified
                    if (item.isDirectory) {
                        out.putNextEntry(entry)
                        out.closeEntry()
                        dirs++
                    } else {
                        out.putNextEntry(entry)
                        FileInputStream(item.file).use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                out.write(buffer, 0, read)
                            }
                        }
                        out.closeEntry()
                        files++
                    }
                    onProgress(index + 1, total, item.name)
                }
            }
            if (dest.exists() || !temp.renameTo(dest)) throw IOException("无法写入压缩包：${dest.path}")
        } catch (e: Throwable) {
            temp.delete()
            throw e
        }
        return CompressSummary(files = files, dirs = dirs)
    }

    private fun safeSegment(name: String): String {
        val cleaned = name.replace('\\', '_').replace('/', '_')
        return cleaned.ifEmpty { "_" }
    }

    private data class PlannedEntry(
        val name: String,
        val file: File,
        val isDirectory: Boolean,
    )
}
