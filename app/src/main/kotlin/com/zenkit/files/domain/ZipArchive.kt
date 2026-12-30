package com.zenkit.files.domain

import net.lingala.zip4j.exception.ZipException
import org.apache.commons.compress.PasswordRequiredException
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.tukaani.xz.CorruptedInputException
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import net.lingala.zip4j.ZipFile as Zip4jFile

enum class ArchiveFormat { ZIP, SEVEN_Z }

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
    val encrypted: Boolean = false,
    val format: ArchiveFormat = ArchiveFormat.ZIP,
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

/** 压缩包需要密码或密码不正确。 */
class ArchivePasswordException(
    val wrong: Boolean,
    cause: Throwable? = null,
) : IOException(if (wrong) "密码错误" else "需要密码", cause)

/**
 * 压缩包读取、解压与 ZIP 压缩。
 * - ZIP：支持标准 / ZIP64、ZipCrypto 与 AES 加密读取（zip4j，Apache-2.0）。
 * - 7z：支持浏览与解压（commons-compress Apache-2.0 + xz 公有领域）。
 * 解压时阻止路径穿越（zip slip），不安全条目跳过。
 */
object ZipArchive {
    const val MAX_ENTRIES = 2000
    private const val BUFFER_SIZE = 16 * 1024
    private val SEVEN_Z_MAGIC = byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte(), 0x27, 0x1C)

    fun isSupportedName(name: String): Boolean =
        FileClassifier.extensionOf(name) in setOf("zip", "7z")

    fun list(archivePath: String, limit: Int = MAX_ENTRIES, password: String? = null): ArchiveListing {
        val file = File(archivePath)
        val effectivePassword = password?.takeIf { it.isNotEmpty() }
        return when (formatOf(file)) {
            ArchiveFormat.ZIP -> listZip(file, limit, effectivePassword)
            ArchiveFormat.SEVEN_Z -> listSevenZ(file, limit, effectivePassword)
        }
    }

    private fun listZip(file: File, limit: Int, password: String?): ArchiveListing {
        val zip = openZip(file, password)
        return zip.use {
            val encrypted = zip.isEncrypted
            val headers = zip.fileHeaders
            val entries = ArrayList<ZipEntryInfo>()
            var truncated = false
            for (header in headers) {
                if (entries.size >= limit) {
                    truncated = true
                    break
                }
                val name = header.fileName
                entries.add(
                    ZipEntryInfo(
                        name = name,
                        isDirectory = header.isDirectory,
                        size = header.uncompressedSize.coerceAtLeast(0L),
                        compressedSize = header.compressedSize.coerceAtLeast(0L),
                        modifiedTime = normalizeZipTime(header.lastModifiedTime),
                        isSafe = isSafeEntryName(name),
                    ),
                )
            }
            ArchiveListing(
                entries = entries,
                truncated = truncated,
                encrypted = encrypted,
                format = ArchiveFormat.ZIP,
            )
        }
    }

    private fun listSevenZ(file: File, limit: Int, password: String?): ArchiveListing {
        val seven = openSevenZ(file, password)
        return seven.use { archive ->
            val entries = ArrayList<ZipEntryInfo>()
            var truncated = false
            for (entry in archive.entries) {
                if (entries.size >= limit) {
                    truncated = true
                    break
                }
                val name = entry.name
                val size = if (entry.size >= 0L) entry.size else 0L
                entries.add(
                    ZipEntryInfo(
                        name = name,
                        isDirectory = entry.isDirectory,
                        size = size,
                        compressedSize = 0L,
                        modifiedTime = if (entry.getHasLastModifiedDate()) {
                            entry.lastModifiedDate?.time ?: 0L
                        } else {
                            0L
                        },
                        isSafe = !entry.isAntiItem && isSafeEntryName(name),
                    ),
                )
            }
            ArchiveListing(
                entries = entries,
                truncated = truncated,
                encrypted = false,
                format = ArchiveFormat.SEVEN_Z,
            )
        }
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
     * 压缩包本身无法打开时抛出 [IOException]；加密压缩包缺少密码或密码错误时抛出 [ArchivePasswordException]。
     * [onProgress] 在每个条目处理完成后回调（`done` 从 1 递增到 `total`，包含跳过或失败的条目）。
     */
    fun extract(
        archivePath: String,
        destDir: String,
        password: String? = null,
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
    ): ExtractSummary {
        val file = File(archivePath)
        val effectivePassword = password?.takeIf { it.isNotEmpty() }
        return when (formatOf(file)) {
            ArchiveFormat.ZIP -> extractZip(file, destDir, effectivePassword, onProgress)
            ArchiveFormat.SEVEN_Z -> extractSevenZ(file, destDir, effectivePassword, onProgress)
        }
    }

    private fun extractZip(
        file: File,
        destDir: String,
        password: String?,
        onProgress: (done: Int, total: Int, name: String) -> Unit,
    ): ExtractSummary {
        val zip = openZip(file, password)
        return zip.use {
            val dest = openDestRoot(destDir)
            val headers = zip.fileHeaders
            val total = headers.size
            var files = 0
            var dirs = 0
            var skipped = 0
            var failed = 0
            val buffer = ByteArray(BUFFER_SIZE)
            headers.forEachIndexed { index, header ->
                val name = header.fileName
                if (!isSafeEntryName(name)) {
                    skipped++
                    onProgress(index + 1, total, name)
                    return@forEachIndexed
                }
                val target = dest.resolve(name) ?: run {
                    skipped++
                    onProgress(index + 1, total, name)
                    return@forEachIndexed
                }
                try {
                    if (header.isDirectory) {
                        if (!target.exists() && !target.mkdirs()) throw IOException("mkdir failed")
                        dirs++
                    } else {
                        val parent = target.parentFile
                        if (parent != null && !parent.exists() && !parent.mkdirs()) {
                            throw IOException("mkdir failed")
                        }
                        zip.getInputStream(header).use { input ->
                            FileOutputStream(target).use { output ->
                                copyStream(input, output, buffer)
                            }
                        }
                        files++
                    }
                } catch (e: ArchivePasswordException) {
                    throw e
                } catch (e: ZipException) {
                    runCatching { if (!header.isDirectory) target.delete() }
                    if (isZipPasswordError(e)) {
                        throw ArchivePasswordException(wrong = true, cause = e)
                    }
                    failed++
                } catch (_: IOException) {
                    runCatching { if (!header.isDirectory) target.delete() }
                    failed++
                } catch (_: SecurityException) {
                    runCatching { if (!header.isDirectory) target.delete() }
                    failed++
                }
                onProgress(index + 1, total, name)
            }
            ExtractSummary(
                extractedFiles = files,
                extractedDirs = dirs,
                skippedUnsafe = skipped,
                failed = failed,
            )
        }
    }

    private fun extractSevenZ(
        file: File,
        destDir: String,
        password: String?,
        onProgress: (done: Int, total: Int, name: String) -> Unit,
    ): ExtractSummary {
        val seven = openSevenZ(file, password)
        return seven.use { archive ->
            val dest = openDestRoot(destDir)
            val entries = archive.entries.toList()
            val total = entries.size
            var files = 0
            var dirs = 0
            var skipped = 0
            var failed = 0
            val buffer = ByteArray(BUFFER_SIZE)
            entries.forEachIndexed { index, entry ->
                val name = entry.name
                if (entry.isAntiItem || !isSafeEntryName(name)) {
                    skipped++
                    onProgress(index + 1, total, name)
                    return@forEachIndexed
                }
                val target = dest.resolve(name) ?: run {
                    skipped++
                    onProgress(index + 1, total, name)
                    return@forEachIndexed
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
                        if (entry.hasStream()) {
                            archive.getInputStream(entry).use { input ->
                                FileOutputStream(target).use { output ->
                                    copyStream(input, output, buffer)
                                }
                            }
                        } else {
                            FileOutputStream(target).close()
                        }
                        files++
                    }
                } catch (e: ArchivePasswordException) {
                    throw e
                } catch (e: PasswordRequiredException) {
                    runCatching { if (!entry.isDirectory) target.delete() }
                    throw ArchivePasswordException(wrong = !password.isNullOrEmpty(), cause = e)
                } catch (e: CorruptedInputException) {
                    runCatching { if (!entry.isDirectory) target.delete() }
                    if (!password.isNullOrEmpty()) {
                        throw ArchivePasswordException(wrong = true, cause = e)
                    }
                    failed++
                } catch (_: IOException) {
                    runCatching { if (!entry.isDirectory) target.delete() }
                    failed++
                } catch (_: SecurityException) {
                    runCatching { if (!entry.isDirectory) target.delete() }
                    failed++
                }
                onProgress(index + 1, total, name)
            }
            ExtractSummary(
                extractedFiles = files,
                extractedDirs = dirs,
                skippedUnsafe = skipped,
                failed = failed,
            )
        }
    }

    private fun openZip(file: File, password: String?): Zip4jFile {
        val probe = Zip4jFile(file)
        val valid = try {
            probe.isValidZipFile
        } catch (_: ZipException) {
            false
        }
        if (!valid) {
            runCatching { probe.close() }
            throw IOException("无效的 ZIP 压缩包")
        }
        val encrypted = try {
            probe.isEncrypted
        } catch (e: ZipException) {
            runCatching { probe.close() }
            throw e
        }
        if (!encrypted) return probe
        runCatching { probe.close() }
        if (password.isNullOrEmpty()) throw ArchivePasswordException(wrong = false)
        return Zip4jFile(file, password.toCharArray())
    }

    private fun openSevenZ(file: File, password: String?): SevenZFile {
        val builder = SevenZFile.builder().setFile(file)
        if (!password.isNullOrEmpty()) builder.setPassword(password.toCharArray())
        return try {
            builder.get()
        } catch (e: PasswordRequiredException) {
            throw ArchivePasswordException(wrong = !password.isNullOrEmpty(), cause = e)
        } catch (e: IOException) {
            if (!password.isNullOrEmpty() && looksLikeWrongPassword(e)) {
                throw ArchivePasswordException(wrong = true, cause = e)
            }
            throw e
        }
    }

    private fun isZipPasswordError(e: ZipException): Boolean =
        e.type == ZipException.Type.WRONG_PASSWORD ||
            e.type == ZipException.Type.CHECKSUM_MISMATCH ||
            e.message?.contains("password", ignoreCase = true) == true

    private fun looksLikeWrongPassword(e: Throwable): Boolean {
        var current: Throwable? = e
        var depth = 0
        while (current != null && depth < 4) {
            if (current is CorruptedInputException) return true
            if (current.javaClass.name.contains("CryptException")) return true
            current = current.cause
            depth++
        }
        return false
    }

    private fun normalizeZipTime(raw: Long): Long = if (raw in 1 until 10_000_000_000L) raw * 1000L else raw

    private fun formatOf(file: File): ArchiveFormat {
        if (FileClassifier.extensionOf(file.name) == "7z") return ArchiveFormat.SEVEN_Z
        if (file.isFile) {
            val header = ByteArray(SEVEN_Z_MAGIC.size)
            val read = runCatching {
                FileInputStream(file).use { input -> input.read(header) }
            }.getOrDefault(-1)
            if (read == SEVEN_Z_MAGIC.size && header.contentEquals(SEVEN_Z_MAGIC)) return ArchiveFormat.SEVEN_Z
        }
        return ArchiveFormat.ZIP
    }

    private fun copyStream(input: java.io.InputStream, output: java.io.OutputStream, buffer: ByteArray) {
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
        }
    }

    private class DestRoot(private val root: File) {
        private val rootPrefix = root.path + File.separator

        fun resolve(name: String): File? {
            val normalized = name.replace('\\', '/')
            val target = try {
                File(root, normalized).canonicalFile
            } catch (_: IOException) {
                return null
            }
            if (target != root && !target.path.startsWith(rootPrefix)) return null
            return target
        }
    }

    private fun openDestRoot(destDir: String): DestRoot {
        val root = File(destDir).canonicalFile
        if (!root.exists() && !root.mkdirs()) {
            throw IOException("无法创建解压目录：${root.path}")
        }
        return DestRoot(root)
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
                            copyStream(input, out, buffer)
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
