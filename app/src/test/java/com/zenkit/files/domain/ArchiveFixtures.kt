package com.zenkit.files.domain

import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.archivers.tar.TarConstants
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.file.attribute.FileTime
import java.util.Date
import java.util.zip.CRC32
import net.lingala.zip4j.ZipFile as Zip4jFile

/** 单测用 TAR 包装格式。 */
enum class TarFixtureCompression { NONE, GZIP, BZIP2, XZ }

/** 单测用压缩包夹具：生成 AES / ZipCrypto ZIP、7z、手写 ZIP64 结构与 TAR / 单文件压缩流。 */
object ArchiveFixtures {
    fun encryptedZip(
        file: File,
        entryName: String,
        content: String,
        password: String,
        method: EncryptionMethod,
    ) {
        val bytes = content.toByteArray()
        Zip4jFile(file).use { zip ->
            zip.setPassword(password.toCharArray())
            val params = ZipParameters().apply {
                setFileNameInZip(entryName)
                setCompressionMethod(CompressionMethod.DEFLATE)
                setEncryptFiles(true)
                setEncryptionMethod(method)
                setEntrySize(bytes.size.toLong())
                if (method == EncryptionMethod.AES) {
                    setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256)
                }
            }
            zip.addStream(ByteArrayInputStream(bytes), params)
        }
    }

    fun sevenZ(
        file: File,
        entries: List<Pair<String, String?>>,
        password: String? = null,
    ) {
        val output = if (password != null) {
            SevenZOutputFile(file, password.toCharArray())
        } else {
            SevenZOutputFile(file)
        }
        output.use { out ->
            entries.forEach { (name, content) ->
                val entry = SevenZArchiveEntry()
                entry.setName(name)
                if (content == null) {
                    entry.setDirectory(true)
                    entry.setHasStream(false)
                } else {
                    val bytes = content.toByteArray()
                    entry.setDirectory(false)
                    entry.setHasStream(true)
                    entry.setSize(bytes.size.toLong())
                    entry.setLastModifiedTime(FileTime.fromMillis(1_700_000_000_000L))
                    out.putArchiveEntry(entry)
                    out.write(bytes)
                    out.closeArchiveEntry()
                    return@forEach
                }
                out.putArchiveEntry(entry)
                out.closeArchiveEntry()
            }
            out.finish()
        }
    }

    fun tar(
        file: File,
        entries: List<Pair<String, String?>>,
        compression: TarFixtureCompression = TarFixtureCompression.NONE,
    ) {
        FileOutputStream(file).use { raw ->
            val wrapped: OutputStream = when (compression) {
                TarFixtureCompression.NONE -> raw
                TarFixtureCompression.GZIP -> GzipCompressorOutputStream(raw)
                TarFixtureCompression.BZIP2 -> BZip2CompressorOutputStream(raw)
                TarFixtureCompression.XZ -> XZCompressorOutputStream(raw)
            }
            wrapped.use { stream ->
                TarArchiveOutputStream(stream).use { out ->
                    out.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                    entries.forEach { (name, content) ->
                        val entry = if (content == null) {
                            TarArchiveEntry(name, TarConstants.LF_DIR)
                        } else {
                            TarArchiveEntry(name)
                        }
                        entry.setModTime(Date(1_700_000_000_000L))
                        if (content == null) {
                            entry.setSize(0L)
                            out.putArchiveEntry(entry)
                            out.closeArchiveEntry()
                        } else {
                            val bytes = content.toByteArray()
                            entry.setSize(bytes.size.toLong())
                            out.putArchiveEntry(entry)
                            out.write(bytes)
                            out.closeArchiveEntry()
                        }
                    }
                    out.finish()
                }
            }
        }
    }

    fun tarWithSymlink(file: File, linkName: String, linkTarget: String, fileName: String, content: String) {
        FileOutputStream(file).use { raw ->
            TarArchiveOutputStream(raw).use { out ->
                val link = TarArchiveEntry(linkName, TarConstants.LF_SYMLINK)
                link.setLinkName(linkTarget)
                link.setSize(0L)
                out.putArchiveEntry(link)
                out.closeArchiveEntry()
                val entry = TarArchiveEntry(fileName)
                val bytes = content.toByteArray()
                entry.setSize(bytes.size.toLong())
                out.putArchiveEntry(entry)
                out.write(bytes)
                out.closeArchiveEntry()
                out.finish()
            }
        }
    }

    fun gzip(file: File, content: String) {
        FileOutputStream(file).use { raw ->
            GzipCompressorOutputStream(raw).use { out -> out.write(content.toByteArray()) }
        }
    }

    fun bzip2(file: File, content: String) {
        FileOutputStream(file).use { raw ->
            BZip2CompressorOutputStream(raw).use { out -> out.write(content.toByteArray()) }
        }
    }

    fun xz(file: File, content: String) {
        FileOutputStream(file).use { raw ->
            XZCompressorOutputStream(raw).use { out -> out.write(content.toByteArray()) }
        }
    }

    /** 把 [source] 按 [partSize] 字节切分为 `name.001`、`name.002`… 分卷，默认删除原文件，返回全部分卷。 */
    fun split(source: File, partSize: Int, deleteSource: Boolean = true): List<File> {
        val bytes = source.readBytes()
        val parts = ArrayList<File>()
        var offset = 0
        var index = 1
        while (offset < bytes.size) {
            val end = minOf(offset + partSize, bytes.size)
            val part = File(source.parentFile, source.name + "." + index.toString().padStart(3, '0'))
            part.writeBytes(bytes.copyOfRange(offset, end))
            parts.add(part)
            offset = end
            index++
        }
        if (deleteSource) source.delete()
        return parts
    }

    /** 用 zip4j 生成传统分卷 ZIP（`.z01`、`.z02`…`.zip`），返回末卷 `.zip` 文件。 */
    fun splitZipClassic(target: File, entryName: String, data: ByteArray): File {
        val source = File(target.parentFile, entryName)
        source.writeBytes(data)
        Zip4jFile(target).createSplitZipFile(
            listOf(source),
            ZipParameters().apply {
                setCompressionMethod(CompressionMethod.STORE)
                setEntrySize(data.size.toLong())
            },
            true,
            65536L,
        )
        source.delete()
        return target
    }

    /** 手写只含一个文件的 ZIP64 包：本地头 / 中央目录使用 ZIP64 扩展字段，并带 ZIP64 EOCD 与定位器。 */
    fun zip64SingleFile(file: File, name: String, content: String) {
        val data = content.toByteArray()
        val crc = CRC32().apply { update(data) }.value
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        fun u16(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
        }

        fun u32(v: Long) {
            for (i in 0 until 4) out.write(((v ushr (8 * i)) and 0xFF).toInt())
        }

        fun u64(v: Long) {
            for (i in 0 until 8) out.write(((v ushr (8 * i)) and 0xFF).toInt())
        }

        val extra = ByteArrayOutputStream().apply {
            write(0x01)
            write(0x00)
            write(0x10)
            write(0x00)
            for (i in 0 until 8) write(((data.size.toLong() ushr (8 * i)) and 0xFF).toInt())
            for (i in 0 until 8) write(((data.size.toLong() ushr (8 * i)) and 0xFF).toInt())
        }.toByteArray()

        u32(0x04034b50L)
        u16(45)
        u16(0)
        u16(0)
        u16(0)
        u16(0)
        u32(crc)
        u32(0xFFFFFFFFL)
        u32(0xFFFFFFFFL)
        u16(nameBytes.size)
        u16(extra.size)
        out.write(nameBytes)
        out.write(extra)
        out.write(data)

        val cdOffset = out.size().toLong()
        u32(0x02014b50L)
        u16(45)
        u16(45)
        u16(0)
        u16(0)
        u16(0)
        u16(0)
        u32(crc)
        u32(0xFFFFFFFFL)
        u32(0xFFFFFFFFL)
        u16(nameBytes.size)
        u16(extra.size)
        u16(0)
        u16(0)
        u16(0)
        u32(0)
        u32(0)
        out.write(nameBytes)
        out.write(extra)
        val cdSize = out.size().toLong() - cdOffset

        val eocd64Offset = out.size().toLong()
        u32(0x06064b50L)
        u64(44)
        u16(45)
        u16(45)
        u32(0)
        u32(0)
        u64(1)
        u64(1)
        u64(cdSize)
        u64(cdOffset)

        u32(0x07064b50L)
        u32(0)
        u64(eocd64Offset)
        u32(1)

        u32(0x06054b50L)
        u16(0)
        u16(0)
        u16(0xFFFF)
        u16(0xFFFF)
        u32(0xFFFFFFFFL)
        u32(0xFFFFFFFFL)
        u16(0)

        file.writeBytes(out.toByteArray())
    }
}
