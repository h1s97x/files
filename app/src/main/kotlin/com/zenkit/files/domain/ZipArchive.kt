package com.zenkit.files.domain

import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.PasswordRequiredException
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.tukaani.xz.CorruptedInputException
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.ClosedChannelException
import java.nio.channels.FileChannel
import java.nio.channels.NonWritableChannelException
import java.nio.channels.SeekableByteChannel
import java.nio.file.attribute.FileTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import net.lingala.zip4j.ZipFile as Zip4jFile
import net.lingala.zip4j.io.outputstream.ZipOutputStream as Zip4jOutputStream

enum class ArchiveFormat { ZIP, SEVEN_Z, TAR, TAR_GZ, TAR_BZ2, TAR_XZ, GZIP, BZIP2, XZ }

enum class CompressFormat { ZIP, SEVEN_Z }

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

/** 用户取消了压缩或解压操作，临时产物已清理。 */
class ArchiveCancelException : IOException("已取消")

/**
 * 压缩包读取、解压与压缩创建。
 * - ZIP：支持标准 / ZIP64、ZipCrypto 与 AES 加密读取；创建未加密 ZIP 或 AES-256 加密 ZIP（zip4j，Apache-2.0）。
 * - 7z：支持浏览、解压与创建（可选内容加密；commons-compress Apache-2.0 + xz 公有领域）。
 * - TAR / TAR.GZ / TAR.BZ2 / TAR.XZ 与单文件 GZ / BZ2 / XZ：支持浏览和解压（commons-compress）。
 * 解压时阻止路径穿越（zip slip），不安全条目与符号链接条目跳过。
 */
object ZipArchive {
    const val MAX_ENTRIES = 2000
    private const val BUFFER_SIZE = 16 * 1024
    private const val TAR_MAGIC_OFFSET = 257
    private val SEVEN_Z_MAGIC = byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte(), 0x27, 0x1C)
    private val XZ_MAGIC = byteArrayOf(0xFD.toByte(), 0x37, 0x7A, 0x58, 0x5A, 0x00)
    private val SUPPORTED_EXT = setOf("zip", "7z", "tar", "gz", "tgz", "bz2", "tbz2", "tbz", "xz", "txz")
    private val USTAR_MAGIC = "ustar".toByteArray(Charsets.US_ASCII)
    private val ZIP_PART_RE = Regex("^.+\\.z(\\d{2})$", RegexOption.IGNORE_CASE)
    private val NUMBERED_PART_RE = Regex("^.+\\.\\d{3,}$")

    /**
     * 名称是否可能是支持的归档：普通扩展名、编号分卷 `*.001` / `*.002` 等（去掉数字后缀后仍是支持的归档扩展名），
     * 或传统 ZIP 分卷 `.z01` / `.z02` 等。
     */
    fun isSupportedName(name: String): Boolean {
        if (FileClassifier.extensionOf(name) in SUPPORTED_EXT) return true
        if (ZIP_PART_RE.matches(name)) return true
        if (NUMBERED_PART_RE.matches(name)) {
            return FileClassifier.extensionOf(name.substringBeforeLast('.')) in SUPPORTED_EXT
        }
        return false
    }

    fun list(archivePath: String, limit: Int = MAX_ENTRIES, password: String? = null): ArchiveListing {
        val source = ArchiveSource.of(File(archivePath))
        val effectivePassword = password?.takeIf { it.isNotEmpty() }
        return when (val format = formatOf(source)) {
            ArchiveFormat.ZIP -> listZip(source, limit, effectivePassword)
            ArchiveFormat.SEVEN_Z -> listSevenZ(source, limit, effectivePassword)
            ArchiveFormat.TAR, ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_XZ ->
                listTar(source, limit, format)
            ArchiveFormat.GZIP, ArchiveFormat.BZIP2, ArchiveFormat.XZ -> listCompressed(source, limit, format)
        }
    }

    private fun listZip(source: ArchiveSource, limit: Int, password: String?): ArchiveListing {
        val zip = openZip(source.file, password)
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

    private fun listSevenZ(source: ArchiveSource, limit: Int, password: String?): ArchiveListing {
        val seven = openSevenZ(source, password)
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

    private fun listTar(source: ArchiveSource, limit: Int, format: ArchiveFormat): ArchiveListing {
        val entries = ArrayList<ZipEntryInfo>()
        var truncated = false
        openTarStream(source, format).use { tar ->
            while (true) {
                val entry = tar.nextEntry ?: break
                if (entries.size >= limit) {
                    truncated = true
                    break
                }
                val name = entry.name
                val directory = entry.isDirectory
                entries.add(
                    ZipEntryInfo(
                        name = name,
                        isDirectory = directory,
                        size = if (directory) 0L else entry.size.coerceAtLeast(0L),
                        compressedSize = 0L,
                        modifiedTime = entry.modTime?.time ?: 0L,
                        isSafe = !isUnsafeTarLink(entry) && isSafeEntryName(name),
                    ),
                )
            }
        }
        return ArchiveListing(
            entries = entries,
            truncated = truncated,
            encrypted = false,
            format = format,
        )
    }

    private fun listCompressed(source: ArchiveSource, limit: Int, format: ArchiveFormat): ArchiveListing {
        val name = compressedEntryName(source.logicalName, compressedSuffix(format))
        val size = if (format == ArchiveFormat.GZIP) {
            openCompressedStream(source, format).use { input -> input.read() }
            gzipSize(source.parts.last())
        } else {
            countDecompressedStream(source, format)
        }
        if (limit <= 0) {
            return ArchiveListing(entries = emptyList(), truncated = true, format = format)
        }
        val entry = ZipEntryInfo(
            name = name,
            isDirectory = false,
            size = size,
            compressedSize = source.totalSize,
            modifiedTime = source.lastModified.coerceAtLeast(0L),
            isSafe = isSafeEntryName(name),
        )
        return ArchiveListing(entries = listOf(entry), truncated = false, format = format)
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
        isCancelled: () -> Boolean = { false },
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
    ): ExtractSummary {
        checkCancelled(isCancelled)
        val source = ArchiveSource.of(File(archivePath))
        val effectivePassword = password?.takeIf { it.isNotEmpty() }
        return when (val format = formatOf(source)) {
            ArchiveFormat.ZIP -> extractZip(source, destDir, effectivePassword, isCancelled, onProgress)
            ArchiveFormat.SEVEN_Z -> extractSevenZ(source, destDir, effectivePassword, isCancelled, onProgress)
            ArchiveFormat.TAR, ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_XZ ->
                extractTar(source, destDir, format, isCancelled, onProgress)
            ArchiveFormat.GZIP, ArchiveFormat.BZIP2, ArchiveFormat.XZ ->
                extractCompressed(source, destDir, format, isCancelled, onProgress)
        }
    }

    /**
     * 从压缩包中只解压单个条目 [entryName] 到 [destFile]（父目录不存在时自动创建）。
     * 条目不存在、是目录、名称不安全或条目类型不支持时抛出 [IOException]；
     * 加密压缩包缺少密码或密码错误时抛出 [ArchivePasswordException]；取消时清理未完成产物并抛出 [ArchiveCancelException]。
     */
    fun extractEntry(
        archivePath: String,
        entryName: String,
        destFile: String,
        password: String? = null,
        isCancelled: () -> Boolean = { false },
    ) {
        checkCancelled(isCancelled)
        if (!isSafeEntryName(entryName)) throw IOException("不安全的条目路径：$entryName")
        val source = ArchiveSource.of(File(archivePath))
        val effectivePassword = password?.takeIf { it.isNotEmpty() }
        val target = File(destFile)
        when (val format = formatOf(source)) {
            ArchiveFormat.ZIP -> extractZipEntry(source, entryName, target, effectivePassword, isCancelled)
            ArchiveFormat.SEVEN_Z -> extractSevenZEntry(source, entryName, target, effectivePassword, isCancelled)
            ArchiveFormat.TAR, ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_XZ ->
                extractTarEntry(source, entryName, target, format, isCancelled)
            ArchiveFormat.GZIP, ArchiveFormat.BZIP2, ArchiveFormat.XZ ->
                extractCompressedEntry(source, entryName, target, format, isCancelled)
        }
    }

    private fun extractZipEntry(
        source: ArchiveSource,
        entryName: String,
        target: File,
        password: String?,
        isCancelled: () -> Boolean,
    ) {
        val zip = openZip(source.file, password)
        zip.use {
            val header = zip.fileHeaders.firstOrNull { it.fileName == entryName || it.fileName == "$entryName/" }
                ?: throw FileNotFoundException("条目不存在：$entryName")
            if (header.isDirectory) throw IOException("条目是目录：$entryName")
            writeEntry(target, isCancelled) { output ->
                val buffer = ByteArray(BUFFER_SIZE)
                try {
                    zip.getInputStream(header).use { input ->
                        copyStream(input, output, buffer, isCancelled)
                    }
                } catch (e: ZipException) {
                    if (isZipPasswordError(e)) {
                        throw ArchivePasswordException(wrong = true, cause = e)
                    }
                    throw IOException("解压条目失败：$entryName", e)
                }
            }
        }
    }

    private fun extractSevenZEntry(
        source: ArchiveSource,
        entryName: String,
        target: File,
        password: String?,
        isCancelled: () -> Boolean,
    ) {
        val seven = openSevenZ(source, password)
        seven.use { archive ->
            val entry = archive.entries.firstOrNull { it.name == entryName }
                ?: throw FileNotFoundException("条目不存在：$entryName")
            if (entry.isAntiItem || entry.isDirectory) throw IOException("无法解压的条目：$entryName")
            writeEntry(target, isCancelled) { output ->
                val buffer = ByteArray(BUFFER_SIZE)
                try {
                    if (entry.hasStream()) {
                        archive.getInputStream(entry).use { input ->
                            copyStream(input, output, buffer, isCancelled)
                        }
                    }
                } catch (e: PasswordRequiredException) {
                    throw ArchivePasswordException(wrong = !password.isNullOrEmpty(), cause = e)
                } catch (e: CorruptedInputException) {
                    if (!password.isNullOrEmpty()) {
                        throw ArchivePasswordException(wrong = true, cause = e)
                    }
                    throw IOException("解压条目失败：$entryName", e)
                }
            }
        }
    }

    private fun extractTarEntry(
        source: ArchiveSource,
        entryName: String,
        target: File,
        format: ArchiveFormat,
        isCancelled: () -> Boolean,
    ) {
        openTarStream(source, format).use { tar ->
            var matched: TarArchiveEntry? = null
            while (true) {
                checkCancelled(isCancelled)
                val entry = tar.nextEntry ?: break
                if (entry.name == entryName || entry.name == "$entryName/") {
                    matched = entry
                    break
                }
            }
            val entry = matched ?: throw FileNotFoundException("条目不存在：$entryName")
            if (isUnsafeTarLink(entry)) throw IOException("不支持的条目类型：$entryName")
            if (entry.isDirectory) throw IOException("条目是目录：$entryName")
            writeEntry(target, isCancelled) { output ->
                copyStream(tar, output, ByteArray(BUFFER_SIZE), isCancelled)
            }
        }
    }

    private fun extractCompressedEntry(
        source: ArchiveSource,
        entryName: String,
        target: File,
        format: ArchiveFormat,
        isCancelled: () -> Boolean,
    ) {
        val name = compressedEntryName(source.logicalName, compressedSuffix(format))
        if (name != entryName) throw FileNotFoundException("条目不存在：$entryName")
        openCompressedStream(source, format).use { input ->
            writeEntry(target, isCancelled) { output ->
                copyStream(input, output, ByteArray(BUFFER_SIZE), isCancelled)
            }
        }
    }

    private fun writeEntry(
        target: File,
        isCancelled: () -> Boolean,
        copy: (FileOutputStream) -> Unit,
    ) {
        checkCancelled(isCancelled)
        val parent = target.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) throw IOException("mkdir failed")
        try {
            FileOutputStream(target).use { output -> copy(output) }
        } catch (e: Throwable) {
            runCatching { target.delete() }
            throw e
        }
    }

    private fun extractZip(
        source: ArchiveSource,
        destDir: String,
        password: String?,
        isCancelled: () -> Boolean,
        onProgress: (done: Int, total: Int, name: String) -> Unit,
    ): ExtractSummary {
        val zip = openZip(source.file, password)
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
                checkCancelled(isCancelled)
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
                                copyStream(input, output, buffer, isCancelled)
                            }
                        }
                        files++
                    }
                } catch (e: ArchiveCancelException) {
                    runCatching { if (!header.isDirectory) target.delete() }
                    throw e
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
        source: ArchiveSource,
        destDir: String,
        password: String?,
        isCancelled: () -> Boolean,
        onProgress: (done: Int, total: Int, name: String) -> Unit,
    ): ExtractSummary {
        val seven = openSevenZ(source, password)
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
                checkCancelled(isCancelled)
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
                                    copyStream(input, output, buffer, isCancelled)
                                }
                            }
                        } else {
                            FileOutputStream(target).close()
                        }
                        files++
                    }
                } catch (e: ArchiveCancelException) {
                    runCatching { if (!entry.isDirectory) target.delete() }
                    throw e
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

    private fun extractTar(
        source: ArchiveSource,
        destDir: String,
        format: ArchiveFormat,
        isCancelled: () -> Boolean,
        onProgress: (done: Int, total: Int, name: String) -> Unit,
    ): ExtractSummary {
        val total = countTarEntries(source, format, isCancelled)
        openTarStream(source, format).use { tar ->
            val dest = openDestRoot(destDir)
            var files = 0
            var dirs = 0
            var skipped = 0
            var failed = 0
            var index = 0
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                checkCancelled(isCancelled)
                val entry = tar.nextEntry ?: break
                index++
                val name = entry.name
                if (isUnsafeTarLink(entry) || !isSafeEntryName(name)) {
                    skipped++
                    onProgress(index, total, name)
                    continue
                }
                val target = dest.resolve(name)
                if (target == null) {
                    skipped++
                    onProgress(index, total, name)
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
                        FileOutputStream(target).use { output ->
                            copyStream(tar, output, buffer, isCancelled)
                        }
                        files++
                    }
                } catch (e: ArchiveCancelException) {
                    runCatching { if (!entry.isDirectory) target.delete() }
                    throw e
                } catch (_: IOException) {
                    runCatching { if (!entry.isDirectory) target.delete() }
                    failed++
                } catch (_: SecurityException) {
                    runCatching { if (!entry.isDirectory) target.delete() }
                    failed++
                }
                onProgress(index, total, name)
            }
            return ExtractSummary(
                extractedFiles = files,
                extractedDirs = dirs,
                skippedUnsafe = skipped,
                failed = failed,
            )
        }
    }

    private fun extractCompressed(
        source: ArchiveSource,
        destDir: String,
        format: ArchiveFormat,
        isCancelled: () -> Boolean,
        onProgress: (done: Int, total: Int, name: String) -> Unit,
    ): ExtractSummary {
        checkCancelled(isCancelled)
        val name = compressedEntryName(source.logicalName, compressedSuffix(format))
        val dest = openDestRoot(destDir)
        if (!isSafeEntryName(name)) {
            onProgress(1, 1, name)
            return ExtractSummary(extractedFiles = 0, extractedDirs = 0, skippedUnsafe = 1, failed = 0)
        }
        val target = dest.resolve(name)
        if (target == null) {
            onProgress(1, 1, name)
            return ExtractSummary(extractedFiles = 0, extractedDirs = 0, skippedUnsafe = 1, failed = 0)
        }
        val buffer = ByteArray(BUFFER_SIZE)
        openCompressedStream(source, format).use { input ->
            return try {
                val parent = target.parentFile
                if (parent != null && !parent.exists() && !parent.mkdirs()) throw IOException("mkdir failed")
                FileOutputStream(target).use { output ->
                    copyStream(input, output, buffer, isCancelled)
                }
                onProgress(1, 1, name)
                ExtractSummary(extractedFiles = 1, extractedDirs = 0, skippedUnsafe = 0, failed = 0)
            } catch (e: ArchiveCancelException) {
                runCatching { target.delete() }
                throw e
            } catch (_: IOException) {
                runCatching { target.delete() }
                onProgress(1, 1, name)
                ExtractSummary(extractedFiles = 0, extractedDirs = 0, skippedUnsafe = 0, failed = 1)
            } catch (_: SecurityException) {
                runCatching { target.delete() }
                onProgress(1, 1, name)
                ExtractSummary(extractedFiles = 0, extractedDirs = 0, skippedUnsafe = 0, failed = 1)
            }
        }
    }

    private fun isUnsafeTarLink(entry: TarArchiveEntry): Boolean =
        entry.isSymbolicLink || entry.isLink || entry.isCharacterDevice || entry.isBlockDevice || entry.isFIFO

    private fun countTarEntries(
        source: ArchiveSource,
        format: ArchiveFormat,
        isCancelled: () -> Boolean = { false },
    ): Int {
        openTarStream(source, format).use { tar ->
            var count = 0
            while (true) {
                checkCancelled(isCancelled)
                if (tar.nextEntry == null) break
                count++
            }
            return count
        }
    }

    private fun compressedSuffix(format: ArchiveFormat): String = when (format) {
        ArchiveFormat.GZIP -> ".gz"
        ArchiveFormat.BZIP2 -> ".bz2"
        ArchiveFormat.XZ -> ".xz"
        else -> ""
    }

    private fun compressedEntryName(name: String, suffix: String): String {
        if (suffix.isNotEmpty() && name.length > suffix.length && name.endsWith(suffix, ignoreCase = true)) {
            return name.dropLast(suffix.length)
        }
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) else name
    }

    private fun gzipSize(file: File): Long = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val length = raf.length()
            if (length < 4L) return@use 0L
            raf.seek(length - 4L)
            val bytes = ByteArray(4)
            raf.readFully(bytes)
            (bytes[0].toLong() and 0xFF) or
                ((bytes[1].toLong() and 0xFF) shl 8) or
                ((bytes[2].toLong() and 0xFF) shl 16) or
                ((bytes[3].toLong() and 0xFF) shl 24)
        }
    }.getOrDefault(0L)

    private fun countDecompressedStream(source: ArchiveSource, format: ArchiveFormat): Long =
        openCompressedStream(source, format).use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
            }
            total
        }

    private fun openCompressedStream(source: ArchiveSource, format: ArchiveFormat): InputStream {
        val raw = source.openRaw()
        return try {
            when (format) {
                ArchiveFormat.GZIP -> GzipCompressorInputStream(raw, true)
                ArchiveFormat.BZIP2 -> BZip2CompressorInputStream(raw, true)
                ArchiveFormat.XZ -> XZCompressorInputStream(raw, true)
                else -> throw IOException("不是单文件压缩格式：$format")
            }
        } catch (e: IOException) {
            runCatching { raw.close() }
            throw e
        }
    }

    private fun openTarStream(source: ArchiveSource, format: ArchiveFormat): TarArchiveInputStream {
        val raw = source.openRaw()
        val decoded: InputStream = try {
            when (format) {
                ArchiveFormat.TAR -> raw
                ArchiveFormat.TAR_GZ -> GzipCompressorInputStream(raw, true)
                ArchiveFormat.TAR_BZ2 -> BZip2CompressorInputStream(raw, true)
                ArchiveFormat.TAR_XZ -> XZCompressorInputStream(raw, true)
                else -> throw IOException("不是 TAR 归档格式：$format")
            }
        } catch (e: IOException) {
            runCatching { raw.close() }
            throw e
        }
        return try {
            TarArchiveInputStream(decoded)
        } catch (e: IOException) {
            runCatching { decoded.close() }
            throw e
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

    private fun openSevenZ(source: ArchiveSource, password: String?): SevenZHandle {
        val channel = if (source.parts.size > 1) MultiVolumeChannel(source.parts) else null
        val builder = SevenZFile.builder()
        if (channel != null) builder.setSeekableByteChannel(channel) else builder.setFile(source.file)
        if (!password.isNullOrEmpty()) builder.setPassword(password.toCharArray())
        return try {
            SevenZHandle(builder.get(), channel)
        } catch (e: PasswordRequiredException) {
            runCatching { channel?.close() }
            throw ArchivePasswordException(wrong = !password.isNullOrEmpty(), cause = e)
        } catch (e: IOException) {
            runCatching { channel?.close() }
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

    private fun formatOf(source: ArchiveSource): ArchiveFormat {
        val lower = source.logicalName.lowercase()
        val ext = FileClassifier.extensionOf(lower)
        return when {
            ext == "7z" -> ArchiveFormat.SEVEN_Z
            lower.endsWith(".tar.gz") || ext == "tgz" -> ArchiveFormat.TAR_GZ
            lower.endsWith(".tar.bz2") || lower.endsWith(".tar.bz") || ext == "tbz2" || ext == "tbz" ->
                ArchiveFormat.TAR_BZ2
            lower.endsWith(".tar.xz") || ext == "txz" -> ArchiveFormat.TAR_XZ
            ext == "tar" -> ArchiveFormat.TAR
            ext == "gz" -> if (containsTar(source, ArchiveFormat.GZIP)) ArchiveFormat.TAR_GZ else ArchiveFormat.GZIP
            ext == "bz2" -> if (containsTar(source, ArchiveFormat.BZIP2)) ArchiveFormat.TAR_BZ2 else ArchiveFormat.BZIP2
            ext == "xz" -> if (containsTar(source, ArchiveFormat.XZ)) ArchiveFormat.TAR_XZ else ArchiveFormat.XZ
            else -> sniffByMagic(source) ?: ArchiveFormat.ZIP
        }
    }

    private fun sniffByMagic(source: ArchiveSource): ArchiveFormat? {
        if (source.parts.none { it.isFile }) return null
        val header = ByteArray(6)
        val read = runCatching {
            source.openRaw().use { input -> input.read(header) }
        }.getOrDefault(-1)
        if (read < 2) return null
        if (read >= SEVEN_Z_MAGIC.size && header.copyOfRange(0, SEVEN_Z_MAGIC.size).contentEquals(SEVEN_Z_MAGIC)) {
            return ArchiveFormat.SEVEN_Z
        }
        if (header[0] == 0x1F.toByte() && header[1] == 0x8B.toByte()) {
            return if (containsTar(source, ArchiveFormat.GZIP)) ArchiveFormat.TAR_GZ else ArchiveFormat.GZIP
        }
        if (read >= 3 && header[0] == 'B'.code.toByte() && header[1] == 'Z'.code.toByte() && header[2] == 'h'.code.toByte()) {
            return if (containsTar(source, ArchiveFormat.BZIP2)) ArchiveFormat.TAR_BZ2 else ArchiveFormat.BZIP2
        }
        if (read >= XZ_MAGIC.size && header.copyOfRange(0, XZ_MAGIC.size).contentEquals(XZ_MAGIC)) {
            return if (containsTar(source, ArchiveFormat.XZ)) ArchiveFormat.TAR_XZ else ArchiveFormat.XZ
        }
        if (hasUstarHeader(source.openRaw())) return ArchiveFormat.TAR
        return null
    }

    private fun containsTar(source: ArchiveSource, format: ArchiveFormat): Boolean = runCatching {
        openCompressedStream(source, format).use { input -> hasUstarHeader(input) }
    }.getOrDefault(false)

    private fun hasUstarHeader(input: InputStream): Boolean = input.use { stream ->
        val buffer = ByteArray(TAR_MAGIC_OFFSET + USTAR_MAGIC.size)
        var offset = 0
        while (offset < buffer.size) {
            val count = stream.read(buffer, offset, buffer.size - offset)
            if (count < 0) break
            offset += count
        }
        offset >= buffer.size &&
            buffer.copyOfRange(TAR_MAGIC_OFFSET, TAR_MAGIC_OFFSET + USTAR_MAGIC.size).contentEquals(USTAR_MAGIC)
    }

    private fun copyStream(
        input: InputStream,
        output: java.io.OutputStream,
        buffer: ByteArray,
        isCancelled: () -> Boolean = { false },
    ) {
        while (true) {
            checkCancelled(isCancelled)
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
        }
    }

    private fun checkCancelled(isCancelled: () -> Boolean) {
        if (isCancelled()) throw ArchiveCancelException()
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
     * 将 [sources]（文件或文件夹，递归）压缩写入 [archivePath]。
     * [format] 为 ZIP 或 7z；[password] 非空时创建 AES-256 加密 ZIP 或内容加密 7z（空字符串视为不加密）。
     * 先写入同目录的 `.part` 临时文件，全部成功后再改名，失败时清理临时文件并抛出异常。
     * 目标压缩包位于源目录内时不会被压缩进自身；多个同名源条目自动追加 ` (1)` 等后缀。
     */
    fun compress(
        sources: List<String>,
        archivePath: String,
        format: CompressFormat = CompressFormat.ZIP,
        password: String? = null,
        isCancelled: () -> Boolean = { false },
        onProgress: (done: Int, total: Int, name: String) -> Unit = { _, _, _ -> },
    ): CompressSummary {
        checkCancelled(isCancelled)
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

        val effectivePassword = password?.takeIf { it.isNotEmpty() }
        val summary = try {
            when (format) {
                CompressFormat.ZIP -> if (effectivePassword == null) {
                    writePlainZip(temp, planned, isCancelled, onProgress)
                } else {
                    writeEncryptedZip(temp, planned, effectivePassword, isCancelled, onProgress)
                }
                CompressFormat.SEVEN_Z -> writeSevenZ(temp, planned, effectivePassword, isCancelled, onProgress)
            }
        } catch (e: Throwable) {
            temp.delete()
            throw e
        }
        if (dest.exists() || !temp.renameTo(dest)) {
            temp.delete()
            throw IOException("无法写入压缩包：${dest.path}")
        }
        return summary
    }

    private fun writePlainZip(
        temp: File,
        planned: List<PlannedEntry>,
        isCancelled: () -> Boolean,
        onProgress: (done: Int, total: Int, name: String) -> Unit,
    ): CompressSummary {
        var files = 0
        var dirs = 0
        val buffer = ByteArray(BUFFER_SIZE)
        ZipOutputStream(FileOutputStream(temp)).use { out ->
            val total = planned.size
            for (index in planned.indices) {
                checkCancelled(isCancelled)
                val item = planned[index]
                val entry = ZipEntry(item.name)
                val modified = item.file.lastModified()
                if (modified > 0L) entry.time = modified
                out.putNextEntry(entry)
                if (item.isDirectory) {
                    out.closeEntry()
                    dirs++
                } else {
                    FileInputStream(item.file).use { input ->
                        copyStream(input, out, buffer, isCancelled)
                    }
                    out.closeEntry()
                    files++
                }
                onProgress(index + 1, total, item.name)
            }
        }
        return CompressSummary(files = files, dirs = dirs)
    }

    private fun writeEncryptedZip(
        temp: File,
        planned: List<PlannedEntry>,
        password: String,
        isCancelled: () -> Boolean,
        onProgress: (done: Int, total: Int, name: String) -> Unit,
    ): CompressSummary {
        var files = 0
        var dirs = 0
        val buffer = ByteArray(BUFFER_SIZE)
        Zip4jOutputStream(FileOutputStream(temp), password.toCharArray()).use { out ->
            val total = planned.size
            for (index in planned.indices) {
                checkCancelled(isCancelled)
                val item = planned[index]
                val modified = item.file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                val params = ZipParameters().apply {
                    setFileNameInZip(item.name)
                    setLastModifiedFileTime(modified)
                    if (item.isDirectory) {
                        setCompressionMethod(CompressionMethod.STORE)
                        setEntrySize(0L)
                    } else {
                        setCompressionMethod(CompressionMethod.DEFLATE)
                        setEncryptFiles(true)
                        setEncryptionMethod(EncryptionMethod.AES)
                        setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256)
                        setEntrySize(item.file.length())
                    }
                }
                out.putNextEntry(params)
                if (item.isDirectory) {
                    dirs++
                } else {
                    FileInputStream(item.file).use { input ->
                        copyStream(input, out, buffer, isCancelled)
                    }
                    files++
                }
                out.closeEntry()
                onProgress(index + 1, total, item.name)
            }
        }
        return CompressSummary(files = files, dirs = dirs)
    }

    private fun writeSevenZ(
        temp: File,
        planned: List<PlannedEntry>,
        password: String?,
        isCancelled: () -> Boolean,
        onProgress: (done: Int, total: Int, name: String) -> Unit,
    ): CompressSummary {
        var files = 0
        var dirs = 0
        val buffer = ByteArray(BUFFER_SIZE)
        val output = if (password == null) {
            SevenZOutputFile(temp)
        } else {
            SevenZOutputFile(temp, password.toCharArray())
        }
        output.use { out ->
            val total = planned.size
            for (index in planned.indices) {
                checkCancelled(isCancelled)
                val item = planned[index]
                val entry = SevenZArchiveEntry()
                entry.setName(item.name)
                if (item.isDirectory) {
                    entry.setDirectory(true)
                    entry.setHasStream(false)
                    out.putArchiveEntry(entry)
                    out.closeArchiveEntry()
                    dirs++
                } else {
                    entry.setDirectory(false)
                    entry.setHasStream(true)
                    entry.setSize(item.file.length())
                    val modified = item.file.lastModified()
                    if (modified > 0L) entry.setLastModifiedTime(FileTime.fromMillis(modified))
                    out.putArchiveEntry(entry)
                    FileInputStream(item.file).use { input ->
                        while (true) {
                            checkCancelled(isCancelled)
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                        }
                    }
                    out.closeArchiveEntry()
                    files++
                }
                onProgress(index + 1, total, item.name)
            }
            out.finish()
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

/**
 * 归档的实际文件来源：普通单文件、`*.001` 编号分卷（按 `.001`、`.002`… 连续编号拼接为一个逻辑归档），
 * 或传统 ZIP 分卷 `.z01` / `.z02`（定位到同目录的 `.zip` 末卷，由 zip4j 自行合并读取）。
 */
private class ArchiveSource private constructor(
    val file: File,
    val logicalName: String,
    val parts: List<File>,
) {
    val totalSize: Long
        get() = parts.sumOf { it.length() }

    val lastModified: Long
        get() = parts.firstOrNull()?.lastModified() ?: 0L

    fun openRaw(): InputStream =
        if (parts.size <= 1) FileInputStream(parts.firstOrNull() ?: file) else MultiPartInputStream(parts)

    companion object {
        private val ZIP_PART_RE = Regex("^(.+)\\.z(\\d{2})$", RegexOption.IGNORE_CASE)
        private val NUMBERED_PART_RE = Regex("^(.+)\\.(\\d{3,})$")

        fun of(file: File): ArchiveSource {
            val name = file.name
            val parent = file.parentFile
            if (parent != null) {
                val zipPart = ZIP_PART_RE.matchEntire(name)
                if (zipPart != null) {
                    val main = File(parent, zipPart.groupValues[1] + ".zip")
                    if (main.isFile) return ArchiveSource(main, main.name, listOf(main))
                }
            }
            val numberedPart = NUMBERED_PART_RE.matchEntire(name)
            if (numberedPart != null) {
                val base = numberedPart.groupValues[1]
                val width = (name.length - base.length - 1).coerceAtLeast(3)
                val numbered = ArrayList<File>()
                var index = 1
                while (true) {
                    val part = File(parent, base + "." + index.toString().padStart(width, '0'))
                    if (!part.isFile) break
                    numbered.add(part)
                    index++
                }
                if (numbered.isNotEmpty()) {
                    return ArchiveSource(numbered.first(), base, numbered)
                }
            }
            return ArchiveSource(file, name, listOf(file))
        }
    }
}

/** 按顺序懒打开并拼接多个分卷文件的只读输入流。 */
private class MultiPartInputStream(private val parts: List<File>) : InputStream() {
    private var index = 0
    private var current: FileInputStream? = null
    private var closed = false

    override fun read(): Int {
        val one = ByteArray(1)
        val count = read(one, 0, 1)
        return if (count <= 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        while (true) {
            if (closed) return -1
            if (current == null) {
                if (index >= parts.size) return -1
                current = FileInputStream(parts[index])
                index++
            }
            val input = current ?: return -1
            val count = input.read(b, off, len)
            if (count > 0) return count
            if (count < 0) {
                runCatching { input.close() }
                current = null
            }
        }
    }

    override fun close() {
        closed = true
        val input = current
        current = null
        index = parts.size
        runCatching { input?.close() }
    }
}

/** 把连续分卷文件拼接成一个只读随机访问通道，供 7z 等需要 seek 的读取器使用。 */
private class MultiVolumeChannel(parts: List<File>) : SeekableByteChannel {
    private val channels: Array<FileChannel>
    private val starts: LongArray
    private val sizes: LongArray
    private val total: Long
    private var pos = 0L
    private var open = true

    init {
        channels = Array(parts.size) { RandomAccessFile(parts[it], "r").channel }
        starts = LongArray(parts.size)
        sizes = LongArray(parts.size)
        var offset = 0L
        for (i in parts.indices) {
            starts[i] = offset
            val size = channels[i].size()
            sizes[i] = size
            offset += size
        }
        total = offset
    }

    private fun ensureOpen() {
        if (!open) throw ClosedChannelException()
    }

    private fun locate(position: Long): Int {
        var low = 0
        var high = starts.size - 1
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (starts[mid] <= position) low = mid else high = mid - 1
        }
        return low
    }

    override fun read(dst: ByteBuffer): Int {
        ensureOpen()
        if (pos >= total) return -1
        if (!dst.hasRemaining()) return 0
        var readTotal = 0
        while (dst.hasRemaining() && pos < total) {
            val index = locate(pos)
            val offsetInPart = pos - starts[index]
            val max = minOf(dst.remaining().toLong(), sizes[index] - offsetInPart).toInt()
            if (max <= 0) break
            val slice = dst.duplicate()
            slice.limit(slice.position() + max)
            val count = channels[index].read(slice, offsetInPart)
            if (count <= 0) break
            dst.position(dst.position() + count)
            pos += count
            readTotal += count
            if (count < max) break
        }
        return if (readTotal == 0) -1 else readTotal
    }

    override fun write(src: ByteBuffer): Int = throw NonWritableChannelException()

    override fun position(): Long {
        ensureOpen()
        return pos
    }

    override fun position(newPosition: Long): SeekableByteChannel {
        ensureOpen()
        if (newPosition < 0) throw IllegalArgumentException("position < 0: $newPosition")
        pos = newPosition
        return this
    }

    override fun size(): Long {
        ensureOpen()
        return total
    }

    override fun truncate(size: Long): SeekableByteChannel = throw NonWritableChannelException()

    override fun isOpen(): Boolean = open

    override fun close() {
        if (open) {
            open = false
            channels.forEach { channel -> runCatching { channel.close() } }
        }
    }
}

/** 统一关闭打开的 SevenZFile 与自建的多分卷通道。 */
private class SevenZHandle(
    private val archive: SevenZFile,
    private val channel: MultiVolumeChannel?,
) : AutoCloseable {
    val entries: Iterable<SevenZArchiveEntry>
        get() = archive.entries

    fun getInputStream(entry: SevenZArchiveEntry): InputStream = archive.getInputStream(entry)

    override fun close() {
        runCatching { archive.close() }
        runCatching { channel?.close() }
    }
}
